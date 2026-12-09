# V19 · Auditoria da experiência visual

As lentes de descoberta e reprodução do RAES compararam as rotas com os PNGs em `references/stitch` e as decisões consolidadas. O Sentinel revisou a navegação, a continuidade de superfície e a cobertura de validação. As decisões V8 e DEC-RAES-023 prevalecem nas diferenças da navegação flutuante e do player.

| Superfície | Diferença encontrada | Ajuste ou limite |
| --- | --- | --- |
| Início | O piloto omitia chips de descoberta. O histórico usava linhas de busca. | Preferências em chips e histórico com capas em grade. Lançamentos regionais conservam a capa só quando a associação é verificada. |
| Buscar | A abertura sem consulta perdia a exploração por ritmo. Resultados MusicBrainz sem arte podiam mostrar a mesma imagem fictícia. | Cartões tonais acionam consultas por ritmo. Resultados ausentes usam placeholder e dispensam o rótulo repetido de provedor. |
| Biblioteca | Playlists locais apareciam como linhas genéricas, inclusive no modo grade. | Lista e grade exibem capa disponível, nome e contagem. Favoritos e playlists locais continuam persistidos. |
| Álbum e lançamentos | Detalhe real com cabeçalho genérico e paleta desconectada. | Capa, título, crédito, contagem, cabeçalho colapsável e transição tonal. Reprodução depende de edição e faixa correspondentes. |
| Artista e discografia | Perfil real tinha cabeçalho genérico e discografia em lista. | Cabeçalho editorial e discografia em grade. A ausência de foto verificada usa placeholder. O fallback pode mostrar a faixa e músicas do mesmo artista, sem afirmar popularidade. |
| Playlist | Playlists locais e remotas tinham composições diferentes. | Mesmo enquadramento. Controles agrupados aparecem quando existem faixas reproduzíveis. |
| Player | Espaços verticais diluíam a hierarquia. Crédito incompleto podia deixar separador isolado. | Composição mais compacta e metadados renderizados conforme disponibilidade. |
| Mini player e navegação | Detalhes iniciados pelo Player podiam perder a aba de origem e a barra. | Rotas mantêm a aba. A barra segue a tela de detalhe e o mini player acompanha a faixa. O modo Hybrid aplica o vidro aprovado quando disponível. |
| Fila e histórico | Histórico real tinha toque sem efeito. Recomendações ficavam expostas sem dados. | Reprodução a partir do histórico real. Aba de recomendações depende de conteúdo. |
| Letras | A arte do cabeçalho podia divergir do que tocava. | A mesma arte e paleta de reprodução. Exibição de letras de terceiros continua sujeita à DEC-RAES-022. |
| Configurações e login | Sem referência visual equivalente no Stitch. | A auditoria manteve os controles nativos e o fluxo manual de login de debug. |
| Estados de rede | Alguns caminhos deixavam uma tela quase vazia quando a consulta falhava. | Os detalhes mantêm a estrutura, comunicam indisponibilidade e exibem a faixa de origem quando conhecida. |

O tour com fixture verifica regressões das telas de referência. A aceitação das rotas reais exige o APK piloto no OPPO, com captura de reprodução, de álbum, de artista e da barra flutuante. A disponibilidade de faixas, capas e perfis depende dos resultados dos provedores.

Quando houver uma capa original e uma variante de resolução superior, o app solicita as duas sem bloquear a primeira pela segunda. A variante substitui a imagem original quando estiver pronta. Se o perfil de artista pelo MusicBrainz falhar, o detalhe iniciado pela faixa consulta também os lançamentos do YouTube Music e mostra em grade os resultados com crédito correspondente.

No player expandido, distribuir o espaço livre entre capa, créditos, ações, progresso e transporte com intervalos limitados pela altura disponível. A verificação de campo usa ONE-Sounds no piloto, com a faixa “Eu Amo os Lugares Altos / Sião é Minha Casa” para cobrir título de duas linhas e capa real.

Quando o perfil tem discografia verificada e nenhuma foto, a primeira capa disponível pode fornecer as cores do perfil. O retrato mantém o placeholder tonal. Quando a faixa veio da busca sem identificador de álbum, o detalhe verifica as primeiras edições do mesmo artista antes de associar uma capa ou uma lista de faixas.

No OPPO, o piloto confirmou reprodução, título em duas linhas, capa e ações de ONE-Sounds. A rota Ver artista exibiu Álbuns e singles e a Fila abriu. Na última revisão, Abrir álbum passou a resolver Live At Home VI, com 13 faixas, mini player e aba Buscar preservados. Build, lint e 108 testes unitários passaram. O tour de regressão com fixture não localizou a Fila pela automação. A Fila foi confirmada no piloto, e a instrumentação completa e a escala de fonte 1,5× seguem pendentes para este APK.

## Rodada de polimento flagship, InnerTube e loop RAES (2026-12-03)

- **Migração do catálogo para InnerTube (`InnerTube.kt`, `YouTubeMusic.kt`):** busca paralela (músicas, álbuns, artistas com fotos oficiais e playlists), `RemoteArtistScreen` (`ytm-artist/{id}`) com cascata de foto real (`artistPage → ChannelExtractor banners/avatars → thumbnail da busca → capa verificada`), barra `Seguir | Rádio | Aleatório`, `Ano • Tipo` na discografia, seção **Sobre** expansível (`animateContentSize`) e artistas relacionados; recomendações reais na Fila via `next`.
- **Início estilo Apple Music (`Browse.kt`, `MainActivity.kt`):** ambient glow sutil no topo, remoção do sino morto, `Rádio rápida` com `48.dp` e `AutoAwesome`, chips preenchidos com temas vivos (`FEmusic_home` + temas curados), `EditorialFeatureCard` (`216 × 268 dp`) com gradiente extraído da capa, prateleiras reais de 3 páginas do `FEmusic_home` (suportando `watchEndpoint` / `watchPlaylistEndpoint` / `browseEndpoint`) e seção dinâmica baseada no artista ouvido — eliminando prateleiras sem capa.
- **Player, Mini Player, `TrackActionsSheet` e Motion:** `ModalBottomSheet` M3 Expressive (`TrackActionsSheet`) unificando Player e `TrackMenu` (com rolagem, `navigationBarsPadding` e fechamento ao concluir `AddToPlaylistDialog`), eliminação do flash azul ao abrir álbum/artista (propagação de `trackTones` + `FloatingTokens.missingArtwork`), remoção da cápsula extra nos controles Sculpted, respiração da capa (`0.94×` na pausa), `tactilePress`, `PredictiveBackHandler`, `LocalSurfaceContinuity` em `compositionLocalOf` sem recomposição por frame, `Equalizer` congelando na pausa e suspenso atrás do Player expandido.
- **Achados RAES fechados (Lens/Pulse + Sentinel/Nexus):** deduplicação de `videoId` em `searchTracks()`, preservação de cabeçalho e offset de entradas na paginação de playlist InnerTube + URL-encoding do token, fechamento automático do Player ao abrir álbum/artista na mesma rota, `ytmLoading` na Busca, `playYtmPlaylist` real nos Mixes, layout sem colisão no hero de artista em 1,5×, `ensureBootstrap()` sem travar offline e limpeza de código morto/warnings.
- **Validação:** `testDebugUnitTest` (110/110), `lintDebug` e `assembleDebug` (piloto real) verdes; APK instalado e verificado no OPPO (`3B164G00G8S00000`).
