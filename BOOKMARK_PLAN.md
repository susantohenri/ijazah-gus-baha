# Plan: Halaman Bookmark (Video yang Disukai)

> Status: **Siap dieksekusi — implementasi fitur belum dimulai.**
> Fitur: halaman yang menampilkan daftar video yang ditandai/disukai pengguna, bisa dibuka lagi untuk diputar.

---

## 1. Ringkasan & konteks saat ini

Belum ada konsep bookmark/like/favorite sama sekali di codebase (hasil pencarian `bookmark|favorite|like` kosong di luar `gradlew`). Jadi ini fitur baru dari nol, tapi fondasinya sudah mendukung:

| Hal yang sudah ada | Relevansi untuk bookmark |
|---|---|
| `GalleryViewModel` **dibagi** (shared) ke Gallery, Playlist, Player — dibuat sekali di `MainActivity` via `rememberGalleryViewModel()` | State bookmark bisa hidup di sini dan otomatis reaktif di semua layar, persis seperti `lastWatched` |
| `WatchedVideoStore` + `SharedPreferencesWatchedVideoStore` (interface + impl SharedPreferences, write best-effort pakai `runCatching`) | Pola yang sama persis untuk `BookmarkStore` — tidak perlu dependency baru (belum ada Room/DataStore di proyek) |
| `NavRoutes` (`gallery`, `playlist/{galleryId}`, `player/{galleryId}/{videoIndex}`) + `NavHost` manual di `MainActivity` | Tambah 1 route `bookmarks` + 1 `composable` |
| `PlaylistScreen` sudah punya `VideoRow` (thumbnail 64dp, judul, durasi) dan key `testTag("playlist_video_<id>")` | Kandidat dipakai ulang untuk baris bookmark (saat ini `private` — perlu diekstrak ke `ui/common`) |
| `StateViews` (`LoadingState`, `ErrorState`, `EmptyState`) dipakai konsisten di Gallery & Playlist | BookmarkScreen mengikuti pola `when (uiState)` yang sama |
| Katalog dimuat dari repo (`ContentRepository`, ada file cache offline + flag `isFromCache`) | Bookmark cukup menyimpan **referensi**, konten video di-resolve dari katalog saat ditampilkan |
| `material-icons-extended` sudah jadi dependency | Ikon `Bookmark` / `BookmarkBorder` tersedia, tidak perlu ambil ikon baru |

## 2. Keputusan desain v1

### 2.1 Yang disimpan: referensi video, bukan salinan video

Simpan pasangan `(galleryId, videoId)` + waktu disimpan (`addedAtMillis`):

- `videoId` adalah ID YouTube yang sudah disanitasi (`Video.id` di `ContentRepository.sanitized()`), stabil dan unik **di dalam satu gallery**.
- Key komposit `(galleryId, videoId)` dipakai (bukan `videoId` saja) karena katalog berpotensi memuat video YouTube yang sama di beberapa gallery — bookmark di gallery A dan gallery B adalah dua bookmark berbeda.
- Judul/thumbnail/durasi **tidak** disimpan: selalu diambil dari katalog terbaru, jadi perubahan judul di `data.json`/GitHub Raw langsung tercermin, dan tidak ada data basi.

Konsekuensi: video yang referensi Favorit-nya sudah tidak ada lagi di katalog menjadi *orphan* — pada v1 orphan disembunyikan tetapi tetap disimpan (§4 dan §8.5).

### 2.2 Storage: `BookmarkStore` meniru `WatchedVideoStore`

File baru `data/repository/BookmarkStore.kt` (sebelah `WatchedVideoStore.kt`):

```kotlin
data class BookmarkedVideo(
    val galleryId: String,
    val videoId: String,
    val addedAtMillis: Long,
)

interface BookmarkStore {
    val bookmarks: StateFlow<List<BookmarkedVideo>>  // urutan: terbaru disimpan di depan
    fun isBookmarked(galleryId: String, videoId: String): Boolean
    fun toggle(video: BookmarkedVideo)                 // tambah jika belum ada, hapus jika sudah ada
}
```

- Impl `SharedPreferencesBookmarkStore`: satu key di file preferences baru `bookmarked_videos`, isinya list ter-encode JSON (`kotlinx.serialization` sudah dipakai proyek, mis. di `ContentCache`). String-set SharedPreferences tidak dipakai karena tidak bisa menyimpan urutan/timestamp.
- Parse gagal / data korup → fallback ke list kosong (`runCatching`, sama seperti pola `write()` di `WatchedVideoStore`), tidak boleh crash.
- State di dalam store berupa `MutableStateFlow` yang di-init dari preferences; semua write memperbarui flow + `apply()`. Ini yang membuat ikon di Playlist/Player/Halaman Bookmark sinkron secara reaktif.
- Toggle tidak pernah membuat duplikat: cek key komposit dulu sebelum menambah.

### 2.3 State di UI: taruh di `GalleryViewModel` (bukan ViewModel baru)

Alasan: `GalleryViewModel` sudah shared instance di `MainActivity` dan sudah memegang `lastWatched` dengan pola factory yang sama (`watchedVideoStore: WatchedVideoStore? = null`). Menambah `bookmarkStore` mengikuti jalur yang persis sama:

- `GalleryViewModel.bookmarks: StateFlow<List<BookmarkedVideo>>` (diteruskan dari store).
- `fun toggleBookmark(galleryId: String, videoId: String)` dan helper `fun isBookmarked(...)`.
- Constructor parameter baru dibuat **nullable default `null`** seperti `watchedVideoStore`, supaya test lama & preview tidak pecah.
- Wiring: `AppContainer` buat `bookmarkStore`, `rememberGalleryViewModel()` di `ViewModelProviders.kt` meneruskannya ke factory.

Alternatif yang ditolak untuk v1: `BookmarkViewModel` terpisah — menambah plumbing baru dan harus di-share manual ke Playlist/Player, padahal masalah yang sama sudah terpecahkan oleh shared `GalleryViewModel`.

### 2.4 Di mana pengguna menandai video sebagai Favorit

Di v1, toggle bookmark/Favorit bekerja langsung tanpa dialog konfirmasi:

1. **Playlist (`VideoRow`)** — titik utama: ikon bookmark di trailing `ListItem`. Klik ikon hanya toggle (tidak memicu klik baris/putar). Ikon terisi (`Filled.Bookmark`) jika sudah dibookmark, outline (`Outlined.BookmarkBorder`) jika belum.
2. **Halaman Favorit** — ikon yang sama di setiap baris berfungsi untuk **menghapus** dari daftar.
3. **Player (wajib di v1)** — tombol toggle di `PlayerTitleOverlay` (`PlayerScreen.kt`) untuk video yang sedang diputar. Klik tombol tidak boleh menembus ke handler gestur tap-to-pause pada viewport.

Catatan scope: Favorit berlaku **per video**, bukan per gallery. Akses ke halaman Favorit disediakan oleh bottom navigation; tidak perlu tombol bookmark di `GalleryScreen`.

### 2.5 Navigasi & pintu masuk ke halaman Favorit

Route baru di `NavRoutes`: `const val BOOKMARKS = "bookmarks"` (tanpa argumen).

Pintu masuk v1: **bottom `NavigationBar` dengan tab Galeri | Favorit**. Bar hanya tampil pada halaman utama Galeri dan Favorit; bar tersembunyi di Playlist dan Player. Memilih tab membuka halaman utama tab tersebut dan membersihkan halaman detail dari stack, bukan mempertahankan stack terpisah per tab.

Back dari Player: Favorit → Player → Favorit, Playlist → Player → Playlist, dan Galeri → Player → **Playlist galeri tersebut** → Galeri bila Player dibuka langsung dari Galeri. Pengecualian direct Galeri ini disengaja: daftar video galeri adalah halaman perantara yang wajar, dan perilaku ini sudah menjadi kontrak aplikasi sebelum fitur Favorit. Navigasi tidak boleh membuat route Playlist baru untuk Player yang berasal dari Favorit.

**Pemilihan kartu galeri dan resume (revisi 12 Desember 2026).** Kartu galeri selalu memutar video resume galeri itu: video terakhir yang ditonton di galeri tersebut, atau video pertama bila belum ada. Daftar video dibuka lewat aksi eksplisit **“Daftar video”** pada kartu. Jadi satu ketukan pada kartu selalu memberi hasil yang sama. Posisi resume disimpan **per galeri** (`WatchedVideoStore.readAllByGallery()`), bukan satu video global; `lastWatched` global tetap dipakai untuk mengurutkan halaman utama. `openedGalleryIds` tidak lagi menentukan tujuan navigasi.

### 2.6 Halaman Bookmark (`ui/bookmark/BookmarkScreen.kt`, package baru)

Mengikuti pola `PlaylistScreen` persis (karena sumber datanya sama-sama `GalleryUiState` dari shared `GalleryViewModel`):

```
Scaffold(TopAppBar(title = "Favorit"))
  when (uiState) {
    Loading  -> LoadingState
    Error    -> ErrorState(message, onRetry = viewModel::load)
    Empty    -> EmptyState(empty_galleries)            // katalog kosong
    Success  -> resolve bookmarks terhadap galleries:
                  - belum ada bookmark      -> EmptyState(empty_bookmarks)
                  - semua bookmark orphan   -> EmptyState(bookmark_unavailable); orphan tetap tersimpan
                  - ada yang bisa diputar   -> LazyColumn(VideoRow bookmark)
  }
```

Detail resolve:

- Untuk setiap `BookmarkedVideo`, cari gallery (`id == galleryId`) lalu video (`id == videoId`) di `state.galleries`.
- Klik baris membuka Player pada video yang dipilih, dengan antrean playback berisi semua Favorit valid menurut urutan daftar (terbaru disimpan dulu). Posisi video yang dipilih menjadi posisi awal antrean; auto-next mengikuti Favorit valid berikutnya, bukan video berikutnya di gallery asal. Antrean mempertahankan pasangan gallery/video untuk tiap item agar Player tetap mengetahui sumber metadata setiap video.
- Identitas gallery dan index video di dalam gallery tetap dipakai untuk menemukan serta memuat video yang dipilih; jangan keliru memakai index gallery sebagai posisi antrean Favorit. Navigasi juga harus membawa konteks sumber/antrean Favorit ke Player.
- Jika sudah mencapai Favorit valid terakhir, playback berhenti dan tidak mengulang antrean atau berpindah diam-diam ke gallery lain. Antrean disusun saat Player dibuka; perilaku auto-next dari Playlist dan Galeri tetap mengikuti urutan sumber masing-masing.
- Urutan tampil: **terbaru disimpan dulu** (`addedAtMillis` descending, sesuai urutan flow dari store).
- Baris menampilkan judul video + nama gallery sebagai konteks (supporting text: `"<galleryTitle> • <durasi>"`), thumbnail dari `video.thumbnailUrl`, ikon bookmark terisi di trailing untuk menghapus.
- Baris memakai komponen `VideoRow` yang sama dengan Playlist (diekstrak ke `ui/common/VideoRow.kt`, lihat §3), dengan `testTag("bookmark_video_<videoId>")`.
- Offline banner: `OfflineBanner` di GalleryScreen saat ini `private`. Untuk v1 banner tidak wajib di halaman Bookmark (daftar tetap berfungsi dari cache); bila diinginkan, pindahkan ke `ui/common` sekalian.

### 2.7 String resources (Bahasa Indonesia, konsisten dengan `strings.xml` sekarang)

Tambahan baru di `app/src/main/res/values/strings.xml`:

- `bookmarks_title` — "Favorit"
- `empty_bookmarks` — "Belum ada video Favorit. Ketuk ikon bookmark pada video untuk menyimpannya."
- `bookmark_unavailable` — "Video Favorit tidak lagi tersedia."
- `add_bookmark` / `remove_bookmark` — content description ikon ("Tambahkan ke Favorit" / "Hapus dari Favorit")
- Label tab navigasi: "Galeri" dan "Favorit"; `open_bookmarks` hanya diperlukan bila ada ikon pintu masuk lain.
- Judul gallery pada baris bookmark memakai format string baru bila perlu: `bookmark_gallery` = "%1$s • %2$s"

### 2.8 Judul dan Back Player

- Judul halaman daftar adalah **“Favorit”**. Saat video dibuka, judul di Player adalah judul video yang sedang diputar, **bukan** “Video Favorit”.
- Tombol Back dari Player: dari Favorit ke halaman Favorit, dari Playlist ke Playlist, dan dari Galeri ke daftar video (Playlist) galeri tersebut; Back berikutnya baru ke halaman utama Galeri.
- Auto-next dari Favorit tetap menggunakan antrean Favorit yang dijelaskan di §2.6; tujuan Back dan sumber antrean adalah dua konteks berbeda yang keduanya harus dipertahankan.

## 3. Daftar file: dibuat / diubah

### File baru

| File | Isi |
|---|---|
| `app/src/main/java/.../data/repository/BookmarkStore.kt` | `BookmarkedVideo`, interface `BookmarkStore`, `SharedPreferencesBookmarkStore` (JSON encode/decode, `StateFlow`) |
| `app/src/main/java/.../ui/bookmark/BookmarkScreen.kt` | `BookmarkScreen` + resolve & daftar bookmark |
| `app/src/main/java/.../ui/common/VideoRow.kt` | Ekstrak `VideoRow` + `formatDuration` dari `PlaylistScreen.kt` (saat ini `private`), ditambah parameter opsional `isBookmarked: Boolean?` + `onToggleBookmark: (() -> Unit)?` dan `supportingText` — Playlist dan Bookmark dapat row yang sama |
| `app/src/test/java/.../data/repository/BookmarkStoreTest.kt` | Encode/decode round-trip, korup → kosong, dedup |
| `app/src/androidTest/java/.../ui/bookmark/BookmarkScreenTest.kt` | State Loading/Error/Empty/ada-isi/orphan; klik baris dan hapus via ikon tanpa menghapus orphan dari store |
| `app/src/androidTest/java/.../ui/navigation/MainNavigationTest.kt` | Visibilitas bottom navigation, reset tab ke root, antrean auto-next Favorit, dan Back Player berdasarkan halaman asal |

### File yang diubah

| File | Perubahan |
|---|---|
| `AppContainer.kt` | Buat `val bookmarkStore = SharedPreferencesBookmarkStore(appContext)` |
| `ui/common/ViewModelProviders.kt` | Teruskan `bookmarkStore` ke `GalleryViewModel.factory(...)` |
| `viewmodel/GalleryViewModel.kt` | Tambah `bookmarks` flow, `toggleBookmark()`, `isBookmarked()`, parameter factory nullable (pola sama dengan `watchedVideoStore`) |
| `ui/navigation/NavRoutes.kt` | Tambah `BOOKMARKS = "bookmarks"` |
| `MainActivity.kt` | Tambah `composable(NavRoutes.BOOKMARKS)` dan bottom `NavigationBar` Galeri/Favorit; bar hanya tampil pada route root. Navigasi tab me-reset ke root; Player menerima sumber/antrean playback dan kembali ke route asal tanpa membuat Playlist sintetis. |
| `ui/gallery/GalleryScreen.kt` | Tidak menambah pintu masuk khusus; tab Favorit tersedia melalui bottom navigation. |
| `ui/playlist/PlaylistScreen.kt` | Pakai `VideoRow` bersama; teruskan state bookmark + callback toggle dari `GalleryViewModel` (`collectAsStateWithLifecycle`) |
| `ui/player/PlayerScreen.kt` | Tambah tombol toggle wajib v1 di `PlayerTitleOverlay`, state dari `galleryViewModel.bookmarks`, dan dukungan antrean per-video lintas gallery untuk auto-next Favorit; pastikan klik tidak memicu gestur pause. |
| `viewmodel/PlayerViewModel.kt` | Terima antrean playback sesuai sumber; auto-next Favorit berpindah ke item berikutnya dan berhenti di akhir, sementara Playlist/Galeri tetap mengikuti urutan masing-masing. |
| `res/values/strings.xml` | String baru §2.7 |

Tidak ada dependency baru, tidak ada perubahan `build.gradle.kts`, tidak ada migrasi skema konten.

## 4. Edge cases yang harus tertangani

1. **Orphan** — video bookmark sudah dihapus/dipindah di katalog: di-resolve saat tampil dan disembunyikan tanpa crash; referensinya **tetap disimpan** dan tidak dihapus permanen di v1. Jangan melakukan pruning otomatis, termasuk setelah load sukses non-cache, karena repo belum menyediakan sinyal bahwa katalog terbukti lengkap.
2. **Data preferences korup / format lama** — decode gagal → list kosong, aplikasi tetap jalan (pola `runCatching` yang sama dengan `WatchedVideoStore.write`).
3. **Klik ikon vs klik baris** — `IconButton` di dalam `ListItem` yang `clickable`: klik ikon tidak boleh ikut memutar video.
4. **Index player** — identifikasi video dari `(galleryId, videoId)` dan posisi di gallery asal; untuk auto-next, gunakan posisi terpisah di antrean Favorit. Jangan salah memakai index satu konteks untuk konteks lainnya (§2.6).
5. **Urutan berubah karena katalog berubah** — tidak masalah: bookmark di-resolve by ID setiap kali tampil, bukan menyimpan index.
6. **Offline** — bookmark hidup lokal (SharedPreferences), daftar tetap tampil dari file cache katalog (`isFromCache`); tidak ada panggilan jaringan khusus untuk halaman ini.
7. **Toggle saat di Player** — tombol tidak boleh menembus ke gestur tap-to-pause di viewport.
8. **Bottom navigation** — tampil hanya di halaman utama Galeri/Favorit, tersembunyi di Playlist/Player; memilih tab membuka akar tab dan tidak melanjutkan stack halaman detail sebelumnya.
9. **Back dari Player** — Favorit → Player → Favorit, Playlist → Player → Playlist, dan Galeri → Player → Playlist galeri tersebut → Galeri bila dibuka langsung dari Galeri. Jangan membuat route Playlist untuk Player yang berasal dari Favorit.
10. **Antrean Player dari Favorit** — auto-next mengikuti Favorit valid berikutnya dalam urutan terbaru disimpan dulu, termasuk bila item berasal dari gallery berbeda; setelah item valid terakhir, berhenti tanpa wrap atau fallback ke gallery asal. Auto-next dari Playlist/Galeri tidak berubah.

## 5. Rencana pengujian

Mengikuti pola test yang sudah ada (`GalleryViewModelTest` dengan `FakeContentRepository`/`FakeWatchedVideoStore`, instrumented test per layar):

- **Unit — `GalleryViewModel`** (tambah di `GalleryViewModelTest.kt` atau file `BookmarkViewModelTest.kt` baru dengan `FakeBookmarkStore` in-memory):
  - toggle video baru → muncul di `bookmarks`, `isBookmarked() == true`, tersimpan ke store
  - toggle video yang sama → terhapus dari flow & store
  - toggle dua video berbeda → keduanya ada, tanpa duplikat key komposit
  - urutan: bookmark terbaru berada di depan
- **Unit — `BookmarkStore`**: encode→decode identik (termasuk urutan & timestamp), string korup → kosong.
- **Unit — resolve**: bookmark yang gallery/video-nya tidak ada di katalog difilter keluar; bookmark valid mempertahankan identitas dan posisi gallery yang benar, terpisah dari posisinya di antrean playback.
- **Unit — antrean playback**: resolve Favorit menghasilkan urutan valid sesuai `addedAtMillis` descending; memulai dari item pilihan lalu auto-next ke item Favorit valid setelahnya, melintasi gallery bila perlu, dan berhenti di ujung tanpa wrap/fallback. Pastikan perilaku antrean Playlist/Galeri yang sudah ada tidak berubah.
- **Orphan tidak destruktif**: bookmark orphan tidak ditampilkan (termasuk bila semua bookmark orphan sehingga empty state unavailable muncul), tetapi tetap ada di `BookmarkStore`; pastikan tidak ada pruning pada katalog cache, load gagal, maupun load sukses yang kelengkapannya belum terbukti.
- **Instrumented — `BookmarkScreenTest`** (meniru `PlaylistScreenStateTest`/`GalleryLastWatchedTest`): loading, error (+retry), katalog kosong, Favorit kosong (empty state), daftar terisi, orphan tersembunyi tetapi tetap di store, klik baris membuka player yang benar, klik ikon menghapus baris dari layar. Fixture gallery/video memakai `TestFixtures.kt` yang sudah ada.
- **Instrumented — navigasi dan Player**: bottom bar tampil hanya di root Galeri/Favorit dan tersembunyi di Playlist/Player; tiap tab membuka root-nya. Verifikasi Back Favorit → Player → Favorit, Playlist → Player → Playlist, dan Player langsung dari Galeri → Playlist galeri tersebut → Galeri (baik panah top bar maupun Back sistem); judul Player adalah judul video, bukan “Video Favorit”; jangan membuat route Playlist untuk Player dari Favorit. Verifikasi auto-next sesuai antrean Favorit dan tidak mengubah antrean Playlist/Galeri.
- **Verifikasi akhir**: `./gradlew testDebugUnitTest` dan `./gradlew assembleDebug`; instrumented test bila ada emulator/device (`connectedDebugAndroidTest`).

## 6. Tahapan eksekusi v1

1. `BookmarkStore` + `SharedPreferencesBookmarkStore` + unit test encode/decode.
2. `GalleryViewModel`: flow + toggle + factory, wiring `AppContainer` & `ViewModelProviders`, unit test toggle.
3. Ekstrak `VideoRow`/`formatDuration` ke `ui/common`, pakai di Playlist + trailing Favorit; teruskan state dari ViewModel dan tambahkan toggle di Player; dukung antrean auto-next Favorit lintas gallery serta berhenti di akhir tanpa mengubah antrean Playlist/Galeri; pastikan klik ikon tidak memicu pemutaran/pause yang tidak diinginkan.
4. `NavRoutes.BOOKMARKS` + `composable` dan bottom `NavigationBar` di `MainActivity`; tab me-reset ke root, Player menerima sumber/antrean yang benar dan Back kembali ke asal, serta bar tersembunyi di Playlist/Player; perbarui `strings.xml`.
5. `BookmarkScreen` (semua state: loading/error/empty-Favorit/orphan/isi) + `BookmarkScreenTest`.
6. Verifikasi: unit test + `assembleDebug` (+ instrumented test bila device tersedia).

## 7. Di luar scope v1

Sinkronisasi antar-perangkat/akun, pencarian & filter di halaman Favorit, sort selain "terbaru disimpan", bookmark per-gallery, kontrol eksplisit **“Putar semua”** dari halaman Favorit, snackbar undo, badge jumlah di ikon, ekspor/impor daftar. Auto-next setelah pengguna memilih video Favorit termasuk v1 dan bukan kontrol “Putar semua”.

## 8. Keputusan final

> Pilihan final sudah ditandai di bawah. Istilah UI adalah **Favorit**; istilah internal seperti `BookmarkStore` dan `NavRoutes.BOOKMARKS` tetap boleh digunakan.
>
> Rincian perilaku orphan dan navigasi menjadi kriteria v1 di §2, §4, dan §5.

### 8.1 Istilah UI (judul halaman & label aksi)

Mempengaruhi string `bookmarks_title`, `add_bookmark`, `remove_bookmark`, dan (bila diinginkan) nama route `NavRoutes.BOOKMARKS`.

- [ ] **Bookmark** — judul & label pakai "Bookmark" *(tidak dipilih; istilah UI final adalah Favorit)*
- [ ] **Disukai**
- [x] **Favorit**
- [ ] Lainnya: ______

**Keputusan final:** Gunakan istilah **Favorit** untuk judul dan label UI.

### 8.2 Pintu masuk ke halaman Bookmark

- [ ] **Opsi A — Ikon di TopAppBar Galeri** *(tidak dipilih untuk v1)*
- [x] **Opsi B — Bottom `NavigationBar` Galeri \| Favorit** *(bar hanya di root tab; tersembunyi di Playlist/Player; memilih tab membuka root)*
- [ ] Lainnya: ______

**Keputusan final:** Bottom navigation Galeri/Favorit; hanya tampil di root dan pilihan tab membuka root tab.

### 8.3 Toggle bookmark di Player

Mempengaruhi apakah `PlayerScreen.kt` / `PlayerTitleOverlay` ikut diubah di v1 (tombol harus tidak menembus gestur tap-to-pause di viewport, lihat §4 poin 7).

- [ ] **Tidak di v1** — toggle hanya dari Playlist, hapus dari halaman Favorit *(tidak dipilih)*
- [x] **Ya, ikut v1** — tambah tombol toggle di `PlayerTitleOverlay` atas video yang sedang diputar
- [ ] Lainnya: ______

**Keputusan final:** Ya, toggle bookmark/Favorit tersedia di Player pada v1.

### 8.4 Urutan daftar di halaman Bookmark

- [x] **Terbaru disimpan dulu** — `addedAtMillis` descending *(dipilih untuk v1)*
- [ ] **Mengikuti urutan katalog** — urut berdasarkan posisi gallery/video di `data.json`
- [ ] Lainnya: ______

**Keputusan final:** Urutkan Favorit terbaru disimpan lebih dahulu (`addedAtMillis` descending).

### 8.5 Video bookmark yang sudah tidak ada di katalog (orphan)

Video bisa terhapus/berubah di `data.json` sementara referensinya masih tersimpan di `BookmarkStore`.

- [x] **Sembunyikan diam-diam** — tidak ditampilkan, **tidak** dihapus permanen dari storage *(dipilih untuk v1: katalog yang berhasil dimuat belum tentu terbukti lengkap, termasuk saat `isFromCache == false`)*
- [ ] **Tampilkan baris "tidak tersedia"** — non-klik, pakai string `bookmark_unavailable`
- [ ] **Hapus permanen dari storage** — saat katalog sukses termuat dan video tidak ditemukan
- [ ] Lainnya: ______

**Keputusan final:** Orphan disembunyikan tanpa dihapus dari storage di v1; tidak ada pruning otomatis karena belum tersedia sinyal katalog lengkap.

### 8.6 Snackbar undo saat menghapus dari halaman Favorit

- [x] **Tidak di v1** — toggle ikon sudah bisa mengembalikan Favorit *(rekomendasi)*
- [ ] **Ya, di v1** — tampilkan snackbar "Favorit dihapus" dengan aksi Undo (perlu state pending-delete di `BookmarkScreen`/`GalleryViewModel`)
- [ ] Lainnya: ______

**Keputusan final:** Tidak ada snackbar undo di v1.

### 8.7 Antrean playback, judul, dan Back Player

Saat pengguna memilih video dari Favorit, Player melanjutkan otomatis ke Favorit valid berikutnya berdasarkan urutan terbaru disimpan dulu. Jika mencapai akhir antrean, playback berhenti; tidak wrap dan tidak berpindah ke video lain di gallery asal. Player dari Playlist/Galeri mempertahankan perilaku next dari sumbernya.

**Keputusan final:** Auto-next dari Favorit mengikuti daftar Favorit; halaman berjudul **“Favorit”**, judul Player menampilkan judul video yang sedang diputar. Back dari Favorit kembali ke Favorit; Back dari direct Galeri mendarat di daftar video galeri tersebut.

### Ringkasan keputusan final

| # | Keputusan | Pilihan (`[x]` di atas) |
|---|---|---|
| 1 | Istilah UI | Favorit |
| 2 | Pintu masuk | Bottom navigation Galeri/Favorit; hanya root, tab membuka root |
| 3 | Toggle di Player | Ya, v1 |
| 4 | Urutan daftar | Terbaru disimpan dulu |
| 5 | Orphan (video tidak ada di katalog) | Sembunyikan tanpa menghapus dari storage |
| 6 | Snackbar undo | Tidak di v1 |
| 7 | Antrean, judul, dan Back Player | Auto-next mengikuti Favorit; judul Player adalah judul video; Back dari Favorit ke Favorit, dari direct Galeri ke daftar video galeri tersebut |

