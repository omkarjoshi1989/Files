package com.gmail.coutdowncalendar

import android.accounts.AccountManager
import android.app.Activity
import android.app.Dialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private val io = Executors.newSingleThreadExecutor()
    private val adapter = EventAdapter()

    private lateinit var txtAccount: TextView
    private lateinit var txtEmpty: TextView
    private lateinit var progress: ProgressBar
    private lateinit var list: ListView

    private var email: String? = null

    private val accountPicker =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val name = if (result.resultCode == Activity.RESULT_OK)
                result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME) else null
            if (name != null) {
                onLoggedIn(name)
            } else if (email == null) {
                Toast.makeText(this, R.string.login_required, Toast.LENGTH_LONG).show()
                showEmpty(getString(R.string.login_required))
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        txtAccount = findViewById(R.id.txtAccount)
        txtEmpty = findViewById(R.id.txtEmpty)
        progress = findViewById(R.id.progress)
        list = findViewById(R.id.listEvents)
        list.adapter = adapter
        txtAccount.setOnClickListener { chooseAccount() }
        findViewById<View>(R.id.btnAdd).setOnClickListener { showAddDialog() }
        findViewById<EditText>(R.id.edtSearch).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                adapter.filter = s?.toString().orEmpty()
            }
        })
        list.setOnItemLongClickListener { _, _, position, _ ->
            showDetails(adapter.getItem(position))
            true
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, 0, bars.right, bars.bottom)
            findViewById<View>(R.id.statusSpacer).layoutParams.height = bars.top
            findViewById<View>(R.id.statusSpacer).requestLayout()
            insets
        }

        email = savedInstanceState?.getString(KEY_EMAIL)
            ?: getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_EMAIL, null)

        val e = email
        if (e == null) chooseAccount() else onLoggedIn(e)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_EMAIL, email)
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdown()
    }

    /** Shows the system picker listing all Google accounts on the device. */
    @Suppress("DEPRECATION")
    private fun chooseAccount() {
        val intent = AccountManager.newChooseAccountIntent(
            null, null, arrayOf("com.google"), null, null, null, null
        )
        try {
            accountPicker.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(this, R.string.no_account, Toast.LENGTH_LONG).show()
            showEmpty(getString(R.string.no_account))
        }
    }

    private fun onLoggedIn(name: String) {
        email = name
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_EMAIL, name).apply()
        txtAccount.text = getString(R.string.signed_in_as, name)
        loadEvents(name)
    }

    private fun showAddDialog() {
        val owner = email ?: run { chooseAccount(); return }
        if (!EventRepository.isConfigured) {
            Toast.makeText(this, R.string.not_configured, Toast.LENGTH_LONG).show()
            return
        }
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_add_event, null)
        val edtName = v.findViewById<EditText>(R.id.edtEventName)
        val edtDate = v.findViewById<EditText>(R.id.edtEventDate)
        edtDate.addTextChangedListener(object : TextWatcher {
            private var before = 0
            private var busy = false
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {
                before = s?.length ?: 0
            }
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (busy || s == null) return
                val digits = s.filter { it.isDigit() }.take(8)
                val typing = s.length > before
                val out = StringBuilder()
                digits.forEachIndexed { i, ch ->
                    if (i == 2 || i == 4) out.append('-')
                    out.append(ch)
                }
                if (typing && (digits.length == 2 || digits.length == 4)) out.append('-')
                if (out.toString() == s.toString()) return
                busy = true
                s.replace(0, s.length, out)
                busy = false
            }
        })
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.add_event)
            .setView(v)
            .setPositiveButton(R.string.add, null)
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = edtName.text.toString().trim()
                val m = Regex("""(\d{2})-(\d{2})-(\d{4})""").matchEntire(edtDate.text.toString().trim())
                val d = m?.groupValues?.get(1)?.toInt() ?: 0
                val mo = m?.groupValues?.get(2)?.toInt() ?: 0
                val y = m?.groupValues?.get(3)?.toInt() ?: 0
                edtName.error = if (name.isEmpty()) getString(R.string.err_name_required) else null
                edtDate.error = if (!EventStats.isValidDate(y, mo, d)) getString(R.string.err_date_invalid) else null
                if (edtName.error != null || edtDate.error != null) return@setOnClickListener
                dialog.dismiss()
                addEvent(name, d, mo, y, owner)
            }
        }
        dialog.show()
    }

    private fun addEvent(name: String, d: Int, m: Int, y: Int, owner: String) {
        progress.visibility = View.VISIBLE
        io.execute {
            val weekday = EventStats.weekdayOf(y, m, d)
            val result = runCatching { EventRepository.insert(name, d, m, y, weekday, owner) }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                progress.visibility = View.GONE
                result.onSuccess {
                    Toast.makeText(this, R.string.event_added, Toast.LENGTH_SHORT).show()
                    txtEmpty.visibility = View.GONE
                    adapter.items = EventRepository.sortForYear(adapter.items + it)
                }.onFailure {
                    Toast.makeText(
                        this, getString(R.string.event_add_failed, it.message ?: "Error"), Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun showDetails(e: CalendarEvent) {
        val s = EventStats.compute(e)
        val v = LayoutInflater.from(this).inflate(R.layout.dialog_event, null)
        v.findViewById<TextView>(R.id.dlgTitle).text = e.name
        v.findViewById<TextView>(R.id.dlgDate).text =
            getString(R.string.date_with_weekday, e.displayDate, s.originalWeekday)
        v.findViewById<TextView>(R.id.dlgOriginal).text = EventStats.label(this, s.originalDiff)
        v.findViewById<TextView>(R.id.dlgDayOfYear).text =
            getString(R.string.day_of_year, s.dayOfYear, s.daysInYear)
        if (!s.isCurrentYear) {
            v.findViewById<View>(R.id.dlgThisYear).visibility = View.VISIBLE
            v.findViewById<TextView>(R.id.dlgThisYearDiff).text =
                EventStats.label(this, s.thisYearDiff)
            v.findViewById<TextView>(R.id.dlgThisYearWeekday).text = getString(
                R.string.day_month_is_weekday, s.thisYearDay, s.monthName, s.thisYearWeekday
            )
        }
        Dialog(this).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(v)
            window?.apply {
                setBackgroundDrawableResource(android.R.color.transparent)
                setDimAmount(0.6f)
                val margin = (30 * resources.displayMetrics.density).toInt()
                setLayout(
                    resources.displayMetrics.widthPixels - 2 * margin,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            show()
        }
    }

    private fun loadEvents(owner: String) {
        if (!EventRepository.isConfigured) {
            showEmpty(getString(R.string.not_configured))
            return
        }
        progress.visibility = View.VISIBLE
        txtEmpty.visibility = View.GONE
        io.execute {
            val result = runCatching { EventRepository.fetchForOwner(owner) }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                progress.visibility = View.GONE
                result.onSuccess { events ->
                    adapter.items = events
                    if (events.isEmpty()) showEmpty(getString(R.string.no_events))
                    else txtEmpty.visibility = View.GONE
                }.onFailure {
                    adapter.items = emptyList()
                    showEmpty(it.message ?: "Error")
                }
            }
        }
    }

    private fun showEmpty(msg: String) {
        progress.visibility = View.GONE
        txtEmpty.text = msg
        txtEmpty.visibility = View.VISIBLE
    }

    private class EventAdapter : BaseAdapter() {
        var items: List<CalendarEvent> = emptyList()
            set(value) {
                field = value
                applyFilter()
            }

        var filter: String = ""
            set(value) {
                field = value
                applyFilter()
            }

        private var shown: List<CalendarEvent> = emptyList()

        private fun applyFilter() {
            val q = filter.trim()
            shown = if (q.isEmpty()) items else items.filter { it.name.contains(q, ignoreCase = true) }
            notifyDataSetChanged()
        }

        override fun getCount() = shown.size
        override fun getItem(position: Int) = shown[position]
        override fun getItemId(position: Int) = shown[position].id

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val v = convertView
                ?: LayoutInflater.from(parent.context).inflate(R.layout.item_event, parent, false)
            val e = shown[position]
            val s = EventStats.compute(e)
            val ctx = parent.context
            v.findViewById<TextView>(R.id.txtName).text = e.name
            v.findViewById<TextView>(R.id.txtDate).text =
                ctx.getString(R.string.date_row, e.displayDate, s.originalWeekday)
            v.findViewById<TextView>(R.id.txtCenter).text = EventStats.label(ctx, s.thisYearDiff)
            v.findViewById<TextView>(R.id.txtRight).apply {
                visibility = if (s.isCurrentYear) View.GONE else View.VISIBLE
                text = EventStats.label(ctx, s.originalDiff)
            }
            return v
        }
    }

    private companion object {
        const val PREFS = "countdown_calendar"
        const val KEY_EMAIL = "email"
    }
}