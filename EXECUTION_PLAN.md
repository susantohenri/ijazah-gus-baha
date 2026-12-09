# Execution Plan — YouTube Gallery (Konten Gus Baha)

> Status: **Disetujui — siap masuk Fase 1**
> Basis: `README.md` (MVP) + `data.json` (5 galeri × 8 video = 40 video, hasil konversi `Konten.md`)

---

## 1. Tujuan

Membangun aplikasi Android native (Kotlin + Jetpack Compose) yang:

1. Mengambil katalog galeri dari satu file JSON publik (GitHub Raw).
2. Menampilkan daftar galeri dan daftar video per galeri.
3. Memutar video lewat **YouTube IFrame Player API** di dalam aplikasi.
4. Mendukung navigasi Play / Next / Previous.
5. Menampilkan loading, empty, dan error state yang layak.
6. Update konten **tanpa update aplikasi** — cukup edit `data.json` → commit.

---

## 2. Keputusan Teknis (final)

| Area | Keputusan | Alasan |
|---|---|---|
| Bahasa | Kotlin 2.x | Sesuai README |
| UI | Jetpack Compose + Material 3 | Sesuai README, development cepat |
| Arsitektur | MVVM sederhana + `StateFlow`, manual DI (`AppContainer`) | Menghindari over-engineering Hilt untuk MVP |
| Networking | Retrofit + OkHttp + kotlinx.serialization | Ringan, mudah dites dengan MockWebServer |
| Image loading | Coil Compose | Standar Compose |
| Player | `WebView` + IFrame API (asset lokal `player.html`) | YouTube Android Player API sudah deprecated; IFrame API satu-satunya opsi resmi in-app |
| Navigasi | Navigation Compose | Satu activity, 3 layar |
| Hosting JSON | GitHub Raw: `https://raw.githubusercontent.com/susantohenri/ijazah-gus-baha/main/data.json` | Final, repo ini |
| Sumber konten | `data.json` sebagai source of truth | `Konten.md` sudah dikonversi sekali lalu dihapus |
| Nama aplikasi | **Ijazah Gus Baha** | Final |
| Package name | `com.henrisusanto.creativeislandhub` | Final |
| Lokasi project | `android/` | Aplikasi dipisah dari data & dokumentasi |
| Tampilan daftar | List sederhana (bukan ala YouTube) | Final |
| minSdk / targetSdk | 24 / 36 | Cakupan device luas, patuh kebijakan Play terbaru |
| Testing | JUnit4, MockWebServer, Compose UI Test | Standar Android |

**Catatan player:** tidak perlu API key untuk IFrame embed. Namun video bisa menolak embed (error 101/150) — harus ditangani, bukan diasumsikan selalu bisa diputar.

---

## 3. Prasyarat

- [ ] Android Studio terbaru + JDK 17 + Android SDK 36.
- [ ] Repo GitHub publik untuk `data.json` (bisa repo ini atau repo terpisah).
- [ ] URL raw final: `https://raw.githubusercontent.com/susantohenri/ijazah-gus-baha/main/data.json`.
- [ ] Emulator/device fisik dengan WebView modern (uji minimal 1 device fisik).
- [ ] Hak/kepatuhan untuk menampilkan video pihak ketiga via embed (bukan download stream).

---

## 4. Deliverables

| # | Deliverable | Fase |
|---|---|---|
| D1 | Project Android di `android/` yang bisa build & run | 1 |
| D2 | `data.json` tervalidasi (5 galeri, 40 video) | 2 |
| D3 | Layar Galeri + Playlist dengan state lengkap | 3 |
| D4 | Layar Player IFrame + Next/Previous | 4 |
| D5 | Penanganan error, lifecycle, embedding restriction | 5 |
| D6 | Unit test + UI test + hasil QA matrix | 6 |
| D7 | APK/AAB release candidate + dokumen rilis | 7 |

---

## 5. Fase Eksekusi

### Peta Paralelisasi

Fase 1 adalah prasyarat Fase 2–7. Setelah Fase 1 selesai, tiga jalur berikut bisa dikerjakan bersamaan: **Fase 2 (data layer) + Fase 3 (UI) + Fase 4 (player)**.

| Fase | Bisa paralel dengan | Catatan |
|---|---|---|
| 0 — Validasi | Fase 1 — Setup | Cek embed tidak memblokir scaffold |
| 2 — Data layer | Fase 3 — UI, Fase 4 — Player | UI pakai fake repository dulu |
| 3 — UI | Fase 2 — Data layer, Fase 4 — Player | Integrasi setelah model & repository siap |
| 4 — Player | Fase 2 — Data layer, Fase 3 — UI | Integrasi penuh setelah navigasi + model siap |
| 5 — Robustness | Fase 4, Fase 6 | Compliance & aksesibilitas bisa dicek lebih awal; cache offline butuh data layer |
| 6 — Test & QA | Fase 2–5 | Unit test ditulis bersama modul; QA end-to-end setelah integrasi |
| 7 — Release | Fase 6 | Signing/R8 bisa disiapkan lebih awal; build final setelah QA |

### Fase 0 — Validasi & Finalisasi Keputusan
> ⚡ **Bisa paralel:** pengecekan embed bisa berjalan bersamaan dengan Fase 1.

**Tugas**
- [x] Konfirmasi package name (`com.henrisusanto.creativeislandhub`), nama aplikasi (**Ijazah Gus Baha**), dan URL JSON (repo ini).
- [ ] Cek 5–10 video sampel: apakah embedding diizinkan (buka via `youtube.com/embed/<id>`).
- [ ] Tetapkan boundary behavior player: Next/Prev **disabled** di ujung list (bukan wrap-around).
- [ ] Tetapkan bahasa UI: Indonesia.

**Output:** daftar keputusan final (bisa ditambahkan ke README).
**Gate:** tidak ada pertanyaan terbuka yang memblokir Fase 1.

---

### Fase 1 — Setup Project
> 🔒 **Titik sinkron:** semua fase lain menunggu project selesai di-setup dan bisa di-build.

**Tugas**
- [ ] Buat project Android baru (Empty Compose Activity) di folder `android/`, package `com.henrisusanto.creativeislandhub`.
- [ ] Konfigurasi Gradle: Compose BOM, Navigation, Retrofit, OkHttp, kotlinx.serialization, Coil.
- [ ] Tambahkan `BuildConfig.CONTENT_URL` dari `gradle.properties`.
- [ ] Buat struktur folder sesuai README:
  ```text
  android/
  └── app/src/main/java/com/henrisusanto/creativeislandhub/
      ├── data/model/
      ├── data/remote/
      ├── data/repository/
      ├── ui/gallery/
      ├── ui/playlist/
      ├── ui/player/
      ├── viewmodel/
      └── MainActivity.kt
  ```
- [ ] Setup `AppContainer` (manual DI) + `Application` class.
- [ ] Pastikan build APK debug sukses dan app menampilkan layar kosong + judul.

**Output:** D1.
**Gate:** `./gradlew assembleDebug` (dijalankan dari `android/`) hijau, app ter-install dan terbuka tanpa crash.

---

### Fase 2 — Konten & Data Layer
> ⚡ **Bisa paralel:** dengan Fase 3 (UI pakai fake repository) dan Fase 4 (asset `player.html` + WebView).

**Tugas**
- [x] Tentukan schema final `data.json` (lihat §6) + `version`/`updatedAt`.
- [x] Generate `data.json` dari `Konten.md`: 5 galeri × 8 video = 40 video, lengkap dengan `thumbnail` dan `durationSeconds`. `Konten.md` dihapus setelah konversi.
- [x] `data.json` sudah di-commit ke repo ini (branch `main`) dan tersedia via GitHub Raw.
- [ ] Model Kotlin `Gallery`, `Video`, `GalleryResponse` (`@Serializable`).
- [ ] `ContentApi` (Retrofit) + `ContentRepository`:
  - [ ] Fetch + parse.
  - [ ] Mapping error → `Result`/sealed error (network, parse, empty).
  - [ ] Cache HTTP (OkHttp, ETag) + fallback cache bila offline (opsional, lihat Fase 5).
- [ ] Unit test parser URL & generator fixture minimal.

**Output:** D2 + data layer siap dipakai UI.
**Gate:** `data.json` lolos validasi (5 galeri, 8 video/galeri, semua URL valid) dan repository test hijau.

---

### Fase 3 — UI Galeri & Playlist
> ⚡ **Bisa paralel:** dengan Fase 2 dan Fase 4; gunakan fake repository sampai data layer siap.

**Tugas**
- [ ] `GalleryViewModel`: load sekali, expose `UiState` (Loading / Success / Empty / Error).
- [ ] Layar Galeri:
  - [ ] Grid/list kartu (thumbnail 16:9, judul, jumlah video).
  - [ ] Loading skeleton/shimmer sederhana.
  - [ ] Error state + tombol **Coba Lagi**.
  - [ ] Empty state.
  - [ ] Klik kartu → navigasi ke Playlist.
- [ ] Layar Playlist:
  - [ ] Header galeri (judul + jumlah video).
  - [ ] List video: thumbnail, judul, durasi.
  - [ ] Klik video → Player dengan index awal yang benar.
  - [ ] Tombol back.
- [ ] Navigasi Compose: `gallery` → `playlist/{galleryId}` → `player/{galleryId}/{videoIndex}`.
- [ ] Pratinjau dengan data asli dari GitHub Raw.

**Output:** D3.
**Gate:** 5 galeri tampil, tiap galeri menampilkan 8 video, rotasi layar tidak kehilangan state (atau reload wajar), error jaringan menampilkan retry yang berfungsi.

---

### Fase 4 — Player YouTube IFrame ⚠️ Critical Path
> ⚡ **Bisa paralel:** komponen player bisa dibangun bersamaan dengan Fase 2–3; integrasi penuh setelah model + navigasi siap.

**Tugas**
- [ ] Buat `assets/player.html`:
  - [ ] Load `https://www.youtube.com/iframe_api`.
  - [ ] `loadVideo(videoId, autoplay)`, `play()`, `pause()`.
  - [ ] Event → JavascriptInterface: `onReady`, `onStateChange`, `onError`.
  - [ ] Parameter: `playsinline=1`, `rel=0`, `modestbranding=1` (tidak menyembunyikan branding wajib).
- [ ] `PlayerScreen` + `AndroidView(WebView)`:
  - [ ] Aktifkan JavaScript + DOM storage.
  - [ ] Load via `WebViewAssetLoader` (hindari `file://`).
  - [ ] Terima callback ready/state/error → `PlayerViewModel`.
  - [ ] Judul video aktif + tombol Prev/Next (disabled di ujung list).
  - [ ] Pause saat app ke background (`ON_STOP`), resume tidak autoplay paksa.
  - [ ] Keep screen on selama video playing.
  - [ ] Fullscreen: tangani `WebChromeClient.onShowCustomView` (minimal: tombol fullscreen berfungsi / fallback terkunci portrait).
- [ ] Error handling:
  - [ ] `101/150` (embed dilarang) → snackbar "Video tidak dapat diputar di aplikasi" + tombol Next.
  - [ ] Video tidak tersedia/dihapus → pesan serupa.
  - [ ] Autoplay diblokir → tampilkan tombol Play overlay.
- [ ] Uji end-to-end: pilih galeri → video → next → prev → rotate → background/foreground.

**Output:** D4.
**Gate:** 3 video berbeda dari 2 galeri dapat diputar, Next/Prev konsisten dengan judul, tidak crash saat rotasi/background, error embed tertangani.

---

### Fase 5 — Robustness & Compliance
> ⚡ **Sebagian paralel:** compliance & aksesibilitas bisa dicek selama Fase 4/6; cache offline menunggu data layer.

**Tugas**
- [ ] Timeout + retry terkontrol untuk fetch JSON (mis. 10–15 detik).
- [ ] Validasi data: galeri kosong, video kosong, URL tidak valid → dilewati dengan log, bukan crash.
- [ ] Fallback thumbnail placeholder bila gambar gagal dimuat.
- [ ] Cache JSON terakhir (DataStore/file) agar app tetap bisa dibuka offline dengan data terakhir + banner "offline".
- [ ] Pastikan tidak ada stream extraction/download; hanya embed resmi.
- [ ] Sembunyikan/ tangani kontrol yang bisa melanggar ToS; branding YouTube tetap terlihat.
- [ ] Aksesibilitas dasar: content description, touch target ≥ 48dp.
- [ ] Debug logging tidak bocor di release.

**Output:** D5.
**Gate:** airplane mode → data cache tampil + banner; JSON rusak → error state; tidak ada crash dari data aneh.

---

### Fase 6 — Test & QA
> ⚡ **Sebagian paralel:** unit test ditulis bersama fase terkait; QA end-to-end setelah Fase 2–5 selesai.

**Tugas**
- [ ] Unit test:
  - [ ] `YouTubeUrlParser` (watch, youtu.be, embed, URL invalid).
  - [ ] `ContentRepository` sukses / HTTP 500 / timeout / JSON invalid (MockWebServer).
  - [ ] Deserialisasi `data.json` (valid & invalid).
- [ ] Compose UI test:
  - [ ] Galeri → Playlist menampilkan item.
  - [ ] Error state → retry.
- [ ] QA matrix manual (minimal 2 device/emulator, 1 device fisik):
  - [ ] Fresh install, slow network (throttle), airplane mode, rotasi, background/foreground, back stack, video embed restriction, daftar panjang (scroll).
- [ ] Catat bug + prioritas (P0 blocker / P1 / P2), perbaiki P0/P1.

**Output:** D6 + laporan QA singkat.
**Gate:** tidak ada bug P0/P1; seluruh acceptance criteria MVP terpenuhi.

---

### Fase 7 — Release Preparation
> ⚡ **Sebagian paralel:** signing & R8 config bisa disiapkan lebih awal; build final menunggu QA.

**Tugas**
- [ ] Versioning `1.0.0` (`versionCode 1`), signing config release.
- [ ] R8/ProGuard rules (Retrofit, serialization, JS interface).
- [ ] Build AAB release + uji di device.
- [ ] Dokumen rilis: cara update konten, URL JSON, changelog.
- [ ] Kebijakan privasi sederhana (tidak mengumpulkan data pribadi; hanya network + YouTube embed).
- [ ] Play Console: internal testing track, data safety, content rating.
- [ ] (Opsional) GitHub Actions: build debug + unit test tiap push.

**Output:** D7.
**Gate:** AAB ter-upload ke internal testing dan lolos review otomatis.

---

## 6. Schema `data.json` Final

```json
{
  "version": 1,
  "updatedAt": "2026-12-09",
  "galleries": [
    {
      "id": "rezeki-kerja-kehidupan",
      "title": "Rezeki, Kerja & Kehidupan",
      "thumbnail": "https://i.ytimg.com/vi/25O9SeZcbJg/hqdefault.jpg",
      "videos": [
        {
          "id": "25O9SeZcbJg",
          "title": "Gus Baha kalau rezeki sudah diatur kenapa harus kerja?",
          "youtubeUrl": "https://www.youtube.com/watch?v=25O9SeZcbJg",
          "durationSeconds": 54
        }
      ]
    }
  ]
}
```

Aturan:
- `gallery.id`: slug unik, stabil (jangan berubah saat judul diedit).
- `video.id`: YouTube video ID (11 karakter) — bukan `video-001`.
- `durationSeconds`: opsional, untuk tampilan; bukan syarat playback.
- `thumbnail`: wajib; jika kosong, app pakai thumbnail video pertama.
- Schema version dinaikkan bila ada breaking change; app menolak versi yang tidak dikenal dengan pesan update.

---

## 7. Definition of Done (MVP)

- [ ] 5 galeri dan 40 video termuat dari GitHub Raw tanpa update APK.
- [ ] Galeri menampilkan thumbnail, judul, dan jumlah video.
- [ ] Playlist menampilkan seluruh video beserta durasi.
- [ ] Video diputar via IFrame resmi; Play/Next/Prev berfungsi.
- [ ] Loading, error jaringan, empty, dan video-unavailable state tampil benar.
- [ ] Rotasi, background/foreground, dan back navigation tidak crash.
- [ ] Tidak ada pelanggaran playback compliance (tanpa download stream / bypass ads).
- [ ] Unit test & UI test utama hijau.
- [ ] AAB release ter-build dan teruji di device fisik.
- [x] `data.json` ter-commit dan dapat diakses lewat URL GitHub Raw.

---

## 8. Risiko & Mitigasi

| Risiko | Dampak | Mitigasi |
|---|---|---|
| Video menolak embed (101/150) | Player gagal untuk video tertentu | Deteksi error, pesan jelas, tombol Next; uji sampel sebelum rilis |
| WebView + IFrame lifecycle bug (suara tetap jalan, fullscreen rusak) | Pengalaman buruk | Pause on stop, uji matrix device, fullscreen custom view |
| Autoplay diblokir WebView | Video tidak langsung main | Overlay tombol Play; jangan asumsikan autoplay |
| GitHub Raw down / rate limit | Konten tidak termuat | Cache JSON terakhir + ETag + retry |
| Schema `data.json` berubah | App crash parse | `version` field, validasi, toleransi field opsional |
| Play Store policy (konten pihak ketiga) | Review ditolak | Hanya embed resmi, branding utuh, hak konten jelas, privacy policy |
| Player IFrame bermasalah | Rilis tertunda | Fallback: buka video di aplikasi YouTube via Intent jika embed gagal total |

---

## 9. Status & Langkah Berikutnya

**Sudah selesai:**
- [x] Keputusan final: nama aplikasi **Ijazah Gus Baha**, package `com.henrisusanto.creativeislandhub`, host repo ini, tampilan list sederhana.
- [x] `data.json` digenerate dari `Konten.md` (5 galeri, 40 video); `Konten.md` dihapus.
- [x] `data.json` sudah di-commit dan tersedia di GitHub Raw.

**Berikutnya:**
1. Jalankan Fase 0 (cek embed sampel).
2. Mulai Fase 1: scaffold project di folder `android/`.
