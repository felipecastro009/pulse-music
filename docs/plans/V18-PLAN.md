# Plano V18: Fechamento de prontidão da V17: um único APK identificado, medição completa no aparelho com a evidência localizável e pareceres refeitos sobre o mesmo SHA-256

**Objetivo:** Declarar ou negar, com evidência, o Design Freeze e a Integration Readiness sobre um único APK do HEAD de raes/integration, sem funcionalidades novas. A V17 negou as duas prontidões principalmente por falta de evidência localizável, e não por defeito de código. O apk_identity.txt da V17-05 existe em /Users/felipe.castro/Workspace/youtube-music-client/validation/raes/V17/evidence/V17-05/gates/apk_identity.txt, no checkout principal, mas Lens, Nexus e Atlas procuraram em validation/raes/V17/ dentro do worktree e não o encontraram. A V18 fecha as pendências estáticas restantes: i18n do login, Browse.kt, cabeçalho de origem do YouTubeMusic.kt e KNOWN_ISSUES. Depois gera o APK, mede tudo no aparelho, conclui a análise de desempenho que estava parada na V17-10 e refaz os pareceres da Lens e do Nexus citando o caminho absoluto da evidência.

**Justificativa:** A V17 terminou como passed_with_pending. Os gates objetivos passaram, e os dois FIX resolveram o instrumented e o acesso da UI a provedores concretos. Mesmo assim, 9 critérios ficaram em not_measured. A conferência mostra que a V17-05 gravou o apk_identity.txt no checkout principal (validation/raes/V17/evidence/V17-05/gates/), enquanto os auditores leram validation/raes/V17/ no worktree de integração e concluíram que a identidade e a evidência de aparelho não existiam. Parte dos bloqueios é, portanto, de localização da evidência, e não de produto. Repetir a mesma auditoria sem indicar o caminho absoluto reproduziria o resultado. Por isso a V18 vem registrada como FM-012, e todas as tarefas de auditoria recebem o caminho absoluto na spec.

Avançar o RM-V11 (Playback Engine) sem as duas prontidões acumularia dívida sobre uma base não medida, como o próprio relatório da V17 recomenda. O áudio anônimo já foi confirmado manualmente (DEC-RAES-019 item 1), então a V18 não precisa de tarefa external para isso.

A V17-10 (Pulse) estava WAITING_HUMAN porque aguardava as medições no aparelho. A V18-05 a substitui e depende da V18-04, que produz perf_gfxinfo e perf_hybrid_off pelos gates builtin, sem intervenção do operador.

Regras de memória aplicadas:
- As tarefas impl são revisadas por código e gates, sem exigir captura (FM-007).
- Cada tarefa paralela tem os gates do próprio escopo (FM-005).
- A identidade do APK sai do gate apk_identity (FM-011).
- O instrumented usa o APK de teste do mesmo commit (FM-010).
- Nenhuma tarefa remergeia branches antigas (FIX do V16).

A persistência não ganha tarefa impl. A hipótese de perda por SharedPreferences.apply() precisa primeiro ser confirmada na V18-04. Se falhar, vira FIX.

## Critérios de aceitação
- build, unit, lint, androidtest_build, apk_identity, secrets_scan, scope_guard e docs_links passam no HEAD final de raes/integration (V18-03).
- A evidência da V18-03 contém apk_identity.txt com SHA-256, commit e tamanho. V18-04, V18-05, V18-06 e V18-07 citam o mesmo SHA-256 e o caminho absoluto do arquivo.
- O gate instrumented passa com 0 falhas no APK da V18-03, com o APK de teste do mesmo commit (FM-010).
- A evidência da V18-04 contém: a saída de `wm density`; as capturas das 8 telas em escala de fonte 1,0 e 1,5; pelo menos 3 quadros intermediários de uma transição do mini player para o player completo; a captura do detalhe de playlist; os limites do slider do mini player em dp (alvo de 48 dp ou mais); o logcat filtrado por ResonanceRecompose durante o tour; e o resultado de favoritar, dar force-stop e relançar.
- Browse.kt não tem mais texto visível nem de acessibilidade fixo em pt-BR. As strings de login do YouTube Music têm tradução nos 6 locales ou ficam marcadas translatable=false com justificativa (só debug). O lint passa.
- YouTubeMusic.kt tem cabeçalho completo de origem (SPDX-License-Identifier, repositório, SHA e caminho de origem), conforme a DEC-RAES-006 e a DEC-RAES-015 item 1.
- docs/KNOWN_ISSUES.md reflete o estado no HEAD dos achados V16-08-F03, V15-03-F04, V12-09-F02, V9-05-F01, V17-08-F01..F07 e V17-07-F01..F06, cada um com estado e tarefa de correção ou '-'. A FAILURE_MEMORY ganha a FM-012, que registra a evidência fora do worktree. O docs_links passa.
- Os relatórios V18-05, V18-06 e V18-07 estão gravados em validation/raes/V18/reports/, cada um com um parecer explícito sobre o SHA-256 da V18-03: pronto, não pronto ou not_measured com o motivo. Nenhum critério subjetivo fica em not_measured sem um motivo que cite o arquivo de evidência ausente.

## Tarefas
- `V18-01` (forge, impl): i18n residual: strings de login do YouTube Music e textos fixos em Browse.kt
- `V18-02` (forge, impl): Cabeçalho de origem completo em YouTubeMusic.kt e nos arquivos incorporados
- `V18-03` (archivist, docs): Rastreabilidade: reconciliar o KNOWN_ISSUES, registrar a FM-012 e a decisão pendente sobre dependências no release
- `V18-04` (sentinel, gates): Gates objetivos e identidade do APK no HEAD integrado
- `V18-05` (sentinel, device): Medição completa no aparelho sobre o APK da V18-04
- `V18-06` (pulse, audit): Análise de desempenho sobre o APK da V18-04 (substitui a V17-10)
- `V18-07` (lens, audit): Parecer de Design Freeze sobre o APK da V18 (referência substituta DEC-RAES-008)
- `V18-08` (nexus, audit): Integration Readiness sobre o HEAD da V18-04

## Bloqueios estratégicos
- DEC-RAES-P01 (PENDENTE DE FELIPE): aceitar o ViewModel Android (MusicModel.kt importa android.app.Application) ou extrair o estado de domínio. Sem a decisão, architecture não fecha integralmente.
- DEC-RAES-P02 (PENDENTE DE FELIPE): aceitar ou corrigir as 5 divergências de Home e Player em relação ao Stitch. Qualquer escolha altera a identidade visual aprovada.
- DEC-RAES-P03 (a ser registrada na V18-03, PENDENTE DE FELIPE): NewPipe, Media3, OkHttp e Coil entram no APK de release, embora a DEC-RAES-013 limite o uso ao debug. As opções são aceitar com a flag desligada ou mover para debugImplementation e app/src/debug.
- V17-10 fica substituída pela V18-06. Felipe ou o operador precisa encerrar a V17-10 no banco do RAES para que a V17 feche.
- A V18-05 exige aparelho autorizado por ADB. Sem ele, a V18-06, a V18-07 e a V18-08 só emitem not_measured nos critérios de aparelho.

## Alterações de roadmap
- Desvio declarado: a V18 continua a estabilização e não começa o RM-V11 (Playback Engine). A V17 terminou passed_with_pending, com Design Freeze e Integration Readiness negados, e o relatório da V17 condiciona o RM-V11 às duas prontidões. A V18 repete a auditoria com uma abordagem diferente: caminho absoluto da evidência (FM-012), análise de desempenho dependente da tarefa device em vez de WAITING_HUMAN, e pendências estáticas fechadas antes do APK.
- RM-V11 (Playback Engine com fonte real, base Prism, caminho anônimo primeiro, DEC-RAES-016) passa para a V19, condicionado ao Design Freeze e à Integration Readiness da V18. A confirmação do stream anônimo deixa de ser tarefa de entrada, porque a DEC-RAES-019 item 1 já a registrou manualmente.
- RM-V12 a RM-V15 se deslocam mais uma versão.
