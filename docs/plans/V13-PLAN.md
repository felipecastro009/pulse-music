# Plano V13: Fechamento do Design Freeze com evidência identificada pelo APK e contrato de catálogo pronto para o piloto MusicBrainz

**Objetivo:** Fechar a dívida perceptual da V12: corrigir os achados visuais, de acessibilidade e de i18n ainda abertos (V9-04-F06/F07/F08, V9-07-F01/F03, V9-03-F03), gerar um APK identificado por SHA-256, capturar no OPPO a referência substituta aprovada em DEC-RAES-008 e emitir o parecer de Design Freeze sobre capturas reais. Em paralelo, preparar o piloto MusicBrainz (DEC-RAES-007) sem chamadas de rede: evoluir CatalogRepository para consultas suspensas com cursor e estados de erro, retirar o acesso direto da UI ao singleton Catalog e consolidar os requisitos de licença do piloto. Por fim, consolidar a memória da V12 e da V13 com uma abordagem diferente da que esgotou a V12-08.

**Justificativa:** A V12 terminou passed_with_blocked: o código tem as correções de contraste, largura de 288dp e geometria do player cobertas por testes JVM, mas não há capturas, o APK não tem hash, o parecer visual foi feito só sobre código e a V12-08 esgotou as tentativas. A condição registrada no plano da V12 para iniciar o piloto de catálogo real na V13 (Design Freeze e Integration Readiness aprovados) não foi atendida, então a V13 segue o ramo alternativo previsto: fechar o Design Freeze e fazer a análise de desempenho. Como DEC-RAES-007 já aprovou o MusicBrainz, a V13 adianta o passo 2 da V10_PROPOSAL (contrato de CatalogRepository), que é interno, não depende de rede e resolve V9-03-F01/F05/F06/F07 sem tocar a identidade visual. Lições aplicadas: FM-007 (tarefas impl são revisadas por código e testes; evidência visual fica para device e Lens; arquivos consumidores entram no escopo, incluindo MainActivity.kt), FM-005 (cada impl usa o gate unit do próprio escopo e as tarefas impl são sequenciais para não haver stubs cruzados) e FM-008 (falhas de rede não são motivo para replanejar). A V12-08 é refeita como tarefa documental estreita, com arquivos de saída explícitos, sem leitura de evidência bruta e dependente das tarefas que produzem os fatos a registrar. O gate automated_tests (V12-01-F01) não é usado: só gates da lista válida aparecem no plano.

## Critérios de aceitação
- Gates build, unit, lint e androidtest_build passam no HEAD de raes/integration depois de todas as tarefas impl.
- O SHA-256 de app/build/outputs/apk/debug/app-debug.apk está registrado em validation/raes/V13/, com o commit do HEAD do qual o APK saiu.
- Existe validation/raes/V13/screenshots/ com capturas do OPPO rotuladas como 'referência substituta (DEC-RAES-008)' e associadas ao SHA-256 do APK; se não houver ADB autorizado, o bloqueio e o comando exato de docs/ADB.md estão registrados e nenhum critério visual aparece como pass.
- O parecer da Lens cita os PNG abertos e classifica V9-04-F01, F02, F04, F05, F06, F07 e F08 como confirmados corrigidos, abertos ou not_measured; o Design Freeze só é declarado pronto se todos os critérios visuais obrigatórios tiverem evidência em captura.
- Nenhum arquivo de UI (Browse.kt, NowPlaying.kt, MainActivity.kt) referencia o singleton Catalog diretamente; todo acesso passa por CatalogRepository, coberto por teste JVM com fonte simulada que exercita paginação por cursor, cancelamento e estados de erro/offline distintos.
- Nenhuma requisição de rede, dependência HTTP nova, credencial ou User-Agent com contato real entra no código da V13.
- docs/KNOWN_ISSUES.md e docs/FAILURE_MEMORY.md refletem o estado de V12-08, FM-006 e dos achados V9-04/V9-07 tratados, com links verificados pelo gate docs_links.

## Tarefas
- `V13-01` (forma, impl): Corrigir achados visuais, de acessibilidade e de i18n remanescentes nas superfícies existentes
- `V13-02` (forge, impl): Contrato suspenso de CatalogRepository com cursor, cancelamento e estados de erro, sem rede
- `V13-03` (scout, research) [externa, aguarda decisão humana]: Consolidar requisitos de licença e uso do piloto MusicBrainz
- `V13-04` (sentinel, gates): Gates objetivos e APK identificado por SHA-256
- `V13-05` (sentinel, device): Smoke, instrumentados, framestats e capturas da referência substituta no OPPO
- `V13-06` (lens, audit): Parecer de Design Freeze sobre capturas reais da referência substituta
- `V13-07` (pulse, audit): Análise de desempenho Blur Hybrid vs Off a partir dos framestats
- `V13-08` (archivist, docs): Consolidação estreita da memória V12 e V13

## Bloqueios estratégicos
- V12-01-F01/F02/F03: o gate 'automated_tests' não existe no runtime, e o runtime aceita gates desconhecidos e trata erro de configuração como retentativa. A correção fica em raes/ (caminho protegido), então só Felipe pode aplicá-la. A V13 contorna o problema usando apenas gates válidos.
- V12-01-F04: a implementação roda em Claude, não em Codex como diz DEC-RAES-004. Felipe precisa decidir se atualiza a configuração ou a decisão.
- Dispositivo: V13-05 a V13-07 dependem do OPPO autorizado via ADB. Sem ele, o Design Freeze continua não pronto e o desempenho fica not_measured.
- Piloto MusicBrainz com rede (V14): falta o contato para RESONANCE_MB_USER_AGENT. Felipe fornece esse valor por variável de ambiente, nunca commitada.
- V9-05-F01/F02 e V12-09-F01/F02: o caminho com YouTube Music e a incorporação de código GPLv3 (que exige LICENSE na raiz e relicenciamento do APK) continuam dependendo de decisão estratégica de Felipe. A V13 não incorpora código do Prism nem do BitChord.

## Alterações de roadmap
- Desvio declarado: a V13 segue o ramo alternativo previsto no plano da V12, fechando o Design Freeze e fazendo a análise de desempenho Hybrid/Off. O piloto de catálogo real com rede não entra, porque as condições de Design Freeze e Integration Readiness não foram atendidas na V12.
- Antecipação: o passo 2 da V10_PROPOSAL (contrato suspenso de CatalogRepository, V9-03-F01/F05/F06/F07) entra na V13 porque é interno, não usa rede e não muda a identidade visual. Com isso, o piloto MusicBrainz da V14 fica restrito ao adaptador HTTP.
- O piloto MusicBrainz com requisições reais (V10_PROPOSAL, passos 3 a 5) passa para a V14. Ele depende do Design Freeze aprovado em V13-06 e do User-Agent fornecido por Felipe.
- Playback Engine, Advanced Music Experience, Android Ecosystem, Personalization e Production Readiness mantêm a ordem relativa e passam para V15 a V19, com reavaliação no fechamento da V13.
