<p align="center">
  <img src="docs/assets/pulse-icon.png" alt="Pulse Music icon" width="88" height="88" />
</p>

<h1 align="center">Pulse Music</h1>

<p align="center">
  A native Android client for YouTube Music &amp; Podcasts, built with Kotlin, Jetpack Compose, and Media3.<br />
  <sub>Public Android beta · Android 8.0 or later · Optional YouTube Music sign-in</sub>
</p>

<p align="center">
  <img src="docs/assets/screen-home.png" alt="Pulse Music Home" width="240" />
  &nbsp;&nbsp;
  <img src="docs/assets/screen-player.png" alt="Pulse Music Player" width="240" />
  &nbsp;&nbsp;
  <img src="docs/assets/screen-search.png" alt="Pulse Music Search" width="240" />
</p>

---

## Why I built this

Most mobile music players either drown you in algorithmic clutter or feel like a thin wrapper over a web feed. Pulse Music started as an experiment to build a player that feels calm, tactile, and deliberate — closer to a physical studio deck than a social feed.

The interface follows a warm, high-contrast studio palette (`#ECEADF` paper surface in light mode, deep matte charcoal `#111013` in dark mode, cobalt accent, and tabular monospace metadata) paired with physics-based motion that stays out of the way when you just want to listen.

## What you can test

- **Advanced Audio & Live Quality Badge** — Selectable audio quality (*High*, *Normal*, *Data saver*), hardware-accelerated 5-band Equalizer presets (*Studio*, *Bass*, *Vocal*, *Acoustic*), native *Skip Silence*, *Volume Normalization*, and a live monospace audio quality badge (`OPUS` / `AAC` / `OFFLINE`) right in the Player.
- **Home Screen Widget & Android Auto** — Direction DJ home screen widget (light/dark, Prev / Play-Pause / Next) and Android Auto media playback.

- **Real Offline Downloads** — Download tracks directly to local storage (`filesDir/audio`) with offline-first playback, storage size tracking, and one-tap clearing in Settings.
- **Updates** — Check for new builds from Settings. APKs are published on GitHub Releases.

- **Player Cover Styles (`Studio` / `Immersive`)** — Choose between the framed studio square cover or an edge-to-edge full-bleed cover that melts into the player’s dominant surface color (with automatic transition to `16:9` when switching to video).

- **Guided First-Run Welcome** — Direction DJ onboarding with live theme preview, instant language switching, and optional Google / YouTube Music sign-in.

- **YouTube Music playback &amp; account sync** — Sign in with your YouTube Music account (or browse anonymously), stream audio via Media3 ExoPlayer, and switch smoothly between music and synchronized `16:9` music videos (including fullscreen).
- **Modular Home** — Customize which shelves appear and in what order (*Voltar a ouvir*, *Estações para você*, *Destaque do dia*, *Lançamentos*, *Fora do óbvio*, *Vídeos de Música*, *Descobertas diárias*, *Da comunidade*).
- **Now Playing, Queue &amp; Synced Lyrics** — Dynamic artwork-tinted player with an in-player depth push-back queue (drag-to-reorder, recommendations, history), synchronized lyrics, and optional on-device-key Gemini lyric translation.
- **Podcasts** — Dedicated tab with resume progress, playback speed controls (`1x`–`2x`), skip `-10s / +30s`, and show pages.
- **Library &amp; Local Playlists** — Favorites, local playlists with Room persistence, undoable track removal, and grid/list views.
- **32 interface languages** — Includes Arabic, Persian, Hebrew and Urdu with right-to-left navigation. The app respects Android’s reduced-motion setting.

## Install the beta

1. Download [Pulse Music v1.0.0-beta.3 for Android](https://github.com/felipecastro009/pulse-music/releases/download/v1.0.0-beta.3/pulse-music-v1.0.0-beta.3.apk), or browse [all releases](https://github.com/felipecastro009/pulse-music/releases).
2. Open the APK on an Android 8.0 or later device. Android may ask you to allow installs from the browser or file manager that opened it.
3. Open Pulse Music. Choose **Connect Google account** during setup, or go to **Settings → YouTube Music account → Sign in with Google**. Finish sign-in on the Google page displayed by the app. You can also continue without signing in.

Signing in lets Pulse Music show your YouTube Music library and use your account for actions such as saving music. The app retains the session on the device. Use **Settings → YouTube Music account → Sign out** to disconnect it.

This is a public beta using an unofficial YouTube Music integration. Google sign-in and playback can change when the service changes. Report reproducible issues in [GitHub Issues](https://github.com/felipecastro009/pulse-music/issues), including your Android version, app version and steps. Keep account details and session data out of issue reports.

## Building from source

Use Android Studio or JDK 17 or later with Android SDK 37.

```bash
git clone https://github.com/felipecastro009/pulse-music.git
cd pulse-music

./gradlew testDebugUnitTest assembleRelease
```

The release APK is `app/build/outputs/apk/release/app-release.apk`. To test real playback and sign-in in a debug build, run `RESONANCE_REAL_PLAYBACK=1 RESONANCE_YTM_PILOT=1 ./gradlew assembleDebug`.

### Optional AI features
If you want lyric translation or AI-assisted discovery, you can add your own Gemini API key inside **Settings → Advanced &amp; AI**. The key is stored locally on your device and never shipped in the repository.

## Tech stack

- **UI:** Jetpack Compose + Material 3 Expressive
- **Audio / Video:** AndroidX Media3 (`ExoPlayer` + `MediaSessionService`)
- **Networking &amp; Extraction:** InnerTube + OkHttp, with a native stream client ladder (visionOS, iOS and Android VR) feeding Media3
- **Images:** Coil 3
- **Persistence:** Room + Kotlin Serialization

## Disclaimer

Pulse Music is an independent open-source project. Google and YouTube do not endorse it.

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
