# SoundPulse Windows Desktop

Standalone Kotlin + Compose Multiplatform Desktop project for **SoundPulse**, built separately from the root Android Gradle project so both Android APK builds and Windows desktop installer builds work independently.

## Features
- Local music folder scanning (`.mp3`, `.wav`, `.flac`, `.m4a`, `.ogg`, `.aac`, `.opus`) with open-in-default-player support
- Artists grouping and drill-down view
- YouTube Data API v3 song search, playlist search, and playlist track browsing
- Saved YouTube playlists persisted locally in `~/.soundpulse/playlists.json`
- LRCLIB synced and plain lyrics lookup
- Settings view for configuring the YouTube API key at runtime (optional override over build-time config)

## GitHub Actions Setup
The workflow at `.github/workflows/build-windows.yml` runs on `windows-latest` whenever files inside `windows-desktop/` or the workflow itself change, or when triggered manually from the **Actions** tab (**Build SoundPulse Windows** → **Run workflow**).

### Optional Repository Secret
To enable YouTube song and playlist search out of the box in packaged installers:
1. Open your GitHub repository **Settings** → **Secrets and variables** → **Actions**.
2. Add a repository secret named `YOUTUBE_API_KEY` with your YouTube Data API v3 key.
3. Re-run **Build SoundPulse Windows**.

You can also paste a YouTube API key directly in the app's **Settings** screen after installing.

### Downloading the Installers
After the workflow completes, download either:
- The **SoundPulse-Windows-Installers** artifact from the workflow run, or
- The `.exe` / `.msi` files attached to the `latest-windows` GitHub Release.

## Local Build (Windows, JDK 21)
```powershell
cd windows-desktop
$env:YOUTUBE_API_KEY = "your-api-key-if-desired"
gradle packageExe packageMsi --no-daemon
```
Outputs are created in `windows-desktop/build/compose/binaries/main/exe/` and `windows-desktop/build/compose/binaries/main/msi/`.
