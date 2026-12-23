package com.nbsons.hrtracker

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class LoginActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Already signed in -> go straight to the status screen.
        if (Prefs.get(this, "token").isNotEmpty() && Prefs.getBool(this, "tracking", false)) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_login)

        val server = findViewById<EditText>(R.id.server)
        val username = findViewById<EditText>(R.id.username)
        val password = findViewById<EditText>(R.id.password)
        val btn = findViewById<Button>(R.id.loginBtn)
        val status = findViewById<TextView>(R.id.status)

        server.setText(Prefs.get(this, "server"))

        btn.setOnClickListener {
            val srv = Api.normalizeServer(server.text.toString())
            val user = username.text.toString().trim()
            val pass = password.text.toString()
            if (srv.isEmpty() || user.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Fill in all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            btn.isEnabled = false
            status.visibility = View.VISIBLE
            status.text = "Signing in…"

            val device = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
            Thread {
                try {
                    val j = Api.post(
                        srv, "/api/app/login",
                        mapOf("username" to user, "password" to pass, "device" to device)
                    )
                    runOnUiThread {
                        if (j.optBoolean("ok")) {
                            Prefs.set(this, "server", srv)
                            Prefs.set(this, "token", j.optString("token"))
                            Prefs.set(this, "name", j.optString("name"))
                            Prefs.setInt(this, "interval", j.optInt("interval_minutes", 15))
                            Prefs.set(this, "work_start", j.optString("work_start", "09:00"))
                            Prefs.set(this, "work_end", j.optString("work_end", "18:00"))
                            Prefs.setBool(this, "all_day", j.optBoolean("track_all_day", false))
                            Prefs.setBool(this, "tracking", true)
                            startActivity(Intent(this, MainActivity::class.java))
                            finish()
                        } else {
                            btn.isEnabled = true
                            status.text = j.optString("error", "Could not sign in. Check the server address.")
                        }
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        btn.isEnabled = true
                        status.text = "Can't reach the server. Check the address and your internet."
                    }
                }
            }.start()
        }
    }
}
