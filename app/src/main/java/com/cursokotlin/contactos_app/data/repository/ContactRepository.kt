package com.cursokotlin.contactos_app.data.repository

import android.content.Context
import com.cursokotlin.contactos_app.data.local.dao.ContactDao
import com.cursokotlin.contactos_app.data.local.dao.SyncActionDao
import com.cursokotlin.contactos_app.data.model.Contact
import com.cursokotlin.contactos_app.data.model.SyncAction
import com.cursokotlin.contactos_app.data.network.RetrofitInstance
import com.cursokotlin.contactos_app.sync.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Repositorio de Contactos — implementa el patrón Local-First (Offline-First).
 *
 * Flujo para todas las operaciones de escritura:
 *   1. Guardar inmediatamente en Room (base de datos local).
 *   2. Encolar una SyncAction en la tabla sync_actions.
 *   3. Pedir a SyncScheduler que procese la cola ahora (si hay internet) o
 *      espere a WorkManager para cuando vuelva la conexión.
 *
 * Esto garantiza que la app funcione sin internet y que los datos se
 * sincronicen automáticamente cuando vuelva la conexión.
 */
class ContactRepository(
    private val contactDao: ContactDao,
    private val syncActionDao: SyncActionDao,
    private val context: Context
) {

    /** Lista viva de todos los contactos — se actualiza automáticamente */
    val allContacts: Flow<List<Contact>> = contactDao.getAllContacts()

    /** Lista viva solo de contactos favoritos */
    val favoriteContacts: Flow<List<Contact>> = contactDao.getFavoriteContacts()

    // ─────────────────────────────────────────────────────────────────────────
    // SINCRONIZACIÓN CON LA API REMOTA
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Sincroniza los contactos de la API con la base de datos local.
     * Si no hay internet, falla silenciosamente y la app sigue funcionando local.
     */
    suspend fun syncWithApi() = withContext(Dispatchers.IO) {
        try {
            val users = RetrofitInstance.api.getUsers()
            for (user in users) {
                val existing = user.email.let { contactDao.getContactByEmail(it) }
                val remoteId = user.id ?: 0L

                // Si ya existe el contacto local pero su ID no es el ID remoto (por ser ID negativo local),
                // eliminamos el registro antiguo y actualizamos las referencias en las acciones pendientes
                if (existing != null && existing.id != remoteId) {
                    contactDao.deleteContact(existing)
                    syncActionDao.updateContactLocalId(existing.id, remoteId)
                }

                val contact = Contact(
                    id        = remoteId,
                    name      = user.name,
                    email     = user.email,
                    phone     = user.phoneNumber ?: "",
                    photoUri  = user.imageUrl ?: existing?.photoUri,
                    isFavorite = existing?.isFavorite ?: false
                )
                // Se inserta usando insertContact para asegurar que use el ID remoto definitivo.
                // Si ya existe con ese ID remoto, insertContact (que tiene REPLACE) lo actualizará.
                contactDao.insertContact(contact)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // Sin red → la app continúa con los datos locales
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CONSULTAS LOCALES
    // ─────────────────────────────────────────────────────────────────────────

    suspend fun getContactById(id: Long): Contact? = contactDao.getContactById(id)

    suspend fun getContactByEmail(email: String): Contact? = contactDao.getContactByEmail(email)

    // ─────────────────────────────────────────────────────────────────────────
    // OPERACIONES CRUD — LOCAL-FIRST + COLA DE SINCRONIZACIÓN
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Crea un nuevo contacto.
     *   1. Guarda en Room inmediatamente.
     *   2. Encola acción CREATE.
     *   3. Dispara sincronización en segundo plano.
     */
    suspend fun insert(contact: Contact) = withContext(Dispatchers.IO) {
        // Generar un ID negativo local para evitar conflictos con los IDs remotos de la API
        val minId = contactDao.getMinId() ?: 0L
        val localId = if (minId < 0) minId - 1 else -1L

        val contactWithLocalId = contact.copy(id = localId)

        // Paso 1: guardar local
        contactDao.insertContact(contactWithLocalId)

        // Paso 2: encolar la acción
        syncActionDao.insert(
            SyncAction(
                contactLocalId = localId,
                action         = SyncAction.ACTION_CREATE
            )
        )

        // Paso 3: intentar sincronizar ahora
        SyncScheduler.syncNow(context)
    }

    /**
     * Actualiza un contacto existente.
     *   1. Actualiza en Room inmediatamente.
     *   2. Encola acción UPDATE.
     *   3. Dispara sincronización en segundo plano.
     */
    suspend fun update(contact: Contact) = withContext(Dispatchers.IO) {
        // Paso 1: actualizar local
        contactDao.updateContact(contact)

        // Paso 2: encolar la acción
        syncActionDao.insert(
            SyncAction(
                contactLocalId = contact.id,
                action         = SyncAction.ACTION_UPDATE
            )
        )

        // Paso 3: intentar sincronizar ahora
        SyncScheduler.syncNow(context)
    }

    /**
     * Elimina un contacto.
     *   1. Borra de Room inmediatamente.
     *   2. Encola acción DELETE con el ID del contacto (para enviarlo a la API).
     *   3. Dispara sincronización en segundo plano.
     */
    suspend fun delete(contact: Contact) = withContext(Dispatchers.IO) {
        // Paso 1: borrar local
        contactDao.deleteContact(contact)

        if (contact.id < 0) {
            // Si el contacto era puramente local/offline, eliminamos sus acciones pendientes
            // sin enviar ninguna petición al servidor
            syncActionDao.deleteByContactLocalId(contact.id)
        } else {
            // Paso 2: encolar la acción con el ID remoto
            syncActionDao.insert(
                SyncAction(
                    contactLocalId = contact.id,
                    action         = SyncAction.ACTION_DELETE
                )
            )

            // Paso 3: intentar sincronizar ahora
            SyncScheduler.syncNow(context)
        }
    }
}
