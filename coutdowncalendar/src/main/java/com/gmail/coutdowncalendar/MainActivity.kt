package com.gmail.coutdowncalendar

import android.accounts.AccountManager
import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        txtAccount = findViewById(R.id.txtAccount)
        txtEmpty = findViewById(R.id.txtEmpty)
        progress = findViewById(R.id.progress)
        list = findViewById(R.id.listEvents)
        list.adapter = adapter
        findViewById<Button>(R.id.btnSwitch).setOnClickListener { chooseAccount() }

        // Long-press dialog UI will be added once the design screenshot is provided.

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
        txtAccount.text = name
        loadEvents(name)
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
                notifyDataSetChanged()
            }

        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = items[position].id

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val v = convertView
                ?: LayoutInflater.from(parent.context).inflate(R.layout.item_event, parent, false)
            val e = items[position]
            v.findViewById<TextView>(R.id.txtName).text = e.name
            v.findViewById<TextView>(R.id.txtDate).text = e.displayDate
            return v
        }
    }

    private companion object {
        const val PREFS = "countdown_calendar"
        const val KEY_EMAIL = "email"
    }
}