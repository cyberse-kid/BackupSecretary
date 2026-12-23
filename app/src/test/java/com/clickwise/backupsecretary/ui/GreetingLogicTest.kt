package com.clickwise.backupsecretary.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64

class GreetingLogicTest {
    @Test
    fun saludoSegunLaHora() {
        assertEquals("Hola trasnochador, Nicolas 🦉", greeting("nicolas", 0))
        assertEquals("Hola madrugador, Nicolas 🌅", greeting("nicolas", 4))
        assertEquals("Hola Nicolas, buenos días", greeting("nicolas", 6))
        assertEquals("Hola Nicolas, buenas tardes", greeting("nicolas", 12))
        assertEquals("Hola Nicolas, buenas noches", greeting("nicolas", 20))
        assertEquals("Hola, buenas noches", greeting("", 23))
    }

    @Test
    fun datosDeLaSesion() {
        val body = Base64.getUrlEncoder().withoutPadding().encodeToString("""{"username":"ana","tenant_name":"Pastelería Ñuñoa"}""".toByteArray())
        assertEquals(SessionClaims("ana", "Pastelería Ñuñoa"), sessionClaims("x.$body.y"))
        assertNull(sessionClaims("roto"))
        assertNull(sessionClaims(null))
    }
}
