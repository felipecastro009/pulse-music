---
name: Resonance Expressive
colors:
  surface: '#111318'
  surface-dim: '#111318'
  surface-bright: '#37393f'
  surface-container-lowest: '#0c0e13'
  surface-container-low: '#1a1b21'
  surface-container: '#1e2025'
  surface-container-high: '#282a2f'
  surface-container-highest: '#33353a'
  on-surface: '#e2e2e9'
  on-surface-variant: '#c3c6d0'
  inverse-surface: '#e2e2e9'
  inverse-on-surface: '#2e3036'
  outline: '#8d9199'
  outline-variant: '#43474f'
  surface-tint: '#a9c8fb'
  primary: '#d3e2ff'
  on-primary: '#0a315b'
  primary-container: '#a8c7fa'
  on-primary-container: '#33537f'
  inverse-primary: '#405f8c'
  secondary: '#80cfff'
  on-secondary: '#00344b'
  secondary-container: '#00729e'
  on-secondary-container: '#daefff'
  tertiary: '#f6d7ff'
  on-tertiary: '#442254'
  tertiary-container: '#e2b6f3'
  on-tertiary-container: '#684478'
  error: '#ffb4ab'
  on-error: '#690005'
  error-container: '#93000a'
  on-error-container: '#ffdad6'
  primary-fixed: '#d5e3ff'
  primary-fixed-dim: '#a9c8fb'
  on-primary-fixed: '#001c3b'
  on-primary-fixed-variant: '#274773'
  secondary-fixed: '#c5e7ff'
  secondary-fixed-dim: '#80cfff'
  on-secondary-fixed: '#001e2d'
  on-secondary-fixed-variant: '#004c6b'
  tertiary-fixed: '#f6d9ff'
  tertiary-fixed-dim: '#e3b7f4'
  on-tertiary-fixed: '#2d0b3e'
  on-tertiary-fixed-variant: '#5c396c'
  background: '#111318'
  on-background: '#e2e2e9'
  surface-variant: '#33353a'
typography:
  display-lg:
    fontFamily: Outfit
    fontSize: 44px
    fontWeight: '700'
    lineHeight: 50px
    letterSpacing: -0.02em
  display-lg-mobile:
    fontFamily: Outfit
    fontSize: 32px
    fontWeight: '700'
    lineHeight: 38px
    letterSpacing: -0.02em
  headline-lg:
    fontFamily: Outfit
    fontSize: 28px
    fontWeight: '600'
    lineHeight: 34px
    letterSpacing: -0.015em
  headline-md:
    fontFamily: Outfit
    fontSize: 22px
    fontWeight: '600'
    lineHeight: 28px
    letterSpacing: -0.01em
  title-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 18px
    fontWeight: '600'
    lineHeight: 24px
  title-md:
    fontFamily: Plus Jakarta Sans
    fontSize: 16px
    fontWeight: '600'
    lineHeight: 22px
  body-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 24px
  body-md:
    fontFamily: Plus Jakarta Sans
    fontSize: 14px
    fontWeight: '400'
    lineHeight: 20px
  body-sm:
    fontFamily: Plus Jakarta Sans
    fontSize: 12px
    fontWeight: '400'
    lineHeight: 16px
  label-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 14px
    fontWeight: '600'
    lineHeight: 20px
    letterSpacing: 0.01em
  label-md:
    fontFamily: Plus Jakarta Sans
    fontSize: 12px
    fontWeight: '600'
    lineHeight: 16px
    letterSpacing: 0.02em
  label-sm:
    fontFamily: Plus Jakarta Sans
    fontSize: 11px
    fontWeight: '500'
    lineHeight: 14px
    letterSpacing: 0.03em
rounded:
  sm: 0.25rem
  DEFAULT: 0.5rem
  md: 0.75rem
  lg: 1rem
  xl: 1.5rem
  full: 9999px
spacing:
  gutter: 0.75rem
  margin: 1.25rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 1rem
  space-lg: 1.5rem
  space-xl: 2rem
---

## Brand & Style

This design system is crafted for a premium Android YouTube Music client tailored to Brazilian Portuguese (pt-BR) listeners who value tactile ergonomics, visual immersion, and effortless music discovery. The interface evokes a sense of fluid, living warmth—responding organically to the listener's current soundtrack rather than imposing a static, sterile chrome.

Drawing from **Material 3 Expressive** principles, the visual language pairs **Corporate / Modern** structural clarity with **Tactile** warmth and **Minimalist** edge-to-edge immersion. Album artwork and artist photography are never trapped inside heavy, independent card borders; instead, they bleed seamlessly into the background canvas through smooth tonal gradients. Controls are generously sized, grouped into connected segmented clusters, and anchored by a compact floating 3-tab bottom navigation (*Início*, *Buscar*, *Biblioteca*) that keeps primary actions within effortless thumb reach.

## Colors

The default color mode is **dark**, providing a cinema-grade canvas that lets vibrant album art take center stage. However, the palette is fundamentally **dynamic**: every playback and detail view extracts its primary, secondary, and surface-container hues directly from the active album artwork, creating a bespoke atmospheric backdrop for each track.

- **Primary (`#A8C7FA`):** Used for high-emphasis actions such as the primary Play/Pause button, active navigation indicators, and the active portion of the organic waveform scrubber.
- **Secondary (`#7FCFFF`):** Supports connected action clusters, active filter chips, and subtle tonal accents in media queues.
- **Tertiary (`#E2B6F3`):** Reserved for expressive highlights, such as "Supermix" badges, live lyrics emphasis, and curated editorial tags.
- **Neutral (`#111318`):** Forms the deep, low-glare base canvas when no dynamic artwork is active, stepping up through tonal surface-container tiers (`#1B1E24`, `#252932`, `#2F343F`) to separate floating navigation and grouped controls without harsh lines.

## Typography

The typographic hierarchy pairs **Outfit** for expressive, geometric headlines with **Plus Jakarta Sans** for crisp, approachable body copy and UI labels. This combination ensures Portuguese (pt-BR) diacritics (such as *Início*, *Música*, *Próxima*, and *Aleatório*) render with clean, balanced proportions.

- **Headlines & Display:** Use `display-lg-mobile` on phone viewports for hero album titles and `headline-lg` / `headline-md` for section headers (*Ouvir novamente*, *Mixes para você*).
- **Body & Metadata:** Track titles use `title-md`, while artist names, album metadata, and timestamps use `body-md` or `body-sm` with `tabular-nums` enabled for playback timers.
- **Labels:** Floating navigation tabs, segmented button labels, and filter chips rely on `label-md` and `label-lg` for instant scannability.

## Layout & Spacing

This design system uses a **Fluid grid** tailored for edge-to-edge Android displays, respecting system status bars and gesture navigation insets.

- **Mobile (< 600dp):** A 4-column fluid grid with `margin` (`1.25rem` / 20px) outer edges and `gutter` (`0.75rem` / 12px) between cards and carousels. Full-bleed artwork headers ignore the top and horizontal margins, fading into the background color before content begins.
- **Tablet & Foldables (600dp – 839dp):** Expands to an 8-column fluid grid. The Now Playing view splits into a two-pane layout: album artwork on the left, playback controls and queue on the right.
- **Desktop / Large Tablets (≥ 840dp):** Uses a 12-column fluid grid with `space-lg` (`1.5rem`) margins, anchoring the floating navigation bar or transitioning it to a compact navigation rail while keeping playback controls centered and ergonomic.

## Elevation & Depth

Hierarchy is communicated primarily through **Tonal layers** rather than heavy drop shadows or harsh outlines.

- **Seamless Artwork Integration:** Album covers and artist banners sit directly on the base canvas without independent card borders or elevation shadows. A vertical gradient mask dissolves the bottom edge of the artwork into the dynamic background tone.
- **Surface-Container Tiers:** Interactive groups—such as connected playback buttons, queue sheets, and track rows—step up in tonal lightness (`surface-container-low` to `surface-container-high`) to create clear, tactile separation.
- **Floating Navigation & Overlays:** The compact 3-tab bottom navigation bar (*Início*, *Buscar*, *Biblioteca*) and mini-player float above scrolling content using a high-contrast tonal surface paired with a subtle, diffused ambient shadow (`0 8px 24px rgba(0, 0, 0, 0.28)`) to reinforce their persistent, reachable position.

## Shapes

The shape language is **Rounded** (`roundedness: 2`), balancing friendly, organic curves with structured Android ergonomics.

- **Standard Containers:** Cards, track list items, and bottom sheets use `rounded-lg` (`1rem`) or `rounded-xl` (`1.5rem`).
- **Connected / Segmented Button Groups:** Outer edges of a connected group (such as top-bar actions or playback controls) adopt full pill-shaped or `rounded-xl` (`1.5rem`) corners, while the adjacent inner corners between buttons tighten to `0.375rem` (6px) with a `space-xs` (`0.25rem`) gap. This visually binds related actions together while preserving individual tap targets.
- **Pills & Chips:** Filter chips, floating navigation pills, and primary Play/Pause buttons use full pill radii (`9999px`) for maximum approachability.

## Components

- **Buttons & Connected Groups:**
  - *Primary Playback:* Large, ergonomic pill or squircle buttons (`56dp`–`72dp` height) filled with the dynamic `primary` color and high-contrast `on-primary` iconography.
  - *Connected Segmented Controls:* Used for secondary playback actions (*Curtir*, *Letra*, *Compartilhar*, *Timer*) and top-bar utilities (*Fila*, *Transmitir*, *Mais*). Outer corners are fully rounded; inner corners use `6px` radius with `4px` gaps.
- **Organic Waveform Progress Bar:** Replaces the traditional straight scrubber with a continuous, animated sine-wave path. The played portion renders in a thick, vibrant `primary` stroke, while the unplayed portion uses a thinner, low-opacity tonal track.
- **Compact Floating 3-Tab Bottom Navigation:** Floats `16dp` above the gesture bar as a compact, pill-shaped tonal container housing three tabs: **Início**, **Buscar**, and **Biblioteca**. The active tab is highlighted with an expressive pill indicator in `secondary-container`.
- **Chips:** Horizontal scrollable filter chips (*Relaxar*, *Treino*, *Foco*, *Energia*) use pill shapes with `surface-container-high` backgrounds when inactive and `secondary-container` fills when selected.
- **Lists:** Track rows feature `48dp` rounded-square (`0.5rem`) thumbnails, `title-md` track names, `body-sm` artist subtitles, and trailing icon buttons for quick queue or download actions.
- **Checkboxes & Radio Buttons:** Use rounded-square (`0.25rem`) checkboxes and circular radio buttons with `primary` fill states for playlist management and audio quality settings.
- **Input Fields:** Search bars in *Buscar* use pill-shaped `surface-container-highest` containers with leading search icons and clear-text actions, avoiding heavy outlines.
- **Cards:** Editorial playlists and album shelves use borderless `rounded-lg` (`1rem`) artwork with text placed cleanly below, maintaining a clutter-free, magazine-like rhythm.