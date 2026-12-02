# Arquitetura

## Proposta inicial

Kotlin + Jetpack Compose + Material 3 Expressive, Gradle wrapper, Kotlin DSL, version catalog. Verificar compatibilidade AGP/Kotlin/JDK/SDK e disponibilidade das APIs atuais antes de fixar versões. Proposta applicationId com.resonance.music, minSdk 26 (reavaliar), target/compile SDK compatíveis instalados; pt-BR. Single activity, edge-to-edge, Navigation Compose, UDF/MVVM, StateFlow, coroutines, lifecycle-aware collection. Inicialmente módulo app com packages core/designsystem, core/motion, core/model, core/data, core/playback, feature/{home,search,library,album,playlist,artist,player,lyrics,queue}; evitar modularização prematura. Repository interfaces e FakeCatalogRepository determinístico; PlaybackController com estado único, fila, shuffle/repeat, posição e eventos; simulação marcada ou Media3 com áudio local autorizado. Coil/imagens locais, extração de paleta com Material Color Utilities ou equivalente, DataStore para preferências, Room só se necessário. Não usar rede no MVP. Futuro: investigar APIs oficiais, termos de uso, reprodução e autenticação antes de integrar YouTube Music; não assumir acesso a catálogo ou áudio. Android Auto em fase posterior via MediaSession, condicionado à reprodução real. Não incluir tokens, cookies, chaves ou arquivos privados.

## Estado implementado na V3

O protótipo Android funciona offline com catálogo fictício, busca local, favoritos e buscas recentes persistidos, fila controlada pelo estado de reprodução simulado e versos fictícios. O `Catalog` fornece dados determinísticos e o `MusicModel` concentra o estado do protótipo, com persistência local via `SharedPreferences`. A V3 refina a interface e o movimento, incluindo as transições do player e da biblioteca. A separação abaixo orienta trabalho futuro. [Handoff da V3](../HANDOFF.md) · [Evidências da V3](VALIDATION.md)

## Direção futura aprovada

A separação é de responsabilidades. Os limites de módulos e as assinaturas dos contratos ficam para a fase de definição do domínio.

| Responsabilidade | Fronteira pretendida |
| --- | --- |
| Interface e DesignSystem | Apresentar estados e ações do domínio em Compose com os componentes visuais aprovados. |
| MotionSystem | Coordenar gestos, transições, animações e preferências de movimento. |
| Domain Models | Representar faixas, artistas, álbuns, playlists, fila e letras com tipos independentes dos provedores. |
| Catalog Engine | Orquestrar exploração, busca e recomendações sobre o catálogo. |
| Playback Engine | Gerenciar a sessão de mídia, o transporte, a posição e a fila. |
| Music Repository | Oferecer contratos para consultar dados musicais e operações de biblioteca, com implementações simuladas e futuras integrações. |
| Authentication | Gerenciar o estado de autenticação e as sessões necessárias às integrações viáveis. |
| Persistence | Persistir preferências, biblioteca e outros estados locais definidos pelo domínio. |
| Network and Cache | Isolar transporte, cache, invalidação e recuperação de falhas. |
| Lyrics Providers | Consultar letras e normalizar os dados de sincronização para o domínio. |

A interface depende de estados e contratos de domínio. Implementações de repositórios e adaptadores convertem os formatos dos provedores para esses contratos. A substituição futura dos dados simulados por dados reais deve preservar as telas. Os mocks continuam como infraestrutura de desenvolvimento e testes.

A investigação de catálogo, reprodução e autenticação segue o roteiro aprovado, condicionada à viabilidade técnica e às condições de uso do provedor. [Roadmap](ROADMAP.md) · [Referências técnicas](TECHNICAL_REFERENCES.md)


## V8 consolidada e continuidade das superfícies

As três abas usam grafos de exploração separados. O AppScaffold identifica o grafo pai do destino atual e restaura a pilha salva ao voltar à aba. Destinos fora desses grafos não recebem a navegação flutuante nem o mini player. O cálculo de visibilidade está em FloatingVisibility.kt.

## V9 · fronteiras e preparação

Consulte [Contratos](PROVIDER_CONTRACTS.md), [Internacionalização](INTERNATIONALIZATION.md), [Cache](CACHE_STRATEGY.md), [Licenciamento](LICENSE_REVIEW.md), [Prism](PRISM_AUDIT.md), [BitChord](BITCHORD_AUDIT.md) e [Proposta V10](V10_PROPOSAL.md). A aprovação externa da V8 continua pendente. O primeiro provedor foi aprovado depois: MusicBrainz, em piloto de metadados (DEC-RAES-007).

## Estado implementado (V15)

Corrige V9-03-F08. O app continua num único módulo, no pacote `com.resonance.music`; a tabela de direção futura acima não descreve módulos existentes.

| Arquivo | Contrato ou componente |
| --- | --- |
| `Catalog.kt` | `CatalogRepository`: listas `records` e `tracks`, `search`, `results`, `suggestions`, `searchPage` e as consultas `suspend` paginadas `searchTracks`, `artistReleases` e `releaseEntries`, que devolvem `CatalogResult` (`Success` com `CatalogCursor` opaco, `Empty`, `Offline`, `ServiceUnavailable`, `RateLimited`, `InvalidResponse`, `NotConfigured`, `Failure`). `Catalog` é a implementação fictícia determinística. `libraryKey` separa chaves por `LibraryKind` (faixa, lançamento, artista). |
| `MusicBrainz.kt` | `MusicBrainzCatalog` implementa `CatalogRepository` sobre um `MusicBrainzTransport` injetável, com intervalo mínimo de 1 s entre requisições, `inc=` restrito a dados CC0 (`MB_ALLOWED_INC`) e User-Agent validado (sem valor válido, toda consulta devolve `NotConfigured` e nenhuma requisição sai). Além do contrato, expõe `searchReleases` e `searchArtists`. `HttpsTransport` faz HTTPS real, restrito a `https://musicbrainz.org/ws/2`. `remoteSearchSource(enabled = BuildConfig.MB_PILOT, userAgent = BuildConfig.MB_USER_AGENT, transport = HttpsTransport)` devolve `MusicBrainzCatalog?`: `null` quando o piloto está desligado. `searchRemote` busca lançamentos e depois artistas e devolve `RemoteSearch.Real` (listas e cursores) ou `RemoteSearch.Fallback` (motivo, em qualquer falha), contrato que Buscar usa em `Browse.kt`. |
| `app/build.gradle.kts` | `MB_PILOT` vale `false` por padrão e `true` no build debug; `MB_USER_AGENT` vem de `RESONANCE_MB_USER_AGENT`, lido pelo Gradle em tempo de build do debug, não em runtime. A permissão INTERNET existe só no manifesto debug. |
| `Playback.kt` | `PlaybackController` expõe `playback` e `progress` como `StateFlow` e as ações de transporte e fila. `SimulatedPlaybackEngine` o implementa sobre um `CatalogRepository`, com estados de `PlaybackPhase`. |
| `MusicModel.kt` | `AndroidViewModel` com `catalog: CatalogRepository = Catalog` (Início, Biblioteca e reprodução usam sempre o catálogo fictício) e `remote: MusicBrainzCatalog? = remoteSearchSource()` (fonte remota opcional e separada, consultada só por Buscar). Implementa `PlaybackController` e persiste a biblioteca em `SharedPreferences`. |
| `DataReadiness.kt` | `DemoFixtures` recebe um `CatalogRepository`; `ContentState` e `LyricsPresentation` modelam os estados de conteúdo das telas. |
| `AppLanguages.kt` | Idioma do app, persistido em `SharedPreferences`. |
| `PlaybackProbe.kt` | Instrumentação de progresso e contador de recomposições (`RecomposeCounter`) para depuração. |
