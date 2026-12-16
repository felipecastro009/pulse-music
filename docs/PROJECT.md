# Pulse Music: documento único do projeto

Fonte única de verdade. Todo agente lê este arquivo antes de trabalhar e o atualiza no mesmo commit de cada mudança. Regras de conduta ficam em `AGENTS.md`.

## Intenção

Felipe quer uma experiência premium, com "acabamento próximo a aplicativos de músicas conhecidos, sem simplesmente encher só de animações". O app deve rivalizar em usabilidade com Spotify, Apple Music e YT Music, mantendo o design próprio do Pulse. Quando houver dúvida, vale "a melhor experiência possível", em todos os idiomas e nos modos claro e escuro.

## Estado atual

- Versão: `1.0.0-beta.6` (versionCode 15), branch `release/v1.0.0-beta.6`. Pré-releases públicas no GitHub: v0.9-alpha até v1.0.0-beta.4 (Felipe decidiu em 2026-12-13 mantê-las públicas). Não há tag depois da beta.4 neste repositório.
- Branches locais: a release atual e `fix/googlevideo-403` (erro 403 nos links do googlevideo). As antigas viraram tags locais `archive/*` em 2026-12-13. No remoto, `main` é a base publicada.
- Stack: Kotlin, Compose, Material 3 Expressive, Media3 (ExoPlayer e MediaSessionService), Room, Coil, InnerTube próprio (`InnerTube.kt`), minSdk 26, targetSdk 36, retrato fixo no manifesto. Catálogo e busca via YouTube Music; MusicBrainz para lançamentos regionais; Gemini opcional (chave do próprio usuário). Sem WebView na interface; a única WebView é o login Google. A resolução de stream usa uma escada de clientes InnerTube (`VisionOs.kt`), só no caminho anônimo.

### Conteúdo da beta.6 (commits desde a beta.4, mais recente primeiro)

- Haptics de limiar ao arrastar a capa e o mini player para trocar de faixa (a5cadf9).
- Região do catálogo usada como `gl` nas chamadas ao YouTube Music, com passo de escolha no onboarding (87896fd).
- Arrastar a capa do player revela a capa vizinha e faz crossfade de título e artista (bcbba55).
- Mini player colapsa em bolha de capa ao rolar para baixo e reabre ao inverter a rolagem (7ec118a, e3e86d2); fica acima da navegação flutuante (0dd76d4).
- Fechar o player por arraste exige puxada lenta mais longa: limite de 24% para 40% do curso (12dda08, `PlayerSettle.kt`).
- Bolha do mini player refeita conforme o Cider: keyframes medidos, anel de progresso desenhado ao longo do contorno "cookie" com a mesma onda do slider (1167b3e, 917b07f, cfd5f37, 8b04eb8, 75cc73a, d495fb4).
- Haptics ao arrastar a barra de progresso e título do player pausado durante o arraste (b348861, 0345c6f).
- Navegação flutuante respeita movimento reduzido (ac0c47e).
- Player mostra de onde a reprodução começou (fad2140); oferece tocar músicas parecidas quando a fila acaba (16cc126).
- Preparação da versão (faf1c6c).
- Revertidos em 2026-12-13 porque Felipe não gostou: letras dentro do player (590c949, revert f87f038) e fila como sheet sobre player compacto (29dfdd0, revert 79e6a4f). A fila continua como tela cheia sobre o player; letras continuam em tela própria.

### Problemas abertos

- O build release tem `YTM_PILOT` e `REAL_PLAYBACK` ligados e assinatura debug. Decisão adiada por Felipe.
- Lint zerado (`./gradlew :app:lintDebug` passa com 0 erros).
- Áudio anônimo fica em cerca de 130 kbps; formatos de 258 e 269 kbps do Premium exigem assinatura ou token, o que é contorno e fica fora do escopo (DEC-RAES-033).

## Preferências de Felipe

Aprovado:

- 2026-12-04: Home "Saudação Viva + Pulso de Ambiente" ("ficou legal, pode avançar"); seção de podcasts opção 1; nome Pulse Music com ícone preto e branco; capas de playlist já prontas por consistência visual.
- 2026-12-09: exibição da capa do player (virou ajuste de Aparência); ícone "Resonant P"; ação "Voltar a ouvir".
- 2026-12-10: botões de ação, "Sobre o álbum" com opção 1, pílula larga favorita; semver a partir de 1.0.0-beta.2.
- 2026-12-11: ícone do dia.
- 2026-12-12: bolha do mini player igualada ao Cider (keyframes medidos, progresso ao longo do contorno cookie), haptics de limiar e de seek.
- 2026-12-13: redesign "Mistura" aprovado (navegação A, player/letra/fila B com `B-Player.html` como referência); player e mini player sempre seguem a paleta derivada da capa — paleta clara da capa no modo claro e paleta escura da capa no modo escuro (sem transição claro → escuro); modo vídeo removido do player (topo limpo, 100% foco em áudio); barra de progresso com onda (`ExpressiveProgress`) unificada em bolha, mini player, player expandido e Letra; na Busca, trocar os chips de humor genéricos por categorias/descobertas reais do YouTube Music.
- 2026-12-14: barra de navegação flutuante aprovada na **Opção 1** (DNA Pulse fosco/tonal com ícone acima do rótulo + física de arraste 1:1 com `Animatable`, mola amortecida ao soltar sem salto, escala tátil e anel sutil durante o arraste, respeitando `reducedMotion()`).
- 2026-12-14: modo escuro trocado do azul-marinho frio (`#111318`/`#252932`/`#343E4F`) para **Grafite Profundo / Obsidiana Quente** (`#0F0E0D`, container `#1C1A18`, seleção `#2B2825`, tinta `#F2EFE9`, muted `#A8A298`, acento neutro `#E8DED1`) espelhando o papel quente do modo claro sem smearing OLED.
- 2026-12-14: limpeza de código morto (stack obsoleto de modo vídeo em `MusicModel`/`Media3Transport`/`YouTubeMusic`/`VisionOs`, composables antigos pré-Mistura em `Browse`/`NowPlaying`/`Podcasts`/`Design` e 128 strings de vídeo sem uso nos 32 idiomas) e remoção de warnings do compilador Kotlin.
- 2026-12-14: correções da auditoria de motion, consistência e performance: `FloatingTokens` e `NeutralOutline` alinhados ao Grafite Profundo quente (`#22201D`/`#383430`/`#EFECE6`), `reducedMotion()` aplicado ao reorder da fila e playlists (`MotionSystem.spatialSpec()`), liberação de `AudioEffectsController` e `PlaybackServiceBridge` em `release()`/`onCleared()`, throttle de 120 ms no progresso de download (`OfflineDownloadManager`) e hoisting de `collectAsStateWithLifecycle()` fora de `LazyColumn` em `HomePersonalization` e `TrackDetails`.
- 2026-12-14: **Fase 0 (Quick Win — Inteligência Musical) 0.1:** ativado `relatedBrowseId` (`MPTRt*`, aba Relacionados do YouTube Music) em `InnerTube.kt` (`parseRelatedTab`) e `YouTubeMusic.kt` (cache LRU de 32 entradas + intercalação com `RDAMVM` em `relatedTracks` + `relatedArtistsForTrack`), coberto por `RelatedTabParserTest`.
- 2026-12-14: **Fase 0 (Quick Win) 0.2:** migração Room `v1 → v2` (`MIGRATION_1_2` em `LocalLibrary.kt`) adicionando `play_events` e `track_feedback`, coletor de telemetria real em `MusicModel.kt` (`playedMs`, `completionRatio`, `skippedEarly < 30s`, `repeated`, `hourBucket 0..7`, `sourceType`), `toggleDislikeTrack` e suporte a `privateSession`.
- 2026-12-14: **Fase 0 (Quick Win) 0.3:** criado `DiversityEngine.kt` v1 (deduplicação canônica de clones `ao vivo`/`acústico`/`remaster`/`part.`/`karaoke`/`slowed`, cooldown de 4 faixas por artista, exclusão de `dislikedIds` e `earlySkippedIds` da sessão, e helper de *Frozen Horizon* de 2 faixas) plugado em `Autoplay.kt` + `MusicModel.kt`, coberto por `DiversityEngineTest`.
- 2026-12-14: **Fase 0 (Quick Win) 0.4:** toggle **Sessão privada** em Configurações (`AppLanguages.kt` + `MainActivity.kt`) e ação **Não recomendar** em `TrackActionsSheet` (`NowPlaying.kt`), traduzidos nos 32 idiomas (`lintDebug` = 0 erros). Fase 0 concluída e instalada no OPPO.
- 2026-12-14: **Podcasts Opção A (inspiração Brink) 1/3:** `01 Continuar ouvindo` atualizado com pílula **`Retomar · X min`** + **`Resumo IA`**, `03 Novos episódios` promovido acima de `Programas em destaque` com chips de filtro com contador (`Todos · N`, `Em andamento · N`, `Baixados · N`), traduzido nos 32 idiomas.
- 2026-12-14: **Podcasts Opção A 2/3:** nova tela editorial de **Detalhe do Episódio** (`PodcastEpisodeDetailScreen` em `Podcasts.kt`, rota `podcast-episode/{id}` em `MainActivity.kt`) unificando capa em degradê, link para o programa, sinopse completa (`episodeContext`), capítulos, **Resumo Gemini IA** e **Busca de trechos**.
- 2026-12-14: **Podcasts Opção A 3/3:** corrigido bug de fechamento ao digitar na busca de transcrição (`PodcastExcerptSheet.kt` migrado de `ModalBottomSheet` para `Dialog` tela-cheia com `imePadding()`); removida faixa duplicada do player de podcast em `NowPlaying.kt` e consolidados os 4 controles no rodapé em tamanhos fixos sem textos (`✦`, `1x`, `🌙`/`15m`, `☰`, nunca mudando de largura ao tocar).
- 2026-12-14: barra de navegação flutuante atualizada para o estilo **cápsula limpa só com ícones grandes (`24 dp`) + círculo ativo concêntrico (`52 dp`)** (referência Nubank aprovada por Felipe), mantendo arraste 1:1 com `Animatable`, *haptic* e `contentDescription` nos 32 idiomas (`MainActivity.kt`), e **par `[cápsula 240 dp + 12 dp + bolha 56 dp]` centralizado como unidade simétrica** (`MiniCollapse.kt`, `MiniMorph.kt`, `MainActivity.kt`).
- 2026-12-14: persistência e restauração da última reprodução ao reabrir o app (`restorePaused` em `Playback.kt`, snapshot em `playback_state` em `MusicModel.kt`, coberto por `TransportPlaybackEngineTest.restorePausedRestoresStateAndLoadsOnToggle`). Release `v1.0.0-beta.6` autorizada por Felipe para publicação no GitHub.
- Processo (2026-12-10): ver opções em HTML antes de implementar; aprovar a direção visual antes ("Quero aprovar a direção visual antes da implementação"); validar no celular antes do próximo beta; dados reais em vez de mocks nos testes de aparelho.

Rejeitado:

- 2026-12-04: Home "sem vida" ou "poluída"; cópia do Prism ("escolhas rápidas"); gêneros e humores genéricos; botões Ver álbum e Artista que destoam; textos que parecem gerados por IA; transição claro para escuro; cartão "Letra -> História"; "Remova o DJ"; cores do modo claro escuras demais.
- 2026-12-09: animações "ingessadas" (entrar em Configurações); contorno azul de cor dinâmica no "Voltar a ouvir".
- 2026-12-10: mudança no play quando o título é longo; telas de podcast e rádio quebradas; descrição truncada com "..." colada às informações do álbum.
- 2026-12-11: "Não gostei de nada até agora" após as ondas de design guiadas por auditoria (HIG, fidelidade ao Stitch, design-audit): revertidas. Pesquisa com design ruim; dois botões para a mesma ação (manter só "gerar novamente").
- 2026-12-11: telas menores ou parciais para letras e sheets parciais "não combinam com o material expressive".
- 2026-12-13: fila como sheet e letras dentro do player.
- Padrão geral: auditorias de design automáticas e animação por animação. Felipe prefere referência concreta (Cider, gravação) a regra abstrata.

## Direção de design

- Base: Material 3 Expressive, nativo, editorial, imersivo. Outfit Variable em todos os papéis tipográficos (`ResonanceTypography.kt`). Cider é a referência de motion (2026-12-12). Stitch (`references/stitch`) é contexto histórico; Felipe autorizou divergir dele quando o uso no aparelho pedir (DEC-RAES-034), preservando identidade do Pulse, movimento reduzido, alvos de 48 dp e rótulos de acessibilidade.
- Destinos primários: Início, Podcasts, Buscar, Biblioteca, em navegação flutuante (ícone acima do rótulo, cápsula neutra, indicador com morph, 56 dp de altura, 288 dp de largura padrão, margens de 16 dp). O mini player usa as mesmas margens, 60 dp de altura mínima, e colapsa em bolha de 56 dp.
- Superfícies: tom da arte da faixa para player e mini player; tom da entidade para detalhes; grafite neutro como fallback. Translucidez com desfoque real em modo Hybrid (`SurfaceContinuity.kt`: Off, Tonal, Hybrid; mini player 89%, barra 87%), proteção tonal como fallback. A faixa pausada continua carregada (mini player e paleta preservados).
- Telas de detalhe (álbum, playlist, artista): cabeçalho colapsável com título único que viaja até o botão voltar (`AdaptiveCollapsingHeader.kt`) e `MusicActionGroup` idêntico (56 dp, raio 28 dp, ações secundárias só com ícone, excedentes no menu). `ContentTopBar`: 64 dp mais inset, círculo de 44 dp, alvo de 48 dp.
- Linhas de faixa: `SearchTrackItem` (busca, biblioteca, curtidas, downloads), `AlbumTrackItem`, `PlaylistTrackItem`, `ArtistPopularTrackItem`, `QueueTrackItem`. Sem cards individuais. Equalizador congela na pausa. Faixa e ocorrência na fila têm identidades distintas.
- Player: capa protagonista, controles conectados (Orbital no mini, Sculpted no expandido), slider com onda durante play e reto na pausa (`ExpressiveProgress`), troca de faixa pelo arraste da capa, ações em `TrackActionsSheet`.
- Motion: `MotionSystem` global, molas amortecidas sem overshoot, tudo interrompível e reversível, `MotionSystem.reducedMotion()` respeitado (remover loops decorativos e transformações grandes, manter feedback essencial), sem efeito contínuo em segundo plano. Um único progresso 0 a 1 interpola capa e container entre mini e player expandido; cancelar volta à âncora. Animar em draw ou `graphicsLayer`, sem recompor a raiz por quadro. Haptics em limiar, seek e confirmação, nunca por quadro.
- Dados reais não podem quebrar o layout: títulos de 1 a 2 linhas com reticências, emoji, CJK e RTL tratados, campos ausentes tratados, capa ausente ou lenta usa placeholder tonal com espaço reservado, texto sobre capa mantém contraste, fonte em 1,5x, estados de carga, erro e offline com acabamento premium. Alvos de toque de 48 dp, contraste 4,5:1 para texto comum e 3:1 para elementos pertinentes.
- Anti-padrões: Liquid Glass; copiar a interface de YouTube Music, Spotify ou Prism; WebView para UI; cor fixa fora do sistema de paletas; screenshot como capa; alvos abaixo de 48 dp; dois títulos concorrentes no cabeçalho de detalhe; rótulos de navegação ao lado dos ícones; saltos geométricos em transições compartilhadas; animação decorativa sem suporte a movimento reduzido; aprovar visual só por descrição textual.
- Arquitetura: módulo único `app`, pacote `com.resonance.music`. Estado de reprodução em um `StateFlow<Playback>` (`Playback.kt`, `Media3Transport.kt`, `SonaPlaybackService.kt`, `MusicModel.kt`); dados em `InnerTube.kt`, `YouTubeMusic.kt`, `MusicBrainz.kt`, `LocalLibrary.kt` (Room); UI em `MainActivity.kt`, `Browse.kt`, `NowPlaying.kt`, `EditorialDetail.kt`, `Podcasts.kt`, `Lyrics.kt`; idiomas em `AppLanguages.kt` e `res/values*`. Sem analytics e sem chave embutida; sessões ficam só no aparelho.

## Decisões em vigor

Histórico completo (RAES, orçamentos, infraestrutura autônoma, versões V1 a V19) fica no git: `git log -- docs/DECISIONS.md`.

- DEC-RAES-006 (2026-12-02): código do Prism e do BitChord pode ser reaproveitado sob GPLv3, com inventário por arquivo, avisos preservados e SPDX. A licença não resolve termos de uso do YouTube.
- DEC-RAES-015 (2026-12-02): o app é GPLv3 (`LICENSE` na raiz). Login Google autorizado, feito por Felipe no aparelho, credenciais só no armazenamento do app. Media3 autorizado.
- DEC-RAES-016 (2026-12-02): decifração de `sig` e `n` autorizada; excluídos DRM, conteúdo protegido (`isProtected`) e PoToken via BotGuard.
- DEC-RAES-017 (2026-12-02): login por WebView em `accounts.google.com` lendo cookies de `music.youtube.com`; sessão em armazenamento privado, fora do backup, com botão de sair que limpa cookies. É a única WebView permitida.
- DEC-RAES-019 (2026-12-03): capas oficiais do YouTube Music via Coil (3.6.3), sem gravar em disco fora do cache e sem URL de imagem em log.
- DEC-RAES-020 (2026-12-03): dados reais em vez de mocks (mocks só em testes); regra de design com dados reais (ver Direção de design).
- DEC-RAES-023 (2026-12-03): detalhes de lançamentos abrem a edição real; vidro com desfoque (89% e 87%) com fallback tonal; capas em resolução compatível com a superfície; filtro Artistas consulta artistas diretamente; sem rótulo repetido de origem dos dados.
- DEC-RAES-024 (2026-12-03): catálogo regional (Brasil padrão, alterável em Configurações, independente de GPS); "Novidades para você" a partir de favoritos e histórico; consultas em segundo plano canceladas ao sair de foco.
- DEC-RAES-025 (2026-12-03): nova tentativa curta em falha ou 503 na prateleira regional; metadados primeiro, capas depois com correspondência única; Ver álbum e Ver artista validam o identificador encontrado.
- DEC-RAES-026 (2026-12-03): rotas reais de álbum, artista e playlist usam a mesma composição editorial; a capa da entidade define a paleta.
- DEC-RAES-027 (2026-12-03): catálogo via InnerTube (busca, artista, álbum, playlist, `FEmusic_home`, recomendações da fila); Início editorial personalizado; `TrackActionsSheet` como `ModalBottomSheet` na paleta da faixa; `PredictiveBackHandler`, `tactilePress`.
- DEC-RAES-033 (2026-12-11): chamadas de player com sessão logada removidas (retornavam HTTP 400); `VisionOsClient.player` usa só o caminho anônimo.
- DEC-RAES-034 (2026-12-12): região do catálogo define `gl` (catálogo, depois país do sistema, depois BR); arraste da capa troca de faixa (limite de 72 dp ou fling acima de 650; 144 dp para crossfade completo); bolha do mini player (colapsa com 24 dp de rolagem, reabre com 12 dp inversos); fechar o player só acima de 40% do curso.
- 2026-12-13: letras dentro do player e fila como sheet rejeitadas e revertidas. Releases anteriores permanecem públicas.
- 2026-12-13: redesign "Mistura" aprovado por Felipe (navegação A, player/letra/fila B com `B-Player.html` como referência; paletas derivadas da capa — clara no modo claro e escura no modo escuro; Busca com categorias reais do YouTube Music). Ver "Próximo trabalho".
- Pendente de Felipe: empacotamento do release (flags do piloto e assinatura); fonte e licença das letras (LRCLIB foi a primeira opção técnica; permissão de exibição de terceiros em verificação).
- Atribuição: dados do MusicBrainz exigem atribuição na documentação do projeto; `RESONANCE_MB_USER_AGENT` vem do ambiente e o contato nunca é versionado.

## Próximo trabalho: redesign "Mistura" (aprovado em 2026-12-13, em execução)

Esta seção é o roteiro completo para qualquer agente continuar.

### Situação

- Em 2026-12-13 Felipe pediu direções de design para o app inteiro ("qualquer coisa no app pode ser mudado"). Foram feitas três: A "Papel" (o Pulse de hoje, mais calmo), B "Capa" (escuro, a cor da capa pinta tudo) e C "Expressivo" (formas M3 Expressive, blocos tonais). O agente recomendou a mistura: navegação na linha A, player, letra e fila na linha B. Os mockups estão em `docs/design/mistura/`.
- **Aprovado por Felipe em 2026-12-13:**
  - Direção Mistura aprovada, com `B-Player.html` como referência do player.
  - Conflito 1 resolvido (atualizado): player e mini player acompanham o tema do app sempre derivados da capa — paleta clara derivada da capa no modo claro, paleta escura derivada da capa no modo escuro (mantendo a preferência de 04/12 sem transição claro → escuro).
  - Conflito 2 resolvido: trocar os chips genéricos de humor do `M-Buscar.html` por categorias/descobertas reais vindas do catálogo do YouTube Music.
  - Paleta dinâmica preservada: acento e fundo do player vêm sempre da paleta da arte da faixa (fallback grafite neutro `NeutralDark`).
- **Progresso:** Telas 1 a 8 do redesign Mistura, ajustes 9.1–9.3 nas telas de detalhe, correção do padding inferior com mini player recolhido, pendências técnicas (`onPlayWhenReadyChanged` + limpeza de logs de debug `gl`/`googlevideo`), refatoração de conteúdo da tela de Podcasts, limpeza dos 9 erros pré-existentes de `lintDebug` e preparação local do release `v1.0.0-beta.6` (`CHANGELOG.md` + `assembleRelease` + instalação no aparelho) concluídos. Aguardando validação final de Felipe e permissão explícita antes de qualquer push ou publicação.

### Mockups (`docs/design/mistura/`)

Arquivos HTML de 390x844 px (1 px = 1 dp). Dependem de um `support.js` do editor e podem não renderizar sozinhos; servem como especificação: leia o CSS inline. Capas são gradientes abstratos e a letra é fictícia.

- `A-Inicio.html`: Início na linha A.
- `M-Transicao.html`: protótipo animado Início, mini player, player, letra e fila. A lógica de estados e tempos está na classe `Component` no fim do arquivo.
- `M-Biblioteca.html`, `M-Podcasts.html`, `M-Buscar.html`: destinos na linha A.
- `B-Player.html`, `B-Letra.html`: player e letra de referência na linha B.

### Especificação

Navegação (linha A), modo claro. O modo escuro ainda não foi desenhado: usar grafite neutro com a mesma estrutura.

- Cores de referência: fundo `#F4EFE7`, texto `#1D1916`, texto secundário `#6B6159`, acento `#A4502F` (no app, da paleta da faixa), chips `#E8E0D4`, mini player `#EADFD2`, navegação `#FBF8F3`.
- Título da tela 34 sp peso 600; seções numeradas ("01", "02") em 14 sp na cor de acento ao lado do título da seção, 22 sp peso 600.
- Listas em linhas, sem cards: capa de 56 dp (raio 12; artista redondo), título 17 sp peso 500, subtítulo 14 sp. Alvos de 48 dp.
- Mini player e navegação flutuante como hoje (ver Direção de design).
- Início: saudação (eyebrow em caixa alta e título), "01 Voltar a ouvir" em linhas, "02 Estações para você" em carrossel de quadrados de 128 dp, raio 20.
- Biblioteca: título com botões buscar e "+" à direita; chips Tudo, Playlists, Álbuns, Artistas; linha "Recentes · N itens"; "Músicas curtidas" e "Baixadas" viram linhas da lista; o card "Importar do Spotify" sai da tela e vai para o menu do "+".
- Podcasts: campo de busca em pílula de 52 dp; "01 Continuar ouvindo" como uma linha com barra de progresso de 4 dp e botão retomar de 48 dp; "02 Programas em destaque" em grade de 3 colunas de capas quadradas (raio 16) com nome abaixo; "03 Novos episódios" em linhas. O resumo com IA sai da vitrine e vai para a tela do episódio.
- Buscar: campo de busca em pílula; "Recentes" com ação "Limpar" e linhas; "Explorar" em chips de 44 dp (ver conflito 2).

Player, letra e fila (linha B), sempre escuros nos dois temas.

- Fundo: tom escuro da arte da faixa (referência `#1E0F09`), texto `#FFF6EE`.
- Player (`B-Player.html`): capa de ponta a ponta no topo (cerca de 470 dp) que escurece em degradê até o fundo; título 30 sp peso 700 com curtir ao lado; artista 17 sp; barra de progresso reta de 6 dp com tempos; play circular de 84 dp branco, anterior e próxima soltos; "mais opções" no canto superior direito; rodapé com botões redondos de letra e fila e "Tocando de" entre eles.
- Letra (`B-Letra.html`): tela cheia, nunca parcial; linhas em 34 a 36 sp peso 800; linha atual opaca, as outras entre 20% e 45% de opacidade.
- Fila: tela cheia "A seguir", linhas com capa de 48 dp e alça de arraste.
- Transição (`M-Transicao.html`): o mini player cresce até a tela toda e a capa de 48 dp vira a capa de ponta a ponta; o fundo passa do claro para o tom da capa; a navegação desce 40 dp e some; o conteúdo do mini some em 120 ms e o do player entra com 180 ms de atraso. No app, usar o progresso único 0 a 1 que já interpola mini e player e as molas do `MotionSystem`, interrompível e com `reducedMotion()`.

Diferenças conhecidas entre `M-Transicao.html` e `B-Player.html` (o protótipo simplificou, sem intenção): faltam curtir e "mais opções"; "Tocando de" subiu para o topo; letra e fila viraram pílulas com texto; título 28 em vez de 30 e play 80 em vez de 84; capa de 440 dp com máscara em vez de 470 dp com degradê. Até Felipe decidir, `B-Player.html` é a referência do player.

### Ordem de implementação (após aprovação)

Uma tela por commit, com este documento atualizado no mesmo commit. Localizar os arquivos com `grep` (ponto de partida: `Browse.kt`, `Podcasts.kt`, `NowPlaying.kt`, `Lyrics.kt`, `MainActivity.kt`).

1. [Aprovado em 2026-12-13] Player escuro com capa de ponta a ponta + mini player na paleta escura da capa (`47f40ae`, `c34e14d`).
2. [Aprovado em 2026-12-13] Transição mini para player (`f8c2766`) + paleta adaptativa derivada da capa nos modos claro e escuro (`795f412`).
3. [Aprovado em 2026-12-13] Letra em tela cheia no novo estilo (`a656b21`).
4. [Aprovado em 2026-12-13] Fila em tela cheia no novo estilo (`91146b9`) + remoção do modo vídeo do player e barra com onda unificada (`2a9c396`).
5. [Aprovado em 2026-12-13] Biblioteca (`79ae38d`).
6. [Aprovado em 2026-12-13] Podcasts (`981fda0`, destaque de Continuar ouvindo `c0ea320`; refatoração de conteúdo de Podcasts anotada para depois em "Outras pendências").
7. [Aprovado em 2026-12-14] Buscar (`2d75fbb`).
8. [Feito — aguardando validação no aparelho] Início (`A-Inicio.html`) -> cabeçalho limpo com eyebrow horizontal em caixa alta + saudação 34 sp SemiBold + avatar/conta à direita (removidos rail vertical `-90°` e faixa `home-pulse-strip`); chips de filtro na linha A ("Tudo" + chips reais do YouTube Music); "01 Voltar a ouvir" em linhas limpas sem cards (56 dp raio 12 dp); "02 Estações para você" em carrossel de quadrados 128 dp (raio 20 dp); demais prateleiras com `MisturaSectionTitle` numerado. Verificado `assembleDebug`, `testDebugUnitTest`, `lintDebug` (9 erros pré-existentes) e instalado no OPPO.
9. [Próximo passo, proposto em 2026-12-14] Telas de detalhe (álbum, playlist, artista): manter a estrutura atual, sem redesenho. Elas já foram aprovadas ("Sobre o álbum" opção 1, pílula larga favorita e botões de ação em 2026-12-10), já usam linhas sem cards e título único (`AdaptiveCollapsingHeader.kt`, `MusicActionGroup`), e o tom da entidade faz a ponte entre a navegação clara e o player na paleta da capa. Só ajustes de consistência com a linha A, um commit por item:
   1. [Feito — aguardando validação no aparelho] Linhas de faixa (`AlbumTrackItem`, `PlaylistTrackItem`, `ArtistPopularTrackItem` via `TrackLabel` em `MusicTracks.kt`) com a mesma tipografia das listas de Biblioteca e Buscar: título 17 sp peso 500, subtítulo 14 sp, alvo de 48 dp. -> verificar: nomes longos, emoji, faixa tocando, fonte em 1,5x.
   2. [Feito — aguardando validação no aparelho] Títulos de seção do artista ("Populares", "Álbuns" e demais via `SectionTitle` em `Browse.kt`) no estilo de `MisturaSectionTitle` sem número (22 sp SemiBold, 26 sp lineHeight). -> verificar: artista com poucas seções e com todas.
   3. [Feito — aguardando validação no aparelho] Mini player e navegação flutuante idênticos aos das telas da linha A (`MainActivity.kt`: `FloatingNavigation` usa sempre `Neutral` + `playerTones`, sem mudar para `frame` da entidade ao entrar em detalhes). -> verificar: entrar e sair de cada detalhe com música tocando e pausada.
   Não mexer em cabeçalho colapsável, `MusicActionGroup`, "Sobre o álbum" nem na paleta da entidade sem pedido de Felipe. Validar no aparelho com álbum, playlist e artista reais antes de cada commit.

Felipe valida cada tela no próprio celular antes da próxima. Se ele rejeitar, `git revert` do commit e registrar a rejeição em "Preferências de Felipe".

### Outras pendências

- [Feito] Refatorar o conteúdo da tela de Podcasts: separados "Seus programas" (seguidos + da conta em carrossel horizontal) de "Programas em destaque" (grade deduplicada), "Novos episódios" combinado de `feed.shelves` + `feed.quickPicks` (deduplicado de Continuar ouvindo), até 2 prateleiras regionais extras de `FEmusic_podcasts` e fallback regional em `YouTubeMusic.kt` (sem `"podcast brasil"` fixo).
- Release: flags do piloto e assinatura debug, decisão adiada por Felipe.
- Visto uma vez no build com letra no player e fila em sheet (já revertidos), sem diagnóstico: a faixa trocou sem toque em pular. Observar se repete.
- Nada foi enviado ao remoto. Push e release só com permissão explícita de Felipe.

## Releases do Wave

O workflow `.github/workflows/release.yml` cria um rascunho no GitHub. A publicação é manual.

### Configuração inicial

Criar o ambiente `wave-release` no GitHub, restringir a tags `v*` e exigir revisão de Felipe antes da assinatura. Proteger também a criação dessas tags. Usar a mesma chave de distribuição para todas as atualizações e manter uma cópia segura fora do Git.

- Registrar como segredos do ambiente `WAVE_RELEASE_KEYSTORE_BASE64` (keystore em Base64 numa linha), `WAVE_RELEASE_STORE_PASSWORD`, `WAVE_RELEASE_KEY_ALIAS` e `WAVE_RELEASE_KEY_PASSWORD`.
- Definir a variável de ambiente do GitHub `WAVE_RELEASE_CERT_SHA256` com o SHA-256 do certificado de distribuição em hexadecimal minúsculo, sem separadores. Conferir a impressão digital por uma fonte independente do APK gerado.

### Cada versão

1. Revisar os commits convencionais (`feat`, `fix`, `perf` etc.) e escolher a versão SemVer. Usar `vX.Y.Z` ou os sufixos `-alpha.N`, `-beta.N` e `-rc.N`. Para continuar a sequência atual, o exemplo é `v1.0.0-beta.7`, `versionName = "1.0.0-beta.7"` e `versionCode = 16`. Incrementar o código a cada distribuição.
2. Mover as mudanças aprovadas de `[Unreleased]` para uma seção própria do CHANGELOG.md, por exemplo `## [v1.0.0-beta.7] - AAAA-MM-DD`. O corpo dessa seção vira as notas do GitHub. Incluir mudanças verificadas e limitações conhecidas.
3. Integrar em `main` e conferir o commit aprovado. Somente com autorização para iniciar a release, criar uma tag anotada nesse commit com `git tag -a v1.0.0-beta.7 -m "Wave 1.0.0-beta.7"` e enviar apenas essa tag com `git push origin refs/tags/v1.0.0-beta.7`. Nunca reutilizar uma tag publicada.
4. Conferir testes, lint e build otimizada com catálogo e reprodução reais no Actions. Aprovar a assinatura após verificar o commit. O rascunho inclui o APK assinado e o arquivo `.apk.sha256`. Versões de teste recebem a marca de pré-release.
5. Baixar os anexos e executar `shasum -a 256 -c wave-1.0.0-beta.7.apk.sha256`, ajustando a versão. Validar o APK no OPPO, incluindo login, reprodução, avanço, fila e atualização sobre versão anterior com a mesma assinatura. Revisar as notas e publicar manualmente após aprovação.

## Como trabalhar

- Verificação de motion e de layout: gravar o vídeo de referência (por exemplo o Cider no aparelho) e o app no aparelho, e comparar quadro a quadro em timestamps equivalentes. Não aprovar por leitura de código nem por descrição.
- Instalação: gerar o APK debug com o comando de `AGENTS.md`, instalar com `adb install -r`, abrir o app e conferir a funcionalidade tocada antes de entregar. Informar commit e o que foi (e o que não foi) verificado no aparelho.
- Os APKs gerados ficam fora do repositório, em pasta local.
- Cada mudança entra em um commit, com este documento atualizado no mesmo commit.
- Reproduzir o defeito antes de corrigir; confirmar com evidência (log do aparelho, captura) em vez de supor.
