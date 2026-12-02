# Plano V15: Design Freeze com APK identificado, dívida visual e de acessibilidade, e auditoria dos critérios subjetivos

**Objetivo:** Levar o protótipo a um Design Freeze e a uma Integration Readiness verificáveis. A V15 corrige a dívida visual e de acessibilidade aberta (V14-07-F06, V9-04-F08, V9-07-F01/F03), corrige a dívida de reprodução e i18n (V9-03-F03, F06) e instrumenta em debug a contagem de recomposições (V9-06-F03). Depois gera um APK identificado por SHA-256 e commit, executa todos os gates de dispositivo, inclusive tour_captures, sobre esse APK, e faz a Lens, o Pulse e o Nexus medirem os critérios hoje not_measured lendo a evidência pelo caminho absoluto do checkout principal.

**Justificativa:** A V14 terminou passed_with_pending. O REPORT regenerado mostra V14-05 e V14-06 DONE, com instrumented=pass, o que encerra na prática o bloqueio do gate instrumented (FM-010). A avaliação do Atlas na V14 foi feita sobre um REPORT anterior à reexecução, e por isso apontou V14-02 e V14-05 como bloqueadas. O que impede o Design Freeze agora é concreto: falta o SHA-256 do APK nos relatórios (V14-07-F01), faltam definições dos achados antigos (V14-07-F03), o contraste não foi medido, as telas não foram capturadas e há dívida visual (V14-07-F06). Para a Integration Readiness, faltam os critérios subjetivos not_measured. O gate tour_captures já está na lista de gates válidos, então a captura das demais superfícies deixa de ser bloqueio estratégico. O piloto MusicBrainz com rede continua dependendo do User-Agent de Felipe e de aprovar a permissão INTERNET, e não entra na V15. Lições aplicadas: FM-005 (cada impl só com os gates do próprio escopo), FM-007 (impl revisada por código e testes, evidência visual só em device e na Lens), FM-008 (falha de rede não leva a replanejar) e FM-010 (tarefas condicionais não bloqueiam dependentes). V15-01 e V15-02 são sequenciais para evitar conflito em res/values e nos arquivos de UI. O histórico de busca com lixo de teste (V14-07-F07) não será limpo por apagamento de dados do app, que AGENTS.md proíbe. A Lens o registra como artefato de teste, não como defeito do app.

## Critérios de aceitação
- Os gates build, unit, lint, androidtest_build, secrets_scan, scope_guard e docs_links passam no HEAD de raes/integration depois de V15-01, V15-02 e V15-04.
- O relatório validation/raes/V15/reports/V15-05.md registra o SHA-256 de app/build/outputs/apk/debug/app-debug.apk e o commit do HEAD. A V15-06 declara que usou o APK com esse mesmo hash.
- A V15-06 executa smoke, instrumented, perf_gfxinfo, perf_hybrid_off, fontscale_captures e tour_captures. A evidência fica em /Users/felipe.castro/Workspace/youtube-music-client/validation/raes/V15/evidence/, e o relatório registra a saída de `adb shell wm density`, somente leitura. Sem ADB autorizado, ficam registrados o bloqueio e o comando exato de docs/ADB.md.
- A capa do Álbum tem raio nos quatro cantos e não encosta no título (V14-07-F06). A faixa ativa de SearchTrackItem usa a paleta da faixa, sem fundo de cartão forte (V9-04-F08). As capas clicáveis que repetem o alvo da legenda saem da árvore de acessibilidade ou ganham rótulo próprio (V9-07-F01). Os versos clicáveis das letras têm Role.Button e onClickLabel (V9-07-F03). Cada correção tem teste JVM ou Compose em app/src/test ou app/src/androidTest.
- A etiqueta de reprodução simulada vem de recurso de string (V9-03-F03). Chamar next() depois de Ended retoma a reprodução (V9-03-F06). Os dois comportamentos têm teste JVM.
- Existe um contador de recomposições da raiz ativo só com BuildConfig.DEBUG. Ele não aparece em release e o Pulse o lê no relatório V15-08 para confirmar ou refutar V9-06-F03.
- O parecer da Lens (V15-07) cita o SHA-256 do APK, rotula as capturas como 'referência substituta (DEC-RAES-008)' e lista pelo caminho absoluto cada PNG aberto. O parecer redefine por escrito os critérios de V9-04-F03..F08, V9-07-F01..F03 e V12-07-F03..F07 e classifica cada um como corrigido, aberto ou not_measured. Também mede em pixels o contraste dos rótulos flutuantes sobre o conteúdo translúcido e informa a razão de contraste. O Design Freeze só é declarado pronto se todas as superfícies (Home, Álbum, Playlist, Artista, Player, Fila, Letras, Buscar, Biblioteca) tiverem captura.
- O relatório do Nexus (V15-03) classifica architecture, i18n, persistence e traceability como pass, fail ou not_measured, com citação de arquivo e linha para cada conclusão.
- docs/KNOWN_ISSUES.md reconcilia V14-07-F02, V14-08-F01, V14-01-F03 e V14-01-F04 com o REPORT.md regenerado da V14, e docs/FAILURE_MEMORY.md ganha a entrada sobre a avaliação feita sobre um REPORT anterior à reexecução.
- Nenhuma requisição de rede real, permissão INTERNET nova, dependência de terceiros, credencial ou contato real entra no código. A flag do MusicBrainz continua false por padrão.

## Tarefas
- `V15-01` (forge, impl): Dívida visual e de acessibilidade: capa do Álbum, faixa ativa na busca, rótulos de capas e versos das letras
- `V15-02` (forge, impl): Reprodução simulada: etiqueta i18n, next() após Ended e contador de recomposições em debug
- `V15-03` (nexus, audit): Auditoria dos critérios subjetivos: architecture, i18n, persistence e traceability
- `V15-04` (archivist, docs): Reconciliação da memória: KNOWN_ISSUES, FAILURE_MEMORY e ARCHITECTURE
- `V15-05` (sentinel, gates): Gates objetivos e APK identificado por SHA-256 e commit
- `V15-06` (sentinel, device): Gates de dispositivo e tour completo no OPPO sobre o APK identificado
- `V15-07` (lens, audit): Parecer de Design Freeze sobre o tour completo (referência substituta DEC-RAES-008)
- `V15-08` (pulse, audit): Desempenho: Hybrid vs Off, contagem de recomposições e jank legacy

## Bloqueios estratégicos
- Piloto MusicBrainz com rede: ativar a flag exige o contato de RESONANCE_MB_USER_AGENT, fornecido por Felipe por variável de ambiente e nunca commitado, e a aprovação da permissão INTERNET no manifesto. Sem isso, os passos 4 e 5 da V10_PROPOSAL continuam adiados.
- DEC-RAES-009: Felipe precisa decidir se o limite de 10% vale para 'Janky frames' ou para 'Janky frames (legacy)'. A legacy passa de 10% em 5 de 6 janelas.
- Matriz de critérios do RAES (raes/, caminho protegido): falta decidir se perf_hybrid_off e os relatórios de auditoria (Lens, Pulse, Nexus) promovem os critérios subjetivos. Sem isso, a matriz continua marcando not_measured mesmo com evidência.
- Runtime RAES (V12-01-F01..F03, V14-01-F04, FM-009): assinatura constante do gate instrumented, gates desconhecidos aceitos e retomada na revisão. A correção é em raes/ e só Felipe pode aplicá-la.
- DEC-RAES-004 e V12-01-F04: a implementação roda em Claude, não em Codex. Felipe precisa atualizar a configuração ou a decisão.
- V9-05-F01/F02 e V12-09-F01/F02: o YouTube Music e a incorporação de código GPLv3 (LICENSE na raiz) continuam dependendo de decisão estratégica de Felipe.

## Alterações de roadmap
- Desvio declarado: o RM-V15 original (Production Readiness) não entra. A V15 conclui o Design Freeze e a Integration Readiness, que a V14 deixou pendentes. A dívida visual, de acessibilidade e de i18n que entra na V15 é parte de Production Readiness e é antecipada só no recorte que bloqueia o Freeze.
- O piloto MusicBrainz com rede, com TTL, invalidação e aceitação com identidade estável (passos 4 e 5 da V10_PROPOSAL), passa para a V16. A condição é Design Freeze pronto na V15-07 e o User-Agent fornecido por Felipe. Sem o User-Agent, a V16 começa por Personalization (biblioteca, histórico, favoritos), que é offline e usa V9-03-F07 como ponto de partida.
- Playback Engine, Advanced Music Experience, Android Ecosystem, Personalization e Production Readiness mantêm a ordem relativa entre si a partir da V16 (V16 a V21), com reavaliação no fechamento da V15.
- O bloqueio estratégico de captura das demais superfícies sai da lista, porque o gate tour_captures está disponível. A V15-06 o usa pela primeira vez como evidência de Design Freeze.
