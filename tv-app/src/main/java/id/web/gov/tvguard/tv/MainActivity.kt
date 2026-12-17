package id.web.gov.tvguard.tv

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * Layar pembuka di TV. Tugasnya sederhana:
 *  - minta izin overlay kalau belum ada
 *  - menyalakan WatchGuardService
 * Setelah itu cukup dibiarkan; penjaga jalan di latar belakang.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val info = TextView(this).apply {
            textSize = 20f
            setPadding(48, 48, 48, 48)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(info)
        }
        setContentView(root)

        if (!hasOverlayPermission()) {
            info.text = "TV Guard butuh izin \"Tampilkan di atas aplikasi lain\".\n" +
                "Membuka halaman izin...\n\n" +
                "Jika sulit dijangkau dengan remote, berikan lewat ADB:\n" +
                "adb shell appops set $packageName SYSTEM_ALERT_WINDOW allow"
            requestOverlayPermission()
        } else {
            startGuard()
            info.text = "TV Guard aktif.\nTV ini: ${Config.TV_ID}\n\n" +
                "Anda bisa menutup layar ini; penjaga tetap berjalan di latar belakang."
        }
    }

    override fun onResume() {
        super.onResume()
        if (hasOverlayPermission()) startGuard()
    }

    private fun startGuard() {
        val svc = Intent(this, WatchGuardService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc)
        else startService(svc)
    }

    private fun hasOverlayPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)

    private fun requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }
    }
}
