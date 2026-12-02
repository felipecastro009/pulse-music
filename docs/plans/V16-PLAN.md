# Plano V16: Fechamento do Design Freeze e da Integration Readiness: backdrop reaplicado, dívida de arquitetura e i18n, APK identificado, tour, Lens, Pulse e Nexus no HEAD final

**Objetivo:** Fechar as pendências herdadas de V9 a V15 antes de abrir uma nova frente de produto, como pede o objetivo da DEC-RAES-013. A V16 reaplica o backdrop da Opção F em Fila e Letras (era a V15-12, perdida por conflito em docs/DECISIONS.md). Também troca o literal 'Simulação' e os textos fixos em pt-BR por recursos de string e tira os IDs R.drawable e o acesso direto ao singleton Catalog do domínio. Em seguida gera um APK identificado por SHA-256 e commit sobre o HEAD final e executa sobre ele todos os gates de dispositivo, tour_captures incluído. Com essa evidência, a Lens, o Pulse e o Nexus emitem parecer sobre os critérios que hoje estão not_measured ou fail.

**Justificativa:** A V15 terminou passed_with_blocked. O caminho crítico do Freeze travou porque V15-05 e V15-06 dependiam de V15-12, e o merge da V15-12 falhou num conflito de anexação em docs/DECISIONS.md: a V15-11 também acrescentou uma seção ao fim do arquivo. A V15-10 provou que o caminho do dispositivo funciona (smoke, instrumented, tour_captures e apk_identity em pass), então o bloqueio não é ADB. A abordagem nova separa o que estava acoplado. (1) Só a V16-01 escreve em docs/DECISIONS.md e reaplica a mudança da V15-12 sobre o HEAD atual. As demais tarefas registram decisões no próprio relatório. (2) Tarefas que tocam os mesmos arquivos (NowPlaying.kt, Catalog.kt, Browse.kt) correm em cadeia (01, 02, 03), não em paralelo, para não repetir o conflito de merge. (3) Os gates e o dispositivo dependem só das tarefas de código obrigatórias. Assim, a falha de uma tarefa opcional não bloqueia o Freeze (lição de V15-05/06 e da FM-010). A dívida de architecture e i18n entra como escopo explícito, como recomendou a avaliação da V15, porque a V15-03 mediu os dois como fail. O Nexus reaudita sobre o HEAD final porque a V15-03 auditou o 0962a81, anterior a V15-04 e V15-09..11. Correções de impl são revisadas por código e testes, e a validação visual fica com a V16-05 e a V16-06 (FM-007). A V15-13 não tem especificação em nenhum dos documentos lidos. Por isso não é replanejada às cegas: o escopo de backdrop que lhe é atribuível foi absorvido pela V16-01, e o restante fica registrado como lacuna de rastreabilidade.

## Critérios de aceitação
- O HEAD de raes/integration inclui as mudanças de V16-01, V16-02 e V16-03 sem nenhum conflito pendente. docs/DECISIONS.md tem uma única seção nova para o backdrop de Fila e Letras, colocada depois da seção do piloto MusicBrainz.
- validation/raes/V16/reports/V16-04.md registra o SHA-256 de app/build/outputs/apk/debug/app-debug.apk e o commit do HEAD, e os resultados de build, unit, lint, androidtest_build, apk_identity, scope_guard, secrets_scan e docs_links ficam todos em pass.
- validation/raes/V16/reports/V16-05.md cita o mesmo SHA-256 da V16-04 e registra smoke, instrumented, perf_gfxinfo, perf_hybrid_off, fontscale_captures e tour_captures. O tour cobre Home, Álbum, Playlist, Artista, Player, Fila, Letras, Buscar e Biblioteca, além dos estados do MusicBrainz real e de fallback. Sem ADB autorizado, o relatório registra o bloqueio e o comando exato de docs/ADB.md e não afirma nenhuma instalação.
- Nenhum texto visível em app/src/main/java/com/resonance/music/ continua em pt-BR fixo. A etiqueta de simulação do mini player vem de R.string. EngineContractsTest falha se o literal 'Simulação' voltar ao código-fonte Kotlin.
- O domínio (Catalog.kt, MusicModel.kt, MusicTracks.kt e MusicBrainz.kt) não importa nem guarda IDs R.drawable. A UI resolve a arte por uma chave de domínio, e há teste JVM cobrindo esse mapeamento.
- O parecer da Lens (V16-06) cita o SHA-256 do APK, rotula as capturas como 'referência substituta (DEC-RAES-008)' e lista os PNGs pelo caminho absoluto. Ele classifica V9-04-F03..F08, V9-07-F01..F03, V12-07-F03..F07 e V14-07-F04..F06 como corrigido, aberto ou not_measured, e informa a razão de contraste medida dos rótulos flutuantes.
- O relatório do Nexus (V16-08), feito sobre o HEAD final, classifica architecture, i18n, persistence e traceability como pass, fail ou not_measured, com arquivo e linha para cada conclusão.
- Nenhuma requisição de rede nova, permissão INTERNET em app/src/main, dependência de terceiros, credencial ou contato real entra no código. A flag MB_PILOT continua restrita ao debug.

## Tarefas
- `V16-01` (forma, impl): Reaplicar o backdrop localizado da Opção F em Fila e Letras (ex-V15-12, KI-003) sobre o HEAD atual
- `V16-02` (forge, impl): i18n: etiqueta de simulação do mini player, textos fixos em pt-BR e filtro de humor com chave estável
- `V16-03` (forge, impl): Arquitetura: domínio sem R.drawable, UI via CatalogRepository e chaves de favoritos com espaço de nomes
- `V16-04` (sentinel, gates): Gates objetivos e APK identificado por SHA-256 e commit sobre o HEAD final
- `V16-05` (sentinel, device): Gates de dispositivo e tour completo no OPPO sobre o APK identificado
- `V16-06` (lens, audit): Parecer de Design Freeze da Lens sobre o tour da V16 (referência substituta DEC-RAES-008)
- `V16-07` (pulse, audit): Desempenho: Hybrid vs Off, contador de recomposições e jank legacy
- `V16-08` (nexus, audit): Reauditoria do Nexus sobre o HEAD final: architecture, i18n, persistence e traceability

## Bloqueios estratégicos
- DEC-RAES-009: Felipe precisa decidir se o limite de 10% vale para 'Janky frames' ou para 'Janky frames (legacy)'. A legacy passa de 10% em 5 de 6 janelas.
- Matriz de critérios do RAES (raes/, caminho protegido): falta decidir se os relatórios de Lens, Pulse e Nexus promovem os critérios subjetivos. Sem isso, a matriz continua marcando not_measured mesmo com evidência.
- Runtime RAES (V12-01-F01..F03, V14-01-F04, FM-009), correção em raes/ que só Felipe aplica: o merge falha por conflito de anexação em docs/DECISIONS.md (causa da V15-12), e as dependências bloqueadas propagam o bloqueio para tarefas opcionais. Proposta: resolver conflitos só de anexação concatenando as seções.
- Media3 e dependências de reprodução real continuam sem decisão. Por isso a reprodução via InnerTube da DEC-RAES-013 não pode entrar no app, mesmo com o acesso autorizado.
- DEC-RAES-004 e V12-01-F04: a implementação roda em Claude, não em Codex. Felipe precisa atualizar a configuração ou a decisão.
- V15-13 sem especificação rastreável: os documentos consolidados não dizem qual era o escopo dela. Felipe ou o runtime precisam confirmar se ela ia além do backdrop absorvido pela V16-01.

## Alterações de roadmap
- Desvio declarado: o RM-V16+ não abre nova frente de produto. A V16 conclui o Design Freeze e a Integration Readiness que a V15 deixou em passed_with_blocked, para cumprir o objetivo da DEC-RAES-013 de que a frente seguinte entre sem pendências herdadas de V9 a V15.
- A dívida estrutural de architecture (R.drawable no domínio, singleton Catalog, chaves de favoritos) e de i18n entra na V16 como escopo explícito, antes de Personalization, porque a V15-03 mediu esses critérios como fail.
- V17 proposta: catálogo e busca do YouTube Music via InnerTube, só no debug e atrás de flag, sob DEC-RAES-013 e DEC-RAES-006. Ela começa com inventário por arquivo do Prism e do BitChord e com LICENSE GPLv3 na raiz no momento da primeira incorporação. A condição de entrada é o Design Freeze declarado pronto na V16-06.
- A reprodução real (RM Playback Engine) fica depois da V17 e depende da decisão de Felipe sobre o Media3. Advanced Music Experience, Android Ecosystem, Personalization e Production Readiness mantêm a ordem relativa entre si depois disso, com reavaliação no fechamento da V16.
- Os passos 4 e 5 da V10_PROPOSAL (piloto MusicBrainz com TTL, invalidação e identidade estável) seguem adiados até o Freeze. A V16 só captura os estados real e fallback já entregues na V15-09..11.
