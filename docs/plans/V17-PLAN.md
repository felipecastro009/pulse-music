# Plano V17: Estabilização da V16: desbloquear o instrumented, fechar i18n, contraste e rastreabilidade e reauditar o HEAD com um APK identificado

**Objetivo:** Fechar os bloqueios que impediram o Design Freeze e a Integration Readiness na V16, sem funcionalidades novas. Primeiro, reaplicar sobre o HEAD só a correção do CatalogNavigationTest do V16-FIX-67973e, que está bloqueado. Depois, passar para R.string os textos fixos em pt-BR, reduzir a legibilidade do conteúdo atrás do mini player e da navegação, e completar o KNOWN_ISSUES. Por fim, gerar um único APK do HEAD de raes/integration identificado por SHA-256 e commit, medi-lo no aparelho com todas as lacunas de evidência da V16 e repetir os pareceres da Lens e do Nexus sobre esse APK, incluindo o código do V16-10 e do V16-11.

**Justificativa:** A V16 terminou como passed_with_blocked, e as duas prontidões foram negadas. Os motivos foram 8 critérios em not_measured, o instrumented com 2 falhas, o V16-FIX-67973e bloqueado por conflito de merge e um HEAD (V16-10 e V16-11, YouTube Music e login) sem auditoria.

O diagnóstico do 67973e foi feito pelo git diff da branch raes/v16/v16-fix-67973e. Ela muda duas coisas:
- CatalogNavigationTest.kt: espera o IME fechar antes do toque, que é a causa do 'Failed to inject touch input';
- NowPlaying.kt: mexe no slider, o mesmo alvo já corrigido pelo V16-FIX-a0bb0e (f388276).

O conflito vem da sobreposição das duas correções do slider. A abordagem nova não remergeia a branch. Ela reaplica apenas a mudança do teste sobre o HEAD, sem tocar em NowPlaying.kt, e por isso não repete a abordagem registrada em FAILURE_MEMORY.

Avançar para a reprodução real (RM-V11) sem o freeze e sem auditoria do código de YouTube Music acumularia dívida sobre uma base não validada. Por isso a V17 é de estabilização. As tarefas impl são revisadas por código e gates (FM-007), e a evidência visual fica concentrada na tarefa device. As tarefas paralelas têm gates do próprio escopo (FM-005), e a identidade do APK sai do gate apk_identity (FM-011).

## Critérios de aceitação
- O gate instrumented passa com 0 falhas sobre um APK de teste mais novo que o APK do app, ambos gerados do mesmo commit de raes/integration. Isso inclui PlaybackGeometryTest (slider de 48 dp) e CatalogNavigationTest.
- Na V17-05, apk_identity.txt registra o SHA-256 e o commit, e a V17-06, a V17-07 e a V17-08 citam o mesmo SHA-256.
- Browse.kt e MusicTracks.kt não têm mais textos visíveis ou de acessibilidade fixos em pt-BR. Cada chave nova existe em values e em values-pt, values-pt-rPT, values-es, values-de, values-fr e values-it, ou fica marcada translatable=false com justificativa. O lint passa.
- As strings de strings_ytm_login.xml têm tradução nos 6 locales ou ficam marcadas translatable=false, por serem só de debug.
- docs/KNOWN_ISSUES.md registra todos os achados abertos listados no REPORT da V16 (incluindo V9-06-F01..F04, V15-03-F07, V15-08-F01/F05/F06, V16-07-F02..F09 e V16-08-F01..F10), cada um com estado e tarefa de correção ou '-'. O docs_links passa.
- A evidência da V17-06 contém: a saída de `wm density`, quadros intermediários de pelo menos uma transição do player, a captura do detalhe de playlist, o logcat filtrado por ResonanceRecompose durante o tour, e o resultado de favoritar, dar force-stop e relançar.
- validation/raes/V17/V17-07.md e validation/raes/V17/V17-08.md estão gravados em disco, com parecer explícito (pronto ou não pronto) sobre o SHA-256 da V17-05.
- build, unit, lint, androidtest_build, secrets_scan e scope_guard passam no HEAD final de raes/integration.

## Tarefas
- `V17-01` (forge, impl): Reaplicar sobre o HEAD só a espera do IME no CatalogNavigationTest (substitui o V16-FIX-67973e)
- `V17-02` (forge, impl): Mover para R.string os textos fixos em pt-BR, com traduções
- `V17-03` (forma, impl): Contraste: impedir que o texto do conteúdo fique legível atrás do mini player e da navegação
- `V17-04` (archivist, docs): Rastreabilidade: completar o KNOWN_ISSUES e registrar as decisões pendentes de design e arquitetura
- `V17-05` (sentinel, gates): Gates objetivos e identidade do APK no HEAD integrado
- `V17-06` (sentinel, device): Medição completa no aparelho sobre o APK da V17-05
- `V17-07` (lens, audit): Parecer de Design Freeze sobre o APK da V17 (referência substituta DEC-RAES-008)
- `V17-08` (nexus, audit): Integration Readiness sobre o HEAD, incluindo o código de YouTube Music e de login do V16-10 e do V16-11

## Bloqueios estratégicos
- Decisão de Felipe sobre o critério 10 da V16: MusicModel.kt:3 importa android.app.Application. As opções são aceitar o ViewModel Android no critério ou extrair o estado de domínio. Sem a decisão, o critério architecture não fecha integralmente.
- Decisão de Felipe sobre as divergências de Home e Player em relação ao Stitch: chips sem ícone, ausência do título 'Início', do sino e do avatar, capa repetida em Lançamentos, Favorita fora da faixa de ações e transporte sem cápsula. Mudar ou aceitar essas divergências altera a identidade visual aprovada.
- A confirmação em execução de que o stream anônimo funciona (DEC-RAES-016 item 2) exige rede real com o YouTube no aparelho. Ficou fora da V17 e entra na V18 como tarefa external.
- Se a V17-03 só conseguir resolver o contraste alterando de forma perceptível a translucidez aprovada, a correção depende de aprovação de Felipe.

## Alterações de roadmap
- Desvio declarado: a V17 é uma versão de estabilização da V16 e não avança o RM-V11 (Playback Engine). Justificativa: a V16 terminou passed_with_blocked, com Design Freeze e Integration Readiness negados, instrumented com 2 falhas, um FIX bloqueado e o código YouTube Music e de login sem auditoria. Avançar a reprodução real sobre essa base acumularia dívida não medida.
- RM-V11 (Playback Engine com fonte real) passa para a V18. A V18 começa com a confirmação em execução do caminho de stream anônimo e o fallback de login (DEC-RAES-016 e 017), marcada como external e condicionada ao Design Freeze e à Integration Readiness da V17.
- Os itens RM-V12 a RM-V15 se deslocam uma versão.
