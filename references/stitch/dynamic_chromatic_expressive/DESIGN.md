---
name: Dynamic Chromatic Expressive
colors:
  surface: '#121316'
  surface-dim: '#121316'
  surface-bright: '#38393c'
  surface-container-lowest: '#0d0e11'
  surface-container-low: '#1a1b1f'
  surface-container: '#1e2025'
  surface-container-high: '#282a30'
  surface-container-highest: '#33353c'
  on-surface: '#e3e2e6'
  on-surface-variant: '#c3c6d0'
  inverse-surface: '#e3e2e6'
  inverse-on-surface: '#2f3034'
  outline: '#8d9199'
  outline-variant: '#43474f'
  surface-tint: '#a9c8fb'
  primary: '#d3e2ff'
  on-primary: '#0a315b'
  primary-container: '#a8c7fa'
  on-primary-container: '#33537f'
  inverse-primary: '#405f8c'
  secondary: '#81cfff'
  on-secondary: '#00344b'
  secondary-container: '#04729e'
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
  secondary-fixed: '#c6e7ff'
  secondary-fixed-dim: '#81cfff'
  on-secondary-fixed: '#001e2d'
  on-secondary-fixed-variant: '#004c6b'
  tertiary-fixed: '#f6d9ff'
  tertiary-fixed-dim: '#e3b7f4'
  on-tertiary-fixed: '#2d0b3e'
  on-tertiary-fixed-variant: '#5c396c'
  background: '#121316'
  on-background: '#e3e2e6'
  surface-variant: '#343538'
  surface-neutral-base: '#121316'
  theme-ocre-primary: '#f5be49'
  theme-ocre-surface: '#1d1912'
  theme-ocre-container: '#332c1e'
  theme-petroleo-primary: '#4ed8cf'
  theme-petroleo-surface: '#0d1b1a'
  theme-petroleo-container: '#173432'
  theme-ardosia-primary: '#9ecaff'
  theme-ardosia-surface: '#121820'
  theme-ardosia-container: '#202c3c'
  theme-synthwave-primary: '#f0b3ff'
  theme-synthwave-surface: '#1c1122'
  theme-synthwave-container: '#361d44'
  theme-terracota-primary: '#ffb59d'
  theme-terracota-surface: '#23140f'
  theme-terracota-container: '#402219'
  waveform-active: '#ffffff'
  waveform-inactive: rgba(255, 255, 255, 0.28)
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
  gutter-mobile: 0.5rem
  margin: 1.25rem
  margin-mobile: 1rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 1rem
  space-lg: 1.5rem
  space-xl: 2rem
---

## Brand & Style

This design system delivers an expressive, tactile, and deeply emotional Android music streaming experience rooted in Material 3 Expressive guidelines. Designed for Brazilian Portuguese (pt-BR) listeners, the interface bridges tactile responsiveness, cinematic edge-to-edge immersion, and dynamic mood shifting. 

The aesthetic is a hybrid of **Material 3 Expressive / Tactile** and **Modern Edge-to-Edge Minimalism**. Rather than boxing content inside rigid cards, album artwork and artist canvases bleed directly into living tonal surfaces. The application dynamically morphs between a structured, low-glare **Neutral Dark Mode** for exploratory global states and five distinct **Contextual Dynamic Themes** extracted with 100% fidelity from active album artwork (Amarelo Ocre, Verde Petróleo, Azul Ardósia, Roxo Synthwave, Terracota Quente). Every key gesture—from scrubbing an organic waveform to toggling connected playback controls—feels alive, physical, and effortless for one-handed operation.

## Colors

The design system maintains two distinct chromatic modes:

### 1. Global Neutral Theme
Built on an ultra-deep, rich M3 dark surface container base (`#121316`), this mode provides exceptional contrast, battery efficiency on OLED displays, and visual stillness during browsing and search.
- **Surface Canvas Base (`#121316`):** The foundational backdrop for multi-shelf home screens, settings, and library views.
- **Tonal Hierarchy:** `surface-container-low` (`#1A1B1F`), `surface-container` (`#1E2025`), `surface-container-high` (`#282A30`), and `surface-container-highest` (`#33353C`).
- **Accent Keys:** Primary blue (`#A8C7FA`), secondary sky (`#80CFFF`), and tertiary violet (`#E2B6F3`).

### 2. Contextual Dynamic Themes (M3 Expressive 100% Extraction)
When playback initiates or an album hero screen renders, the interface shifts seamlessly into a dynamic palette generated directly from the album art:
- **Amarelo Ocre:** Primary `#F5BE49`, Dark Surface `#1D1912`, Container `#332C1E`.
- **Verde Petróleo:** Primary `#4ED8CF`, Dark Surface `#0D1B1A`, Container `#173432`.
- **Azul Ardósia:** Primary `#9ECAFF`, Dark Surface `#121820`, Container `#202C3C`.
- **Roxo Synthwave:** Primary `#F0B3FF`, Dark Surface `#1C1122`, Container `#361D44`.
- **Terracota Quente:** Primary `#FFB59D`, Dark Surface `#23140F`, Container `#402219`.

Each contextual theme recalculates on-surface legibility, ensuring WCAG AAA compliance across interactive pills, waveforms, and typography.

## Typography

The typography strategy unites the geometric energy of **Outfit** for headlines, artist displays, and screen titles with the clean legibility of **Plus Jakarta Sans** for metadata, tracklists, and interface navigation.

- **Display & Headings:** Outfit delivers bold, characterful editorial weight. Titles with diacritics (*Álbum*, *Início*, *Coleção*, *Não Pare*) maintain optical balance without colliding accent marks.
- **Track Lists & Fluid Hierarchies:** Track names are rendered in `title-md` (`16px`, weight 600) with strict single-line truncation. Secondary metadata (artist name, view count, explicit badge) uses `body-sm` (`12px`) in `on-surface-variant`.
- **Playback Timers:** Numerical timestamps on either side of the waveform scrubber must apply OpenType `tabular-nums` (`tnum`) to eliminate layout jitter during active scrub and playback.

## Layout & Spacing

The layout is built upon an edge-to-edge Android display model with strict thumb-zone ergonomics.

- **Mobile (< 600dp):** 4-column fluid layout with `margin-mobile` (`1rem` / 16px) or standard `margin` (`1.25rem` / 20px). The bottom 140dp is protected by clear safe insets to house the stacked mini player and the floating 3-tab navigation bar without occluding content.
- **Tablets & Foldables (600dp – 839dp):** 8-column layout. The Now Playing view adopts a side-by-side configuration: square artwork canvas anchored on the left, waveform scrubber, connected media controls, and lyrics on the right.
- **Desktop & Expansive Screens (≥ 840dp):** 12-column layout with 24px margins. The floating 3-tab navigation adapts cleanly into a docked vertical navigation rail on the leading edge.

## Elevation & Depth

Elevation eschews skeuomorphic drop shadows in favor of **Expressive Tonal Layering** and **Diffused Floating Halos**:

- **Cardless Edge-to-Edge Canvas:** Songs within playlists and queues sit directly on the raw surface tone (`surface` or the dynamic extraction tint). Background cards behind track rows are strictly eliminated to maximize fluidity.
- **Ambient Soft Shadowing:** Floating elements (the Connected 3-Button cluster, Mini Player, and Floating Navigation bar) cast a soft, tinted ambient shadow (`0px 12px 32px rgba(0, 0, 0, 0.40)`) with an integrated 1px semi-translucent inner border (`rgba(255, 255, 255, 0.08)`) to maintain crisp silhouette separation over dynamic, saturated album covers.
- **Chromatically Responsive Blur:** Modals and bottom sheets utilize real-time backdrop blur (`24px` radius) blended with 70% of the dynamic surface container color.

## Shapes

The shape hierarchy combines smooth squircles and pill capsules (`roundedness: 2` with expressive custom pill profiles).

- **Connected Media Button Cluster:** The trio of playback controls acts as a unified segmented island. Outer extremities feature an expansive `24px` radius, while inner facing seams join cleanly with a continuous `8px` corner radius.
- **Capsule Pills:** The center Play/Pause button, search bar, active navigation indicator, and floating navigation container employ complete pill geometry (`border-radius: 9999px`).
- **Album Art & Artwork Thumbnails:** Tracklist thumbnails feature a subtle `8px` radius (`0.5rem`), while hero album covers on the Now Playing screen boast a generous `20px` squircle.

## Components

### 1. Connected 3-Button Media Group
The focal point of the playback experience. Rather than three isolated circular buttons, playback actions are housed in a conjoined ergonomic pod:
- **Architecture:** [Faixa Anterior (52x52dp)] + [Play/Pause Pill (80x56dp)] + [Próxima Faixa (52x52dp)].
- **Corner Morphology:** Outer corners of Anterior and Próxima are rounded to `24px`. The interior shared junctions between buttons are sculpted to `8px` with a `4px` gap, forming an organic continuous unit.
- **Visual Contrast:** The center Play/Pause pill is rendered in the vibrant dynamic `primary` color (or `#FFFFFF` in neutral mode) with high-contrast icon fill. The adjacent skip controls sit in `surface-container-high` at 80% opacity, shifting to 100% on tap.

### 2. Living Waveform Scrubber
Replaces standard static linear progress sliders:
- **Organic Motion:** An animated sine-wave path constructed of varying frequency and amplitude bars that react subtly to the music’s playback state.
- **States:** The elapsed portion is rendered in high-brightness dynamic primary (`waveform-active`, 3.5px stroke weight). The remaining portion renders in low-opacity frosted white (`waveform-inactive`, 2px stroke weight).
- **Tactile Scrubbing:** Touching the waveform expands the scrubbing thumb from a 6px pip to a 16px glowing squircle, lifting the amplitude of nearby waveform nodes.

### 3. Pure Fluid Tracklists (Cardless)
- Track lists flow seamlessly across the contextual background without individual card boundaries, divider lines, or elevated containers.
- Each row contains: `48dp` artwork thumbnail (`8px` corner radius), Title (`title-md`), Subtitle (`body-sm`), duration, and a low-opacity trailing 3-dot overflow menu.
- Active playing state is communicated via an animated 3-bar equalizer glyph in the dynamic primary hue, accompanied by a subtle tinted row fill (`rgba(primary, 0.08)`).

### 4. Floating 3-Destination Navigation Bar & Mini Player
Designed to function as an integrated, thumb-accessible stack pinned above the bottom system gesture region:
- **Dimensional Alignment:** Both the Mini Player and Floating Navigation share identical horizontal margins (`margin: 1.25rem` / 20dp) and match exact component widths.
- **Mini Player:** Height `60dp`, rounded `20px`, surface `surface-container-high` with backdrop blur. Houses track thumbnail, scrolling title, inline Play/Pause, and dismiss swipe.
- **Floating Navigation Bar:** Height `64dp`, floating `12dp` above the system bar with a pill profile (`rounded: 9999px`). Contains exactly 3 destinations: **Início**, **Buscar**, and **Biblioteca**.
- **Active Indicator:** An expressive pill highlight (`secondary-container`) wraps the active tab’s icon and text, ensuring instant spatial awareness.

### 5. Chips, Inputs & Dialogs
- **Genre & Filter Chips:** Capsule pills (`32dp` height) with `surface-container-high` backgrounds, transitioning to saturated dynamic primary accents on selection.
- **Search Bar:** Capsule pill container in `surface-container-highest` with leading search icon and voice query affordance on the trailing edge.