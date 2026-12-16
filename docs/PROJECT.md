# Wave: documento único do projeto

Fonte única de verdade. Todo agente lê este arquivo antes de trabalhar e o atualiza no mesmo commit de cada mudança. Regras de conduta ficam em `AGENTS.md`.

## Intenção

Felipe quer uma experiência premium, com "acabamento próximo a aplicativos de músicas conhecidos, sem simplesmente encher só de animações". O app deve rivalizar em usabilidade com Spotify, Apple Music e YT Music, mantendo o design próprio do Wave. Quando houver dúvida, vale "a melhor experiência possível", em todos os idiomas e nos modos claro e escuro.

## Estado atual

- Versão em preparação: `1.0.0-beta.7` (versionCode 16), branch de preparação `release/v1.0.0-beta.7`. As tags falhas anteriores (`v1.0.0-beta.7` e `v1.0.0-beta.8`, que não geraram build nem release por falhas na pipeline) foram removidas com aprovação explícita de Felipe para publicar a `v1.0.0-beta.7` de forma limpa com a nova identidade de distribuição. Todas as releases antigas foram removidas por Felipe.
- Branches locais: `release/v1.0.0-beta.7` (preparação), `fix/googlevideo-403` e `feat/wave-next` (histórico). As antigas viraram tags locais `archive/*` em 2026-12-13. No remoto, `main` contém a implementação Wave e o workflow de release; o README remoto foi preservado na integração.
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

- O build release deixou de usar a chave debug como fallback: sem as variáveis `WAVE_RELEASE_STORE_FILE`, `WAVE_RELEASE_STORE_PASSWORD`, `WAVE_RELEASE_KEY_ALIAS` e `WAVE_RELEASE_KEY_PASSWORD` o APK sai **unsigned**; a variante `internal` usa a chave debug para QA local. No release, `REAL_PLAYBACK=true` e `YTM_PILOT=true`; a assinatura de distribuição ocorre no workflow com o ambiente `wave-release`. Em 2026-12-16 Felipe autorizou uma nova identidade de distribuição; os secrets e a variável do ambiente foram configurados. Instalações da beta.6 não atualizam por cima dessa nova assinatura; não há migração automática.
- Lint zerado (`./gradlew :app:lintDebug` passa com 0 erros).
- README, `UpdateChecker` e `ListenBrainzClient` apontam para `https://github.com/felipecastro009/wave`. O `UpdateChecker` mantém HTTPS e restringe host e caminho do verificador; o fallback é a página de releases do repositório.
- Áudio anônimo fica em cerca de 130 kbps; formatos de 258 e 269 kbps do Premium exigem assinatura ou token, o que é contorno e fica fora do escopo (DEC-RAES-033).

## Wave Sync (branch local `feat/wave-sync`, 2026-12-16)

Implementação local, sem push, tag ou release. A versão continua `1.0.0-beta.7` (versionCode 16). A validação no OPPO usou somente a variante separada `com.wave.music.synctest` (label **Wave Sync**, `-PwaveSyncTest=true`); `com.wave.music` beta.7 não foi instalado, limpo nem modificado.

### Implementado

- **Conta e confiabilidade:** `AccountPages.kt` pagina respostas da biblioteca com detecção de continuação repetida; `checkSyncResponse` classifica erro HTTP 200, `STATUS_FAILED`, sessão expirada e `loggedOut`. `HttpCancellation.kt` preserva `Retry-After`, e `InnerTube.post/postOnce` propagam status HTTP e `SyncExpired`. O envio de histórico usa `registerPlayback` com validação de URL HTTPS em domínio YouTube e caminho `/api/stats/*`.
- **Fila durável e idempotente:** Room v4 (`MIGRATION_3_4`, sem migração destrutiva) adiciona `sync_outbox`, `playlist_sync`, `playlist_entry_sync`, `spotify_sync` e `sync_meta`. `SyncController` executa a fila no processo por conta, com retry exponencial, `Retry-After`, limite de tentativas, cancelamento de intenções antigas e recuperação na próxima abertura. Curtidas, álbuns e artistas usam a fila; playlists usam base local/remota, `setVideoId` por ocorrência, reconciliação de adições parciais e detecção de conflito.
- **Playlists:** publicar cria uma playlist remota privada e vinculada; sincronizar preserva duplicatas propositais, posições, renomeação, remoção, reordenação e alterações remotas. Conflitos oferecem versão Wave, versão YouTube Music ou manter ambos. Renomear, desvincular e excluir (removendo também a playlist possuída no remoto) estão disponíveis na barra da playlist local.
- **Histórico opt-in:** padrão desligado, descrição explícita em Configurações. Só envia reproduções YouTube Music públicas, não-podcast, com duração conhecida ≥ 30 s e tempo monotonicamente ouvido ≥ metade da duração (limitado a 30 s). Sessões privadas, locais, podcasts, músicas curtas, duração desconhecida e reproduções anteriores à ativação são ignoradas; a sessão fica presa à conta e à preferência do início da reprodução. O tempo é gravado via telemetria do YouTube Music (`cpn`, `ver=2`, `c=WEB_REMIX`).
- **Primeira conexão:** diálogo de prévia mostra contagens locais/remotas e novos itens antes de confirmar; “Agora não” não sincroniza. A biblioteca remota também é carregada ao entrar na conta e pode ser atualizada em “Sincronize agora”.
- **Backup:** SAF com exportação/importação JSON versionada (v1), limite de 8 MB, validação antes da restauração, prévia de contagens e restauração idempotente. Exporta apenas favoritos e playlists locais, sem cookies, tokens ou credenciais.
- **Insights e recomendações:** `ListeningInsightsScreen` ganhou seleção de período (7 dias, 30 dias, 6 meses, ano, tudo); “Voltar a ouvir” exclui faixas indisponíveis; recomendações continuam usando o perfil de gosto existente. O antigo `SyncInsights.kt`, duplicado e sem uso, foi removido.
- **Spotify:** a importação mantém metadados da origem; a playlist pode ser desativada individualmente e atualizada manualmente apenas adicionando músicas novas, sem remover edições locais.
- **Interface e idiomas:** card de sincronização em Configurações, barra de sincronização nas playlists locais, diálogos de conflito e prévia, 53 novas chaves traduzidas nos 32 arquivos de idioma. O pt-BR foi revisado manualmente para usar “Sincronização”, “histórico de reprodução” e “reproduções”.

### Validação no OPPO (aparelho `3B164G00G8S00000`)

- `com.wave.music.synctest` foi instalado com `adb install -r`, preservando dados; a sessão foi feita manualmente por Felipe. A beta.7 original permaneceu com versionCode 16, versionName `1.0.0-beta.7` e assinatura original.
- Diálogo de primeira conexão exibido e confirmado; Configurações mostrou “Sincronizado”, contagem de pendências, última sincronização e switch de histórico.
- Playlist temporária privada **Wave Sync Test** publicada, verificada na biblioteca remota e no app oficial do YouTube Music; duplicata proposital preservada; renomeação, remoção de ocorrência, reordenação, remoção feita no app oficial trazida de volta ao Wave, exclusão local+remota e desaparecimento no app oficial confirmados. A playlist temporária foi excluída ao final.
- Backup exportado para `Downloads/wave_sync_test_backup.json` (534 B, v1, sem campos de credencial), prévia 0 favoritos · 1 playlist, restauração idempotente sem duplicar playlist/ocorrência.
- Histórico: um playback real de **Same Mistake** (James Blunt), com tempo ouvido suficiente, apareceu em “Hoje” no histórico oficial do YouTube Music. A fila avançou para uma faixa de metadados com duração 0 s durante o teste; o registro extra foi removido do histórico oficial e a política passou a ignorar duração desconhecida/curta. O banco local de teste ainda contém resíduos desse ensaio.
- `./gradlew -PwaveSyncTest=true :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` passou com 506 testes JVM (0 falhas) e lint com 0 erros (162 warnings, principalmente estilo de `SharedPreferences`; nenhum warning novo nos arquivos novos).
- A build final com as últimas correções foi reinstalada por cima da sessão existente e abriu na Home; o app original continuou com assinatura e versão inalteradas. O banco de teste está em `user_version=4` com as cinco tabelas de sincronização. `SyncStoreTest` (2 testes: consolidação/persistência da fila e reordenação preservando IDs) e `LocalLibraryTest` (3 testes) passaram via `am instrument`, sem desinstalar o app; o APK de teste foi instalado separadamente.

### Limitações e pendências conhecidas

- A fila usa um worker persistido em Room dentro do processo; não há WorkManager nem execução com o processo encerrado. Ao reabrir o app, o trabalho pendente é retomado.
- O cache da biblioteca remota continua carregando páginas a partir do zero em frio; não há cache incremental persistente. O anti-wipe cobre as operações de playlist, mas a rechecagem de 1,5 s para listas de conta não foi adicionada a todas as seções remotas.
- Playlists de terceiros salvas/read-only (`SAVED`/`READ_ONLY`) ainda não são importadas como cópia local; a publicação e o vínculo cobrem playlists locais próprias.
- Insights por período filtram as métricas existentes (tempo, faixas, artistas únicos, pico, artistas top); ainda faltam rankings de músicas/álbuns, artistas descobertos, sequência de dias e evolução do hábito. O histórico unificado não exibe a origem de cada registro.
- A sincronização contínua/periódica do Spotify não foi implementada; a atualização é manual e só adiciona correspondências novas.
- Traduções das demais 30 línguas foram geradas automaticamente e merecem revisão humana; RTL, fonte 1,5× e demais combinações de tema não foram todas exercitadas no aparelho. A validação de backup/SAF foi feita em pt-BR e tema escuro.
- Nenhuma reprodução real extra deve ser usada como teste sem nova autorização. O dispositivo e a conta pessoal de Felipe não devem ser alterados fora dos ensaios autorizados.

## Preferências de Felipe

Aprovado:

- 2026-12-04: Home "Saudação Viva + Pulso de Ambiente" ("ficou legal, pode avançar"); seção de podcasts opção 1; nome Wave com ícone preto e branco; capas de playlist já prontas por consistência visual.
- 2026-12-09: exibição da capa do player (virou ajuste de Aparência); ícone "Wave mark"; ação "Voltar a ouvir".
- 2026-12-10: botões de ação, "Sobre o álbum" com opção 1, pílula larga favorita; semver a partir de 1.0.0-beta.2.
- 2026-12-11: ícone do dia.
- 2026-12-12: bolha do mini player igualada ao Cider (keyframes medidos, progresso ao longo do contorno cookie), haptics de limiar e de seek.
- 2026-12-13: redesign "Mistura" aprovado (navegação A, player/letra/fila B com `B-Player.html` como referência); player e mini player sempre seguem a paleta derivada da capa — paleta clara da capa no modo claro e paleta escura da capa no modo escuro (sem transição claro → escuro); modo vídeo removido do player (topo limpo, 100% foco em áudio); barra de progresso com onda (`ExpressiveProgress`) unificada em bolha, mini player, player expandido e Letra; na Busca, trocar os chips de humor genéricos por categorias/descobertas reais do YouTube Music.
- 2026-12-14: barra de navegação flutuante aprovada na **Opção 1** (DNA Wave fosco/tonal com ícone acima do rótulo + física de arraste 1:1 com `Animatable`, mola amortecida ao soltar sem salto, escala tátil e anel sutil durante o arraste, respeitando `reducedMotion()`).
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
- 2026-12-15: **rebrand completo para Wave**: nome, label, `Theme.Wave`, package/applicationId `com.wave.music`, classes e recursos Wave, ícone de onda ascendente azul, documentação e strings nos 32 idiomas. O Wave instala como aplicativo separado do app anterior; os dados locais e a sessão Google antigos não migram.
- 2026-12-15: **Configurações → Integrações**: atalhos e telas para Listening Insights, SponsorBlock, Arquivos locais (FLAC/WAV/ALAC/MP3 via MediaStore) e Last.fm / ListenBrainz; credenciais ficam criptografadas em AES-GCM e o scrobbling é opcional.
- 2026-12-15: **Auditoria `wave-design-audit` aprovada por Felipe**: splash **D** (só curva), assinatura **Sound in motion.**, peso 600, intensidade **Equilibrada**, transição **Contínua**; **R0–R11 aprovados**. Execução: S1/D com curva de dois cúbicos, teto de 420 ms, handoff após o splash do sistema, sem wordmark nem ícone duplicado, só em processo frio (primeira visita fica com o onboarding; retorno quente/recriação e redução omitem); correções R0–R11 em navegação de episódio, cor da fila, semântica de download/discografia, scrim da arte compartilhada, limiares de swipe por densidade com alphas sem sobreposição, duração/artwork por identidade da faixa, contraste de letras, estados pendentes de busca/Home/Biblioteca, motion oculto do player, shimmer fora do viewport, assinatura única em Sobre e remoção de haptic duplicado no menu. Validação no OPPO em 2026-12-15: S1 (ícone do sistema → curva → Home) em processo frio, inclusive com tarefa restaurada; R0 episódio real e play lateral; R1 status bar da fila interna; R2 rótulo real “Baixar” e detalhe de álbum sem aviso falso; R4 swipe real com troca de faixa e alphas sem sobreposição; R5 log de duração rejeitando transporte antigo; R7 letras; R8 Home/Search/Library; R10 “Sound in motion.” em Sobre; R3/R9/R11 revisados por quadros e código. Pendente: 10 repetições por fluxo, stress de swipe, TalkBack, 32 idiomas, 1,5×/320 dp/RTL e perfis `gfxinfo`/Perfetto; o corte por prontidão da Home não usa um sinal confiável — a camada fica limitada a 420 ms e não captura toque.

Rejeitado:

- 2026-12-04: Home "sem vida" ou "poluída"; cópia do Prism ("escolhas rápidas"); gêneros e humores genéricos; botões Ver álbum e Artista que destoam; textos que parecem gerados por IA; transição claro para escuro; cartão "Letra -> História"; "Remova o DJ"; cores do modo claro escuras demais.
- 2026-12-09: animações "ingessadas" (entrar em Configurações); contorno azul de cor dinâmica no "Voltar a ouvir".
- 2026-12-10: mudança no play quando o título é longo; telas de podcast e rádio quebradas; descrição truncada com "..." colada às informações do álbum.
- 2026-12-11: "Não gostei de nada até agora" após as ondas de design guiadas por auditoria (HIG, fidelidade ao Stitch, design-audit): revertidas. Pesquisa com design ruim; dois botões para a mesma ação (manter só "gerar novamente").
- 2026-12-11: telas menores ou parciais para letras e sheets parciais "não combinam com o material expressive".
- 2026-12-13: fila como sheet e letras dentro do player.
- Padrão geral: auditorias de design automáticas e animação por animação. Felipe prefere referência concreta (Cider, gravação) a regra abstrata.

## Direção de design

- Base: Material 3 Expressive, nativo, editorial, imersivo. Outfit Variable em todos os papéis tipográficos (`WaveTypography.kt`). Cider é a referência de motion (2026-12-12). Stitch (`references/stitch`) é contexto histórico; Felipe autorizou divergir dele quando o uso no aparelho pedir (DEC-RAES-034), preservando identidade do Wave, movimento reduzido, alvos de 48 dp e rótulos de acessibilidade.
- Destinos primários: Início, Podcasts, Buscar, Biblioteca, em navegação flutuante (ícone acima do rótulo, cápsula neutra, indicador com morph, 56 dp de altura, 288 dp de largura padrão, margens de 16 dp). O mini player usa as mesmas margens, 60 dp de altura mínima, e colapsa em bolha de 56 dp.
- Superfícies: tom da arte da faixa para player e mini player; tom da entidade para detalhes; grafite neutro como fallback. Translucidez com desfoque real em modo Hybrid (`SurfaceContinuity.kt`: Off, Tonal, Hybrid; mini player 89%, barra 87%), proteção tonal como fallback. A faixa pausada continua carregada (mini player e paleta preservados).
- Telas de detalhe (álbum, playlist, artista): cabeçalho colapsável com título único que viaja até o botão voltar (`AdaptiveCollapsingHeader.kt`) e `MusicActionGroup` idêntico (56 dp, raio 28 dp, ações secundárias só com ícone, excedentes no menu). `ContentTopBar`: 64 dp mais inset, círculo de 44 dp, alvo de 48 dp.
- Linhas de faixa: `SearchTrackItem` (busca, biblioteca, curtidas, downloads), `AlbumTrackItem`, `PlaylistTrackItem`, `ArtistPopularTrackItem`, `QueueTrackItem`. Sem cards individuais. Equalizador congela na pausa. Faixa e ocorrência na fila têm identidades distintas.
- Player: capa protagonista, controles conectados (Orbital no mini, Sculpted no expandido), slider com onda durante play e reto na pausa (`ExpressiveProgress`), troca de faixa pelo arraste da capa, ações em `TrackActionsSheet`.
- Motion: `MotionSystem` global, molas amortecidas sem overshoot, tudo interrompível e reversível, `MotionSystem.reducedMotion()` respeitado (remover loops decorativos e transformações grandes, manter feedback essencial), sem efeito contínuo em segundo plano. Um único progresso 0 a 1 interpola capa e container entre mini e player expandido; cancelar volta à âncora. Animar em draw ou `graphicsLayer`, sem recompor a raiz por quadro. Haptics em limiar, seek e confirmação, nunca por quadro.
- Dados reais não podem quebrar o layout: títulos de 1 a 2 linhas com reticências, emoji, CJK e RTL tratados, campos ausentes tratados, capa ausente ou lenta usa placeholder tonal com espaço reservado, texto sobre capa mantém contraste, fonte em 1,5x, estados de carga, erro e offline com acabamento premium. Alvos de toque de 48 dp, contraste 4,5:1 para texto comum e 3:1 para elementos pertinentes.
- Anti-padrões: Liquid Glass; copiar a interface de YouTube Music, Spotify ou Prism; WebView para UI; cor fixa fora do sistema de paletas; screenshot como capa; alvos abaixo de 48 dp; dois títulos concorrentes no cabeçalho de detalhe; rótulos de navegação ao lado dos ícones; saltos geométricos em transições compartilhadas; animação decorativa sem suporte a movimento reduzido; aprovar visual só por descrição textual.
- Arquitetura: módulo único `app`, pacote `com.wave.music`. Estado de reprodução em um `StateFlow<Playback>` (`Playback.kt`, `Media3Transport.kt`, `WavePlaybackService.kt`, `MusicModel.kt`); dados em `InnerTube.kt`, `YouTubeMusic.kt`, `MusicBrainz.kt`, `LocalLibrary.kt` (Room); UI em `MainActivity.kt`, `Browse.kt`, `NowPlaying.kt`, `EditorialDetail.kt`, `Podcasts.kt`, `Lyrics.kt`; idiomas em `AppLanguages.kt` e `res/values*`. Sem analytics e sem chave embutida; sessões ficam só no aparelho.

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
- DEC-RAES-034 (2026-12-12; ajustado 2026-12-15): região do catálogo define `gl` (catálogo, depois país do sistema, depois BR); arraste da capa troca de faixa com limite de 72 dp ou fling acima de 250 dp/s convertido por densidade, mini player com limite de 54 dp, títulos com alphas sem sobreposição e resistência de 0,35 sem vizinho; bolha do mini player (colapsa com 24 dp de rolagem, reabre com 12 dp inversos); fechar o player só acima de 40% do curso.
- 2026-12-13: letras dentro do player e fila como sheet rejeitadas e revertidas. Releases anteriores permanecem públicas.
- 2026-12-13: redesign "Mistura" aprovado por Felipe (navegação A, player/letra/fila B com `B-Player.html` como referência; paletas derivadas da capa — clara no modo claro e escura no modo escuro; Busca com categorias reais do YouTube Music). Ver "Próximo trabalho".
- Pendente de Felipe: empacotamento do release (flags do piloto e assinatura); fonte e licença das letras (LRCLIB foi a primeira opção técnica; permissão de exibição de terceiros em verificação).
- Atribuição: dados do MusicBrainz exigem atribuição na documentação do projeto; `WAVE_MB_USER_AGENT` vem do ambiente e o contato nunca é versionado.

## Próximo trabalho: redesign "Mistura" (aprovado em 2026-12-13, em execução)

Esta seção é o roteiro completo para qualquer agente continuar.

### Situação

- Em 2026-12-13 Felipe pediu direções de design para o app inteiro ("qualquer coisa no app pode ser mudado"). Foram feitas três: A "Papel" (o Wave de hoje, mais calmo), B "Capa" (escuro, a cor da capa pinta tudo) e C "Expressivo" (formas M3 Expressive, blocos tonais). O agente recomendou a mistura: navegação na linha A, player, letra e fila na linha B. Os mockups estão em `docs/design/mistura/`.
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
- Release: flags do piloto e plano de chave/publicação continuam pendentes de decisão de Felipe; a build sem segredos gera `app-release-unsigned.apk` e a variante `internal` (debug-signed) atende QA local.
- Visto uma vez no build com letra no player e fila em sheet (já revertidos), sem diagnóstico: a faixa trocou sem toque em pular. Observar se repete.
- Nada foi enviado ao remoto. Push e release só com permissão explícita de Felipe.

### Contrato de engenharia Wave (executado em 2026-12-15)

Auditoria `wave-engineering-audit` (40 itens aprovados). Execução local sem commit, push ou publicação; instalação em aparelho autorizada por Felipe em 2026-12-15.

- **Concluídos (40/40):** todos os IDs aprovados foram implementados. UI-001 recebeu a leitura da animação de abertura em fase de desenho/camada, o `reportFullyDrawn` e contador de recomposição debug; PROD-001 recebeu um experimento local com 100 seeds sintéticas, sem rede e sem ativação visual. ARCH-001 ficou resolvido junto com CACHE-002 (o provedor é o único dono do TTL/chave da Home; o timer da tela foi removido).
- **UI-001 validado no aparelho:** a abertura registrou `splash=1` e `root=3`; depois de 5 s o `root` ficou estável em 8. Com reprodução ativa, o `root` estabilizou em 196 durante 5 s e subiu uma vez ao pausar (197), sem recomposição por quadro; o áudio foi pausado e o app ficou na Home.
- **PROD-001 (experimento local):** 100 seeds, perfis vazios e preenchidos, sem rede. Em 1000 seleções: perfil vazio/familiar e preenchido/familiar expuseram 5,0 faixas desconhecidas em média; o perfil preenchido/discovery expôs 7,0; artistas únicos e repetição ficaram em 10,0 e 0,0 nas três variantes. Nenhuma ativação visual, backend novo ou mudança de recomendação foi feita; os dados estão no teste `Prod001DiscoveryExperimentTest`.
- **Testes:** 420 testes JVM (baseline 334), 0 falhas, 89 classes; lint debug com 0 erros. `assembleDebug`, `assembleRelease` e `assembleInternal` passaram. `LocalLibraryTest` instrumentado passou (2 testes, incluindo rollback da importação); o plano SQLite do aparelho confirmou `user_version=3`, o índice `index_listening_history_playedAt_id` e uso do índice sem árvore temporária. Sem os `WAVE_RELEASE_*`, `app-release-unsigned.apk` não verifica assinatura; `app-internal.apk` verifica com certificado **Android Debug**.
- **Incidente no aparelho:** durante a validação, `connectedDebugAndroidTest` instalou o APK de teste, executou `LocalLibraryTest` e desinstalou o app ao final; como o app tem `allowBackup=false`, a sessão Google, a biblioteca local, o histórico, os downloads e os ajustes locais do OPPO foram apagados. A build debug foi reinstalada às 18:14; Felipe entrou novamente na conta depois. Não há backup local para restaurar: dados remotos sincronizáveis voltaram, mas histórico local, downloads e ajustes locais não. Nenhum dado foi recuperado ou inventado.
- **Outras limitações registradas:** REC-001 confirma histórico/estatística no flush (85%/troca), não no primeiro progresso; CACHE-001 é coberto por seams/fakes de provider/sessão; AUDIO-002 mantém o fade-out dependente do caminho de publicação/UI; AUDIO-003/004 foram testados no motor e na política, não em áudio real; NET-005 não cancela os provedores perdedores porque a camada de letras ainda não expõe cancelamento de rede (NET-004 feito para catálogo); NET-010 tem carregamento sob demanda para play/shuffle/enfileirar, não exercitado em aparelho; DB-003 não tem teste instrumentado; NET-003 tem testes de propagação de erro de backend e a UI progressiva não foi validada em cenário de categoria lenta/falha no aparelho.
- **Novos arquivos de teste:** Rec001PrivateSessionTest, Cache001SessionIsolationTest, Audio005ShuffleTest, Audio006LimiterTest, Off001OfflineCatalogTest, Off002ManifestStoreTest, Net001ArtistFallbackTest, Net002HomeContinuationTest, Net003SearchFailureTest, Net004CancellationTest, Net005LyricsCacheTest, Net006AccountLibraryTest, Net007ProfileFreshnessTest, Net008AiDiscoveryTest, Net009SearchLimitTest, Cache002HomeFreshnessTest, Cache003MatchFailureTest, Cache004SponsorBlockTest, Cache005 (casos em PodcastSummaryCacheTest), Cache006HomeFeedCoalescingTest, Mem001HistoryCapTest, Rec002ListeningTimeTest, Rec003HourBucketTest, Rec004RadioDislikeTest, Rec005VersionConsistencyTest, Bat001SponsorCoordinatorTest, Audio003PrefetchPolicyTest, Prod001DiscoveryExperimentTest, além de casos novos em YouTubeMusicSessionTest.
- **Estado final:** Felipe entrou novamente na conta após o incidente; UI-001 foi validado com reprodução ativa. O contrato de implementação está concluído. Permanecem fora deste contrato a decisão de ativação do experimento PROD-001, a publicação e a trilha de upgrade de chave.

### Auditoria UX aprovada (14 itens, 2026-12-15)

Auditoria `wave-ux-audit` (14 itens aprovados). Execução em pt-BR, sem commit, push, publicação ou geração de release; a conta de uso diário não foi desconectada. A build debug e o APK de testes foram instalados no aparelho com autorização para a validação visual e instrumentada.

- **UX-01:** download em coleção remota agora resolve as páginas restantes antes de concluir o lote, mantém a conclusão falsa enquanto há páginas pendentes, aceita falha por página com cursor para retomar e exclui indisponíveis/duplicadas. Testes: `CollectionPageLoadTest`, `CollectionDownloadBatchTest`.
- **UX-02:** o play de um trecho prepara o episódio, aguarda identidade e duração e aplica o tempo uma única vez; troca para outro episódio cancela o salto. O cartão explica, antes do toque, que iniciar o trecho substitui a reprodução atual. Teste: `PodcastExcerptPreparationTest`.
- **UX-03:** Desfazer volta a inserir a mesma ocorrência (mesmo id) e preserva a posição e edições concorrentes. O ensaio isolado passou de `ACDB` para `ABBCE`; o teste instrumentado novo de `LocalLibraryTest` passou no aparelho via `am instrument`, sem desinstalar o app.
- **UX-04:** abrir Curtidas/Downloads limpa o filtro herdado e Voltar restaura a consulta original; coleção vazia e busca sem resultado têm mensagens distintas. Ensaio da auditoria: consulta `curtidas` mostrava 0 de 3 faixas; no aparelho, a mesma consulta abriu as 25 curtidas e voltou ao termo. Teste: `UxLabelsAndTranscriptTest`.
- **UX-05:** Limpar fila deixou de aparecer no Histórico/Recomendações; a condição testada é apenas a aba Fila atual com próximas faixas. Teste: `QueueClearVisibilityTest`.
- **UX-06:** o controle de áudio em falha anuncia tentativa de nova reprodução; na coleção, erro total não usa mais a frase de lista parcial e a tentativa continua restrita à consulta. Teste: `PlaybackFailureControlTest`.
- **UX-07:** a busca de trecho diferencia carregamento, falha temporária/timeout com nova tentativa, transcrição ausente confirmada e termo sem correspondência; o limite foi ampliado para 20 s e uma resposta lenta não é mais convertida em ausência confirmada. Letras também passou a marcar timeout de provedor como resultado transitório (não cacheado) e oferece “Tentar novamente” sem sair da tela nem tocar na posição. Testes: `UxLabelsAndTranscriptTest`, `LyricsTransientTest`.
- **UX-08:** o botão de busca da Biblioteca alterna entre “Buscar na biblioteca” e “Fechar busca da biblioteca”; o campo usa o rótulo local. A aba global continua “Buscar”. Conferido no aparelho em pt-BR e em árabe (RTL).
- **UX-09:** a entrada de adição agora é anunciada como “Criar ou importar playlist”; o menu e seus dois destinos foram preservados. No aparelho, o menu mostrou criar e importar do Spotify e Voltar o fechou sem criar playlist.
- **UX-10:** no catálogo real, o vazio de Downloads diz “Nenhuma música baixada neste aparelho”; o texto de download simulado permanece apenas no catálogo de demonstração. Conferido no aparelho, inclusive com fonte ampliada.
- **UX-11:** falha inicial oferece “Tentar novamente”; “Gerar novamente” fica para substituição deliberada de resumo existente. Os testes de cache continuam cobrindo reabertura sem chamada, chave por idioma e falha preservando o resumo anterior.
- **UX-12 (investigação):** com sessão, o perfil do Início abre Ajustes; sem sessão, o mesmo controle abre o login. O outro caminho para Ajustes é o botão de “For You”, exibido apenas quando há notícias de artista ou faixas de ritmo; sem recomendações e sem conta não há entrada local para qualidade/arquivos locais. O acesso com sessão foi conferido no aparelho; o cenário sem conta não foi testado para não desconectar a conta diária. Não foi alterado.
- **UX-13 (investigação):** a rota `catalog/{tab}/personal-mix/{kind}` existe e `personalMixes` é populado, mas `Home` recebe `topOfMonth`/`retrospective` sem usá-los e não há chamada de navegação para a rota. Marcada como rota sem entrada acionável nesta revisão; nada removido.
- **UX-14:** ícones de download padronizados em `StrokeIcons.Download`/`StrokeIcons.DownloadDone` em faixa, menus, player, podcasts, Biblioteca e Ajustes; não restaram variantes Material `Download`, `FileDownload` ou `DownloadDone`. Teste estático: `UxAuditRegressionTest`.
- **Verificação:** 437 testes JVM (0 falhas, 97 classes), lint debug com 0 erros; `assembleDebug` sem gerar release. As cinco mensagens novas foram adicionadas aos 32 arquivos de idioma e o teste confere presença nas quatro variantes RTL; a tradução foi manual e ainda merece revisão humana. No aparelho, com build debug: Biblioteca em árabe/RTL com os rótulos novos, busca de `curtidas` abrindo 25 itens e retornando ao termo, menu de criar/importar abrindo e fechando pelo Voltar, vazio real de Downloads com fonte 1.5 e escala de fonte restaurada para 0.9. O teste instrumentado de UX-03 passou via `am instrument`. Depois da validação, o idioma do app foi restaurado para o sistema (português), o Modo offline foi desligado, a fonte voltou a 0.9 e o app ficou na Home com o áudio pausado. UX-01, UX-02, UX-05, UX-06, UX-07, UX-11 e UX-12 sem conta permanecem com validação JVM/estática e não foram exercitados no aparelho.

### Auditoria 02 de consistência visual — Fase 1 (VIS-01..VIS-03, 2026-12-16)

Escopo executado conforme a auditoria `wave-consistencia`: **apenas VIS-01, VIS-02 e VIS-03**. Fases 2 e 3 não foram iniciadas; aguardando revisão.

- **VIS-01:** a barra do artista agora usa a visibilidade real das barras de sistema: a foto é considerada visível quando o carregamento confirmou a imagem e o hero ainda é o primeiro item da lista. Na faixa dos indicadores (inset + 22 dp), a tela aplica scrim preto com os alfas existentes de 73% no topo e 56% no inset, ícones claros e, ao sair o hero, retorna à regra da superfície. Contra o pior fundo branco, os cálculos dão 9,59:1 no topo e 4,95:1 no inset para indicadores brancos. O estado vem de callback interno (`LocalEditorialPhoto`); nenhum token visual compartilhado novo foi criado. A transição do player continua usando a regra anterior a partir do avanço do player; o player e a fila não mudam de regra.
- **VIS-02:** o coração de Curtidas escolhe entre `Color.White` e `Color.Black` pela menor razão de contraste amostrada no gradiente atrás do símbolo (25%, 50% e 75%); se nenhuma tinta atingir 3:1, a mistura com branco é reduzida até a meta. No tema claro atual o branco continua passando e é preservado (pior ponto medido 3,52:1); no escuro o acento claro passa a usar tinta escura (pior ponto 16,24:1). Nenhuma outra capa foi alterada.
- **VIS-03:** `TrackLabel` já tinha o limite de duas linhas a partir de 1,3×; a mesma regra foi aplicada às listas de Início, Biblioteca e Fila. As linhas de episódios de podcast passaram a permitir duas linhas também na escala normal para testar prefixos iguais. As linhas crescem sem deslocar menu, duração, reprodução ou reordenação; a densidade de títulos curtos não mudou.
- **Testes/acabamento:** novo `VisualConsistencyWave02Test` cobre o scrim contra os piores fundos, a regra de visibilidade na rolagem, o coração nos dois temas e o limiar de linhas; 442 testes JVM, 98 classes, 0 falhas; lint debug com 0 erros; `assembleDebug` sem release. No aparelho, com catálogo real, foram capturados antes/depois em pt-BR a 1× e 1,5× e em tema escuro a 1×; em árabe (RTL) houve captura antes/depois a 1× e captura depois a 1,5×. O app foi restaurado para idioma do sistema, tema Sistema, fonte 0,9×, Modo offline desligado e Home com áudio pausado.
- **Fora do escopo desta fase:** VIS-04 a VIS-11, qualquer novo valor compartilhado de design, novas rotas ou alteração de dados/cache/reprodução.

### Auditoria Wave Android — seis etapas (2026-12-16)

Escopo local, sem commit, push, tag, release ou instalação. O aparelho ficou desconectado por decisão de Felipe; a validação visual e a validação instrumentada dos caminhos remotos ficam para quando ele voltar. `NowPlaying.kt` não foi editado.

- **Etapa 1 — Curtidas YTM:** `TrackLikesManager` passou a ser a fonte observável das curtidas de faixa. O estado efetivo combina favoritos locais, curtidas remotas confirmadas e a intenção pendente por faixa; alternâncias usam uma única tarefa por faixa, consolidam o toque final e serializam leitura/escrita remotas. Só remota remove apenas a remota e não cria favorito local; só local remove apenas o local; local+remota remove as duas; nenhuma cria local e envia like; falha reverte apenas a operação ainda vigente e avisa. A primeira página de `FEmusic_liked_videos` é carregada com a biblioteca; a continuação é sob demanda, deduplicada, para em cursor repetido e preserva resultados parciais. Curtidas confirmadas antes de uma leitura concorrente são protegidas contra reaparecimento. Logout, troca de conta e respostas de geração antiga são descartados; o histórico de curtidas não depende de cache local. A Biblioteca filtra a lista por estado efetivo; `NowPlaying.kt` recebe o estado correto pelo `saved` já observado. Não havia snackbar global de aviso no app; a falha usa um `Toast` curto com a string genérica localizada já existente `ai_error_generic`, sem criar um sistema de avisos. Testes: `TrackLikesManagerTest`.
- **Etapa 2 — identidade de gravação:** a identidade passou a preservar letras e números Unicode, normalizar caixa/acentos/pontuação e remover apenas ruído editorial reconhecido, inclusive após hífen. Versões preservam estúdio, ao vivo, acústico, instrumental, playback, remaster e remix, além de local/ano/turnê e remixer; créditos de feat/part em formatos diferentes convergem. Título ou artista ausente cai para o ID; covers, colaborações reais e versões distintas não são unidas. A duração continua como pista complementar em `sameRecording`/`matchingRecording`, sem virar identidade: o contrato existente de uploads da mesma versão com durações diferentes foi mantido. A chave unificada é usada em sugestões automáticas, seleção de rádio/fila, quick radio e apresentação do histórico da Home. Testes: `RecordingIdentityTest`, além dos contratos existentes preservados.
- **Etapa 3 — rádio e fila:** `selectBatch` reavalia o lote a cada escolha, preserva entraves e reduz o intervalo do artista quando faltam candidatos, sem preencher com indisponíveis, podcasts, bloqueados, seeds ou clones da fila/lote. O autoplay usa a fila vigente e o histórico transitório da sessão, inclui a geração da fila na identidade da origem e revalida a fila imediatamente antes de enfileirar. Rádio nova não bloqueia por todo o histórico permanente. O fluxo de recomendações do player e a aba de recomendações não foram editados; `startSmartRadio` continua sem chamador de UI. Testes: `AutomaticSelectionTest`, `TransportPlaybackEngineTest` e os contratos de rádio existentes.
- **Etapa 4 — Voltar a ouvir:** novo `buildListenAgain` local/remoto seleciona até cinco faixas. O local mantém a ordem decrescente de `playedAt`; o remoto sem timestamp confiável apenas preenche as vagas restantes na ordem recebida. A deduplicação por identidade de gravação ocorre antes do corte, preserva versões distintas e descarta podcasts; ausência de capa não exclui a faixa. A Home recebe uma lista dedicada e o módulo some quando vazia, mantendo a numeração sequencial dos módulos visíveis. A faixa ativa não é promovida, o destaque do módulo não se repete nas linhas e as demais seções continuam usando as fontes atuais (`quickGridTracks`). Troca de conta altera apenas a metade remota; a exclusão de sessões privadas continua no `ListeningSessionTracker`. Testes: `ListenAgainTest`.
- **Etapa 5 — visual Editorial:** o módulo real de `HomeModule.QuickGrid` passou a usar um cartão horizontal para a faixa mais recente, com margens de 24 dp, altura mínima de 100 dp, raio 21 dp, capa de 78 dp (62 dp em largura de tela até 360 dp), raio 14 dp, título 18 sp Semibold (15 sp no compacto) em até duas linhas, artista 13 sp (12 sp no compacto) e menu de 48 dp. O fundo é um gradiente tonal sutil da paleta da capa para a superfície, espelhado em RTL. As até quatro faixas seguintes usam linhas transparentes de 58 dp, capa de 46 dp com raio 10 dp, gap de 11 dp, título 15,5 sp Medium, artista 13 sp e menu de 48 dp. Foram preservados `PlaybackArtwork`, paletas/cache existentes, `playTrack`, toque longo, `TrackAction`, ripple, `tactilePress`, haptics, indicação de faixa ativa/tocando, `titleLinesForFontScale` e as chaves estáveis por faixa; não foram adicionados play extra, badge, equalizador, contorno azul, sombra ou animação. O módulo cresce/encolhe e empurra o conteúdo; o cartão não se repete nas linhas. Nenhum estilo compartilhado ou arquivo do player foi alterado.
- **Etapa 6 — verificação:** 471 testes JVM em 102 classes, 0 falhas; lint debug com 0 erros (161 avisos); `assembleDebug` passou com `applicationId` `com.wave.music`, `REAL_PLAYBACK=true` e `YTM_PILOT=true`; o APK debug está assinado com o certificado Android Debug. Nenhum release foi gerado, o aparelho não foi tocado e não houve reset, clean, stash, troca de branch, commit, push ou tag. A assinatura e o BuildConfig foram conferidos apenas localmente. Novos testes: `TrackLikesManagerTest`, `RecordingIdentityTest`, `AutomaticSelectionTest` e `ListenAgainTest`.
- **Pendências de aparelho e limitações:** validar no OPPO, quando reconectado, o coração remoto em Curtidas/menus/player, as duas contas sem contaminar dados, a paginação de curtidas, a fila/rádio, o "Voltar a ouvir" com histórico local/remoto, o cartão Editorial em pt-BR e árabe (RTL), fonte ampliada e tema claro/escuro. A primeira página de curtidas é observável ao abrir a Biblioteca; páginas seguintes são reconciliadas ao abrir Curtidas ou antes de decidir uma alternância, pois a abertura não baixa a coleção inteira. O histórico remoto não tem timestamp confiável. A aba de recomendações do player e "Tocar semelhantes" usam o caminho protegido de `NowPlaying.kt`; a aba crua não recebeu o novo filtro. `startSmartRadio` segue sem entrada acionável. O aviso de falha é um `Toast` porque não há canal global de snackbar no projeto. A validação visual e os testes instrumentados permanecem pendentes; os testes JVM cobrem a política, não o aparelho.

### Apresentação pública do Wave (2026-12-16)

README em inglês com capa própria em `docs/assets/wave-cover.png`, assinatura “Sound in motion.” e capturas em pt-BR. A página de Releases é o destino estável para instalação. Apresentar o Wave diretamente, sem narrativa de migração no README. A revisão do README não altera a versão do app nem publica uma release.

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

### Incidentes de release e preparação v1.0.0-beta.7 (2026-12-16)

- Felipe autorizou em 2026-12-16 uma nova identidade de distribuição e removeu as releases antigas. O keystore PKCS12 RSA 4096 foi gerado localmente, com cópia de backup fora do Git; os quatro secrets e a variável `WAVE_RELEASE_CERT_SHA256` foram configurados no ambiente `wave-release`. O teste local com `.github/scripts/sign-release.sh` gerou um APK assinado, e `apksigner`, `aapt` e a conferência do SHA-256 passaram. O ambiente mantém revisão obrigatória de Felipe e política de tags `v*`.
- Primeira tentativa (`v1.0.0-beta.7`, run `49816971025`): falhou na validação com `Use an annotated tag` porque o `actions/checkout` reescreveu o ref da tag anotada como lightweight. Corrigido com `git fetch --force --no-tags origin "refs/tags/$GITHUB_REF_NAME:refs/tags/$GITHUB_REF_NAME"` após o checkout.
- Segunda tentativa (`v1.0.0-beta.8`, run `49819092330`): passou a validação, mas falhou em `Install Android SDK` com `sdkmanager: command not found` (o binário fica em `$ANDROID_SDK_ROOT/cmdline-tools/latest/bin/sdkmanager` e o pacote no repositório é `platforms;android-37.0`, não `platforms;android-37`; ambos já vêm pré-instalados na imagem `ubuntu-24.04`). Corrigido definindo `ANDROID_HOME`/`ANDROID_SDK_ROOT` no workflow e verificando `platforms/android-37.0` e `build-tools/37.0.0` com fallback via `$SDKMANAGER` apenas se ausentes.
- Como nenhuma das duas tentativas gerou build, rascunho ou release, Felipe autorizou remover as tags falhas `v1.0.0-beta.7` e `v1.0.0-beta.8` e restabelecer a versão alvo para `1.0.0-beta.7` (`versionCode = 16`, seção `## [v1.0.0-beta.7] - 2026-12-16`).

### Remoção da preferência obsoleta de estilo da capa (2026-12-16)

Confirmado que `PlayerCoverStyle` era apenas uma preferência local da tela de Configurações: nenhum consumidor em `NowPlaying`, mini player, navegação, renderização de capas ou reprodução lia `playerCoverStyle`.

- Removidos o enum `PlayerCoverStyle`, o `MutableStateFlow`/`StateFlow`, `setPlayerCoverStyle`, a coleta e os parâmetros `playerCoverStyle`/`selectPlayerCoverStyle`, além da leitura/gravação de `player_cover_style`. O valor antigo pode permanecer inerte no armazenamento; não foi criada migração para apagá-lo.
- Removidos da tela de Configurações o título "Estilo da capa no Player", os botões Estúdio/Imersivo, o divisor e o container exclusivos, os imports `CropSquare`/`Wallpaper` e as três strings exclusivas nos 32 arquivos de recursos (`settings_player_cover_style`, `settings_cover_studio`, `settings_cover_immersive`). O cartão Aparência ficou somente com Tema do aplicativo; Reprodução continua em seguida com o espaçamento existente da LazyColumn.
- Nenhuma mudança no player, mini player, barra flutuante, capas, cores, equalizador, qualidade, filas ou reprodução. Naquela alteração, `versionCode` e `versionName` permaneciam 15 / 1.0.0-beta.6; a preparação subsequente definiu 16 / 1.0.0-beta.7.
- Adicionado `PlayerCoverStyleRemovalTest`: ausência de referências no código e nos 32 arquivos de strings, cartão Aparência sem divisor/container obsoleto e Reprodução preservada. Verificação completa: 493 testes JVM em 107 classes, 0 falhas; lint debug com 0 erros; `assembleDebug` com `applicationId` `com.wave.music`, `REAL_PLAYBACK=true` e `YTM_PILOT=true`; APK debug assinado pelo certificado Android Debug; `git diff --check` limpo.
- Validação no OPPO: Configurações em pt-BR, inglês e árabe, fontes 1.0× e 1.5×, temas claro e escuro; nos seis cenários (pt-BR, inglês e árabe; 1.0×/1.5×; claro/escuro) o cartão Aparência contém apenas Tema do aplicativo e a seção Reprodução aparece logo depois, sem o título ou os controles removidos. Os demais controles de reprodução (qualidade, equalizador, pular silêncio, normalizar volume, crossfade) permaneceram visíveis e com os valores preservados. Ao final, o app foi restaurado para pt-BR, fonte 1.0×, tema Sistema; as configurações temporárias de tela do aparelho usadas nas validações anteriores foram devolvidas a `screen_off_timeout=120000` e `stay_on_while_plugged_in=0`. Nenhum dado do app foi limpo e o aplicativo não foi desinstalado.
- Limitação: a matriz física foi executada em pt-BR, inglês e árabe; os demais idiomas foram verificados pela remoção dos recursos e pelo teste de ausência de referências, não abertos um a um no aparelho. Alterações locais anteriores continuam sem commit; não houve commit, push, tag ou release.

## Como trabalhar

- Verificação de motion e de layout: gravar o vídeo de referência (por exemplo o Cider no aparelho) e o app no aparelho, e comparar quadro a quadro em timestamps equivalentes. Não aprovar por leitura de código nem por descrição.
- Instalação: gerar o APK debug com o comando de `AGENTS.md`, instalar com `adb install -r`, abrir o app e conferir a funcionalidade tocada antes de entregar. Informar commit e o que foi (e o que não foi) verificado no aparelho.
- Os APKs gerados ficam fora do repositório, em pasta local.
- Nunca rodar `connectedDebugAndroidTest` no celular principal sem consentimento explícito e ciência de que o Gradle desinstala o app e apaga os dados locais; o Wave tem `allowBackup=false`. Preferir cópia, perfil descartável ou backup verificado antes.
- Cada mudança entra em um commit, com este documento atualizado no mesmo commit.
- Reproduzir o defeito antes de corrigir; confirmar com evidência (log do aparelho, captura) em vez de supor.
