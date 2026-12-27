package com.clickwise.backupsecretary

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.GestureDetector
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.GridLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.clickwise.backupsecretary.databinding.ActivityMainBinding
import com.clickwise.backupsecretary.databinding.DialogChangePasswordBinding
import com.clickwise.backupsecretary.databinding.ItemKpiBinding
import com.clickwise.backupsecretary.databinding.ItemStatusBarBinding
import com.clickwise.backupsecretary.model.ChangePasswordRequest
import com.clickwise.backupsecretary.model.Contact
import com.clickwise.backupsecretary.model.DetailResponse
import com.clickwise.backupsecretary.model.Dashboard
import com.clickwise.backupsecretary.model.DeviceTokenRequest
import com.clickwise.backupsecretary.model.Lead
import com.clickwise.backupsecretary.model.LeadStatusRequest
import com.clickwise.backupsecretary.network.RetrofitClient
import com.clickwise.backupsecretary.ui.AgendaFragment
import com.clickwise.backupsecretary.ui.AgentFragment
import com.clickwise.backupsecretary.ui.CHILE
import com.clickwise.backupsecretary.ui.ContactsAdapter
import com.clickwise.backupsecretary.ui.LEAD_STATUSES
import com.clickwise.backupsecretary.ui.LeadsAdapter
import com.clickwise.backupsecretary.ui.chileToday
import com.clickwise.backupsecretary.ui.contactControlRequest
import com.clickwise.backupsecretary.ui.dayTitle
import com.clickwise.backupsecretary.ui.greeting
import com.clickwise.backupsecretary.ui.sessionClaims
import com.clickwise.backupsecretary.ui.validatePasswordChange
import com.google.gson.Gson
import com.clickwise.backupsecretary.ui.conversionText
import com.clickwise.backupsecretary.ui.normalizeDaily
import com.clickwise.backupsecretary.ui.planLabel
import com.clickwise.backupsecretary.ui.statusCounts
import com.clickwise.backupsecretary.ui.leadStatusLabel
import com.clickwise.backupsecretary.ui.sortContacts
import com.clickwise.backupsecretary.util.TokenManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import retrofit2.Response
import java.time.LocalTime
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private companion object {
        const val PAGE_SIZE = 20
        const val DASHBOARD = 0
        const val AGENDA = 1
        const val AGENT = 2
        const val LEADS = 3
        const val CONTACTS = 4
    }

    private lateinit var binding: ActivityMainBinding
    private val leadsAdapter = LeadsAdapter { showStatusDialog(it) }
    private val contactsAdapter = ContactsAdapter { toggleBot(it) }

    private var tab = DASHBOARD
    private var dashboard: Dashboard? = null
    private var dashDays = 30
    private var dashFailed = false
    private var dashJob: Job? = null
    private val leads = mutableListOf<Lead>()
    private var leadsPage = 0
    private var leadsMore = false
    private var leadsLoaded = false
    private var leadsLoading = false
    private var leadsFailed = false
    private var contacts = listOf<Contact>()
    private var contactsLoaded = false
    private var contactsLoading = false
    private var contactsFailed = false

    private val pendingContacts = mutableSetOf<String>()
    private val pendingLeads = mutableSetOf<String>()

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) compactHeader()

        binding.rvItems.layoutManager = LinearLayoutManager(this)
        binding.rvItems.adapter = leadsAdapter
        binding.rvItems.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                val lm = rv.layoutManager as LinearLayoutManager
                if (tab == LEADS && dy > 0 && leadsMore && lm.findLastVisibleItemPosition() >= leadsAdapter.itemCount - 3) {
                    loadLeads(reset = false)
                }
            }
        })
        binding.swipeRefresh.setOnRefreshListener { reload() }
        // El hijo de SwipeRefresh es un FrameLayout: hay que indicarle cuál lista está activa
        binding.swipeRefresh.setOnChildScrollUpCallback { _, _ ->
            if (tab == DASHBOARD) binding.scrollDashboard.canScrollVertically(-1)
            else binding.rvItems.canScrollVertically(-1)
        }
        binding.toggleDays.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            val days = when (id) { R.id.btnDays7 -> 7; R.id.btnDays90 -> 90; else -> 30 }
            if (days != dashDays) {
                dashDays = days
                loadDashboard()
            }
        }
        binding.tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(t: TabLayout.Tab) {
                tab = t.position
                binding.rvItems.adapter = if (tab == CONTACTS) contactsAdapter else leadsAdapter
                val screen = when (tab) {
                    AGENDA -> AgendaFragment()
                    AGENT -> AgentFragment()
                    else -> null
                }
                if (screen != null) supportFragmentManager.beginTransaction().replace(R.id.screen, screen).commit()
                if (tab == LEADS && !leadsLoaded && !leadsLoading) loadLeads(reset = true)
                if (tab == CONTACTS && !contactsLoaded && !contactsLoading) loadContacts()
                render()
            }
            override fun onTabUnselected(t: TabLayout.Tab) {}
            override fun onTabReselected(t: TabLayout.Tab) {}
        })
        // Al tocar un aviso de cita se abre la agenda; si no, la pestaña que estaba antes de girar la pantalla
        val start = savedInstanceState?.getInt("tab")
            ?: if (intent.getStringExtra("type")?.contains("appointment") == true) AGENDA else DASHBOARD
        binding.tabs.getTabAt(start)?.select()

        if (savedInstanceState == null && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (savedInstanceState == null) registerForPush()

        // El saludo cambia con la hora mientras la pantalla está visible
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    showGreeting()
                    delay(60_000)
                }
            }
        }
        loadDashboard()
    }

    override fun onStart() {
        super.onStart()
        UpdateActivity.openIfNeeded(this)
    }

    // ---------- Deslizar entre pestañas ----------

    private val swipes by lazy {
        GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (e1 == null) return false
                val bar = Rect().also { binding.tabs.getGlobalVisibleRect(it) }
                if (bar.contains(e1.x.toInt(), e1.y.toInt())) return false // la barra de pestañas se desplaza sola
                val dx = e2.x - e1.x
                if (abs(dx) < 64 * resources.displayMetrics.density || abs(dx) < 2 * abs(e2.y - e1.y)) return false
                val next = binding.tabs.getTabAt(tab + if (dx < 0) 1 else -1) ?: return false
                next.select()
                return true
            }
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // Si fue un deslizamiento, lo que quedó bajo el dedo no debe recibir el toque
        if (swipes.onTouchEvent(ev)) ev.action = MotionEvent.ACTION_CANCEL
        return super.dispatchTouchEvent(ev)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", tab)
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch { bearer() }
    }

    /** Bearer del access token; sin token manda al login y devuelve null. */
    suspend fun bearer(): String? {
        val t = TokenManager.getAccessToken(applicationContext)
        if (t.isNullOrEmpty()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return null
        }
        return TokenManager.bearerToken(t)
    }

    /** Motivo del error que da el backend (`detail`), o un texto general. */
    fun errorText(r: Response<*>): String = try {
        Gson().fromJson(r.errorBody()?.string(), DetailResponse::class.java)?.detail
    } catch (_: Exception) { null } ?: getString(R.string.error_action)

    private fun reload() {
        when (tab) {
            DASHBOARD -> loadDashboard()
            LEADS -> loadLeads(reset = true)
            else -> loadContacts()
        }
    }

    /** En cada apertura y no solo al entrar: así también se recupera un registro que falló. */
    private fun registerForPush() {
        FirebaseMessaging.getInstance().token.addOnSuccessListener { fcm ->
            lifecycleScope.launch {
                try {
                    val r = RetrofitClient.api.registerDevice(bearer() ?: return@launch, DeviceTokenRequest(fcm))
                    if (!r.isSuccessful) Log.w("Push", "Registro para avisos rechazado: ${r.code()}")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("Push", "No se pudo registrar para avisos", e)
                }
            }
        }
    }

    /** En horizontal hay poco alto: Bit, las pestañas y el menú comparten una sola fila. */
    private fun compactHeader() {
        supportActionBar?.setDisplayShowTitleEnabled(false)
        binding.toolbar.logo = null
        binding.greetingRow.visibility = View.GONE
        binding.greetingRow.removeView(binding.bit)
        (binding.tabs.parent as ViewGroup).removeView(binding.tabs)
        val side = (44 * resources.displayMetrics.density).toInt()
        binding.toolbar.addView(binding.bit, Toolbar.LayoutParams(side, side))
        binding.toolbar.addView(binding.tabs, Toolbar.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    // ---------- Saludo ----------

    private suspend fun showGreeting() {
        val claims = sessionClaims(TokenManager.getAccessToken(applicationContext))
        binding.tvGreeting.text = greeting(claims?.username.orEmpty(), LocalTime.now(CHILE).hour)
        binding.tvToday.text = listOfNotNull(claims?.tenant_name?.ifBlank { null }, dayTitle(chileToday())).joinToString(" · ")
    }

    // ---------- Dashboard ----------

    private fun loadDashboard() {
        dashJob?.cancel() // un cambio de rango cancela la carga anterior
        dashJob = lifecycleScope.launch {
            try {
                val bearer = bearer() ?: return@launch
                val r = RetrofitClient.api.getDashboard(bearer, dashDays)
                val body = r.body()
                if (r.isSuccessful && body != null) {
                    dashboard = body
                    dashFailed = false
                } else {
                    onLoadError(r.code(), dashboard != null) { dashFailed = true }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onLoadError(null, dashboard != null) { dashFailed = true }
            }
            binding.swipeRefresh.isRefreshing = false
            renderDashboard()
            render()
        }
    }

    private fun renderDashboard() {
        val d = dashboard
        val shown = if (d == null) View.GONE else View.VISIBLE
        binding.tvPlan.visibility = shown
        binding.cardChart.visibility = shown
        binding.cardStatus.visibility = shown
        binding.gridKpis.removeAllViews()
        binding.listStatus.removeAllViews()
        if (d == null) return

        binding.tvPlan.text = planLabel(d.plan)
        val t = d.totals
        listOf(
            R.string.kpi_messages to t.messages.toString(),
            R.string.kpi_conversations to t.conversations.toString(),
            R.string.kpi_leads to t.leads.toString(),
            R.string.kpi_conversion to conversionText(t.conversion_rate),
            R.string.kpi_calls to t.calls_requested.toString(),
            R.string.kpi_handoffs to t.handoffs.toString(),
            R.string.kpi_paused to t.paused_now.toString()
        ).forEach { (label, value) ->
            val k = ItemKpiBinding.inflate(layoutInflater, binding.gridKpis, false)
            k.tvLabel.setText(label)
            k.tvValue.text = value
            // Columna con peso igual para que ambas tarjetas midan lo mismo
            k.root.layoutParams = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)
            ).apply { width = 0; (4 * resources.displayMetrics.density).toInt().let { setMargins(it, it, it, it) } }
            binding.gridKpis.addView(k.root)
        }

        binding.barChart.setData(normalizeDaily(d.daily, d.days))

        val counts = statusCounts(d.leads_by_status)
        val max = maxOf(1, counts.maxOf { it.second })
        counts.forEach { (status, n) ->
            val b = ItemStatusBarBinding.inflate(layoutInflater, binding.listStatus, false)
            b.tvName.text = leadStatusLabel(status)
            b.tvCount.text = n.toString()
            b.progress.progress = n * 100 / max
            binding.listStatus.addView(b.root)
        }
    }

    // ---------- Leads ----------

    private fun loadLeads(reset: Boolean) {
        if (leadsLoading) return
        leadsLoading = true
        lifecycleScope.launch {
            try {
                val bearer = bearer() ?: return@launch
                val page = if (reset) 1 else leadsPage + 1
                val r = RetrofitClient.api.getLeads(bearer, page)
                if (r.isSuccessful) {
                    val results = r.body()?.results.orEmpty()
                    if (reset) leads.clear()
                    leads += results
                    leadsPage = page
                    leadsMore = results.size >= PAGE_SIZE
                    leadsFailed = false
                    leadsLoaded = true
                } else {
                    onLoadError(r.code(), leads.isNotEmpty()) { leadsFailed = true }
                }
            } catch (e: Exception) {
                onLoadError(null, leads.isNotEmpty()) { leadsFailed = true }
            } finally {
                leadsLoading = false
                binding.swipeRefresh.isRefreshing = false
                leadsAdapter.submitList(leads.toList())
                render()
            }
        }
    }

    private fun showStatusDialog(lead: Lead) {
        if (lead._id in pendingLeads) return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.change_status)
            .setSingleChoiceItems(
                LEAD_STATUSES.map { leadStatusLabel(it) }.toTypedArray(),
                LEAD_STATUSES.indexOf(lead.status)
            ) { dialog, which ->
                dialog.dismiss()
                val status = LEAD_STATUSES[which]
                if (status != lead.status) updateStatus(lead, status)
            }
            .show()
    }

    private fun updateStatus(lead: Lead, status: String) {
        pendingLeads += lead._id
        lifecycleScope.launch {
            try {
                val bearer = bearer() ?: return@launch
                val r = RetrofitClient.api.updateLeadStatus(bearer, lead._id, LeadStatusRequest(status))
                if (r.isSuccessful) {
                    val i = leads.indexOfFirst { it._id == lead._id }
                    if (i >= 0) leads[i] = leads[i].copy(status = status)
                    leadsAdapter.submitList(leads.toList())
                } else actionError(r.code())
            } catch (e: Exception) {
                actionError(null)
            } finally {
                pendingLeads -= lead._id
            }
        }
    }

    // ---------- Contactos ----------

    private fun loadContacts() {
        if (contactsLoading) return
        contactsLoading = true
        lifecycleScope.launch {
            try {
                val bearer = bearer() ?: return@launch
                val r = RetrofitClient.api.getContacts(bearer)
                if (r.isSuccessful) {
                    contacts = sortContacts(r.body()?.results.orEmpty())
                    contactsFailed = false
                    contactsLoaded = true
                } else {
                    onLoadError(r.code(), contacts.isNotEmpty()) { contactsFailed = true }
                }
            } catch (e: Exception) {
                onLoadError(null, contacts.isNotEmpty()) { contactsFailed = true }
            } finally {
                contactsLoading = false
                binding.swipeRefresh.isRefreshing = false
                contactsAdapter.submitList(contacts)
                render()
            }
        }
    }

    private fun toggleBot(c: Contact) {
        val request = contactControlRequest(c)
        if (request == null) {
            Snackbar.make(binding.root, R.string.error_no_contact_id, Snackbar.LENGTH_LONG).show()
            return
        }
        if (!pendingContacts.add(c.session_id)) return
        contactsAdapter.setPending(pendingContacts.toSet())
        lifecycleScope.launch {
            try {
                val bearer = bearer() ?: return@launch
                val r = if (c.paused) RetrofitClient.api.resumeContact(bearer, request)
                else RetrofitClient.api.pauseContact(bearer, request)
                if (r.isSuccessful) {
                    contacts = sortContacts(contacts.map {
                        if (it.session_id == c.session_id) it.copy(paused = !c.paused) else it
                    })
                    contactsAdapter.submitList(contacts)
                } else actionError(r.code())
            } catch (e: Exception) {
                actionError(null)
            } finally {
                pendingContacts -= c.session_id
                contactsAdapter.setPending(pendingContacts.toSet())
            }
        }
    }

    // ---------- Comunes ----------

    // Con lista ya cargada el error sale como Snackbar; con lista vacía, como texto en pantalla
    private suspend fun onLoadError(code: Int?, hasItems: Boolean, markFailed: () -> Unit) {
        if (code == 401 && TokenManager.getAccessToken(applicationContext) == null) {
            bearer() // tokens borrados: va al login
            return
        }
        if (hasItems) Snackbar.make(binding.root, R.string.error_load, Snackbar.LENGTH_LONG).show()
        else markFailed()
    }

    private suspend fun actionError(code: Int?) {
        if (code == 401 && TokenManager.getAccessToken(applicationContext) == null) {
            bearer()
            return
        }
        Snackbar.make(binding.root, R.string.error_action, Snackbar.LENGTH_LONG).show()
    }

    // Texto de estado vacío / error de la pestaña actual
    private fun render() {
        val ownScreen = tab == AGENDA || tab == AGENT
        binding.screen.visibility = if (ownScreen) View.VISIBLE else View.GONE
        binding.swipeRefresh.visibility = if (ownScreen) View.GONE else View.VISIBLE
        if (ownScreen) {
            binding.tvEmptyState.visibility = View.GONE
            return
        }
        val isDash = tab == DASHBOARD
        binding.scrollDashboard.visibility = if (isDash) View.VISIBLE else View.GONE
        binding.rvItems.visibility = if (isDash) View.GONE else View.VISIBLE
        if (isDash) {
            val unavailable = dashboard == null && dashFailed
            binding.tvEmptyState.visibility = if (unavailable) View.VISIBLE else View.GONE
            if (unavailable) binding.tvEmptyState.setText(R.string.dashboard_unavailable)
            return
        }
        val isLeads = tab == LEADS
        val empty = if (isLeads) leads.isEmpty() else contacts.isEmpty()
        val loaded = if (isLeads) leadsLoaded else contactsLoaded
        val failed = if (isLeads) leadsFailed else contactsFailed
        val text = when {
            !empty -> null
            failed -> R.string.error_load
            loaded -> if (isLeads) R.string.empty_leads else R.string.empty_contacts
            else -> null
        }
        binding.tvEmptyState.visibility = if (text == null) View.GONE else View.VISIBLE
        text?.let { binding.tvEmptyState.setText(it) }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_logout -> {
                lifecycleScope.launch {
                    TokenManager.clearTokens(applicationContext)
                    startActivity(Intent(this@MainActivity, LoginActivity::class.java))
                    finish()
                }
                true
            }
            R.id.action_change_password -> {
                showChangePasswordDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    // ---------- Cambiar contraseña ----------

    private fun showChangePasswordDialog() {
        val b = DialogChangePasswordBinding.inflate(layoutInflater)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.change_password)
            .setView(b.root)
            .setPositiveButton(R.string.save, null) // click propio abajo: no cerrar si hay error
            .setNegativeButton(R.string.cancel, null)
            .show()
        val save = dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE)
        save.setOnClickListener {
            val current = b.etCurrent.text.toString()
            val new = b.etNew.text.toString()
            val e = validatePasswordChange(current, new, b.etConfirm.text.toString())
            b.tilCurrent.error = e.current
            b.tilNew.error = e.new
            b.tilConfirm.error = e.confirm
            if (!e.ok) return@setOnClickListener
            save.isEnabled = false
            lifecycleScope.launch {
                try {
                    val bearer = bearer() ?: return@launch
                    val r = RetrofitClient.api.changePassword(bearer, ChangePasswordRequest(current, new))
                    if (r.isSuccessful) {
                        dialog.dismiss()
                        Snackbar.make(binding.root, R.string.password_updated, Snackbar.LENGTH_LONG).show()
                    } else if (r.code() == 404) {
                        b.tilCurrent.error = getString(R.string.password_not_available)
                    } else {
                        b.tilCurrent.error = errorText(r)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    b.tilCurrent.error = getString(R.string.password_error)
                } finally {
                    save.isEnabled = true
                }
            }
        }
    }
}
