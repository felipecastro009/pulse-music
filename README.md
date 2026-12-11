<p align="center">
  <img src="docs/assets/pulse-icon.png" alt="Pulse Music icon" width="88" height="88" />
</p>

<h1 align="center">Pulse Music</h1>

<p align="center">
  A native Android player for YouTube Music and podcasts, built with Kotlin, Jetpack Compose, and Media3.
</p>

<p align="center">
  <a href="https://github.com/felipecastro009/pulse-music/releases/download/v1.0.0-beta.4/pulse-music-v1.0.0-beta.4.apk"><strong>Download the Android APK</strong></a>
  &nbsp;·&nbsp;
  <a href="https://github.com/felipecastro009/pulse-music/releases/tag/v1.0.0-beta.4">Release notes</a>
  &nbsp;·&nbsp;
  Android 8.0 or later
</p>

<p align="center">
  <img src="docs/assets/screen-home.png" alt="Pulse Music Home in English, showing listening history and music shelves" width="235" />
  &nbsp;
  <img src="docs/assets/screen-player.png" alt="Pulse Music player in English, showing artwork, progress, and playback controls" width="235" />
  &nbsp;
  <img src="docs/assets/screen-search.png" alt="Pulse Music Search in English, with genre and mood suggestions" width="235" />
</p>

## Install and sign in

1. Download [Pulse Music v1.0.0-beta.4](https://github.com/felipecastro009/pulse-music/releases/download/v1.0.0-beta.4/pulse-music-v1.0.0-beta.4.apk) from GitHub Releases. You can verify the file with the [SHA-256 checksum](https://github.com/felipecastro009/pulse-music/releases/download/v1.0.0-beta.4/pulse-music-v1.0.0-beta.4.apk.sha256).
2. Open the APK on your Android device. If Android asks, allow installs from the app you used to open the file.
3. To connect YouTube Music, select **Connect Google account** during setup or open **Settings → YouTube Music account → Sign in with Google**. Complete the sign-in on the Google page shown in Pulse Music. You can also use the app without an account.

Signing in makes your YouTube Music library available in Pulse Music and lets you save music to your account. Your session is stored on the device. To disconnect it, open **Settings → YouTube Music account → Sign out**.

## What you can do

- **Listen to music.** Search for songs, albums, artists, and playlists. Use the queue and synced lyrics, switch supported tracks between audio and video, and adjust audio quality, equalizer, or volume normalization.
- **Follow podcasts.** Browse the dedicated Podcasts tab, follow shows, resume episodes, and change playback speed.
- **Make the library your own.** Save favorites, create local playlists, and download supported tracks for offline listening.
- **Set up the app for your device.** Choose a light or dark theme, adjust the player’s artwork layout, and use any of 32 interface languages. Arabic, Persian, Hebrew, and Urdu use right-to-left navigation. Pulse Music respects Android’s reduced-motion setting.

I built Pulse Music to make browsing a catalog and playing something feel like parts of the same app. The interface uses artwork-based color in the player, a compact mini player, and a home feed you can reorder.

## Beta feedback

Pulse Music uses an unofficial YouTube Music integration. Changes on YouTube Music can affect sign-in, catalog availability, or playback. If you hit a problem, [open an issue](https://github.com/felipecastro009/pulse-music/issues) with your device model, Android version, Pulse Music version, and steps to reproduce it. Keep account details and session data out of the report.

## Build from source

Use JDK 17 or later and install Android SDK Platform 37 and Build Tools 37.0.0. Android Studio is optional when using the Gradle wrapper.

```bash
git clone https://github.com/felipecastro009/pulse-music.git
cd pulse-music
./gradlew testDebugUnitTest assembleRelease
```

The release APK is at `app/build/outputs/apk/release/app-release.apk`. To enable real playback and sign-in in a debug build, use:

```bash
RESONANCE_REAL_PLAYBACK=1 RESONANCE_YTM_PILOT=1 ./gradlew assembleDebug
```

The app uses Jetpack Compose and Material 3 Expressive for its interface, Media3 for playback, OkHttp for networking, Coil for artwork, and Room and Kotlin Serialization for local data.

### Optional Gemini features

To use features such as lyric translation or episode summaries, add your own Gemini API key under **Settings → Advanced & AI**. Pulse Music stores the key on your device. Gemini features require that key. Basic playback and browsing work independently.

## License

Pulse Music is licensed under the [GNU General Public License v3.0](LICENSE). It is an independent project. Google and YouTube do not endorse it.
