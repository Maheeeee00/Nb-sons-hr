package com.nbsons.hrtracker

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Calendar
import java.util.Date

class LocationService : Service() {

    companion object {
        const val ACTION_SEND_NOW = "send_now"
        private const val CHANNEL = "nbsons_tracking"
        private const val NOTIF_ID = 42
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var fused: FusedLocationProviderClient
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            doCycle()
            val mins = Prefs.getInt(this@LocationService, "interval", 15).coerceAtLeast(1)
            handler.postDelayed(this, mins * 60_000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        fused = LocationServices.getFusedLocationProviderClient(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundSafe(statusLine())
        if (intent?.action == ACTION_SEND_NOW) {
            doCycle(force = true)
        }
        if (!running) {
            running = true
            handler.post(tick)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        running = false
        super.onDestroy()
    }

    private fun doCycle(force: Boolean = false) {
        if (!force && !withinHours()) {
            updateNotif("Off duty now — will resume in work hours")
            return
        }
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            updateNotif("Location permission needed — open the app")
            return
        }
        val cts = CancellationTokenSource()
        fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { loc ->
                if (loc != null) sendPing(loc) else updateNotif("Couldn't get GPS this time — will retry")
            }
            .addOnFailureListener { updateNotif("Couldn't get GPS this time — will retry") }
    }

    private fun sendPing(loc: Location) {
        Thread {
            try {
                val server = Prefs.get(this, "server")
                val token = Prefs.get(this, "token")
                val j = Api.post(
                    server, "/api/app/ping",
                    mapOf(
                        "lat" to loc.latitude.toString(),
                        "lng" to loc.longitude.toString(),
                        "accuracy" to loc.accuracy.toString(),
                        "battery" to batteryPct().toString()
                    ),
                    token
                )
                when {
                    j.optBoolean("ok") -> {
                        val t = android.text.format.DateFormat.getTimeFormat(this).format(Date())
                        Prefs.set(this, "last_sent", t)
                        updateNotif("Location sent at $t")
                    }
                    j.optInt("_code") == 401 || j.optInt("_code") == 403 ->
                        updateNotif("Signed out — open the app to sign in again")
                    else -> updateNotif("Send failed — will retry")
                }
            } catch (e: Exception) {
                updateNotif("No connection — will retry")
            }
        }.start()
    }

    private fun withinHours(): Boolean {
        if (Prefs.getBool(this, "all_day", false)) return true
        val now = Calendar.getInstance()
        val cur = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val s = toMinutes(Prefs.get(this, "work_start", "09:00"), 9 * 60)
        val e = toMinutes(Prefs.get(this, "work_end", "18:00"), 18 * 60)
        return if (s <= e) cur in s..e else (cur >= s || cur <= e)
    }

    private fun toMinutes(hhmm: String, fallback: Int): Int {
        return try {
            val parts = hhmm.split(":")
            parts[0].toInt() * 60 + parts[1].toInt()
        } catch (e: Exception) {
            fallback
        }
    }

    private fun batteryPct(): Int {
        return try {
            val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        } catch (e: Exception) {
            -1
        }
    }

    private fun statusLine(): String {
        val last = Prefs.get(this, "last_sent")
        return if (last.isEmpty()) "Sharing your location with TEAM NB SONS" else "Location sent at $last"
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL, "Location sharing", NotificationManager.IMPORTANCE_LOW)
            ch.description = "Shows while your location is being shared with the office."
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
    }

    private fun buildNotif(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("TEAM NB SONS")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_loc)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun startForegroundSafe(text: String) {
        val n = buildNotif(text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(this, NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun updateNotif(text: String) {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIF_ID, buildNotif(text))
    }
}
