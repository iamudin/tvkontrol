package id.web.gov.tvguard.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Menyalakan WatchGuardService otomatis saat TV selesai booting.
 * Catatan: sebagian Google TV membatasi autostart; kalau tidak jalan sendiri,
 * buka aplikasi sekali setelah TV menyala.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val svc = Intent(context, WatchGuardService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(svc)
            } else {
                context.startService(svc)
            }
        }
    }
}
