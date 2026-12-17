package id.web.gov.tvguard.tv

// MULAI DI SINI — ini otak aplikasi TV.
//
// Tugas service ini:
//  1. Jalan terus di latar belakang (foreground service) sejak TV menyala.
//  2. Menghitung waktu nonton hari ini (usedTodayMinutes), reset tiap ganti hari.
//  3. Mendengar config & command dari Firebase (diatur dari HP).
//  4. Mengunci / membuka layar lewat LockOverlay sesuai aturan:
//       - jatah harian habis
//       - masuk jam tidur (bedtime)
//       - perintah "lock" manual dari HP
//  5. Melaporkan status balik ke Firebase supaya terlihat di HP.

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class WatchGuardService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var deviceRef: DatabaseReference
    private lateinit var lockOverlay: LockOverlay

    // Konfigurasi dari HP (punya default kalau Firebase belum diisi)
    private var dailyLimitMinutes = 120
    private var bedtimeStart = "20:00"
    private var bedtimeEnd = "06:00"

    // Perintah manual dari HP
    private var lastCommandId = 0L
    private var manualLock = false          // dikunci manual dari HP
    private var extraMinutes = 0            // bonus waktu dari tombol "tambah waktu"

    // Hitungan pemakaian
    private var usedTodayMinutes = 0
    private var todayKey = ""               // mis "2026-12-17", untuk deteksi ganti hari

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        lockOverlay = LockOverlay(this)
        todayKey = dateKeyNow()

        deviceRef = FirebaseDatabase.getInstance()
            .getReference("devices").child(Config.TV_ID)

        listenConfig()
        listenCommand()

        // Loop utama tiap 60 detik
        handler.post(tick)
    }

    private val tick = object : Runnable {
        override fun run() {
            step()
            handler.postDelayed(this, 60_000L) // 1 menit
        }
    }

    /** Dijalankan tiap menit. */
    private fun step() {
        // Ganti hari? reset pemakaian & bonus.
        val now = dateKeyNow()
        if (now != todayKey) {
            todayKey = now
            usedTodayMinutes = 0
            extraMinutes = 0
        }

        val bedtime = isBedtime()
        val limitReached = usedTodayMinutes >= (dailyLimitMinutes + extraMinutes)
        val shouldLock = manualLock || bedtime || limitReached

        if (shouldLock) {
            val reason = when {
                manualLock -> "Dikunci oleh orang tua"
                bedtime -> "Sudah waktunya tidur \uD83C\uDF19"
                else -> "Jatah nonton hari ini sudah habis"
            }
            lockOverlay.show(reason)
        } else {
            lockOverlay.hide()
            // Hanya menghitung waktu saat TV benar-benar bisa dipakai nonton.
            usedTodayMinutes += 1
        }

        reportStatus(shouldLock)
    }

    // --- Firebase: dengar konfigurasi dari HP ---
    private fun listenConfig() {
        deviceRef.child("config").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                s.child("dailyLimitMinutes").getValue(Int::class.java)?.let { dailyLimitMinutes = it }
                s.child("bedtimeStart").getValue(String::class.java)?.let { bedtimeStart = it }
                s.child("bedtimeEnd").getValue(String::class.java)?.let { bedtimeEnd = it }
            }
            override fun onCancelled(e: com.google.firebase.database.DatabaseError) {}
        })
    }

    // --- Firebase: dengar perintah manual dari HP ---
    private fun listenCommand() {
        deviceRef.child("command").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                val id = s.child("id").getValue(Long::class.java) ?: 0L
                if (id <= lastCommandId) return   // bukan perintah baru
                lastCommandId = id

                when (s.child("action").getValue(String::class.java)) {
                    "lock" -> manualLock = true
                    "unlock" -> manualLock = false
                    "addTime" -> {
                        val arg = s.child("arg").getValue(Int::class.java) ?: 0
                        extraMinutes += arg
                        manualLock = false // menambah waktu otomatis membuka kunci
                    }
                    "resetToday" -> { usedTodayMinutes = 0; extraMinutes = 0 }
                }
                step() // terapkan langsung tanpa menunggu menit berikutnya
            }
            override fun onCancelled(e: com.google.firebase.database.DatabaseError) {}
        })
    }

    private fun reportStatus(locked: Boolean) {
        val status = mapOf(
            "locked" to locked,
            "usedTodayMinutes" to usedTodayMinutes,
            "remainingMinutes" to (dailyLimitMinutes + extraMinutes - usedTodayMinutes).coerceAtLeast(0),
            "lastSeen" to System.currentTimeMillis()
        )
        deviceRef.child("status").setValue(status)
    }

    // --- Util waktu ---
    private fun dateKeyNow(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Calendar.getInstance().time)

    private fun nowMinutes(): Int {
        val c = Calendar.getInstance()
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    private fun parseHhmm(s: String): Int {
        val p = s.split(":")
        return (p[0].toInt() * 60) + p[1].toInt()
    }

    /** Benar bila sekarang di dalam rentang jam tidur (mendukung lewat tengah malam). */
    private fun isBedtime(): Boolean {
        val now = nowMinutes()
        val start = parseHhmm(bedtimeStart)
        val end = parseHhmm(bedtimeEnd)
        return if (start <= end) now in start until end
        else now >= start || now < end   // mis 20:00 -> 06:00
    }

    // --- Foreground service boilerplate ---
    private fun startAsForeground() {
        val channelId = "tvguard"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(channelId, "TV Guard", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val notif: Notification = Notification.Builder(this, channelId)
            .setContentTitle("TV Guard aktif")
            .setContentText("Menjaga waktu nonton")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .build()
        startForeground(1, notif)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        lockOverlay.hide()
        super.onDestroy()
    }
}
