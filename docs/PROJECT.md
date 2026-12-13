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

- `Media3Transport` não escuta `onIsPlayingChanged`.
- O build release tem `YTM_PILOT` e `REAL_PLAYBACK` ligados e assinatura debug. Decisão adiada por Felipe.
- Logging só de debug do trabalho de região (googlevideo e `gl`) a limpar.
- Lint com 9 erros pré-existentes (ver `AGENTS.md`).
- Áudio anônimo fica em cerca de 130 kbps; formatos de 258 e 269 kbps do Premium exigem assinatura ou token, o que é contorno e fica fora do escopo (DEC-RAES-033).

## Preferências de Felipe

Aprovado:

- 2026-12-04: Home "Saudação Viva + Pulso de Ambiente" ("ficou legal, pode avançar"); seção de podcasts opção 1; nome Pulse Music com ícone preto e branco; capas de playlist já prontas por consistência visual.
- 2026-12-09: exibição da capa do player (virou ajuste de Aparência); ícone "Resonant P"; ação "Voltar a ouvir".
- 2026-12-10: botões de ação, "Sobre o álbum" com opção 1, pílula larga favorita; semver a partir de 1.0.0-beta.2.
- 2026-12-11: ícone do dia.
- 2026-12-12: bolha do mini player igualada ao Cider (keyframes medidos, progresso ao longo do contorno cookie), haptics de limiar e de seek.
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
- Pendente de Felipe: empacotamento do release (flags do piloto e assinatura); fonte e licença das letras (LRCLIB foi a primeira opção técnica; permissão de exibição de terceiros em verificação).
- Atribuição: dados do MusicBrainz exigem atribuição na documentação do projeto; `RESONANCE_MB_USER_AGENT` vem do ambiente e o contato nunca é versionado.

## Como trabalhar

- Verificação de motion e de layout: gravar o vídeo de referência (por exemplo o Cider no aparelho) e o app no aparelho, e comparar quadro a quadro em timestamps equivalentes. Não aprovar por leitura de código nem por descrição.
- Instalação: gerar o APK debug com o comando de `AGENTS.md`, instalar com `adb install -r`, abrir o app e conferir a funcionalidade tocada antes de entregar. Informar commit e o que foi (e o que não foi) verificado no aparelho.
- Os APKs gerados ficam fora do repositório, em pasta local.
- Cada mudança entra em um commit, com este documento atualizado no mesmo commit.
- Reproduzir o defeito antes de corrigir; confirmar com evidência (log do aparelho, captura) em vez de supor.
