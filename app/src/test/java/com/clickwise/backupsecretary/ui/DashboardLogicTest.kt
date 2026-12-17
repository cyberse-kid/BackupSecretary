package com.clickwise.backupsecretary.ui

import com.clickwise.backupsecretary.model.DailyPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardLogicTest {

    private fun d(date: String, m: Int = 0, l: Int = 0) = DailyPoint(date, m, l)

    @Test fun conversion() {
        assertEquals("12,5%", conversionText(0.125))
        assertEquals("100,0%", conversionText(3.0))
        assertEquals("0,0%", conversionText(-1.0))
    }

    @Test fun plan() {
        assertEquals("Plan Agente IA", planLabel("agente"))
        assertEquals("Plan Básico", planLabel("basico"))
    }

    @Test fun normalize() {
        val r = normalizeDaily(listOf(d("2026-01-03", 3), d("2026-01-01", -5, 2), d("", 9), d("2026-01-02", 1)), 2)
        assertEquals(listOf("2026-01-02", "2026-01-03"), r.map { it.date })
        assertEquals(0, normalizeDaily(listOf(d("2026-01-01", -5)), 7)[0].messages)
    }

    @Test fun max() {
        assertEquals(1, chartMax(emptyList()))
        assertEquals(1, chartMax(listOf(d("a", 0, 0))))
        assertEquals(7, chartMax(listOf(d("a", 3, 7), d("b", 5, 1))))
    }

    @Test fun labels() {
        assertEquals("17/12", dateLabel("2026-12-17"))
        assertEquals("x", dateLabel("x"))
        assertEquals(1, labelStep(7, 7))
        assertEquals(5, labelStep(30, 7))
        assertEquals(1, labelStep(0, 0))
    }

    @Test fun statuses() {
        val r = statusCounts(mapOf("closed" to 2, "lost" to -1))
        assertEquals(listOf(0, 0, 0, 2, 0), r.map { it.second })
        assertEquals(LEAD_STATUSES, r.map { it.first })
    }
}
