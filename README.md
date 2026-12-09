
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
  "galleries": [
    {
      "id": "dangdut-koplo",
      "title": "Dangdut Koplo",
      "thumbnail": "https://example.com/thumbnail.jpg",
      "videos": [
        {
          "id": "video-001",
          "title": "Video Title 1",
          "youtubeUrl": "https://www.youtube.com/watch?v=VIDEO_ID_1"
        },
        {
          "id": "video-002",
          "title": "Video Title 2",
          "youtubeUrl": "https://www.youtube.com/watch?v=VIDEO_ID_2"
        }
      ]
    }
  ]
}
```

### JSON Responsibilities

| Field | Description |
|---|---|
| `id` | Unique gallery identifier |
| `title` | Gallery title |
| `thumbnail` | Gallery thumbnail URL |
| `videos` | List of videos in the gallery |
| `youtubeUrl` | YouTube video URL |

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

Set the GitHub Raw JSON URL in the application configuration.

```kotlin
const val CONTENT_URL =
    "https://raw.githubusercontent.com/susantohenri/ijazah-gus-baha/main/data.json"
```

## Requirements

- Android device running a supported Android version.
- Internet connection.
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
- Offline playback.
- Background audio playback.
- Push notifications.
- Advertising and monetization.
- Admin dashboard.
- Backend infrastructure.

## License

For project development and educational purposes. YouTube content remains the property of its respective owners.
```
