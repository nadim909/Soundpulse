SoundPulse developed by Nadim Hawladar:

- Local Audio & Storage: Scans and plays music stored on the device without uploading personal audio files.
- Account & Cloud Sync: Supports Guest/Local mode or Firebase sync for playlists, liked tracks, history, and settings with Google sign-in.
- Analytics: Firebase Analytics tracks aggregate app usage; installation telemetry is stored in Firestore.
- Updates: The app watches the Firestore `app_releases/latest` document and sends update notifications.
- Privacy: No ads and no sale of personal data to third-party advertisers.

## Firebase setup

1. Add the Android app package `com.aistudio.soundpulse.mzkvqr` to the Firebase project.
2. Enable Google sign-in in Firebase Authentication.
3. Download `google-services.json` and place it at `app/google-services.json`.
4. Add both SHA-1 and SHA-256 signing certificates to the Firebase Android app configuration.
5. Enable Analytics and install/configure the release according to Google Play requirements.
