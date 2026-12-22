package com.clickwise.backupsecretary.ui

import android.os.Bundle
import android.view.View
import android.widget.GridLayout
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.clickwise.backupsecretary.MainActivity
import com.clickwise.backupsecretary.R
import com.clickwise.backupsecretary.databinding.FragmentAgentBinding
import com.clickwise.backupsecretary.databinding.ItemAgentBinding
import com.clickwise.backupsecretary.databinding.ItemKpiBinding
import com.clickwise.backupsecretary.model.AgentActivity
import com.clickwise.backupsecretary.network.RetrofitClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Lo que hizo el agente: contadores que filtran la lista. */
class AgentFragment : Fragment(R.layout.fragment_agent) {

    private companion object {
        val KINDS = listOf(
            "llamada" to R.string.agent_calls, "cita" to R.string.agent_appointments,
            "recordatorio" to R.string.agent_reminders, "lead" to R.string.agent_leads,
            "derivacion" to R.string.agent_handoffs, "mensaje" to R.string.agent_messages
        )
    }

    private var binding: FragmentAgentBinding? = null
    private var days = 30
    private var kind = "llamada"
    private var data: AgentActivity? = null
    private var job: Job? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentAgentBinding.bind(view)
        binding = b
        b.refresh.setOnRefreshListener { load() }
        b.toggleDays.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            days = when (id) { R.id.btnAgent7 -> 7; R.id.btnAgent90 -> 90; else -> 30 }
            load()
        }
        load()
    }

    override fun onDestroyView() {
        binding = null
        super.onDestroyView()
    }

    private fun load() {
        job?.cancel() // un filtro nuevo reemplaza la carga anterior
        job = viewLifecycleOwner.lifecycleScope.launch {
            val main = activity as MainActivity
            val error = try {
                val bearer = main.bearer() ?: return@launch
                val r = RetrofitClient.api.getAgentActivity(bearer, days, kind)
                if (r.isSuccessful) {
                    data = r.body()
                    null
                } else main.errorText(r)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                getString(R.string.error_load)
            }
            render(error)
        }
    }

    private fun render(error: String?) {
        val b = binding ?: return
        b.refresh.isRefreshing = false
        b.gridAgent.removeAllViews()
        b.listAgent.removeAllViews()
        KINDS.forEach { (id, label) ->
            val k = ItemKpiBinding.inflate(layoutInflater, b.gridAgent, false)
            k.tvLabel.setText(label)
            k.tvValue.text = data?.counts?.get(id)?.toString() ?: "–"
            k.root.isSelected = id == kind
            k.root.setBackgroundResource(R.drawable.bg_card_selectable)
            k.root.layoutParams = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)
            ).apply { width = 0; (4 * resources.displayMetrics.density).toInt().let { setMargins(it, it, it, it) } }
            k.root.setOnClickListener {
                kind = id
                data = data?.copy(results = emptyList()) // no mostrar la lista de otro filtro
                load()
            }
            b.gridAgent.addView(k.root)
        }
        val items = data?.results.orEmpty()
        b.tvAgentState.visibility = if (error == null && items.isNotEmpty()) View.GONE else View.VISIBLE
        b.tvAgentState.text = error ?: getString(R.string.agent_empty)
        if (error != null) return
        items.forEach { i ->
            val v = ItemAgentBinding.inflate(layoutInflater, b.listAgent, false)
            v.tvWho.text = i.sender_name?.ifBlank { null } ?: i.sender_phone?.ifBlank { null } ?: "Sin nombre"
            v.tvWhen.text = utcToChile(i.created_at)
            v.tvActions.showIf(i.actions.joinToString("\n") { a ->
                listOf(actionLabel(a.kind), describeArgs(a.arguments)).filter { it.isNotBlank() }.joinToString(" · ")
            })
            v.tvCustomer.showIf(i.message)
            v.tvReply.showIf(i.reply?.ifBlank { null }?.let { getString(R.string.agent_reply_fmt, it) })
            b.listAgent.addView(v.root)
        }
    }
}
