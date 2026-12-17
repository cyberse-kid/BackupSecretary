package com.clickwise.backupsecretary.ui

import com.clickwise.backupsecretary.model.Contact
import com.clickwise.backupsecretary.model.ContactControlRequest

val LEAD_STATUSES = listOf("lead_captured", "contacted", "in_progress", "closed", "lost")

fun leadStatusLabel(status: String) = when (status) {
    "lead_captured" -> "Nuevo"
    "contacted" -> "Contactado"
    "in_progress" -> "En curso"
    "closed" -> "Cerrado"
    "lost" -> "Perdido"
    else -> status
}

// Pausados primero; sortedBy es estable, el resto conserva el orden del backend
fun sortContacts(contacts: List<Contact>) = contacts.sortedByDescending { it.paused }

fun contactDisplayName(c: Contact) =
    c.sender_name?.takeIf { it.isNotBlank() } ?: c.sender_phone?.takeIf { it.isNotBlank() } ?: "Sin nombre"

// Teléfono si lo hay; si no, nombre; null si no hay ninguno
fun contactControlRequest(c: Contact): ContactControlRequest? = when {
    !c.sender_phone.isNullOrBlank() -> ContactControlRequest(contact_phone = c.sender_phone)
    !c.sender_name.isNullOrBlank() -> ContactControlRequest(contact_name = c.sender_name)
    else -> null
}
