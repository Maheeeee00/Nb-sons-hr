package com.nbsons.hrtracker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED &&
            Prefs.getBool(context, "tracking", false) &&
            Prefs.get(context, "token").isNotEmpty()
        ) {
            ContextCompat.startForegroundService(context, Intent(context, LocationService::class.java))
        }
    }
}
