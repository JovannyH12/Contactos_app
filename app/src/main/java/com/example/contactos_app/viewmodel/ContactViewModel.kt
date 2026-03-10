package com.example.contactos_app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.contactos_app.data.Contact
import com.example.contactos_app.data.ContactDatabase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ContactViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = ContactDatabase.getDatabase(application).contactDao()

    val contacts = dao.getAllContacts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun insert(contact: Contact) {
        viewModelScope.launch {
            dao.insert(contact)
        }
    }

    fun update(contact: Contact) {
        viewModelScope.launch {
            dao.update(contact)
        }
    }

    fun delete(contact: Contact) {
        viewModelScope.launch {
            dao.delete(contact)
        }
    }

    suspend fun getContactById(id: Int): Contact? {
        return dao.getContactById(id)
    }
}
