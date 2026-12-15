# Rencana Eksekusi Opsi C — `:core` + `:app-*`

> **Status: rencana, belum dieksekusi.** Dokumen ini panduan kerja, bukan catatan hasil.
> Basis: `REUSE_APP.md` §8 + kondisi aktual `./android` per 2026-12-14.
> Prinsip utama: **refactor tanpa perubahan perilaku.** `applicationId`, signing key,
> `data.json`, URL konten Ijazah, nama SharedPreferences, dan kontrak `player.html`
> tidak boleh berubah selama migrasi.

---

## 0. Ringkasan

Opsi C memecah satu modul `:app` menjadi:

- **`:core`** — semua logika dan UI yang netral brand.
- **`:app-ijazah`** — pembungkus tipis: Application, MainActivity, resource brand, signing.
- **`:app-sakubers`** — pembungkus tipis kedua dengan identitas sendiri.

Hasil akhir:

```text
android/
├── core/                 # :core
├── app-ijazah/           # :app-ijazah  (applicationId Ijazah TIDAK berubah)
└── app-sakubers/         # :app-sakubers
```

| Item | Nilai |
|---|---|
| Estimasi | 2–3 hari kerja, bukan 1 hari |
| Commit besar | 5–6 commit terpisah, satu fase per commit |
| Titik berhenti aman | Setelah `:core` + `:app` hijau, sebelum membuat `:app-sakubers` |
| Yang tidak boleh berubah | `applicationId` Ijazah, keystore, `CONTENT_URL` Ijazah, schema `data.json` |
| Manfaat utama | Bug fix sekali untuk semua app; batas modul memaksa disiplin; build per app lebih cepat setelah project besar |

> Catatan kelayakan: `REUSE_APP.md` menyarankan C saat app ≥4 atau fitur mulai berbeda.
> Dokumen ini **tidak** mengubah rekomendasi itu. Kalau saat ini baru 2 app dan tidak ada
> rencana app ketiga dalam waktu dekat, berhenti di fase C4 (C-lite: `:core` + satu `:app`)
> dan tunda pemecahan app kedua. Struktur C-lite sudah sah dan tidak perlu dibongkar lagi.

---

## 1. Keputusan yang dikunci

### 1.1 Batas tanggung jawab

| Area | `:core` | `:app-*` |
|---|---|---|
| Model, parser, repository, cache | ya | tidak |
| ViewModel, Compose screen, player, navigasi | ya | tidak |
| Tema Compose netral (`AppTheme`) | ya | tidak |
| Ads, consent, Analytics, Crashlytics | ya | tidak |
| `AppContainer`, `BaseApplication`, `AppConfig` | ya | tidak |
| `Application` + `MainActivity` konkret | tidak | ya, ±20 baris masing-masing |
| `app_name`, icon, warna brand, `styles.xml` | tidak | ya |
| `applicationId`, versionCode/Name | tidak | ya |
| `google-services.json`, AdMob App ID, keystore | tidak | ya |
| URL konten (`CONTENT_URL`) | tidak | ya, lewat `AppConfig` |
| `data.json` + `DataJsonTest` | tidak | ya, per app |

Aturan dependensi: **`:app-*` → `:core`**, tidak pernah sebaliknya. `:core` tidak boleh
mengimpor satu pun class dari modul app, tidak boleh membaca `BuildConfig.CONTENT_URL`,
dan tidak boleh memakai `R.string.app_name`.

### 1.2 Package dan namespace

Ini keputusan penting agar migrasi tidak menjadi rename 40 file:

- **Namespace `:core`**: `com.henrisusanto.creativeislandhub.core` — hanya untuk `R` dan
  `BuildConfig` milik core.
- **Nama package Kotlin di dalam core tetap seperti sekarang**
  (`com.henrisusanto.creativeislandhub.data`, `.ui`, `.viewmodel`, dst.).
- **App Ijazah tetap** `namespace = com.henrisusanto.creativeislandhub` dan
  `applicationId = com.henrisusanto.creativeislandhub`.
- **App Sakubers** memakai namespace/package sendiri, misalnya
  `com.henrisusanto.sakubersstory`.

Konsekuensinya:

1. Import antar-class (`Gallery`, `ContentRepository`, `GalleryScreen`, dst.) **tidak berubah**.
2. File yang memakai resource core perlu mengganti import
   `com.henrisusanto.creativeislandhub.R` menjadi `com.henrisusanto.creativeislandhub.core.R`
   (ada 9 file UI, daftar di §2.4; `AppRoot.kt` baru memakai import yang sama).
3. `BuildConfig` core dipakai hanya untuk `DEBUG`; `VERSION_NAME` dan `CONTENT_URL`
   **tidak boleh** dibaca dari core (lihat §3.6).

Rename package Kotlin ke `...core.*` bisa dilakukan nanti sebagai task terpisah. Itu
bukan bagian migrasi ini.

### 1.3 Nama modul

Rekomendasi: rename `app` → `app-ijazah` **sebelum** menambah `app-sakubers`, supaya
tidak ada modul bernama `:app` yang sebenarnya app Ijazah. Rename ini tidak mengubah
`applicationId`, namespace, maupun signing key, jadi aman untuk update Play.

Kalau ingin risiko minimum, boleh berhenti di `:core` + `:app` dan rename pada commit
terpisah ketika `app-sakubers` benar-benar dibuat. Jangan campur rename folder dengan
perubahan logika.

### 1.4 Yang tidak berubah (invariants)

| Invariant | Bukti verifikasi |
|---|---|
| `applicationId` Ijazah tetap `com.henrisusanto.creativeislandhub` | `:app-ijazah:signingReport`, install update di device |
| Keystore Ijazah tetap file yang sama | release AAB bisa di-upload sebagai update |
| `versionCode`/`versionName` Ijazah tetap 1 / 1.0.0 | `aapt dump badging` |
| `CONTENT_URL` Ijazah tetap repo `ijazah-gus-baha` | buka app, konten sama |
| Schema `data.json` tidak berubah | `DataJsonTest` + app berjalan |
| SharedPreferences tidak berubah nama | bookmark, riwayat, tema tetap setelah update |
| Cache `content-cache.json` dan `http_cache` tetap | mode offline masih menampilkan data terakhir |
| `assets/player.html` tetap di path `/assets/player.html` | video bisa diputar |
| Teks UI, tag test, dan alur navigasi tidak berubah | `androidTest` + QA manual |
| Unit test Ijazah tetap berjumlah sama (kecuali test yang memang dihapus karena `AdsConfig.DEFAULT`) | laporan Gradle |

---

## 2. Kondisi awal yang relevan

### 2.1 Ukuran kode saat ini

| Bagian | Jumlah |
|---|---|
| Kotlin `src/main` | 40 file, ±192 KB |
| Unit test `src/test` | 11 file |
| Instrumented test `src/androidTest` | 14 file |
| Resource `src/main/res` | 8 file |
| Module Gradle | hanya `:app` |

### 2.2 Plugin dan dependency

Plugin sekarang:

- `com.android.application` 8.9.1
- `org.jetbrains.kotlin.android` 2.1.0
- `org.jetbrains.kotlin.plugin.serialization` 2.1.0
- `org.jetbrains.kotlin.plugin.compose` 2.1.0
- `com.google.gms.google-services` 4.4.2
- `com.google.firebase.crashlytics` 3.0.2

Pembagian setelah C:

| Plugin | `:core` | `:app-*` |
|---|---|---|
| `com.android.library` | ya | — |
| `com.android.application` | — | ya |
| Kotlin Android | ya | ya |
| Kotlin serialization | ya | — |
| Kotlin Compose | ya | — (app tidak menulis `@Composable`) |
| Google services | — | ya |
| Crashlytics | — | ya |

Semua dependency runtime (Compose, Navigation, WebKit, Retrofit/OkHttp, Coil, AdMob, UMP,
Firebase) pindah ke `:core`. App module hanya butuh `project(":core")` dan
`androidx.activity:activity-compose` untuk `ComponentActivity`.

### 2.3 Fakta yang harus diperhitungkan

1. `android.nonTransitiveRClass=true` sudah aktif. Artinya `R` app **tidak** berisi resource
   core dan sebaliknya. Ini alasan wajibnya import `core.R` di file yang memakai string/layout
   core.
2. `AdsConfig.DEFAULT` berisi unit ID AdMob Ijazah. Ini tidak boleh ikut ke core karena
   Sakubers akan mewarisi unit ID Ijazah.
3. `AdsConfig.active()` memilih `TEST/DEFAULT` berdasarkan `BuildConfig.DEBUG`.
   Setelah C, pemilihan default pindah ke app lewat `AppConfig`.
4. `AnalyticsLogger` dan `SettingsScreen` memakai `BuildConfig.VERSION_NAME`. Untuk library,
   `VERSION_NAME` adalah versi library, bukan versi app. Nilai ini harus di-inject.
5. `ViewModelProviders` melakukan cast ke `CreativeIslandHubApplication`. Class itu akan
   tinggal di app, jadi cast ini wajib diganti (core tidak boleh tahu app).
6. `app/build.gradle.kts` memakai fallback `CONTENT_URL` ke repo **sakubers**. Kalau properti
   hilang, app Ijazah diam-diam menampilkan konten Sakubers. Fallback ini harus dihapus.
7. `google-services.json` saat ini satu project (`tempat-sambung`) berisi 3 package.
   Remote Config dan Analytics berbagi project. Ini berisiko untuk multi-app (lihat §3.8).
8. `DataJsonTest` mengunci **5 galeri × 8 video** dan URL Ijazah. Test ini milik app,
   bukan milik core.
9. File `keystore.properties` dan `release.keystore` di-ignore Git. `git mv` tidak
   memindahkannya; harus dipindah manual.
10. `player.html` dimuat lewat `WebViewAssetLoader` dari `assets/`. Asset library ikut
    ter-merge ke APK, tetapi harus diverifikasi setelah build.

### 2.4 File yang memakai `R` (wajib import `core.R`)

| File | Setelah C |
|---|---|
| `ui/bookmark/BookmarkScreen.kt` | ganti import `...creativeislandhub.R` → `...creativeislandhub.core.R` |
| `ui/common/StateViews.kt` | idem |
| `ui/common/VideoRow.kt` | idem |
| `ui/components/NativeAdCard.kt` | idem |
| `ui/gallery/GalleryScreen.kt` | idem |
| `ui/player/PlayerScreen.kt` | idem |
| `ui/player/PlayerViewport.kt` | idem |
| `ui/playlist/PlaylistScreen.kt` | idem |
| `ui/settings/SettingsScreen.kt` | idem, tapi `R.string.app_name` diganti parameter `appName` |
| `AppRoot.kt` (baru, hasil pecahan `MainActivity.kt`) | `import com.henrisusanto.creativeislandhub.core.R` |

`MainActivity.kt` di app tidak lagi memakai `R` setelah diringkas menjadi pemanggil
`installApp`. Kalau masih ada `R` di sana, berarti pemecahan `AppNavigation` belum selesai.

### 2.5 Peta resource

| Resource | Pindah ke `:core`? | Alasan |
|---|---|---|
| `values/strings.xml` semua string | ya, **kecuali** `app_name` | teks UI netral |
| `values/colors.xml` → `ad_accent`, `ad_on_accent`, `ad_primary_text`, `ad_secondary_text` | ya | dipakai `layout/item_native_ad.xml` |
| `values/colors.xml` → `purple_500`, `white`, `black` | tidak | warna brand/XML theme app |
| `values-night/colors.xml` (4 warna `ad_*`) | ya | versi gelap layout iklan |
| `values/styles.xml` + `values-night/styles.xml` | tidak | theme XML milik app; rename ke `Theme.App` |
| `drawable/ic_launcher.xml` | tidak | icon brand |
| `layout/item_native_ad.xml` | ya | komponen iklan bersama |
| `xml/data_extraction_rules.xml` | tidak | kontrak manifest app |
| `assets/player.html` | ya | player bersama, path tidak berubah |

---

## 3. Arsitektur target

### 3.1 Struktur file

```text
android/
├── build.gradle.kts
├── settings.gradle.kts
├── core/
│   ├── build.gradle.kts
│   ├── consumer-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml          # minimal
│       │   ├── java/com/henrisusanto/creativeislandhub/
│       │   │   ├── AppConfig.kt
│       │   │   ├── AppContainer.kt
│       │   │   ├── BaseApplication.kt
│       │   │   ├── AppRoot.kt               # AppNavigation + installApp
│       │   │   ├── ads/ analytics/ data/ viewmodel/ ui/
│       │   ├── assets/player.html
│       │   └── res/
│       │       ├── layout/item_native_ad.xml
│       │       ├── values/strings.xml        # tanpa app_name
│       │       └── values{,-night}/colors.xml
│       ├── test/java/...                    # semua unit test kecuali DataJsonTest
│       └── androidTest/java/...             # semua instrumented test
├── app-ijazah/
│   ├── build.gradle.kts
│   ├── google-services.json
│   ├── keystore.properties                  # ignored
│   ├── release.keystore                     # ignored
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/henrisusanto/creativeislandhub/
│       │   ├── IjazahApplication.kt
│       │   └── MainActivity.kt
│       └── res/
│           ├── drawable/ic_launcher.xml
│           ├── values/{strings,colors,styles}.xml
│           ├── values-night/styles.xml
│           └── xml/data_extraction_rules.xml
└── app-sakubers/
    └── struktur sama, isi brand sendiri
```

### 3.2 `settings.gradle.kts`

```kotlin
rootProject.name = "creative-island-hub" // opsional; boleh tetap "ijazah-gus-baha"

include(":core")
include(":app-ijazah")
include(":app-sakubers")
```

Jangan ubah `rootProject.name` bersamaan dengan rename folder. Kalau diubah, lakukan
di commit terpisah dan pastikan script build tidak bergantung nama lama.

### 3.3 `core/build.gradle.kts`

```kotlin
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.henrisusanto.creativeislandhub.core"
    compileSdk = 36

    defaultConfig {
        minSdk = 24
        consumerProguardFiles("consumer-rules.pro")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // Pindahkan daftar dependency runtime app saat ini apa adanya:
    // Compose BOM, core-ktx, lifecycle, activity-compose, navigation,
    // webkit, retrofit, okhttp, serialization, coil, play-services-ads,
    // user-messaging-platform, firebase BOM/analytics/config/crashlytics,
    // material-icons, debug tooling, test, dan androidTest.
}
```

`core/src/main/AndroidManifest.xml` cukup:

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" />
```

Permission, activity, meta-data AdMob, dan `dataExtractionRules` tetap di manifest app.

### 3.4 `app-ijazah/build.gradle.kts` (bentuk akhir)

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

android {
    namespace = "com.henrisusanto.creativeislandhub"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.henrisusanto.creativeislandhub"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField(
            "String",
            "CONTENT_URL",
            "\"https://raw.githubusercontent.com/susantohenri/ijazah-gus-baha/main/data.json\"",
        )
        manifestPlaceholders["admobAppId"] = TEST_ADMOB_APP_ID
    }

    // signingConfigs dan buildTypes tetap seperti sekarang,
    // tetapi membaca keystore.properties dari folder modul ini.

    buildFeatures {
        compose = false   // app tidak menulis @Composable
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core"))
    implementation("androidx.activity:activity-compose:1.10.1")

    // DataJsonTest memakai repository + Json + runBlocking dari core.
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
}
```

Catatan:

- `TEST_ADMOB_APP_ID` dan `PRODUCTION_ADMOB_APP_ID` tetap konstanta per app.
- **Hapus** `findProperty("CONTENT_URL") ?: "…sakubers…"`. URL harus eksplisit per app.
- **Hapus** `CONTENT_URL` dari `android/gradle.properties`.
- `google-services.json` dan `proguard-rules.pro` tinggal di folder app.
- Signing config membaca `project.file("keystore.properties")`, bukan `rootProject.file(...)`.

### 3.5 `AppConfig`

```kotlin
// core/.../AppConfig.kt
package com.henrisusanto.creativeislandhub

import com.henrisusanto.creativeislandhub.data.model.AdsConfig

data class AppConfig(
    val appName: String,
    val contentUrl: String,
    val versionName: String,
    val adsDefaults: AdsConfig,
)
```

App Ijazah:

```kotlin
// app-ijazah/.../IjazahApplication.kt
package com.henrisusanto.creativeislandhub

import com.henrisusanto.creativeislandhub.data.model.AdsConfig

class IjazahApplication : BaseApplication() {
    override fun createAppConfig() = AppConfig(
        appName = getString(R.string.app_name),
        contentUrl = BuildConfig.CONTENT_URL,
        versionName = BuildConfig.VERSION_NAME,
        adsDefaults = if (BuildConfig.DEBUG) {
            AdsConfig.TEST
        } else {
            AdsConfig(
                appOpenAdUnitId = "ca-app-pub-3360913653749022/7252831641",
                bannerAdUnitId = "ca-app-pub-3360913653749022/1199307619",
                interstitialAdUnitId = "ca-app-pub-3360913653749022/8071089297",
                rewardedAdUnitId = "ca-app-pub-3360913653749022/3278549739",
                nativeAdUnitId = "ca-app-pub-3360913653749022/2747444572",
                isAdsEnabled = true,
            )
        },
    )
}
```

`createAppConfig()` dipanggil dari `onCreate()`, jadi aman memakai `getString()`.
Jangan jadikan `AppConfig` sebagai property initializer di constructor Application.

### 3.6 `BaseApplication` dan `AppContainer`

```kotlin
// core/.../BaseApplication.kt
abstract class BaseApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    protected abstract fun createAppConfig(): AppConfig

    override fun onCreate() {
        super.onCreate()
        val config = createAppConfig()
        AnalyticsLogger.initialize(this, config.versionName)

        container = AppContainer(this, config)
        container.adsRemoteConfig.configure()
        applicationScope.launch {
            container.refreshAdsConfig()
            if (container.adManager.canRequestAds()) {
                container.adManager.initializeMobileAds {
                    container.appOpenAdManager.loadAd()
                }
            } else {
                container.appOpenAdManager.loadAd()
            }
        }
    }
}
```

Perubahan `AppContainer`:

```kotlin
class AppContainer(
    application: Application,
    val config: AppConfig,
) {
    val contentRepository = ContentRepository(
        // ...
        contentUrl = config.contentUrl,
        // ...
    )

    val adsRemoteConfig = AdsRemoteConfig(fallback = config.adsDefaults)
    private val _adsConfig = MutableStateFlow(config.adsDefaults)
    val adsConfig: StateFlow<AdsConfig> = _adsConfig.asStateFlow()

    val appOpenAdManager = AppOpenAdManager(application).apply {
        adUnitId = _adsConfig.value.appOpenAdUnitId
        isAdsEnabled = _adsConfig.value.isAdsEnabled
    }
}
```

Aturan `BuildConfig` di core:

| Field | Boleh dipakai di core? | Alasan |
|---|---|---|
| `BuildConfig.DEBUG` | ya | mengikuti build type module |
| `BuildConfig.VERSION_NAME` | **tidak** | itu versi library, bukan versi app |
| `BuildConfig.CONTENT_URL` | **tidak** | milik app |
| `BuildConfig.APPLICATION_ID` | **tidak** | di library berisi namespace library |

`AdsConfig`:

- Hapus `DEFAULT` dan `active()` karena berisi unit ID Ijazah.
- Pertahankan `TEST` (unit ID sampel Google, netral) dan `merge()`.
- `AdsConfigTest` disesuaikan: fallback memakai `AdsConfig.TEST` atau objek lokal,
  bukan `DEFAULT`.

`AnalyticsLogger.initialize(context, versionName)` — ganti `BuildConfig.VERSION_NAME`
dengan parameter. `SettingsScreen` menerima `versionName` dari `AppConfig`.

`AdsRemoteConfig` dan `AdManager` tetap memakai `BuildConfig.DEBUG`, tetapi import-nya
menjadi `com.henrisusanto.creativeislandhub.core.BuildConfig`.

### 3.7 `installApp` dan MainActivity tipis

```kotlin
// core/.../AppRoot.kt
fun ComponentActivity.installApp(container: AppContainer) {
    val activity = this
    val themeStore = container.themePreferenceStore

    container.adManager.requestConsentAndInit(activity) {
        container.adManager.initializeMobileAds()
        container.appOpenAdManager.loadAd()
    }

    setContent {
        val themeMode by themeStore.themeMode.collectAsStateWithLifecycle()
        val adsConfig by container.adsConfig.collectAsStateWithLifecycle()
        val showPrivacyOptions = container.adManager.privacyOptionsRequired()

        AppTheme(themeMode = themeMode) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                AppNavigation(
                    galleryViewModel = rememberGalleryViewModel(container),
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        themeStore.setThemeMode(mode)
                        AnalyticsLogger.logThemeChange(mode.name.lowercase())
                    },
                    adsConfig = adsConfig,
                    adManager = container.adManager,
                    showPrivacyOptions = showPrivacyOptions,
                    onShowPrivacyOptions = {
                        container.adManager.showPrivacyOptionsForm(activity)
                    },
                    onScreenChanged = { route ->
                        container.appOpenAdManager.canShowAd = {
                            route == NavRoutes.GALLERY || route == NavRoutes.BOOKMARKS
                        }
                    },
                    appName = container.config.appName,
                    versionName = container.config.versionName,
                )
            }
        }
    }
}
```

`rememberGalleryViewModel` berubah menjadi:

```kotlin
@Composable
fun rememberGalleryViewModel(container: AppContainer): GalleryViewModel =
    viewModel(
        factory = GalleryViewModel.factory(
            repository = container.contentRepository,
            watchedVideoStore = container.watchedVideoStore,
            bookmarkStore = container.bookmarkStore,
        ),
    )
```

Cast ke `CreativeIslandHubApplication` dihapus.

MainActivity app:

```kotlin
package com.henrisusanto.creativeislandhub

import android.os.Bundle
import androidx.activity.ComponentActivity

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installApp((application as IjazahApplication).container)
    }
}
```

`AppNavigation` dipindah dari `MainActivity.kt` ke `core/.../AppRoot.kt` atau
`core/.../ui/navigation/AppNavigation.kt`. Kalau package-nya tetap
`com.henrisusanto.creativeislandhub`, import di `MainNavigationTest` tidak berubah.
Tambahkan parameter dengan default:

```kotlin
appName: String = "",
versionName: String = "",
```

lalu teruskan ke `SettingsScreen`.

`SettingsScreen`:

- Hapus `import ...BuildConfig`.
- Ganti `versionName: String = BuildConfig.VERSION_NAME` menjadi parameter wajib.
- Tambah `appName: String` dan ganti `stringResource(R.string.app_name)` dengan `appName`.
- `privacy_policy_url` tetap di string core; app boleh override lewat `strings.xml`-nya.

Resource app menimpa resource library dengan nama yang sama. Jadi kalau salah satu app
butuh teks yang berbeda (mis. istilah "Favorit" vs "Simpan"), cukup definisikan string
dengan nama yang sama di `app-*/src/main/res/values/strings.xml`; core tidak perlu diubah
dan app lain tidak terpengaruh.

### 3.8 Firebase, AdMob, dan identitas per app

Ini bukan sekadar soal modul; salah di sini bisa membuat pendapatan/analytics tercampur.

| Item | Ijazah | Sakubers |
|---|---|---|
| `applicationId` | `com.henrisusanto.creativeislandhub` (tetap) | tentukan unik sebelum upload, mis. `com.henrisusanto.sakubersstory` |
| AdMob App ID | `ca-app-pub-3360913653749022~3924794879` | **baru**, terikat `applicationId` Sakubers |
| Unit ID native/banner/app-open | unit Ijazah yang sekarang | **baru**, jangan pakai unit Ijazah |
| `google-services.json` | yang sekarang | **file sendiri** di `app-sakubers/` |
| Firebase project | `tempat-sambung` (sekarang) | **disarankan project terpisah** |
| Keystore | `release.keystore` sekarang | **upload key baru** |
| `versionCode` | 1 (tidak berubah) | mulai 1 |

Peringatan Remote Config: satu Firebase project berbagi Remote Config untuk semua app
di dalamnya. Kalau Sakubers memakai project `tempat-sambung` yang sama tanpa kondisi
per-app, ia bisa menerima `appOpenAdUnitId`/`nativeAdUnitId` milik Ijazah. Pilihan:

1. **Disarankan:** satu Firebase project per app. Analytics, Crashlytics, dan Remote
   Config terisolasi.
2. Kalau tetap satu project: tambahkan kondisi `App` di Remote Config untuk tiap app,
   atau gunakan key berbeda per app, lalu uji kedua app di device. Jangan mengandalkan
   nilai default yang sama.

`google-services.json` tetap di module app, bukan di core. Plugin `google-services`
dan `crashlytics` hanya dipasang di app.

### 3.9 Signing per app

Pindahkan dari root ke module:

```text
android/app-ijazah/keystore.properties     # ignored
android/app-ijazah/release.keystore        # ignored
android/app-sakubers/keystore.properties   # ignored
android/app-sakubers/release.keystore      # ignored
```

`keystore.properties` module:

```properties
storeFile=release.keystore
storePassword=...
keyAlias=release
keyPassword=...
```

Build script membaca:

```kotlin
val keystorePropertiesFile = project.file("keystore.properties")
val releaseStoreFile = keystoreProperties.getProperty("storeFile")
    ?.let { path -> project.file(path) }
```

Jangan pernah memakai satu keystore untuk dua app. Untuk Sakubers, buat upload key baru
dan simpan di luar repo; Play App Signing tetap menangani signing key distribusi.

### 3.10 R8 / consumer rules

Pindahkan aturan yang berlaku untuk core ke `core/consumer-rules.pro`:

```proguard
-keepattributes *Annotation*
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }
```

`app-*/proguard-rules.pro` boleh kosong atau hanya berisi aturan khusus app. Ini
mencegah aturan yang sama di-copy ke setiap app dan lupa diperbarui.

---

## 4. Fase eksekusi

Setiap fase harus berakhir dengan build hijau dan commit sendiri. Jangan lanjut
kalau ada test merah.

### C0 — Preflight dan baseline (±1 jam)

Tujuan: tahu kondisi awal dan punya titik balik.

```powershell
cd android
git status --short
git tag pre-core-module

.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
.\gradlew.bat :app:connectedDebugAndroidTest   # butuh device/emulator
```

Catat:

- jumlah test lulus/gagal;
- jumlah issue lint;
- path APK debug;
- hasil install update di device (bookmark/riwayat/tema masih ada);
- perilaku iklan dan consent.

Exit criteria: working tree bersih, baseline tercatat, tag dibuat.

### C1 — Scaffold `:core` (±1 jam)

1. Buat folder `core/`, `core/src/main`, `core/src/test`, `core/src/androidTest`.
2. Buat `core/build.gradle.kts` dan `consumer-rules.pro`.
3. Tambah di root `build.gradle.kts`:

   ```kotlin
   id("com.android.library") version "8.9.1" apply false
   ```

4. Update `settings.gradle.kts`:

   ```kotlin
   include(":core")
   include(":app")
   ```

5. Tambah `implementation(project(":core"))` di `app/build.gradle.kts`.
6. Build `:app:assembleDebug` untuk membuktikan core kosong tidak merusak app.

Exit criteria: `:core` ter-compile, `:app` masih hijau, belum ada file dipindah.

Commit: `refactor(core): scaffold empty :core module`.

### C2 — Pindahkan lapisan non-UI (±3–4 jam)

Pindah tanpa mengubah logika:

```powershell
cd android
$core = "core/src/main/java/com/henrisusanto/creativeislandhub"
New-Item -ItemType Directory -Force $core, "core/src/test/java/com/henrisusanto/creativeislandhub", "core/src/androidTest/java/com/henrisusanto/creativeislandhub" | Out-Null

git mv app/src/main/java/com/henrisusanto/creativeislandhub/data $core/data
git mv app/src/main/java/com/henrisusanto/creativeislandhub/viewmodel $core/viewmodel
git mv app/src/main/java/com/henrisusanto/creativeislandhub/ads $core/ads
git mv app/src/main/java/com/henrisusanto/creativeislandhub/analytics $core/analytics
git mv app/src/main/java/com/henrisusanto/creativeislandhub/AppContainer.kt $core/AppContainer.kt
```

Lalu adaptasi:

1. Buat `AppConfig.kt` dan `BaseApplication.kt` di core.
2. `AppContainer` menerima `AppConfig`, bukan `contentUrl: String`.
3. `CreativeIslandHubApplication` di app menjadi subclass `BaseApplication` dan
   mengimplementasikan `createAppConfig()`.
4. `AdsConfig`: hapus `DEFAULT` dan `active()`; pertahankan `TEST` + `merge()`.
5. `AdsRemoteConfig`: `fallback` dari `AppConfig.adsDefaults`.
6. `AnalyticsLogger`: `initialize(context, versionName)`.
7. Import `BuildConfig` di `AdsRemoteConfig` dan `AdManager` diarahkan ke
   `...creativeislandhub.core.BuildConfig`.
8. Pindahkan unit test non-konten:

```powershell
$t = "core/src/test/java/com/henrisusanto/creativeislandhub"
git mv app/src/test/java/com/henrisusanto/creativeislandhub/data/model $t/data/model
git mv app/src/test/java/com/henrisusanto/creativeislandhub/data/repository $t/data/repository
git mv app/src/test/java/com/henrisusanto/creativeislandhub/data/ContentFixtures.kt $t/data/ContentFixtures.kt
git mv app/src/test/java/com/henrisusanto/creativeislandhub/ui $t/ui
git mv app/src/test/java/com/henrisusanto/creativeislandhub/viewmodel $t/viewmodel
```

`DataJsonTest.kt` **tetap di app**. Test ini milik konten app, bukan core.

9. Update `AdsConfigTest` untuk `DEFAULT/active()` yang dihapus.
10. Tambah dependency test di core; pastikan `:core:testDebugUnitTest` dan
    `:app:testDebugUnitTest` hijau.

Exit criteria: `:core:testDebugUnitTest` hijau, `:app:testDebugUnitTest` hijau,
`:app:assembleDebug` hijau, app masih berjalan seperti biasa.

Commit: `refactor(core): move data, ads, and application wiring into :core`.

### C3 — Pindahkan UI dan resource (±4–6 jam)

Ini fase terbesar. Lakukan dalam dua commit kalau diff melewati ±60 file.

1. Pindahkan UI:

```powershell
$core = "core/src/main/java/com/henrisusanto/creativeislandhub"
git mv app/src/main/java/com/henrisusanto/creativeislandhub/ui $core/ui
```

2. Pecah `MainActivity.kt`:

   - `AppNavigation`, `RootNavigationBar`, `NavController.openTab`, dan helper navigasi
     pindah ke `core/.../AppRoot.kt` (package tetap `com.henrisusanto.creativeislandhub`).
   - `installApp` ditambahkan di file yang sama.
   - `MainActivity.kt` di app menjadi ±15 baris seperti §3.7.
   - `ViewModelProviders.kt` pindah ke core dan menerima `AppContainer`.

3. Pindahkan resource:

```powershell
New-Item -ItemType Directory -Force core/src/main/res/values, core/src/main/res/values-night, core/src/main/res/layout, core/src/main/assets | Out-Null
git mv app/src/main/res/layout/item_native_ad.xml core/src/main/res/layout/item_native_ad.xml
git mv app/src/main/res/values-night/colors.xml core/src/main/res/values-night/colors.xml
git mv app/src/main/assets/player.html core/src/main/assets/player.html
```

4. `strings.xml`:

   - Salin seluruh isi ke `core/src/main/res/values/strings.xml`.
   - Hapus `<string name="app_name">` dari file core.
   - Sisakan hanya `app_name` di `app/src/main/res/values/strings.xml`.
   - Jangan memakai `resValue` untuk `app_name`; source set resource app sudah menimpa
     resource library dengan aman.

5. `colors.xml`:

   - Pindahkan `ad_accent`, `ad_on_accent`, `ad_primary_text`, `ad_secondary_text` ke
     `core/src/main/res/values/colors.xml`.
   - Sisakan `purple_500`, `white`, `black` (atau rename menjadi `brand_primary`, dll.)
     di app.
   - File `values-night/colors.xml` yang sudah dipindah ke core hanya berisi `ad_*`.
     Di app, file `values-night/colors.xml` tidak diperlukan lagi dan boleh dihapus;
     `values-night/styles.xml` tetap di app dan memakai warna dari `values/colors.xml`.

6. Ganti import `com.henrisusanto.creativeislandhub.R` menjadi
   `com.henrisusanto.creativeislandhub.core.R` di 9 file UI pada §2.4, lalu tambahkan
   import yang sama di `AppRoot.kt` yang baru. File `MainActivity.kt` di app tidak perlu
   import `R` lagi setelah diringkas.
7. Rename tema:

   - `res/values/styles.xml` dan `values-night/styles.xml` di app:
     `Theme.IjazahGusBaha` → `Theme.App`.
   - `AndroidManifest.xml`: `android:theme="@style/Theme.App"`.
   - `ui/theme/Theme.kt`: `IjazahGusBahaTheme` → `AppTheme`.
   - Update semua instrumented test yang memakai nama itu.
   - `androidTest` belum dipindah; rename import masih di app. Setelah pindah ke core di
     langkah 9, import tetap sama karena package tidak berubah.

8. `SettingsScreen`:

   - Tambah `appName: String` dan `versionName: String` (wajib).
   - Hapus `BuildConfig` dan `R.string.app_name`.
   - Update `SettingsScreenTest` dengan nilai dummy.

9. Pindahkan instrumented test ke core:

```powershell
git mv app/src/androidTest/java/com/henrisusanto/creativeislandhub core/src/androidTest/java/com/henrisusanto/creativeislandhub
```

Tambahkan di `core/build.gradle.kts`:

```kotlin
androidTestImplementation("androidx.test.ext:junit:1.3.0")
androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
androidTestImplementation(platform("androidx.compose:compose-bom:2025.02.00"))
androidTestImplementation("androidx.compose.ui:ui-test-junit4")
debugImplementation("androidx.compose.ui:ui-test-manifest")
```

10. Build dan test:

```powershell
.\gradlew.bat :core:assembleDebug :app:assembleDebug
.\gradlew.bat :core:testDebugUnitTest :app:testDebugUnitTest
.\gradlew.bat :core:lintDebug :app:lintDebug
.\gradlew.bat :core:connectedDebugAndroidTest
```

Exit criteria: semua test hijau, app berjalan, video masih bisa diputar (asset player
ter-merge), tidak ada resource `R` yang salah modul.

Commit: `refactor(core): move shared UI, theme, and resources into :core`.
Commit terpisah bila perlu: `refactor(core): move instrumented tests`.

### C4 — App menjadi pembungkus tipis (±1–2 jam)

1. Pastikan app hanya berisi:
   - `IjazahApplication.kt`
   - `MainActivity.kt`
   - manifest
   - resource brand
   - `google-services.json`
   - signing + proguard
2. Hapus dependency Compose dari app jika app tidak menulis `@Composable`.
   Sisakan `activity-compose` untuk `ComponentActivity`.
3. Hapus `CONTENT_URL` dari `android/gradle.properties`.
4. Hapus fallback URL Sakubers di `app/build.gradle.kts`.
5. Hapus aturan proguard yang sudah pindah ke `consumer-rules.pro`.
6. Verifikasi guard:

```powershell
git grep -n -i "ijazah" -- android/core
git grep -n "BuildConfig.VERSION_NAME\|BuildConfig.CONTENT_URL\|R.string.app_name" -- android/core
git grep -n "IjazahApplication\|CreativeIslandHubApplication" -- android/core
```

Tiga perintah pertama harus menghasilkan **nol baris** (kecuali komentar yang sengaja
menjelaskan migrasi; lebih baik tidak ada). Ini bukti core netral brand.

Exit criteria: `:app` hanya berisi identitas, core tidak tahu nama app.

Commit: `refactor(app): reduce :app to brand wrapper`.

**Titik berhenti C-lite:** kalau belum ada app kedua, berhenti di sini. Struktur
`:core` + `:app` sudah memberi hampir semua manfaat C untuk app berikutnya.

### C5 — Pecah app modules (±2–3 jam)

Prasyarat: C4 hijau dan tidak ada perubahan yang belum di-commit.

1. Rename folder app:

```powershell
cd android
.\gradlew.bat :app:clean
Remove-Item -Recurse -Force app/build -ErrorAction SilentlyContinue

git mv app app-ijazah
# file ignored tidak ikut git mv:
Move-Item app/keystore.properties app-ijazah/keystore.properties
Move-Item app/release.keystore app-ijazah/release.keystore
```

2. Update `settings.gradle.kts` **hanya** untuk `:app-ijazah` dulu:

```kotlin
include(":core")
include(":app-ijazah")
```

`:app-sakubers` ditambahkan setelah foldernya benar-benar ada (langkah 6), supaya
Gradle tidak gagal karena modul yang belum ada.

3. Update `app-ijazah/build.gradle.kts`:
   - `project.file("keystore.properties")`
   - `storeFile=release.keystore`
   - `buildConfigField CONTENT_URL` Ijazah
   - `versionCode = 1`, `versionName = "1.0.0"`
4. Build dan install update:

```powershell
.\gradlew.bat :app-ijazah:assembleDebug
.\gradlew.bat :app-ijazah:installDebug
.\gradlew.bat :app-ijazah:assembleRelease
.\gradlew.bat :app-ijazah:signingReport
```

Pastikan update menimpa app lama, bukan instalasi baru. Bookmark/riwayat/tema harus
tetap ada.

5. Buat `app-sakubers` secara selektif. **Jangan** copy folder `app-ijazah` mentah-mentah.

```powershell
$src = "app-ijazah"
$dst = "app-sakubers"
New-Item -ItemType Directory -Force "$dst/src/main/java/com/henrisusanto/sakubersstory", "$dst/src/main/res/values", "$dst/src/main/res/values-night", "$dst/src/main/res/drawable", "$dst/src/main/res/xml", "$dst/src/main/res/layout" | Out-Null

Copy-Item "$src/build.gradle.kts" "$dst/build.gradle.kts"
Copy-Item "$src/src/main/AndroidManifest.xml" "$dst/src/main/AndroidManifest.xml"
Copy-Item "$src/src/main/java/com/henrisusanto/creativeislandhub/IjazahApplication.kt" "$dst/src/main/java/com/henrisusanto/sakubersstory/SakubersApplication.kt"
Copy-Item "$src/src/main/java/com/henrisusanto/creativeislandhub/MainActivity.kt" "$dst/src/main/java/com/henrisusanto/sakubersstory/MainActivity.kt"
Copy-Item "$src/src/main/res/values/strings.xml" "$dst/src/main/res/values/strings.xml"
Copy-Item "$src/src/main/res/values/colors.xml" "$dst/src/main/res/values/colors.xml"
Copy-Item "$src/src/main/res/values/styles.xml" "$dst/src/main/res/values/styles.xml"
Copy-Item "$src/src/main/res/values-night/styles.xml" "$dst/src/main/res/values-night/styles.xml"
Copy-Item "$src/src/main/res/drawable/ic_launcher.xml" "$dst/src/main/res/drawable/ic_launcher.xml"
Copy-Item "$src/src/main/res/xml/data_extraction_rules.xml" "$dst/src/main/res/xml/data_extraction_rules.xml"
Copy-Item "$src/proguard-rules.pro" "$dst/proguard-rules.pro"
```

`values-night/colors.xml` tidak dicopy karena warna iklan sudah pindah ke core.

Yang **tidak** boleh dicopy:

- `build/`, `.gradle/`, `local.properties`
- `keystore.properties`, `*.keystore`
- `google-services.json` (harus file Firebase Sakubers sendiri)
- `src/test/` dan `src/androidTest/` (test ada di core)
- isi `proguard-rules.pro` lama; file-nya boleh dicopy tetapi kosongkan karena aturan
  utama sudah pindah ke `consumer-rules.pro` di core

6. Edit `app-sakubers`:

   - `namespace` dan package class: `com.henrisusanto.sakubersstory`
   - `applicationId`: tentukan unik, mis. `com.henrisusanto.sakubersstory`
   - `buildConfigField CONTENT_URL`: repo Sakubers
   - `app_name`: `Sakubers Story`
   - icon, warna, `Theme.App`
   - AdMob App ID + unit ID Sakubers
   - `google-services.json` Sakubers
   - `versionCode = 1`, `versionName = "1.0.0"`

   Ganti deklarasi `package` di `SakubersApplication.kt` dan `MainActivity.kt` menjadi
   `com.henrisusanto.sakubersstory`, ganti nama class `IjazahApplication` menjadi
   `SakubersApplication`, dan ubah cast di `MainActivity` menjadi
   `(application as SakubersApplication)`. Tambahkan import yang diperlukan:

   ```kotlin
   import com.henrisusanto.creativeislandhub.AppConfig
   import com.henrisusanto.creativeislandhub.BaseApplication
   import com.henrisusanto.creativeislandhub.installApp
   import com.henrisusanto.creativeislandhub.data.model.AdsConfig
   ```

   Setelah folder dan `build.gradle.kts` ada, tambahkan modul ke `settings.gradle.kts`:

   ```kotlin
   include(":core")
   include(":app-ijazah")
   include(":app-sakubers")
   ```

7. Manifest Sakubers:

```xml
<application
    android:name=".SakubersApplication"
    android:label="@string/app_name"
    android:icon="@drawable/ic_launcher"
    android:theme="@style/Theme.App"
    ...>
    <activity android:name=".MainActivity" ...>
```

Pastikan class `SakubersApplication` dan `MainActivity` berada di package yang sama
dengan `namespace`, supaya `.NamaClass` di manifest resolve.

8. Build keduanya:

```powershell
.\gradlew.bat :app-ijazah:assembleDebug :app-sakubers:assembleDebug
.\gradlew.bat :app-ijazah:testDebugUnitTest :app-sakubers:testDebugUnitTest
.\gradlew.bat :app-ijazah:lintDebug :app-sakubers:lintDebug
```

9. Pasang dua-duanya di device:

```powershell
.\gradlew.bat :app-ijazah:installDebug
.\gradlew.bat :app-sakubers:installDebug
```

Keduanya harus muncul sebagai dua app terpisah, dengan nama dan konten masing-masing.

Exit criteria: dua APK debug terpasang berdampingan, tidak saling menimpa, konten tidak
tertukar, iklan memakai unit ID masing-masing.

Commit: `refactor(app): split :app-ijazah and add :app-sakubers skeleton`.

### C6 — Verifikasi akhir dan dokumentasi (±2–3 jam)

1. Jalankan seluruh test dan lint:

```powershell
.\gradlew.bat :core:testDebugUnitTest :app-ijazah:testDebugUnitTest :app-sakubers:testDebugUnitTest
.\gradlew.bat :core:lintDebug :app-ijazah:lintDebug :app-sakubers:lintDebug
.\gradlew.bat :core:connectedDebugAndroidTest
```

2. Jalankan QA manual §5.2.
3. Build release Ijazah dan bandingkan signing/version:

```powershell
.\gradlew.bat :app-ijazah:bundleRelease
.\gradlew.bat :app-ijazah:signingReport
```

4. Update dokumentasi:
   - `REUSE_APP.md` §6 registry (applicationId, repo konten, status).
   - `REUSE_APP.md` §8: tandai C sudah dieksekusi atau tunjukkan dokumen ini.
   - `README.md`: layout modul dan perintah build baru.
   - `WORKLOG.md` / `EXECUTION_PLAN.md`: catat refactor dan hasil verifikasi.

Commit: `docs: record core module migration`.

---

## 5. Verifikasi

### 5.1 Guard otomatis

```powershell
# Core tidak boleh tahu brand
git grep -n -i "ijazah" -- android/core
git grep -n "sakubers" -- android/core

# Core tidak boleh membaca identitas app
git grep -n "BuildConfig.VERSION_NAME\|BuildConfig.CONTENT_URL\|R.string.app_name" -- android/core
git grep -n "IjazahApplication\|SakubersApplication\|CreativeIslandHubApplication" -- android/core

# App tidak boleh menyimpan logika bersama
git grep -n "class ContentRepository\|class GalleryViewModel\|fun GalleryScreen" -- android/app-ijazah android/app-sakubers
```

Semua perintah di atas harus nol baris. `com.henrisusanto.creativeislandhub` boleh muncul
di core (nama package + import `core.R`), tetapi bukan nama app/applicationId.

Cek resource APK:

```powershell
tar -tf app-ijazah/build/outputs/apk/debug/app-ijazah-debug.apk | Select-String "assets/player.html"
tar -tf app-sakubers/build/outputs/apk/debug/app-sakubers-debug.apk | Select-String "assets/player.html"
```

### 5.2 QA manual (wajib, karena refactor)

| # | Skenario | Ekspektasi |
|---|---|---|
| 1 | Install update Ijazah di atas versi lama | Menimpa app lama; bookmark, riwayat, tema tetap |
| 2 | Buka galeri | 5 galeri (atau sesuai `data.json`), judul/thumbnail sama |
| 3 | Pencarian | Filter berjalan, tidak ada perubahan teks |
| 4 | Buka playlist | Banner tampil, jumlah video benar |
| 5 | Putar video | Player, next/prev, resume, tombol YouTube berjalan |
| 6 | Favorit | Tambah/hapus, daftar Favorit, video hilang tertangani |
| 7 | Pengaturan | Nama app + versi benar, 3 mode tema, privacy policy |
| 8 | Consent (debug EEA) | Form muncul; tidak ada ad request sebelum consent |
| 9 | Native ad di Galeri | Tampil di slot yang sama; app tanpa iklan tetap aman |
| 10 | App Open ad | Hanya di Galeri/Favorit, tidak setiap resume |
| 11 | Mode pesawat | Konten cache + banner offline |
| 12 | Rotasi/back | State dan navigasi tidak berubah |
| 13 | Install Sakubers | Muncul sebagai app terpisah, konten Sakubers, bukan konten Ijazah |
| 14 | Iklan Sakubers | Memakai unit ID Sakubers, bukan Ijazah |

### 5.3 Bukti rilis

- `:app-ijazah:signingReport` menunjukkan sertifikat yang sama dengan versi live.
- `versionCode` Ijazah masih 1; `versionName` masih `1.0.0`.
- AAB Ijazah bisa di-upload ke listing yang sama tanpa penolakan signature.
- Sakubers belum di-upload sampai `applicationId`, AdMob, Firebase, keystore, dan listing
  siap. Jangan upload app setengah jadi.

---

## 6. Rollback

1. Sebelum mulai: `git tag pre-core-module`.
2. Kerjakan di branch `refactor/core-module`, bukan langsung di main.
3. Satu fase = satu commit. Kalau C3 gagal, revert hanya commit C3; C1–C2 tetap berguna.
4. Gunakan `git mv` agar history file terbaca sebagai rename, bukan hapus + tambah.
5. Tidak ada migrasi data pengguna. `applicationId` dan nama SharedPreferences tidak
   berubah, jadi tidak ada rollback data.
6. Kalau rename `app → app-ijazah` bermasalah, `git mv app-ijazah app` dan kembalikan
   `settings.gradle.kts`; signing key tetap sama.
7. Jangan menghapus tag/branch sampai build release Ijazah berhasil dan diuji di device.

Titik balik aman:

- Setelah C2: core berisi data + wiring; app masih utuh. Bisa berhenti dan tetap valid.
- Setelah C4: `:core` + `:app` (C-lite). Bisa berhenti sebelum membuat app kedua.
- Setelah C5: dua app module. Kalau Sakubers bermasalah, hapus `:app-sakubers` dari
  `settings.gradle.kts`; Ijazah tidak terpengaruh.

---

## 7. Risiko dan mitigasi

| Risiko | Akibat | Mitigasi |
|---|---|---|
| `R` core tidak ter-import | Compile error puluhan file | Ganti import `...creativeislandhub.R` → `...core.R` di 9 file UI + `AppRoot.kt` dalam satu commit |
| String core tertinggal di app | Runtime crash `Resources.NotFoundException` | Pindahkan seluruh `strings.xml` minus `app_name`; uji semua layar |
| `BuildConfig.VERSION_NAME` dibaca di core | Versi app menampilkan versi library | Inject `versionName` lewat `AppConfig`; guard grep |
| `AdsConfig.DEFAULT` ikut ke core | Sakubers memakai unit ID Ijazah | Hapus `DEFAULT`/`active()`; ad ID hanya di app |
| Remote Config satu project | Ad unit ID/analytics tercampur | Firebase project per app, atau kondisi `App` di Remote Config |
| `applicationId` Sakubers sama | Update saling menimpa / listing ditolak | Tentukan unik sebelum upload pertama; jangan ubah setelahnya |
| Keystore ikut ter-copy | Upload key bocor | Copy selektif; `*.keystore` dan `keystore.properties` ignored |
| Rename folder memutus signing | Release build tidak menemukan keystore | Pindahkan file ignored manual; `project.file(...)`; uji `signingReport` |
| `google-services.json` salah module | Build gagal / Firebase salah project | Satu file per app, package harus cocok dengan `applicationId` |
| `consumer-rules` lupa | Rilis crash karena R8 menghapus bridge WebView/ads | `consumerProguardFiles` + uji release, bukan hanya debug |
| Test tidak ikut pindah | Test lama tidak jalan tanpa error | Pindahkan per folder; bandingkan jumlah test baseline vs akhir |
| `DataJsonTest` ikut ke core | Core mengunci katalog Ijazah | Test tetap di app; pindahkan ke `app-ijazah` saat rename |
| `androidTest` library butuh activity | `createComposeRule`/`createAndroidComposeRule` gagal | `debugImplementation("androidx.compose.ui:ui-test-manifest")` di core |
| App module masih pakai Compose | Build error setelah plugin dihapus | MainActivity tipis tanpa `@Composable`; atau pertahankan plugin bila perlu |
| Resource iklan pindah tanpa warna | Layout native ad gagal inflate | Pindahkan `ad_*` colors ke core, termasuk `values-night` |
| `player.html` tidak ter-merge | Video tidak bisa diputar | Cek isi APK; asset library harus ada di `/assets/player.html` |
| Dua app dianggap duplikat Play | Listing ditolak | Bedakan positioning, branding, dan minimal satu UX/fitur khas |

---

## 8. Definition of Done

- [ ] `:core` tidak mengimpor class app dan tidak menyebut `ijazah`/`sakubers`.
- [ ] `:core` tidak membaca `BuildConfig.CONTENT_URL`, `BuildConfig.VERSION_NAME`,
      atau `R.string.app_name`.
- [ ] `:core:testDebugUnitTest`, `:app-ijazah:testDebugUnitTest`, dan
      `:app-sakubers:testDebugUnitTest` hijau.
- [ ] `:core:lintDebug`, `:app-ijazah:lintDebug`, `:app-sakubers:lintDebug` tidak
      menambah error baru dibanding baseline.
- [ ] `:core:connectedDebugAndroidTest` hijau di device/emulator.
- [ ] Ijazah debug terpasang sebagai update, bukan app baru; data pengguna tetap.
- [ ] Ijazah release ditandatangani key yang sama; `versionCode`/`versionName` tidak berubah.
- [ ] Sakubers debug terpasang berdampingan dengan Ijazah.
- [ ] Sakubers menampilkan konten Sakubers, nama/icon/iklan sendiri.
- [ ] `assets/player.html` ada di kedua APK.
- [ ] `AdsConfig` tidak lagi berisi unit ID Ijazah.
- [ ] Firebase/AdMob/keystore per app sudah dipisah atau diberi kondisi yang diuji.
- [ ] `REUSE_APP.md`, `README.md`, dan `WORKLOG.md` diperbarui.
- [ ] Tag `pre-core-module` tetap ada sampai rilis Ijazah berikutnya aman.

---

## 9. Keputusan manusia sebelum C5

Ini tidak menghalangi C1–C4, tetapi harus selesai sebelum app kedua dirilis:

| Keputusan | Rekomendasi |
|---|---|
| Firebase per app atau satu project? | Project terpisah per app |
| `applicationId` Sakubers | `com.henrisusanto.sakubersstory`, dikunci sebelum upload |
| Nama app/listing | `Sakubers Story`, positioning berbeda dari Ijazah |
| Keystore Sakubers | Upload key baru, disimpan di luar repo |
| AdMob Sakubers | App + unit ID baru, terikat `applicationId` |
| Icon/warna Sakubers | Icon sendiri; warna brand boleh berbeda |
| Apakah `:app` langsung di-rename? | Ya, sebelum `app-sakubers` dibuat, dalam commit terpisah |

---

## 10. Lampiran — urutan commit yang disarankan

```text
1. refactor(core): scaffold empty :core module
2. refactor(core): move data, ads, and application wiring into :core
3. refactor(core): move shared UI, theme, and resources into :core
4. refactor(core): move instrumented tests and neutralize app references
5. refactor(app): reduce :app to brand wrapper
6. refactor(app): rename :app to :app-ijazah
7. feat(app): add :app-sakubers skeleton with its own identity
8. test: verify behavior parity and release signing
9. docs: record core module migration
```

Kalau satu commit melewati ±60 file, pecah lagi. Commit yang terlalu besar membuat
rollback dan review tidak berguna.
