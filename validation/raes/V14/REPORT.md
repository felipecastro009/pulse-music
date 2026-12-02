# Relatório executivo V14: Evidência de dispositivo efetivamente consumida, diagnóstico dos instrumentados e adaptador MusicBrainz offline

Gerado pelo RAES em 2026-12-02T16:04:39+00:00 a partir do banco de evidências.

**Objetivo:** Fechar a lacuna que impediu o Design Freeze nas versões V12 e V13. O dispositivo estava disponível na V13: smoke, perf_gfxinfo, fontscale_captures e perf_hybrid_off passaram, e havia PNGs e perf.json em /Users/felipe.castro/Workspace/youtube-music-client/validation/raes/V13/evidence/. Mesmo assim, a Lens e o Pulse concluíram que não havia evidência, porque procuraram em validation/raes/V13/ da worktree. A V14 diagnostica primeiro a falha do gate instrumented (V13-FIX-e898c6) e depois a corrige. Também reexecuta os gates de dispositivo sobre um APK identificado por SHA-256 e faz a Lens e o Pulse lerem a evidência pelo caminho absoluto do checkout principal. Em paralelo e sem rede, entrega o adaptador MusicBrainz atrás de uma flag desligada, com bloqueio de inc= CC BY-NC-SA e User-Agent lido de variável de ambiente, além do ATTRIBUTION.md exigido por DEC-RAES-007.
**Resultado:** `passed_with_pending`

## Tarefas

| Tarefa | Papel | Estado | Tentativas | Motivo |
|---|---|---|---|---|
| V14-01 | sentinel | DONE | 1 | 5 achados, 0 regressões confirmadas |
| V14-02 | forge | DONE | 3 | dispensada pelo diagnóstico da V14-01: nenhum código do app a corrigir; causa tratada no R |
| V14-03 | forge | DONE | 1 | mergeada em raes/integration |
| V14-04 | archivist | DONE | 1 | mergeada em raes/integration |
| V14-05 | sentinel | DONE | 0 | build=pass, unit=pass, lint=pass, androidtest_build=pass, secrets_scan=pass, scope_guard=p |
| V14-06 | sentinel | DONE | 0 | smoke=pass, instrumented=pass, perf_gfxinfo=pass, perf_hybrid_off=pass, fontscale_captures |
| V14-07 | lens | DONE | 1 | 8 achados, 0 regressões confirmadas |
| V14-08 | pulse | DONE | 1 | 7 achados, 0 regressões confirmadas |

## Quality Gates (objetivos separados dos subjetivos)

| Critério | Tipo | Obrigatório | Status | Evidência |
|---|---|---|---|---|
| build | objective | sim | pass | /Users/felipe.castro/Workspace/youtube-music-client/validation/raes/V14/evidence |
| automated_tests | objective | sim | pass | /Users/felipe.castro/Workspace/youtube-music-client/validation/raes/V14/evidence |
| functional_tests | device | não | pass | /Users/felipe.castro/Workspace/youtube-music-client/validation/raes/V14/evidence |
| regressions | objective | não | pass | /Users/felipe.castro/Workspace/youtube-music-client/validation/raes/V14/evidence |
| security | objective | sim | pass |  |
| documentation | objective | não | pass |  |
| architecture | subjective | não | not_measured |  |
| visual_fidelity | subjective | não | not_measured |  |
| motion_design | subjective | não | not_measured |  |
| contrast | subjective | não | not_measured |  |
| accessibility | subjective | não | not_measured |  |
| i18n | subjective | não | not_measured |  |
| persistence | subjective | não | not_measured |  |
| traceability | subjective | não | not_measured |  |
| performance | device | não | pass | /Users/felipe.castro/Workspace/youtube-music-client/validation/raes/V14/evidence |

`not_measured` e `pending` nunca contam como aprovação. Critérios `subjective` não substituem gates objetivos.

## Consumo

- Chamadas a agentes: 12
- Custo reportado (Claude): US$ 5.51
- Tokens: 464849
- Tempo de agente: 14.3 min

## Avaliação do Atlas (subjetiva)

## A V14 não está pronta para Design Freeze nem para integração

Na matriz que recebi, 8 de 15 critérios estão `not_measured`. Pela regra conservadora, só isso já impede declarar prontidão em qualquer das duas frentes.

### Os registros não batem
- **Estado das tarefas:** os dados de entrada dizem que V14-01 a V14-08 estão todas DONE. Já o `validation/raes/V14/REPORT.md` (gerado às 15:21 UTC) registra:
  - V14-02 como BLOCKED, com a mesma falha 3 vezes;
  - V14-05 a V14-08 como BLOCKED por dependência.
- **Matriz de qualidade:** o REPORT marca `functional_tests` e `performance` como `not_measured`; os dados de entrada dizem `pass`.
- **Por que isso acontece:** os relatórios V14-07 e V14-08 foram commitados depois do REPORT, então houve uma reexecução parcial. Mesmo assim, o próprio V14-07 diz que a V14-05 continua bloqueada e que o hash do APK não existe.

### O que a V14 entregou
- Build, testes automatizados, segurança e documentação passaram.
- O desempenho do modo Hybrid, medido no aparelho, ficou em 3,40% de quadros com jank, dentro do limite de 10% aprovado em DEC-RAES-009.
- O adaptador MusicBrainz offline e o `ATTRIBUTION.md` foram mergeados.
- Os PNGs do tour existem no checkout principal, mas sem um APK identificado por hash.

### O que bloqueia o Design Freeze
- **Sem hash do APK:** sem o SHA-256, a referência substituta aprovada em DEC-RAES-008 não pode ser usada como base de comparação.
- **Contraste não medido** nos rótulos sobre fundo translúcido.
- **Critérios ausentes:** várias falhas registradas em versões anteriores não têm critério definido no repositório.
- **Telas incompletas:**
  - a maioria foi capturada só na escala de fonte 1.0 e não foi comparada com o Stitch;
  - o detalhe de Playlist não tem captura.

### O que bloqueia a integração
- O gate instrumented continua quebrado (V14-02).
- Não há build reproduzível ligado à evidência de dispositivo.
- A análise de desempenho tem limites:
  - o A/B Hybrid vs Off tem uma única janela por modo, sem significância estatística;
  - Buffer Stuffing não foi verificado.

### Decisões para Felipe
Nada bloqueia hoje uma tarefa que só Felipe possa resolver, mas há duas decisões pendentes:
1. Se o limite de 10% de jank vale para a métrica atual ou para a legacy. Isso importa: a legacy passa de 10% em 5 de 6 janelas.
2. Se o A/B Hybrid vs Off deve contar na matriz. Essa mudança seria feita em `raes/`, que é um caminho protegido.

### Limitação desta avaliação
Fiz esta avaliação lendo os documentos. Não reexecutei builds e não medi nada. O acesso ao Bash foi negado no meio da sessão, então não consegui listar os diretórios de evidência do checkout principal.

- Design Freeze: não pronto; bloqueios: ['Oito critérios da matriz estão not_measured: architecture, visual_fidelity, motion_design, contrast, accessibility, i18n, persistence e traceability. Pelo critério conservador, isso já impede a prontidão.', "O parecer da Lens (validation/raes/V14/reports/V14-07.md) conclui 'Design Freeze NÃO PRONTO'. O motivo é que o SHA-256 do APK da V14-05 está ausente, e por isso a condição de DEC-RAES-008 (docs/DECISIONS.md:105) não se cumpre: a referência substituta só vale quando confirmada pelo hash do APK.", 'Os dados de entrada dizem que V14-05 está DONE, mas o V14-07 e o REPORT.md da V14 (linhas 13 e 16) registram V14-02 e V14-05 como BLOCKED, e V14-02 falhou 3 vezes com a assinatura 43c98e1fc067cc79. O estado real das tarefas está inconsistente e precisa ser reconciliado antes de qualquer Freeze.', 'Os achados V9-04-F03..F08, V9-07-F01..F03 e V12-07-F03..F07 não têm definição no repositório, então não há como medi-los.', 'O contraste dos rótulos flutuantes sobre o conteúdo translúcido (V9-04-F01) não foi medido. O texto aparece através da cápsula e do mini player.', 'Álbum, Artista, Player, Fila, Letras, Buscar e Biblioteca foram capturados só na escala 1.0 e não foram comparados com o Stitch. O detalhe de Playlist não tem captura.', 'A densidade da tela (wm density) não foi registrada, então as medidas em px não foram convertidas em dp.', "Há dívida visual aberta: a capa do Álbum tem base reta sem raio, o histórico de Buscar contém o lixo de teste 'zzsdfapoz', e Player e Letras têm grandes áreas vazias."]
- Integration Readiness: não pronta; bloqueios: ['Os critérios not_measured (architecture, persistence, traceability, accessibility, i18n e os demais subjetivos) impedem declarar a prontidão.', 'A tarefa V14-02 aparece como BLOCKED no REPORT.md da V14, com falha idêntica 3 vezes (assinatura 43c98e1fc067cc79). Ela é o diagnóstico e a correção do gate instrumented (V13-FIX-e898c6), e esse gate segue sem correção confirmada.', 'Não há APK identificado por SHA-256 e commit (V14-05), então a evidência de dispositivo não está amarrada a um build reproduzível.', 'Os dados de entrada dizem que functional_tests e performance passaram, mas o REPORT.md da V14 (linhas 27 e 39) marca os dois como not_measured. A evidência só existe no checkout principal, e é preciso regenerar o REPORT para que a matriz e o relatório concordem.', "Performance cobre apenas o Hybrid padrão via perf_gfxinfo. O A/B Hybrid vs Off tem n=1, sem significância estatística. Buffer Stuffing (V9-06-F01/F02) não foi verificado, e a recomposição da raiz (F03) continua como hipótese. Falta Felipe decidir se o limite de 10% de DEC-RAES-009 vale para 'Janky frames' ou para 'Janky frames (legacy)': a métrica legacy passa de 10% em 5 de 6 janelas.", 'O adaptador MusicBrainz está atrás de uma flag desligada e não foi validado com rede real. Qualquer integração além do piloto de metadados (DEC-RAES-007) depende de decisão explícita de Felipe.']
- Foco seguinte: V15, nesta ordem:
1. Reconciliar o estado das tarefas da V14 e regenerar o REPORT.md a partir do banco de evidências, para que a matriz e o relatório concordem.
2. Destravar a V14-02 (gate instrumented, assinatura 43c98e1fc067cc79). Na falha repetida, investigar a causa raiz em vez de tentar de novo.
3. Refazer a V14-05: gerar o APK debug, registrar o SHA-256 e o commit.
4. Reexecutar a V14-06 sobre esse APK, com os dados do app em estado conhecido (limpar o histórico de busca de teste sem apagar dados do aparelho), registrando `wm density`, capturando o detalhe de Playlist e fazendo as capturas em 1.0 e 1.5 para todas as telas.
5. Fazer a Lens recuperar ou redefinir os critérios de V9-04-F03..F08, V9-07-F01..F03 e V12-07-F03..F07, e medir o contraste dos rótulos sobre fundo translúcido.
6. Medir os critérios subjetivos hoje `not_measured` (architecture, motion, accessibility, i18n, persistence e traceability).
7. Em paralelo, corrigir a dívida visual (raio da capa do Álbum, espaço vazio no Player e nas Letras) e instrumentar a contagem de recomposições para avaliar a hipótese F03 da V9-06.

Decisões pendentes de Felipe: qual métrica de jank o limite de DEC-RAES-009 cobre (atual ou legacy), e se o gate `perf_hybrid_off` entra na agregação (mudança em `raes/`, caminho protegido).
