package com.clickwise.backupsecretary.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Paint
import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.GridLayout
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.clickwise.backupsecretary.MainActivity
import com.clickwise.backupsecretary.R
import com.clickwise.backupsecretary.databinding.DialogAgendaSettingsBinding
import com.clickwise.backupsecretary.databinding.DialogAppointmentBinding
import com.clickwise.backupsecretary.databinding.FragmentAgendaBinding
import com.clickwise.backupsecretary.databinding.ItemAppointmentBinding
import com.clickwise.backupsecretary.databinding.ItemDayBinding
import com.clickwise.backupsecretary.model.AgendaSettings
import com.clickwise.backupsecretary.model.Appointment
import com.clickwise.backupsecretary.model.AppointmentChange
import com.clickwise.backupsecretary.model.NewAppointment
import com.clickwise.backupsecretary.network.RetrofitClient
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import retrofit2.Response
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.util.Locale

/** Calendario de reuniones y llamadas, en hora de Chile. */
class AgendaFragment : Fragment(R.layout.fragment_agenda) {

    private var binding: FragmentAgendaBinding? = null
    private var month = YearMonth.from(chileToday())
    private var day = chileToday()
    private var items = listOf<Appointment>()
    private var job: Job? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentAgendaBinding.bind(view)
        binding = b
        b.refresh.setOnRefreshListener { load() }
        b.btnPrev.setOnClickListener { goTo(month.minusMonths(1)) }
        b.btnNext.setOnClickListener { goTo(month.plusMonths(1)) }
        b.btnToday.setOnClickListener { goTo(YearMonth.from(chileToday())) }
        b.btnNew.setOnClickListener { showNew() }
        b.btnSettings.setOnClickListener { loadSettings() }
        render()
    }

    override fun onResume() {
        super.onResume()
        load() // al volver a la app pueden haber entrado citas nuevas
    }

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    private fun goTo(target: YearMonth) {
        month = target
        day = chileToday().takeIf { YearMonth.from(it) == target } ?: target.atDay(1)
        items = emptyList()
        render()
        load()
    }

    private fun load() {
        job?.cancel()
        job = viewLifecycleOwner.lifecycleScope.launch {
            val grid = monthGrid(month)
            call({ RetrofitClient.api.getAppointments(it, grid.first().toString(), grid.last().toString()) }) {
                items = it.results
            }
            binding?.refresh?.isRefreshing = false
            render()
        }
    }

    /** Ejecuta la llamada; si falla muestra el motivo que da el backend. Devuelve si resultó. */
    private suspend fun <T> call(request: suspend (String) -> Response<T>, done: (T) -> Unit): Boolean {
        val main = activity as MainActivity
        val error = try {
            val r = request(main.bearer() ?: return false)
            val body = r.body()
            if (r.isSuccessful && body != null) {
                done(body)
                return true
            }
            main.errorText(r)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            getString(R.string.error_action)
        }
        view?.let { Snackbar.make(it, error, Snackbar.LENGTH_LONG).show() }
        return false
    }

    // ---------- Calendario ----------

    private fun render() {
        val b = binding ?: return
        b.tvMonth.text = monthTitle(month)
        b.tvDay.text = dayTitle(day)
        val byDay = items.filter { it.status != "cancelada" }.groupBy { it.starts_at.take(10) }
        b.gridDays.removeAllViews()
        monthGrid(month).forEach { d ->
            val count = byDay[d.toString()].orEmpty().size
            val v = ItemDayBinding.inflate(layoutInflater, b.gridDays, false)
            v.tvNum.text = d.dayOfMonth.toString()
            v.tvNum.setTextColor(requireContext().getColor(if (d == chileToday()) R.color.accent else R.color.text_primary))
            v.tvCount.text = if (count > 0) count.toString() else ""
            v.tvCount.visibility = if (count > 0) View.VISIBLE else View.INVISIBLE
            v.root.alpha = if (YearMonth.from(d) == month) 1f else 0.4f
            v.root.isSelected = d == day
            v.root.contentDescription = "${dayTitle(d)}, " + resources.getQuantityString(R.plurals.appointments, count, count)
            v.root.layoutParams = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)
            ).apply { width = 0 }
            v.root.setOnClickListener { day = d; render() }
            b.gridDays.addView(v.root)
        }

        b.listDay.removeAllViews()
        val today = items.filter { it.starts_at.startsWith(day.toString()) }
        b.tvEmptyDay.visibility = if (today.isEmpty()) View.VISIBLE else View.GONE
        today.forEach { a ->
            val v = ItemAppointmentBinding.inflate(layoutInflater, b.listDay, false)
            v.tvTime.text = getString(R.string.time_range_fmt, a.starts_at.substring(11, 16), a.ends_at.substring(11, 16))
            v.tvState.setText(
                when (a.status) {
                    "realizada" -> R.string.appointment_done
                    "cancelada" -> R.string.appointment_cancelled
                    else -> R.string.appointment_active
                }
            )
            v.tvTitle.text = title(a)
            if (a.status == "cancelada") v.tvTitle.paintFlags = v.tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            v.tvDetail.showIf(
                listOf(
                    a.contact_phone, a.reason,
                    getString(if (a.source == "agente") R.string.by_agent else R.string.by_hand)
                ).filter { !it.isNullOrBlank() }.joinToString("\n")
            )
            if (a.status == "agendada") v.root.setOnClickListener { showActions(a) }
            b.listDay.addView(v.root)
        }
    }

    private fun title(a: Appointment) = getString(
        if (a.kind == "llamada") R.string.call_with_fmt else R.string.meeting_with_fmt,
        a.contact_name?.ifBlank { null } ?: a.contact_phone?.ifBlank { null } ?: "cliente"
    )

    // ---------- Crear y cambiar ----------

    private fun showActions(a: Appointment) {
        val options = arrayOf(R.string.mark_done, R.string.change_time, R.string.cancel_appointment)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title(a))
            .setItems(options.map { getString(it) }.toTypedArray()) { _, which ->
                when (options[which]) {
                    R.string.mark_done -> change(a, AppointmentChange(status = "realizada"))
                    R.string.change_time -> pickDateTime(LocalDate.parse(a.starts_at.take(10)), a.starts_at.substring(11, 16)) { d, t ->
                        change(a, AppointmentChange(starts_at = "${d}T$t"), d)
                    }
                    else -> MaterialAlertDialogBuilder(requireContext())
                        .setMessage(getString(R.string.confirm_cancel_fmt, title(a)))
                        .setPositiveButton(R.string.cancel_appointment) { _, _ -> change(a, AppointmentChange(status = "cancelada")) }
                        .setNegativeButton(R.string.go_back, null)
                        .show()
                }
            }
            .show()
    }

    private fun change(a: Appointment, change: AppointmentChange, goToDay: LocalDate = day) {
        viewLifecycleOwner.lifecycleScope.launch {
            if (call({ RetrofitClient.api.updateAppointment(it, a.id, change) }) {}) showDay(goToDay)
        }
    }

    private fun showDay(d: LocalDate) {
        day = d
        month = YearMonth.from(d)
        load()
    }

    private fun pickTime(current: String, done: (String) -> Unit) {
        val t = LocalTime.parse(current)
        TimePickerDialog(requireContext(), { _, h, m -> done(String.format(Locale.ROOT, "%02d:%02d", h, m)) }, t.hour, t.minute, true).show()
    }

    private fun pickDate(date: LocalDate, done: (LocalDate) -> Unit) {
        DatePickerDialog(requireContext(), { _, y, m, d -> done(LocalDate.of(y, m + 1, d)) },
            date.year, date.monthValue - 1, date.dayOfMonth).show()
    }

    private fun pickDateTime(date: LocalDate, time: String, done: (LocalDate, String) -> Unit) =
        pickDate(date) { d -> pickTime(time) { done(d, it) } }

    /** Diálogo que no se cierra hasta que [onSave] termine bien. */
    private fun formDialog(titleRes: Int, view: View, onSave: suspend () -> Boolean) {
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(titleRes).setView(view)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.go_back, null)
            .show()
        val save = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        save.setOnClickListener {
            save.isEnabled = false
            viewLifecycleOwner.lifecycleScope.launch {
                try { if (onSave()) dialog.dismiss() } finally { save.isEnabled = true }
            }
        }
    }

    private fun showNew() {
        val b = DialogAppointmentBinding.inflate(layoutInflater)
        // Hoy se propone la próxima hora en punto (a las 23 ya es mañana); otro día, las 10:00
        val next = LocalDateTime.now(CHILE).plusHours(1)
        var date = maxOf(day, next.toLocalDate())
        var time = if (date == next.toLocalDate()) String.format(Locale.ROOT, "%02d:00", next.hour) else "10:00"
        fun label() { b.btnWhen.text = getString(R.string.when_fmt, dayTitle(date), time) }
        label()
        b.btnWhen.setOnClickListener { pickDateTime(date, time) { d, t -> date = d; time = t; label() } }
        formDialog(R.string.new_appointment, b.root) {
            val name = b.etName.text.toString().trim()
            b.tilName.error = if (name.isEmpty()) getString(R.string.name_required) else null
            name.isNotEmpty() && call({
                RetrofitClient.api.createAppointment(it, NewAppointment(
                    "${date}T$time", if (b.rbCall.isChecked) "llamada" else "reunion",
                    name, b.etPhone.text.toString().trim(), b.etReason.text.toString().trim()
                ))
            }) { showDay(date) }
        }
    }

    // ---------- Horario ----------

    private fun loadSettings() {
        viewLifecycleOwner.lifecycleScope.launch {
            call({ RetrofitClient.api.getAgendaSettings(it) }) { showSettings(it) }
        }
    }

    private fun showSettings(s: AgendaSettings) {
        val b = DialogAgendaSettingsBinding.inflate(layoutInflater)
        var start = s.start
        var end = s.end
        fun labels() {
            b.btnStart.text = getString(R.string.from_fmt, start)
            b.btnEnd.text = getString(R.string.to_fmt, end)
        }
        labels()
        b.swEnabled.isChecked = s.enabled
        val boxes = resources.getStringArray(R.array.week_days).mapIndexed { i, name ->
            CheckBox(requireContext()).apply {
                text = name
                isChecked = i + 1 in s.days
                b.gridWeek.addView(this)
            }
        }
        b.btnStart.setOnClickListener { pickTime(start) { start = it; labels() } }
        b.btnEnd.setOnClickListener { pickTime(end) { end = it; labels() } }
        b.etDuration.setText(s.duration.toString())
        b.etReminder.setText(s.reminder_minutes.toString())
        b.swHolidays.visibility = if (s.holidays_off == null) View.GONE else View.VISIBLE
        b.swHolidays.isChecked = s.holidays_off == true
        b.groupBlocked.visibility = if (s.blocked_dates == null) View.GONE else View.VISIBLE
        val blocked = s.blocked_dates.orEmpty().toSortedSet()
        fun chips() {
            b.chipsBlocked.removeAllViews()
            blocked.forEach { d ->
                b.chipsBlocked.addView(Chip(requireContext()).apply {
                    text = dayTitle(LocalDate.parse(d))
                    isCloseIconVisible = true
                    closeIconContentDescription = getString(R.string.unblock_fmt, text)
                    setOnCloseIconClickListener { blocked.remove(d); chips() }
                })
            }
        }
        chips()
        b.btnBlock.setOnClickListener { pickDate(chileToday()) { blocked.add(it.toString()); chips() } }
        formDialog(R.string.agenda_hours, b.root) {
            call({
                RetrofitClient.api.saveAgendaSettings(it, AgendaSettings(
                    b.swEnabled.isChecked, boxes.indices.filter { i -> boxes[i].isChecked }.map { i -> i + 1 },
                    start, end, b.etDuration.text.toString().toIntOrNull() ?: 0,
                    b.etReminder.text.toString().toIntOrNull() ?: 0,
                    s.holidays_off?.let { b.swHolidays.isChecked }, s.blocked_dates?.let { blocked.toList() }
                ))
            }) { view?.let { v -> Snackbar.make(v, R.string.hours_saved, Snackbar.LENGTH_SHORT).show() } }
        }
    }
}
