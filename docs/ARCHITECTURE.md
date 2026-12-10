# Architecture

Pulse Music is a single-module native Android application written in Kotlin and Jetpack Compose, targeting Android 8.0+ (`minSdk 26`, `targetSdk 36`).

## Core layers

| Area | Key files | Responsibility |
| --- | --- | --- |
| **App Shell & Navigation** | `MainActivity.kt`, `Onboarding.kt` | Edge-to-edge `NavHost` with directional spring transitions, floating bottom bar, mini-player ↔ full player gesture sheet, and first-run onboarding. |
| **Design System & Motion** | `Design.kt`, `ResonanceTypography.kt`, `SurfaceContinuity.kt`, `AdaptiveCollapsingHeader.kt` | Direction DJ light/dark palettes, dynamic artwork color extraction (`tones()`), `MotionSystem` (with `reducedMotion()` guards), `ShimmerBox`, `ResonantPMark`, and `PulseLaunchEntrance`. |
| **Browse, Search & Library** | `Browse.kt`, `HomePersonalization.kt`, `EditorialDetail.kt`, `TrackDetails.kt`, `LocalPlaylistScreen.kt`, `MusicTracks.kt` | Modular Home shelves, stable `R1`–`R6` artist radios, Search & Genre detail screens, full-bleed editorial Album/Artist/Playlist views, and local playlists. |
| **Player, Queue & Lyrics** | `NowPlaying.kt`, `Lyrics.kt` | Artwork-tinted player, `1:1 ↔ 16:9` video morph + fullscreen, depth push-back Queue (drag-to-reorder, history, recommendations), synced lyrics, and optional Gemini translation. |
| **Podcasts** | `Podcasts.kt` | Dedicated podcast feed, show pages, resume tracking, playback speed (`1x`–`2x`), and `-10s / +30s` skip controls. |
| **Playback Engine** | `Playback.kt`, `Media3Transport.kt`, `SonaPlaybackService.kt`, `MusicModel.kt` | Single-source `StateFlow<Playback>`, AndroidX Media3 `ExoPlayer` + `MediaSessionService` foreground playback, and background/notification controls. |
| **Data & Networking** | `InnerTube.kt`, `YouTubeMusic.kt`, `YouTubeMusicSession.kt`, `YouTubeMusicLogin.kt`, `GeminiAi.kt`, `Catalog.kt` | InnerTube API client, native stream resolution through an InnerTube client ladder (visionOS, iOS, Android VR; `VisionOs.kt`) played by Media3, optional WebView Google/YTM session cookies (stored strictly on-device), Room local persistence, and optional BYOK Gemini client. |
| **Settings & i18n** | `AppLanguages.kt`, `res/values*/strings.xml` | Runtime language switcher (`AppLanguages`) with 100% parity across 7 locales (`en`, `pt-BR`, `pt-PT`, `es`, `fr`, `de`, `it`). |

## Design principles

- **No WebViews for UI:** every screen is native Jetpack Compose (the sole WebView is the optional YouTube Music sign-in flow).
- **Motion with restraint:** spring physics for spatial transitions, `MotionSystem.reducedMotion()` checked everywhere, and decorative motion paused whenever the app leaves `RESUMED`.
- **Privacy by default:** no analytics, no hardcoded API keys, and account sessions stay strictly on-device.
