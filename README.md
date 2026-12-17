# TV Guard

Pembatas waktu nonton TV untuk anak di **TCL Google TV**, dikontrol dari HP
Android lewat Firebase. Repo ini berisi dua aplikasi dalam satu project Gradle:

- **tv-app/** — aplikasi penjaga di TV (menghitung waktu, mengunci layar saat
  jatah habis / jam tidur / perintah dari HP).
- **phone-app/** — aplikasi kontrol di HP (status realtime, kunci/buka, tambah
  waktu, atur jatah harian & jam tidur).

Keduanya saling bicara lewat **Firebase Realtime Database**. Yang membuat
tersambung: project Firebase yang sama + `TV_ID` yang sama (ada di `Config.kt`
tiap modul), bukan satu file aplikasi.

---

## Build otomatis di GitHub (paling mudah)

Repo ini sudah berisi GitHub Actions (`.github/workflows/build.yml`) yang
membangun **kedua APK** otomatis. Repo juga menyertakan `google-services.json`
**placeholder**, jadi build berhasil tanpa setup apa pun — berguna untuk
memastikan project sehat.

Langkah:

1. Buat repo baru di GitHub, unggah seluruh isi folder ini (atau `git push`).
2. Buka tab **Actions** → jalankan workflow **Build APKs** (otomatis saat push,
   atau klik **Run workflow**).
3. Setelah selesai (± beberapa menit), buka ringkasan run → bagian
   **Artifacts** → unduh `tvguard-tv-debug` dan `tvguard-phone-debug`.
   Di dalamnya ada file `app-debug.apk` masing-masing.

> APK hasil placeholder **bisa di-install dan dibuka**, tapi belum bisa
> tersambung ke Firebase sampai Anda memasukkan `google-services.json` asli
> (lihat bawah). Cocok untuk uji pasang dulu.

### Memakai Firebase asli

1. Buat project di https://console.firebase.google.com, aktifkan
   **Realtime Database**.
2. Tambahkan 2 aplikasi Android ke project itu dengan package:
   - `id.web.gov.tvguard.tv`
   - `id.web.gov.tvguard.phone`
3. Unduh `google-services.json` masing-masing. Dua pilihan memasukkannya:
   - **Cara cepat:** timpa file `tv-app/google-services.json` dan
     `phone-app/google-services.json` di repo dengan file asli, lalu push.
   - **Cara aman (tidak menaruh file di repo):** ubah dulu ke base64
     (`base64 -w0 google-services.json`), lalu simpan sebagai secret repo di
     **Settings → Secrets and variables → Actions**:
     - `GOOGLE_SERVICES_TV`
     - `GOOGLE_SERVICES_PHONE`
     Workflow akan memakainya otomatis saat build.
4. Aturan database awal ada di `firebase-database-rules.json` (hanya untuk uji
   coba — tambahkan Authentication sebelum dipakai serius).

---

## Build lokal (opsional)

Repo ini tidak menyertakan `gradle-wrapper.jar` (file biner). Dua cara:

- **Android Studio:** buka folder repo; Android Studio menyiapkan Gradle sendiri
  saat sync, lalu **Build → Build APK(s)**.
- **Command line:** pasang Gradle 8.7, jalankan `gradle wrapper` sekali untuk
  membuat wrapper, lalu `./gradlew assembleDebug`. APK ada di
  `*/build/outputs/apk/debug/`.

---

## Pasang APK

- **HP:** salin `app-debug.apk` ke HP → buka → izinkan "install dari sumber tak
  dikenal" → pasang. Atau `adb install app-debug.apk`.
- **TCL Google TV:** aktifkan Developer Options (Settings → System → About →
  tekan "Build" beberapa kali) dan Network debugging, lalu:
  ```
  adb connect <IP-TV>:5555
  adb install app-debug.apk
  ```

Setelah terpasang, buka aplikasi TV sekali untuk memberi izin overlay. Jika
menu izin sulit dijangkau dengan remote:
```
adb shell appops set id.web.gov.tvguard.tv SYSTEM_ALERT_WINDOW allow
```

---

## Catatan & batasan

- Pertimbangkan dulu **Profil Anak + Google Family Link** bawaan Google TV; itu
  sudah mendukung batas waktu & jam tidur tanpa coding. Project ini untuk aturan
  yang lebih custom.
- Aplikasi biasa tidak bisa benar-benar mematikan TV. Pendekatannya **overlay
  kunci layar** — untuk anak kecil ini sudah sangat efektif.
- Autostart saat TV menyala (`BOOT_COMPLETED`) kadang dibatasi sebagian Google
  TV; jika begitu, buka aplikasinya sekali setelah TV menyala.

## Struktur

```
.
├─ .github/workflows/build.yml   # CI: build 2 APK
├─ settings.gradle.kts
├─ build.gradle.kts
├─ firebase-database-rules.json
├─ tv-app/        (aplikasi TV)
└─ phone-app/     (aplikasi HP)
```
