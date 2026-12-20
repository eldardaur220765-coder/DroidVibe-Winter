package dev.droidvibe.winter

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val settings = WinterPrefs.load(context)
        if (settings.autoStart && WinterPrefs.hasAnyEffect(context) && Settings.canDrawOverlays(context)) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, WinterOverlayService::class.java).setAction(WinterOverlayService.ACTION_SYNC)
            )
        }
    }
}
