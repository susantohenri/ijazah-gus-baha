# 10 Saran Fitur — Ijazah Gus Baha

> Status: **Draft rekomendasi — belum dieksekusi.**
> Tanggal: 2026-12-12
> Basis: kondisi kode saat ini (`README.md`, `EXECUTION_PLAN.md`, `WORKLOG.md`, `BOOKMARK_PLAN.md`).

---

## 1. Ringkasan kondisi saat ini

Yang sudah ada dan bisa dipakai sebagai fondasi:

- Katalog galeri dari satu file JSON GitHub Raw, dengan cache offline terakhir.
- Pencarian **judul galeri** di halaman utama.
- Halaman playlist per galeri, lalu player YouTube IFrame fullscreen.
- Navigasi player: tap play/pause, swipe atas/bawah, auto-next, dan back ke playlist.
- "Lanjutkan menonton": galeri terakhir ditonton diprioritaskan di halaman utama.
- Galeri yang pertama kali dibuka langsung memutar video pertama.
- Penyimpanan lokal memakai `SharedPreferences` (belum ada Room/DataStore).

Batasan yang harus dihormati saat memilih fitur:

| Batasan | Konsekuensi |
|---|---|
| Tidak ada backend/akun | Fitur harus lokal atau memanfaatkan GitHub Raw + WorkManager |
| Player memakai YouTube IFrame di `WebView` | Kontrol terbatas pada API resmi (`playVideo`, `pauseVideo`, `seekTo`, `setPlaybackRate`, dll.) |
| Dilarang mengunduh/mengekstrak stream YouTube | Tidak ada fitur "download video" |
| Katalog dikelola lewat `data.json` | Fitur konten baru harus tetap kompatibel dengan skema JSON |
| Tanpa login | Sinkronisasi antar-perangkat tidak menjadi prioritas |

**Catatan:** fitur **Favorit/Bookmark** sudah punya rencana sendiri di `BOOKMARK_PLAN.md`
(dengan keputusan "Favorit" + bottom navigation), jadi **tidak dihitung** dalam 10 saran ini.

---

## 2. Tabel ringkasan 10 fitur

| # | Fitur | Masalah utama yang diselesaikan | Dampak | Usaha | Prioritas |
|---|---|---|---|---|---|
| 1 | Riwayat tonton + lanjutkan dari posisi terakhir | Video selalu mulai dari awal, riwayat lama hilang | Tinggi | M | **P0** |
| 2 | Pencarian video global | Pencarian hanya mencakup judul galeri | Tinggi | S | **P0** |
| 3 | Putar semua, acak, dan ulang | Harus memilih video satu per satu | Sedang–tinggi | S | P1 |
| 4 | Kecepatan putar + sleep timer | Kajian panjang; tidak bisa dipercepat/dihentikan otomatis | Tinggi | S | P1 |
| 5 | Bagikan video + deep link | Video tidak bisa dibagikan langsung ke orang lain | Sedang | S–M | P1 |
| 6 | Notifikasi konten baru + pengingat harian | Pengguna tidak tahu katalog diperbarui; tidak ada pengingat | Sedang | M | P1 |
| 7 | Tema gelap/terang + aksesibilitas | Tema hanya mengikuti sistem; kontrol aksesibilitas kurang | Sedang | S | P1 |
| 8 | Widget & shortcut "Lanjutkan menonton" | Harus membuka aplikasi untuk melanjutkan tontonan | Sedang | S (shortcut) / L (widget) | P2 |
| 9 | Catatan bertimestamp per video | Poin penting kajian tidak bisa dicatat dan dicari lagi | Sedang (niche) | M | P2 |
| 10 | Mode hemat data + offline lebih baik | Kuota terpakai tanpa kendali; thumbnail kosong saat offline | Sedang–tinggi | M | P1 |

Keterangan usaha: **S** ≤ 1–2 hari, **M** = 3–5 hari, **L** > 5 hari (untuk 1 developer, termasuk test).

---

## 3. Detail 10 fitur

### 1) Riwayat tonton + lanjutkan dari posisi terakhir — P0

**Masalah.** Saat ini aplikasi hanya mengingat **satu** video terakhir, dan selalu memutarnya dari detik 0.
Pengguna yang berhenti di tengah kajian 30 menit harus mencari posisinya sendiri, dan tidak bisa melihat
apa saja yang sudah ditonton.

**Perilaku yang diusulkan.**

- Simpan riwayat (misalnya maksimal 100 entri): `galleryId`, `videoId`, `positionSeconds`,
  `durationSeconds`, `lastPlayedAt`.
- Halaman **Riwayat** menampilkan video terakhir ditonton, dengan progress bar dan sisa durasi.
- Saat membuka video yang punya posisi tersimpan, tampilkan pilihan **"Lanjutkan dari 12:34"** atau
  **"Mulai dari awal"**. Bisa juga langsung seek untuk pengalaman yang lebih cepat.
- Baris progres kecil di playlist untuk video yang sudah ditonton sebagian.
- Entri yang mendekati akhir (misalnya > 95%) dianggap selesai dan dimulai dari awal.
- "Lanjutkan menonton" di halaman utama memakai riwayat terbaru, menggantikan `WatchedVideo` tunggal
  (tetap disimpan sebagai fallback/migrasi).

**Pendekatan teknis.**

- `WatchHistoryStore` baru mengikuti pola `WatchedVideoStore` (interface + SharedPreferences,
  encode/decode JSON list dengan `kotlinx.serialization`, write best-effort `runCatching`).
- `player.html` mengirim progres lewat bridge setiap ±5 detik, misalnya
  `AndroidPlayer.onProgress(currentSeconds, durationSeconds)`; ini menambah satu callback di
  `YouTubePlayerBridge`.
- `PlayerViewModel` menyimpan posisi saat `PAUSED`/`ENDED`/aplikasi ke background, dan memanggil
  `seekTo` setelah player `READY` (bukan sebelum, agar tidak diabaikan).
- Route baru `history`, memakai ulang `VideoRow` (yang akan diekstrak ke `ui/common` oleh rencana Favorit).

**Edge case.**

- `seekTo` harus menunggu `onReady`; jika autoplay diblokir, seek tetap disiapkan saat play.
- Video/galeri sudah dihapus dari katalog → lewati entri (jangan crash), jangan hapus permanen.
- Proses mati mendadak → simpan berkala, bukan hanya saat pause.
- Jangan menulis `SharedPreferences` setiap detik; tulis tiap 5–10 detik atau saat state berubah.

**Ukuran keberhasilan.** Persentase sesi yang memakai "Lanjutkan" dan penurunan waktu mencari posisi.

---

### 2) Pencarian video global — P0

**Masalah.** Kolom pencarian di halaman utama hanya memfilter **judul galeri**. Ketika katalog bertambah,
pengguna yang mengingat potongan judul video (misalnya "rezeki sudah diatur") tidak menemukannya.

**Perilaku yang diusulkan.**

- Satu kolom pencarian mencari **judul galeri dan judul video**.
- Hasil dikelompokkan: **Galeri** dan **Video**, atau memakai tab.
- Baris video menampilkan judul video + nama galeri + durasi; klik langsung membuka player pada
  indeks video yang benar.
- Tampilkan kata kunci yang cocok (highlight) dan state "tidak ditemukan".
- Opsional: saran pencarian terakhir (maksimal 5) yang bisa dihapus.

**Pendekatan teknis.**

- Lakukan filter di `GalleryViewModel`/state turunan, bukan di composable, agar mudah diuji.
- Normalisasi: `trim().lowercase()`; katalog saat ini kecil sehingga `contains` sudah cukup.
- Index player dihitung dari posisi video di galeri asalnya (`gallery.videos.indexOfFirst`), bukan
  indeks hasil pencarian.
- Tidak perlu API baru; bekerja juga saat offline karena memakai katalog yang sudah dimuat/cache.

**Edge case.** Query kosong = tampilkan galeri seperti sekarang; galeri tanpa video tidak muncul;
video duplikat di beberapa galeri ditampilkan dengan konteks galerinya.

**Ukuran keberhasilan.** Pencarian berhasil membuka video yang dicari dalam ≤ 2 interaksi.

---

### 3) Putar semua, acak, dan ulang — P1

**Masalah.** Untuk mendengarkan satu tema secara berurutan, pengguna harus mengetuk video satu per satu.
Auto-next sudah ada, tetapi tidak ada tombol "putar semua", mode acak, atau ulang.

**Perilaku yang diusulkan.**

- Tombol **"Putar semua"** di header playlist (mulai dari video pertama).
- Mode putar: **Berurutan**, **Acak**, **Ulang satu video**, **Ulang semua**.
- Indikator mode aktif di player (chip/ikon kecil) dan bisa diubah tanpa keluar.
- Mode diingat selama sesi (opsional: disimpan permanen).
- "Acak" tidak boleh langsung memutar video yang sama dua kali berturut-turut.

**Pendekatan teknis.**

- Tambah `PlayMode` di `PlayerViewModel` (misalnya `SEQUENTIAL`, `SHUFFLE`, `REPEAT_ONE`, `REPEAT_ALL`).
- Pusatkan logika "video berikutnya" di satu fungsi (`nextIndex()`), dipakai oleh `next()` dan
  `onPlayerStateChange(ENDED)` yang sekarang sudah ada.
- `REPEAT_ONE`: saat `ENDED`, panggil ulang video yang sama (naikkan `loadToken`).
- `REPEAT_ALL`: dari indeks terakhir kembali ke 0.
- Entry point "Putar semua" bisa memakai navigasi player yang sudah ada dengan `initialIndex = 0`.

**Edge case.** Playlist kosong; satu video + mode acak (tetap video itu); `previous()` saat acak
memakai urutan kunjungan, bukan urutan katalog acak baru.

**Ukuran keberhasilan.** Sesi mendengarkan berurutan tanpa interaksi tambahan.

---

### 4) Kecepatan putar + sleep timer — P1

**Masalah.** Kajian Gus Baha berdurasi panjang. Pengguna sering ingin mempercepat (1,25×–2×) atau
mendengarkan sambil tidur dan ingin audio berhenti otomatis.

**Perilaku yang diusulkan.**

- Pilihan kecepatan: **0,75× / 1× / 1,25× / 1,5× / 1,75× / 2×**, dengan indikator di player.
- **Sleep timer**: 15/30/45/60 menit atau "sampai video selesai"; tampilkan sisa waktu.
- Saat timer habis: pause dan tampilkan overlay "Timer selesai".
- Kecepatan dipertahankan saat pindah video (diterapkan ulang setelah player siap).
- Timer bisa dibatalkan dari sheet yang sama.

**Pendekatan teknis.**

- Tambah fungsi di `player.html`, misalnya `setPlaybackRate(rate)` yang memanggil
  `player.setPlaybackRate(rate)`; dieksekusi lewat `evaluateJavascript` dari `YouTubePlayerWebView`.
- Simpan `playbackRate` di `PlayerUiState`; terapkan ulang pada `onPlayerReady` dan setiap ganti video.
- Sleep timer cukup `viewModelScope.launch { delay(...) ; pause() }` di `PlayerViewModel`, dengan
  job yang dibatalkan saat timer diganti/dimatikan.
- Timer tidak perlu berjalan saat aplikasi di background karena playback memang dipause oleh lifecycle
  (perilaku saat ini), tetapi state timer harus tetap konsisten saat kembali.

**Edge case.** Player belum siap saat rate diterapkan; error embed; timer dan auto-next bersamaan;
timer habis saat video sudah `ENDED`.

**Ukuran keberhasilan.** Pengguna bisa menyelesaikan kajian panjang tanpa menyentuh layar terus-menerus.

---

### 5) Bagikan video + deep link — P1

**Masalah.** Tidak ada cara membagikan kajian tertentu. Kalaupun pengguna menyalin URL YouTube,
penerima tidak diarahkan ke aplikasi.

**Perilaku yang diusulkan.**

- Ikon **Bagikan** di baris playlist dan overlay player.
- Share sheet Android berisi judul video + URL YouTube + tautan aplikasi.
- Aplikasi menangani `ijazahgusbaha://watch/{galleryId}/{videoId}` dan langsung membuka player.
- Jika galeri/video tidak ditemukan di katalog, tampilkan pesan ramah dan arahkan ke halaman galeri.
- Opsional: tombol "Salin tautan" tanpa membuka share sheet.

**Pendekatan teknis.**

- Share: `Intent(ACTION_SEND)` dengan `type = "text/plain"` lewat context.
- Deep link: `intent-filter` di `AndroidManifest.xml`, lalu parse `Uri` di `MainActivity`.
  Karena aplikasi memakai satu activity, set `launchMode="singleTop"` dan tangani `onNewIntent`
  agar tautan saat aplikasi sudah terbuka tidak membuat instance baru.
- Validasi `galleryId`/`videoId` **setelah** katalog dimuat, bukan hanya dari URI.
- URL video diambil dari `Video.youtubeUrl`/id yang sudah tersanitasi.

**Catatan penting.** Android App Links berbasis `https://` memerlukan domain yang bisa menaruh
`assetlinks.json`; GitHub Raw tidak cocok untuk itu. Untuk v1 gunakan custom scheme, dan
cantumkan URL YouTube agar tautan tetap berguna di luar aplikasi. Jangan membuat tautan
`https://youtube.com/...` yang berpura-pura menjadi milik aplikasi.

**Edge case.** Deep link saat cold start (katalog belum selesai dimuat); video dihapus; ID berisi
karakter yang perlu di-encode; aplikasi dibuka dari share sheet lalu di-back.

**Ukuran keberhasilan.** Jumlah share per pengguna aktif dan deep link yang berhasil membuka video.

---

### 6) Notifikasi konten baru + pengingat harian — P1

**Masalah.** Konten diperbarui hanya dengan mengubah `data.json`, sehingga pengguna tidak tahu ada
kajian baru. Tidak ada mekanisme pengingat untuk kembali menonton.

**Perilaku yang diusulkan.**

- **Konten baru:** cek katalog secara berkala (misalnya tiap 12 jam). Jika `updatedAt`/`version`
  berubah atau muncul galeri/video baru, kirim notifikasi "Koleksi baru: …" yang membuka galeri terkait.
- **Pengingat harian (opsional):** pengguna memilih jam, misalnya 05.30 atau 19.00, dengan pesan
  "Waktunya ngaji bersama Gus Baha".
- Keduanya bisa dimatikan terpisah di halaman Pengaturan.
- Jangan mengirim notifikasi pada peluncuran pertama atau saat data yang sama dicek ulang.

**Pendekatan teknis.**

- WorkManager: `PeriodicWorkRequest` (minimal 15 menit; gunakan 12 jam) dengan constraint network.
- Bandingkan `updatedAt` + `version` + daftar `galleryId` terakhir yang sudah dilihat; simpan
  "last seen catalog signature" di SharedPreferences/DataStore.
- `NotificationChannel` + `POST_NOTIFICATIONS` runtime permission untuk Android 13+.
- Pengingat harian memakai WorkManager harian (inexact) agar tidak perlu izin exact alarm;
  jangan pakai `AlarmManager.setExact` kecuali benar-benar diperlukan.
- Deep link notifikasi memakai skema dari fitur #5 (atau langsung membuka galeri).
- Dependency baru: `androidx.work:work-runtime-ktx`.

**Edge case.** Izin notifikasi ditolak; perangkat offline; notifikasi duplikat karena pekerjaan
terjadwal ganda (pakai `enqueueUniquePeriodicWork`); pengguna mengubah zona waktu; penghemat baterai
menunda pekerjaan (jelaskan di UI bahwa notifikasi tidak instan).

**Ukuran keberhasilan.** Rasio pengguna yang membuka aplikasi dari notifikasi.

---

### 7) Tema gelap/terang + aksesibilitas — P1

**Masalah.** `IjazahGusBahaTheme` saat ini hanya mengikuti tema sistem. Pengguna tidak bisa memaksa
mode gelap/terang, dan beberapa kontrol perlu dipastikan ramah aksesibilitas.

**Perilaku yang diusulkan.**

- Pilihan tema: **Ikuti sistem / Terang / Gelap** di halaman Pengaturan.
- Opsi "gunakan warna dinamis" (Material You) bila tersedia, atau minimal warna brand yang konsisten.
- Audit aksesibilitas: target sentuh ≥ 48dp, `contentDescription` untuk semua ikon, kontras teks,
  dukungan pembesaran font sistem tanpa layout terpotong.
- Player tetap hitam di kedua tema (sudah sesuai untuk video).

**Pendekatan teknis.**

- `ThemeMode` disimpan di SharedPreferences/DataStore; `MainActivity` mengumpulkan state dan
  meneruskan `darkTheme` ke `IjazahGusBahaTheme`.
- Status bar/navigation bar icon mengikuti tema (edge-to-edge sudah dipakai).
- Tidak perlu mengubah color scheme besar; `lightColorScheme()`/`darkColorScheme()` sudah tersedia.
- Uji dengan font scale 1.3–2.0 dan TalkBack untuk layar utama.

**Edge case.** Perubahan tema saat player terbuka; dialog/sheet yang belum mengikuti tema;
kontras overlay player.

**Ukuran keberhasilan.** Tidak ada temuan aksesibilitas kritis; preferensi tema bertahan setelah restart.

---

### 8) Widget & shortcut "Lanjutkan menonton" — P2

**Masalah.** Untuk melanjutkan tontonan, pengguna harus membuka aplikasi, menunggu katalog dimuat,
lalu mengetuk galeri. Ini friksi yang bisa dikurangi.

**Perilaku yang diusulkan.**

- **Shortcut dinamis** saat ikon aplikasi ditekan lama: "Lanjutkan: <judul video>" langsung ke player.
- **Widget 4×2 (opsional):** thumbnail video terakhir, judul, tombol putar, dan 2 galeri terbaru.
- Shortcut diperbarui setiap `recordWatched`; widget diperbarui saat aplikasi dibuka atau
  setelah katalog dimuat.

**Pendekatan teknis.**

- Shortcut: `ShortcutManagerCompat` + `ShortcutInfoCompat`, memakai deep link dari fitur #5.
  Ini pilihan pertama karena ringan dan tanpa dependency baru.
- Widget: `androidx.glance:glance-appwidget` (Compose untuk widget). Klik memakai `PendingIntent`
  dengan deep link. Batasi konten widget (tidak bisa scroll bebas) dan sediakan state "belum ada
  riwayat".
- Jangan memuat jaringan dari widget; gunakan data lokal yang sudah tersimpan.

**Edge case.** Video terakhir dihapus dari katalog → shortcut menampilkan pesan/fallback ke galeri;
widget usang setelah katalog berubah; peluncur (launcher) tidak mendukung shortcut dinamis;
perubahan ukuran widget di Android 12+.

**Ukuran keberhasilan.** Waktu dari layar utama ke video berjalan < 5 detik.

---

### 9) Catatan bertimestamp per video — P2

**Masalah.** Banyak poin penting dalam kajian, tetapi tidak ada tempat untuk mencatat "menit ke-12:
tentang rezeki". Pengguna akhirnya mencatat di aplikasi lain tanpa konteks waktu.

**Perilaku yang diusulkan.**

- Tombol **"Tambah catatan"** di player; otomatis mengisi timestamp posisi saat ini.
- Daftar catatan per video; mengetuk catatan melakukan `seekTo` ke timestamp tersebut.
- Catatan bisa diedit/dihapus, dan diekspor/dibagikan sebagai teks:
  `[12:34] Pentingnya niat — <judul video>`.
- Indikator kecil di playlist bila video punya catatan.
- Semua data lokal; tanpa akun.

**Pendekatan teknis.**

- `NoteStore` dengan pola yang sama seperti `WatchHistoryStore`; key `(galleryId, videoId)`,
  nilai daftar `{timestampSeconds, text, createdAt}`.
- Posisi saat ini berasal dari callback progres yang sama dengan fitur #1 (tidak perlu bridge baru).
- UI: dialog/bottom sheet di player, plus halaman daftar catatan. Perhatikan gestur tap-to-pause:
  tombol catatan harus mengonsumsi klik dan tidak menembus ke viewport.
- `seekTo` memakai mekanisme yang sudah ada di #1.

**Edge case.** Mengetik saat video berjalan (pause otomatis saat dialog dibuka); timestamp setelah
seek; video dihapus; catatan kosong; keyboard menutupi input di layar penuh.

**Ukuran keberhasilan.** Jumlah catatan per pengguna aktif dan catatan yang dibuka kembali.

---

### 10) Mode hemat data + offline lebih baik — P1

**Masalah.** Thumbnail dan autoplay bisa menghabiskan kuota tanpa disadari. Saat offline, katalog
masih tampil, tetapi thumbnail dan beberapa aksi terasa rusak.

**Perilaku yang diusulkan.**

- Pengaturan **Hemat data**:
  - hanya aktif di jaringan seluler (Wi‑Fi tetap normal), atau bisa dipaksa selalu,
  - thumbnail resolusi lebih rendah (`mqdefault` alih-alih `hqdefault`),
  - autoplay dimatikan dan pengguna melihat tombol putar,
  - tampilkan peringatan kecil "Mode hemat data aktif".
- **Offline:**
  - banner offline yang sudah ada dipertahankan,
  - thumbnail yang sudah pernah dimuat tetap tampil dari disk cache,
  - tombol yang butuh jaringan diberi status/penjelasan, bukan gagal diam-diam.
- Opsional: tombol "Muat ulang katalog" manual dan info "Terakhir diperbarui: …".

**Pendekatan teknis.**

- Deteksi jaringan memakai `ConnectivityManager`/`NetworkCapabilities` yang sudah ada di
  `AppContainer`; bedakan `NET_CAPABILITY_NOT_METERED` untuk Wi‑Fi.
- Simpan preferensi di SharedPreferences/DataStore; teruskan ke `GalleryViewModel`/`PlayerViewModel`.
- Coil: atur disk/memory cache dan ukuran gambar; pilih URL thumbnail sesuai mode.
- Autoplay: teruskan `autoplayRequested = false` saat hemat data dan jaringan seluler.
- Tidak perlu mengunduh video (batasan YouTube); yang dioptimalkan hanya katalog dan gambar.

**Edge case.** Jaringan berubah saat aplikasi terbuka (Wi‑Fi → seluler); cache gambar penuh;
thumbnail gagal dimuat (tetap tampilkan placeholder); mode hemat data tidak boleh memblokir pemutaran
yang sudah dimulai pengguna secara manual.

**Ukuran keberhasilan.** Penurunan pemakaian data per sesi tanpa penurunan jumlah video yang ditonton.

---

## 4. Urutan implementasi yang disarankan

### Sprint 1 — Quick wins (1–2 minggu)

1. **#2 Pencarian video global** — dampak besar, risiko rendah, tidak perlu dependency baru.
2. **#4 Kecepatan putar + sleep timer** — kecil di kode, sangat terasa untuk kajian panjang.
3. **#3 Putar semua/acak/ulang** — memanfaatkan auto-next yang sudah ada.
4. **#7 Tema + aksesibilitas** — menyelesaikan fondasi UI sebelum fitur lain menambah layar.

### Sprint 2 — Retensi & kenyamanan (2–3 minggu)

5. **#1 Riwayat + resume posisi** — fondasi untuk #8 dan #9; kerjakan setelah bridge progres stabil.
6. **#10 Mode hemat data + offline**.
7. **#5 Bagikan + deep link** — dibutuhkan oleh #6 dan #8.

### Sprint 3 — Engagement (2–4 minggu)

8. **#6 Notifikasi konten baru + pengingat**.
9. **#8 Shortcut dulu, widget kemudian**.
10. **#9 Catatan bertimestamp** (opsional, setelah #1 stabil).

**Urutan alternatif jika targetnya retensi pengguna baru:** #1 → #2 → #5 → #6 → #8.

---

## 5. Ide yang sengaja tidak dimasukkan

| Ide | Alasan tidak diprioritaskan |
|---|---|
| Unduh video untuk ditonton offline | Melanggar YouTube ToS; stream tidak boleh diekstrak. Offline hanya untuk katalog/thumbnail |
| Audio latar belakang / layar mati | IFrame API mengharuskan player terlihat; implementasi di WebView rapuh dan berisiko melanggar kebijakan YouTube |
| Transkrip otomatis / ringkasan AI | Bergantung pada caption YouTube dan kuota API; kompleks, bukan fitur inti |
| Login, sinkronisasi cloud, multi-perangkat | Butuh backend dan akun; bertentangan dengan arsitektur tanpa server saat ini |
| Dashboard admin di aplikasi | Konten sudah dikelola lewat `data.json` + Git; dashboard menambah permukaan serangan dan maintenance |
| Komentar / live chat | Butuh moderasi dan API tambahan; di luar tujuan aplikasi |
| Chromecast | Bernilai, tetapi usaha besar (Cast SDK, receiver, sertifikasi) — kandidat fase lanjutan |
| Statistik/streak berlebihan | Bisa memotivasi, tetapi mudah terasa "gamifikasi" untuk konten kajian; tunda sampai ada kebutuhan nyata |

---

## 6. Keterkaitan dengan rencana Favorit (`BOOKMARK_PLAN.md`)

- Rencana Favorit sudah memutuskan **bottom navigation** `Galeri | Favorit`. Jika #1 (Riwayat)
  dikerjakan, pertimbangkan tab ketiga **Riwayat** — atau letakkan pintu masuk riwayat di top bar
  agar bottom bar tetap dua tab.
- Ekstraksi `VideoRow` ke `ui/common` yang direncanakan untuk Favorit akan langsung dipakai ulang
  oleh #1, #2, #3, dan #9. Kerjakan ekstraksi itu sekali, di awal.
- `GalleryViewModel` yang di-share sudah menjadi tempat alami untuk state riwayat, pencarian global,
  dan mode hemat data; hindari membuat ViewModel baru per fitur.
- #5 (deep link) sebaiknya menjadi fondasi #6 (notifikasi) dan #8 (shortcut), jadi jangan
  mengerjakannya paling akhir jika fitur engagement ingin cepat.

---

## 7. Rekomendasi eksekusi pertama

Jika harus memilih **tiga fitur** untuk dikerjakan setelah Favorit:

1. **Pencarian video global (#2)** — perbaikan yang langsung terasa, diff kecil.
2. **Riwayat + resume posisi (#1)** — nilai tertinggi untuk pengguna kajian panjang.
3. **Kecepatan putar + sleep timer (#4)** — pembeda yang murah dan sering diminta pada aplikasi ceramah.

Ketiganya tidak memerlukan backend, tidak melanggar kebijakan YouTube, dan memanfaatkan fondasi
`SharedPreferences`, `PlayerViewModel`, serta `YouTubePlayerBridge` yang sudah ada.
