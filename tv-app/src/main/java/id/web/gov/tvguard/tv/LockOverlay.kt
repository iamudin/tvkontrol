package id.web.gov.tvguard.tv

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Overlay kunci layar penuh yang tampil DI ATAS aplikasi lain.
 * Butuh izin SYSTEM_ALERT_WINDOW. Menyerap tombol remote supaya anak tidak
 * bisa "menembus" ke aplikasi di belakangnya.
 */
class LockOverlay(private val context: Context) {

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var view: View? = null
    private var messageView: TextView? = null

    fun show(reason: String) {
        if (view != null) {               // sudah tampil, cukup ganti pesan
            messageView?.text = reason
            return
        }

        val root = object : FrameLayout(context) {
            // Serap semua tombol remote selain Volume (biar anak tak bisa keluar).
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                return when (event.keyCode) {
                    KeyEvent.KEYCODE_VOLUME_UP,
                    KeyEvent.KEYCODE_VOLUME_DOWN,
                    KeyEvent.KEYCODE_VOLUME_MUTE -> super.dispatchKeyEvent(event)
                    else -> true // ditelan
                }
            }
        }
        root.setBackgroundColor(Color.parseColor("#0B1021"))
        root.isFocusable = true

        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val title = TextView(context).apply {
            text = "TV sedang dikunci"
            setTextColor(Color.WHITE)
            textSize = 34f
            gravity = Gravity.CENTER
        }
        messageView = TextView(context).apply {
            text = reason
            setTextColor(Color.parseColor("#9AA4C8"))
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        }
        col.addView(title)
        col.addView(messageView)
        root.addView(
            col,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ).apply { gravity = Gravity.CENTER }
        )

        val type =
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.OPAQUE
        )

        try {
            wm.addView(root, params)
            view = root
        } catch (e: Exception) {
            // Biasanya karena izin overlay belum diberikan. Lihat MainActivity / README.
            e.printStackTrace()
        }
    }

    fun hide() {
        view?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        view = null
        messageView = null
    }
}
