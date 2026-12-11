# Plan: Halaman Pengaturan — Tema

> Status: **Siap dieksekusi — implementasi belum dimulai.**
> Scope v1: halaman Pengaturan hanya menyediakan pilihan tema **Auto**, **Terang**, dan **Gelap**.

---

## 1. Tujuan

Pengguna dapat memilih tampilan aplikasi yang mengikuti sistem operasi atau memaksakan tema terang/gelap. Pilihan tersimpan secara lokal dan diterapkan ke seluruh aplikasi.

## 2. Keputusan desain v1

### 2.1 Pilihan tema

Gunakan tiga pilihan tunggal, bukan switch dua-keadaan:

| Pilihan UI | Perilaku |
|---|---|
| **Auto** | Mengikuti mode terang/gelap sistem operasi. Ini adalah pilihan default saat instalasi atau bila nilai tersimpan tidak valid. |
| **Terang** | Selalu memakai color scheme terang aplikasi, terlepas dari pengaturan sistem. |
| **Gelap** | Selalu memakai color scheme gelap aplikasi, terlepas dari pengaturan sistem. |

Perubahan diterapkan langsung saat pengguna memilih opsi; tidak ada tombol Simpan. Saat Auto aktif, perubahan mode sistem harus tercermin tanpa pengguna membuka ulang Pengaturan.

### 2.2 Pintu masuk dan navigasi

- Buka Pengaturan melalui ikon roda gigi di `TopAppBar` halaman Galeri dan Favorit, konsisten pada kedua halaman.
- Pengaturan adalah layar pendukung, bukan tab ketiga. Bottom navigation Galeri/Favorit tetap mengikuti aturan di `BOOKMARK_PLAN.md` dan tidak tampil di Pengaturan.
- Tombol Back dari Pengaturan kembali ke halaman yang membukanya. Gunakan back stack navigasi yang ada, tanpa membuat root atau route sumber baru.
- Kolom pencarian Galeri harus tetap berfungsi dan menyesuaikan lebar ketika ikon Pengaturan ditampilkan.

### 2.3 Penyimpanan dan penerapan

- Simpan satu nilai enum, misalnya `ThemeMode.SYSTEM`, `LIGHT`, atau `DARK`, di SharedPreferences lokal. Default/missing value adalah `SYSTEM`.
- Nilai yang tidak dikenal atau gagal dibaca diperlakukan sebagai `SYSTEM`; kegagalan menyimpan preferensi tidak boleh membuat aplikasi crash.
- Ikuti pola dependency manual `AppContainer` dan SharedPreferences yang sudah dipakai proyek; tidak perlu backend, akun, atau dependency baru.
- State pilihan tersedia sebagai `StateFlow` agar pilihan di layar Pengaturan dan tema aplikasi tetap sinkron.
- Terapkan pilihan di root Compose: `SYSTEM` menggunakan `isSystemInDarkTheme()`, sedangkan `LIGHT` dan `DARK` memaksa color scheme yang sesuai. Pertahankan palet Material 3 yang sudah ada.

## 3. Perkiraan file yang dibuat/diubah

### File baru

| File | Tanggung jawab |
|---|---|
| `app/src/main/java/.../data/repository/ThemePreferenceStore.kt` | `ThemeMode`, interface penyimpanan, dan implementasi SharedPreferences dengan state reaktif serta fallback Auto. |
| `app/src/main/java/.../ui/settings/SettingsScreen.kt` | Layar Pengaturan berisi judul dan tiga pilihan tema dengan penanda pilihan aktif. Menerima state dan callback, tanpa mengelola persistence sendiri. |
| `app/src/test/java/.../data/repository/ThemePreferenceStoreTest.kt` | Default, persistensi, pembacaan nilai, dan fallback nilai tidak dikenal. |
| `app/src/androidTest/java/.../ui/settings/SettingsScreenTest.kt` | Render pilihan, pergantian pilihan, dan callback pemilihan tema. |

### File yang diubah

| File | Perubahan |
|---|---|
| `AppContainer.kt` | Menyediakan satu instance `ThemePreferenceStore` berbasis application context. |
| `MainActivity.kt` | Mengamati mode tema di tingkat root, menerapkannya ke `IjazahGusBahaTheme`, menambah route Pengaturan, dan mengembalikan Back ke halaman pembuka. |
| `ui/theme/Theme.kt` | Menerima mode tema eksplisit dan memetakan Auto/Terang/Gelap ke color scheme. |
| `ui/gallery/GalleryScreen.kt` | Menampilkan aksi ikon Pengaturan di `TopAppBar` dan menyediakan callback navigasi. |
| `ui/bookmark/BookmarkScreen.kt` | Menampilkan aksi Pengaturan di `TopAppBar` yang sama, bila halaman Favorit sudah tersedia saat fitur ini dikerjakan. |
| `res/values/strings.xml` | Menambah judul Pengaturan, label Auto/Terang/Gelap, serta content description ikon. |

Tidak perlu menambahkan route ke bottom navigation atau mengubah dependency Gradle.

## 4. Edge cases

1. Preferensi belum pernah dibuat: tema awal Auto, mengikuti sistem.
2. Preferensi tersimpan sebagai nilai yang tidak dikenal: gunakan Auto dan jangan crash.
3. Pengguna mengganti pilihan saat aplikasi berjalan: seluruh layar memakai tema baru segera.
4. Mode sistem berubah saat Auto dipilih: tema aplikasi ikut berubah; mode Terang/Gelap tetap tidak terpengaruh.
5. Aplikasi dibuka ulang: pilihan Terang/Gelap yang tersimpan tetap berlaku.
6. Back dari Pengaturan: kembali ke Galeri atau Favorit yang membuka layar tersebut; bottom navigation tidak muncul di Pengaturan.
7. Ikon Pengaturan berdampingan dengan pencarian: pencarian tetap dapat diketik, dibersihkan, dan digunakan pada lebar layar sempit.

## 5. Rencana pengujian

- **Unit — `ThemePreferenceStore`**: default Auto; tulis lalu baca kembali tiap mode; instance baru membaca pilihan yang tersimpan; nilai rusak/tidak dikenal kembali ke Auto.
- **Unit/UI — pemetaan tema**: Auto memakai keadaan sistem, Terang selalu memilih skema terang, dan Gelap selalu memilih skema gelap.
- **Instrumented — `SettingsScreenTest`**: ketiga pilihan tampil, pilihan aktif ditandai, dan memilih opsi memanggil callback dengan mode yang benar.
- **Instrumented — navigasi**: Settings dapat dibuka dari Galeri dan Favorit, bottom navigation tersembunyi, dan Back kembali ke halaman asal.
- **Verifikasi akhir**: `./gradlew testDebugUnitTest` dan `./gradlew assembleDebug`; jalankan `connectedDebugAndroidTest` bila emulator/device tersedia.

## 6. Tahapan implementasi

1. Tambahkan `ThemeMode` dan `ThemePreferenceStore` SharedPreferences; buat unit test default, round-trip, dan fallback.
2. Wiring store di `AppContainer`; terapkan state tema di root Compose dan perluas `IjazahGusBahaTheme`; uji pemetaan Auto/Terang/Gelap.
3. Buat `SettingsScreen` dengan pilihan tunggal, string resources, dan test UI.
4. Tambahkan route Pengaturan, ikon roda gigi di Galeri/Favorit, serta perilaku Back ke halaman asal; uji navigasi dan pencarian tetap usable.
5. Jalankan unit test, build debug, dan instrumented test bila perangkat tersedia.

## 7. Di luar scope v1

Pengaturan selain tema (bahasa, ukuran teks, kualitas video, notifikasi, privasi), tema khusus per layar, penyesuaian warna pengguna, sinkronisasi preferensi antar-perangkat, serta tab Pengaturan di bottom navigation.