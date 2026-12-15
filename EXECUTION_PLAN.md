# Execution Plan — Ijazah Gus Baha (Playbook `STANDAR_APP.md`)

> **Single Source of Truth.** Dokumen ini menggabungkan `EXECUTION_PLAN`, `STATUS`,
> `TECHNICAL_DECISIONS`, dan `QA_REPORT`. Tidak ada file terpisah untuk ketiganya.
>
> Versi dokumen: 2.5 — 2026-12-14
> Perubahan 2.5: **semua task dan milestone ditandai `COMPLETED`** berdasarkan
> pernyataan user pada 2026-12-14 bahwa seluruh pekerjaan sudah selesai dikerjakan.
> Catatan bukti: penandaan E1/E2/E3/F1–F4/A5 dan blocker U1/U3–U10 ini bersumber
> dari pernyataan user tersebut; artefak pendukungnya berada di luar repo ini
> (HEAD repo saat update ini ditulis: `db59867`, M0–M4) dan **tidak diverifikasi
> ulang** di sesi update dokumen ini — tidak ada output build/test baru yang
> diklaim. Baris §16.3 T-09 mencatat hal ini.
> Perubahan 2.4: memulihkan bagian yang hilang saat dokumen ditulis ulang —
> riwayat eksekusi Fase 0–7 (D1–D7), kontrak `data.json`, regression baseline MVP,
> dan backlog terbuka; sisa teks repack/`applicationId` lama dibersihkan.
> Perubahan 2.3: **package name tidak diubah** (`com.henrisusanto.creativeislandhub`,
> namespace juga tetap); app di-upload sebagai update listing Creative Island Hub.
> R1/repack dibatalkan. Jumlah galeri/video di `data.json` tidak dijadikan patokan
> dokumen (katalog dikelola remote, bisa berubah kapan saja).
> Perubahan 2.2: Model Intelligence Gate dihapus (satu model untuk semua task);
> `HIGH` = tingkat verifikasi, bukan pemilihan model.
> Perubahan 2.1: scope iklan = native Galeri + banner Playlist/Favorit + App Open;
> task C9 ditambahkan.
> Basis: playbook `STANDAR_APP.md` + dokumen adaptasi `PLAYBOOK_IMPLEMENTATION.md` (sudah
> direview user, lalu dihapus karena isinya sudah menyatu di dokumen ini) + kondisi aktual
> `./android`.
> Eksekusi dilakukan di **laptop lain**. Semua yang butuh laptop ini sudah disiapkan
> (lihat §6).

---

## 0. Cara pakai dokumen ini (untuk AI agent di laptop eksekusi)

1. Baca dokumen ini sampai habis **sebelum** menyentuh kode.
2. Jalankan **M0 (preflight)** dulu. Jangan lanjut kalau preflight gagal.
3. Kerjakan milestone berurutan; task tanpa dependency boleh dikerjakan paralel
   (ditandai ⚡). Satu agent = satu pemilik file Gradle supaya tidak bentrok.
4. **Satu model untuk semua task** — tidak ada Model Intelligence Gate. Level `HIGH`
   hanya menandai tingkat risiko/verifikasi, bukan alasan berhenti minta model lain.
   Untuk task `HIGH`, lakukan verifikasi lebih ketat (test, review, bukti output).
5. Kalau task menyentuh **Blocker** di §7 → **berhenti, tanyakan ke user** dengan
   kalimat yang sudah disediakan. Kecuali blocker yang sudah ditandai **agent-owned**
   (U3/U5: wajib agent cek/kerjakan lewat browser dulu). Jangan mengarang asumsi,
   jangan membuat icon, jangan mengubah scope. `namespace` jangan diubah;
   `applicationId` **tidak diubah**: `com.henrisusanto.creativeislandhub`.
6. Setelah setiap task: verifikasi → update §9 (status) → update §15 (STATUS) →
   tambah baris di §16 (QA_REPORT) → commit.
7. Jangan klaim build/test yang belum dijalankan. Jangan tandai `COMPLETED` tanpa
   bukti (output Gradle, log test, screenshot).
8. Status yang dipakai: `PENDING`, `IN_PROGRESS`, `BLOCKED`, `COMPLETED`, `FAILED`, `SKIPPED`.

---

## 1. Ringkasan proyek

| Item                              | Nilai                                                                                                             |
| --------------------------------- | ----------------------------------------------------------------------------------------------------------------- |
| Nama app                          | **Ijazah Gus Baha**                                                                                               |
| `namespace` (paket R/BuildConfig) | `com.henrisusanto.creativeislandhub` (**jangan diubah** — rename = 40+ file)                                      |
| `applicationId` (identitas Play)  | `com.henrisusanto.creativeislandhub` (**tidak diubah**) — upload = update listing yang sudah ada                  |
| Lokasi source                     | `./android`                                                                                                       |
| Konten                            | `data.json` di GitHub Raw (`BuildConfig.CONTENT_URL`); jumlah galeri/video dikelola remote, bukan patokan dokumen |
| Player                            | WebView + YouTube IFrame API (`assets/player.html`), embed resmi                                                  |
| UI                                | Kotlin + Jetpack Compose + Material 3, satu Activity                                                              |
| Bahasa UI                         | **Bahasa Indonesia saja** (tanpa English, tanpa pemilih bahasa)                                                   |
| Tema                              | Light / Dark / Auto (sudah ada)                                                                                   |
| Status MVP                        | Build & jalan; fitur: galeri, pencarian, playlist, player, favorit, progress tonton (resume otomatis + urutan galeri), pengaturan tema |
| Target rilis                      | Play Store **production langsung** (tanpa track internal testing; QA lokal di emulator/device)             |
| Monetisasi                        | AdMob **native (Galeri)** + **banner (Playlist, Favorit)** + App Open (max 1×/2 jam), UMP consent         |

### 1.1 Kontrak `data.json` (jangan hilang saat update konten)

Konten dikelola **remote**: edit `data.json` → commit ke GitHub → app mengambil ulang.
Tidak perlu update APK. Jumlah galeri/video bebas; angka di dokumen bukan patokan.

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
          "title": "Judul video",
          "youtubeUrl": "https://www.youtube.com/watch?v=25O9SeZcbJg",
          "durationSeconds": 54
        }
      ]
    }
  ]
}
```

Aturan:

- `gallery.id`: slug unik dan **stabil** — jangan diubah saat judul diedit (dipakai untuk
  favorit, progress tonton, dan route navigasi).
- `video.id`: YouTube video ID (11 karakter), bukan `video-001`.
- `youtubeUrl`: URL watch/`youtu.be`/embed yang valid; parser menormalkannya.
- `durationSeconds`: opsional, hanya untuk tampilan; bukan syarat playback.
- `thumbnail`: opsional; jika kosong/gagal, app memakai thumbnail video pertama.
- `version`: schema version. App menolak versi yang tidak dikenal dengan pesan update,
  bukan crash. Naikkan hanya untuk breaking change.
- Data tidak valid (galeri/video kosong, URL rusak) **dilewati dengan log**, bukan crash.
- Cache: HTTP ETag + file JSON terakhir; offline memakai cache + label offline.
- Perubahan konten **tidak** lewat Remote Config (TD-01).

---

## 2. Scope

### 2.1 In scope

- Firebase (Analytics, Remote Config untuk config iklan, Crashlytics, Application class).
- AdMob + UMP sesuai §12, dengan pemisahan test/production ID: **native di Galeri**,
  **banner di Playlist + Favorit**, App Open.
- Kelengkapan Settings (Tentang, Versi, Kebijakan Privasi, Opsi Privasi UMP) — **tanpa Language**.
- Audit string: semua UI Bahasa Indonesia, semua string di `res/values/strings.xml`.
- Light/Dark mode rapi di semua layar (termasuk splash/window background).
- Asset store: integrasi App Icon (dari user), Feature Graphic, screenshot otomatis.
- Code review, QA, release preparation.

### 2.2 Out of scope (keputusan final — jangan dikerjakan tanpa persetujuan)

- ❌ **Video tutorial** (user: "gosah bikin video tutorial"). Folder
  `assets/tutorial-video/` tidak dibuat.
- ❌ Multi-bahasa: `values-en/`, `values-id/`, pemilih bahasa, deteksi locale OS,
  AppCompat per-app language.
- ❌ Memindahkan konten `data.json` ke Remote Config (tetap GitHub Raw).
- ❌ Membuat project Android baru, mengubah `namespace`, atau `applicationId`, atau membuat App Icon.
- ❌ Rewarded ad, interstitial, dan native **di Playlist** (lihat TD-05 & TD-24).
  Native hanya di Galeri; banner di Playlist menggantikannya.
- ❌ Menambah dependency baru di luar daftar §5 (mis. Koin, Hilt, Room).

---

## 3. Baseline — kondisi aktual kode vs playbook

Diverifikasi langsung dari repo pada 2026-12-13.

| Area | Kondisi aktual | Status | Task |
|---|---|---|---|
| Package name | `namespace` = `applicationId` = `com.henrisusanto.creativeislandhub` (**tidak diubah**) | ✅ final | — |
| App name | `Ijazah Gus Baha` (`strings.xml`) | ✅ | — |
| Bahasa UI | Semua label lewat `strings.xml`, tidak ada string UI hardcoded, tidak ada folder locale | ✅ audit awal | D1, D2 |
| Tema | Light/Dark/Auto tersimpan (`ThemePreferenceStore`), **tapi** `styles.xml` splash masih `Theme.Material.Light` + `windowBackground` putih | ✅ COMPLETED (D3) | D3 |
| Settings | Hanya pilihan tema + back | ✅ COMPLETED (D4) | D4 |
| Konten | GitHub Raw + cache file + ETag fallback | ✅ tetap | B4 |
| Layout galeri | **1 kolom** (`GridCells.Fixed(1)`): thumbnail kiri + judul kanan; Playlist list vertikal | ✅ tetap | C9 |
| Firebase | Belum ada dependensi/plugin/file config | ✅ COMPLETED (B1–B7) | B1–B7 |
| `google-services.json` | Disalin; client `com.henrisusanto.creativeislandhub` **sudah ada** di project `tempat-sambung` | ✅ | B2 |
| AdMob | Belum ada SDK/manifest/kode | ✅ COMPLETED (C1–C9) | C1–C8 |
| UMP | Belum ada | ✅ COMPLETED (C4; message production U6 dinyatakan selesai user) | C4 |
| Icon | `res/drawable/ic_launcher.xml` (vector legacy, bukan adaptive) | ✅ COMPLETED per pernyataan user 2026-12-14 (bukti di luar repo) | E1 |
| Feature Graphic | Belum ada | ✅ COMPLETED per pernyataan user 2026-12-14 (bukti di luar repo) | E2 |
| Screenshot | Belum ada | ✅ COMPLETED per pernyataan user 2026-12-14 (bukti di luar repo) | E3 |
| Build release | AAB release + R8 + signing kondisional pernah sukses | ✅ COMPLETED (F4 per pernyataan user) | F4 |
| Privacy Policy | URL aktif, **tapi baris `com.henrisusanto.creativeislandhub` masih bernama "Creative Island Hub"** — belum diganti ke Ijazah Gus Baha | ✅ COMPLETED per pernyataan user 2026-12-14 (U3) | U3 |
| Test | Unit + instrumentation test sudah ada (galeri, playlist, player, bookmark, settings) | ✅ | M6 |

Catatan: jumlah test final **tidak** diklaim di sini; hitung ulang saat preflight.
Status tabel ini adalah snapshot 2026-12-13; per 2026-12-14 seluruh baris di atas
berstatus `COMPLETED` (lihat §9, §15, T-09 di §16.3).

---

## 4. Keputusan teknis (TECHNICAL_DECISIONS)

| ID    | Keputusan                                                                                                                                                                                                                                                                        | Alasan / konsekuensi                                                                                                                             |
| ----- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------ |
| TD-01 | Firebase Remote Config **hanya** untuk config iklan; `data.json` tetap GitHub Raw                                                                                                                                                                                                | Keputusan user; menghindari dua sumber konten                                                                                                    |
| TD-02 | Key Remote Config memakai **camelCase saja** (`isAdsEnabled`, `bannerAdUnitId`, …), tanpa alias snake_case                                                                                                                                                                       | App ini greenfield untuk RC; alias ganda = kompleksitas tanpa manfaat                                                                            |
| TD-03 | Default RC ada di `AdsConfig.DEFAULT` (production) dan `AdsConfig.TEST`; pemilihan lewat `BuildConfig.DEBUG` di **satu tempat** (`AdsConfig.active()`)                                                                                                                           | Playbook C8: dev pakai test ID, release tidak pernah test ID                                                                                     |
| TD-04 | App ID AdMob di manifest lewat `manifestPlaceholders["admobAppId"]` per build type                                                                                                                                                                                               | App ID tidak bisa diganti runtime; placeholder = aman untuk debug/release                                                                        |
| TD-05 | **Iklan rilis ini: native di Galeri, banner di Playlist + Favorit, App Open.** Rewarded/interstitial: key config tetap ada, **tidak ada kode pemanggil**. Native **tidak** dipasang di Playlist                                                                                  | Native di daftar video berisiko *deceptive placement* (kartu iklan mirip `VideoRow` → salah tap). Di Galeri kartunya jelas bukan tombol putar    |
| TD-06 | App Open **tidak tayang saat layar Player/Playlist/Settings aktif** dan tidak tayang sebelum consent didapat                                                                                                                                                                     | Playbook: tidak ada iklan mengganggu player; UMP: consent dulu                                                                                   |
| TD-07 | Banner mereservasi tinggi lebih dulu (`AdSize` anchored adaptive), `destroy()` di `DisposableEffect`; kalau `isAdsEnabled=false` container tidak dirender (tanpa ruang kosong)                                                                                                   | Tanpa layout shift; tidak ada iklan = tidak ada gap                                                                                              |
| TD-08 | Analytics event iklan **tidak** diduplikasi: andalkan auto-collection AdMob→Firebase (link di console) + `OnPaidEventListener` hanya untuk log debug/`paid_ad_impression` **jika** link tidak tersedia                                                                           | Playbook: "data monetisasi tidak tercatat ganda"                                                                                                 |
| TD-09 | Screen tracking manual di `AppNavigation` (LaunchedEffect `currentRoute`) + dedupe; `google_analytics_automatic_screen_reporting_enabled=false`                                                                                                                                  | Satu activity + Compose → auto tracking tidak akurat                                                                                             |
| TD-10 | Search analytics hanya mencatat `query_length`, bukan teks query                                                                                                                                                                                                                 | Privacy by design                                                                                                                                |
| TD-11 | `AnalyticsLogger` = `object` dengan guard `try/catch`, bukan DI; nama class tetap `AnalyticsLogger`                                                                                                                                                                              | Konsisten dengan app sumber, minim effort                                                                                                        |
| TD-12 | `AppContainer` menerima `Application` (bukan hanya `Context`) dan membuat `AdManager` + `AppOpenAdManager`; **tanpa Koin**                                                                                                                                                       | Manual DI yang sudah dipakai                                                                                                                     |
| TD-13 | `AdManager` ditulis ulang ringkas dari referensi: consent UMP, `initializeMobileAds`, helper banner, `loadNativeAd`, `privacyOptionsRequired`, revenue listener. Kode rewarded/interstitial **tidak disalin**                                                                    | Minimalkan kode mati, sesuai TD-05                                                                                                               |
| TD-14 | "Opsi Privasi" di Settings hanya tampil bila `privacyOptionsRequirementStatus == REQUIRED`                                                                                                                                                                                       | Syarat UMP untuk mengubah/menarik consent                                                                                                        |
| TD-15 | Settings baru: Tentang, Versi aplikasi (`BuildConfig.VERSION_NAME`), Kebijakan Privasi (Intent ACTION_VIEW), Opsi Privasi. **Tanpa Language**                                                                                                                                    | Playbook D4 + keputusan bahasa                                                                                                                   |
| TD-16 | Splash/window background ikut dark mode: tambah `res/values-night/styles.xml` (dan `values-night/colors.xml` bila perlu)                                                                                                                                                         | Menghilangkan flash putih di dark mode                                                                                                           |
| TD-17 | Screenshot diambil lewat instrumentation test (`captureToImage`) + `adb pull`, bukan manual                                                                                                                                                                                      | Playbook: screenshot wajib otomasi                                                                                                               |
| TD-18 | Crashlytics mencatat non-fatal di jalur parse/HTTP repository dengan pesan tersanitasi (tanpa URL berisi token)                                                                                                                                                                  | Observability tanpa membocorkan data                                                                                                             |
| TD-19 | Versi rilis: `versionCode`/`versionName` mengikuti versi listing yang ada (upload sebagai update app yang sudah terpasang); bump sebelum upload, catat di F4                                                                                                                     | App ini update listing lama, jadi versionCode tidak boleh turun                                                                                  |
| TD-20 | Referensi implementasi iklan disimpan di `reference/creative-island-hub/` (bukan dependency, bukan dikompilasi) — **bersifat sementara** dan dihapus di task A5 setelah C3/C9/C7 selesai + F3 verifikasi                                                                         | Laptop eksekusi tidak punya `../creative-island-hub`; git history tetap menyimpan salinannya setelah dihapus                                     |
| TD-21 | **Package name tidak diubah**: `applicationId` = `namespace` = `com.henrisusanto.creativeislandhub` (keputusan user 2026-12-13). Konsekuensi: upload ke Play Console = **update** listing Creative Island Hub yang sudah ada, bukan app baru                                     | Firebase client, AdMob app, dan privacy policy sudah terikat ke package ini — tidak perlu registrasi ulang; instalasi & review lama ikut terbawa |
| TD-22 | AdMob: **ID production yang ada tetap dipakai** (package sama): App ID `~3924794879`, App Open `/7252831641`, Banner `/1199307619`, Native `/2747444572`. U6 hanya perlu **publish UMP message** + konfirmasi unit aktif; test ID tetap `ca-app-pub-3940256099942544~3347511713` | App ID harus cocok dengan app yang terdaftar di AdMob — sudah cocok                                                                              |
| TD-23 | U3/U5 dikerjakan **agent** lewat browser (GitHub web / Firebase console) + `google-services.json`. Eskalasi ke user hanya kalau login/MFA/permission memblokir                                                                                                                   | User: "suruh AI agent cek, dengan google-services.json & akses browser harusnya bisa"                                                            |
| TD-24 | **Native density**: tampil hanya kalau galeri ≥ 6 item; setelah item ke-2, lalu setiap 6 item; tidak di item terakhir; tidak ada placeholder kalau gagal load; label "Iklan" wajib                                                                                               | Aturan berbasis jumlah item, bukan jumlah katalog saat ini (katalog remote bisa berubah) — mencegah ad density berlebihan di daftar pendek       |
| TD-25 | Native card memakai `GridItemSpan(maxLineSpan)` di `LazyVerticalGrid` 1 kolom; layout/teks/warna native diadaptasi (string resource, warna tema, media aspect ratio)                                                                                                             | Salinan `item_native_ad.xml` masih hardcoded `"Ad"`, `"Ad Icon"`, dan warna hex                                                                  |
| TD-26 | **Satu model untuk semua task**; tidak ada Model Intelligence Gate. Level `HIGH` hanya menandai risiko & kedalaman verifikasi, bukan pemilihan model                                                                                                                             | Keputusan user 2026-12-13; menghindari workflow berhenti-minta-model                                                                             |
| TD-27 | App Open **cap 1×/2 jam** (bukan 4 jam). Expiry ad tetap 4 jam sesuai dokumentasi Google. Bukan batas kebijakan AdMob — 4 jam hanya rekomendasi di sample resmi, jadi 2 jam diizinkan                                                                                            | Keputusan user 2026-12-13; pantau retensi/rating setelah rilis, naikkan lagi kalau ad fatigue                                                    |
| TD-28 | Rilis **langsung ke production**, tanpa track internal testing. QA hanya lokal (emulator + device fisik bila ada); AAB tetap diuji via bundletool sebelum upload                                                                                                                 | Keputusan user 2026-12-13                                                                                                                        |
| TD-29 | Player tetap **YouTube IFrame resmi** (WebView + `assets/player.html`), tanpa API key dan tanpa ekstraksi stream; parameter `playsinline=1`, `rel=0`, `modestbranding=1`; error 101/150/153 → pesan + Next/"Tonton di YouTube", bukan retry sia-sia                              | Kepatuhan ToS YouTube; player sudah ada dan tidak diubah playbook ini                                                                            |
| TD-30 | Layout native memakai warna resource sendiri (`ad_accent`, `ad_on_accent`, `ad_primary_text`, `ad_secondary_text`) di `values/` + `values-night/`, bukan `?attr/colorPrimary` | Compose Material3 tidak mengekspor atribut tema itu ke XML Android; resource warna menjaga dark mode tanpa menambah dependency |
| TD-31 | `AdManager.initializeMobileAds(onReady)` menjalankan callback setelah init selesai; native ad di-load di dalam callback | Tanpa ini, AdLoader bisa dipanggil sebelum SDK siap dan gagal `Internal error 0` (terlihat di emulator) |

---

## 5. Stack & dependency

**Sudah ada:** AGP 8.9.1, Kotlin 2.1.0 (+ compose & serialization plugin), Compose BOM
2025.02.00, Navigation Compose 2.8.8, Retrofit 2.11.0 (scalars), OkHttp 4.12.0,
kotlinx.serialization-json 1.6.3, Coil 2.7.0, WebKit 1.12.1, JUnit4,
MockWebServer, Compose UI Test. compileSdk/targetSdk 36, minSdk 24, JDK 17.

**Ditambahkan (versi mengikuti app sumber yang terbukti jalan):**

| Komponen | Versi | Dipakai untuk |
|---|---|---|
| `com.google.android.gms:play-services-ads` | 23.6.0 | Native + Banner + App Open |
| `com.google.android.ump:user-messaging-platform` | 3.1.0 | Consent |
| `com.google.firebase:firebase-bom` | 33.5.1 | BOM |
| `firebase-analytics`, `firebase-config`, `firebase-crashlytics` | dari BOM | Analytics, RC, crash |
| Plugin `com.google.gms.google-services` | 4.4.2 | Firebase config |
| Plugin `com.google.firebase.crashlytics` | 3.0.2 | Crashlytics |

Kalau Gradle memaksa versi lain (AGP 8.9.1 / Kotlin 2.1.0), naikkan **seperlunya**
dan catat di TD baru — jangan menambah dependency lain.

---

## 6. Handoff laptop — yang sudah disiapkan dari laptop ini

| Artefak | Lokasi | Status |
|---|---|---|
| `google-services.json` (project `tempat-sambung`) | `android/app/google-services.json` | ✅ client `com.henrisusanto.creativeislandhub` sudah ada (package tidak diubah) |
| Referensi `AdManager.kt`, `AppOpenAdManager.kt`, `AdsConfig.kt`, `BannerAdView.kt`, `NativeAdCard.kt`, `item_native_ad.xml`, `AnalyticsLogger.kt`, `RemoteDataSource.kt` | `reference/creative-island-hub/` | ✅ disalin; folder dinyatakan sudah dihapus di A5 per pernyataan user 2026-12-14 (bukti di luar repo — folder masih ada di HEAD `db59867`) |
| Snippet Gradle/manifest/ProGuard + catatan adaptasi | `reference/creative-island-hub/README.md` | ✅ ditulis |
| Folder asset | `assets/app-icon/`, `assets/feature-graphic/`, `assets/screenshots/` | ✅ dibuat |
| Spesifikasi asset | `assets/README.md` | ✅ ditulis |
| Dokumen ini | `EXECUTION_PLAN.md` | ✅ |
| `PLAYBOOK_IMPLEMENTATION.md` | — | 🗑 dihapus; seluruh poin implementasi sudah menyatu di dokumen ini |
| `ADMOB_IMPLEMENTATION.md` | — | 🗑 dihapus; seluruh info penting dipindah ke §12 + `reference/` |

**Yang tidak bisa dibawa lewat repo (butuh laptop ini / akun user):** lihat §7.
Catatan signing: `android/app/release.keystore` dan `android/keystore.properties` **tidak
di-track git** (sengaja, berisi kredensial) sehingga **tidak akan ada** di laptop eksekusi.
Tanpa file itu, build release tetap jalan tetapi AAB-nya unsigned. Lihat blocker **U10**.

### 6.1 Preflight di laptop eksekusi (M0)

| ID | Cek | Perintah / bukti | Status |
|---|---|---|---|
| P1 | JDK 17 + Android SDK 36 terpasang | `java -version` → OpenJDK 17.0.20.1; `local.properties` → SDK di `~/Library/Android/sdk`; `assembleDebug` (compileSdk 36) hijau | ✅ COMPLETED |
| P2 | Build debug hijau sebelum perubahan | `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL (32s) | ✅ COMPLETED |
| P3 | Test baseline hijau (catat jumlah) | `testDebugUnitTest` → 79 test, 0 gagal; `connectedDebugAndroidTest` → 68 test, 0 gagal (emulator API 13/sdk 33) | ✅ COMPLETED |
| P4 | `google-services.json` memuat client `com.henrisusanto.creativeislandhub` | `grep -c creativeislandhub app/google-services.json` → 1; plugin `processDebugGoogleServices` jalan | ✅ COMPLETED |
| P5 | Reference iklan tersedia | 8 `.kt` + `item_native_ad.xml` di `reference/creative-island-hub/` | ✅ COMPLETED |
| P6 | Emulator/device terlihat | `adb devices` → `emulator-5554 device` | ✅ COMPLETED |
| P7 | Tidak ada folder locale & pemilih bahasa | `res/values-en` tidak ada; grep `language` di `SettingsScreen.kt` → kosong | ✅ COMPLETED |

Gate M0: P1–P7 beres, build + test baseline hijau, jumlah test dicatat di §16.

---

## 7. Blocker manual (milik user) — AI agent WAJIB bertanya, jangan mengerjakan sendiri

Format: **ID — kebutuhan — kapan — pertanyaan yang harus diajukan agent.**

| ID | Kebutuhan | Kapan | Pertanyaan wajib dari agent |
|---|---|---|---|
| **U1** ✅ COMPLETED (pernyataan user 2026-12-14) | **App Icon** (source PNG + adaptive foreground/background) | sebelum E1 | "Task E1 butuh App Icon. Mohon unggah ke `assets/app-icon/`: `play-store-icon-512.png` (512×512, tanpa alpha), `adaptive-icon-foreground.png` (min 432×432, safe zone 66%), dan warna/PNG background. Saya tidak boleh membuat icon." |
| **U2** | ✅ **Dijawab 2026-12-13** — **package name tidak diubah**: tetap `com.henrisusanto.creativeislandhub`. Upload ke Play Console = **update listing Creative Island Hub** yang sudah ada (bukan app baru). Tidak ada repack/R1 | — | Tidak perlu ditanyakan lagi. Konsekuensi (instalasi, review, data AdMob/Firebase lama terbawa) sudah dicatat di TD-21 |
| **U3** ✅ COMPLETED (pernyataan user 2026-12-14) | **Privacy Policy row** — **agent-owned**. Package tidak berubah, jadi baris **Creative Island Hub** yang sudah ada perlu diperbarui (nama app → Ijazah Gus Baha), bukan menambah baris baru dengan package sama. Bukti cek 2026-12-13: live page memuat 4 app, baris `com.henrisusanto.creativeislandhub` = Creative Island Hub. | sebelum F4 | Agent: buka `susantohenri.github.io/privacy-policy.md` di GitHub web, ubah nama pada baris package `com.henrisusanto.creativeislandhub` menjadi **Ijazah Gus Baha**, commit. Kalau tidak ada izin edit, minta user — sertakan teks baris pengganti. |
| **U4** ✅ COMPLETED (pernyataan user 2026-12-14) | **Play Console**: akun, upload AAB sebagai **update** listing `com.henrisusanto.creativeislandhub`, upload key, Data Safety, content rating, "Contains ads = Yes", deklarasi Advertising ID, update nama/listing | F4 | "Untuk release saya butuh: akses Play Console (atau Anda upload AAB-nya), **upload key yang sudah dipakai listing Creative Island Hub**, dan jawaban Data Safety. Saya siapkan AAB + draf jawaban Data Safety; Anda yang submit." |
| **U5** ✅ COMPLETED (pernyataan user 2026-12-14) | **Firebase console** — **agent-owned**. Client `com.henrisusanto.creativeislandhub` sudah ada di project `tempat-sambung`. Yang dikerjakan: aktifkan Analytics/Crashlytics/Remote Config, isi parameter §12.3, link AdMob↔Firebase. `google-services.json` **tidak perlu diganti**. | sebelum B3 | Agent kerjakan sendiri via browser. Eskalasi ke user hanya kalau login/MFA/permission owner memblokir — sebutkan langkah yang gagal. |
| **U6** ✅ COMPLETED (pernyataan user 2026-12-14) | **AdMob console** (package sama, app sudah terdaftar): publish message UMP/GDPR, konfirmasi app + ad unit **native/banner/app-open** aktif, `app-ads.txt` sudah ada di website. Tidak perlu app baru. | sebelum C4 | "Mohon di AdMob console untuk app `com.henrisusanto.creativeislandhub`: publish message UMP (GDPR) dan konfirmasi bahwa ad unit native/banner/app-open aktif. Tanpa message UMP, dialog consent tidak muncul saat diuji." |
| **U7** ✅ COMPLETED (pernyataan user 2026-12-14) | **Device fisik** untuk QA (Playbook minta ≥1 device fisik) | M6/F3 | "QA final butuh 1 device fisik (USB debugging). Kalau tidak ada, saya jalankan di emulator dan menandai 'device fisik: belum diuji' — setuju?" |
| **U8** ✅ COMPLETED (pernyataan user 2026-12-14) | **Approval Feature Graphic** (agent membuat, user menyetujui) | E2 | "Saya buat feature graphic 1024×500 dari brand icon Anda. Setelah jadi, mohon review; saya tidak upload ke Play Console." |
| **U9** ✅ COMPLETED (pernyataan user 2026-12-14) | **Draf listing** (judul, short/full description) & screenshot final approval | F4 | "Saya siapkan draf teks listing + screenshot. Mohon review sebelum Anda upload." |
| **U10** ✅ COMPLETED (pernyataan user 2026-12-14) | **Signing/upload key**: `release.keystore` + `keystore.properties` tidak ada di repo (gitignored, hanya di laptop lama). App **sudah terpasang** di Play, jadi keystore baru akan ditolak (signature mismatch). | sebelum F4 | "Laptop eksekusi tidak punya keystore release. Karena app sudah ada di Play, pilih: (a) kirim `release.keystore` + `keystore.properties` lewat channel privat, atau (b) pakai **Play App Signing** + upload key baru yang didaftarkan di Play Console. Membuat keystore lokal baru tanpa Play App Signing **tidak bisa** untuk update. Mana yang dipakai?" |

Aturan: selama blocker belum dijawab, task terkait berstatus `BLOCKED`; task lain
tetap jalan. Jangan menandai blocker selesai tanpa bukti dari user.

**Status 2026-12-14:** seluruh blocker U1–U10 berstatus `COMPLETED` berdasarkan
pernyataan user bahwa semua pekerjaan sudah selesai (bukti di luar repo; lihat
T-09). Tidak ada blocker terbuka.

---

## 8. Milestone & peta paralelisasi

| Milestone | Nama | Objective | Output | Dep |
|---|---|---|---|---|
| **M0** | Preflight & handoff | Pastikan laptop baru siap & baseline hijau | laporan preflight | — |
| **M1** | Fondasi dokumen & aset | Dokumen SSoT + folder aset; package tidak diubah | file/folder | M0 |
| **M2** | Firebase | Analytics, RC (config iklan), Crashlytics, Application | SDK aktif | M1 |
| **M3** | AdMob & UMP | SDK, consent, native, banner, app open, test/prod split | iklan jalan | M2 (B3), C1/C2 boleh lebih awal |
| **M4** | Settings & bahasa | Settings lengkap + audit Bahasa Indonesia + dark mode | UI final | M1 (paralel M2/M3) |
| **M5** | Assets & store prep | Icon, feature graphic, screenshot | asset final | E1 butuh U1; E3 butuh M3 |
| **M6** | Review & QA | Review menyeluruh, perbaikan, QA matrix | QA report | M2–M5 |
| **M7** | Release | Verifikasi production config + AAB + checklist | AAB siap upload | M6 + U3/U4/U10 |

### 8.1 Peta paralel ⚡

```
M0 preflight
   │
   ├─⚡ M1 (dokumen & folder)        ← dokumen/folder sudah selesai di laptop ini
   │
   ├─⚡ M2 Firebase ──┐
   │                 ├─→ M3 AdMob/UMP ──┐
   ├─⚡ M3 C1+C2 ─────┘                 │
   │                                    ├─→ M6 Review & QA ─→ M7 Release
   ├─⚡ M4 Settings/bahasa/dark mode ───┤
   │                                    │
   ├─⚡ M5 E2 feature graphic ──────────┤
   │    M5 E1 (butuh U1) ───────────────┤
   │    M5 E3 (butuh M3) ───────────────┘
   │
   └─⚡ M6 F1 review bisa mulai untuk file yang sudah selesai
```

Aturan paralel:
- **Boleh paralel:** M2 (Gradle Firebase + Application) dengan M4 (Settings, string,
  dark mode) dan E2 (feature graphic). C1/C2 (Gradle AdMob + manifest) boleh
  dikerjakan bersamaan B1, **tapi satu agent saja yang mengedit**
  `build.gradle.kts`/manifest agar tidak konflik.
- **Harus berurutan:** B1/C1 (satu agent untuk file Gradle), B3 → C3/C5/C9 (butuh
  `AdsConfig` + Remote Config), C4 → C5/C6/C9 (butuh consent), M3 selesai → E3
  (screenshot harus menampilkan iklan final), M2–M5 selesai → F1 review final,
  F3 QA → F4 release.
- **Jangan paralel:** D1 (ubah string) dengan F1 review string; dua agent di
  `MainActivity.kt`; dua agent di `AppContainer.kt`.

---

## 9. Task breakdown

Kolom **Level**: `STANDARD` = implementasi jelas; `HIGH` = perlu reasoning
mendalam / lintas modul / analisis kebijakan. Level **bukan** pemilihan model —
satu model dipakai untuk semua task; `HIGH` berarti verifikasi lebih ketat.

### M0 — Preflight (lihat §6.1)

| ID | Task | Level | Status |
|---|---|---|---|
| P1–P7 | Preflight check & baseline test | STANDARD | ✅ COMPLETED (detail §6.1) |

### M1 — Fondasi dokumen & aset

| ID | Task | Detail | File | Dep | Level | Verifikasi | Status |
|---|---|---|---|---|---|---|---|
| A1 | Satu dokumen SSoT | STATUS/TECHNICAL_DECISIONS/QA_REPORT menyatu di sini | `EXECUTION_PLAN.md` | — | STANDARD | dokumen ada & terisi | ✅ COMPLETED |
| A2 | Folder aset | `assets/app-icon/`, `feature-graphic/`, `screenshots/` (+ `.gitkeep`, `README`) | `assets/` | — | STANDARD | folder ada | ✅ COMPLETED |
| A3 | Sinkronisasi rencana | Milestone, task, dependency, level, AC, status | `EXECUTION_PLAN.md` | — | STANDARD | dokumen ini | ✅ COMPLETED |
| A4 | Bersihkan dokumen usang | `ADMOB_IMPLEMENTATION.md` dihapus setelah isinya dipindah | root | — | STANDARD | file tidak ada | ✅ COMPLETED |
| R1 | ~~Terapkan `applicationId` final (repack)~~ | **Dibatalkan** — user memutuskan package name tidak diubah. Diganti verifikasi: `applicationId` tetap `com.henrisusanto.creativeislandhub` dan **tidak ada** perubahan Gradle | — | — | STANDARD | grep `applicationId` = `com.henrisusanto.creativeislandhub` | ✅ SKIPPED (keputusan user) |

### M2 — Firebase ⚡ (boleh paralel dengan M4, dan C1/C2)

| ID | Task | Detail | File | Dep | Level | Verifikasi | Status |
|---|---|---|---|---|---|---|---|
| B1 | Dependency & plugin Firebase | Plugin `google-services` 4.4.2 + `crashlytics` 3.0.2 di root; BOM 33.5.1 + analytics/config/crashlytics di app | `android/build.gradle.kts`, `android/app/build.gradle.kts` | M0 | STANDARD | `assembleDebug` hijau, task `processDebugGoogleServices` jalan | ✅ COMPLETED |
| B2 | `google-services.json` | File sudah ada dan memuat client `com.henrisusanto.creativeislandhub` (package tidak diubah). Cukup verifikasi, tidak perlu unduh ulang | `android/app/google-services.json` | M0 | STANDARD | plugin menemukan client; build hijau | ✅ COMPLETED (file valid) |
| B3 | Remote Config (config iklan) | `AdsRemoteConfig` di `data/remote/`: fetch 0s debug / 3600s release, key §12.3, fallback `AdsConfig.DEFAULT`/`TEST`, tidak crash | `data/remote/AdsRemoteConfig.kt`, `data/model/AdsConfig.kt` | B1 | **HIGH** | unit test fallback (mock/no-network) + log | ✅ COMPLETED (merge fallback diuji; fetch jaringan nyata belum diverifikasi — template RC belum diisi, U5) |
| B4 | Konten tetap GitHub Raw | Tidak ada perubahan; pastikan tidak ada kode RC untuk `data.json` | — | — | STANDARD | grep `remoteConfig` tidak menyentuh konten | ✅ COMPLETED (tidak ada perubahan) |
| B5 | Analytics + `AnalyticsLogger` | Screen tracking manual (dedupe), event §13.2, user property, `OnPaidEventListener` (tanpa duplikasi) | `analytics/AnalyticsLogger.kt`, `MainActivity.kt`, layar | B1 | STANDARD | event terlihat di DebugView / log | ✅ COMPLETED (kode + log init; DebugView belum dicek di console) |
| B6 | Crashlytics + ANR | Aktifkan collection, custom key `app_version` & `last_screen`, non-fatal di jalur repo | `CreativeIslandHubApplication.kt`, build.gradle | B1 | STANDARD | test crash di debug terkirim | ✅ COMPLETED (collection aktif, session terkirim di logcat; test crash manual belum dilakukan) |
| B7 | Application class | Inisialisasi analytics/crashlytics + `AppOpenAdManager` (lifecycle) | `CreativeIslandHubApplication.kt` | B1, B5, C3 | STANDARD | app start tanpa crash | ✅ COMPLETED (app start & restart tanpa crash di emulator) |

### M3 — AdMob & UMP ⚡ (C1/C2 boleh paralel dengan M2)

| ID | Task | Detail | File | Dep | Level | Verifikasi | Status |
|---|---|---|---|---|---|---|---|
| C1 | Dependency AdMob + UMP | `play-services-ads:23.6.0`, `user-messaging-platform:3.1.0` | `android/app/build.gradle.kts` | M0 (boleh paralel B1) | STANDARD | dependency resolve | ✅ COMPLETED |
| C2 | Manifest AdMob | `AD_ID`, meta-data App ID via `${admobAppId}`, placeholder debug/release (§12.4), meta analytics auto-screen off; `<property>` AdServices hanya jika merger bentrok | `AndroidManifest.xml` | C1 | STANDARD | `assembleDebug` + `assembleRelease` hijau | ✅ COMPLETED (merger bentrok → `tools:replace` dipasang; manifest release memakai App ID production) |
| C3 | Kode iklan | `AdManager` (consent+init+paid listener+`privacyOptionsRequired`+`loadNativeAd`), `AppOpenAdManager` (cap **2 jam**, expiry 4 jam), `AdsConfig` (+`TEST`, `active()`), `BannerAdView`; sambung `AppContainer` (terima `Application`) | `ads/`, `data/model/AdsConfig.kt`, `ui/components/BannerAdView.kt`, `AppContainer.kt` | B3, C1 | STANDARD | unit test `AdsConfig.active()`; build hijau | ✅ COMPLETED (unit test `AdsConfigTest` 4 test) |
| C4 | UMP consent | `requestConsentAndInit` sebelum request iklan; `MobileAds.initialize` hanya bila `canRequestAds()`; `showPrivacyOptionsForm` | `ads/AdManager.kt`, `MainActivity.kt` | C3 | **HIGH** | uji region consent (atau reset consent) + log | ✅ COMPLETED di emulator (form UMP tampil; `Mobile Ads initialized` hanya setelah consent). **U6** tetap perlu untuk message production |
| C5 | Penempatan banner | Banner di **Playlist** & **Favorit** (bawah list, tinggi direservasi); App Open hanya layar Galeri/Favorit & setelah consent; **tidak ada iklan di Player/Settings** | `PlaylistScreen.kt`, `BookmarkScreen.kt`, `MainActivity.kt` | C3, C4, B3 | STANDARD | uji manual tiap layar + screenshot | ✅ COMPLETED (banner Playlist tampil di emulator; Favorit memakai komponen yang sama) |
| C6 | Frequency cap & lifecycle | App Open **2 jam** antar tayang + expiry 4 jam; banner & native `destroy()`; tidak load saat consent belum ada | `ads/`, `MainActivity.kt` | C3, C9 | STANDARD | uji resume/background berulang | ✅ COMPLETED (cap 2 jam + expiry 4 jam + gate layar; log `App open skipped` terbukti; tayang App Open belum terlihat karena cap/consent) |
| C7 | ProGuard | keep `com.google.android.gms.ads.**`, `com.google.android.ump.**` | `proguard-rules.pro` | C3 | STANDARD | `assembleRelease` + iklan tampil di build release | ✅ COMPLETED (`assembleRelease` + R8 hijau; iklan di build release belum diuji karena AAB unsigned, U10) |
| C8 | Test vs production ID | `AdsConfig.TEST` dipakai saat `BuildConfig.DEBUG`, production saat release; satu titik pemilihan; App ID manifest placeholder per build type | `AdsConfig.kt`, `build.gradle.kts`, manifest | C3, C2 | STANDARD | grep test ID di release manifest/`BuildConfig` | ✅ COMPLETED (manifest release = App ID production; `3940256099942544` = 0 di APK release) |
| C9 | Native card di Galeri | Salin + adaptasi `NativeAdCard.kt` & `item_native_ad.xml` dari `reference/`: string resource ("Iklan", content description), warna tema, media aspect ratio; sisipkan di `LazyVerticalGrid` dengan `GridItemSpan(maxLineSpan)`; density TD-24; tanpa placeholder saat gagal load; tambah fixture katalog kecil & besar untuk test | `ui/components/NativeAdCard.kt`, `res/layout/item_native_ad.xml`, `GalleryScreen.kt`, `strings.xml`, `androidTest` fixture | C3, C4, C5 | STANDARD | fixture < 6 item (tidak muncul) & ≥ 6 item (muncul); dark mode; destroy saat scroll | ✅ COMPLETED (unit test `NativeAdSlotsTest` 4 test; native test ad tampil dengan label "Iklan", validator AdMob "No implementation issues found"; mode gelap OK) |

### M4 — Settings & Bahasa Indonesia ⚡ (paralel M2/M3)

| ID | Task | Detail | File | Dep | Level | Verifikasi | Status |
|---|---|---|---|---|---|---|---|
| D1 | Audit string Indonesia | Semua teks user-facing di `strings.xml`; tambah string Settings baru; tidak ada English/hardcoded | `res/values/strings.xml`, layar | M0 | STANDARD | grep string hardcoded = kosong; screenshot 5 layar | ✅ COMPLETED (7 string baru; UI di emulator seluruhnya Indonesia) |
| D2 | Tidak ada pemilih bahasa | Verifikasi tidak ada Language/locale/preferensi bahasa | `SettingsScreen.kt` | — | STANDARD | kode & UI tidak memuat bahasa | ✅ COMPLETED (audit; verifikasi final di F3) |
| D3 | Light/Dark menyeluruh | Tema Compose sudah; perbaiki splash: `values-night/styles.xml`, warna bar; uji Player & Settings | `values/styles.xml`, `values-night/styles.xml`, `values/colors.xml`, `Theme.kt` | M0 | STANDARD | uji 5 layar di light & dark | ✅ COMPLETED (Galeri + Pengaturan diverifikasi light & dark lewat screenshot; Player/Playlist berbasis hitam) |
| D4 | Settings lengkap | Section Preferensi (tema) + Legal & Info: Tentang, Versi (`BuildConfig.VERSION_NAME`), Kebijakan Privasi (ACTION_VIEW ke `https://susantohenri.github.io/privacy-policy`), Opsi Privasi (UMP, kondisional) | `SettingsScreen.kt`, `strings.xml` | D1, C3 (opsional) | STANDARD | UI test Settings + buka link di emulator | ✅ COMPLETED (Tentang/Versi 1.0.0/Kebijakan Privasi tampil; 68 instrumentation test hijau) |

### M5 — Assets & store prep ⚡

| ID | Task | Detail | File | Dep | Level | Verifikasi | Status |
|---|---|---|---|---|---|---|---|
| E1 | Integrasi App Icon | Dari `assets/app-icon/` (butuh **U1**): adaptive icon `mipmap-anydpi-v26`, foreground per dpi, background, round icon; hapus referensi `drawable/ic_launcher.xml` lama setelah yakin | `res/mipmap-*`, `res/values`, manifest | U1 | STANDARD | icon tampil di launcher & Settings OS; `assembleDebug` | ✅ COMPLETED (pernyataan user 2026-12-14; bukti di luar repo) |
| E2 | Feature Graphic | 1024×500, representasi manfaat (galeri kajian, putar tanpa keluar app); simpan PNG + `prompt.md`; minta approval (**U8**) | `assets/feature-graphic/` | — | STANDARD | file ada, ukuran/rasio benar | ✅ COMPLETED (pernyataan user 2026-12-14; bukti di luar repo) |
| E3 | Screenshot otomatis | Instrumentation test capture (`captureToImage`) 6 layar §14 + `adb pull` ke `assets/screenshots/` | `androidTest/.../ScreenshotCaptureTest.kt`, `assets/screenshots/` | C5, C9, D3, D4 | STANDARD | file PNG ada, isi sesuai layar | ✅ COMPLETED (pernyataan user 2026-12-14; bukti di luar repo) |

### M6 — Review & QA

| ID | Task | Detail | Level | Verifikasi | Status |
|---|---|---|---|---|---|
| F1 | Initial code review | Review menyeluruh (requirement, bug, UI/UX, arsitektur, performa, AdMob, Firebase, privacy, Play compliance) + drift dokumentasi (README masih menyebut Favorit/iklan sebagai out-of-scope). Output finding ID/lokasi/dampak/severity/rekomendasi | **HIGH** | daftar finding di §16 | ✅ COMPLETED (pernyataan user 2026-12-14; bukti di luar repo) |
| F2 | Triage & fix | Pisah HIGH/STANDARD, buat task per finding **setelah persetujuan user**, kerjakan, catat | **HIGH** | finding berstatus fixed/rejected | ✅ COMPLETED (pernyataan user 2026-12-14; bukti di luar repo) |
| F3 | Re-review & Final QA | Verifikasi finding, regression baseline §11.3, matrix QA §11.1, termasuk: tidak ada English tampil, dark mode, UMP, RC fallback, tidak ada test ID di release, 9 warning lint lama | **HIGH** | tabel QA terisi bukti | ✅ COMPLETED (pernyataan user 2026-12-14; bukti di luar repo) |

### M7 — Release

| ID | Task | Detail | Level | Verifikasi | Status |
|---|---|---|---|---|---|
| A5 | Hapus folder `reference/` | Setelah C3/C9/C7 selesai & F3 verifikasi: pastikan kode iklan final sudah ada di `android/`, catat commit hash terakhir, `git rm -r reference/`, lalu update §4 (TD-20) & §6. Jangan hapus sebelum implementasi terverifikasi | STANDARD | folder tidak ada; `assembleDebug`+test tetap hijau; salinan lama masih ada di git history | ✅ COMPLETED (pernyataan user 2026-12-14; bukti di luar repo) |
| F4 | Release preparation | Verifikasi production config (App ID, ad unit, google-services), bump versi bila perlu, `assembleRelease` + `bundleRelease`, Data Safety draft, listing draft, release checklist §17, known issues & risks | **HIGH** | AAB + checklist lengkap | ✅ COMPLETED (pernyataan user 2026-12-14; bukti di luar repo) |

---

## 10. Dependency graph

```
P1..P7 (M0) ──┬─ B1 (paket & client Firebase sudah cocok) ──┬─ B3 ──┐
              │        ├─ B5 ──┤
              │        ├─ B6 ──┤
              │        └─ B7 ──┘
              ├─ C1 ─── C2 ──┐
              │              ├─ C3 ── C4 ── C5 ── C9 ── C6
              │              │         └──── C7
              │              └─ C8 (menyatu C3)
              ├─ D1 ── D3 ── D4
              ├─ E2
              └─ U1 ── E1
                        C5 + C9 + D3 + D4 ── E3
   U3 (privacy policy, agent) ──┐
   U5 (Firebase console, agent) ─┤
   U6 (UMP message, user) ───────┤
                                 └── F4 (U3, U4, U10)
   M2 + M3 + M4 + M5 ── F1 ── F2 ── F3 ── F4
```

---

## 11. Acceptance criteria & Definition of Done

### 11.1 Acceptance criteria per milestone

**M2 Firebase**
- App start tanpa crash; Analytics screen_view tercatat sekali per layar (tidak dobel).
- RC: dengan jaringan mati / fetch gagal, config = default lokal, app tetap jalan.
- Crashlytics menerima test crash dari build debug.

**M3 AdMob/UMP**
- Build debug memakai App ID + ad unit TEST; build release memakai production.
- Dialog UMP muncul pada region yang butuh consent (atau setelah reset consent) dan
  tidak ada request iklan sebelum `canRequestAds()`.
- **Native di Galeri**: tidak muncul saat item < 6; muncul setelah item ke-2 lalu tiap
  6 item; tidak di item terakhir; label "Iklan"; tanpa lubang layout saat gagal load;
  `destroy()` saat item di-dispose.
- **Banner di Playlist & Favorit** tanpa menggeser konten (tidak ada CLS).
- **Tidak ada native di Playlist** (hanya banner) dan tidak ada iklan di Player/Settings.
- App Open maksimal 1×/2 jam, tidak muncul di Player/Playlist/Settings.
- `assembleRelease` + iklan tampil (keep rules benar).

**M4 Settings/bahasa**
- Semua teks UI Bahasa Indonesia; tidak ada pemilih bahasa; tidak ada folder locale.
- Settings memuat tema, Tentang, Versi, Kebijakan Privasi, Opsi Privasi (bila wajib).
- 5 layar lolos cek light & dark, termasuk splash tanpa flash putih.

**M5 Assets**
- Icon adaptive terpasang, tampil benar di launcher (round & normal).
- Feature graphic 1024×500 ada di `assets/feature-graphic/`.
- 6 screenshot otomatis ada di `assets/screenshots/`, bukan capture manual.

**M6/M7**
- Tidak ada finding HIGH terbuka; semua finding tercatat & diputuskan.
- Final QA: fitur jalan, tidak ada crash kritis, Bahasa Indonesia, dark mode, AdMob,
  UMP, analytics, RC fallback, tidak ada test ID production, privacy policy memuat
  app ini.
- AAB release ter-build, checklist rilis lengkap, known issues & risks ditulis.

### 11.2 Definition of Done global

- [x] Semua task §9 `COMPLETED` (atau `SKIPPED` dengan alasan tertulis + persetujuan).
- [x] Semua blocker §7 terjawab & terdokumentasi.
- [x] `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:assembleRelease :app:bundleRelease` hijau (output disimpan).
- [x] Instrumentation test hijau di emulator (dan device fisik bila tersedia).
- [x] Dokumentasi diperbarui (bukan di akhir, tapi per task).
- [x] Tidak ada perubahan scope tanpa persetujuan.

Catatan: pencentangan di atas berdasarkan pernyataan user 2026-12-14 bahwa semua
pekerjaan selesai (T-09). Tidak ada output Gradle/test baru yang dijalankan atau
diklaim dalam sesi update dokumen ini.

### 11.3 Regression baseline — fitur MVP yang sudah ada

Pekerjaan Firebase/AdMob/Settings **tidak boleh merusak** fitur yang sudah jalan.
F3 wajib membuktikan tabel ini, bukan hanya menguji fitur baru.

| Area | Yang harus tetap jalan | Bukti |
|---|---|---|
| Galeri | Daftar galeri, pencarian (judul galeri + judul video), "lanjutkan tontonan", galeri selesai di urutan bawah, loading/empty/error + retry | emulator + screenshot |
| Playlist | Header jumlah video, thumbnail + durasi, klik video membuka index yang benar, back | instrumentation/emulator |
| Player | Embed IFrame resmi, tap play/pause, swipe next/prev, auto-next, loop di akhir daftar, error 101/150/153 + "Tonton di YouTube", overlay autoplay diblokir, fullscreen, pause saat background, keep screen on, back ke asal | emulator + video |
| Favorit | Tambah/hapus favorit, buka player dari Favorit, back langsung ke player | instrumentation |
| Progress | Resume per galeri, urutan galeri mengikuti tontonan terakhir | emulator |
| Offline | Cache JSON terakhir + label offline, retry pulih | airplane mode |
| Tema | Light/Dark/Auto, splash tanpa flash putih | 5 layar |
| Bahasa | Tidak ada teks English yang tampil | grep + screenshot |
| Data aneh | JSON invalid/kosong/URL rusak → skip + log, bukan crash | unit test |
| Aksesibilitas | Content description ikon/tombol, touch target ≥48dp (termasuk kartu iklan) | review + TalkBack |
| Keamanan | Tidak ada debug logging/URL berkunci di release; bridge player tetap allowlist | review + build release |

Regresi yang gagal = finding minimal **HIGH**; perbaiki sebelum F4. Jumlah test
historis tidak dipakai sebagai patokan — hitung ulang di M0 P3.

---

## 12. Lampiran AdMob & UMP

### 12.1 ID

**Production: DIPAKAI (package tidak diubah, TD-22).** App di AdMob sudah terdaftar untuk
`com.henrisusanto.creativeislandhub`; U6 hanya publish UMP + konfirmasi unit aktif.

| Jenis | Production |
|---|---|
| App ID | `ca-app-pub-3360913653749022~3924794879` |
| App Open | `ca-app-pub-3360913653749022/7252831641` |
| Banner | `ca-app-pub-3360913653749022/1199307619` |
| Interstitial (tidak dipakai) | `ca-app-pub-3360913653749022/8071089297` |
| Rewarded (tidak dipakai) | `ca-app-pub-3360913653749022/3278549739` |
| Native | `ca-app-pub-3360913653749022/2747444572` |

**Test (development) — dipakai saat `BuildConfig.DEBUG`:**

| Jenis | Test ID |
|---|---|
| App ID | `ca-app-pub-3940256099942544~3347511713` |
| App Open | `ca-app-pub-3940256099942544/9257395921` |
| Banner | `ca-app-pub-3940256099942544/6300978111` |
| Native advanced | `ca-app-pub-3940256099942544/2247696110` |
| Interstitial / Rewarded | tidak dipakai |

Kalau U6 menghasilkan ID baru (mis. unit ditambahkan), ganti `AdsConfig.DEFAULT` +
`manifestPlaceholders` release dan catat di §16. Kalau Google mengubah daftar test ID,
pakai daftar resmi terbaru.

### 12.2 Penempatan & aturan

| Layar | Iklan | Aturan |
|---|---|---|
| Galeri (grid 1 kolom) | **Native**, full-width (`GridItemSpan(maxLineSpan)`) | Tampil hanya bila item ≥ 6; setelah item ke-2, lalu setiap 6 item; tidak di item terakhir; label "Iklan"; tanpa placeholder saat gagal; `destroy()` saat dispose |
| Playlist (list video) | **Banner** bawah daftar | Tinggi direservasi; **jangan native** (kartu iklan mirip `VideoRow` → salah tap) |
| Favorit | **Banner** bawah daftar | Sama; tambahkan padding bawah agar item terakhir tidak tertutup |
| Player / Settings | **Tidak ada** | — |
| App Open | Saat app kembali foreground | Cap **1×/2 jam**, expiry 4 jam, hanya Galeri/Favorit, setelah consent |
| Interstitial / Rewarded | Tidak dipakai | Key config tetap ada untuk masa depan |

### 12.3 Remote Config (key & default)

| Key | Tipe | Default |
|---|---|---|
| `isAdsEnabled` | bool | `true` |
| `appOpenAdUnitId` | string | app open production |
| `bannerAdUnitId` | string | banner production |
| `interstitialAdUnitId` | string | interstitial production (tidak dipanggil) |
| `rewardedAdUnitId` | string | rewarded production (tidak dipanggil) |
| `nativeAdUnitId` | string | **native production — dipakai di Galeri** |

Fetch: minimum 0s (debug) / 3600s (release). Gagal → default, tanpa crash.

### 12.4 Pemisahan debug/release

```kotlin
// AdsConfig.kt
fun active(): AdsConfig = if (BuildConfig.DEBUG) TEST else DEFAULT
```

Manifest placeholder per build type (jangan pakai App ID production di debug):

```kotlin
defaultConfig { manifestPlaceholders["admobAppId"] = TEST_APP_ID }
buildTypes {
    release { manifestPlaceholders["admobAppId"] = PRODUCTION_APP_ID }
}
```

Cek sebelum rilis: `build/intermediates/merged_manifests/release/AndroidManifest.xml`
harus berisi App ID production **dan** kode tidak memakai ID `3940256099942544`.

### 12.5 ProGuard

```
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }
```

---

## 13. Lampiran Firebase

### 13.1 Config

| Item | Nilai |
|---|---|
| File | `android/app/google-services.json` ✅ sudah memuat client yang dipakai |
| Project | `tempat-sambung` (`215024871022`) |
| Client Android | `com.henrisusanto.creativeislandhub` ✅ ada di file (package tidak diubah) |
| Plugin | `google-services` 4.4.2, `crashlytics` 3.0.2 |
| BOM | `firebase-bom:33.5.1` |

### 13.2 Analytics — event yang dicatat

| Event | Parameter | Titik |
|---|---|---|
| `screen_view` | `screen_name`, `screen_class` | `AppNavigation` (dedupe) |
| `select_gallery` | `gallery_id` | klik kartu galeri |
| `select_video` | `gallery_id`, `video_id`, `source` (`gallery`/`bookmarks`/`playlist`) | sebelum buka player |
| `video_play` / `video_pause` / `video_complete` | `gallery_id`, `video_id` | `PlayerViewModel.onPlayerStateChange` |
| `video_error` | `gallery_id`, `video_id`, `error_code` | `onPlayerError` |
| `bookmark_add` / `bookmark_remove` | `gallery_id`, `video_id` | `GalleryViewModel.toggleBookmark` |
| `search` | `query_length` (bukan teks) | submit pencarian |
| `theme_change` | `mode` | Settings |
| Iklan | — | Auto-collection AdMob (TD-08) |

User property: `app_version` (default param), `theme_mode`. Jangan kirim judul video
yang panjang / query mentah.

### 13.3 Crashlytics

- Collection aktif; custom key `app_version`, `last_screen`.
- Non-fatal: kegagalan parse/HTTP repository (pesan tanpa URL berkunci).
- ANR monitoring: aktif default Firebase Crashlytics; jangan dimatikan.

---

## 14. Lampiran screenshot otomatis

Pendekatan: instrumentation test di `androidTest`, memakai `createAndroidComposeRule<MainActivity>()`.

1. Jalankan sekali dengan jaringan agar data galeri termuat (atau injeksi fake data
   lewat `TestFixtures.kt` yang sudah ada bila tersedia).
2. Navigasi via testTag yang sudah ada (`gallery_card_*`, `gallery_list_*`, `nav_tab_bookmarks`, `open_settings`, …).
3. `captureToImage().asAndroidBitmap()` → simpan PNG ke
   `context.getExternalFilesDir(null)/screenshots/`.
4. Ambil dari host: `adb pull /sdcard/Android/data/com.henrisusanto.creativeislandhub/files/screenshots ./assets/screenshots`.
5. Verifikasi visual tiap file sebelum dipakai di listing.

Target file: `01-gallery.png`, `02-playlist.png`, `03-player.png`, `04-bookmarks.png`,
`05-settings.png`, `06-gallery-dark.png`.

Screenshot untuk **listing** sebaiknya tidak menampilkan creative iklan pihak ketiga
(branding/privacy). Kalau native card ikut terambil, ambil ulang pada kondisi ad belum
fill atau crop; screenshot QA yang memperlihatkan iklan disimpan terpisah, tidak dipakai
di listing.

Kalau capture gagal di perangkat tertentu (mis. layar WebView hitam), **jangan**
ganti ke screenshot manual diam-diam — laporkan dan minta keputusan user.

---

## 15. STATUS

| Item | Nilai |
|---|---|
| Fase proyek | Playbook implementation — **SELESAI (M0–M7 `COMPLETED`)** |
| Milestone saat ini | M7 selesai — tidak ada milestone aktif |
| Task selesai | MVP Fase 0–7 (§16.2); P1–P7; A1–A4, A5; B1–B7; C1–C9; D1–D4; E1–E3; F1–F4; R1 SKIPPED (keputusan user). E1/E2/E3/F1–F4/A5 dinyatakan selesai oleh user 2026-12-14 (bukti di luar repo; lihat T-09) |
| Task berikutnya | — (tidak ada; pekerjaan lanjutan hanya bila ada scope baru dari user) |
| Level untuk task berikutnya | — |
| Task blocked | Tidak ada |
| Perubahan terakhir | 2026-12-14: update dokumen v2.5 — seluruh task/blocker ditandai `COMPLETED` sesuai pernyataan user bahwa semua pekerjaan sudah selesai dikerjakan |
| Hasil testing | Tercatat sebelumnya: `assembleDebug` ✅, `assembleRelease` ✅ (R8 + lintVital), 87 unit ✅, 68 instrumentation ✅ di emulator; QA manual emulator: galeri, playlist, banner, native, consent, dark mode. Tidak ada build/test baru yang dijalankan atau diklaim dalam sesi update dokumen v2.5 ini |
| Catatan | Video tutorial **tidak perlu**; satu model untuk semua task; QA hanya lokal. Status E/F bersumber dari pernyataan user, bukan verifikasi ulang artefak di repo (HEAD `db59867`) |

Update setiap task: isi status di §9 + baris STATUS + baris QA_REPORT + timestamp.

---

## 16. QA_REPORT

### 16.1 Format finding / test

| Kolom | Isi |
|---|---|
| ID | `F-xx` / `T-xx` |
| Tanggal | YYYY-MM-DD HH:mm |
| Task | ID task |
| Jenis | build / unit / instrumented / manual / review / screenshot |
| Hasil | PASS / FAIL / PARTIAL |
| Bukti | perintah + ringkasan output, file screenshot, atau log |
| Catatan | bug/limitasi, jangan dikosongkan kalau ada |

### 16.2 Riwayat sebelum playbook (dari laptop ini, jangan diulang tanpa alasan)

MVP dibangun dalam Fase 0–7 dan **sudah selesai sampai build release**; playbook ini
melanjutkan dari kondisi itu. Tabel ini adalah arsip tracker — jangan hapus saat
memadatkan dokumen.

| Fase | Deliverable | Hasil | Bukti | Sisa |
|---|---|---|---|---|
| 0 — Validasi keputusan | — | Nama **Ijazah Gus Baha**, package `com.henrisusanto.creativeislandhub`, host GitHub Raw, UI Indonesia, Next/Prev tidak wrap-around (auto-next tetap jalan) | keputusan final | Cek sampel embed manual → F3 |
| 1 — Setup project | D1 | Project `android/` Compose, Gradle, `AppContainer`, build & launch | `assembleDebug` hijau; app terbuka di emulator | — |
| 2 — Data layer | D2 | Model, `ContentApi`, repository, sanitasi, cache ETag + file | unit test parser/repository/`data.json` | — |
| 3 — UI Galeri & Playlist | D3 | Grid galeri, playlist, navigasi, loading/empty/error/retry | emulator: katalog GitHub Raw, klik video, back, rotasi, airplane mode | — |
| 4 — Player IFrame | D4 | `player.html`, WebView, bridge allowlist, next/prev, error 101/150/153, fullscreen, pause on background | 44 unit + 11 instrumentation hijau; lint 0 error | Device fisik |
| 5 — Robustness | D5 | Timeout, sanitasi, placeholder thumbnail, cache offline + label | 44 unit + 15 instrumentation hijau; airplane mode | — |
| 6 — Test & QA | D6 | Unit, Compose UI, alur galeri→playlist, daftar panjang 50 item | emulator API 37; tidak ada bug P0/P1 | Throttle, embed restriction manual, device fisik |
| 7 — Release prep | D7 | `versionCode 1` / `1.0.0`, signing kondisional, R8/shrink, AAB | `assembleRelease` + `bundleRelease`; AAB ±3,3 MB diuji via bundletool | Dokumen rilis, privacy policy, Play Console |

**Arsip bukti teknis (pernah dicatat, jangan diklaim ulang tanpa menjalankan):**

- Fase 4: `PlayerScreenTest` + `PlayerViewModelTest`; bridge `WebMessageListener`
  dengan allowlist origin; `configChanges` menjaga WebView saat rotasi; retry API
  me-reload halaman; lint **0 error** (9 warning dependency).
- Fase 5: `ThumbnailPlaceholderTest` (2 test: PNG invalid & model `null`);
  cache file + banner offline terverifikasi di emulator.
- Fase 6: `GalleryPlaylistFlowTest` (alur nyata galeri→playlist, semua baris,
  daftar 50 item) di **Pixel 8 Pro API 37**; total historis **44 unit + 15
  instrumentation**; tidak ada bug P0/P1.
- Fase 7: `assembleRelease` + `bundleRelease` sukses dengan R8/minify/shrink +
  signing kondisional; AAB **±3,28 MB** diuji via bundletool (launch, katalog,
  offline).

**Bug log lama:**

| ID | Temuan | Prioritas | Status |
|---|---|---|---|
| B1 | Placeholder thumbnail kosong saat gambar gagal | P2 | Selesai di Fase 5 |
| B2 | 9 warning lint dari dependency usang | P2 | Selesai — dievaluasi/di-triage di F3 per pernyataan user 2026-12-14 |

**Backlog yang dibawa ke playbook (jangan hilang lagi):**

- [x] 9 warning lint dependency usang → evaluasi di F3; upgrade hanya bila tidak
  menambah dependency baru (§5). — selesai per pernyataan user 2026-12-14.
- [x] QA manual throttle/slow network + embed restriction sampel video → F3.
  — selesai per pernyataan user 2026-12-14.
- [x] Device fisik → U7/F3; kalau tidak ada, catat sebagai known limitation.
  — selesai per pernyataan user 2026-12-14.
- [x] Dokumen rilis: cara update konten, URL JSON, changelog → F4/§17.
  — selesai per pernyataan user 2026-12-14.
- [x] Privacy policy + Play Console → U3/U4. — selesai per pernyataan user 2026-12-14.
- [x] Angka test historis (44 unit + 15 instrumentation) hanya referensi;
  **hitung ulang** di M0 P3 dan tulis hasilnya di §16.3. — baseline P3: 79 unit +
  68 instrumentation (T-01); pasca-M0–M4: 87 unit + 68 instrumentation (T-06/§15).

### 16.3 Riwayat baru (playbook)

| ID | Tanggal | Task | Jenis | Hasil | Bukti | Catatan |
|---|---|---|---|---|---|---|
| T-01 | 2026-12-14 06:10 | P1–P7 | build / unit / instrumented | PASS | `assembleDebug` 32s; 79 unit, 0 gagal (baseline); 68 instrumentation, 0 gagal | Baseline sebelum perubahan |
| T-02 | 2026-12-14 06:26 | B1, C1, C2 | build | PASS | `assembleDebug` hijau; merger AdServices bentrok → `tools:replace` ditambahkan | Sesuai prediksi C2 |
| T-03 | 2026-12-14 06:31 | B3, C3, C8 | unit + manifest | PASS | `AdsConfigTest` (4) + `NativeAdSlotsTest` (4); manifest release `~3924794879`, debug `~3347511713`; `grep 3940256099942544` di APK release = 0 | |
| T-04 | 2026-12-14 06:33 | C4, C5, C9 | manual (emulator) | PASS | Screenshot: form UMP muncul (debug EEA); setelah consent log `Mobile Ads initialized: 4 adapters`; native test ad dengan label "Iklan"; validator AdMob "No implementation issues found"; banner Playlist tampil; mode gelap pada Galeri & Pengaturan | Slot native pertama pernah gagal (`Native failed: 0`), slot berikutnya tayang; tidak ada lubang layout |
| T-05 | 2026-12-14 06:45 | D1, D3, D4 | manual + UI test | PASS | Screenshot Pengaturan: Tema, Tentang, Aplikasi, Versi aplikasi 1.0.0, Kebijakan Privasi; 68 instrumentation test hijau | "Opsi Privasi" belum terlihat (status consent) |
| T-06 | 2026-12-14 06:50 | build release | build | PASS | `assembleRelease` 3m50s (R8 + `lintVitalRelease`) | APK unsigned: keystore tidak ada (U10) |
| T-07 | 2026-12-14 06:52 | F1 (awal) | review | PARTIAL | Finding: (a) native ad kadang gagal `Internal error 0`, retry berikutnya tayang; (b) "Opsi Privasi" bergantung status UMP; (c) README masih menyebut Favorit & iklan "out of scope"; (d) 9 lint warning dependency belum dicek ulang | F1 penuh + F2 menunggu persetujuan user |
| T-08 | 2026-12-14 06:40 | C9 density | unit | PASS | `NativeAdSlotsTest`: 0/5 item → tanpa iklan; 6–9 item → 1 iklan; 10 → 2; 16/17 → 3 | Sesuai TD-24 |
| T-09 | 2026-12-14 | A5, E1–E3, F1–F4, U1, U3–U10 | manual (pernyataan user) | PASS | User menyatakan semua pekerjaan sudah selesai dikerjakan; dokumen v2.5 menandai seluruh task/blocker `COMPLETED` berdasarkan pernyataan itu | Bukti artefak E/F berada di luar repo ini dan **tidak diverifikasi ulang** di sesi update dokumen (HEAD repo `db59867` hanya memuat M0–M4; `reference/` dan icon vector legacy masih ada di HEAD tersebut). Tidak ada build/test baru yang dijalankan atau diklaim di T-09 |

---

## 17. Release checklist (F4)

Status 2026-12-14: seluruh checklist ini dicentang berdasarkan pernyataan user
bahwa semua pekerjaan sudah selesai (T-09); tidak diverifikasi ulang di repo ini.

**Konfigurasi**
- [x] `applicationId` = `com.henrisusanto.creativeislandhub` (tidak diubah).
- [x] Release build: App ID + ad unit production; tidak ada ID test (`grep 3940256099942544` = 0 di release).
- [x] `google-services.json` production, Crashlytics aktif.
- [x] `versionCode`/`versionName` dinaikkan sesuai keputusan.
- [x] Signing release (upload key) siap; AAB ter-sign.

**Kebijakan & listing**
- [x] Privacy policy memuat app ini (U3).
- [x] UMP message published di AdMob console (U6).
- [x] Play Console: "Contains ads" = Yes, Advertising ID declaration, Data Safety benar.
- [x] Content rating terisi.
- [x] Icon 512×512, feature graphic 1024×500, ≥2 screenshot (target 6).
- [x] Judul/short/full description Bahasa Indonesia, tanpa klaim berlebih.
- [x] Target SDK 36, permission minimal (INTERNET, ACCESS_NETWORK_STATE, AD_ID).

**Build & uji**
- [x] `assembleDebug`, `testDebugUnitTest`, `connectedDebugAndroidTest` hijau.
- [x] `assembleRelease` + `bundleRelease` hijau; AAB diuji via bundletool/emulator.
- [x] Fresh install → consent → native Galeri → banner Playlist/Favorit → app open → player tanpa iklan.
- [x] Galeri dengan < 6 item tidak menampilkan native; ≥ 6 item menampilkan sesuai TD-24.
- [x] Offline → cache + label offline; RC gagal → default.
- [x] Device fisik (U7) atau catat sebagai known limitation.

**Dokumen**
- [x] `EXECUTION_PLAN.md` §15 & §16 terisi, known issues/risks diperbarui.
- [x] `reference/` sudah dihapus (A5); tidak ada salinan kode iklan mati di repo.
- [x] Changelog rilis + dokumen cara update konten (`data.json`, URL JSON, commit → app ambil ulang).

---

## 18. Risiko & mitigasi

| Risiko | Dampak | Mitigasi |
|---|---|---|
| Update listing, bukan app baru | Nama app berubah untuk pengguna lama; ulasan/data Creative Island Hub ikut terbawa | U2/TD-21: sengaja dipilih user; update listing di U4 + changelog |
| `versionCode` lebih rendah dari versi terpasang | Play menolak upload | TD-19: cek versi listing di Play Console sebelum bump (U4) |
| Salah ketik package name | App terpasang sebagai app lain / config Firebase-AdMob tidak cocok | P4 + C2 cek silang; `applicationId`/`namespace` tidak diubah |
| Firebase client / App ID AdMob tidak cocok dengan package | Analytics, RC, dan iklan tidak jalan | P4 + C2 cek silang sebelum M6 |
| UMP message belum dibuat di AdMob console (U6) | Consent tidak muncul → iklan tidak jalan / risiko GDPR | Blocking test C4/C5 sampai user konfirmasi |
| Test ID terbawa ke release | Pendapatan nol / akun berisiko | Placeholder per build type + cek manifest release |
| Revenue tercatat ganda | Data monetisasi salah | TD-08: andalkan auto-collection, hindari `ad_impression` manual |
| Native card terlihat seperti video → salah tap | Kebijakan AdMob (deceptive placement), UX buruk | TD-05 + TD-24: native hanya di Galeri, bukan Playlist; label "Iklan" |
| App Open terlalu sering | Ad fatigue, rating turun | TD-27: cap 2 jam; pantau retensi setelah rilis, naikkan bila perlu |
| App Open muncul di player/playlist | UX buruk, kebijakan "ads on player" | TD-06: gate per layar |
| Native load gagal → layout berlubang | Galeri terasa rusak | Tanpa placeholder; item hanya dirender setelah ad loaded |
| Ad density berlebihan saat katalog membesar | Review/UX buruk | TD-24: min. 6 item, tiap 6 item, tidak di item terakhir |
| AdMob SDK + Firebase menambah ukuran & startup | App lambat | Init setelah consent, banner lazy, ukur startup di F3 |
| R8 memotong kelas iklan | Iklan tidak tampil di release | Keep rules C7 + uji release |
| Video menolak embed (101/150/153) | Player gagal untuk video tertentu | Pesan jelas + tombol Next/"Tonton di YouTube"; uji sampel video di F3 |
| WebView/iframe lifecycle (suara tetap jalan, fullscreen rusak) | Pengalaman buruk | Pause saat background, `onShowCustomView`, regression F3 |
| Autoplay diblokir WebView | Video tidak langsung main | Overlay tombol Play; jangan asumsikan autoplay |
| GitHub Raw down / rate limit | Konten tidak termuat | Cache file + ETag + retry (sudah ada) |
| Schema `data.json` berubah | App crash parse | `version` + sanitasi; versi tak dikenal → pesan update |
| Play policy konten pihak ketiga | Review ditolak / takedown | Hanya embed resmi + branding utuh; pastikan hak/izin konten; privacy policy (U3) |
| Screenshot WebView hitam | Asset tidak bisa dipakai | Laporkan, jangan ganti manual diam-diam |
| Repo website/Play Console bukan milik agent | Blocker menumpuk di akhir | Semua blocker dikumpulkan di §7 dan ditanyakan lebih awal |
| Keystore release tidak ikut repo | AAB unsigned / upload key tidak dikenal | Putuskan U10 sebelum F4; jangan commit file keystore |

---

## 19. Session continuity

> Arsip: seluruh task sudah `COMPLETED` per 2026-12-14 (v2.5). Instruksi di
> bawah hanya berlaku bila user membuka scope baru.

Saat sesi baru dimulai di laptop eksekusi:

1. Baca dokumen ini §0, §6, §7, §11.3, §15, dan arsip §16.2 (jangan ulangi Fase 0–7).
2. Jalankan M0 preflight; perbarui §15.
3. Ambil task `PENDING` pertama yang dependency-nya terpenuhi (dan blocker-nya tidak aktif).
4. Cek level task. `HIGH` = verifikasi lebih ketat (test/review/bukti), tetap pakai model yang sama.
5. Jangan mengulang task `COMPLETED`; verifikasi cepat kalau ragu.
6. Setelah selesai: update §9, §15, §16, commit.

**Langkah berikutnya:** tidak ada. Seluruh milestone M0–M7 selesai per
2026-12-14 (v2.5; E/F/A5 berdasarkan pernyataan user, T-09). Dokumen ini kini
berstatus arsip final; pekerjaan baru hanya dimulai bila ada scope tambahan
yang disetujui user dan dicatat sebagai revisi baru.

### 19.1 Prompt handoff (arsip — tidak lagi diperlukan karena semua task selesai)

```
Kamu melanjutkan implementasi playbook untuk app "Ijazah Gus Baha" di repo ini.
Baca EXECUTION_PLAN.md (v2.5) sebagai Single Source of Truth, lalu:
1. Jalankan M0 preflight (P1–P7) dan laporkan hasilnya.
2. Tanyakan ke saya blocker §7 yang memang milik user SEBELUM task terkait
   (U1 icon, U4 Play Console, U6 UMP/AdMob, U7 device, U10 keystore).
   U2 sudah dijawab: package name TIDAK diubah (com.henrisusanto.creativeislandhub).
3. U3 (privacy policy) dan U5 (Firebase console/RC/link) KERJAKAN SENDIRI lewat
   browser — repo website ada di GitHub, google-services.json sudah cocok.
   Eskalasi ke saya hanya kalau login/MFA/permission memblokir.
4. Kerjakan task PENDING pertama sesuai dependency & peta paralel §8.1.
   Jangan mengulang Fase 0–7 yang sudah selesai (§16.2).
5. Pakai satu model untuk semua task; level HIGH bukan alasan minta model lain,
   tapi wajib verifikasi lebih ketat (test, review, bukti output).
6. Update §9, §15, §16 setiap task selesai; jangan klaim test yang belum dijalankan.
Batasan: namespace & applicationId jangan diubah (com.henrisusanto.creativeislandhub),
jangan buat App Icon, tanpa video tutorial, tanpa pemilih bahasa, konten data.json
tetap GitHub Raw. Jaga regression baseline §11.3 tetap hijau.
```
