package com.nbsons.hrtracker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var info: TextView
    private val REQ_FINE = 1
    private val REQ_BG = 2
    private val REQ_NOTIF = 3

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        info = findViewById(R.id.info)
        findViewById<TextView>(R.id.hello).text = "Hi, ${Prefs.get(this, "name", "there")}"

        findViewById<Button>(R.id.sendNow).setOnClickListener {
            startService(Intent(this, LocationService::class.java).setAction(LocationService.ACTION_SEND_NOW))
            Toast.makeText(this, "Sending your location now…", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.stopBtn).setOnClickListener { stopSharing() }

        requestNext()
    }

    override fun onResume() {
        super.onResume()
        refreshText()
    }

    private fun refreshText() {
        val start = Prefs.get(this, "work_start", "09:00")
        val end = Prefs.get(this, "work_end", "18:00")
        val mins = Prefs.getInt(this, "interval", 15)
        val allDay = Prefs.getBool(this, "all_day", false)
        val when0 = if (allDay) "all day" else "during work hours ($start–$end)"
        val last = Prefs.get(this, "last_sent")
        val lastLine = if (last.isEmpty()) "" else "\n\nLast location sent: $last"
        info.text = "Your location is shared with the office $when0, about every $mins minutes, " +
                "even when the app is closed.\n\nKeep the notification showing. You can lock your phone.$lastLine"
    }

    // ----- permission chain: fine location -> background location -> notifications -> start service
    private fun requestNext() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                REQ_FINE
            )
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, "Please choose \"Allow all the time\" so it works in the background.", Toast.LENGTH_LONG).show()
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION), REQ_BG
            )
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF
            )
            return
        }
        startSharing()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        // Continue the chain regardless; the service handles missing permission gracefully.
        requestNext()
    }

    private fun startSharing() {
        Prefs.setBool(this, "tracking", true)
        ContextCompat.startForegroundService(this, Intent(this, LocationService::class.java))
        refreshText()
    }

    private fun stopSharing() {
        Prefs.setBool(this, "tracking", false)
        // tell the server we're off duty, then stop the service and sign out
        val server = Prefs.get(this, "server")
        val token = Prefs.get(this, "token")
        Thread {
            try {
                Api.post(server, "/api/app/offduty", emptyMap(), token)
            } catch (_: Exception) {
            }
        }.start()
        stopService(Intent(this, LocationService::class.java))
        Prefs.clearSession(this)
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}
