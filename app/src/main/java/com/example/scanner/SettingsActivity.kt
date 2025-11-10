package com.example.scanner

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.preference.PreferenceManager
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.content.edit

class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val prefs = PreferenceManager.getDefaultSharedPreferences(this)
        val ipField = findViewById<EditText>(R.id.editServerIp)
        val portField = findViewById<EditText>(R.id.editServerPort)
        val btnSave = findViewById<Button>(R.id.btnSave)

        ipField.setText(prefs.getString("server_ip", "192.168.1.100"))
        portField.setText(prefs.getInt("server_port", 5050).toString())

        btnSave.setOnClickListener {
            val ip = ipField.text.toString().trim()
            val port = portField.text.toString().trim().toIntOrNull() ?: 5050
            prefs.edit {
                putString("server_ip", ip)
                putInt("server_port", port)
            }

            Toast.makeText(this, "Saved: $ip:$port", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}