package com.clickwise.backupsecretary

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.clickwise.backupsecretary.databinding.ActivityMainBinding
import com.clickwise.backupsecretary.model.Contact
import com.clickwise.backupsecretary.model.Lead
import com.clickwise.backupsecretary.model.LeadStatusRequest
import com.clickwise.backupsecretary.network.RetrofitClient
import com.clickwise.backupsecretary.ui.ContactsAdapter
import com.clickwise.backupsecretary.ui.LEAD_STATUSES
import com.clickwise.backupsecretary.ui.LeadsAdapter
import com.clickwise.backupsecretary.ui.contactControlRequest
import com.clickwise.backupsecretary.ui.leadStatusLabel
import com.clickwise.backupsecretary.ui.sortContacts
import com.clickwise.backupsecretary.util.TokenManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.text.DateFormat
import java.util.Date

class MainActivity : AppCompatActivity() {

    private companion object {
        const val PAGE_SIZE = 20
        const val HEALTH_EVERY_MS = 30_000L
        const val HEALTH_TIMEOUT_MS = 10_000L
        const val LEADS = 0
        const val CONTACTS = 1
    }

    private lateinit var binding: ActivityMainBinding
    private val leadsAdapter = LeadsAdapter { showStatusDialog(it) }
    private val contactsAdapter = ContactsAdapter { toggleBot(it) }

    private var tab = LEADS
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
        binding.tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(t: TabLayout.Tab) {
                tab = t.position
                binding.rvItems.adapter = if (tab == LEADS) leadsAdapter else contactsAdapter
                if (tab == CONTACTS && !contactsLoaded && !contactsLoading) loadContacts()
                render()
            }
            override fun onTabUnselected(t: TabLayout.Tab) {}
            override fun onTabReselected(t: TabLayout.Tab) {}
        })

        if (savedInstanceState == null && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        // Chequeo de salud al abrir y cada 30 s mientras la pantalla está visible
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    checkHealth()
                    delay(HEALTH_EVERY_MS)
                }
            }
        }
        loadLeads(reset = true)
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch { bearer() }
    }

    /** Bearer del access token; sin token manda al login y devuelve null. */
    private suspend fun bearer(): String? {
        val t = TokenManager.getAccessToken(applicationContext)
        if (t.isNullOrEmpty()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return null
        }
        return TokenManager.bearerToken(t)
    }

    private fun reload() {
        if (tab == LEADS) loadLeads(reset = true) else loadContacts()
    }

    // ---------- Estado del backend ----------

    private suspend fun checkHealth() {
        val response = withTimeoutOrNull(HEALTH_TIMEOUT_MS) {
            try { RetrofitClient.api.getHealth() } catch (e: Exception) { null }
        }
        val ok = response?.isSuccessful == true
        val health = response?.body()
        binding.tvHealthStatus.setText(
            when {
                response == null -> R.string.health_no_response
                ok -> R.string.health_ok
                else -> R.string.health_problems
            }
        )
        binding.viewHealthDot.backgroundTintList = ColorStateList.valueOf(
            getColor(
                when {
                    response == null -> R.color.status_unknown
                    ok -> R.color.status_ok
                    else -> R.color.status_error
                }
            )
        )
        binding.tvPostgres.text = getString(R.string.postgres_fmt, dbLabel(health?.postgres))
        binding.tvMongo.text = getString(R.string.mongo_fmt, dbLabel(health?.mongo))
        binding.tvLastCheck.text = getString(
            R.string.last_check_fmt, DateFormat.getTimeInstance().format(Date())
        )
    }

    private fun dbLabel(value: String?) = getString(
        when {
            value == null -> R.string.db_unknown
            value == "ok" -> R.string.db_ok
            else -> R.string.db_error
        }
    )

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
            else -> super.onOptionsItemSelected(item)
        }
    }
}
