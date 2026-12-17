package com.clickwise.backupsecretary.ui

const val MIN_PASSWORD_LENGTH = 8

/** Error por campo; null = campo válido. */
data class PasswordErrors(val current: String?, val new: String?, val confirm: String?) {
    val ok get() = current == null && new == null && confirm == null
}

fun validatePasswordChange(current: String, new: String, confirm: String) = PasswordErrors(
    current = if (current.isEmpty()) "Ingresa tu contraseña actual" else null,
    new = when {
        new.isEmpty() -> "Ingresa la nueva contraseña"
        new.length < MIN_PASSWORD_LENGTH -> "Debe tener al menos $MIN_PASSWORD_LENGTH caracteres"
        new == current -> "Debe ser distinta a la actual"
        else -> null
    },
    confirm = when {
        confirm.isEmpty() -> "Confirma la nueva contraseña"
        confirm != new -> "Las contraseñas no coinciden"
        else -> null
    }
)
