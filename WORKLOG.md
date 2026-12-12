# Worklog

## 2026-12-10

### Halaman utama: judul "Galeri" diganti search bar

- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/gallery/GalleryScreen.kt`
  - Judul `TopAppBar` "Galeri" diganti menjadi kolom pencarian (`OutlinedTextField`)
    dengan ikon cari dan tombol hapus (clear).
  - Daftar galeri difilter berdasarkan judul secara case-insensitive saat pengguna mengetik.
  - Bila hasil pencarian kosong, ditampilkan pesan "Galeri tidak ditemukan."
- `android/app/src/main/res/values/strings.xml`
  - Menambah string `search_galleries` ("Pencarian") dan `clear_search` ("Hapus pencarian").
- `android/app/src/androidTest/java/com/henrisusanto/creativeislandhub/ui/gallery/GalleryPlaylistFlowTest.kt`
  - Menambah test `searchFiltersGalleriesByTitle` untuk memverifikasi filter pencarian.
- Verifikasi: `./gradlew :app:compileDebugKotlin` berhasil.

### Halaman utama: galeri jadi 1 kolom, thumbnail kiri + judul kanan

- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/gallery/GalleryScreen.kt`
  - `LazyVerticalGrid` diganti `GridCells.Fixed(1)` (sertakan skeleton), jadi setiap baris berisi 1 item.
  - `GalleryCard` diubah menjadi `Row`: thumbnail 120dp (rasio 16:9) di kiri, `Column` di kanan berisi judul (maks 2 baris) dan jumlah video di bawahnya.
  - `GalleryCardSkeleton` diubah mengikuti layout baru (thumbnail kiri, blok teks kanan).
- Verifikasi: `./gradlew :app:compileDebugKotlin` dan `:app:testDebugUnitTest` lulus, serta `:app:connectedDebugAndroidTest` untuk `GalleryPlaylistFlowTest` (3 tes) lulus.

### Halaman nonton video: fullscreen, tap putar/jeda, swipe navigasi

- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/player/PlayerScreen.kt`
  - Menghapus top app bar/tombol kembali dan panel info di bawah video; tampilan kini memenuhi layar dengan system bar tersembunyi (muncul lagi saat keluar dari halaman).
  - Menambahkan overlay judul video + posisi di bagian bawah video.
  - Tap di layar: pause/play; swipe up: video sebelumnya; swipe down: video berikutnya. Autoplay tetap aktif.
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/player/PlayerViewport.kt`
  - Gesture surface Compose dipakai untuk test double; error overlay kehilangan tombol sebelumnya/berikutnya (tombol coba lagi dan tonton di YouTube tetap).
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/player/YouTubePlayerWebView.kt`
  - Menambahkan `OnTouchListener` + `PlayerTouchHandler` agar tap/swipe ditangani di level WebView dan tidak diolah ulang oleh player YouTube.
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/player/PlayerTouchHandler.kt` (baru)
  - Penerjemah touch menjadi tap/swipe up/swipe down dengan ambang 120dp dan slop sentuh.
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/player/VideoInfoAndControls.kt`
  - Dihapus karena tidak dipakai lagi.
- `android/app/src/main/assets/player.html`
  - Mengatur `controls=0` dan menghapus `fs` agar tombol/kontrol YouTube tidak ikut tampil.
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/MainActivity.kt`
  - `PlayerScreen` tanpa parameter `onBack`; tombol kembali sistem masih berfungsi.
- `android/app/src/androidTest/java/com/henrisusanto/creativeislandhub/ui/player/PlayerScreenTest.kt`
  - Ditulis ulang: tap toggle, swipe up/down, batas awal/akhir, tidak ada tombol, error embed, overlay autoplay, lifecycle pause.
- `android/app/src/androidTest/java/com/henrisusanto/creativeislandhub/ui/player/PlayerTouchHandlerTest.kt` (baru)
  - Tes logika tap/swipe pada `PlayerTouchHandler`.
- Verifikasi: `./gradlew :app:compileDebugKotlin`, `:app:compileDebugAndroidTestKotlin`, dan `:app:testDebugUnitTest` lulus. `connectedDebugAndroidTest` tidak dijalankan karena tidak ada device/emulator yang terhubung.

### Halaman utama: lanjutkan video terakhir ditonton

> **Catatan (2026-12-12):** entri ini hanya mendokumentasikan **satu**
> `lastWatched` global. Ekspektasi resume per galeri (A3 lalu B4) belum
> tercakup; lihat entri "Klarifikasi: resume video harus per galeri" di bawah.

- `android/app/src/main/java/com/henrisusanto/creativeislandhub/data/repository/WatchedVideoStore.kt` (baru)
  - `WatchedVideo` (`galleryId`, `videoId`) dan interface `WatchedVideoStore`.
  - `SharedPreferencesWatchedVideoStore` menyimpan video terakhir di SharedPreferences app-private.
- `AppContainer.kt` / `ui/common/ViewModelProviders.kt`
  - Menyediakan `watchedVideoStore` dan meneruskannya ke `GalleryViewModel`.
- `viewmodel/GalleryViewModel.kt`
  - Membaca video terakhir saat ViewModel dibuat dan mengekspos `lastWatched`.
  - `recordWatched(galleryId, videoId)` menyimpan ke store sekaligus memperbarui state.
- `ui/player/PlayerScreen.kt`
  - Saat playback berstatus `PLAYING`, video yang sedang diputar dicatat lewat `recordWatched`.
- `ui/gallery/GalleryScreen.kt`
  - Galeri yang berisi video terakhir ditonton dipindah ke urutan pertama (setelah filter pencarian).
  - Klik galeri tersebut langsung memutar video terakhir yang ditonton (fallback ke video pertama
    bila video sudah tidak ada) melalui `onPlayVideo`, tanpa membuka halaman list.
  - Galeri lain tetap membuka playlist seperti biasa.
- `MainActivity.kt`
  - `onPlayVideo` menavigasi langsung ke route `player`.
- Test
  - `GalleryViewModelTest`: 2 test baru untuk baca/simpan video terakhir.
  - `ui/gallery/GalleryLastWatchedTest.kt` (baru): 4 test untuk urutan prioritas, klik langsung putar,
    klik galeri lain, dan fallback video pertama.
  - Memperbaiki import yang hilang di `PlayerScreenTest.kt` dan `PlayerViewport.kt` agar androidTest
    dapat dikompilasi.
- Verifikasi: `./gradlew :app:compileDebugKotlin`, `:app:testDebugUnitTest`, dan
  `:app:compileDebugAndroidTestKotlin` lulus.

### Revisi halaman nonton: navigasi atas kembali, judul di sepertiga bawah, auto-next

- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/player/PlayerScreen.kt`
  - Menambahkan kembali `TopAppBar` statis di atas player: ikon arrow kembali (deskripsi
    "Kembali") dan nama galeri, latar hitam, teks putih. Top bar memakai `Scaffold` sehingga
    selalu terlihat (bukan overlay/immersif).
  - `PlayerScreen`/`PlayerScreenContent` menerima lagi parameter `onBack`; `MainActivity`
    meneruskannya ke `popBackStack()` (kembali ke list playlist).
  - System bar tidak lagi disembunyikan di halaman player, agar top bar terlihat.
  - Overlay judul digeser dari tepi bawah ke area sepertiga bawah: `bottomGap =
    screenHeightDp / 5` (padding vertikal 16dp).
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/viewmodel/PlayerViewModel.kt`
  - Saat state YouTube `ENDED` dan masih ada video berikutnya, otomatis pindah ke video
    berikutnya (`selectIndex(current + 1)`, autoplay aktif); video terakhir tetap `ENDED`
    tanpa melompat keluar playlist.
- Test
  - `PlayerViewModelTest`: 2 test baru (auto-next saat ENDED; video terakhir tetap di posisi terakhir).
  - `PlayerScreenTest`: menambah `topBarShowsBackArrowAndGalleryName`; mengubah
    `playerHasNoPlaybackControls` (arrow kembali kembali ada, kontrol playback tetap tidak ada);
    pass `onBack`.
  - `PlayerScreenStateTest`: pass `onBack`.
- Verifikasi: `./gradlew :app:compileDebugKotlin`, `:app:compileDebugAndroidTestKotlin`,
  `:app:compileDebugUnitTestKotlin`, `:app:testDebugUnitTest`, dan `:app:assembleDebug` lulus
  (termasuk 2 test auto-next). `connectedDebugAndroidTest` tidak tuntas: device sempat
  `INSTALL_FAILED_USER_RESTRICTED` saat terkunci lalu koneksi terputus, sehingga UI/test
  perangkat belum bisa dijalankan.

### Back dari halaman video selalu ke halaman list video (playlist)

- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/navigation/NavRoutes.kt`
  - Helper baru `navigateBackToPlaylist(navController, galleryId)`: bila playlist galeri itu
    sudah ada di back stack, pop kembali ke instance tersebut; bila player dibuka langsung dari
    galeri (pertama kali / terakhir ditonton), buat playlist baru di atas start destination
    (`gallery -> playlist`). Mengembalikan `false` bila tidak ada yang masuk akal untuk di-pop.
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/MainActivity.kt`
  - `onBack` player kini memakai `navigateBackToPlaylist` (fallback `popBackStack()`), sehingga
    panah kembali di top bar player selalu mendarat di list video galeri itu, bukan list galeri.
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/player/PlayerScreen.kt`
  - `BackHandler(enabled = !isFullscreen)` di `PlayerScreenContent` meneruskan tombol back sistem
    ke `onBack` yang sama (saat fullscreen tetap keluar fullscreen dulu), agar back sistem juga
    menuju playlist, bukan ikut pop default ke galeri.
- Test
  - `PlayerBackNavigationTest` (baru, `createAndroidComposeRule` + NavHost asli): 3 test — panah
    top bar dari player langsung (galeri -> player) mendarat di playlist dan back berikutnya ke
    galeri; tombol back sistem dari player langsung juga ke playlist; panah top bar dari player
    yang dibuka lewat playlist kembali ke instance playlist yang sama.
- Verifikasi: `./gradlew :app:compileDebugKotlin`, `:app:compileDebugAndroidTestKotlin`,
  `:app:compileDebugUnitTestKotlin`, dan `:app:testDebugUnitTest` lulus; serta
  `:app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=...PlayerBackNavigationTest`
  **3 tes lulus di emulator (test(AVD) - 13)**. Device fisik `25062RN2DY - 16` gagal install
  (`INSTALL_FAILED_USER_RESTRICTED`, perlu unlock/allow USB install) sehingga build keseluruhan
  tetap FAILED karena device itu — bukan karena tesnya.

### Galeri pertama kali dibuka: langsung autoplay video pertama

- `android/app/src/main/java/com/henrisusanto/creativeislandhub/data/repository/WatchedVideoStore.kt`
  - Interface `WatchedVideoStore` ditambah `readOpenedGalleryIds()` dan `markGalleryOpened(galleryId)`.
  - `SharedPreferencesWatchedVideoStore` menyimpan set id galeri yang pernah dibuka di key
    `opened_gallery_ids` (di `last_watched_video` preferences yang sama, write best-effort).
  - Migrasi: galeri yang memuat video terakhir ditonton (`read()?.galleryId`) selalu dianggap
    sudah pernah dibuka, agar pengguna lama tidak terkejut autoplay lagi.
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/viewmodel/GalleryViewModel.kt`
  - State baru `openedGalleryIds` dibaca dari store saat ViewModel dibuat.
  - `markGalleryOpened(galleryId)` menandai galeri sebagai sudah dibuka dan mengembalikan
    `true` hanya pada pembukaan pertama; `recordWatched` kini juga menandai galerinya dibuka.
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/gallery/GalleryScreen.kt`
  - Klik galeri yang belum pernah dibuka (dan punya video) langsung memutar video pertama
    lewat `onPlayVideo(gallery.id, 0)` tanpa membuka halaman playlist; player yang sudah
    ada meminta autoplay (`autoplayRequested`/`autoplayOnLoad`) sehingga video langsung putar.
  - Galeri kosong tetap membuka playlist (fallback `onGalleryClick`), dan galeri yang sudah
    pernah dibuka tetap membuka playlist seperti sebelumnya. Klik galeri terakhir ditonton
    kini juga menandai galeri tersebut sebagai sudah dibuka.
- Test
  - `GalleryViewModelTest`: 3 test baru (`markGalleryOpened` hanya `true` sekali dan persist,
    `openedGalleryIds` terpulihkan dari store termasuk galeri terakhir ditonton, dan
    `recordWatched` menandai galeri dibuka) + fake store diperbarui mengikuti interface baru.
  - `GalleryLastWatchedTest`: 2 test instrumented baru (`firstTimeGalleryPlaysFirstVideo` —
    klik galeri yang belum pernah dibuka memutar video pertama dan menandainya dibuka;
    `firstTimeGalleryWithNoVideosOpensPlaylist` — galeri kosong tetap membuka playlist).
  - `PlayerViewModelTest`: 1 test baru bahwa bind di indeks 0 meminta autoplay
    (`autoplayRequested`/`autoplayOnLoad` aktif).
  - `TestFixtures.kt`: `FakeWatchedVideoStore` mendukung `openedGalleryIds`.
- Verifikasi: `./gradlew :app:compileDebugKotlin`, `:app:compileDebugAndroidTestKotlin`,
  `:app:compileDebugUnitTestKotlin`, dan `:app:testDebugUnitTest` lulus. `connectedDebugAndroidTest`
  tidak dijalankan (tidak ada device/emulator yang dikonfirmasi terhubung).

## 2026-12-12

### Pemutaran otomatis kembali ke awal setelah video terakhir playlist/Favorit selesai

- `android/app/src/main/java/com/henrisusanto/creativeislandhub/viewmodel/PlayerViewModel.kt`
  - `onPlayerStateChange(YT_STATE_ENDED)`: bila video terakhir dalam antrean (playlist galeri atau antrean Favorit), kini memanggil `selectIndex(0)` dan autoplay lanjut; sebelumnya berhenti di `ENDED` tanpa melompat. Antrean Favorit lintas galeri tetap diikuti, jadi "urutan pertama" adalah item pertama antrean yang sedang diputar.
  - Efek `PlayerEffect.VideoCompleted` tetap dikirim untuk video terakhir sebelum loop, sehingga rekap selesai di halaman utama tidak berubah.
- Test
  - `PlayerViewModelTest`: `bookmarks queue auto-next crosses galleries and stops at the end` -> `bookmarks queue auto-next loops back to the first video after the last`: antrean 2 item lintas galeri; ENDED di item terakhir -> indeks 0 (Galeri A), LOADING, `autoplayRequested` true. `last video ending stays on the last video` -> `last video ending loops back to the first video`: playlist 3 video, mulai index 2; ENDED -> index 0 "Video 1", LOADING, autoplay diminta. Fixture antrean Favorit diganti id YouTube valid 11 karakter (sebelumnya id pendek sehingga state ERROR dan assertion LOADING tidak valid).
  - `PlayerScreenTest`: tambah `lastVideoEndingLoopsBackToFirstVideo` — player playlist mulai di video ke-3 dari 3, ENDED -> judul "Gus Baha Video Satu", "Video 1 dari 3", autoplay diminta.
- Dokumentasi: `BOOKMARK_PLAN.md` §2.6/§5/§6/§8.7/ringkasan keputusan #7 dari "berhenti di akhir tanpa wrap" menjadi loop ke item pertama + autoplay. `EXECUTION_PLAN.md` QA matrix mencatat coverage loop otomatis lewat test unit/instrumented; slow network/embed dan verifikasi manual device fisik masih terbuka.
- Verifikasi: `./gradlew :app:testDebugUnitTest` 79 tes lulus; `:app:connectedDebugAndroidTest` 68 tes lulus di `test(AVD) - 13` (0 gagal/error), termasuk 11 `PlayerScreenTest`; `:app:assembleDebug` lulus.

### Halaman utama: galeri yang semua videonya sudah selesai ditonton ditaruh paling bawah

- `android/app/src/main/java/com/henrisusanto/creativeislandhub/data/repository/WatchedVideoStore.kt`
  - Tipe baru `CompletedVideo` (`galleryId`, `videoId`).
  - Interface `WatchedVideoStore` ditambah `readCompletedVideos()` dan `markVideoCompleted(video)`.
  - `SharedPreferencesWatchedVideoStore` menyimpan daftar video yang selesai ditonton di key
    `completed_videos` (format `galleryId\nvideoId`, di preferences `last_watched_video`).
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/viewmodel/PlayerViewModel.kt`
  - Effect baru `PlayerEffect.VideoCompleted(galleryId, videoId)`, dikirim setiap kali status
    YouTube `ENDED` (termasuk saat otomatis pindah ke video berikutnya).
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/player/PlayerScreen.kt`
  - Effect `VideoCompleted` diteruskan ke `GalleryViewModel.recordVideoCompleted`.
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/viewmodel/GalleryViewModel.kt`
  - State baru `completedVideos` dibaca dari store saat ViewModel dibuat.
  - `recordVideoCompleted(galleryId, videoId)` menyimpan ke store sekaligus memperbarui state.
- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/gallery/GalleryScreen.kt`
  - Urutan daftar: galeri yang **semua** videonya sudah selesai ditonton ditaruh paling bawah;
    di antara galeri lain, galeri terakhir ditonton tetap paling atas.
  - Galeri yang baru sebagian ditonton (atau kosong) tidak dianggap selesai, jadi urutannya tetap.
- Test
  - `GalleryViewModelTest`: 2 test baru (`recordVideoCompleted` tersimpan dan terekspos;
    daftar video selesai dipulihkan dari store). Fake store diperbarui.
  - `PlayerViewModelTest`: 1 test baru bahwa video `ENDED` mengirim `PlayerEffect.VideoCompleted`.
  - `GalleryLastWatchedTest`: 2 test instrumented baru (galeri selesai tampil paling bawah;
    galeri yang baru sebagian ditonton tidak turun urutannya). `FakeWatchedVideoStore` diperbarui.
- Verifikasi: `./gradlew :app:compileDebugKotlin`, `:app:compileDebugUnitTestKotlin`,
  `:app:compileDebugAndroidTestKotlin`, dan `:app:testDebugUnitTest` lulus.
  `connectedDebugAndroidTest` tidak dijalankan (tidak ada device/emulator yang dikonfirmasi terhubung).

### Pencarian galeri juga mencocokkan judul video

- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/gallery/GalleryScreen.kt`
  - Filter pencarian kini menampilkan galeri bila judul galeri **atau** salah satu judul
    video di dalamnya cocok dengan kata kunci (case-insensitive), sehingga video bisa
    ditemukan tanpa harus tahu nama galerinya.
- `android/app/src/androidTest/java/com/henrisusanto/creativeislandhub/ui/gallery/GalleryPlaylistFlowTest.kt`
  - Menambah test `searchFindsGalleriesByVideoTitle`: memasukkan kata dari judul video
    menampilkan galeri pemiliknya dan menyembunyikan galeri lain.
- Verifikasi: `./gradlew :app:compileDebugKotlin` dan `:app:compileDebugAndroidTestKotlin`
  berhasil. `connectedDebugAndroidTest` tidak dijalankan (tidak ada device/emulator yang
  dikonfirmasi terhubung).

### Klarifikasi: resume video harus per galeri (belum diimplementasikan)

Status: **ekspektasi dari test manual — belum selaras dengan implementasi saat ini.**

- Ekspektasi:
  - Setelah menonton video ke-3 galeri A (**A3**) lalu video ke-4 galeri B (**B4**),
    membuka galeri A lagi harus autoplay **A3**, dan membuka galeri B harus autoplay **B4**.
  - Posisi terakhir ditonton disimpan **per `galleryId`**, bukan satu
    `lastWatched` global.
- Kondisi implementasi saat ini:
  - `WatchedVideoStore` hanya menyimpan satu pasangan `galleryId`/`videoId` di
    preferences `last_watched_video` (key `gallery_id` dan `video_id`).
  - `GalleryViewModel.recordWatched()` menimpa posisi sebelumnya setiap kali video
    mulai diputar.
  - `GalleryScreen` hanya resume bila galeri yang diketuk sama dengan
    `lastWatched.galleryId`; galeri lain yang sudah pernah dibuka membuka Playlist,
    dan galeri yang belum pernah dibuka autoplay video pertama.
  - Akibatnya, setelah B4 ditonton, posisi A3 tidak lagi tersimpan sebagai posisi
    resume.
- Ketidakselarasan dengan entri worklog sebelumnya:
  - "Halaman utama: lanjutkan video terakhir ditonton" (2026-12-10) hanya
    mendokumentasikan satu video terakhir global.
  - "Galeri pertama kali dibuka: langsung autoplay video pertama" (2026-12-10)
    menjelaskan autoplay pembukaan pertama, bukan resume posisi masing-masing
    galeri.
  - "Back dari halaman video selalu ke halaman list video (playlist)"
    (2026-12-10) mendokumentasikan kondisi sebelum perubahan Bookmark. Di working
    tree yang belum di-commit, helper `navigateBackToPlaylist()` dihapus dan
    `onBack` memakai `popBackStack()`, sehingga direct Player kembali ke Galeri.
- Rekomendasi:
  - Tambahkan storage `Map<galleryId, videoId>` (plus migrasi dari key lama) dan
    ekspos posisi per galeri dari `GalleryViewModel`.
  - Pilih satu model UX: kartu galeri selalu memutar posisi resume galeri
    (fallback video pertama) dengan aksi "Daftar video", atau kartu selalu
    membuka Playlist dengan aksi "Lanjutkan".
  - Detail rancangan dan acceptance criteria ada di `BOOKMARK_PLAN_CORRECTION.md`
    §11.
- Verifikasi: belum ada perubahan kode untuk ekspektasi ini.
  `./gradlew :app:testDebugUnitTest` lulus, tetapi test lama belum mencakup
  resume per galeri (A3/B4).

### Koreksi Bookmark: Back direct Player, kartu galeri konsisten, resume per galeri

Status: **diimplementasikan 2026-12-12.**

- Temuan 1 — Back dari direct Player:
  - `NavRoutes.navigateBackToPlaylist()` dikembalikan (dari `060ab9c`).
  - `MainActivity` `onBack` Player: Favorit → `popBackStack()`, selain itu helper
    Playlist dengan fallback `popBackStack()`. Stack menjadi gallery → playlist →
    player untuk pemutaran langsung, sehingga Back pertama ke daftar video, Back
    kedua ke Galeri.
- Temuan 2 — pilihan kartu galeri: dipilih **Model 1**. Ketukan kartu galeri selalu
  memutar video resume galeri itu (fallback video pertama). Aksi eksplisit baru
  **“Daftar video”** (ikon `PlaylistPlay`, tag `gallery_list_<id>`) membuka
  Playlist. `openedGalleryIds` tidak lagi dipakai untuk navigasi.
- Temuan 3 — resume per galeri:
  - `WatchedVideoStore`: tambah `readForGallery()`, `readAllByGallery()`, dan
    `write()` yang memperbarui posisi global sekaligus posisi galeri. Key baru
    `watched_by_gallery`; migrasi otomatis dari key lama `gallery_id`/`video_id`.
  - `GalleryViewModel`: `watchedByGallery` StateFlow; `recordWatched()` menjaga
    `lastWatched` global untuk sorting dan tidak menghapus posisi galeri lain.
- Test:
  - `GalleryLastWatchedTest`: klik kartu selalu memutar (test ketuk dua kali),
    tombol Daftar video membuka Playlist, resume A3/B4 per galeri.
  - `PlayerBackNavigationTest`: direct Player (pertama & last-watched) → Playlist
    untuk panah top bar dan Back sistem; Back kedua → Galeri.
  - `MainNavigationTest`: fixture tanpa `openedGalleryIds`, plus test Back direct
    Player menampilkan daftar video.
  - `GalleryPlaylistFlowTest`: mengirim `onPlayVideo` eksplisit dan memakai tombol
    Daftar video.
  - `GalleryViewModelTest`: test unit resume per galeri dan pemulihan dari store.
  - `SharedPreferencesWatchedVideoStoreTest` (baru): resume per galeri pada
    SharedPreferences nyata, pemulihan setelah store dibuat ulang, dan migrasi
    key lama ke key per galeri.
- Dokumentasi: `BOOKMARK_PLAN.md` §2.5/§2.8/§4.9/§8.7/ringkasan keputusan
  disesuaikan dengan pengecualian direct Galeri → Playlist dan aturan kartu.
- Verifikasi: `./gradlew :app:compileDebugAndroidTestKotlin :app:testDebugUnitTest`
  lulus; `connectedDebugAndroidTest` untuk `PlayerBackNavigationTest`,
  `MainNavigationTest`, `GalleryLastWatchedTest`, dan `GalleryPlaylistFlowTest`
  di emulator: 23 test lulus; `SharedPreferencesWatchedVideoStoreTest`: 3 test
  lulus.

## 2026-12-13

### Halaman nonton video: judul diturunkan ke seperenam bawah

- `android/app/src/main/java/com/henrisusanto/creativeislandhub/ui/player/PlayerScreen.kt`
  - `PlayerTitleOverlay`: jarak bawah overlay judul diubah dari
    `screenHeightDp / 5` menjadi `screenHeightDp / 10`, sehingga judul berada di
    area seperenam bawah layar (sebelumnya sekitar sepertiga bawah). Komentar
    fungsi ikut disesuaikan.
- Verifikasi: `./gradlew :app:compileDebugKotlin` lulus. Tampilan belum dicek di
  device/emulator.

### Rencana halaman Bookmark (Video Favorit) selesai dikerjakan, file rencana dihapus

- `BOOKMARK_PLAN.md` — rencana lengkap fitur halaman Bookmark (Video yang Disukai/Favorit) telah selesai dikerjakan dan dicatat; file rencana dihapus karena tidak lagi perlu disimpan.
- Ringkasan keputusan final dari rencana:
  - Istilah UI: **Favorit** (internal tetap `BookmarkStore` / `NavRoutes.BOOKMARKS`).
  - Pintu masuk: bottom `NavigationBar` Galeri \| Favorit; hanya tampil di root tab, memilih tab membuka root.
  - Toggle bookmark di Player: ya, sertakan di v1 (tombol di `PlayerTitleOverlay`, tidak menembus gestur tap-to-pause).
  - Urutan daftar: terbaru disimpan dulu (`addedAtMillis` descending).
  - Video bookmark yang sudah tidak ada di katalog (orphan): disembunyikan tanpa dihapus dari storage (tidak ada pruning otomatis).
  - Snackbar undo: tidak di v1.
  - Antrean playback: auto-next mengikuti daftar Favorit, setelah item terakhir kembali ke item pertama (loop); judul Player adalah judul video yang diputar; Back dari Favorit ke Favorit, dari direct Galeri ke daftar video galeri tersebut.
- Verifikasi: `./gradlew :app:testDebugUnitTest` dan `:app:assembleDebug` lulus.
