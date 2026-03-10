package com.example.contactos_app.ui.validation

import android.util.Patterns

object ContactValidator {
    private val EMAIL_PATTERN = Patterns.EMAIL_ADDRESS

    fun validateContact(
        name: String,
        phone: String,
        email: String
    ): ValidationResult {
        val errors = mutableMapOf<String, String>()

        if (name.isBlank()) {
            errors["name"] = "El nombre es requerido"
        } else if (name.any { it.isDigit() }) {
            errors["name"] = "El nombre no puede contener números"
        }

        if (phone.isBlank()) {
            errors["phone"] = "El teléfono es requerido"
        } else if (phone.length != 10 || phone.any { !it.isDigit() }) {
            errors["phone"] = "El teléfono debe tener exactamente 10 dígitos numéricos"
        }

        if (email.isNotEmpty() && !EMAIL_PATTERN.matcher(email).matches()) {
            errors["email"] = "El email no es válido"
        }

        return if (errors.isEmpty()) {
            ValidationResult.Success
        } else {
            ValidationResult.Errors(errors)
        }
    }
}
