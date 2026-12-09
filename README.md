<p align="center">
  <img src="docs/assets/pulse-icon.png" alt="Pulse Music icon" width="88" height="88" />
</p>

<h1 align="center">Pulse Music</h1>

<p align="center">
  A native Android client for YouTube Music &amp; Podcasts, built with Kotlin, Jetpack Compose, and Media3.<br />
  <sub>Currently in <strong>v0.5-alpha</strong> — R8-optimized release build (6.0 MB), actively tested on real hardware.</sub>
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

## What works in v0.5-alpha

- **Advanced Audio & Live Quality Badge** — Selectable audio quality (*High*, *Normal*, *Data saver*), hardware-accelerated 5-band Equalizer presets (*Studio*, *Bass*, *Vocal*, *Acoustic*), native *Skip Silence*, *Volume Normalization*, and a live monospace audio quality badge (`OPUS` / `AAC` / `OFFLINE`) right in the Player.
- **Home Screen Widget & Android Auto** — Direction DJ home screen widget (light/dark, Prev / Play-Pause / Next) and Android Auto media session support.

- **Real Offline Downloads** — Download tracks directly to local storage (`filesDir/audio`) with offline-first playback, storage size tracking, and one-tap clearing in Settings.
- **R8-Optimized Release Builds** — Minified and resource-shrunk release APK (~5.9 MB vs 30 MB debug) for noticeably smoother Compose scrolling and transitions, plus built-in **Check for updates** via GitHub Releases.

- **Player Cover Styles (`Studio` / `Immersive`)** — Choose between the framed studio square cover or an edge-to-edge full-bleed cover that melts into the player’s dominant surface color (with automatic transition to `16:9` when switching to video).

- **Guided First-Run Welcome** — Direction DJ onboarding with live theme preview, instant language switching, and optional Google / YouTube Music sign-in.

- **YouTube Music playback &amp; account sync** — Sign in with your YouTube Music account (or browse anonymously), stream audio via Media3 ExoPlayer, and switch smoothly between music and synchronized `16:9` music videos (including fullscreen).
- **Modular Home** — Customize which shelves appear and in what order (*Voltar a ouvir*, *Estações para você*, *Destaque do dia*, *Lançamentos*, *Fora do óbvio*, *Vídeos de Música*, *Descobertas diárias*, *Da comunidade*).
- **Now Playing, Queue &amp; Synced Lyrics** — Dynamic artwork-tinted player with an in-player depth push-back queue (drag-to-reorder, recommendations, history), synchronized lyrics, and optional on-device-key Gemini lyric translation.
- **Podcasts** — Dedicated tab with resume progress, playback speed controls (`1x`–`2x`), skip `-10s / +30s`, and show pages.
- **Library &amp; Local Playlists** — Favorites, local playlists with Room persistence, undoable track removal, and grid/list views.
- **Multilingual UI** — English, Portuguese (BR &amp; PT), Spanish, French, German, and Italian.

## Download

Grab the latest alpha APK from the [Releases](https://github.com/felipecastro009/pulse-music/releases) page.

> **Note:** This is an early alpha (`v0.5-alpha`). Expect rough edges, layout tweaks, and breaking changes as things settle.

## Building from source

Requirements:
- Android Studio (or Gradle + JDK 17+)
- Android SDK `compileSdk 37` / `minSdk 26`

```bash
git clone https://github.com/felipecastro009/pulse-music.git
cd pulse-music

# Run unit tests, lint, and build the debug APK with real playback enabled
RESONANCE_REAL_PLAYBACK=1 RESONANCE_YTM_PILOT=1 ./gradlew testDebugUnitTest lintDebug assembleDebug
```

The generated APK will be at:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Optional AI features
If you want lyric translation or AI-assisted discovery, you can add your own Gemini API key inside **Settings → Advanced &amp; AI**. The key is stored locally on your device and never shipped in the repository.

## Tech stack

- **UI:** Jetpack Compose + Material 3 Expressive
- **Audio / Video:** AndroidX Media3 (`ExoPlayer` + `MediaSessionService`)
- **Networking &amp; Extraction:** InnerTube + OkHttp + NewPipe Extractor
- **Images:** Coil 3
- **Persistence:** Room + Kotlin Serialization

## Disclaimer

Pulse Music is an independent open-source project and is not affiliated with, endorsed by, or connected to Google or YouTube.

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
