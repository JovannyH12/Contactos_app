package com.example.contactos_app.ui.validation

sealed class ValidationResult {
    object Success : ValidationResult()
    data class Errors(val fieldErrors: Map<String, String>) : ValidationResult()
}
