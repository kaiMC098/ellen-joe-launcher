# Asisten AI (opsional)

Fase 5 menambahkan asisten AI yang **bawaan mati**. Tidak ada model AI, model 3D, atau biner TTS di
APK: launcher hanya berbicara dengan API awan milik pengguna memakai kunci API pengguna sendiri.

## Mengaktifkan

1. Buka **Pengaturan → Asisten AI**.
2. Nyalakan saklar **Aktifkan asisten AI**.
3. Pilih penyedia: **Google Gemini** atau **OpenAI-compatible**.
   - Untuk endpoint kompatibel OpenAI, isi **Base URL** (mis. `https://api.openai.com/v1`, atau
     `http://127.0.0.1:1234/v1` untuk server lokal di HP ini).
   - Isi **Nama model** bila ingin model lain (kosong = bawaan penyedia).
4. Tempel kunci API lalu tekan **Simpan kunci**, dan **Uji sambungan** untuk memastikan kunci/model
   diterima.

## Penyimpanan kunci

Kunci API disimpan lewat `SecretStore` (Android Keystore, AES/GCM) di SharedPreferences privat.
`SecretStore` sekarang punya `assistantKey()/setAssistantKey()/removeAssistantKey()` di samping kunci
CurseForge. Kunci **tidak** masuk `settings.json`, cadangan pengaturan, log, Crash Analyzer, atau pesan
galat. Di UI kunci hanya tampil tersamarkan (`••••••••` + 4 karakter terakhir bila panjangnya cukup).

## Privasi

- Tidak ada permintaan otomatis: hanya tombol **Kirim** (dan **Uji sambungan**) yang mengirim.
- Teks dibersihkan dulu di `AssistantSanitizer`: token/sesi/kata sandi lewat `LogRedactor` yang sudah
  ada, lalu kunci API berbentuk khas, email, kredensial URL, dan path absolut
  (Android/Linux/Windows/home) disamarkan. Panjangnya dibatasi 12.000 karakter.
- Kunci hanya dipakai sebagai header permintaan (`x-goog-api-key` untuk Gemini, `Authorization:
  Bearer` untuk endpoint kompatibel OpenAI), tidak pernah di URL.
- HTTPS wajib; HTTP polos hanya diizinkan untuk `127.0.0.1`/`localhost` (server lokal), sama dengan
  `network_security_config`.

## Fitur (semua hanya saran, read-only)

- **Jelaskan crash**: memakai log yang sudah ada atau membaca crash tersimpan terakhir
  (`CrashManager.readSavedCrash`), lalu menjelaskan penyebab dan langkah perbaikan.
- **Saran performa**: `AssistantPerfSuggester` menghitung saran RAM, resolusi, renderer, dan batas
  FPS dari spek HP dengan `SettingsManager`, daftar `NuxRendererRegistry`, dan katalog Fix Lag
  `SmartModPacks`. Tanpa AI pun saran ini tampil; AI hanya menjelaskan.
- **Panduan launcher**: jawaban singkat soal pemakaian launcher.

## Arsitektur

| Bagian | Berkas |
|---|---|
| Model, konfigurasi, hasil | `core/assistant/AssistantModels.kt` |
| Abstraksi HTTP + OkHttp | `core/assistant/AssistantHttp.kt` |
| `AssistantProvider`, Gemini, OpenAI-compatible | `core/assistant/AssistantProvider.kt` |
| `AssistantClient`, `AssistantUrl`, `AssistantService` | `core/assistant/AssistantClient.kt` |
| Pembersih teks | `core/assistant/AssistantSanitizer.kt` |
| Penyusun pertanyaan | `core/assistant/AssistantPrompts.kt` |
| Saran performa lokal | `core/assistant/AssistantPerfSuggester.kt` |
| Aturan kunci (sanitasi/samar) | `core/assistant/AssistantKey.kt` |
| Layar | `ui/screens/AssistantScreen.kt` |

Unit test memakai HTTP palsu (tanpa jaringan sungguhan): `AssistantProviderTest`,
`AssistantSanitizerTest`, `AssistantKeyTest`, `AssistantPerfSuggesterTest`.

## Tinjauan kebocoran memori latar Beranda

Yang diperiksa saat masuk game (MainActivity tidak ditutup; GameActivity tampil di atasnya):

- `HomeVideoLayer` (`ui/components/HomeVideoPlayer.kt`): `DisposableEffect(controller)` memang
  melepas MediaPlayer/Surface saat komposisi keluar; `rememberIsResumed` melepas observer siklus
  hidupnya; loop sampling ambient adalah `LaunchedEffect` yang ikut batal.
- **Temuan nyata 1**: saat aplikasi dijeda (game berjalan), `MediaPlayer`, `Surface`, dan decoder
  video perangkat tetap dipegang walau video hanya dijeda. Diperbaiki: `HomeVideoController.setResumed`
  melepas pemutar saat tidak di depan dan membuatnya lagi di atas SurfaceTexture yang sama saat
  kembali. Poster menutupi layar sampai bingkai pertama tampil lagi.
- **Temuan nyata 2**: GIF (`AnimatedImageDrawable`) terus beranimasi saat aplikasi di latar karena
  hanya dihentikan saat komposisi dibuang. Diperbaiki: animasi GIF berhenti saat tidak di depan
  (`LaunchedEffect(drawable, animate, resumed)` di `DashboardScreen`) dan mulai lagi saat kembali.
- **Temuan kecil 3**: bitmap sampling ambient (192×108) tidak pernah dilepas. Diperbaiki:
  dibuat sesuai kebutuhan dan didaur ulang di `release()`.
- Decode latar sudah dibatasi (foto ≤1600 px, GIF ≤1280 px), dan decode berjalan di `Dispatchers.IO`
  dengan `produceState` yang batal bersama komposisi. `AnimatedImageDrawable` tidak punya API
  `close`; `stop()` + pelepasan referensi adalah yang bisa dilakukan, sisanya dibersihkan GC.
