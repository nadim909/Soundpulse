# SoundPulse

**SoundPulse** is a modern Android Hi-Fi music player and streaming app built with **Kotlin** and **Jetpack Compose**, developed by **Nadim Hawladar**. It combines local device audio playback, YouTube Music streaming, studio DSP audio controls, synced lyrics, Bluetooth telemetry, and optional cloud sync in a smooth Material Design 3 interface.

---

## Features

- **Local Music Library & Folder Browser**
  - Automatically scans on-device audio files and supports zero-permission file import via Android's Storage Access Framework (`OpenDocument`).
  - Browse all songs or switch to Folder view, filter by genre or offline availability, and sort by recently added, title, artist, or duration.

- **YouTube Music Search & Direct Link Playback**
  - Search YouTube tracks and browse trending music via the YouTube Data API v3.
  - Paste or share any `youtube.com`, `youtu.be`, `music.youtube.com`, or Shorts link directly into SoundPulse—or open links straight from Android's share sheet and `ACTION_VIEW` intents.
  - Supports Google Assistant `MEDIA_PLAY_FROM_SEARCH` voice playback (`"Hey Google, play ... on SoundPulse"`) and quick voice search in the Search tab.

- **Hi-Fi Audio Engine & Studio Controls**
  - Powered by **AndroidX Media3 (ExoPlayer + MediaSession)** with background playback, notification controls, and a Home Screen widget.
  - Built-in **5-Band Equalizer** with presets, Bass Boost, and Virtualizer.
  - Adjustable playback speed (`0.75x` – `2.0x`), crossfade, gapless playback, drag-and-reorder queue manager, sleep timer, and a modern glassmorphic player action dock.

- **Real-Time Synced Lyrics**
  - Time-synced LRC lyrics view with active line highlighting, timestamp tap-to-seek, lyric offset adjustment, and manual lyrics search/matching.

- **Bluetooth & Audio Output Telemetry**
  - Live connected device indicator (Phone Speaker, Wired Headset, USB Audio, Bluetooth), Bluetooth battery percentage badge, quick output switcher, and automatic pause on Bluetooth disconnect.

- **Theme Studio & Bilingual UI**
  - Multiple curated themes with smooth spring animations and live waveform visualizers.
  - Full **English** and **Bangla** language support.

- **Guest Mode & Cloud Sync**
  - Works out of the box in offline/local Guest mode using Room & DataStore.
  - Optional **Google Sign-In** (Jetpack Credential Manager + Firebase Auth) to sync playlists, liked songs, listening history, and audio preferences via Cloud Firestore.
  - Built-in in-app release update notifications backed by Firestore (`app_releases/latest`).

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose, Material Design 3, Navigation Compose
- **Audio & Media:** AndroidX Media3 (`media3-exoplayer`, `media3-session`)
- **Local Persistence:** Room (with KSP), Jetpack DataStore Preferences
- **Networking & Images:** OkHttp, Coil Compose
- **Cloud & Auth:** Firebase Authentication, Cloud Firestore, Firebase Analytics, Jetpack Credential Manager
- **Build & Config:** Gradle Kotlin DSL, Version Catalog (`libs.versions.toml`), Secrets Gradle Plugin

---

## Project Setup

1. **Clone the repository**
   ```bash
   git clone https://github.com/<your-username>/<your-repo>.git
   cd <your-repo>
   Configure API Keys
2. Create a .env file in the project root (refer to .env.example):
3. Configure Firebase (Optional for Cloud Sync & Analytics)
Add your google-services.json file inside the app/ directory.
4. Build & Run
Open the project in Android Studio (AGP 9.1+, Min SDK 24 / Target SDK 36) or build via Gradle:./gradlew assembleDebug

## Privacy & Permissions

Local music files stay on your device and are never uploaded.
Zero ads and no third-party ad tracking.
Runtime permissions (READ_MEDIA_AUDIO / READ_EXTERNAL_STORAGE, BLUETOOTH_CONNECT, POST_NOTIFICATIONS) are requested only for their corresponding features.
Developer
Author: Nadim Hawladar
Contact: nadimhowladar909@gmail.com
Package ID: com.aistudio.soundpulse.mzkvqr
