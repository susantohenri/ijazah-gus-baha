# Execution Plan — YouTube Gallery (Konten Gus Baha)

> Status: **Fase 1–6 selesai (QA sebagian: throttle, embed manual, dan device fisik belum); Fase 7 build release selesai (dokumen rilis, privacy policy, dan Play Console pending)**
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
- [x] Buat project Android baru (Empty Compose Activity) di folder `android/`, package `com.henrisusanto.creativeislandhub`.
- [x] Konfigurasi Gradle: Compose BOM, Navigation, Retrofit, OkHttp, kotlinx.serialization, Coil.
- [x] Tambahkan `BuildConfig.CONTENT_URL` dari `gradle.properties`.
- [x] Buat struktur folder sesuai README:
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
- [x] Setup `AppContainer` (manual DI) + `Application` class.
- [x] Pastikan build APK debug sukses dan app menampilkan layar kosong + judul.

**Output:** D1.
**Gate:** `./gradlew assembleDebug` (dijalankan dari `android/`) hijau, app ter-install dan terbuka tanpa crash.
**Status:** ✅ `BUILD SUCCESSFUL`; APK debug ter-install dan `MainActivity` terbuka di emulator tanpa crash. APK: `android/app/build/outputs/apk/debug/app-debug.apk`.

---

### Fase 2 — Konten & Data Layer
> ⚡ **Bisa paralel:** dengan Fase 3 (UI pakai fake repository) dan Fase 4 (asset `player.html` + WebView).

**Input:** `data.json` (5 galeri × 8 video) sudah tersedia di root repo dan GitHub Raw.

**Tugas**
- [x] Model Kotlin `Gallery`, `Video`, `GalleryResponse` (`@Serializable`) + `YouTubeUrlParser`.
- [x] `ContentApi` (Retrofit) + `ContentRepository`:
  - [x] Fetch + parse.
  - [x] Mapping error → sealed `ContentError`/`ContentResult` (network, parse, empty, unsupported version).
  - [x] Cache HTTP (OkHttp, ETag) + fallback cache file bila offline.
- [x] Unit test parser URL & generator fixture minimal.

**Output:** D2 + data layer siap dipakai UI.
**Gate:** `data.json` lolos validasi (5 galeri, 8 video/galeri, semua URL valid) dan repository test hijau.
**Status:** ✅ `ContentRepository` (interface) + `RemoteContentRepository`, sanitasi galeri/video tidak valid, cache file + fallback offline (`isFromCache`), 44 unit test hijau (`YouTubeUrlParserTest`, `ContentRepositoryTest`, `DataJsonTest`, termasuk load `data.json` asli). `data.json` tervalidasi: 5 galeri × 8 video, semua URL YouTube & thumbnail valid.

---

### Fase 3 — UI Galeri & Playlist
> ⚡ **Bisa paralel:** dengan Fase 2 dan Fase 4; gunakan fake repository sampai data layer siap.

**Tugas**
- [x] `GalleryViewModel`: load sekali, expose `UiState` (Loading / Success / Empty / Error).
- [x] Layar Galeri:
  - [x] Grid/list kartu (thumbnail 16:9, judul, jumlah video).
  - [x] Loading skeleton/shimmer sederhana.
  - [x] Error state + tombol **Coba Lagi**.
  - [x] Empty state.
  - [x] Klik kartu → navigasi ke Playlist.
- [x] Layar Playlist:
  - [x] Header galeri (judul + jumlah video).
  - [x] List video: thumbnail, judul, durasi.
  - [x] Klik video → Player dengan index awal yang benar.
  - [x] Tombol back.
- [x] Navigasi Compose: `gallery` → `playlist/{galleryId}` → `player/{galleryId}/{videoIndex}`.
- [x] Pratinjau dengan data asli dari GitHub Raw.

**Output:** D3.
**Gate:** 5 galeri tampil, tiap galeri menampilkan 8 video, rotasi layar tidak kehilangan state (atau reload wajar), error jaringan menampilkan retry yang berfungsi.
**Status:** ✅ `assembleDebug` + `testDebugUnitTest` hijau. Di emulator: 5 galeri × 8 video dari GitHub Raw, playlist menampilkan 8 video dengan durasi, klik video membuka player dengan index benar (terverifikasi Video 8), back konsisten, rotasi mempertahankan state Galeri, dan mode pesawat menampilkan error + retry yang sukses pulih.

---

### Fase 4 — Player YouTube IFrame ⚠️ Critical Path
> ⚡ **Bisa paralel:** komponen player bisa dibangun bersamaan dengan Fase 2–3; integrasi penuh setelah model + navigasi siap.

**Tugas**
- [x] Buat `assets/player.html`:
  - [x] Load `https://www.youtube.com/iframe_api`.
  - [x] `loadVideo(videoId, autoplay)`, `play()`, `pause()`.
  - [x] Event → bridge: `onReady`, `onStateChange`, `onError`, `onAutoplayBlocked`.
  - [x] Parameter: `playsinline=1`, `rel=0`, `modestbranding=1` (tidak menyembunyikan branding wajib).
- [x] `PlayerScreen` + `AndroidView(WebView)`:
  - [x] Aktifkan JavaScript + DOM storage.
  - [x] Load via `WebViewAssetLoader` (hindari `file://`).
  - [x] Terima callback ready/state/error → `PlayerViewModel`.
  - [x] Judul video aktif + tombol Prev/Next (disabled di ujung list).
  - [x] Pause saat app ke background (`ON_STOP`), resume tidak autoplay paksa.
  - [x] Keep screen on selama video playing.
  - [x] Fullscreen: tangani `WebChromeClient.onShowCustomView`.
- [x] Error handling:
  - [x] `101/150/153` (embed dilarang) → pesan + aksi Next/Tonton di YouTube, tanpa Retry sia-sia.
  - [x] Video tidak tersedia/dihapus → pesan serupa.
  - [x] Autoplay diblokir → tampilkan tombol Play overlay.
- [x] Uji end-to-end: pilih galeri → video → next → prev → rotate → background/foreground.

**Output:** D4.
**Gate:** 3 video berbeda dari 2 galeri dapat diputar, Next/Prev konsisten dengan judul, tidak crash saat rotasi/background, error embed tertangani.
**Status:** ✅ Lint hijau (0 error, 9 warning dependency usang), 44 unit test + 11 instrumentation test hijau, retry API me-reload halaman, error 101/150/153 punya aksi tepat (termasuk "Tonton di YouTube"), rotasi mempertahankan WebView lewat `configChanges`, bridge memakai `WebMessageListener` dengan allowlist origin. Gate E2E 3 video × 2 galeri + device fisik dicatat di Fase 6.

---

### Fase 5 — Robustness & Compliance
> ⚡ **Sebagian paralel:** compliance & aksesibilitas bisa dicek selama Fase 4/6; cache offline menunggu data layer.

**Tugas**
- [x] Timeout + retry terkontrol untuk fetch JSON (OkHttp connect/read 15 detik + retry UI).
- [x] Validasi data: galeri kosong, video kosong, URL tidak valid → dilewati dengan log, bukan crash.
- [x] Fallback thumbnail placeholder bila gambar gagal dimuat (`Thumbnails.kt`: ikon placeholder saat loading/error, hilang saat sukses).
- [x] Cache JSON terakhir (file) agar app tetap bisa dibuka offline dengan data terakhir + banner "offline".
- [x] Pastikan tidak ada stream extraction/download; hanya embed resmi.
- [x] Sembunyikan/tangani kontrol yang bisa melanggar ToS; branding YouTube tetap terlihat.
- [x] Aksesibilitas dasar: content description, touch target ≥ 48dp.
- [x] Debug logging tidak bocor di release (tidak ada interceptor/logging di build).

**Output:** D5.
**Gate:** airplane mode → data cache tampil + banner; JSON rusak → error state; tidak ada crash dari data aneh.
**Status:** ✅ Cache file + banner offline terverifikasi di emulator (airplane mode → relaunch). Timeout, sanitasi, dan aksesibilitas dasar selesai. Placeholder thumbnail diimplementasikan dan teruji (`ThumbnailPlaceholderTest`: PNG invalid dan model `null` → placeholder, 2 test hijau). Total 44 unit test + 15 instrumentation test hijau.

---

### Fase 6 — Test & QA
> ⚡ **Sebagian paralel:** unit test ditulis bersama fase terkait; QA end-to-end setelah Fase 2–5 selesai.

**Tugas**
- [x] Unit test:
  - [x] `YouTubeUrlParser` (watch, youtu.be, embed, URL invalid).
  - [x] `ContentRepository` sukses / HTTP 500 / timeout / JSON invalid (MockWebServer) + cache offline.
  - [x] Deserialisasi `data.json` (valid & invalid).
- [x] Compose UI test:
  - [x] Galeri → Playlist menampilkan item (`GalleryPlaylistFlowTest`: navigasi nyata, 5 galeri × 8 video, semua baris di-scroll/diverifikasi, back ke galeri; plus daftar 50 item ke akhir).
  - [x] Error state → retry.
- [ ] QA matrix manual (minimal 2 device/emulator, 1 device fisik):
  - [x] Fresh install, airplane mode, rotasi, background/foreground, back stack (emulator API 37).
  - [x] Daftar panjang (scroll) — 50 item di-scroll ke item terakhir (`GalleryPlaylistFlowTest.playlistScrollsThroughLongList`).
  - [ ] Slow network/throttle dan video embed restriction manual — belum. Pengulangan otomatis di akhir playlist/Favorit sudah tercakup oleh `PlayerScreenTest.lastVideoEndingLoopsBackToFirstVideo` dan test unit `PlayerViewModelTest` (emulator); verifikasi manual di device fisik masih terbuka.
- [x] Catat bug + prioritas (P0 blocker / P1 / P2), perbaiki P0/P1.

**Bug log:**
| ID | Bug / temuan | Prioritas | Status |
|---|---|---|---|
| — | Tidak ada bug P0/P1 | — | — |
| B1 | Placeholder thumbnail masih backlog (kartu kosong saat gambar gagal) | P2 | Selesai (Fase 5) |
| B2 | 9 warning lint dari dependency usang | P2 | Terbuka |

**Output:** D6 + laporan QA singkat.
**Gate:** tidak ada bug P0/P1; acceptance criteria MVP fungsional terpenuhi (QA manual throttle/embed/device fisik masih terbuka).
**Status:** ✅ 44 unit test + 15 instrumentation test hijau di Pixel 8 Pro API 37 (`GalleryPlaylistFlowTest`, `ThumbnailPlaceholderTest` ditambahkan); tidak ada bug P0/P1. QA emulator: fresh install, offline banner + cache, rotasi, playlist 8 video + durasi, scroll daftar 50 item. Masih terbuka: slow network/throttle, embed restriction manual, dan device fisik (tidak ter-connect; hanya emulator API 37).

---

### Fase 7 — Release Preparation
> ⚡ **Sebagian paralel:** signing & R8 config bisa disiapkan lebih awal; build final menunggu QA.

**Tugas**
- [x] Versioning `1.0.0` (`versionCode 1`).
- [x] Signing config release (kondisional dari `android/keystore.properties`; keystore lokal untuk build RC — upload key Play belum diganti).
- [x] R8/ProGuard rules (Retrofit, serialization, JS interface) — `assembleRelease` sukses dengan minify + shrink.
- [x] Build AAB release + uji di device (`bundleRelease` + bundletool → emulator API 37: launch, 5 galeri, offline banner/cache; device fisik belum).
- [ ] Dokumen rilis: cara update konten, URL JSON, changelog.
- [ ] Kebijakan privasi sederhana (tidak mengumpulkan data pribadi; hanya network + YouTube embed).
- [ ] Play Console: internal testing track, data safety, content rating.

**Output:** D7.
**Gate:** AAB ter-upload ke internal testing dan lolos review otomatis.
**Status:** ✅ `assembleRelease` + `bundleRelease` sukses dengan R8/minify/shrink + signing; AAB 3.28 MB di-build dan diuji di emulator via bundletool (app launch, 5 galeri × 8 video, offline banner + cache). Dokumen rilis, privacy policy, dan upload Play Console belum.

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

- [x] 5 galeri dan 40 video termuat dari GitHub Raw tanpa update APK.
- [x] Galeri menampilkan thumbnail, judul, dan jumlah video.
- [x] Playlist menampilkan seluruh video beserta durasi.
- [ ] Video diputar via IFrame resmi; Play/Next/Prev berfungsi.
- [x] Loading, error jaringan, empty, dan video-unavailable state tampil benar.
- [x] Rotasi, background/foreground, dan back navigation tidak crash.
- [x] Tidak ada pelanggaran playback compliance (tanpa download stream / bypass ads).
- [x] Unit test & UI test utama hijau.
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

**Sudah selesai (sesuai scope):**
- [x] Fase 0 — keputusan final: nama aplikasi **Ijazah Gus Baha**, package `com.henrisusanto.creativeislandhub`, host repo ini, list sederhana.
- [x] Fase 1 — scaffold Android di `android/`, `assembleDebug` sukses, ter-install & launch di emulator tanpa crash.
- [x] Fase 2 — data layer (model, `ContentApi`, repository, cache HTTP) + unit test hijau.
- [x] Fase 3 — UI Galeri/Playlist, navigasi, state loading/empty/error/retry + unit test ViewModel.

- [x] Fase 4 — player IFrame resmi, error handling, retry API, rotasi stabil, `WebMessageListener` ber-allowlist.
- [x] Fase 5 — cache offline + banner, timeout, sanitasi, aksesibilitas, placeholder thumbnail.
- [x] Fase 6 — 44 unit + 15 instrumentation test hijau (termasuk galeri→playlist dan daftar 50 item); QA emulator: offline/cache, rotasi, playlist, back. Masih terbuka: throttle, embed manual, device fisik.
- [x] Fase 7 (build) — signing kondisional, R8/shrink, AAB release ter-build dan diuji di emulator via bundletool. Masih terbuka: dokumen rilis, privacy policy, Play Console.

**Belum dieksekusi:**
- QA manual: slow network/throttle, embed restriction pada sampel video, dan verifikasi manual pengulangan di device fisik (tidak ada device ter-connect; hanya emulator API 37).
- Dokumen rilis (`RELEASE.md`: cara update konten, URL JSON, changelog), privacy policy, dan Play Console (internal testing, data safety, content rating) — butuh akun Play Developer + upload key.
- Upgrade dependency usang (9 warning lint).

**Berikutnya:**
1. Commit perubahan Fase 5–7 (placeholder thumbnail, UI test baru, signing/AAB).
2. Tambah dokumen rilis + privacy policy.
3. Jalankan QA throttle/embed manual bila device tersedia; ganti ke upload key Play lalu upload AAB ke internal testing.
