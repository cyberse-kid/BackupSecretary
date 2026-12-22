package com.clickwise.backupsecretary.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class AgendaLogicTest {
    @Test
    fun calendarioEnSemanasCompletas() {
        val dec = monthGrid(YearMonth.of(2026, 12)) // el 1 es martes y el 31 jueves
        assertEquals(35, dec.size)
        assertEquals(LocalDate.of(2026, 11, 30), dec.first())
        assertEquals(LocalDate.of(2027, 1, 3), dec.last())
        assertEquals(28, monthGrid(YearMonth.of(2027, 2)).size)
    }

    @Test
    fun fechaUtcEnHoraDeChile() {
        assertEquals("22-12-2026 23:30", utcToChile("2026-12-23T02:30:00.123000"))
    }

    @Test
    fun detalleSoloConDatosConValor() {
        assertEquals("interés: tortas", describeArgs(mapOf("interes" to "tortas", "completo" to true)))
        assertEquals("tipo pagina: tienda · monto: 60", describeArgs(mapOf("tipo_pagina" to "tienda", "x" to "", "y" to null, "monto" to 60.0)))
    }
}
