package com.clickwise.backupsecretary.ui

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

val CHILE: ZoneId = ZoneId.of("America/Santiago")
private val ES = Locale.forLanguageTag("es-CL")
private val DATE_TIME = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm", ES)

fun chileToday(): LocalDate = LocalDate.now(CHILE)

/** Semanas completas (lunes a domingo) que cubren el mes. */
fun monthGrid(month: YearMonth): List<LocalDate> {
    val first = month.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val last = month.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    return generateSequence(first) { it.plusDays(1) }.takeWhile { it <= last }.toList()
}

private fun String.capital() = replaceFirstChar { it.titlecase(ES) }

fun monthTitle(month: YearMonth) = month.format(DateTimeFormatter.ofPattern("LLLL yyyy", ES)).capital()

fun dayTitle(day: LocalDate) = day.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES)).capital()

/** Fecha UTC sin zona del backend, en hora de Chile. */
fun utcToChile(iso: String): String = LocalDateTime.parse(iso.take(19))
    .atOffset(ZoneOffset.UTC).atZoneSameInstant(CHILE).format(DATE_TIME)

/** Detalle de una acción del agente: "motivo: precios · fecha: 2026-12-24". Omite lo vacío. */
fun describeArgs(args: Map<String, Any?>) = args
    .filter { (k, v) -> k != "completo" && v != null && v != "" }
    .map { (k, v) -> "${if (k == "interes") "interés" else k.replace('_', ' ')}: ${if (v is Double && v % 1.0 == 0.0) v.toLong() else v}" }
    .joinToString(" · ")

fun actionLabel(kind: String) = when (kind) {
    "llamada" -> "📞 Pidió una llamada"
    "cita" -> "📅 Cita agendada"
    "cancelacion" -> "🚫 Canceló una cita"
    "recordatorio" -> "⏰ Recordatorio"
    "lead" -> "🎯 Registró datos del lead"
    "derivacion" -> "🙋 Derivó a una persona"
    "consulta" -> "🔎 Consultó información"
    "memoria" -> "🧠 Recordó un dato"
    else -> kind
}
