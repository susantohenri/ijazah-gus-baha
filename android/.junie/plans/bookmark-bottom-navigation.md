---
sessionId: session-261210-211734-6oxk
---

# Requirements

### Goal
Tambahkan halaman **Favorit** yang menampilkan video tersimpan dan bisa dibuka kembali.

### Scope
- Bottom `NavigationBar` dengan dua tujuan tingkat atas: **Galeri** dan **Favorit**.
- Label yang terlihat pengguna diseragamkan menjadi **Favorit**: tab, judul layar, empty state, serta content description aksi tambah/hapus/buka.
- Navigation bar hanya tampil pada layar Galeri dan Favorit; disembunyikan pada Playlist dan Player.
- Pilihan pintu masuk **2.5: Opsi B** sudah ditetapkan. Keputusan lain yang belum dipilih tetap terbuka dan tidak dianggap disetujui oleh perubahan ini.
- Nama internal seperti `NavRoutes.BOOKMARKS`, `BookmarkStore`, dan `bookmarks_title` boleh tetap mengikuti konvensi teknis yang ada; nilai teks UI yang ditampilkan harus menggunakan istilah **Favorit**.

# Technical Design

### Current Implementation
`MainActivity.kt` saat ini menempatkan `NavHost` langsung di dalam `Surface` dan membagikan `GalleryViewModel` ke layar. `NavRoutes.kt` memiliki rute `GALLERY`, `PLAYLIST`, dan `PLAYER`. `GalleryScreen.kt` dan `PlaylistScreen.kt` masing-masing mengelola `Scaffold` serta app bar sendiri; `PlayerScreen.kt` menampilkan player tanpa app bar.

### Keputusan yang dipilih
Gunakan opsi **B — bottom `NavigationBar` Galeri | Favorit** sebagai bagian shell navigasi di `MainActivity.kt`. Status item terpilih mengikuti destination aktif; bar hanya dirender pada rute tingkat atas Galeri dan Favorit. Playlist dan Player tetap menjadi rute detail, mempertahankan navigasi kembali, dan tidak menampilkan bar. Seluruh teks UI memakai istilah **Favorit**, sementara identifier internal boleh tetap memakai `Bookmark`/`BOOKMARKS`.

### Perubahan teknis
- Tambahkan `NavRoutes.BOOKMARKS` dan destination halaman Favorit pada `NavHost`.
- Bungkus `NavHost` dengan `Scaffold` tingkat aplikasi yang memiliki bottom bar; teruskan padding Scaffold ke konten navigasi agar tidak tertutup bar.
- Tentukan visibilitas dan pilihan tab dari destination aktif (`currentBackStackEntryAsState()`), lalu arahkan item tab ke rute top-level Galeri atau Favorit.
- Hilangkan kebutuhan tombol masuk Favorit dari `GalleryScreen`; `GalleryScreen` tetap memiliki pencarian dan app bar miliknya. `PlaylistScreen` dan `PlayerScreen` tidak berubah menjadi tab.
- Perbarui nilai string di `strings.xml` agar judul, empty state, dan content description secara konsisten menyebut Favorit.
- Integrasikan destination Favorit dengan shared `GalleryViewModel`, dan pertahankan alur buka video tersimpan menuju rute Player dengan gallery asal serta index video yang benar.

### Architecture
```mermaid
graph TD
  Shell[MainActivity Scaffold] --> Host[NavHost]
  Shell --> Tabs[Bottom Navigation]
  Tabs --> Gallery[Galeri route]
  Tabs --> Favorites[Favorit route]
  Host --> Gallery
  Host --> Favorites
  Host --> Playlist[Playlist detail]
  Host --> Player[Player detail]
  Favorites --> Player
```

### Validasi
Pastikan label yang tampil konsisten memakai Favorit, tab terpilih mengikuti destination, perpindahan Galeri/Favorit berfungsi, bar tidak tampil pada Playlist/Player, padding tidak menutupi konten, dan back dari layar detail kembali ke layar sebelumnya.

# Delivery Steps

###   Step 1: Bangun penyimpanan dan state favorit
Video yang ditandai tersimpan lokal dan terekspos secara reaktif melalui shared `GalleryViewModel`.

- Tambahkan `BookmarkStore` dan implementasi SharedPreferences sesuai pola `WatchedVideoStore`, memakai referensi `(galleryId, videoId)` dan urutan waktu simpan.
- Wire store melalui `AppContainer.kt` dan `ui/common/ViewModelProviders.kt` ke `GalleryViewModel.kt`.
- Tambahkan unit test untuk serialisasi, data korup, deduplikasi, toggle, dan urutan favorit.

###   Step 2: Tambahkan daftar Favorit dan aksi video
Pengguna dapat melihat video Favorit, menghapus penandaan, dan membuka video yang tepat di Player.

- Ekstrak/pakai ulang `VideoRow` dari `PlaylistScreen.kt` untuk daftar Favorit, termasuk thumbnail, judul, konteks gallery/durasi, dan aksi toggle.
- Tambahkan `BookmarkScreen.kt` untuk memetakan referensi bookmark ke katalog dan menangani state loading, error, kosong, orphan, serta daftar valid.
- Tambahkan destination dan nilai string UI Favorit di `NavRoutes.kt` serta `strings.xml`; navigasi dari item daftar harus memakai index video di gallery asal.
- Tambahkan atau sesuaikan test layar untuk state daftar, aksi hapus, dan navigasi ke video yang benar.

###   Step 3: Pasang shell bottom navigation Galeri | Favorit
Galeri dan Favorit tersedia sebagai dua tab tingkat atas, sedangkan Playlist dan Player tetap menjadi detail tanpa bottom bar.

- Ubah `MainActivity.kt` untuk menambahkan `Scaffold` tingkat aplikasi yang menaungi `NavHost` dan `NavigationBar`.
- Tentukan tab aktif serta visibilitas bar dari destination aktif; tampilkan bar hanya pada rute `GALLERY` dan `BOOKMARKS`.
- Atur padding/insets pada `NavHost` dan perilaku perpindahan antar-tab agar tidak mengganggu navigasi balik Playlist/Player.
- Validasi istilah Favorit di seluruh label UI, status tab, visibilitas pada layar detail, dan jalankan unit test serta `assembleDebug`.