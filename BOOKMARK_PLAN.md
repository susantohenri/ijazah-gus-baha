# Plan: Halaman Bookmark (Video yang Disukai)

> Status: **Draft untuk review — belum dieksekusi.**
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

## 2. Keputusan desain utama (rekomendasi)

### 2.1 Yang disimpan: referensi video, bukan salinan video

Simpan pasangan `(galleryId, videoId)` + waktu disimpan (`addedAtMillis`):

- `videoId` adalah ID YouTube yang sudah disanitasi (`Video.id` di `ContentRepository.sanitized()`), stabil dan unik **di dalam satu gallery**.
- Key komposit `(galleryId, videoId)` dipakai (bukan `videoId` saja) karena katalog berpotensi memuat video YouTube yang sama di beberapa gallery — bookmark di gallery A dan gallery B adalah dua bookmark berbeda.
- Judul/thumbnail/durasi **tidak** disimpan: selalu diambil dari katalog terbaru, jadi perubahan judul di `data.json`/GitHub Raw langsung tercermin, dan tidak ada data basi.

Konsekuensi: video yang bookmark-nya sudah tidak ada lagi di katalog menjadi *orphan* — cara menanganinya adalah keputusan terbuka #5 di bawah.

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

### 2.4 Di mana pengguna menandai video ("disukai")

Entry point v1 yang direkomendasikan — toggle langsung, tanpa dialog konfirmasi:

1. **Playlist (`VideoRow`)** — titik utama: ikon bookmark di trailing `ListItem`. Klik ikon hanya toggle (tidak memicu klik baris/putar). Ikon terisi (`Filled.Bookmark`) jika sudah dibookmark, outline (`Outlined.BookmarkBorder`) jika belum.
2. **Halaman Bookmark** — ikon yang sama di setiap baris berfungsi untuk **menghapus** dari daftar.
3. **Player** — *opsional, keputusan terbuka #3*: `PlayerTitleOverlay` di `PlayerScreen.kt` (judul + posisi video di bawah) adalah tempat alami, tapi overlay ini menumpang di atas viewport yang menangani gestur tap/swipe, jadi klik tombol harus dipastikan tidak menembus ke handler pause.

Catatan scope: bookmark berlaku **per video**, bukan per gallery. GalleryScreen tidak berubah kecuali untuk tombol masuk ke halaman Bookmark.

### 2.5 Navigasi & pintu masuk ke halaman Bookmark — keputusan terbuka #2

Route baru di `NavRoutes`: `const val BOOKMARKS = "bookmarks"` (tanpa argumen). Dua opsi pintu masuk:

| Opsi | Cara | Plus | Minus |
|---|---|---|---|
| **A. Ikon di TopAppBar Galeri** (rekomendasi untuk diff terkecil) | `IconButton` bookmark di slot `actions` `GalleryScreen`; `TopAppBar` title saat ini adalah search field, jadi field pencarian menyusut 48dp | Diff kecil, tanpa perubahan struktur di `MainActivity` selain 1 `composable`; back behavior standar (`popBackStack`) | Search field jadi lebih sempit; ikon mudah terlewat |
| **B. Bottom `NavigationBar`** | Bar di level `MainActivity`/`Scaffold` dengan 2 tab: Galeri \| Bookmark; hanya tampil di route top-level, state terpilih dari `currentBackStackEntryAsState()` | Paling jelas & skalabel (nanti bisa tambah tab) | Perubahan lebih besar: restruktur `Scaffold`, aturan tampil/sembunyi bar di Playlist/Player, perilaku back-stack antar-tab |

Rekomendasi: **A untuk v1**, migrasi ke B bila nanti ada tab lain.

### 2.6 Halaman Bookmark (`ui/bookmark/BookmarkScreen.kt`, package baru)

Mengikuti pola `PlaylistScreen` persis (karena sumber datanya sama-sama `GalleryUiState` dari shared `GalleryViewModel`):

```
Scaffold(TopAppBar(title = "Bookmark", navigationIcon = back))
  when (uiState) {
    Loading  -> LoadingState
    Error    -> ErrorState(message, onRetry = viewModel::load)
    Empty    -> EmptyState(empty_galleries)            // katalog kosong
    Success  -> resolve bookmarks terhadap galleries:
                  - belum ada bookmark      -> EmptyState(empty_bookmarks)
                  - semua orphan            -> EmptyState(bookmark_unavailable)   // lihat keputusan #5
                  - ada yang bisa diputar   -> LazyColumn(VideoRow bookmark)
  }
```

Detail resolve:

- Untuk setiap `BookmarkedVideo`, cari gallery (`id == galleryId`) lalu video (`id == videoId`) di `state.galleries`.
- Klik baris menavigasi ke **`NavRoutes.player(galleryId, indexDiDalamGallery)`** — perhatikan: index yang dipakai adalah posisi video **di dalam gallery asalnya**, bukan posisi di daftar bookmark. (Salah di sini = video yang salah yang terputar.)
- Urutan tampil: **terbaru disimpan dulu** (`addedAtMillis` descending, sesuai urutan flow dari store) — keputusan terbuka #4.
- Baris menampilkan judul video + nama gallery sebagai konteks (supporting text: `"<galleryTitle> • <durasi>"`), thumbnail dari `video.thumbnailUrl`, ikon bookmark terisi di trailing untuk menghapus.
- Baris memakai komponen `VideoRow` yang sama dengan Playlist (diekstrak ke `ui/common/VideoRow.kt`, lihat §3), dengan `testTag("bookmark_video_<videoId>")`.
- Offline banner: `OfflineBanner` di GalleryScreen saat ini `private`. Untuk v1 banner tidak wajib di halaman Bookmark (daftar tetap berfungsi dari cache); bila diinginkan, pindahkan ke `ui/common` sekalian.

### 2.7 String resources (Bahasa Indonesia, konsisten dengan `strings.xml` sekarang)

Tambahan baru di `app/src/main/res/values/strings.xml`:

- `bookmarks_title` — judul halaman (teks final tergantung keputusan #1: "Bookmark" / "Disukai" / "Favorit")
- `empty_bookmarks` — "Belum ada video yang disukai. Ketuk ikon bookmark pada video untuk menyimpannya."
- `bookmark_unavailable` — "Video yang disukai tidak lagi tersedia."
- `add_bookmark` / `remove_bookmark` — content description ikon ("Simpan ke bookmark" / "Hapus dari bookmark")
- `open_bookmarks` — content description ikon pintu masuk di Galeri
- Judul gallery pada baris bookmark memakai format string baru bila perlu: `bookmark_gallery` = "%1$s • %2$s"

## 3. Daftar file: dibuat / diubah

### File baru

| File | Isi |
|---|---|
| `app/src/main/java/.../data/repository/BookmarkStore.kt` | `BookmarkedVideo`, interface `BookmarkStore`, `SharedPreferencesBookmarkStore` (JSON encode/decode, `StateFlow`) |
| `app/src/main/java/.../ui/bookmark/BookmarkScreen.kt` | `BookmarkScreen` + resolve & daftar bookmark |
| `app/src/main/java/.../ui/common/VideoRow.kt` | Ekstrak `VideoRow` + `formatDuration` dari `PlaylistScreen.kt` (saat ini `private`), ditambah parameter opsional `isBookmarked: Boolean?` + `onToggleBookmark: (() -> Unit)?` dan `supportingText` — Playlist dan Bookmark dapat row yang sama |
| `app/src/test/java/.../data/repository/BookmarkStoreTest.kt` | Encode/decode round-trip, korup → kosong, dedup |
| `app/src/androidTest/java/.../ui/bookmark/BookmarkScreenTest.kt` | State Loading/Error/Empty/ada-isi, klik baris, hapus via ikon |

### File yang diubah

| File | Perubahan |
|---|---|
| `AppContainer.kt` | Buat `val bookmarkStore = SharedPreferencesBookmarkStore(appContext)` |
| `ui/common/ViewModelProviders.kt` | Teruskan `bookmarkStore` ke `GalleryViewModel.factory(...)` |
| `viewmodel/GalleryViewModel.kt` | Tambah `bookmarks` flow, `toggleBookmark()`, `isBookmarked()`, parameter factory nullable (pola sama dengan `watchedVideoStore`) |
| `ui/navigation/NavRoutes.kt` | Tambah `BOOKMARKS = "bookmarks"` |
| `MainActivity.kt` | Tambah `composable(NavRoutes.BOOKMARKS)` → `BookmarkScreen(onBack, onVideoClick = navigate player, viewModel = galleryViewModel)` |
| `ui/gallery/GalleryScreen.kt` | Opsi A: `IconButton` bookmark di `TopAppBar.actions` → callback baru `onOpenBookmarks: () -> Unit` |
| `ui/playlist/PlaylistScreen.kt` | Pakai `VideoRow` bersama; teruskan state bookmark + callback toggle dari `GalleryViewModel` (`collectAsStateWithLifecycle`) |
| `ui/player/PlayerScreen.kt` | *(Opsional, keputusan #3)* tombol toggle di `PlayerTitleOverlay`, state dari `galleryViewModel.bookmarks` |
| `res/values/strings.xml` | String baru §2.7 |

Tidak ada dependency baru, tidak ada perubahan `build.gradle.kts`, tidak ada migrasi skema konten.

## 4. Edge cases yang harus tertangani

1. **Orphan** — video bookmark sudah dihapus/dipindah di katalog: di-resolve saat tampil, tidak crash. Perilaku tampilan = keputusan #5. Rekomendasi: **sembunyikan dari daftar, jangan hapus permanen dari storage di v1** — pruning otomatis berisiko menghapus bookmark secara tidak sengaja saat katalog yang termuat adalah cache lama yang belum lengkap.
2. **Data preferences korup / format lama** — decode gagal → list kosong, aplikasi tetap jalan (pola `runCatching` yang sama dengan `WatchedVideoStore.write`).
3. **Klik ikon vs klik baris** — `IconButton` di dalam `ListItem` yang `clickable`: klik ikon tidak boleh ikut memutar video.
4. **Index player** — klik dari bookmark memakai index di dalam gallery asal (§2.6), bukan index daftar bookmark.
5. **Urutan berubah karena katalog berubah** — tidak masalah: bookmark di-resolve by ID setiap kali tampil, bukan menyimpan index.
6. **Offline** — bookmark hidup lokal (SharedPreferences), daftar tetap tampil dari file cache katalog (`isFromCache`); tidak ada panggilan jaringan khusus untuk halaman ini.
7. **Toggle saat di Player (jika dibuat)** — tombol tidak boleh menembus ke gestur tap-to-pause di viewport.

## 5. Rencana pengujian

Mengikuti pola test yang sudah ada (`GalleryViewModelTest` dengan `FakeContentRepository`/`FakeWatchedVideoStore`, instrumented test per layar):

- **Unit — `GalleryViewModel`** (tambah di `GalleryViewModelTest.kt` atau file `BookmarkViewModelTest.kt` baru dengan `FakeBookmarkStore` in-memory):
  - toggle video baru → muncul di `bookmarks`, `isBookmarked() == true`, tersimpan ke store
  - toggle video yang sama → terhapus dari flow & store
  - toggle dua video berbeda → keduanya ada, tanpa duplikat key komposit
  - urutan: bookmark terbaru berada di depan
- **Unit — `BookmarkStore`**: encode→decode identik (termasuk urutan & timestamp), string korup → kosong.
- **Unit — resolve**: bookmark yang gallery/video-nya tidak ada di katalog difilter keluar, bookmark valid tetap tampil dengan index player yang benar.
- **Instrumented — `BookmarkScreenTest`** (meniru `PlaylistScreenStateTest`/`GalleryLastWatchedTest`): loading, error (+retry), katalog kosong, bookmark kosong (empty state), daftar terisi, klik baris membuka player yang benar, klik ikon menghapus baris dari layar. Fixture gallery/video memakai `TestFixtures.kt` yang sudah ada.
- **Verifikasi akhir**: `./gradlew testDebugUnitTest` dan `./gradlew assembleDebug`; instrumented test bila ada emulator/device (`connectedDebugAndroidTest`).

## 6. Tahapan eksekusi (setelah plan disetujui)

1. `BookmarkStore` + `SharedPreferencesBookmarkStore` + unit test encode/decode.
2. `GalleryViewModel`: flow + toggle + factory, wiring `AppContainer` & `ViewModelProviders`, unit test toggle.
3. Ekstrak `VideoRow`/`formatDuration` ke `ui/common`, pakai di Playlist + trailing bookmark; `PlaylistScreen` teruskan state dari ViewModel; pastikan test Playlist lama tetap hijau (testTag tidak berubah).
4. `NavRoutes.BOOKMARKS` + `composable` di `MainActivity` + pintu masuk dari GalleryScreen (Opsi A) + `strings.xml`.
5. `BookmarkScreen` (semua state: loading/error/empty-bookmark/orphan/isi) + `BookmarkScreenTest`.
6. Verifikasi: unit test + `assembleDebug` (+ instrumented test bila device tersedia).
7. *(Fase 2, opsional)* Toggle bookmark di Player; pindah ke bottom `NavigationBar` bila tab bertambah.

## 7. Di luar scope v1

Sinkronisasi antar-perangkat/akun, pencarian & filter di halaman Bookmark, sort selain "terbaru disimpan", bookmark per-gallery, "putar semua" dari halaman Bookmark, snackbar undo, badge jumlah di ikon, ekspor/impor daftar.

## 8. Keputusan yang perlu kamu tentukan sebelum eksekusi

> **Cara mengisi:** tandai satu opsi per keputusan dengan `[x]`, atau isi pilihanmu sendiri di baris "Lainnya" / ruang "Keputusan final". Jangan hapus rekomendasi — kolom itu jadi catatan kenapa opsi tersebut dipilih. Semua keputusan masih **belum dipilih**; plan tidak dieksekusi sampai kamu menandai / menyetujui bagian ini.
>
> Setelah semua terisi, tulis keputusan finalmu di keterangan commit / pesan berikutnya (atau sekadar bilang "sesuai rekomendasi").

### 8.1 Istilah UI (judul halaman & label aksi)

Mempengaruhi string `bookmarks_title`, `add_bookmark`, `remove_bookmark`, dan (bila diinginkan) nama route `NavRoutes.BOOKMARKS`.

- [ ] **Bookmark** — judul & label pakai "Bookmark" *(rekomendasi: istilah yang kamu pakai di request; konsisten di semua string)*
- [ ] **Disukai**
- [x] **Favorit**
- [ ] Lainnya: ______

**Keputusan final:** *(kosong — diisi setelah review)*

### 8.2 Pintu masuk ke halaman Bookmark

- [ ] **Opsi A — Ikon di TopAppBar Galeri** *(rekomendasi v1: diff terkecil, cukup tambah `IconButton` bookmark di `actions`; field pencarian menyusut 48dp, migrasi ke B nanti bila perlu)*
- [x] **Opsi B — Bottom `NavigationBar` Galeri \| Bookmark** *(lebih jelas & skalabel, tapi restruktur `Scaffold` di `MainActivity` dan aturan tampil/sembunyi bar di Playlist/Player)*
- [ ] Lainnya: ______

**Keputusan final:** *(kosong — diisi setelah review)*

### 8.3 Toggle bookmark di Player

Mempengaruhi apakah `PlayerScreen.kt` / `PlayerTitleOverlay` ikut diubah di v1 (tombol harus tidak menembus gestur tap-to-pause di viewport, lihat §4 poin 7).

- [ ] **Tidak di v1** — toggle hanya dari Playlist, hapus dari halaman Bookmark *(rekomendasi)*
- [x] **Ya, ikut v1** — tambah tombol toggle di `PlayerTitleOverlay` atas video yang sedang diputar
- [ ] Lainnya: ______

**Keputusan final:** *(kosong — diisi setelah review)*

### 8.4 Urutan daftar di halaman Bookmark

- [x] **Terbaru disimpan dulu** — `addedAtMillis` descending *(rekomendasi)*
- [ ] **Mengikuti urutan katalog** — urut berdasarkan posisi gallery/video di `data.json`
- [ ] Lainnya: ______

**Keputusan final:** *(kosong — diisi setelah review)*

### 8.5 Video bookmark yang sudah tidak ada di katalog (orphan)

Video bisa terhapus/berubah di `data.json` sementara referensinya masih tersimpan di `BookmarkStore`.

- [ ] **Sembunyikan diam-diam** — tidak ditampilkan, **tidak** dihapus permanen dari storage *(rekomendasi v1: pruning otomatis berisiko menghapus bookmark saat katalog yang termuat adalah cache lama yang belum lengkap)*
- [ ] **Tampilkan baris "tidak tersedia"** — non-klik, pakai string `bookmark_unavailable`
- [x] **Hapus permanen dari storage** — saat katalog sukses termuat dan video tidak ditemukan
- [ ] Lainnya: ______

**Keputusan final:** *(kosong — diisi setelah review)*

### 8.6 Snackbar undo saat menghapus dari halaman Bookmark

- [x] **Tidak di v1** — toggle ikon sudah bisa mengembalikan bookmark *(rekomendasi)*
- [ ] **Ya, di v1** — tampilkan snackbar "Bookmark dihapus" dengan aksi Undo (perlu state pending-delete di `BookmarkScreen`/`GalleryViewModel`)
- [ ] Lainnya: ______

**Keputusan final:** *(kosong — diisi setelah review)*

### Ringkasan keputusan final (diisi setelah 8.1–8.6 ditandai)

| # | Keputusan | Pilihan (`[x]` di atas) |
|---|---|---|
| 1 | Istilah UI | |
| 2 | Pintu masuk | |
| 3 | Toggle di Player | |
| 4 | Urutan daftar | |
| 5 | Orphan (video tidak ada di katalog) | |
| 6 | Snackbar undo | |

