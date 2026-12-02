# Referências aprovadas

| Referência | Papel |
| --- | --- |
| Brink | Direção artística e expressividade. |
| Stitch | Referências visuais e composição das telas. |
| Material 3 Expressive | Fundamento do DesignSystem. |
| Prism | Estudo de catálogo, busca, recomendações, modelos de domínio, cache, biblioteca e recuperação de falhas de rede. |
| BitChord | Estudo de arquitetura de reprodução, fontes musicais extensíveis, fila, sessões de mídia, processamento de áudio e gestos do player. |

[Brink](../references/brink/original.webp) · [Stitch](../references/stitch/) · [Material 3 Expressive](https://developer.android.com/jetpack/androidx/releases/compose-material3) · [Prism](https://github.com/Yigder/Prism) · [BitChord](https://github.com/kushagrasinghx/BitChord)

## Prism

Os nomes Kotlin indicados foram localizados na árvore da branch `main`. A checagem confirma a presença dos arquivos. A auditoria futura deverá fixar a revisão e avaliar o comportamento antes de usar achados para definir contratos. [Árvore do Prism](https://github.com/Yigder/Prism/tree/main)

| Arquivo ou área | Foco de estudo |
| --- | --- |
| `YouTubeMusic.kt`, `InnerTube.kt` | Fronteiras de acesso ao catálogo e conversão das respostas de origem. |
| `Parser.kt`, `Models.kt` | Normalização de respostas e representação do domínio. |
| `HomeCache.kt` | Cache da tela inicial, invalidação e comportamento offline. |
| `LibraryRepository.kt` | Contratos de biblioteca, favoritos e persistência. |
| `SearchRank.kt` | Ordenação dos resultados de busca. |
| `NetworkRetry.kt` | Recuperação de falhas de rede, limites e reintentos. |
| Implementações de letras e recomendações | Provedores, normalização da sincronização e composição das recomendações. |

## BitChord

Os nomes Kotlin indicados foram localizados na árvore da branch `main`. A auditoria futura deverá fixar a revisão e avaliar as implementações. [Árvore do BitChord](https://github.com/kushagrasinghx/BitChord/tree/main)

| Arquivo ou área | Foco de estudo |
| --- | --- |
| `MusicSource.kt`, `SourceRegistry.kt`, `SourceResolver.kt` | Extensibilidade, registro e resolução de fontes. |
| `QueueCoordinator.kt` | Estado e operações da fila. |
| `PlaybackService.kt`, `PlayerConnection.kt`, `StableSessionPlayer.kt` | Serviço de reprodução, sessão de mídia e conexão com a interface. |
| `PlayerSheetMotion.kt` | Gestos interativos e transições do player. |
| `AccountSessions.kt` | Fronteiras entre sessões de conta e reprodução. |
| `CrossfadeController.kt` | Coordenação de transições entre faixas. |
| `Models.kt` | Modelos e contratos de estado do player. |
| Implementações de processamento de áudio | Pipeline de áudio, processamento e fronteiras com o motor de reprodução. |

## Licenciamento e escopo

Os repositórios Prism e BitChord identificam suas licenças como GPLv3 (GPL-3.0). A aprovação como referência de estudo vale para a investigação técnica. Qualquer reutilização direta de código exige análise prévia da licença aplicável à revisão e aos arquivos escolhidos, incluindo suas implicações para distribuição, e aprovação explícita antes de incorporar código. [Licença do Prism](https://github.com/Yigder/Prism/blob/38b926d082106074d33cdff68e88a2577968dbc0/LICENSE) · [Licença do BitChord](https://github.com/kushagrasinghx/BitChord/blob/a085ac6fa7690f017f10ad49a22992c68061cd5f/LICENSE)

A auditoria aprofundada é futura. A V3 permanece voltada a UI/UX e Motion Design com dados simulados. [Roadmap](ROADMAP.md) · [Arquitetura](ARCHITECTURE.md)

## V9 · fronteiras e preparação

Consulte [Contratos](PROVIDER_CONTRACTS.md), [Internacionalização](INTERNATIONALIZATION.md), [Cache](CACHE_STRATEGY.md), [Licenciamento](LICENSE_REVIEW.md), [Prism](PRISM_AUDIT.md), [BitChord](BITCHORD_AUDIT.md) e [Proposta V10](V10_PROPOSAL.md). A aprovação externa da V8 e o primeiro provedor permanecem pendentes.
