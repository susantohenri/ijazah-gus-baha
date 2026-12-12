# Plan: Share Video — Deep Link ke Video di Aplikasi

> Status: **Siap dieksekusi — implementasi belum dimulai.**
> Prinsip utama: yang dibagikan adalah **video di dalam aplikasi**, bukan URL YouTube.
> Setiap tautan share wajib mengarah ke video yang sama di aplikasi. YouTube hanya menjadi fallback di landing page untuk penerima yang tidak bisa/tidak mau install.

**Inti rencana:** tombol share → share sheet native → smart link HTTPS → landing page → deep link `ijazahgusbaha://video/{videoId}` → video yang sama diputar di aplikasi. Penerima yang belum punya aplikasi diarahkan ke Play Store dengan UTM; setelah install, v1.1 membuka video tersebut lewat deferred deep link. **Deep link wajib di v1**; App Links hanya peningkatan agar smart link HTTPS langsung membuka aplikasi tanpa landing page.

---

## 1. Ringkasan & tujuan

### 1.1 Masalah

Saat ini belum ada tombol bagikan di aplikasi. Jika pengguna membagikan URL YouTube secara manual:

- Penerima menonton di YouTube dan tidak pernah tahu ada aplikasi Ijazah Gus Baha.
- Tidak ada jalur dari konten yang dibagikan menuju install.
- Pengalaman berbagi bergantung pada pengguna menyalin URL sendiri.

Jika hanya membagikan link Play Store:

- Penerima kehilangan konteks video yang dimaksud.
- Pengirim harus menjelaskan video mana yang harus dicari setelah install.
- Konversi install dan retensi penerima sama-sama lemah.

### 1.2 Goal

Membuat satu alur share yang:

1. **Satu ketukan** dari pemutar video ke share sheet Android.
2. **Membuka video yang sama di aplikasi** saat penerima memiliki aplikasi.
3. **Mengarahkan ke Play Store** saat penerima belum memiliki aplikasi, dengan atribusi install yang bisa diukur.
4. **Tidak pernah berakhir di halaman kosong**: jika video hilang, konten gagal dimuat, atau tautan rusak, aplikasi menampilkan pesan dan fallback yang jelas.

Alur singkat:

```text
[Pemutar] --tap share--> [Share sheet] --> smart link HTTPS
                                              |
                         +--------------------+--------------------+
                         |                                         |
                  app terpasang                             app belum terpasang
                         |                                         |
                  deep link ke video                        landing page / Play Store
                         |                                         |
                  [Video di app]                            install + UTM
                                                                   |
                                                         (v1.1) deferred deep link
                                                                   |
                                                            [Video di app]
```

### 1.3 Metrik keberhasilan

Angka target di bawah adalah hipotesis; isi baseline dari Play Console sebelum rilis.

| Metrik | Sumber | Target awal |
|---|---|---|
| Install teratribusi share (`utm_source=share`) | Play Console / acquisition report | ≥ 30 install dalam 30 hari pertama |
| Kenaikan total install | Play Console | +10% dibanding rata-rata 4 minggu sebelumnya |
| Deep link berhasil membuka video | QA matrix + log debug | ≥ 99% pada perangkat yang diuji |
| Crash / ANR | Play Console | Tidak naik; crash-free ≥ 99,5% |
| Share gagal (tidak ada target share) | QA + test | < 0,5%; selalu ada fallback salin tautan |

Metrik leading yang bisa ditambahkan nanti setelah ada analytics:

- Share tap rate per 1.000 pemutaran video.
- Landing page → Play Store click-through rate.
- Install → video share dibuka (deferred deep link success).

### 1.4 Prinsip UX

- **Native share sheet**, bukan dialog kustom. Satu ketukan, langsung muncul.
- **Satu tautan utama** di pesan share. Jangan membebani pengguna dengan beberapa link.
- **App-first**: tautan utama membuka video di aplikasi. YouTube bukan tautan utama.
- **Jujur**: jika aplikasi belum terpasang, arahkan ke Play Store dengan label yang jelas.
- **Selalu ada fallback**: salin tautan, buka galeri, atau tonton di YouTube dari landing page.
- **Tanpa izin baru** dan tanpa mengunduh/menyimpan file video.

---

## 2. Keputusan produk

### 2.1 Yang dibagikan

Pesan share berisi:

1. Judul video.
2. Satu **smart link HTTPS** milik aplikasi.
3. Tidak ada URL YouTube di pesan utama.

Contoh pesan:

```text
Tonton "Gus Baha kalau rezeki sudah diatur kenapa harus kerja?" di Ijazah Gus Baha:
https://susantohenri.github.io/ijazah-gus-baha/share/?v=25O9SeZcbJg&g=rezeki-kerja-kehidupan
```

Catatan: "video di aplikasi" berarti video yang diputar di pemutar aplikasi (YouTube IFrame), bukan file video milik aplikasi. Deep link membawa video ID yang sama ke pemutar aplikasi, sehingga pengalaman menonton tetap berada di dalam aplikasi.

Kenapa bukan `youtube.com/watch?v=...`:

- URL YouTube tidak membuka aplikasi dan tidak menghasilkan install.
- Smart link bisa membuka aplikasi, atau mengarahkan ke Play Store bila belum terpasang.
- Smart link bisa diberi UTM untuk mengukur install.

Kenapa bukan langsung `ijazahgusbaha://...` di pesan:

- Banyak aplikasi chat tidak mengenali custom scheme sebagai tautan yang bisa diklik.
- HTTPS selalu bisa diklik, punya preview, dan aman untuk penerima di platform lain.
- Custom scheme tetap dipakai **di dalam** landing page dan oleh aplikasi.

### 2.2 Titik masuk share

**V1: tombol share di pemutar video.**

- Letakkan ikon `Share` di `PlayerTitleOverlay`, di samping tombol bookmark.
- Selalu terlihat saat overlay judul tampil; ukuran sentuh minimal 48dp.
- Konten deskripsi: `Bagikan video`.
- Saat video masih loading dan `currentVideo` belum ada, tombol tidak ditampilkan.
- Saat terjadi error pemutaran tetapi video masih diketahui, tombol tetap bisa dipakai.

**Kenapa belum di setiap baris playlist:**

- Baris video sudah memiliki tombol bookmark. Menambah ikon kedua membuat area trailing sempit di layar 360dp.
- Long-press tidak cukup ditemukan (discoverability rendah).
- Ukur dulu share rate dari pemutar. Jika rendah, tambahkan aksi share di baris playlist pada fase berikutnya dengan overflow menu, bukan ikon tambahan.

### 2.3 Alur pengirim

1. Pengguna menonton video.
2. Pengguna mengetuk ikon share.
3. Aplikasi langsung membuka `Intent.createChooser` dengan `ACTION_SEND`, `type = text/plain`.
4. Pesan sudah terisi judul dan smart link; pengguna tidak perlu mengetik atau menyalin apa pun.
5. Pengguna memilih aplikasi tujuan.
6. Jika tidak ada aplikasi yang bisa menerima share:
   - tautan disalin ke clipboard,
   - snackbar singkat: `Tautan disalin`,
   - aplikasi tidak crash.
7. Jika pengguna menutup share sheet tanpa memilih:
   - tidak ada error, tidak ada snackbar,
   - tidak ada perubahan state pemutar.

Tidak perlu snackbar "berhasil dibagikan" setelah share sheet ditutup. Share sheet itu sendiri sudah menjadi umpan balik.

### 2.4 Alur penerima

| Kondisi penerima | Perilaku |
|---|---|
| Aplikasi terpasang, App Links aktif | Ketuk smart link → aplikasi langsung terbuka di video yang sama, tanpa landing page. |
| Aplikasi terpasang, App Links belum aktif | Ketuk smart link → landing page → otomatis mencoba `intent://` / tombol `Buka di aplikasi` → video di aplikasi. |
| Aplikasi belum terpasang | Landing page / `intent://` fallback → Play Store dengan UTM → install → aplikasi dibuka. V1.1: langsung menuju video yang dibagikan lewat deferred deep link. |
| iOS / desktop | Landing page menampilkan bahwa aplikasi tersedia untuk Android, dengan tombol Play Store dan fallback tonton di YouTube. |
| Video sudah dihapus dari katalog | Aplikasi membuka galeri dan menampilkan pesan `Video yang dibagikan tidak ditemukan.` |
| Konten gagal dimuat / offline tanpa cache | Aplikasi menampilkan error dengan tombol coba lagi; tautan tidak boleh membuat layar kosong atau crash. |

---

## 3. Deep link contract (wajib)

**Deep link adalah bagian wajib v1, bukan opsional.** Yang opsional hanyalah App Links: tanpa App Links, deep link tetap bekerja melalui landing page + `intent://`; dengan App Links, smart link HTTPS bisa langsung membuka aplikasi tanpa landing page.

### 3.1 Format tautan

**Smart link yang dibagikan:**

```text
https://susantohenri.github.io/ijazah-gus-baha/share/?v={videoId}&g={galleryId}
```

- `v`: ID video YouTube 11 karakter. Wajib.
- `g`: ID galeri. Opsional, hanya petunjuk untuk memilih galeri jika video yang sama muncul di lebih dari satu galeri.
- Tautan ini **bukan** tautan YouTube. Ini adalah pintu masuk ke deep link aplikasi: landing page meneruskan ke `ijazahgusbaha://video/...`, atau langsung membuka aplikasi jika App Links aktif.

**Custom scheme di dalam aplikasi / landing page:**

```text
ijazahgusbaha://video/{videoId}?g={galleryId}
```

Contoh:

```text
ijazahgusbaha://video/25O9SeZcbJg?g=rezeki-kerja-kehidupan
```

### 3.2 Intent filter

Tambahkan `<queries>` agar aplikasi bisa memeriksa apakah ada target share `text/plain` di Android 11+, lalu intent filter di `MainActivity`:

```xml
<queries>
    <intent>
        <action android:name="android.intent.action.SEND" />
        <data android:mimeType="text/plain" />
    </intent>
</queries>

<activity
    android:name=".MainActivity"
    android:exported="true"
    android:launchMode="singleTask"
    ...>

    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent-filter>

    <intent-filter>
        <action android:name="android.intent.action.VIEW" />
        <category android:name="android.intent.category.DEFAULT" />
        <category android:name="android.intent.category.BROWSABLE" />
        <data
            android:scheme="ijazahgusbaha"
            android:host="video" />
    </intent-filter>
</activity>
```

`launchMode="singleTask"` dipilih agar aplikasi tidak membuka instance `MainActivity` baru saat sudah berjalan; deep link masuk melalui `onNewIntent`.

### 3.3 Parsing dan resolusi

Buat `DeepLinkParser`:

```kotlin
data class VideoDeepLink(
    val videoId: String,
    val galleryId: String? = null,
)

object DeepLinkParser {
    fun parse(uri: Uri?): VideoDeepLink? {
        if (uri?.scheme != "ijazahgusbaha" || uri.host != "video") return null

        val videoId = uri.pathSegments.firstOrNull()
            ?.takeIf(YouTubeUrlParser::isValidId)
            ?: return null

        val galleryId = uri.getQueryParameter("g")
            ?.takeIf { it.isNotBlank() }

        return VideoDeepLink(videoId = videoId, galleryId = galleryId)
    }
}
```

Aturan resolusi ke katalog:

1. Jika `galleryId` ada dan galeri tersebut memuat `videoId`, pakai galeri itu.
2. Jika tidak, cari galeri pertama yang memuat `videoId`.
3. Jika tidak ditemukan, tampilkan pesan dan buka galeri.
4. Jangan pernah membuka URL eksternal dari parameter deep link.

### 3.4 Alur di `MainActivity`

- Simpan pending link di `MutableStateFlow<VideoDeepLink?>`.
- Saat `onCreate`, baca `intent.data`.
- Saat `onNewIntent`, panggil `super.onNewIntent(intent)`, lalu `setIntent(intent)`, lalu perbarui pending link.
- Teruskan pending link ke `AppNavigation`.
- Setelah `GalleryUiState.Success`, resolve dan navigasi:

```kotlin
navController.navigate(
    NavRoutes.player(target.galleryId, target.videoIndex),
) {
    popUpTo(NavRoutes.GALLERY) { inclusive = false }
    launchSingleTop = true
}
```

- Setelah ditangani, kosongkan pending link agar tidak navigasi berulang saat recomposition.
- Jika `GalleryUiState.Empty` atau video tidak ditemukan:
  - kosongkan pending link,
  - buka galeri,
  - tampilkan snackbar `Video yang dibagikan tidak ditemukan.`
- Jika `GalleryUiState.Error`:
  - pertahankan pending link,
  - tampilkan error dengan tombol coba lagi,
  - setelah retry berhasil, navigasi ke video.
- Back dari pemutar yang dibuka lewat deep link kembali ke galeri, bukan keluar aplikasi.

### 3.5 App Links (upgrade direkomendasikan)

Custom scheme + landing page cukup untuk v1, tetapi ada satu ketukan tambahan pada browser yang memblokir `intent://`.

Jika tersedia domain yang dikendalikan (custom domain atau root GitHub Pages):

- Gunakan tautan `https://video.domain/v/{videoId}`.
- Tambahkan `android:autoVerify="true"` pada intent filter HTTPS.
- Host `assetlinks.json` di `https://video.domain/.well-known/assetlinks.json` berisi SHA-256 fingerprint signing certificate.
- Hasilnya: smart link langsung membuka aplikasi tanpa landing page.

App Links tidak dijadikan blocker v1 karena:

- Domain belum tersedia di proyek ini.
- Verifikasi App Links membutuhkan file di root domain, bukan di subpath GitHub Pages.
- Custom scheme + `intent://` sudah memenuhi kebutuhan deep link dan tetap memiliki fallback Play Store.

---

## 4. Landing page & alur install

### 4.1 Lokasi

Landing page statis di repo:

```text
share/
├── index.html
├── share.js
├── styles.css
├── icon.png
└── og-image.png
```

Aktifkan GitHub Pages untuk branch utama, sehingga URL menjadi:

```text
https://susantohenri.github.io/ijazah-gus-baha/share/
```

### 4.2 Isi halaman

- Nama aplikasi dan branding sederhana.
- Thumbnail video dari `https://i.ytimg.com/vi/{videoId}/hqdefault.jpg` (hanya jika `videoId` valid).
- Tombol utama: **Buka di aplikasi**.
- Tombol sekunder: **Install aplikasi** (Play Store + UTM).
- Link kecil: **Tonton di YouTube** sebagai fallback.
- Teks bantuan: `Belum punya aplikasi? Kamu akan diarahkan ke Play Store.`

Halaman harus:

- Mobile-first, terbaca di layar 360dp.
- Ringan (< 20KB tanpa gambar) dan tidak membutuhkan framework.
- Tidak memakai cookie, tracker, atau data pribadi.
- JavaScript hanya dipakai untuk membaca query `v`/`g` dan menyusun tautan. Sediakan fallback statis ke Play Store jika JavaScript gagal; jangan biarkan halaman kosong.

### 4.3 Membuka aplikasi dari landing page

Gunakan `intent://` agar Chrome dapat membuka aplikasi dan otomatis fallback ke Play Store jika aplikasi belum terpasang:

```text
intent://video/{videoId}?g={galleryId}#Intent;scheme=ijazahgusbaha;package=com.henrisusanto.creativeislandhub;S.browser_fallback_url={playStoreUrlTerenkode};end
```

Catatan:

- `S.browser_fallback_url` adalah fitur Chrome/Android browser. Browser lain mungkin mengabaikannya; karena itu tombol **Install aplikasi** tetap ditampilkan.
- Jangan melakukan redirect otomatis tanpa render halaman. Tampilkan halaman dan tombol terlebih dahulu; auto-attempt boleh dilakukan setelah halaman tampil, tetapi CTA manual harus selalu tersedia.
- Gunakan `encodeURIComponent` untuk `videoId`, `galleryId`, dan `playStoreUrl` saat membangun `intent://`; jangan menyusun URL dengan konkatenasi mentah.
- Jika `videoId` tidak valid, jangan membuat `intent://`; tampilkan pesan dan arahkan ke galeri/Play Store.

### 4.4 Play Store + atribusi UTM

Semua tautan install menggunakan:

```text
https://play.google.com/store/apps/details?id=com.henrisusanto.creativeislandhub&referrer=utm_source%3Dshare%26utm_medium%3Dvideo%26utm_campaign%3Dshare_video%26utm_content%3D{videoId}%26utm_term%3D{galleryId}
```

Konvensi:

| Parameter | Nilai | Fungsi |
|---|---|---|
| `utm_source` | `share` | Semua install dari fitur share. |
| `utm_medium` | `video` | Berasal dari share video. |
| `utm_campaign` | `share_video` | Nama kampanye tetap. |
| `utm_content` | video ID | Video yang dibagikan; dipakai juga untuk deferred deep link. |
| `utm_term` | gallery ID | Opsional, membantu analisis konten. |

Hilangkan `utm_term` jika `g` kosong. Verifikasi di Play Console saat internal testing: pastikan install dari tautan di atas muncul dengan atribusi UTM yang benar.

### 4.5 Open Graph

V1 memakai metadata generik:

```html
<meta property="og:title" content="Tonton video di Ijazah Gus Baha">
<meta property="og:description" content="Kajian pilihan Gus Baha, langsung di aplikasi.">
<meta property="og:image" content="https://susantohenri.github.io/ijazah-gus-baha/share/og-image.png">
```

Preview chat tidak akan menampilkan judul video spesifik, tetapi judul sudah ada di teks pesan. Pembuatan halaman per video untuk preview kaya (OG title/image spesifik) masuk fase berikutnya.

---

## 5. Deferred deep link setelah install

Ini melengkapi janji "video di aplikasi": penerima yang belum punya aplikasi tetap bisa langsung menuju video yang dibagikan setelah install.

### 5.1 Alur

1. Penerima membuka smart link.
2. Belum punya aplikasi → diarahkan ke Play Store dengan `referrer` berisi `utm_content={videoId}`.
3. Pengguna install dan membuka aplikasi.
4. Aplikasi membaca Play Install Referrer sekali pada first launch.
5. Jika ada `utm_content` yang valid, aplikasi membuka video tersebut setelah katalog berhasil dimuat.
6. Jika referrer tidak ada, gagal dibaca, atau video tidak ditemukan, aplikasi tetap membuka galeri tanpa error.

### 5.2 Implementasi

- Tambahkan dependency:

```kotlin
implementation("com.android.installreferrer:installreferrer:2.2")
```

- Buat `InstallReferrerReader` dengan interface agar bisa di-fake di test.
- Baca referrer secara asynchronous dengan timeout ±5 detik; jangan menahan splash screen.
- Parse `utm_content` sebagai video ID dan `utm_term` sebagai gallery ID.
- Simpan flag `install_referrer_checked` di SharedPreferences agar tidak diproses berulang.
- Abaikan referrer yang `installTime`-nya lebih tua dari 7 hari untuk menghindari deep link tak terduga pada pengguna lama yang baru update.
- Jika pembacaan gagal karena Play Store tidak tersedia (misalnya APK sideload), lewati tanpa crash.

### 5.3 Kenapa tidak memakai Firebase Dynamic Links

- Firebase Dynamic Links sudah tidak menjadi pilihan jangka panjang.
- Menambah SDK pihak ketiga hanya untuk deferred deep link memperbesar scope dan permukaan privasi.
- Play Install Referrer adalah API resmi, ringan, dan hanya membaca data install dari Play Store.

---

## 6. UX copy

Tambahkan string berikut di `res/values/strings.xml`:

| Key | Nilai |
|---|---|
| `share_video` | `Bagikan video` |
| `share_chooser_title` | `Bagikan video` |
| `share_message` | `Tonton "%1$s" di Ijazah Gus Baha:\n%2$s` |
| `share_link_copied` | `Tautan disalin` |
| `share_failed` | `Tidak dapat membagikan video. Tautan disalin.` |
| `deep_link_video_not_found` | `Video yang dibagikan tidak ditemukan.` |
| `deep_link_open_failed` | `Tidak dapat membuka video. Menampilkan galeri.` |

Catatan:

- Gunakan tanda kutip biasa di resource; jangan memakai karakter yang memerlukan escaping tambahan tanpa alasan.
- Jangan menambahkan URL YouTube ke `share_message`.
- Jika `BuildConfig.SHARE_BASE_URL` kosong/tidak valid, fallback ke Play Store URL ber-UTM agar install tetap terukur. URL YouTube hanya boleh muncul di landing page sebagai fallback penerima, bukan di pesan share aplikasi.

### 6.1 Detail tombol di pemutar

- Ikon: `Icons.Outlined.Share`.
- Warna: putih, konsisten dengan ikon bookmark.
- Posisi: setelah tombol bookmark di baris judul.
- Ukuran sentuh: 48dp.
- Konten deskripsi: `Bagikan video`.
- Test tag: `player_share`.
- Saat fullscreen YouTube: overlay tidak terlihat, sehingga share tidak tersedia sampai pengguna keluar fullscreen. Ini diterima untuk v1.

---

## 7. Scope

### 7.1 In scope v1

- Tombol share di pemutar video.
- Share sheet native dengan pesan berisi judul + smart link.
- Landing page statis di GitHub Pages.
- Custom scheme deep link + intent filter.
- Resolusi deep link ke video yang tepat setelah katalog dimuat.
- Fallback clipboard jika tidak ada aplikasi share.
- Fallback galeri + snackbar jika video tidak ditemukan.
- UTM pada tautan Play Store.
- Unit test, instrumented test, dan manual QA matrix.
- Dokumentasi konfigurasi di README.

### 7.2 In scope v1.1 (disarankan, setelah v1 stabil)

- Deferred deep link via Play Install Referrer.
- App Links dengan custom domain dan `assetlinks.json` untuk membuka aplikasi langsung dari smart link.
- Halaman per video dengan OG title/thumbnail spesifik.

### 7.3 Out of scope

- Share playlist atau seluruh galeri.
- Share mulai dari menit/timestamp tertentu.
- Share kartu gambar / screenshot video.
- Integrasi langsung ke WhatsApp, Telegram, atau aplikasi tertentu.
- Referral reward, kode undangan, atau akun pengguna.
- Analytics SDK (Firebase/GA4) untuk mengukur share funnel.
- Download video/audio.
- Aplikasi iOS.
- Backend untuk short link, tracking, atau deferred deep link di luar Play Install Referrer.

---

## 8. Rancangan teknis

### 8.1 File baru

| File | Tanggung jawab |
|---|---|
| `app/src/main/java/.../data/share/ShareLinkBuilder.kt` | Membangun smart link dan Play Store URL. Pure Kotlin + OkHttp `HttpUrl`, mudah di-unit test. |
| `app/src/main/java/.../data/share/DeepLinkParser.kt` | Mem-parse `ijazahgusbaha://video/{id}` dan memvalidasi ID. |
| `app/src/main/java/.../data/share/InstallReferrerReader.kt` | Membaca Play Install Referrer dan mengubah `utm_content` menjadi `VideoDeepLink`. (v1.1) |
| `app/src/main/java/.../ui/share/ShareVideo.kt` | Membuat `ACTION_SEND` intent, membuka chooser, dan fallback clipboard. |
| `app/src/test/java/.../data/share/ShareLinkBuilderTest.kt` | Encoding URL, UTM, validasi video ID. |
| `app/src/androidTest/java/.../data/share/DeepLinkParserTest.kt` | Parsing URI valid/tidak valid, query `g`. |
| `app/src/androidTest/java/.../ui/player/PlayerShareTest.kt` | Tombol share tampil, memanggil callback video yang benar. |
| `app/src/androidTest/java/.../ui/navigation/DeepLinkNavigationTest.kt` | Deep link membuka video, video tidak ditemukan, Back ke galeri. |
| `share/index.html` | Landing page. |
| `share/share.js` | Membaca query, validasi, membangun `intent://`, mengisi tautan Play Store. |
| `share/styles.css` | Tampilan mobile-first. |
| `share/icon.png`, `share/og-image.png` | Aset branding dan preview chat. |

### 8.2 File yang diubah

| File | Perubahan |
|---|---|
| `PlayerScreen.kt` | Tambah parameter `onShareVideo`, ikon share di `PlayerTitleOverlay`, dan snackbar fallback salin tautan. |
| `MainActivity.kt` | Baca `intent.data`, simpan pending deep link, tangani `onNewIntent`, teruskan ke `AppNavigation`. |
| `AppNavigation` di `MainActivity.kt` | Resolve pending deep link setelah `GalleryUiState.Success`, navigasi ke player, snackbar jika gagal, root `SnackbarHost`. |
| `NavRoutes.kt` | Helper route player yang sudah ada dipakai; tambah konstanta scheme/host jika diperlukan. |
| `AndroidManifest.xml` | `<queries>` untuk `ACTION_SEND` `text/plain`, `launchMode="singleTask"`, dan intent filter `VIEW` + `BROWSABLE` untuk `ijazahgusbaha://video`. |
| `res/values/strings.xml` | String share dan deep link. |
| `app/build.gradle.kts` | `BuildConfig.SHARE_BASE_URL`; dependency Install Referrer untuk v1.1. |
| `gradle.properties` | Nilai `SHARE_BASE_URL`. |
| `AppContainer.kt` | Menyediakan `InstallReferrerReader` untuk v1.1. |
| `README.md` | Dokumentasi fitur, konfigurasi, URL, dan cara menguji deep link. |

### 8.3 Kontrak `ShareLinkBuilder`

```kotlin
object ShareLinkBuilder {

    fun shareUrl(
        baseUrl: String,
        videoId: String,
        galleryId: String?,
    ): String? {
        if (baseUrl.isBlank()) return null
        if (!YouTubeUrlParser.isValidId(videoId)) return null

        val base = runCatching { HttpUrl.get(baseUrl) }.getOrNull() ?: return null

        return base.newBuilder()
            .addQueryParameter("v", videoId)
            .apply {
                if (!galleryId.isNullOrBlank()) {
                    addQueryParameter("g", galleryId)
                }
            }
            .build()
            .toString()
    }

    fun playStoreUrl(
        packageName: String,
        videoId: String,
        galleryId: String?,
    ): String {
        val referrer = buildString {
            append("utm_source=share")
            append("&utm_medium=video")
            append("&utm_campaign=share_video")
            append("&utm_content=").append(videoId)
            if (!galleryId.isNullOrBlank()) {
                append("&utm_term=").append(galleryId)
            }
        }

        return HttpUrl.get("https://play.google.com/store/apps/details")
            .newBuilder()
            .addQueryParameter("id", packageName)
            .addQueryParameter("referrer", referrer)
            .build()
            .toString()
    }
}
```

Gunakan `HttpUrl` (OkHttp sudah ada) agar encoding query konsisten dan bisa diuji di JVM.

### 8.4 Kontrak `ShareVideo`

```kotlin
enum class ShareResult {
    OPENED,
    COPIED,
}

fun shareVideo(
    context: Context,
    title: String,
    videoId: String,
    galleryId: String?,
): ShareResult {
    // Utamakan smart link. Play Store hanya fallback bila konfigurasi
    // landing page belum siap; URL YouTube tidak dipakai di pesan share.
    val url = ShareLinkBuilder.shareUrl(
        baseUrl = BuildConfig.SHARE_BASE_URL,
        videoId = videoId,
        galleryId = galleryId,
    ) ?: ShareLinkBuilder.playStoreUrl(
        packageName = BuildConfig.APPLICATION_ID,
        videoId = videoId,
        galleryId = galleryId,
    )

    val text = context.getString(R.string.share_message, title, url)
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
    }

    if (sendIntent.resolveActivity(context.packageManager) == null) {
        copyToClipboard(context, text)
        return ShareResult.COPIED
    }

    return try {
        val chooser = Intent.createChooser(
            sendIntent,
            context.getString(R.string.share_chooser_title),
        )
        if (context.findActivity() == null) {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        ShareResult.OPENED
    } catch (_: ActivityNotFoundException) {
        copyToClipboard(context, text)
        ShareResult.COPIED
    }
}
```

`copyToClipboard` menyalin `text` ke clipboard. UI menampilkan snackbar hanya untuk hasil `COPIED`.

### 8.5 Konfigurasi

`android/gradle.properties`:

```properties
SHARE_BASE_URL=https://susantohenri.github.io/ijazah-gus-baha/share/
```

`app/build.gradle.kts`:

```kotlin
val shareBaseUrl = (findProperty("SHARE_BASE_URL") as String?)
    ?: "https://susantohenri.github.io/ijazah-gus-baha/share/"

buildConfigField("String", "SHARE_BASE_URL", "\"$shareBaseUrl\"")
```

Tidak ada dependency produksi baru untuk v1. Dependency `installreferrer` hanya untuk v1.1.

---

## 9. Edge cases

1. **Video masih loading**: tombol share tidak ditampilkan jika `currentVideo` null.
2. **Error pemutaran**: video masih diketahui; share tetap tersedia. Penerima mungkin juga mengalami error yang sama; landing page menyediakan fallback YouTube.
3. **Tidak ada aplikasi share**: salin tautan ke clipboard, tampilkan snackbar, jangan crash.
4. **Pengguna membatalkan share**: tidak ada aksi lanjutan, tidak ada snackbar.
5. **Judul mengandung emoji/tanda kutip**: gunakan string resource dengan placeholder; jangan menyusun teks dengan konkatenasi manual.
6. **Video ID tidak valid**: jangan membangun smart link; fallback ke Play Store URL ber-UTM. Jangan pernah memakai URL YouTube sebagai tautan share aplikasi.
7. **Gallery ID mengandung karakter khusus**: `HttpUrl` melakukan encoding; jangan menyusun URL dengan string concatenation.
8. **Deep link tanpa `g`**: cari video di semua galeri; pilih galeri pertama yang cocok.
9. **Deep link dengan `g` yang salah**: jangan langsung gagal; cari video di galeri lain.
10. **Video sudah dihapus dari katalog**: buka galeri, tampilkan snackbar, bersihkan pending link.
11. **Katalog masih loading saat deep link masuk**: simpan pending; navigasi setelah `Success`.
12. **Katalog error saat deep link masuk**: tampilkan error dan retry; pertahankan pending sampai retry berhasil atau pengguna keluar.
13. **Offline dengan cache**: jika video ada di cache, buka normal. Jika tidak, tampilkan error/empty yang jelas.
14. **Aplikasi sudah terbuka di layar lain**: `singleTask` + `popUpTo(GALLERY)` mencegah instance ganda dan stack aneh.
15. **Deep link dikirim dua kali**: pending link dibersihkan setelah ditangani; `launchSingleTop` mencegah duplikasi route.
16. **Fullscreen YouTube**: tombol share tidak terlihat; pengguna harus keluar fullscreen. Didokumentasikan sebagai batasan v1.
17. **Landing page dibuka di iOS/desktop**: jangan tampilkan tombol `intent://` yang rusak; tampilkan Play Store/YouTube.
18. **Query string berisi karakter berbahaya**: validasi `v` dengan regex ID, escape semua teks dengan `textContent`, jangan gunakan `innerHTML`.
19. **Play Store belum tersedia / aplikasi belum live**: jangan rilis tombol share dengan CTA install sampai listing aktif. Build internal boleh memakai tautan YouTube untuk uji coba, tetapi build produksi tidak boleh membagikan URL YouTube sebagai tautan utama.
20. **APK sideload / tanpa Play Store**: Install Referrer tidak tersedia; lewati deferred deep link tanpa error.
21. **Pengguna share saat offline**: share sheet tetap bekerja karena hanya menyusun teks dan tautan; tidak perlu menunggu jaringan.
22. **Pemutaran ter-pause saat share sheet terbuka**: share sheet membuka activity lain, sehingga lifecycle pemutar dapat berjalan. Resume mengikuti perilaku yang sudah ada; tidak ada auto-resume khusus di v1.

---

## 10. Rencana pengujian

### 10.1 Unit test

`ShareLinkBuilderTest`:

- Smart link berisi `v` dan `g` yang benar.
- Tanpa `g`, query hanya berisi `v`.
- `galleryId` dengan spasi/karakter khusus ter-encode.
- Video ID tidak valid mengembalikan `null`.
- Play Store URL mengandung `id` package yang benar.
- Nilai `referrer` setelah di-parse ulang berisi `utm_source=share`, `utm_medium=video`, `utm_campaign=share_video`, `utm_content=<videoId>`.
- Dua pemanggilan menghasilkan URL yang deterministik.

`InstallReferrerReaderTest` (v1.1, dengan fake):

- `utm_content` valid → `VideoDeepLink` dengan video ID yang benar.
- `utm_content` tidak valid → `null`.
- Referrer kosong / service gagal → `null`, tidak exception.
- Flag consumed mencegah pembacaan ulang.

### 10.2 Instrumented test

`PlayerShareTest`:

- Ikon share tampil saat video berhasil dimuat.
- Konten deskripsi `Bagikan video` ada.
- Klik share memanggil callback dengan video dan gallery ID yang sedang diputar.
- Setelah swipe ke video berikutnya, share memanggil video yang baru.
- Tombol share tidak menembus gesture tap-to-pause.

`DeepLinkParserTest`:

- `ijazahgusbaha://video/25O9SeZcbJg` → valid.
- Dengan `?g=rezeki-kerja-kehidupan` → gallery ID terisi.
- Scheme/host salah → `null`.
- ID kurang/lebih dari 11 karakter → `null`.
- Path tambahan / query tidak dikenal → tetap aman.

`DeepLinkNavigationTest` (menggunakan `AppNavigation` dengan `deepLink` param dan fake repository):

- Gunakan fixture galeri dengan video ID 11 karakter yang valid. `stateTestGallery` saat ini memakai `video0`, sehingga perlu fixture khusus atau ID fixture yang valid agar lolos `YouTubeUrlParser.isValidId`.
- Deep link valid membuka player pada video yang benar.
- Deep link tanpa `g` menemukan video di galeri yang tepat.
- Video tidak ditemukan → galeri + snackbar, tanpa crash.
- Back dari player deep link → galeri.
- Deep link saat konten masih loading → player terbuka setelah sukses.
- Deep link kedua saat aplikasi sudah di player → tidak membuat instance/route ganda.

### 10.3 Manual QA

Matrix minimal:

- Android 7, 10, 14, 16 (atau device yang tersedia).
- Chrome, Samsung Internet, dan browser dalam WhatsApp.
- Aplikasi terpasang vs belum terpasang.
- App Links aktif vs belum aktif.
- Deep link dari chat (WhatsApp/Telegram), browser, dan `adb`.
- Cold start vs warm start.
- Offline dengan cache vs tanpa cache.
- Video valid, video dihapus, ID rusak, `g` salah.
- Mode terang/gelap (landing page tetap terbaca).
- TalkBack untuk tombol share dan tombol landing page.

Perintah uji deep link:

```bash
adb shell am start -W \
  -a android.intent.action.VIEW \
  -d "ijazahgusbaha://video/25O9SeZcbJg?g=rezeki-kerja-kehidupan" \
  com.henrisusanto.creativeislandhub
```

### 10.4 Verifikasi build

```bash
cd android
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
./gradlew connectedDebugAndroidTest   # jika ada device/emulator
```

Landing page:

- Buka dengan `?v=` valid dan tidak valid.
- Pastikan tombol install memiliki UTM lengkap.
- Pastikan `intent://` membuka aplikasi dan fallback ke Play Store saat aplikasi tidak terpasang.
- Cek Lighthouse mobile dan pastikan tidak ada error console.
- Cek preview link di WhatsApp/Telegram.

---

## 11. Rollout & pengukuran

### 11.1 Sebelum rilis

- Pastikan aplikasi sudah live di Play Store dan listing memiliki ikon, screenshot, serta deskripsi yang jelas. Konversi install sangat dipengaruhi kualitas listing.
- Aktifkan GitHub Pages dan pastikan URL landing page dapat diakses publik.
- Uji install dari tautan Play Store ber-UTM di internal testing; verifikasi atribusi di Play Console.
- Uji deep link di perangkat nyata, bukan hanya emulator.

### 11.2 Rilis bertahap

1. Internal testing: share, deep link, landing page, dan fallback.
2. Staged rollout 10% → 50% → 100%.
3. Pantau crash/ANR, error pemutaran, dan keluhan "link tidak membuka video".
4. Setelah 2 minggu, bandingkan install dan atribusi UTM dengan baseline.
5. Setelah 30 hari, evaluasi apakah target tercapai.

### 11.3 Iterasi

- Jika share rate rendah: tambahkan aksi share di baris playlist atau perjelas ikon.
- Jika landing page → Play Store rendah: uji copy CTA, auto-open, dan preview OG per video.
- Jika install naik tetapi retensi penerima rendah: prioritaskan deferred deep link dan App Links.
- Jika install tidak bergerak: audit listing Play Store dan nilai proposition; share hanya membawa traffic, bukan memperbaiki halaman store.

---

## 12. Tahapan implementasi

| Tahap | Pekerjaan | Estimasi |
|---|---|---|
| 1 | `ShareLinkBuilder`, `DeepLinkParser`, konfigurasi `SHARE_BASE_URL`, unit test | 0,5 hari |
| 2 | Tombol share di `PlayerScreen`, fallback clipboard, snackbar, instrumented test | 0,5 hari |
| 3 | Intent filter, `MainActivity` pending deep link, resolusi di `AppNavigation`, test navigasi | 1 hari |
| 4 | Landing page (`index.html`, `share.js`, CSS, aset), UTM, QA manual | 0,5–1 hari |
| 5 | Deferred deep link Play Install Referrer (v1.1) | 0,5–1 hari |
| 6 | Dokumentasi README, lint/build, rollout internal | 0,5 hari |

Total v1 tanpa deferred deep link: ±2,5–3 hari. Dengan deferred deep link: ±3,5–4 hari.

---

## 13. Acceptance criteria

### Wajib v1

- [ ] Ikon share tampil di pemutar dengan target sentuh 48dp dan content description `Bagikan video`.
- [ ] Satu ketukan membuka share sheet native; tidak ada dialog kustom.
- [ ] Pesan share berisi judul video dan smart link aplikasi; tidak ada URL YouTube sebagai tautan utama.
- [ ] Menutup share sheet tidak mengubah state pemutar dan tidak menampilkan error.
- [ ] Jika tidak ada aplikasi share, tautan disalin dan snackbar muncul; aplikasi tidak crash.
- [ ] Smart link membuka landing page yang valid di Android, iOS, dan desktop.
- [ ] Landing page memvalidasi `videoId` dan tidak menampilkan tombol aplikasi untuk ID yang tidak valid.
- [ ] Pengguna dengan aplikasi terpasang dapat membuka video yang sama dari landing page (via `intent://` atau App Links).
- [ ] Pengguna tanpa aplikasi diarahkan ke Play Store dengan UTM lengkap.
- [ ] Deep link dingin dan hangat membuka video yang benar.
- [ ] Deep link tanpa `g` menemukan video di galeri yang tepat.
- [ ] Video tidak ditemukan menampilkan galeri + snackbar, tanpa layar kosong/crash.
- [ ] Back dari player hasil deep link kembali ke galeri.
- [ ] Tidak ada instance `MainActivity` ganda saat deep link diterima ketika aplikasi sudah berjalan.
- [ ] Tidak ada izin baru dan tidak ada unduhan video/audio.
- [ ] Unit test, instrumented test, lint, dan build debug lulus.

### v1.1

- [ ] Install dari share link dengan `utm_content` membuka video yang dibagikan pada first launch.
- [ ] Referrer tidak valid/kosong/gagal dibaca tetap membuka galeri tanpa error.
- [ ] Referrer hanya diproses sekali.
- [ ] App Links (jika domain tersedia) membuka aplikasi langsung dari smart link HTTPS.

---

## 14. Risiko & kepatuhan

| Risiko | Dampak | Mitigasi |
|---|---|---|
| Browser memblokir `intent://` | Penerima tetap di landing page | Sediakan tombol `Buka di aplikasi`, tombol install, dan fallback YouTube; upgrade ke App Links. |
| GitHub Pages dianggap kurang tepercaya atau dibatasi di jaringan tertentu | CTR install turun / link tidak bisa dibuka | Gunakan custom domain saat tersedia; tampilkan branding dan informasi aplikasi yang jelas. |
| Preview chat generik | CTR link turun | Judul video sudah ada di teks pesan; fase berikutnya buat halaman OG per video. |
| Video dihapus dari katalog | Deep link gagal | Fallback galeri + snackbar; landing page tetap bisa menuju Play Store/YouTube. |
| Aplikasi belum live di Play Store | CTA install rusak | Jangan rilis fitur share dengan CTA install sebelum listing aktif. |
| Play Install Referrer tidak tersedia | Deferred deep link gagal | Lewati dengan aman; penerima tetap masuk ke galeri. |
| Link rusak karena repo/domain berubah | Semua share lama tidak berfungsi | Gunakan custom domain jangka panjang; dokumentasikan URL sebagai kontrak publik. |
| Pelanggaran YouTube ToS | Aplikasi berisiko | Hanya bagikan tautan/metadata; jangan mengunduh, mengekstrak stream, atau menghilangkan iklan. |
| Deep link disalahgunakan aplikasi lain | Navigasi tak terduga | Validasi scheme/host/ID; jangan pernah membuka URL eksternal dari parameter. |

Kepatuhan YouTube:

- Share hanya berisi tautan dan metadata video.
- Tidak ada download/extract stream.
- Landing page tidak memutar ulang video secara ilegal; hanya thumbnail dan tautan resmi.
- Fallback menuju YouTube tetap tersedia bagi pengguna.

Privasi:

- Smart link hanya membawa video ID dan gallery ID, bukan identitas pengguna.
- Landing page tidak memakai cookie/tracker.
- Play Install Referrer dibaca lokal dan tidak dikirim ke server mana pun.

---

## 15. Keputusan yang perlu dikonfirmasi

1. **Apakah aplikasi sudah live di Play Store?** Diperlukan untuk CTA install dan pengukuran. Jika belum, fitur share dengan CTA install harus ditunda.
2. **Apakah ada domain yang bisa dipakai untuk App Links?** Jika ya, smart link bisa langsung membuka aplikasi tanpa landing page. Jika tidak, v1 memakai landing page + `intent://`.
3. **Apakah deferred deep link masuk v1 atau v1.1?** Disarankan v1.1 agar rilis pertama lebih cepat; tanpa itu, penerima baru tetap diarahkan ke galeri setelah install.
4. **Apakah perlu share dari daftar video juga?** Disarankan tidak untuk v1; ukur dulu penggunaan share dari pemutar.
5. **Apakah akan menambahkan analytics SDK?** Untuk v1, Play Console + UTM sudah cukup untuk metrik install. Share rate dan funnel landing page memerlukan analytics pada fase berikutnya.
