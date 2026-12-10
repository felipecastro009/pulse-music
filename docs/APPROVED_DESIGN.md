# Design aprovado (invariantes)

Resumo consolidado com IDs estáveis. Detalhes em [DECISIONS](DECISIONS.md), [COMPONENTS](COMPONENTS.md), [MOTION](MOTION.md).

| ID | Invariante |
|---|---|
| AD-001 | Kotlin, Jetpack Compose, Material 3 Expressive (1.5.0), Outfit Variable em todos os papéis tipográficos |
| AD-002 | Edge-to-Edge, orientação vertical (retrato temporário no manifesto, targetSdk 36) |
| AD-003 | MotionSystem global (continuidade, reversibilidade, interrupção, resposta ao gesto, redução de movimento) |
| AD-004 | Mini player Orbital; capa Proposta A; player expandido Sculpted; MusicActionGroup |
| AD-005 | SearchTrackItem e variantes especializadas de TrackListItem (álbum, playlist, artista, fila); identidade de faixa distinta da ocorrência |
| AD-006 | SurfaceContinuitySystem e AdaptiveCollapsingHeader; Adaptive Hybrid Edge-to-Edge Continuity, Opção F |
| AD-007 | Navegação flutuante com Início, Podcasts, Buscar e Biblioteca; ícones acima dos textos; cápsula externa neutra com translucidez discreta |
| AD-008 | Paletas separadas: ScreenPalette, PlaybackPalette, NavigationPalette, NeutralPalette; grafite neutro como fallback |
| AD-009 | Uma faixa pausada continua sendo mídia carregada (mini player e paleta preservados) |
| AD-010 | Alvos de toque de 48dp; superfícies tonais; ContextualColorHarmony |

## V19 · Invariantes de catálogo real

- O mini player e a barra flutuante mantêm fundo translúcido com desfoque no modo Hybrid compatível. A proteção tonal entra como fallback, conforme DEC-RAES-023.
- As capas são solicitadas com resolução compatível com a superfície. O placeholder tonal reserva a geometria enquanto a imagem carrega ou quando o provedor não dispõe dela.
- Lançamentos do Início abrem detalhes com a mesma hierarquia visual de Álbum e Playlist. O estado da fonte determina as ações disponíveis.
- A atribuição MusicBrainz fica na documentação do projeto. As superfícies exibem status da consulta quando isso ajuda a pessoa a agir.
