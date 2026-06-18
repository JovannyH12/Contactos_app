package com.cursokotlin.contactos_app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cursokotlin.contactos_app.data.model.Contact
import com.cursokotlin.contactos_app.data.repository.ContactRepository
import com.cursokotlin.contactos_app.sync.NetworkMonitor
import com.cursokotlin.contactos_app.sync.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel de Contactos.
 *
 * Responsabilidades:
 *   - Exponer la lista de contactos y favoritos como StateFlow.
 *   - Exponer el estado de conectividad (isOnline) para la UI.
 *   - Auto-sincronizar cuando vuelve la conexión a internet.
 *   - Delegar todas las operaciones CRUD al repositorio.
 */
class ContactViewModel(
    private val repository: ContactRepository,
    private val context: Context
) : ViewModel() {

    // ─────────────────────────────────────────────────────────────────────────
    // MONITOR DE RED
    // ─────────────────────────────────────────────────────────────────────────

    private val networkMonitor = NetworkMonitor(context)

    /**
     * Estado de conectividad observable desde la UI.
     * true  → hay internet
     * false → modo offline
     */
    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), networkMonitor.isConnected())

    // ─────────────────────────────────────────────────────────────────────────
    // INICIALIZACIÓN
    // ─────────────────────────────────────────────────────────────────────────

    init {
        // Sincronizar al arrancar la app
        syncContacts()

        // Registrar la tarea periódica de WorkManager
        SyncScheduler.schedulePeriodic(context)

        // Observar cambios de conectividad:
        // Cuando vuelve la conexión, disparar sincronización automática
        networkMonitor.isOnline
            .onEach { online ->
                if (online) {
                    // La conexión regresó → procesar la cola pendiente
                    SyncScheduler.syncNow(context)
                    syncContacts()
                }
            }
            .launchIn(viewModelScope)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // LISTAS DE CONTACTOS
    // ─────────────────────────────────────────────────────────────────────────

    /** Lista completa de contactos, ordenada por nombre */
    val allContacts: StateFlow<List<Contact>> = repository.allContacts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Solo los contactos marcados como favoritos */
    val favoriteContacts: StateFlow<List<Contact>> = repository.favoriteContacts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ─────────────────────────────────────────────────────────────────────────
    // CONTACTO SELECCIONADO
    // ─────────────────────────────────────────────────────────────────────────

    private val _selectedContact = MutableStateFlow<Contact?>(null)
    val selectedContact: StateFlow<Contact?> = _selectedContact.asStateFlow()

    fun fetchContactById(id: Long) {
        viewModelScope.launch {
            _selectedContact.value = withContext(Dispatchers.IO) {
                repository.getContactById(id)
            }
        }
    }

    fun clearSelectedContact() {
        _selectedContact.value = null
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CONSULTAS
    // ─────────────────────────────────────────────────────────────────────────

    suspend fun getContactById(id: Long): Contact? = withContext(Dispatchers.IO) {
        repository.getContactById(id)
    }

    suspend fun getContactByEmail(email: String): Contact? = withContext(Dispatchers.IO) {
        repository.getContactByEmail(email)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // OPERACIONES CRUD
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Sincroniza los contactos de la API con la base de datos local.
     * Falla silenciosamente si no hay conexión.
     */
    fun syncContacts() {
        viewModelScope.launch {
            repository.syncWithApi()
        }
    }

    /**
     * Crea un nuevo contacto.
     * Flujo: Room local → SyncAction encolada → SyncWorker en background.
     */
    fun insert(contact: Contact) = viewModelScope.launch(Dispatchers.IO) {
        repository.insert(contact)
    }

    /**
     * Actualiza un contacto existente.
     * Flujo: Room local → SyncAction encolada → SyncWorker en background.
     */
    fun update(contact: Contact) = viewModelScope.launch(Dispatchers.IO) {
        repository.update(contact)
    }

    /**
     * Elimina un contacto.
     * Flujo: Room local → SyncAction DELETE encolada → SyncWorker en background.
     */
    fun delete(contact: Contact) = viewModelScope.launch(Dispatchers.IO) {
        repository.delete(contact)
    }

    /** Alterna la estrellita de favorito de un contacto */
    fun toggleFavorite(contact: Contact) = viewModelScope.launch(Dispatchers.IO) {
        repository.update(contact.copy(isFavorite = !contact.isFavorite))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// FACTORY
// ─────────────────────────────────────────────────────────────────────────────

class ContactViewModelFactory(
    private val repository: ContactRepository,
    private val context: Context
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ContactViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ContactViewModel(repository, context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
