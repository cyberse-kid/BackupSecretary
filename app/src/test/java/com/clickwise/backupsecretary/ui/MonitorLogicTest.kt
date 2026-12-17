package com.clickwise.backupsecretary.ui

import com.clickwise.backupsecretary.model.Contact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonitorLogicTest {

    private fun contact(id: String, phone: String? = null, name: String? = null, paused: Boolean = false) =
        Contact(id, phone, name, null, false, 1, null, paused)

    @Test fun statusLabels() {
        assertEquals(
            listOf("Nuevo", "Contactado", "En curso", "Cerrado", "Perdido"),
            LEAD_STATUSES.map { leadStatusLabel(it) }
        )
        assertEquals("otro", leadStatusLabel("otro"))
    }

    @Test fun pausedFirstKeepingOrder() {
        val sorted = sortContacts(listOf(contact("a"), contact("b", paused = true), contact("c"), contact("d", paused = true)))
        assertEquals(listOf("b", "d", "a", "c"), sorted.map { it.session_id })
    }

    @Test fun displayNameFallsBackToPhone() {
        assertEquals("Ana", contactDisplayName(contact("a", "123", "Ana")))
        assertEquals("123", contactDisplayName(contact("a", "123", " ")))
        assertEquals("Sin nombre", contactDisplayName(contact("a")))
    }

    @Test fun controlRequestPrefersPhone() {
        assertEquals("123", contactControlRequest(contact("a", "123", "Ana"))?.contact_phone)
        assertEquals("Ana", contactControlRequest(contact("a", null, "Ana"))?.contact_name)
        assertNull(contactControlRequest(contact("a")))
    }
}
