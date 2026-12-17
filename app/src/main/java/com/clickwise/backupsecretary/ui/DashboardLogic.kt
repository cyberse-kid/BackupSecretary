package com.clickwise.backupsecretary.ui

import com.clickwise.backupsecretary.model.DailyPoint
import java.util.Locale

private val ES = Locale.forLanguageTag("es")

/** 0..1 -> "12,5%" (fuera de rango se recorta). */
fun conversionText(rate: Double) = String.format(ES, "%.1f%%", rate.coerceIn(0.0, 1.0) * 100)

fun planLabel(plan: String) = if (plan == "agente") "Plan Agente IA" else "Plan Básico"

/** Ordena por fecha, descarta fechas vacías, evita negativos y deja solo los últimos [days]. */
fun normalizeDaily(daily: List<DailyPoint>, days: Int) = daily
    .filter { it.date.isNotBlank() }
    .sortedBy { it.date }
    .map { it.copy(messages = maxOf(0, it.messages), leads = maxOf(0, it.leads)) }
    .takeLast(maxOf(1, days))

/** Máximo para escalar el eje; nunca 0 para no dividir por cero. */
fun chartMax(daily: List<DailyPoint>) = maxOf(1, daily.maxOfOrNull { maxOf(it.messages, it.leads) } ?: 0)

/** "2026-12-17" -> "17/12". */
fun dateLabel(date: String): String {
    val p = date.split("-")
    return if (p.size == 3) "${p[2]}/${p[1]}" else date
}

/** Cada cuántas barras se muestra una etiqueta para que quepan [maxLabels]. */
fun labelStep(count: Int, maxLabels: Int): Int {
    val m = maxOf(1, maxLabels)
    return maxOf(1, (count + m - 1) / m)
}

/** Estados en orden fijo, con 0 si el backend no los envía. */
fun statusCounts(byStatus: Map<String, Int>) = LEAD_STATUSES.map { it to maxOf(0, byStatus[it] ?: 0) }

fun chartSummary(daily: List<DailyPoint>) =
    "Gráfico de barras de mensajes y leads por día: ${daily.sumOf { it.messages }} mensajes y " +
        "${daily.sumOf { it.leads }} leads en ${daily.size} días"
