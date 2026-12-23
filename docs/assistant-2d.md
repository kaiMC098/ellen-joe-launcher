# Asisten Ellen 2D (panel Tentang)

Asisten 2D di tab **Tentang**: karakter Ellen Joe kecil di bingkai kaca, deretan pil seragam,
gelembung bicara, dan partikel halus. **Opt-in, ringan, tanpa mesin 3D, tanpa model AI, dan
tanpa aset suara yang dibundel.** Semua gerak memakai animasi Compose biasa di atas Kanvas.

Kode:

| Bagian | Berkas |
|---|---|
| Model, emosi, seragam, VFX, kalimat | `core/assistant2d/AssistantModels.kt` |
| Peta aset + validasi jalur | `core/assistant2d/AssistantAssetRegistry.kt` |
| Mesin keadaan menganggur (15 detik) | `core/assistant2d/AssistantIdleController.kt` |
| Penyimpanan seragam (SharedPreferences) | `core/assistant2d/AssistantPersistence.kt` |
| Partikel/kilau/riak Kanvas | `ui/assistant2d/AssistantVfxLayer.kt` |
| Bingkai kaca, pil seragam, tepi status | `ui/assistant2d/AssistantPanel.kt` |
| Sprite, crossfade, shimmer, mesin tik, riak, headpat, paralaks | `ui/assistant2d/EllenAssistantView.kt` |
| Pemasangan di Tentang | `ui/dialogs/NuxAboutDialog.kt` |
| Placeholder vektor | `res/drawable/ellen_assistant_base.xml` |

## Menaruh gambar sendiri

Urutan pencarian untuk satu (seragam, emosi):

1. `filesDir/assistant_2d/<seragam>/<emosi>.png` lalu `.webp` (gambar pengguna, selalu menang).
2. `filesDir/assistant_2d/<seragam>/idle.png` lalu `.webp` (cadangan idle).
3. `res/drawable-nodpi/ellen_<seragam>_<emosi>.png` / `.webp` (bila ditambahkan saat build).
4. `ellen_<seragam>_idle`, lalu `ellen_maid_default_<emosi>`.
5. Placeholder vektor `ellen_assistant_base` + wajah yang digambar Compose.

Jadi cukup menaruh berkas bernama tepat seperti tabel di bawah; **tidak perlu mengubah kode Kotlin**.

### Tabel jalur per (seragam, emosi)

`res/drawable-nodpi/` memakai nama drawable tanpa ekstensi, berkas `.png` atau `.webp`.
`filesDir/assistant_2d/` memakai jalur relatif dengan ekstensi.

| Seragam | Emosi | Drawable | Berkas lokal |
|---|---|---|---|
| `maid_default` | `idle` | `ellen_maid_default_idle` | `maid_default/idle.png` atau `maid_default/idle.webp` |
| `maid_default` | `ready` | `ellen_maid_default_ready` | `maid_default/ready.png` atau `maid_default/ready.webp` |
| `maid_default` | `thinking` | `ellen_maid_default_thinking` | `maid_default/thinking.png` atau `maid_default/thinking.webp` |
| `maid_default` | `speaking` | `ellen_maid_default_speaking` | `maid_default/speaking.png` atau `maid_default/speaking.webp` |
| `maid_default` | `alert` | `ellen_maid_default_alert` | `maid_default/alert.png` atau `maid_default/alert.webp` |
| `maid_default` | `sleepy` | `ellen_maid_default_sleepy` | `maid_default/sleepy.png` atau `maid_default/sleepy.webp` |
| `maid_default` | `bored` | `ellen_maid_default_bored` | `maid_default/bored.png` atau `maid_default/bored.webp` |
| `maid_default` | `sipping_drink` | `ellen_maid_default_sipping_drink` | `maid_default/sipping_drink.png` atau `maid_default/sipping_drink.webp` |
| `maid_default` | `playing_tail` | `ellen_maid_default_playing_tail` | `maid_default/playing_tail.png` atau `maid_default/playing_tail.webp` |
| `school_casual` | `idle` | `ellen_school_casual_idle` | `school_casual/idle.png` atau `school_casual/idle.webp` |
| `school_casual` | `ready` | `ellen_school_casual_ready` | `school_casual/ready.png` atau `school_casual/ready.webp` |
| `school_casual` | `thinking` | `ellen_school_casual_thinking` | `school_casual/thinking.png` atau `school_casual/thinking.webp` |
| `school_casual` | `speaking` | `ellen_school_casual_speaking` | `school_casual/speaking.png` atau `school_casual/speaking.webp` |
| `school_casual` | `alert` | `ellen_school_casual_alert` | `school_casual/alert.png` atau `school_casual/alert.webp` |
| `school_casual` | `sleepy` | `ellen_school_casual_sleepy` | `school_casual/sleepy.png` atau `school_casual/sleepy.webp` |
| `school_casual` | `bored` | `ellen_school_casual_bored` | `school_casual/bored.png` atau `school_casual/bored.webp` |
| `school_casual` | `sipping_drink` | `ellen_school_casual_sipping_drink` | `school_casual/sipping_drink.png` atau `school_casual/sipping_drink.webp` |
| `school_casual` | `playing_tail` | `ellen_school_casual_playing_tail` | `school_casual/playing_tail.png` atau `school_casual/playing_tail.webp` |
| `shark_night` | `idle` | `ellen_shark_night_idle` | `shark_night/idle.png` atau `shark_night/idle.webp` |
| `shark_night` | `ready` | `ellen_shark_night_ready` | `shark_night/ready.png` atau `shark_night/ready.webp` |
| `shark_night` | `thinking` | `ellen_shark_night_thinking` | `shark_night/thinking.png` atau `shark_night/thinking.webp` |
| `shark_night` | `speaking` | `ellen_shark_night_speaking` | `shark_night/speaking.png` atau `shark_night/speaking.webp` |
| `shark_night` | `alert` | `ellen_shark_night_alert` | `shark_night/alert.png` atau `shark_night/alert.webp` |
| `shark_night` | `sleepy` | `ellen_shark_night_sleepy` | `shark_night/sleepy.png` atau `shark_night/sleepy.webp` |
| `shark_night` | `bored` | `ellen_shark_night_bored` | `shark_night/bored.png` atau `shark_night/bored.webp` |
| `shark_night` | `sipping_drink` | `ellen_shark_night_sipping_drink` | `shark_night/sipping_drink.png` atau `shark_night/sipping_drink.webp` |
| `shark_night` | `playing_tail` | `ellen_shark_night_playing_tail` | `shark_night/playing_tail.png` atau `shark_night/playing_tail.webp` |
| `custom_pack` | `idle` | `ellen_custom_pack_idle` | `custom_pack/idle.png` atau `custom_pack/idle.webp` |
| `custom_pack` | `ready` | `ellen_custom_pack_ready` | `custom_pack/ready.png` atau `custom_pack/ready.webp` |
| `custom_pack` | `thinking` | `ellen_custom_pack_thinking` | `custom_pack/thinking.png` atau `custom_pack/thinking.webp` |
| `custom_pack` | `speaking` | `ellen_custom_pack_speaking` | `custom_pack/speaking.png` atau `custom_pack/speaking.webp` |
| `custom_pack` | `alert` | `ellen_custom_pack_alert` | `custom_pack/alert.png` atau `custom_pack/alert.webp` |
| `custom_pack` | `sleepy` | `ellen_custom_pack_sleepy` | `custom_pack/sleepy.png` atau `custom_pack/sleepy.webp` |
| `custom_pack` | `bored` | `ellen_custom_pack_bored` | `custom_pack/bored.png` atau `custom_pack/bored.webp` |
| `custom_pack` | `sipping_drink` | `ellen_custom_pack_sipping_drink` | `custom_pack/sipping_drink.png` atau `custom_pack/sipping_drink.webp` |
| `custom_pack` | `playing_tail` | `ellen_custom_pack_playing_tail` | `custom_pack/playing_tail.png` atau `custom_pack/playing_tail.webp` |

### Aturan berkas pengguna (ketat)

`AssistantPackFiles.validate` menolak:

- berkas yang tidak ada atau bukan berkas biasa;
- jalur di luar `filesDir/assistant_2d` (termasuk lewat `..` atau symlink);
- lebih dari dua segmen (`a/b/idle.png`);
- nama tersembunyi (diawali titik) atau karakter selain `[a-z0-9_]`;
- ekstensi selain `png`/`webp` huruf kecil;
- berkas kosong atau lebih dari 8 MB.

Contoh menaruh berkas di build debug lewat adb:

```bash
adb shell run-as com.ellenjoe.launcher mkdir -p files/assistant_2d/maid_default
adb push ellen_maid_default_idle.webp /data/local/tmp/
adb shell run-as com.ellenjoe.launcher cp /data/local/tmp/ellen_maid_default_idle.webp files/assistant_2d/maid_default/idle.webp
```

## Emosi dan keadaan

| Keadaan | Kapan | Yang terlihat |
|---|---|---|
| `IDLE` | asisten mati / tidak ada kunci | sprite diam, bisa jatuh ke sub-emosi |
| `READY` | asisten aktif + kunci siap | sprite siap |
| `THINKING` | sedang memeriksa kunci / menunggu jawaban | sapuan gradien berputar di tepi 1 dp + titik `...` |
| `SPEAKING` | kalimat sapaan/ganti seragam/jawaban | mesin tik (ketuk = tampilkan semua), napas scaleY 1,00↔1,015, gelombang audio 4 bar bila suara aktif |
| `ALERT` | asisten aktif tetapi kunci API belum diisi | satu kilatan tepi oranye/merah + chip "Lihat log asli" / "Saran cepat" |

Sub-emosi menganggur setelah **15 detik** tanpa interaksi: `SLEEPY`, `BORED`, `SIPPING_DRINK`,
`PLAYING_TAIL`. Berganti tiap **11 detik** selama diam, tidak pernah sama dua kali berturut-turut,
dengan gelembung kaca pendek. Sentuhan, ketikan, jawaban, atau ganti seragam mengatur ulang timer.
Kalimat sumbernya bahasa Indonesia supaya bisa diterjemahkan lewat kamus i18n yang sudah ada.

## VFX per seragam

| Seragam | Aksen | Partikel | Catatan |
|---|---|---|---|
| `maid_default` | `#E11D48` | kelopak merah pelan + butiran tipis | kaca bernuansa merah muda |
| `school_casual` | `#F472B6` | bokeh hangat + serbuk/daun diagonal | lebih hangat |
| `shark_night` | `#A78BFA` | gelembung samar + kilau pelan | lebih redup (faktor 0,62) |
| `custom_pack` | `#FDA4AF` | kilau koral | mengikuti gambar pengguna |

Pengurangan beban: preset kaca **OFF** atau animasi UI dimatikan → VFX berhenti total. Hemat
Baterai → kerapatan turun ke 35%. Loop bingkai dibatasi ~30 fps dan hanya hidup selama panel
terlihat di depan.

## Liquid Glass

Bingkai memakai `ellenGlass` milik sistem yang sudah ada:

- **API 31+**: aura di belakang karakter diburamkan dengan RenderEffect (`Modifier.blur`); bila
  induk menyediakan `LocalGlassBackdrop`, kaca ikut memakai blur penuh.
- **API 26-30**: tanpa blur, hanya permukaan tembus pandang + tepi specular 1 dp.

Di Tentang, `AmberPage` memang mematikan backdrop blur (konten di belakangnya hanya tabir
dialog), jadi di sana yang terlihat adalah jalur tembus pandang dengan tepi 1 dp - sama seperti
semua kaca dialog lain.

## Penyimpanan

Pilihan seragam disimpan di SharedPreferences privat `ellen_assistant_2d`
(kunci `ellen_assistant_outfit_v1`), terpisah dari `settings.json` supaya tidak ikut cadangan
pengaturan. Nilai kosong/rusak kembali ke `maid_default`.

## Ekstensi dari JSON (nanti)

Daftar seragam dan resep VFX adalah data di `EllenOutfit` dan `OutfitVfxConfig.of`. Untuk
membacanya dari JSON nanti, cukup ganti sumber kedua fungsi itu (dan `EllenOutfit.fromId`);
UI tidak perlu berubah karena hanya mengenal id, label, warna, dan gaya partikel.

## Yang ditunda

- Pengunggah gambar di dalam aplikasi (sekarang lewat adb/berkas langsung; validasi sudah siap).
- Katalog seragam dari JSON (struktur sudah siap, pembaca belum dibuat).
- TTS/suara: parameter `voiceEnabled` sudah ada, tetapi belum ada mesin suara yang dibundel.
- Integrasi karakter 2D ke lembar Asisten AI (baru dipasang di Tentang).

## Checklist manual arm64-v8a

1. Pasang APK debug di perangkat arm64-v8a (build bawaan hanya `arm64-v8a`).
2. Buka **Tentang** dari Home: tata letak sempit (satu kolom) dan lanskap (dua kolom) tetap rapi.
3. Ganti seragam lewat pil: gambar/aksen berubah, pilihan bertahan setelah Tentang ditutup dan aplikasi dibuka ulang.
4. Ketuk karakter: riak lingkaran muncul, sapaan diketik; ketuk lagi saat mengetik menampilkan seluruh teks.
5. Diamkan 15 detik: sub-emosi menganggur + gelembung muncul; berganti tiap ~11 detik tanpa mengulang.
6. Seret karakter: gerak maksimal ±6 dp dan kembali dengan pegas saat dilepas.
7. Nyalakan **Hemat Baterai**: jumlah partikel turun. Set kaca ke **Mati**: partikel berhenti.
8. Tekan Home atau buka game saat Tentang terbuka: tidak ada animasi yang berjalan di latar; saat kembali, panel mulai lagi.
9. Taruh PNG valid di `filesDir/assistant_2d/maid_default/idle.png`, pilih Maid: gambar pengguna tampil. Taruh `.jpg`: diabaikan.
10. Perangkat/emulator API 26-30: tanpa blur, tepi 1 dp tetap terlihat. API 31+: aura di belakang karakter tampak diburamkan.
11. Gulir halaman Tentang: tetap mulus, tanpa lonjakan memori; buka-tutup berulang tidak menumpuk timer.
