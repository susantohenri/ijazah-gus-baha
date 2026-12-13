# Cara Reuse Aplikasi Ini untuk Ide Lain

> Contoh kasus: `ijazah-gus-baha` → `sakubers-story` (dan ide berikutnya).
> Status: **rencana, belum diimplementasikan.** Dokumen ini panduan kerja, bukan catatan hasil.

---

## 1. Kenapa app ini gampang di-reuse

Aplikasi ini sudah **content-driven**: seluruh galeri dan video berasal dari satu `data.json` di GitHub Raw
(`CONTENT_URL` → `BuildConfig.CONTENT_URL` → `AppContainer` → `ContentRepository`).

Artinya 90% kode tidak tahu dan tidak peduli app ini bernama apa. Scraper `sakubers-story`
(`scrapper/build_gallery.py`) bahkan sudah menghasilkan **schema JSON yang sama persis**, jadi secara konten
tidak ada pekerjaan tambahan.

Yang tersisa adalah **identitas app**. Daftarnya pendek dan semuanya ada di tempat yang jelas:

| Hal | Lokasi sekarang | Nilai sekarang |
|---|---|---|
| `applicationId` | `android/app/build.gradle.kts` | `com.henrisusanto.creativeislandhub` |
| `namespace` (paket R/BuildConfig) | idem | `com.henrisusanto.creativeislandhub` |
| Nama app | `android/app/src/main/res/values/strings.xml` → `app_name` | `Ijazah Gus Baha` |
| URL konten | `android/gradle.properties` → `CONTENT_URL` | `.../ijazah-gus-baha/main/data.json` |
| Nama project Gradle | `android/settings.gradle.kts` → `rootProject.name` | `ijazah-gus-baha` |
| Nama tema XML | `res/values/styles.xml` | `Theme.IjazahGusBaha` |
| Nama tema Compose | `ui/theme/Theme.kt` | `IjazahGusBahaTheme` |
| Warna bar | `res/values/colors.xml` | `purple_500 #6200EE` |
| Icon | `res/drawable/ic_launcher.xml` | vektor perisai ungu |
| Keystore signing | `android/keystore.properties` + `android/app/release.keystore` | 1 keystore |

Itu saja. Tidak ada logika bisnis yang perlu dipecah.

> 📝 Catatan `applicationId`: selama perencanaan repack, dua app boleh sementara pakai package name
> yang sama (belum dipasang bareng di device). Setiap app baru akan mendapat `applicationId` unik
> sendiri sebelum rilis pertama ke Play Store, dan tidak boleh diubah setelah itu.

---

## 2. Tiga cara reuse (pilih satu)

| | A. Product Flavor | B. Template + fork per app | C. Core library module |
|---|---|---|---|
| Bentuk | 1 repo, 1 codebase, N APK | N repo terpisah | 1 repo, `:core` + beberapa `:app-*` |
| Bug fix | sekali, semua app ikut | harus di-cherry-pick N kali | sekali |
| Isolasi | sedang (flavor bisa punya resource sendiri) | penuh | tinggi |
| Setup awal | ~1 jam | ~0 (tinggal copy), tapi berulang | ~1 hari |
| Cocok untuk | 2–5 app dengan UI sama | app yang mulai berbeda jauh | ≥4 app, mulai beda fitur |
| Risiko | flavor config berantakan | codebase drift | overengineering di awal |

**Rekomendasi: Cara A sekarang.** Dua app (Ijazah, Sakubers) masih 95% identik, dan `data.json`-nya
sudah satu schema. Kalau nanti ada 4+ app dan mulai ada fitur yang hanya dimiliki satu app, baru pindah ke C.

Yang **tidak** disarankan: menjadikan satu APK bisa berubah jadi app lain lewat remote config. Play Store
mengikat identitas ke `applicationId`; satu listing = satu app. Branding tidak bisa di-remote.

---

## 3. Cara A — Product Flavor (langkah konkret)

Hasil akhir: satu repo, dua target build:

```bash
./gradlew assembleIjazahRelease      # Ijazah Gus Baha
./gradlew assembleSakubersRelease    # Sakubers Story
./gradlew installSakubersDebug       # pasang di device, bisa bareng app Ijazah
```

### 3.1 Rapikan resource: `main` jadi netral, brand masuk ke flavor

Pindahkan semua yang berbau brand keluar dari `src/main`:

```text
android/app/src/
├── main/                                  # kode + resource netral
│   ├── java/...
│   └── res/values/strings.xml             # tanpa app_name
├── ijazah/
│   ├── res/values/strings.xml             # app_name = "Ijazah Gus Baha"
│   └── res/drawable/ic_launcher.xml       # icon Ijazah
└── sakubers/
    ├── res/values/strings.xml             # app_name = "Sakubers Story"
    └── res/drawable/ic_launcher.xml       # icon Sakubers
```

Resource di folder flavor **menimpa** `main` tanpa error duplikat. Ini lebih aman daripada `resValue`,
yang akan bentrok kalau `app_name` masih ada di `strings.xml`.

Hapus juga `<string name="app_name">` dari `src/main/res/values/strings.xml`.

### 3.2 Ubah `android/app/build.gradle.kts`

Tambahkan `flavorDimensions` + `productFlavors` di dalam blok `android {}`:

```kotlin
android {
    namespace = "com.henrisusanto.creativeislandhub" // boleh tetap, ini bukan identitas listing
    // ...

    flavorDimensions += "brand"

    productFlavors {
        create("ijazah") {
            dimension = "brand"
            applicationId = "com.henrisusanto.creativeislandhub"
            versionCode = 1
            versionName = "1.0.0"
            buildConfigField(
                "String",
                "CONTENT_URL",
                "\"https://raw.githubusercontent.com/susantohenri/ijazah-gus-baha/main/data.json\"",
            )
        }

        create("sakubers") {
            dimension = "brand"
            applicationId = "com.henrisusanto.sakubersstory"
            versionCode = 1
            versionName = "1.0.0"
            buildConfigField(
                "String",
                "CONTENT_URL",
                "\"https://raw.githubusercontent.com/susantohenri/sakubers-story/main/data.json\"",
            )
        }
    }
}
```

`applicationId` per flavor disesuaikan dengan identitas tiap app. Selama perencanaan repack, dua flavor
boleh sementara berbagi `applicationId` yang sama; masing-masing akan dipisahkan dengan `applicationId`
unik sebelum rilis pertama ke Play Store, lalu tidak diubah lagi.

Lalu hapus `CONTENT_URL` dari `defaultConfig` dan dari `android/gradle.properties` (biar tidak ada dua
sumber kebenaran yang bisa berbeda diam-diam).

`namespace` sengaja dibiarkan: ia hanya menentukan paket class `R` dan `BuildConfig`, bukan identitas app.
Mengubahnya berarti rename seluruh folder paket + import di ~40 file + `androidTest`, tanpa manfaat.
Kalau nanti tetap mau dirapikan, lakukan sebagai task terpisah sebelum menambah app ketiga.

### 3.3 Varian build yang perlu diingat

| Perintah | Hasil |
|---|---|
| `./gradlew assembleIjazahRelease` | AAB/APK Ijazah |
| `./gradlew bundleSakubersRelease` | AAB Sakubers untuk Play |
| `./gradlew testSakubersDebugUnitTest` | unit test flavor Sakubers |
| `./gradlew connectedIjazahDebugAndroidTest` | instrumented test di device |

`./gradlew test` tetap menjalankan semua flavor.

### 3.4 Netralkan nama tema (opsional, tapi disarankan sebelum app ketiga)

Ganti nama yang menyebut brand:

- `res/values/styles.xml`: `Theme.IjazahGusBaha` → `Theme.App`, lalu `AndroidManifest.xml`
  `android:theme="@style/Theme.App"`.
- `ui/theme/Theme.kt`: `IjazahGusBahaTheme` → `AppTheme`.
- Update pemakaian di `MainActivity.kt` + 8 file `androidTest`.

Kalau hanya 2 app dan semua kode tetap satu repo, ini kosmetik. Tapi begitu app ketiga masuk, nama
`IjazahGusBahaTheme` di app Sakubers akan membingungkan siapa pun yang membuka kodenya.

---

## 4. Checklist "app baru dari app ini" (±30 menit)

1. **Buat repo konten** `susantohenri/<app-baru>` (publik), isi `data.json` valid (`version: 1`).
   Jalankan scraper bila perlu. Pastikan raw URL bisa diakses tanpa login.
2. **Tentukan `applicationId` unik**, sekali, jangan diubah setelah rilis.
3. **Tambah flavor** di `android/app/build.gradle.kts` (salin blok flavor sebelumnya).
4. **Buat `src/<flavor>/res/values/strings.xml`** berisi `app_name`.
5. **Siapkan icon** `src/<flavor>/res/drawable/ic_launcher.xml` (atau adaptive icon lengkap).
6. **Sesuaikan warna** bila perlu: `src/<flavor>/res/values/colors.xml`.
7. **Cek `CONTENT_URL`** flavor menunjuk ke repo yang benar, bukan repo Ijazah.
8. **Build & pasang**: `./gradlew install<Sakubers>Debug`, buka, pastikan galeri muncul.
9. **Jalankan test**: `./gradlew test<Sakubers>DebugUnitTest lint<Sakubers>Debug`.
10. **Siapkan listing Play**: nama, deskripsi, icon 512px, feature graphic 1024×500, minimal 2 screenshot,
    privacy policy (`https://susantohenri.github.io/privacy-policy` boleh dipakai bersama), Data Safety.
11. **Keystore**: app baru = upload key baru (Play App Signing). Simpan di luar repo.
12. **Catat di tabel 6** di bawah.

Kalau langkah 8 gagal karena data kosong: cek `data.json` dulu (JSON valid? `id` video 11 karakter?
`thumbnail` `https://i.ytimg.com/vi/...`?), baru cek kode.

---

## 5. Jebakan yang mahal kalau dilewati

| Jebakan | Akibat | Pencegahan |
|---|---|---|
| `applicationId` sama di dua app yang sudah dirilis | Update saling menimpa, listing tertolak | Beri tiap app `applicationId` unik sebelum rilis pertama |
| `applicationId` diganti setelah rilis | Update tidak sampai ke pengguna lama | Tentukan sebelum upload pertama |
| `app_name` ada di `main` **dan** `resValue` | Build gagal: duplicate resource | Pakai source set flavor, hapus dari `main` |
| `CONTENT_URL` lupa diganti | App Sakubers menampilkan konten Gus Baha | Simpan URL hanya di flavor, hapus dari `gradle.properties` |
| Repo konten di-rename | Raw URL 404, konten beku di cache | Nama repo = kontrak; buat repo baru, jangan rename |
| Test `DataJsonTest` mengunci jumlah galeri/video | Test gagal di app dengan katalog lain | Jadikan assertion struktural, atau pindahkan angka ke fixture per flavor |
| `androidTest` masih mengimpor tema lama | Compile error setelah rename tema | Rename tema + semua import dalam satu commit |
| Copy folder `android/` mentah-mentah | Ikut `build/`, `.gradle/`, `local.properties`, `keystore.properties`, `release.keystore` | `.gitignore` + copy selektif |
| Satu keystore dipakai semua app | Upload key bocor = semua app terancam | Upload key terpisah per app |
| **Beberapa app isinya cuma shell sama + konten beda** | Berisiko dianggap *repetitive content* / *spam* oleh Play | Bedakan positioning, branding, minimal satu fitur/UX khas per app |

Catatan kebijakan terakhir itu nyata: Play menolak app yang terasa hasil duplikasi massal. Solusi sehat:
tiap app punya audiens dan nilai yang jelas (Ijazah = kajian, Sakubers = cerita anak sekolah), bukan sekadar
ganti judul.

---

## 6. Tabel registry app (isi manual, satu baris per app)

| App | `applicationId` | Repo konten | Icon | Status |
|---|---|---|---|---|
| Ijazah Gus Baha | `com.henrisusanto.creativeislandhub` | `ijazah-gus-baha` | vektor perisai | live |
| Sakubers Story | *(applicationId akan ditentukan sebelum rilis)* | `sakubers-story` | — | rencana |

Simpan tabel ini di sini dan update setiap kali app baru dibuat. Ini satu-satunya tempat yang menjawab
"app ini pakai applicationId apa dan kontennya dari mana" tanpa harus membuka Gradle.

---

## 7. Cara B — Template repo (kalau nanti butuh isolasi penuh)

Kalau suatu app mulai butuh perubahan besar (fitur eksklusif, dependency beda, jadwal rilis beda),
flavor jadi beban. Saat itu:

1. Tandai repo ini sebagai **GitHub Template** (Settings → Template repository).
2. Buat repo baru dari template, lalu jalankan rename paket + brand sekali di awal.
3. Jangan pernah mengubah `android/` di dua repo dengan maksud "nanti disamakan"; kalau perlu, ambil
   perubahan lewat `git cherry-pick` dengan commit yang sempit.

Skrip rename minimal (PowerShell, jalankan dari root repo baru):

```powershell
$old = 'com.henrisusanto.creativeislandhub'
$new = 'com.henrisusanto.sakubersstory'
$oldPath = 'android/app/src/main/java/com/henrisusanto/creativeislandhub'
$newPath = 'android/app/src/main/java/' + ($new -replace '\.', '/')

Get-ChildItem -Recurse android -Include *.kt,*.kts,*.xml,*.pro |
    Where-Object { $_.FullName -notmatch '\\build\\|\\.gradle\\' } |
    ForEach-Object {
        $text = Get-Content $_.FullName -Raw
        if ($text -match [regex]::Escape($old)) {
            Set-Content $_.FullName ($text -replace [regex]::Escape($old), $new) -NoNewline
        }
    }

New-Item -ItemType Directory -Force -Path (Split-Path $newPath) | Out-Null
Move-Item $oldPath $newPath
```

Sesuaikan juga folder `src/test` dan `src/androidTest` (paket di dalam file sudah ikut ter-replace;
folder `java/com/...` juga harus dipindah dengan cara yang sama).

Jangan lupa: `applicationId`, `namespace`, `app_name`, `CONTENT_URL`, icon, warna, dan keystore.

---

## 8. Cara C — Core library module (kalau app sudah ≥4)

```text
android/
├── core/            # :core — model, repository, player, komponen Compose, tema netral
├── app-ijazah/      # :app-ijazah — MainActivity + resource brand + BuildConfig
└── app-sakubers/    # :app-sakubers
```

- Semua kode di `data/`, `ui/common/`, `ui/player/`, `ui/theme/` pindah ke `:core`.
- `:core` mengekspos `AppConfig` (nama, URL konten, warna) yang di-inject dari tiap `:app-*`.
- Keuntungan: compile per app lebih cepat, batas modul memaksa disiplin, brand benar-benar terisolasi.
- Biaya: satu kali refactor besar, dan setiap perubahan API `:core` menyentuh semua app.

Jangan lakukan ini sekarang. Lakukan saat jumlah app atau divergensi fitur sudah membenarkannya.

---

## 9. Yang tidak perlu diubah

- Schema `data.json` (`version`, `updatedAt`, `galleries[].id/title/thumbnail/videos[]`).
- `ContentRepository`, cache HTTP, cache file, offline banner.
- `YouTubeUrlParser`, player WebView, `player.html`.
- Bookmark, riwayat tonton, tema, settings, navigasi.
- `privacy-policy` bersama.

Semua itu netral terhadap brand dan sudah teruji. Setiap perubahan di area ini menambah risiko tanpa
menambah nilai reuse.

---

## 10. Urutan eksekusi yang disarankan

1. Rapikan `main` jadi netral (app_name, icon, warna pindah ke flavor) + netralkan nama tema.
2. Tambah flavor `ijazah` dan `sakubers`; hapus `CONTENT_URL` dari `gradle.properties`.
3. Build dua-duanya, jalankan unit test + lint per flavor, pasang di device, cek konten masing-masing.
4. Buat app ketiga hanya lewat checklist bagian 4 — kalau ada langkah yang tidak tercakup, itu tanda
   checklist perlu diperbarui, bukan tanda kode perlu di-fork.
