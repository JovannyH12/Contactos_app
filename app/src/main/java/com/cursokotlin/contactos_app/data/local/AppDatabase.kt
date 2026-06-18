package com.cursokotlin.contactos_app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.cursokotlin.contactos_app.data.model.Contact
import com.cursokotlin.contactos_app.data.model.SyncAction
import com.cursokotlin.contactos_app.data.local.dao.ContactDao
import com.cursokotlin.contactos_app.data.local.dao.SyncActionDao


/**
 * Base de datos Room local del dispositivo.
 *
 * Versión 7: se agrega la tabla sync_actions para la cola de sincronización offline.
 *
 * Entidades:
 * - Contact      → tabla de contactos
 * - SyncAction   → cola de operaciones pendientes de sincronizar con la API
 */
@Database(
    entities = [Contact::class, SyncAction::class],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    /** DAO para operaciones CRUD de contactos */
    abstract fun contactDao(): ContactDao

    /** DAO para la cola de sincronización */
    abstract fun syncActionDao(): SyncActionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Singleton: garantiza que solo exista una instancia de la base de datos.
         * fallbackToDestructiveMigration borra y recrea si cambia la versión.
         */
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "contact_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
