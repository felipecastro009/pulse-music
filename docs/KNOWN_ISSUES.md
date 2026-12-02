# Problemas conhecidos

Mantido pelo RAES a cada consolidação (IDs `<tarefa>-F<nn>`). Itens iniciais herdados da documentação:

| ID | Severidade | Estado | Título |
|---|---|---|---|
| KI-001 | medium | mitigated (DEC-RAES-008: substituta aprovada, pendente da V12-07) | Originais de imagem aprovados da V8 ausentes; sem comparação visual direta possível |
| KI-002 | medium | open | TalkBack, redução de movimento, escala ampliada e navegação por três botões não validados |
| KI-003 | low | open | Fila e Letras usam proteção tonal local, sem o backdrop localizado da Opção F |
| KI-004 | low | open | Retrato bloqueado no manifesto; layouts adaptativos pendentes |
| KI-005 | medium | open | Desempenho: análise causal e cobertura de diferentes taxas de atualização pendentes |

## Achados tratados na V12 e na V13

Estado consolidado na V13-08 a partir de [V12/REPORT](../validation/raes/V12/REPORT.md), [V12-07](../validation/raes/V12/reports/V12-07.md), [V13-06](../validation/raes/V13/reports/V13-06.md) e [V13-07](../validation/raes/V13/reports/V13-07.md). Nenhum item está `verificado`: a V13-05 não produziu capturas nem framestats, e o parecer V13-06 classifica todos os critérios visuais como `not_measured`.

| ID | Estado | Tarefa | Evidência |
|---|---|---|---|
| V9-04-F01 (contraste das etiquetas sob translucidez) | corrigido em código, sem captura | V12-02/V12-03 | `FloatingLabelContrastTest`; V13-06 not_measured |
| V9-04-F02 (navegação ≤ 288dp em 1,5x) | corrigido em código, sem captura | V12-02/V12-03 | `FloatingVisibilityTest` (heurística de 0,6em por glifo); V13-06 not_measured |
| V9-04-F04 (colisão Play/Próxima) | corrigido em código, sem captura | V12-02/V12-03 | `PlayerControlsGeometryTest`; capa além da moldura sem tratamento |
| V9-04-F05 (título e capa) | corrigido em código, sem captura | V12-02/V12-03 | `PlayerControlsGeometryTest`; fade dos rótulos sobre a Home sem tratamento |
| V9-04-F06 (proteção superior) | tratado, sem captura | V12-04, V13-01 | V13-06 not_measured |
| V9-04-F07 ('Playlist editorial' sem cápsula) | tratado, sem captura | V12-04, V13-01 | V13-06 not_measured |
| V9-04-F08 (faixa ativa em cartão) | tratado, sem captura | V12-04, V13-01 | V13-06 not_measured |
| V9-07-F01 | tratado, sem captura | V12-04, V13-01 | V13-06 not_measured |
| V9-07-F03 | tratado, sem captura | V12-04, V13-01 | V13-06 not_measured |
| V9-03-F03 | tratado, sem captura | V12-04, V13-01 | V13-06 not_measured (i18n) |
| V9-03-F06 | tratado | V12-04, V13-01 | gates da V13 |
| V9-06-F01 a F04 (desempenho Hybrid/Off) | aberto | V13-07 | not_measured: sem framestats nem FrameTimeline da V13; Hybrid segue padrão por status quo |
| V12-07-F08 (REPORT da V12 defasado) | aberto | V13-08 | `validation/raes/V12/REPORT.md` é gerado pelo RAES e não foi editado; ainda contradiz os merges 3bd3286, 07ce798 e 67a33ba e marca a V12-08 como pendente de FM-006 |
| V12-08 (consolidação da memória) | substituído | V13-08 | registrado em FM-010 de [FAILURE_MEMORY](FAILURE_MEMORY.md) |
