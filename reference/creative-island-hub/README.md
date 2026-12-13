# Reference — implementasi AdMob dari `creative-island-hub`

Folder ini **bukan source code aplikasi**. Isinya salinan file dari project
`../creative-island-hub` (laptop lama) supaya eksekusi di laptop lain tidak
bergantung pada project tersebut. Gradle **tidak** meng-compile folder ini.

Package name kedua project sama (`com.henrisusanto.creativeislandhub`), jadi file
`.kt` di sini bisa disalin apa adanya ke `android/app/src/main/java/...` tanpa
mengubah `package`/import. Yang perlu disesuaikan hanya bagian Firebase & DI.

## Isi folder

| File | Kegunaan untuk Ijazah Gus Baha |
|---|---|
| `AdManager.kt` | Referensi UMP consent + `MobileAds.initialize()` + banner/native/rewarded/interstitial. **Pangkas**: ambil `requestConsentAndInit`, `initializeMobileAds`, `loadNativeAd`, dan logging revenue. Rewarded/interstitial tidak dipakai di rilis ini. |
| `AppOpenAdManager.kt` | Bisa dipakai hampir apa adanya (frequency cap, expiry 4 jam, lifecycle callbacks). **Ubah `FREQUENCY_CAP_MS` dari 4 jam → 2 jam** (TD-27); `AD_TIMEOUT_MS` tetap 4 jam. |
| `AdsConfig.kt` | Model config + `DEFAULT` (ID production). Salin, lalu tambahkan pemilihan test ID saat `BuildConfig.DEBUG`. |
| `BannerAdView.kt` | Banner anchored adaptive untuk Compose. Salin, sesuaikan pemanggilan analytics. |
| `NativeAdCard.kt` | Native ad card untuk **Galeri**. Perlu adaptasi (lihat bawah). |
| `item_native_ad.xml` | Layout native. Perlu adaptasi (lihat bawah). |
| `AnalyticsLogger.kt` | Referensi event analytics + Crashlytics. Pangkas sesuai daftar event di `EXECUTION_PLAN.md`. |
| `RemoteDataSource.kt` | Hanya bagian `getAdsConfig()` yang relevan (Remote Config + fallback). Bagian `getIslands()` abaikan. |

## Adaptasi native ad (Galeri)

`NativeAdCard.kt` + `item_native_ad.xml` **jangan disalin apa adanya**. Yang harus diubah:

1. **Grid, bukan list.** `GalleryScreen` memakai `LazyVerticalGrid(2 kolom)`. Native card harus
   jadi item dengan `span = { GridItemSpan(maxLineSpan) }` (satu baris penuh), kalau tidak
   kartunya hanya selebar satu kolom.
2. **Aturan density di `EXECUTION_PLAN.md` §12.2**: hanya tampil kalau item ≥ 6, setelah baris
   ke-2, lalu setiap 6 item, tidak di item terakhir.
3. **`item_native_ad.xml` masih hardcoded**:
   - teks `"Ad"` → `@string/ad_label` dengan nilai **"Iklan"**;
   - `contentDescription="Ad Icon"` → string resource;
   - warna `#4ECCA3` / `#888888` → `?attr/colorPrimary` / `?attr/colorOnSurfaceVariant` atau
     warna tema, supaya tidak tabrak dark mode;
   - `MediaView` tinggi tetap `180dp`; di kartu full-width sebaiknya pakai aspect ratio
     (mis. 16:9) supaya tidak terlalu tinggi di layar kecil.
4. **Tidak ada placeholder saat gagal load**: `NativeAdCard` `return` sebelum render. Itu benar
   (tidak ada lubang layout), tapi pastikan item grid-nya juga tidak menyisakan tinggi.
5. **Destroy**: `DisposableEffect` sudah memanggil `destroy()`. Pastikan juga `destroy()` saat
   `LazyVerticalGrid` membuang item karena scroll (Compose akan dispose → aman).
6. `bindNativeAd` memakai `Button` untuk CTA; `NativeAdView` mewajibkan `headline`, `mediaView`,
   dan `callToActionView` terisi. Jangan hapus binding itu.


## Snippet yang tidak ada di file .kt

### `android/app/build.gradle.kts`

```kotlin
plugins {
    // ... plugin yang sudah ada
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

android {
    defaultConfig {
        // ...
        manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713" // TEST
    }
    buildTypes {
        debug {
            manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713" // TEST
        }
        release {
            manifestPlaceholders["admobAppId"] = "ca-app-pub-3360913653749022~3924794879" // PRODUCTION
        }
    }
}

dependencies {
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("com.google.android.ump:user-messaging-platform:3.1.0")
    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-config")
    implementation("com.google.firebase:firebase-crashlytics")
}
```

Plugin version (root `android/build.gradle.kts`):

```kotlin
id("com.google.gms.google-services") version "4.4.2" apply false
id("com.google.firebase.crashlytics") version "3.0.2" apply false
```

### `AndroidManifest.xml`

```xml
<uses-permission android:name="com.google.android.gms.permission.AD_ID" />

<application ...>
    <meta-data
        android:name="com.google.android.gms.ads.APPLICATION_ID"
        android:value="${admobAppId}" />

    <meta-data
        android:name="google_analytics_automatic_screen_reporting_enabled"
        android:value="false" />

    <!-- Hanya tambahkan kalau manifest merger melaporkan bentrok AdServices -->
    <property
        android:name="android.adservices.AD_SERVICES_CONFIG"
        android:resource="@xml/gma_ad_services_config"
        tools:replace="android:resource" />
</application>
```

`res/xml/gma_ad_services_config.xml` tidak perlu dibuat — file itu berasal dari AAR
`play-services-ads`.

### `proguard-rules.pro`

```
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }
```

### Firebase Remote Config (hanya config iklan)

Key yang dipakai (camelCase saja, tanpa alias snake_case):

`isAdsEnabled`, `appOpenAdUnitId`, `bannerAdUnitId`, `interstitialAdUnitId`,
`rewardedAdUnitId`, `nativeAdUnitId`.

Minimum fetch interval: `0` saat debug, `3600` saat release. Gagal fetch/parse →
pakai `AdsConfig.DEFAULT`, jangan crash. Portable version dari logika ini ada di
`RemoteDataSource.kt` (`getAdsConfig`).

### Catatan versi

Versi dependency di atas adalah versi yang terbukti jalan di `creative-island-hub`
(minSdk 26). App ini minSdk 24; Google Mobile Ads 23.6.0 masih mendukung minSdk 24.
Kalau Gradle mengeluh soal versi, naikkan Firebase BOM / ads SDK secukupnya dan
catat di `EXECUTION_PLAN.md` bagian TECHNICAL_DECISIONS.
