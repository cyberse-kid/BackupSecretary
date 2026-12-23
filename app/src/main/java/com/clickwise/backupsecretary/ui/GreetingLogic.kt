package com.clickwise.backupsecretary.ui

import com.google.gson.Gson
import java.util.Base64

data class SessionClaims(val username: String?, val tenant_name: String?)

/** Datos de la sesión que vienen dentro del JWT; null si no se puede leer. */
fun sessionClaims(token: String?): SessionClaims? = try {
    Gson().fromJson(String(Base64.getUrlDecoder().decode(token!!.split(".")[1])), SessionClaims::class.java)
} catch (_: Exception) { null }

/** Mismos saludos que la web; `hour` en hora de Chile. */
fun greeting(name: String, hour: Int): String {
    val who = name.replaceFirstChar { it.uppercase() }
    val comma = if (who.isEmpty()) "" else ", $who"
    if (hour < 4) return "Hola trasnochador$comma 🦉"
    if (hour < 6) return "Hola madrugador$comma 🌅"
    val part = if (hour < 12) "buenos días" else if (hour < 20) "buenas tardes" else "buenas noches"
    return if (who.isEmpty()) "Hola, $part" else "Hola $who, $part"
}
