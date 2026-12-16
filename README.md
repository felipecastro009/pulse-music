<p align="center">
  <img src="docs/assets/wave-cover.png" width="100%" alt="Wave. Sound in motion. The Android player takes its warm colors from the cover of Primeiro Amor (Ao Vivo)." />
</p>

<p align="center">
  <strong>Music from YouTube Music, podcasts, and the files on your phone.</strong><br />
  One native Android player that takes its colors from whatever you’re listening to.
</p>

<p align="center">
  <a href="https://github.com/felipecastro009/pulse-music/releases"><strong>Browse Android releases</strong></a>
  &nbsp; · &nbsp; <a href="#install-wave">Installation</a>
  &nbsp; · &nbsp; <a href="#build-from-source">Build from source</a>
  &nbsp; · &nbsp; <a href="https://github.com/felipecastro009/pulse-music/issues">Report a bug</a>
</p>

## Install Wave

Wave runs on **Android 8.0 and later** and supports **32 interface languages**, including right-to-left layouts.

1. Open [GitHub Releases](https://github.com/felipecastro009/pulse-music/releases) and download the latest Wave `.apk` from **Assets**. If no Wave APK is listed, the next build is still in development.
2. Open the APK on your phone. If prompted, allow the app you used to open the file to install it.
3. Choose **Continue without account** to explore, or **Connect Google account** to bring in your YouTube Music playlists, liked songs, and listening history.

Wave uses an unofficial YouTube Music integration. Changes to the service can affect sign-in, catalog access, or playback. Wave is independent of Google and YouTube.

## What leaves your device?

- **Listening history.** Turn on **Private session** to keep new plays out of Wave’s local history and listening statistics. This setting does not make requests to streaming services anonymous.
- **Optional AI.** Transcript search works without an AI key. For episode summaries or lyric translation, add your own Gemini API key in **Settings → Advanced & AI**. Wave sends the relevant text to Gemini and caches summaries by episode and language, so reopening a saved summary does not require another request.
- **Optional integrations.** Connect a scrobbling service to send it playback information, or enable SponsorBlock to look up segments to skip. You can listen without either integration.

## Build from source

Use JDK 17, Android SDK Platform 37, and Build Tools 37.0.0. The screenshots and features above preview Wave. The public source may trail this preview. From the repository root, use the flags defined in `app/build.gradle.kts` to enable the YouTube Music catalog and playback.

```sh
if grep -q WAVE_REAL_PLAYBACK app/build.gradle.kts; then
  export WAVE_REAL_PLAYBACK=1 WAVE_YTM_PILOT=1
else
  export RESONANCE_REAL_PLAYBACK=1 RESONANCE_YTM_PILOT=1
fi
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. A default debug build without those flags is intended for development with sample data.

<details>
<summary><strong>Development and checks</strong></summary>

Wave is written in Kotlin. Jetpack Compose renders the interface, Media3 handles playback, Room stores library data, and Coil loads artwork.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug
```

Release builds require a signing key to produce an installable APK. See the [Android build configuration](app/build.gradle.kts) for signing options.

</details>

## Found a rough edge?

[Open an issue](https://github.com/felipecastro009/pulse-music/issues) with your phone model, Android version, Wave version, and the steps that led to the problem. For playback issues, mention whether you were streaming, listening offline, or playing a local file. Remove account details, cookies, and API keys from screenshots and logs.

[Changelog](CHANGELOG.md) · [GNU General Public License v3.0](LICENSE)
