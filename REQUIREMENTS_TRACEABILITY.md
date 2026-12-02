# Resonance Expressive V7 · rastreabilidade

| Requisito | Responsável | Status | Evidência e limites |
| --- | --- | --- | --- |
| Anatomia dos resultados musicais e capa durante reprodução e pausa | MusicTracks.kt · SearchTrackItem | Implementado | Evidências historicamente citadas: `03b-resultado-unico`, `03c-reproduzindo`, `03d-pausada`; SearchTrackV7Test exercita duração, capa e semântica. Capturas V7 não estão disponíveis neste worktree. |
| Filtros Tudo, Músicas, Álbuns, Artistas e Playlists | Browse.kt · SearchFilter | Implementado | Evidências historicamente citadas: `03e-resultados-musicas`, `03f-resultados-albuns`, `03g-resultados-artistas`, `03h-resultados-playlists`. Capturas V7 não estão disponíveis neste worktree. O filtro Tudo é o estado inicial após escrever a consulta. |
| Busca única, múltipla, vazia e sugestões com teclado | Browse.kt · Search | Implementado | Evidências historicamente citadas: `03a-sugestoes`, `03b-resultado-unico`, `03e-resultados-musicas`, `03i-sem-resultados`. Capturas V7 não estão disponíveis neste worktree. Busca local sobre o catálogo fictício. |
| Biblioteca, Músicas curtidas e Downloads simulados | Browse.kt · Library · SearchTrackItem | Implementado | Evidências historicamente citadas: `04b-musicas-curtidas`, `04c-biblioteca-tocando`, `04d-downloads-simulados`. Capturas V7 não estão disponíveis neste worktree. |
| Variantes de álbum, playlist, artista e fila | MusicTracks.kt · variantes dedicadas | Implementado | Evidências historicamente citadas: `05a-album-lista`, `06a-playlist-lista`, `07a-artista-populares`, `09-fila`. Capturas V7 não estão disponíveis neste worktree. O álbum mantém a variante originalmente sem capa. |
| Fila, histórico e recomendações | NowPlaying.kt · QueueScreen | Implementado | Evidências historicamente citadas: `09-fila`, `09a-historico`, `09b-recomendacoes`. Capturas V7 não estão disponíveis neste worktree. A estrutura de fila da V6 foi preservada. |
| Navegação com os três destinos, ícones em cima e cápsula neutra | MainActivity.kt · FloatingNavigation | Implementado | Evidências historicamente citadas: `02a-nav-buscar`, `02b-nav-biblioteca`, `02c-nav-inicio`. Capturas V7 não estão disponíveis neste worktree. A disposição vertical prevalece sobre a variante horizontal intermediária. |
| Acento cromático musical e mini player em diferentes paletas | MainActivity.kt · NowPlaying.kt · MiniPlayer | Parcial | Evidências historicamente citadas: `02-mini-player`, `02d-mini-jade`, `02e-mini-ambar`, `06b-mini-mostarda`. Capturas V7 não estão disponíveis neste worktree. A navegação usa a paleta da música após o primeiro play. A referência anexada está indisponível para comparação direta. |
| Mini player, play/pausa, troca, gesto e player maximizado | NowPlaying.kt · MainActivity.kt | Implementado | Evidências historicamente citadas: `02f-mini-pausa`, `02g-mini-troca`, `02h-gesto-parcial`, `02i-gesto-reverso`, `02j-maximizado`, `02k-recolhido`. Capturas V7 não estão disponíveis neste worktree. A moldura interna e externa da V6 foram preservadas. |
| Seleção rápida | Browse.kt · Home | Não aplicável | Existe no Stitch. O protótipo atual não possui uma seção de Seleção rápida para migrar. |
| Isolar onda, progresso, recomposição, animação oculta e transição cromática | PlaybackProbe.kt · PlaybackPerformanceTest.kt | Implementado | Protocolo e resultados eram citados em `validation/ui-review-v7/metrics/PROTOCOLO.md` e `experimentos.csv`, indisponíveis neste worktree. Ensaio em debug, com recomposição sintética declarada. |
| Build, instalação, testes e pacote | Gradle · ADB · validation/ui-review-v7 | Implementado | Build, testes e hash eram citados em `validation/ui-review-v7`, diretório indisponível neste worktree. |

## V8 consolidada, visibilidade global e cabeçalho adaptativo

| Requisito | Componente | Status | Evidência e teste | Limite |
|---|---|---|---|---|
| Passagem coordenada de títulos e proteção contextual | `AdaptiveCollapsingHeader.kt`, `SurfaceContinuity.kt`, `Browse.kt` | Implementado | Sequências no diretório `comparisons`, vídeo do cabeçalho e `CollapsingHeaderTest` | Páginas que terminam antes da passagem preservam o título editorial |
| Hero, retorno flutuante e integração Edge-to-Edge | `Detail`, `AdaptiveCollapsingHeader` | Implementado | Capturas iniciais e reversas de Mostarda, Horizonte e Lucas, comparativo com a captura anterior | Testes físicos em um aparelho |
| Política central das superfícies flutuantes | `FloatingVisibility.kt`, `AppScaffold` | Implementado | `FloatingVisibilityTest`, `CatalogNavigationTest` e capturas de detalhe com a aba de origem | Configurações e autenticação não possuem fluxo nesta versão |
| Pilhas independentes de exploração e aba de origem | `MainActivity.kt` | Implementado | `CatalogNavigationTest` | Cobertura de alternância e restauração entre abas |
| Visibilidade e área inferior durante o gesto e o teclado | `FloatingVisibility.kt`, `SurfaceContinuity.kt`, `MainActivity.kt` | Implementado | Política unitária, captura do teclado, teste de interrupção e gravação do player | As variantes de navegação do Android estão pendentes |
| Proteção localizada, translucidez e fallback | `SurfaceContinuity.kt` | Parcial | Capturas de exploração, traços e rodada off/hybrid no mesmo APK | Fila e letras usam proteção tonal local. Não há cobertura visual em versões Android anteriores |
| Orbital e capa Proposta A | `NowPlaying.kt` e `Design.kt` | Implementado | Recortes do mini player, medidas do teste `PlaybackGeometryTest`, fixture de largura compacta | Originais aprovados em imagem ausentes |
| Sculpted, morfologia e dimensão adaptativa | `NowPlaying.kt` e `Design.kt` | Implementado | Recortes dos controles em reprodução e pausa, vídeo de transição | Originais aprovados em imagem ausentes |
| Paleta tonal e grafite na ausência de faixa | `Design.kt`, `MainActivity.kt`, `Playback.kt` | Parcial | Capturas de paleta e testes de faixa carregada, pausa e encerramento | Tema claro e todas as combinações de paleta carecem de validação física |
| Transformação compartilhada e reversível | `MainActivity.kt`, `NowPlaying.kt` | Implementado | Gravação de gestos, capturas intermediárias e `PrototypeNavigationTest` | Animações desativadas no Android seguem pendentes |
| Cadência de desenho e desempenho | `NowPlaying.kt`, medições em `metrics` | Parcial | gfxinfo e Perfetto no OPPO, separados por cenário e rodada | APK debug, sem conclusão causal sobre Buffer Stuffing |
| Dados variáveis, carregamento, erros e letras | `DataReadiness.kt`, `Browse.kt`, `NowPlaying.kt` | Parcial | Fixtures determinísticas e evidências em `data-readiness` | Casos ampliados de acessibilidade e imagens de outras proporções pendentes |
| Referências definitivas no repositório | `references/approved/README.md` | Pendente | Inventário registra os originais ausentes e a precedência aprovada | Comparativos usam Stitch histórico e V7 |
| TalkBack, três botões, redução de movimento | Protocolo físico de acessibilidade | Pendente | Sem evidência física para os três modos | Configurações globais do OPPO preservadas |

## V9 · preparação arquitetural e auditoria consolidada

| ID | Origem e requisito | Status | Componente e evidência | Limites |
|---|---|---|---|---|
| V9-01 | V8/9 · consolidação e proveniência | Parcial | Inventário, APK local, SHA-256, capturas V9, changes | Workspace sem .git; diff contra cópia de entrada; auditoria externa da V8 pendente |
| V9-02 | V8/9 · Orbital, Proposta A e Sculpted | Implementado | NowPlaying/Design; PlaybackGeometryTest; capturas e recortes; [auditoria visual (tarefa RAES V9-04)](validation/raes/V9/reports/V9-04.md) | Imagens definitivas de aprovação indisponíveis |
| V9-03 | V8/9 · Opção F, cabeçalhos, visibilidade | Parcial | SurfaceContinuity, AdaptiveCollapsingHeader, AppScaffold; CatalogNavigationTest, FloatingVisibilityTest, CollapsingHeaderTest; [auditoria visual (tarefa RAES V9-04)](validation/raes/V9/reports/V9-04.md) | Fila/letras com proteção local; cobertura física dos fluxos de sistema e clipping com escalas extremas pendente |
| V9-04 | V9 · catálogo e fronteira de dados | Parcial | CatalogRepository, CatalogSearch e CatalogPage; EngineContractsTest; [auditoria de arquitetura (tarefa RAES V9-03)](validation/raes/V9/reports/V9-03.md) | Provedor local; Browse ainda usa Record; estados de I/O e paginação ampla da Home pendentes |
| V9-05 | V9 · máquina de estados e motor simulado | Parcial | PlaybackController, PlaybackPhase e SimulatedPlaybackEngine; PrototypeTest e EngineContractsTest; [auditoria de arquitetura (tarefa RAES V9-03)](validation/raes/V9/reports/V9-03.md) | Buffering/falha e restauração pós-processo ainda sem implementação real |
| V9-06 | V9 · múltiplas paletas | Parcial | MainActivity mantém conteúdo e proteções da página e minimizado musical; captura de detalhe; [auditoria visual (tarefa RAES V9-04)](validation/raes/V9/reports/V9-04.md) | Harmonização perceptual e revisão visual externa pendentes |
| V9-07 | V8/9 · Data-Ready | Parcial | DataReadiness, Browse; fixtures offline, listas longas, capas ausentes e letras; capturas locais; [auditoria de arquitetura (tarefa RAES V9-03)](validation/raes/V9/reports/V9-03.md) | Paginação na Home, menús por todas as capacidades e variações de arte pendentes |
| V9-08 | V9 · internacionalização | Parcial | AppLanguages, XML e plurals; configurações nativas e recursos iniciais em sete idiomas; [auditoria de arquitetura/i18n (tarefa RAES V9-03)](validation/raes/V9/reports/V9-03.md) | Cobertura integral, validação em todos os idiomas, pseudolocalização, APIs antigas e RTL pendentes |
| V9-09 | V9 · cache e persistência | Parcial | MusicModel e CACHE_STRATEGY; preferências existentes preservadas | Cache remoto, restauração pós-processo e invalidação não implementados |
| V9-10 | V9 · Prism, BitChord e licenciamento | Implementado | PRISM_AUDIT, BITCHORD_AUDIT, LICENSE_REVIEW, fontes com hashes; [auditoria de licenças (tarefa RAES V9-05)](validation/raes/V9/reports/V9-05.md) | Análise estática; viabilidade contratual do primeiro provedor ainda pendente |
| V9-11 | V7–V9 · desempenho | Parcial | Relatório e dados gfxinfo/FrameTimeline identificam build e cenário; [auditoria de desempenho (tarefa RAES V9-06)](validation/raes/V9/reports/V9-06.md) | Equivalência de benchmarks e 60/90/120 Hz não demonstrados |
| V9-12 | V9 · testes e auditoria visual/acessibilidade | Parcial | Testes host e dispositivo, imagens/ensaios disponíveis listados no manifesto; [auditoria de acessibilidade e segurança (tarefa RAES V9-07)](validation/raes/V9/reports/V9-07.md) | TalkBack, três botões, redução de movimento e cobertura do fluxo inteiro exigem rodada dedicada |
| V9-13 | V9 · proposta V10 | Implementado | V10_PROPOSAL, com dependências e aprovações | Integração externa ainda não iniciada |

## Auditorias RAES da V9

Os IDs abaixo identificam tarefas de auditoria do RAES, não os requisitos de mesmo número na matriz V9 acima. Em particular, a tarefa **RAES V9-08** tratou de documentação e rastreabilidade; o requisito **V9-08** é internacionalização e permanece na linha correspondente da matriz.

| Tarefa RAES | Tema e associação na matriz | Relatório |
|---|---|---|
| V9-03 | Arquitetura, fronteira do catálogo, motor simulado, Data-Ready, persistência e i18n; requisitos V9-03, V9-04, V9-05, V9-07, V9-08 e V9-09 | [V9-03](validation/raes/V9/reports/V9-03.md) |
| V9-04 | Fidelidade visual (Orbital, Proposta A e Sculpted), motion e contraste; requisitos V9-02, V9-03 e V9-06 | [V9-04](validation/raes/V9/reports/V9-04.md) |
| V9-05 | Pesquisa de licenças e viabilidade técnica; requisito V9-10 | [V9-05](validation/raes/V9/reports/V9-05.md) |
| V9-06 | Desempenho; requisito V9-11 | [V9-06](validation/raes/V9/reports/V9-06.md) |
| V9-07 | Acessibilidade e segurança estática; requisito V9-12 | [V9-07](validation/raes/V9/reports/V9-07.md) |
| V9-08 | Documentação e rastreabilidade; não corresponde ao requisito V9-08 de internacionalização | Revisão independente falhou com HTTP 400 (`Missing 'file'`); ver registro abaixo |

A tarefa **RAES V9-08** é a consolidação documental registrada no candidato `00fb51a746`; o requisito **V9-08** da matriz acima é internacionalização. O registro de rastreabilidade marca `review:sentinel=fail`. Verificação dos artefatos de execução preservados na raiz do repositório, fora dos worktrees, conforme conferida pela revisão independente da V10-01:

- **Execução V9-08 (falha histórica):** o `schema.json` da execução declara `file` em `properties` dos achados, mas o omite de `required`. O `03-review/codex.stdout` da mesma execução confirma HTTP 400 com `Missing 'file'`. O esquema efetivamente enviado era, portanto, o antigo.
- **Execução V10-01 (corrigida):** o `schema.json` da execução inclui `file` em `required`, e o executor passa esse arquivo ao Codex via `--output-schema`. A revisão independente da V10-01 concluiu sem o erro.

A falha da revisão da tarefa RAES V9-08 permanece registrada como histórica. O candidato `00fb51a746` segue preservado no histórico Git; não se declara aprovação retroativa.
