---
name: Resonance Expressive M3
colors:
  surface: '#111318'
  surface-dim: '#111318'
  surface-bright: '#37393f'
  surface-container-lowest: '#0c0e13'
  surface-container-low: '#1a1b21'
  surface-container: '#1e1f25'
  surface-container-high: '#282a30'
  surface-container-highest: '#33353b'
  on-surface: '#e2e2e9'
  on-surface-variant: '#c4c6d0'
  outline: '#8e9099'
  outline-variant: '#44474f'
  primary: '#a8c7fa'
  on-primary: '#083063'
  primary-container: '#284777'
  on-primary-container: '#d3e4ff'
  secondary: '#bcc7db'
  on-secondary: '#263141'
  secondary-container: '#3d4758'
  on-secondary-container: '#d8e3f8'
  inverse-surface: '#e3e2e6'
  inverse-on-surface: '#2f3034'
  surface-tint: '#a9c8fb'
  inverse-primary: '#405f8c'
  tertiary: '#ffdca9'
  on-tertiary: '#432c00'
  tertiary-container: '#edbe72'
  on-tertiary-container: '#6d4c07'
  error: '#ffb4ab'
  on-error: '#690005'
  error-container: '#93000a'
  on-error-container: '#ffdad6'
  primary-fixed: '#d5e3ff'
  primary-fixed-dim: '#a9c8fb'
  on-primary-fixed: '#001c3b'
  on-primary-fixed-variant: '#274773'
  secondary-fixed: '#d8e3f8'
  secondary-fixed-dim: '#bcc7db'
  on-secondary-fixed: '#111c2b'
  on-secondary-fixed-variant: '#3d4758'
  tertiary-fixed: '#ffdead'
  tertiary-fixed-dim: '#eebf73'
  on-tertiary-fixed: '#281900'
  on-tertiary-fixed-variant: '#604100'
  background: '#121316'
  on-background: '#e3e2e6'
  surface-variant: '#333538'
  album-primary: '#32e3a0'
  album-on-primary: '#003822'
  playlist-primary: '#f5ba31'
  playlist-on-primary: '#3c2700'
  artist-primary: '#ffb77c'
  artist-on-primary: '#4c2700'
typography:
  font-family: Outfit, sans-serif
  display-large: 400 57px/64px Outfit, sans-serif
  headline-large: 400 32px/40px Outfit, sans-serif
  headline-medium: 500 28px/36px Outfit, sans-serif
  title-large: 600 22px/28px Outfit, sans-serif
  title-medium: 600 16px/24px Outfit, sans-serif
  body-large: 400 16px/24px Outfit, sans-serif
  body-medium: 400 14px/20px Outfit, sans-serif
  label-large: 600 14px/20px Outfit, sans-serif
  display-lg:
    fontFamily: Outfit
    fontSize: 57px
    fontWeight: '400'
    lineHeight: 64px
  display-lg-mobile:
    fontFamily: Outfit
    fontSize: 36px
    fontWeight: '400'
    lineHeight: 44px
  headline-lg:
    fontFamily: Outfit
    fontSize: 32px
    fontWeight: '400'
    lineHeight: 40px
  headline-md:
    fontFamily: Outfit
    fontSize: 28px
    fontWeight: '500'
    lineHeight: 36px
  title-lg:
    fontFamily: Outfit
    fontSize: 22px
    fontWeight: '600'
    lineHeight: 28px
  title-md:
    fontFamily: Outfit
    fontSize: 16px
    fontWeight: '600'
    lineHeight: 24px
  body-lg:
    fontFamily: Outfit
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 24px
  body-md:
    fontFamily: Outfit
    fontSize: 14px
    fontWeight: '400'
    lineHeight: 20px
  body-sm:
    fontFamily: Outfit
    fontSize: 13px
    fontWeight: '400'
    lineHeight: 18px
  label-lg:
    fontFamily: Outfit
    fontSize: 14px
    fontWeight: '600'
    lineHeight: 20px
  label-md:
    fontFamily: Outfit
    fontSize: 12px
    fontWeight: '500'
    lineHeight: 16px
rounded:
  sm: 0.5rem
  DEFAULT: 1rem
  md: 1.5rem
  lg: 2rem
  xl: 3rem
  full: 9999px
spacing:
  gutter: 1rem
  margin: 1rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 1rem
  space-lg: 1.5rem
  space-xl: 2rem
---

# Resonance Expressive — Especificação de Componentes Globais (M3)

Este documento padroniza os três componentes estruturais e reutilizáveis do cliente YouTube Music para Android, prontos para mapeamento direto em Jetpack Compose:

---

## 1. MusicActionGroup
Barra de ações de reprodução em grupo conectado (Segmented Action Pill / Row) que se adapta dinamicamente à paleta cromática contextual de cada tela.

* **Altura do Componente:** 56dp fixa.
* **Geometria & Arredondamento:** Pílula completa externa (`rounded-full` / 28dp radius).
* **Botão Principal (Reproduzir / Play):**
  * Ocupa de **50% a 55% da largura total** (`flex-[1.2]` ou `flex-grow`).
  * Contém ícone de reprodução (`play_arrow` 24dp) e texto `"Reproduzir"` em linha única (`label-large` / 15px weight-600).
  * Cor de preenchimento primária de alto contraste (`bg-primary`, `text-on-primary`).
  * Borda interna de transição suave com botões adjacentes.
* **Ações Secundárias (Shuffle, Download, Favorito, Mais Opções):**
  * Utilizam **exclusivamente ícones** (22dp a 24dp), sem textos adicionais.
  * Respeitam a área de toque mínima acessível de **48dp × 48dp** (Material 3 Touch Target).
  * Fundo tonal translúcido/container (`bg-white/10` ou `bg-surface-container-high/60`) com efeito tátil no toque (`active:scale-95`, `active:bg-white/20`).
* **Adaptação Cromática:**
  * **Verde Petróleo (Álbum):** Primário verde jade vibrante (`#32E3A0`), contraste escuro (`#003822`).
  * **Amarelo Mostarda (Playlist):** Primário dourado solar (`#F5BA31`), contraste escuro (`#3C2700`).
  * **Terracota / Âmbar (Perfil de Artista):** Primário âmbar luminoso (`#FFB77C`), contraste escuro (`#4C2700`).

---

## 2. ContentTopBar
Cabeçalho padronizado para telas de conteúdo musical (Álbum, Playlist e Perfil de Artista).

* **Altura do Cabeçalho:** 64dp com padding horizontal de 16dp.
* **Botão de Navegação (Voltar):**
  * Botão circular de 44dp × 44dp (`rounded-full`), fundo tonal discreto (`bg-black/20` ou `bg-white/10`) com efeito de desfoque sutil (`backdrop-blur-md`).
  * Ícone `arrow_back` (24dp) centralizado.
* **Ações da Direita:**
  * Botões circulares padronizados de 44dp × 44dp para ações como Busca contextual (`search`), Cast (`cast`) e Menu (`more_vert`).
  * Espaçamento entre ícones: 8dp.
* **Alinhamento & Margens:** Perfeitamente alinhado à zona segura de status bar do Android (insets top de ~12dp a 16dp).
* **Estados de Interação:** Feedback tátil com ondulação sutil ao toque (`active:bg-white/20` e `active:scale-95`).

---

## 3. TrackListItem
Componente de item de lista de músicas contínuo, arejado e sem contêineres tipo "cartão individual".

* **Altura do Item:** 64dp com espaçamento vertical de 8dp e padding horizontal de 16dp.
* **Estrutura & Alinhamento:**
  * **Slot Inicial (Lead):**
    * *Em Álbuns:* Numeração da faixa (ex.: `01`, `02`) em tipografia tabular mono/sans (`body-medium`, opacidade 60%, largura fixa de 28dp).
    * *Em Playlists e Busca:* Miniatura quadrada de 44dp × 44dp com cantos arredondados (10dp) e aspecto 1:1.
    * *Na Fila de Reprodução:* Handle tátil de reorganização (`drag_indicator`, 24dp) + miniatura quadrada.
  * **Slot Central (Conteúdo):**
    * Título da faixa em linha única com ellipsis (`title-medium`, 15px, peso 600).
    * Subtítulo com Artista • Duração ou Informação de áudio (`body-medium`, 13px, opacidade 70%).
  * **Slot Final (Ações & Indicadores):**
    * Indicador de download / qualidade (ícone `download_done` 18dp).
    * Botão de menu contextual (`more_vert`, 40dp × 40dp de área de toque).
* **Música em Reprodução Ativa:**
  * Não usa cartão cinza isolado; destaca-se através de tipografia na cor primária da tela, indicador animado de equalizador/onda sonora (`waveform` ou ondas de áudio em SVG) e fundo sutilmente iluminado com gradiente tonal de 8% de opacidade.