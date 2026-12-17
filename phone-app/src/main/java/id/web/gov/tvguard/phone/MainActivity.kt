package id.web.gov.tvguard.phone

// MULAI DI SINI (sisi HP) — layar kontrol untuk orang tua.
//
// Dibuat dengan Jetpack Compose. Dependency di app/build.gradle:
//   implementation platform("com.google.firebase:firebase-bom:33.5.1")
//   implementation "com.google.firebase:firebase-database-ktx"
//   implementation "androidx.activity:activity-compose:1.9.3"
//   implementation platform("androidx.compose:compose-bom:2024.10.00")
//   implementation "androidx.compose.material3:material3"
// dan plugin: id("com.google.gms.google-services")
//
// Pakai TV_ID yang SAMA dengan di aplikasi TV.

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

object Config { const val TV_ID = "tv-ruang-keluarga" }

class MainActivity : ComponentActivity() {

    private val ref: DatabaseReference by lazy {
        FirebaseDatabase.getInstance().getReference("devices").child(Config.TV_ID)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { ControlScreen(ref) } }
    }
}

/** Kirim satu perintah ke TV. id pakai timestamp supaya TV tahu ini perintah baru. */
private fun sendCommand(ref: DatabaseReference, action: String, arg: Int = 0) {
    ref.child("command").setValue(
        mapOf("id" to System.currentTimeMillis(), "action" to action, "arg" to arg)
    )
}

private fun saveConfig(ref: DatabaseReference, limit: Int, start: String, end: String) {
    ref.child("config").setValue(
        mapOf("dailyLimitMinutes" to limit, "bedtimeStart" to start, "bedtimeEnd" to end)
    )
}

@Composable
fun ControlScreen(ref: DatabaseReference) {
    var locked by remember { mutableStateOf(false) }
    var remaining by remember { mutableStateOf(0) }
    var used by remember { mutableStateOf(0) }
    var online by remember { mutableStateOf(false) }

    var limitText by remember { mutableStateOf("120") }
    var startText by remember { mutableStateOf("20:00") }
    var endText by remember { mutableStateOf("06:00") }

    // Dengar status TV secara realtime.
    DisposableEffect(Unit) {
        val l = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                locked = s.child("status/locked").getValue(Boolean::class.java) ?: false
                remaining = s.child("status/remainingMinutes").getValue(Int::class.java) ?: 0
                used = s.child("status/usedTodayMinutes").getValue(Int::class.java) ?: 0
                val lastSeen = s.child("status/lastSeen").getValue(Long::class.java) ?: 0L
                online = System.currentTimeMillis() - lastSeen < 3 * 60_000L // terlihat < 3 menit lalu
                s.child("config/dailyLimitMinutes").getValue(Int::class.java)?.let { limitText = it.toString() }
                s.child("config/bedtimeStart").getValue(String::class.java)?.let { startText = it }
                s.child("config/bedtimeEnd").getValue(String::class.java)?.let { endText = it }
            }
            override fun onCancelled(e: DatabaseError) {}
        }
        ref.addValueEventListener(l)
        onDispose { ref.removeEventListener(l) }
    }

    Column(
        Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("TV Guard", style = MaterialTheme.typography.headlineMedium)
        Text(Config.TV_ID, style = MaterialTheme.typography.bodySmall)

        ElevatedCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (online) "● TV terhubung" else "○ TV tidak terhubung")
                Text(if (locked) "Status: TERKUNCI" else "Status: boleh nonton")
                Text("Sisa waktu hari ini: $remaining menit")
                Text("Sudah dipakai: $used menit")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { sendCommand(ref, "lock") }, modifier = Modifier.weight(1f)) {
                Text("Kunci sekarang")
            }
            Button(onClick = { sendCommand(ref, "unlock") }, modifier = Modifier.weight(1f)) {
                Text("Buka")
            }
        }

        Text("Tambah waktu", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(15, 30, 60).forEach { m ->
                OutlinedButton(onClick = { sendCommand(ref, "addTime", m) }, modifier = Modifier.weight(1f)) {
                    Text("+$m mnt")
                }
            }
        }

        HorizontalDivider(Modifier.padding(vertical = 6.dp))

        Text("Pengaturan", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = limitText, onValueChange = { limitText = it },
            label = { Text("Jatah harian (menit)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = startText, onValueChange = { startText = it },
                label = { Text("Jam tidur mulai") }, singleLine = true, modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = endText, onValueChange = { endText = it },
                label = { Text("Jam tidur selesai") }, singleLine = true, modifier = Modifier.weight(1f)
            )
        }
        Button(
            onClick = {
                saveConfig(ref, limitText.toIntOrNull() ?: 120, startText.trim(), endText.trim())
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Simpan pengaturan") }

        OutlinedButton(onClick = { sendCommand(ref, "resetToday") }, modifier = Modifier.fillMaxWidth()) {
            Text("Reset hitungan hari ini")
        }
    }
}
