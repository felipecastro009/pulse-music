# Changelog

All notable changes to **Pulse Music** are documented here.

## [v0.5-alpha] — 2026-12-09

### Added
- **Live Audio Quality Badge in Player:** sleek Direction DJ monospace pill (`OPUS` / `AAC` / `OFFLINE · M4A`) centered between the timestamps below the wavy progress bar.
- **Advanced Audio Controls (`AudioEffectsController`):**
  - **Audio quality selector** (*High* / *Normal* / *Data saver*) applied directly to stream extraction.
  - **Native Equalizer presets** (*Off*, *Studio*, *Bass*, *Vocal*, *Acoustic*) via Android `Equalizer`.
  - **Skip Silence** (native ExoPlayer) and **Volume Normalization** (`LoudnessEnhancer`).
- **Direction DJ Home Screen Widget (`PulseAppWidgetProvider`):** adaptive light/dark 4×1 player widget with Previous / Play-Pause / Next controls.
- **Android Auto Support:** registered `automotive_app_desc.xml`, `MediaBrowserService`, and `MEDIA_PLAY_FROM_SEARCH` over `SonaPlaybackService`.
- **Real Hardware Screenshots in `README.md`** (Home, Player, Search).

## [v0.4-alpha] — 2026-12-09

### Added
- **Real Offline Downloads (`OfflineDownloadManager`):** tracks now download atomically to local on-device storage (`filesDir/audio/`), play offline-first with zero network usage, appear in **Library → Downloads**, and show total disk usage with one-tap clear in **Settings → Playback & Audio**.
- **R8-Optimized Release Build (`proguard-rules.pro`):** enabled R8 code minification, resource shrinking, and ART profile optimization — shrinking the APK from **30 MB → 5.9 MB** and boosting Jetpack Compose scroll/animation smoothness.
- **GitHub Releases Update Checker (`UpdateChecker`):** new **Settings → About → Check for updates** row that checks GitHub Releases for newer versions and links directly to the release page.

### Changed
- **Fluid Navigation Grammar (`MainActivity.kt`):** eliminated the `AppScaffold` inset jump when opening Settings, added smooth `AnimatedVisibility` slide on the floating bottom bar/mini-player, and refined sibling tab transitions.
- **100% Localization Parity (7 languages):** `334/334` strings + `2/2` plurals + `7/7` login strings across EN, PT-BR, PT-PT, ES, FR, DE, and IT.

## [v0.3-alpha] — 2026-12-09

### Added
- **Player Cover Style (`Studio` | `Immersive`):** new selector in **Settings → Appearance** letting you pick between the centered framed Studio cover (default) and an edge-to-edge full-bleed Immersive cover melting into the dominant surface color, with top contrast scrim and clean handoff to `16:9` video mode.
- **Gemini API Info Tooltip:** added an interactive `(i)` button in **Settings → Advanced & AI** explaining what the optional Gemini API key currently unlocks (live lyric translation, Home discovery, podcast summaries, and AI-assisted search).

### Changed
- **Cleaner Screen Eyebrows:** removed repetitive `· STUDIO` suffixes from Podcasts, Search, Library, and Welcome headers across all 7 languages (`325/325` strings at 100% parity).

## [v0.2-alpha] — 2026-12-09

### Added
- **First-run Welcome & Setup (`OnboardingScreen`):** 3-step Direction DJ onboarding introducing Pulse Music, live-preview theme switching, instant language selection, and optional Google / YouTube Music sign-in (also replayable from **Settings → About → Welcome guide**).
- **Animated Launch Entrance:** native Android 12+ splash matched to the Direction DJ palette (`#ECEADF` light / `#111013` dark) handing off into a tactile Resonant P pulse animation with concentric acoustic rings.
- **Smart Home Shelf Fallbacks:** *Fora do óbvio*, *Vídeos de Música*, *Descobertas diárias*, and *Lançamentos* now gracefully fall back to curated InnerTube data so enabled modules stay populated even without a Gemini key or when YouTube Music’s first home page omits a shelf.

### Changed
- **100% Localization Parity across all 7 languages:** completed 151 missing strings and 1 plural in European Portuguese (`pt-PT`) and localized all studio headers and onboarding screens (`320/320` strings + `2/2` plurals + `7/7` login strings in EN, PT-BR, PT-PT, ES, FR, DE, IT).
- **Stable Radio Station Order (`R1`–`R6`):** playing any station no longer reshuffles it to position `R1`.
- **Aligned Releases Row:** equalized *Lançamentos* album cards to `142dp` so baselines align cleanly across the row.

## [v0.1-alpha] — 2026-12-09

### Added
- First public alpha release of **Pulse Music** for Android (`minSdk 26`).
- **Direction DJ Visual System** and **Resonant P** adaptive/monochrome app icon.
- YouTube Music playback via Media3 `ExoPlayer` + `MediaSessionService`, synchronized `16:9` music video mode (with fullscreen), and optional YouTube Music account sync.
- Modular Home with drag/toggle shelf customization, dynamic artwork-tinted Now Playing with depth push-back Queue, synchronized Lyrics (plus optional bring-your-own-key Gemini translation), Podcasts tab, and Room-backed local playlists.
