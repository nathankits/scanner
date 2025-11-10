package com.example.scanner

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Menu
import android.view.MenuItem
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.PreferenceManager
import java.io.BufferedWriter
import java.io.OutputStreamWriter
import java.net.Socket
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private var serverIp = "192.168.100.229"
    private var serverPort = 5050
    private lateinit var input: EditText
    private lateinit var status: TextView
    private lateinit var prefs: SharedPreferences

    @Volatile private var socket: Socket? = null
    @Volatile private var writer: BufferedWriter? = null
    private val executor = Executors.newSingleThreadExecutor()

    // For TextWatcher debounce
    private val handler = Handler(Looper.getMainLooper())
    private var sendRunnable: Runnable? = null
    private var lastSentBarcode: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = PreferenceManager.getDefaultSharedPreferences(this)
        loadPrefs()

        input = findViewById(R.id.barcodeInput)
        status = findViewById(R.id.statusText)
        input.requestFocus()

        // Use TextWatcher to catch scanner input (works even if scanner doesn't send ENTER)
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) { }
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { }

            override fun afterTextChanged(s: Editable?) {
                val text = s?.toString()?.trim() ?: ""
                // Cancel any pending send
                sendRunnable?.let { handler.removeCallbacks(it) }
                if (text.isEmpty()) return

                // Debounce: wait 200ms after last change before sending.
                sendRunnable = Runnable {

                    if (text.isNotEmpty()) {
                        sendBarcode(text)
                        lastSentBarcode = text  // keep this if you still want to track last sent, but not block repeats
                        runOnUiThread { input.text.clear() }
                    }
                }
                handler.postDelayed(sendRunnable!!, 200)
            }
        })

        executor.execute { ensureConnected() }
    }

    override fun onResume() {
        super.onResume()
        val oldIp = serverIp
        val oldPort = serverPort

        loadPrefs()

        // If IP or port changed, reconnect automatically
        if (oldIp != serverIp || oldPort != serverPort) {
            executor.execute {
                closeConnection()
                ensureConnected()
            }
        } else {
            executor.execute { ensureConnected() }
        }
    }


    override fun onDestroy() {
        super.onDestroy()
        // clear pending runnable
        sendRunnable?.let { handler.removeCallbacks(it) }
        executor.execute { closeConnection() }
        executor.shutdownNow()
    }

    private fun loadPrefs() {
        serverIp = prefs.getString("server_ip", "192.168.1.100") ?: "192.168.1.100"
        serverPort = prefs.getInt("server_port", 5050)
    }

    private fun ensureConnected() {
        try {
            val s = socket
            if (s != null && s.isConnected && !s.isClosed) return
            closeConnection()
            val newSocket = Socket(serverIp, serverPort)
            val out = BufferedWriter(OutputStreamWriter(newSocket.getOutputStream(), Charsets.UTF_8))
            socket = newSocket
            writer = out
            runOnUiThread { status.text = "Connected to $serverIp:$serverPort" }
        } catch (e: Exception) {
            e.printStackTrace()
            runOnUiThread { status.text = "Not connected" }
            try { Thread.sleep(2000) } catch (_: InterruptedException) {}
        }
    }

    private fun sendBarcode(barcode: String) {
        executor.execute {
            try {
                // ensure connection
                if (socket == null || socket?.isClosed == true || socket?.isConnected == false) {
                    ensureConnected()
                }
                val w = writer
                if (w != null) {
                    w.write(barcode)
                    w.newLine()
                    w.flush()
                    runOnUiThread { status.text = "Sent: $barcode" }
                } else {
                    runOnUiThread { status.text = "Send failed (no connection)" }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                runOnUiThread { status.text = "Send failed" }
                closeConnection()
            }
        }
    }

    private fun closeConnection() {
        try { writer?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        writer = null
        socket = null
        runOnUiThread { status.text = "Disconnected" }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_settings -> {
                startActivity(Intent(this, SettingsActivity::class.java))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
