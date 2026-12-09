# Changelog

All notable changes to **Pulse Music** are documented here.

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
