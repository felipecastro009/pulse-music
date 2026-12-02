# Plano V12: Diagnóstico da execução vazia do RAES e remediação do player com testes JVM puros

**Objetivo:** Antes de gastar mais tentativas, identificar e documentar por que V11-01, V11-02 e V11-03 falharam com saída vazia (a assinatura e3b0c44298fc1c14 é o prefixo do SHA-256 da string vazia). Depois, refazer a remediação do player e das superfícies flutuantes com outra abordagem: geometria e contraste extraídos para funções puras, verificadas por testes JVM em `testDebugUnitTest`, sem teste de UI instrumentado nem dispositivo. Em seguida, gerar o APK identificado, coletar evidências no OPPO (ou documentar o bloqueio ADB) e emitir o parecer de Design Freeze.

**Justificativa:** A V11 terminou sem nenhuma entrega. As três tarefas raiz, que não dependiam de nada, falharam 3 vezes com a mesma assinatura e3b0c44298fc1c14. Esse valor é o prefixo do SHA-256 da string vazia, então a falha registrada não tinha nenhuma saída. É um sintoma de execução (agente de implementação sem resposta, gate que não roda, worktree ou ambiente), não de produto. Pela FAILURE_MEMORY, repetir o plano sem diagnóstico desperdiçaria o teto de US$ 10 da versão (a V11 gastou US$ 5,00 sem nenhum artefato). Por isso a V12 começa com um diagnóstico barato e um canário, e as tarefas impl dependem dele. A abordagem técnica também muda: em vez do teste de UI determinístico da V11, que pode depender de runtime instrumentado ou de dispositivo, a geometria do player e o contraste viram funções puras testadas na JVM, com o gate restrito ao próprio módulo de teste (FM-005). O escopo da Forge foi reduzido a dois achados de domínio; os dois de acessibilidade podem só ser registrados. Para caber em 8 tarefas, a avaliação de desempenho da Pulse sai da V12: a V12-06 coleta os framestats Hybrid/Off como evidência bruta, e a análise fica para a próxima versão. O desempenho não é gate obrigatório. O catálogo real continua inelegível sem Design Freeze e sem DEC-RAES-002. Nenhuma tarefa é externa.

## Critérios de aceitação
- validation/raes/V12/DIAGNOSIS.md registra a causa da saída vazia nas tentativas da V11 (agente de implementação, gate, worktree, Gradle/SDK ou orçamento), com o comando e a saída que a comprovam. docs/FAILURE_MEMORY.md ganha a entrada FM-006 com a causa e a mitigação.
- Uma tarefa canário passa pelo mesmo caminho de execução das tarefas impl (agente de implementação, depois gate do módulo) e termina com saída não vazia e gate verde. Se a causa estiver em raes/ (protegido), o bloqueio fica registrado para Felipe com a alteração exata proposta, e V12-02 a V12-04 não são disparadas.
- Uma função pura calcula os retângulos de Play/Pause e Próxima por fração de progresso, e um teste JVM verifica interseção de área zero em 0,0, 0,25, 0,5, 0,75 e 1,0. O player usa essa função, e o teste passa em `./gradlew :app:testDebugUnitTest`.
- Um teste JVM calcula a razão de contraste WCAG dos rótulos da navegação e do mini player sobre o pior caso composto (conteúdo claro e conteúdo escuro atrás da proteção) e exige pelo menos 4,5:1. Outro teste JVM verifica que a largura da navegação não passa de 288 dp nas escalas de fonte 1,0 e 1,5. Os dois passam.
- V9-03-F03 e V9-03-F06 estão corrigidos, cada um com teste JVM próprio. V9-07-F01 e V9-07-F03 estão corrigidos ou registrados com justificativa em docs/KNOWN_ISSUES.md.
- O APK debug tem hash de commit e SHA-256 registrados em validation/raes/V12/. Build, testes unitários, lint e compilação dos testes instrumentados têm resultado registrado, e nenhum gate obrigatório fica not_measured.
- Instalação, abertura, capturas (conteúdo claro e escuro, escalas 1,0 e 1,5, posições intermediárias do player) e framestats Hybrid/Off saem do mesmo APK no OPPO, ou o bloqueio ADB fica documentado com o comando exato.
- A Lens emite um parecer visual independente sobre o APK medido. O Archivist consolida a memória, e o fechamento lista os pareceres de Design Freeze e Integration Readiness separadamente, com as pendências KI-001 e DEC-RAES-002.

## Tarefas
- `V12-01` (nexus, audit): Diagnosticar a falha de saída vazia da V11 e validar o pipeline com um canário
- `V12-02` (forma, impl): Extrair a geometria Orbital do player para uma função pura e eliminar a colisão Play/Pause × Próxima
- `V12-03` (forma, impl): Garantir contraste e largura dos rótulos flutuantes com cálculo JVM
- `V12-04` (forge, impl): Corrigir a etiqueta simulada traduzida e o next() após Ended; tratar as pendências de acessibilidade
- `V12-05` (sentinel, gates): Gerar e identificar o APK de entrega com todos os gates objetivos medidos
- `V12-06` (sentinel, device): Instalar no OPPO e coletar capturas e framestats do mesmo APK
- `V12-07` (lens, audit): Emitir parecer visual independente e proposta de Design Freeze
- `V12-08` (archivist, docs): Consolidar memória, achados e pareceres de prontidão da V12

## Bloqueios estratégicos
- Execução do RAES: as tarefas raiz da V11 falharam com saída vazia (assinatura e3b0c44298fc1c14 = SHA-256 da string vazia). Se a causa estiver em raes/, .raes/ ou na configuração do agente de implementação (caminhos protegidos), só Felipe pode aplicar a correção. Nesse caso, V12-02 a V12-08 aguardam.
- KI-001: os originais visuais aprovados da V8 estão ausentes. O Design Freeze final depende de Felipe recuperar esses originais ou aprovar a referência substituta que a Lens vai propor na V12-07.
- DEC-RAES-002: o primeiro provedor e o licenciamento seguem pendentes (conjuntos de dados, atribuição, termos de uso, limite de requisições, User-Agent). O piloto de catálogo real continua inelegível.
- V9-05-F01/F02: Prism e BitChord são GPL-3.0 e as políticas do YouTube impedem usar a Data API como fonte de áudio. O caminho com YouTube Music exige decisão estratégica de Felipe.
- Dispositivo: a V12-06 depende do OPPO autorizado via ADB. Sem ele, functional_tests e performance ficam bloqueados, com o comando documentado.

## Alterações de roadmap
- Desvio declarado: o RM-V11 (Playback Engine) continua adiado. A V12 repete o objetivo de remediação da V11 com outra abordagem (diagnóstico da execução primeiro, depois testes JVM puros em vez de teste de UI). O motivo: a V11 não entregou nada e o Design Freeze não foi aprovado.
- A análise de desempenho Hybrid/Off da Pulse (antiga V11-07) sai da V12 para caber em 8 tarefas e passa para a V13. A V12-06 coleta os framestats brutos para essa análise. O desempenho não é gate obrigatório.
- O piloto de catálogo real passa para a V13, condicionado ao Design Freeze aprovado, à Integration Readiness aprovada e à decisão DEC-RAES-002. Se essas condições não forem atendidas, a V13 é dedicada à análise de desempenho e ao fechamento do Design Freeze.
- Playback Engine, Advanced Music Experience, Android Ecosystem, Personalization e Production Readiness mantêm a ordem relativa e se deslocam mais uma versão (V14 a V18), sujeitos a reavaliação no fechamento da V12.
- A refatoração de CatalogRepository e do modelo de domínio (V9-03-F01, F02, F05 e F07) continua na especificação do primeiro adaptador, na versão do piloto de catálogo.
