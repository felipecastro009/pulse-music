# Continuidade entre agentes

A V3 de UI/UX e Motion Design continua como fase ativa. O handoff da raiz tem o ponto de partida técnico, os comandos de verificação e as pendências da V3. [Handoff da implementação](../HANDOFF.md) · [Relatório V3](../validation/ui-review-v3/REPORT.md)

| Estado | Informação para a retomada |
| --- | --- |
| Implementado | Protótipo offline com catálogo fictício e reprodução simulada, favoritos e buscas recentes locais e refinamento visual e de movimento da V3. |
| Aprovado | Brink, Stitch e Material 3 Expressive orientam o desenho. Prism e BitChord são referências técnicas para estudos futuros. A interface deve continuar independente dos provedores e os mocks permanecem como infraestrutura de desenvolvimento e testes. |
| Futuro | Auditoria das referências, definição dos contratos e integrações condicionadas ao roadmap. Qualquer reutilização de código externo exige análise de licenciamento e aprovação explícita. |

Para retomar em Codex, Claude Code ou outro agente, ler as instruções do projeto e o handoff da raiz. Usar as evidências da V3 para continuar o refinamento visual sem antecipar mudanças no catálogo, no motor de reprodução ou na autenticação. [Instruções](../AGENTS.md) · [Arquitetura](ARCHITECTURE.md) · [Roadmap](ROADMAP.md) · [Decisões](DECISIONS.md) · [Referências técnicas](TECHNICAL_REFERENCES.md)

## Registro da V4

O handoff da raiz inclui o acabamento V4, a matriz de acessibilidade, as métricas e as pendências de 120 Hz. A direção futura permanece no roadmap aprovado, com catálogo e reprodução simulados durante a preparação da interface. [Handoff da raiz](../HANDOFF.md) · [Relatório V4](../validation/ui-review-v4/REPORT.md)

## Registro da V5

A anatomia das linhas foi separada por contexto. O handoff da raiz registra as variantes, as identidades de catálogo e fila, as evidências e as pendências da validação física. [Handoff V5](../HANDOFF.md) · [Relatório V5](../validation/ui-review-v5/REPORT.md)

## V6

O handoff da raiz registra os tokens das superfícies flutuantes, a anatomia da fila, a confirmação de limpeza e as evidências da investigação de Buffer Stuffing. [Handoff](../HANDOFF.md) · [Relatório V6](../validation/ui-review-v6/REPORT.md)


## V8 consolidada e continuidade das superfícies

A V8 consolidada reúne Orbital, Proposta A, Sculpted, Opção F, política central de visibilidade e fixtures Data-Ready. Para comparar a continuidade no mesmo APK debug, iniciar a MainActivity com `--es resonance.continuity off`, `tonal` ou `hybrid`. Ver o relatório e a matriz da V8 para pendências físicas e limites das referências aprovadas.

### Correção de legibilidade nos detalhes

`AdaptiveCollapsingHeader.kt` mede os limites dos títulos e compartilha o progresso com `SurfaceContinuity.kt`. `Detail` usa o mesmo componente em álbum, playlist e artista. O cenário Mostarda & Vinil deve ser testado com e sem faixa carregada, porque a reserva do mini player altera a distância de rolagem disponível.

## V9 · fronteiras e preparação

Consulte [Contratos](PROVIDER_CONTRACTS.md), [Internacionalização](INTERNATIONALIZATION.md), [Cache](CACHE_STRATEGY.md), [Licenciamento](LICENSE_REVIEW.md), [Prism](PRISM_AUDIT.md), [BitChord](BITCHORD_AUDIT.md) e [Proposta V10](V10_PROPOSAL.md). A aprovação externa da V8 e o primeiro provedor permanecem pendentes.

### Estado da entrega

A V9 não carimba aprovação visual da V8 ou integração real. O pacote leve indica os recortes históricos, as limitações da árvore sem Git, o hash da instalação V9, as métricas e as pendências. O APK, a gravação e os traces completos permanecem em validation/ui-review-v9-local.

## V12 e V13 · estado para retomada

| Item | Estado | Fonte |
| --- | --- | --- |
| Design Freeze | Não pronto. Correções V9-04 em código e testes JVM, sem nenhuma captura; todos os critérios visuais `not_measured`. | [V12-07](../validation/raes/V12/reports/V12-07.md), [V13-06](../validation/raes/V13/reports/V13-06.md) |
| Hash do APK | Não medido. Nenhum SHA-256 de `app-debug.apk` registrado na V12 nem na V13. | [V13-06](../validation/raes/V13/reports/V13-06.md) |
| Desempenho Hybrid/Off | `not_measured`; Hybrid segue padrão por status quo. | [V13-07](../validation/raes/V13/reports/V13-07.md) |
| Piloto MusicBrainz (V14) | Não pronto. Depende do Design Freeze e do `RESONANCE_MB_USER_AGENT` fornecido por Felipe via ambiente. Requisitos de licença consolidados, pendentes de confirmação humana das seções 3 e 4. | [V13-03](../validation/raes/V13/reports/V13-03.md), [Plano V13](plans/V13-PLAN.md) |

Para destravar: autorizar o OPPO CPH2841 ([ADB](ADB.md)), reexecutar a V13-05 com `./gradlew :app:assembleDebug && shasum -a 256 app/build/outputs/apk/debug/app-debug.apk`, conferir o hash do APK instalado e reabrir V13-06 e V13-07 sobre as capturas e framestats. Pendências e falhas em [KNOWN_ISSUES](KNOWN_ISSUES.md) e [FAILURE_MEMORY](FAILURE_MEMORY.md).
