
# Ijazah Gus Baha

Android application for browsing curated YouTube video collections managed remotely through a JSON file hosted on GitHub Raw.

## Overview

YouTube Gallery allows users to browse video galleries, select a collection, and play its videos directly inside the application.

All gallery content is managed remotely. Adding, editing, or removing videos does not require an application update.

## Features (MVP)

- Fetch gallery data from GitHub Raw JSON.
- Display galleries with thumbnails and titles.
- Display videos belonging to a selected gallery.
- Play videos using the official YouTube IFrame Player API.
- Basic playback navigation:
  - Play
  - Next video
  - Previous video
- Loading and error states.
- Offline catalog fallback: the last successful JSON payload is shown with an "offline" banner.

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose
- **Platform:** Android Native
- **Video Player:** YouTube IFrame Player API
- **Content Source:** GitHub Raw JSON
- **Architecture:** Simple MVVM

## Content Management

Gallery data is stored in a JSON file hosted in a public GitHub repository.

Example:

```json
{
  "version": 1,
  "updatedAt": "2026-12-09",
  "galleries": [
    {
      "id": "rezeki-kerja-kehidupan",
      "title": "Rezeki, Kerja & Kehidupan",
      "thumbnail": "https://i.ytimg.com/vi/25O9SeZcbJg/hqdefault.jpg",
      "videos": [
        {
          "id": "25O9SeZcbJg",
          "title": "Gus Baha kalau rezeki sudah diatur kenapa harus kerja?",
          "youtubeUrl": "https://www.youtube.com/watch?v=25O9SeZcbJg",
          "durationSeconds": 54
        },
        {
          "id": "y1qqtzV8oVk",
          "title": "Kemuliaan Orang yang Bekerja Keras!",
          "youtubeUrl": "https://www.youtube.com/watch?v=y1qqtzV8oVk",
          "durationSeconds": 62
        }
      ]
    }
  ]
}
```

### JSON Responsibilities

| Field | Required | Description |
|---|---|---|
| `version` | yes | Schema version. The app rejects versions newer than it supports. |
| `updatedAt` | no | ISO date for content bookkeeping. |
| `id` (gallery) | yes | Stable slug. Do not change it when editing the title. |
| `title` (gallery) | yes | Gallery title. |
| `thumbnail` (gallery) | no | Gallery thumbnail URL. Falls back to the first video thumbnail. |
| `videos` | yes | List of videos in the gallery. |
| `id` (video) | yes | YouTube video ID (11 characters), not an arbitrary slug. |
| `youtubeUrl` | yes | YouTube watch, `youtu.be`, embed, or shorts URL. |
| `durationSeconds` | no | Display-only duration; playback does not depend on it. |

## Application Flow

1. Application fetches the JSON file.
2. Application displays available galleries.
3. User selects a gallery.
4. Application displays its video list.
5. User selects a video.
6. Video plays inside the application.
7. User can navigate to the next or previous video.

## Project Structure

Aplikasi Android berada di folder `android/`, sedangkan `data.json` berada di root repo.

```text
android/
└── app/
    └── src/main/java/com/henrisusanto/creativeislandhub/
        ├── data/
        │   ├── model/
        │   ├── remote/
        │   └── repository/
        ├── ui/
        │   ├── gallery/
        │   ├── playlist/
        │   └── player/
        ├── viewmodel/
        └── MainActivity.kt
```

## Configuration

Set the GitHub Raw JSON URL in `android/gradle.properties`:

```properties
CONTENT_URL=https://raw.githubusercontent.com/susantohenri/ijazah-gus-baha/main/data.json
```

Gradle exposes it as `BuildConfig.CONTENT_URL`:

```kotlin
buildConfigField("String", "CONTENT_URL", "\"$contentUrl\"")
```

The app always attempts a network load first. When the request fails, the last
successfully parsed payload is read from app-private storage and shown with an
offline banner.

## Build & Test

Requirements:

- JDK 17 or 21 (Gradle 8.11.1 does not support JDK 25).
- Android SDK 36.

```bash
cd android
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
./gradlew connectedDebugAndroidTest   # requires a booted device/emulator
```

CI runs unit tests, lint, and debug/release assembly with JDK 21 on every push
that touches `android/` or the workflow file.

## Requirements

- Android device running a supported Android version.
- Internet connection for fresh content; the last catalog is available offline.
- Publicly accessible GitHub Raw JSON URL.
- YouTube video IDs accessible through the official YouTube player.

## YouTube Playback Compliance

The application must use an officially supported YouTube playback integration.

- Do not download or extract YouTube video streams.
- Do not bypass YouTube advertisements.
- Preserve required YouTube branding and player controls.
- Follow YouTube API Services Terms of Service and Developer Policies.
- Respect video embedding restrictions configured by video owners.

## Out of Scope (MVP)

- User accounts and authentication.
- Favorites and watch history.
- Offline video playback (the catalog JSON is cached, but videos still need a connection).
- Background audio playback.
- Push notifications.
- Advertising and monetization.
- Admin dashboard.
- Backend infrastructure.

## License

For project development and educational purposes. YouTube content remains the property of its respective owners.
```
