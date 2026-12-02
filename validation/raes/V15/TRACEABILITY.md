# Rastreabilidade V15

| Tarefa | Critérios | Gates (último estado) | Commit | Revisor independente |
|---|---|---|---|---|
| V15-09 | Piloto ativo só em debug, sem INTERNET em main/release, Sem contato literal no repositório, Testes JVM com transporte falso cobrindo 429, 503, offline, resposta inválida, 1 req/s e configuração ausente, Fallback visível para o catálogo simulado | scope_guard=pass, secrets_scan=pass, build=pass, unit=pass, lint=pass, androidtest_build=pass, review:sentinel=pass | 0000fcab76 | sim |
| V15-10 | functional_tests, performance | smoke=pass, instrumented=pass, tour_captures=pass, apk_identity=pass |  | n/a |
| V15-11 | Home com prateleira real e prateleira fictícia intacta, Páginas de detalhe só de metadados, sem tocar, Fallback visível e limitador único de 1 req/s, Sem contato literal e sem chamada real em teste | scope_guard=pass, secrets_scan=pass, build=pass, unit=pass, lint=pass, androidtest_build=pass, review:sentinel=pass | 94ce805dc5 | sim |
| V15-12 | Fila e Letras usam o backdrop da Opção F, Regra numérica nova em função pura com teste JVM, Composição e paleta aprovadas preservadas | scope_guard=pass, secrets_scan=pass, build=pass, unit=pass, lint=pass, androidtest_build=pass, review:lens=pass | 925d373451 | sim |
| V15-13 | Retrato do telefone inalterado, Decisão por largura em função pura com teste JVM, Sem dependência nova |  |  | n/a |
| V15-01 | A capa do Álbum tem raio nos quatro cantos e mantém espaçamento em relação ao título, SearchTrackItem ativo sem fundo de cartão forte, com a cor da paleta da faixa, Capas redundantes sem nó de acessibilidade duplicado, Versos das letras com Role.Button e onClickLabel localizado, Testes novos passam no gate unit | scope_guard=pass, secrets_scan=pass, build=pass, unit=pass, lint=pass, review:sentinel=pass | 08775adf09 | sim |
| V15-02 | Nenhum texto fixo pt-BR na etiqueta simulada, next() após Ended retoma a reprodução e tem teste, O contador de recomposições só compila ativo em debug e grava na tag ResonanceRecompose | scope_guard=pass, secrets_scan=pass, build=pass, unit=pass, lint=pass, review:sentinel=pass | 1e1f2b68c9 | sim |
| V15-03 | Os quatro critérios classificados com evidência de arquivo e linha, Os achados V9-03-F01, F02, F04 e F07 reclassificados como confirmados ou refutados | audit:nexus=pass |  | n/a |
| V15-04 | KNOWN_ISSUES consistente com o REPORT regenerado da V14, FM-011 registrada com sintoma, causa e mitigação, ARCHITECTURE.md cita só arquivos existentes, docs_links passa | scope_guard=pass, secrets_scan=pass, docs_links=pass, review:sentinel=pass | 6ebf1aca4c | sim |
| V15-05 | Todos os gates objetivos passam, SHA-256 e commit registrados no relatório |  |  | n/a |
| V15-06 | Os seis gates de dispositivo executados com status registrado, Hash do APK instalado igual ao da V15-05, Densidade e tamanho de tela registrados, Logcat de recomposições salvo |  |  | n/a |
| V15-07 | Hash do APK e rótulo DEC-RAES-008 presentes, Critérios redefinidos e todos os achados listados classificados, Razão de contraste numérica dos rótulos flutuantes, Veredito de Design Freeze explícito, com as superfícies sem captura listadas |  |  | n/a |
| V15-08 | Tabela por modo com p50, p90 e p95 e jank atual e legacy em V13, V14 e V15, V9-06-F03 classificado com números de recomposição, Pendência de métrica de DEC-RAES-009 explícita |  |  | n/a |
