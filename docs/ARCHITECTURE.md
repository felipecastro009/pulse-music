# Arquitetura

## Proposta inicial

Kotlin + Jetpack Compose + Material 3 Expressive, Gradle wrapper, Kotlin DSL, version catalog. Verificar compatibilidade AGP/Kotlin/JDK/SDK e disponibilidade das APIs atuais antes de fixar versões. Proposta applicationId com.resonance.music, minSdk 26 (reavaliar), target/compile SDK compatíveis instalados; pt-BR. Single activity, edge-to-edge, Navigation Compose, UDF/MVVM, StateFlow, coroutines, lifecycle-aware collection. Inicialmente módulo app com packages core/designsystem, core/motion, core/model, core/data, core/playback, feature/{home,search,library,album,playlist,artist,player,lyrics,queue}; evitar modularização prematura. Repository interfaces e FakeCatalogRepository determinístico; PlaybackController com estado único, fila, shuffle/repeat, posição e eventos; simulação marcada ou Media3 com áudio local autorizado. Coil/imagens locais, extração de paleta com Material Color Utilities ou equivalente, DataStore para preferências, Room só se necessário. Não usar rede no MVP. Futuro: investigar APIs oficiais, termos de uso, reprodução e autenticação antes de integrar YouTube Music; não assumir acesso a catálogo ou áudio. Android Auto em fase posterior via MediaSession, condicionado à reprodução real. Não incluir tokens, cookies, chaves ou arquivos privados.

## Estado implementado na V3

O protótipo Android funciona offline com catálogo fictício, busca local, favoritos e buscas recentes persistidos, fila controlada pelo estado de reprodução simulado e versos fictícios. O `Catalog` fornece dados determinísticos e o `MusicModel` concentra o estado do protótipo, com persistência local via `SharedPreferences`. A V3 refina a interface e o movimento, incluindo as transições do player e da biblioteca. A separação abaixo orienta trabalho futuro. [Handoff da V3](../HANDOFF.md) · Evidências da V3: `validation/ui-review-v3/REPORT.md` (fora do repositório versionado)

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

Consulte [Contratos](PROVIDER_CONTRACTS.md), [Internacionalização](INTERNATIONALIZATION.md), [Cache](CACHE_STRATEGY.md), [Licenciamento](LICENSE_REVIEW.md), [Prism](PRISM_AUDIT.md), [BitChord](BITCHORD_AUDIT.md) e [Proposta V10](V10_PROPOSAL.md). A aprovação externa da V8 e o primeiro provedor permanecem pendentes.

## V16 · CatalogRepository e mapeamento de arte na UI

Estado no início da V16 (lido no código):

- `CatalogRepository` é a interface de catálogo (`Catalog.kt:59`). Há duas implementações: o singleton fictício `Catalog` (`Catalog.kt:104`) e o adaptador do piloto MusicBrainz (`MusicBrainz.kt:97`). `MusicModel`, `Playback`, `DemoFixtures` e as telas de exploração recebem o repositório por parâmetro (`MusicModel.kt:14`, `Playback.kt:70`, `DataReadiness.kt:25`, `Browse.kt:56`).
- O domínio ainda carrega recursos Android: `Record.art` é um `Int` de `R.drawable` (`Catalog.kt:7`), e a UI compara `record.art == R.drawable.mustard` (`Design.kt:242`) (V9-03-F02, V15-03-F01). Em Browse.kt, NowPlaying.kt e MainActivity.kt não há chamadas `Catalog.`; a única fica em `MusicBrainz.kt`, e `MusicModel` usa `Catalog` como valor padrão do repositório (V9-03-F01 a reconfirmar na V16-08).

Arquitetura-alvo (em implementação na V16-01):

- O domínio (`MusicModel.kt` e o modelo de `MusicBrainz.kt`) não importa `android.*` nem referencia `R.drawable` ou `R.mipmap`. A arte é identificada por uma chave neutra de domínio.
- A UI resolve essa chave para o recurso visual em um único mapeamento na camada de apresentação, que também concentra regras visuais hoje baseadas em comparação de drawable.
- Browse.kt, NowPlaying.kt e MainActivity.kt acessam dados só por `CatalogRepository`, sem referência direta ao singleton `Catalog`.
- Os textos visíveis vêm de `R.string`/`stringResource`, inclusive a etiqueta de simulação.

Os critérios verificáveis por grep estão em [V16-PLAN](plans/V16-PLAN.md) (linhas 10 a 12). Esta seção deve ser revista quando a V16-01 for integrada.
