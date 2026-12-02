# Plano V11: Remediação do player e das superfícies flutuantes com verificação objetiva antes do catálogo real

**Objetivo:** Destravar a cadeia bloqueada da V10 com uma abordagem diferente: transformar a colisão Play/Pause × Próxima e a legibilidade dos rótulos em critérios testáveis por código antes da validação física. Depois, gerar um APK identificado, medi-lo no OPPO (ou documentar o bloqueio ADB) e emitir pareceres separados de Design Freeze e Integration Readiness com evidência da mesma revisão.

**Justificativa:** A V10 terminou como passed_with_blocked: a V10-03 esgotou 3 tentativas e travou toda a cadeia V10-04 a V10-08. Por FAILURE_MEMORY, a mesma abordagem não se repete. Na V10-03, a correção visual dependia de inspeção subjetiva durante o gesto. A V11 separa o problema em dois critérios objetivos e menores, verificáveis por teste antes do dispositivo: geometria em frações de progresso fixas e contraste calculado. As duas tarefas correm em paralelo, cada uma com o gate do próprio módulo (FM-005). Assim, uma falha numa delas não bloqueia a outra. Pequenas correções internas de i18n, acessibilidade e motor simulado entram em paralelo porque são baratas, testáveis e reduzem os critérios not_measured. A validação física passa a ser uma única tarefa de coleta, que funde as antigas V10-05 e V10-06 e elimina um elo da cadeia. O catálogo real continua inelegível: o Design Freeze não foi aprovado e DEC-RAES-002 segue pendente. Nenhuma tarefa é externa.

## Critérios de aceitação
- Um teste de UI determinístico avalia o player nas frações de progresso 0,0, 0,25, 0,5, 0,75 e 1,0, sem depender de gesto físico, e verifica que a interseção dos limites de Play/Pause e Próxima tem área zero em todas elas. O teste passa na revisão entregue.
- Um teste unitário calcula a razão de contraste WCAG dos rótulos da navegação e do mini player sobre o pior caso composto (conteúdo claro e conteúdo escuro atrás da proteção) e exige pelo menos 4,5:1. O teste passa, e a largura da navegação continua limitada a 288 dp nas escalas de fonte 1,0 e 1,5.
- V9-03-F03, V9-03-F06, V9-07-F01 e V9-07-F03 estão corrigidos, cada um com teste próprio, ou estão registrados com justificativa em docs/KNOWN_ISSUES.md.
- O APK debug de entrega tem hash de commit e SHA-256 registrados em validation/raes/V11/. Build, testes unitários, lint e compilação dos testes instrumentados têm resultado registrado na V11, e nenhum gate obrigatório fica not_measured.
- Instalação, abertura, capturas (conteúdo claro e escuro, escalas 1,0 e 1,5, posições intermediárias do player) e quadros Hybrid/Off saem do mesmo APK no OPPO, ou o bloqueio ADB fica documentado com o comando exato.
- Lens e Pulse emitem pareceres independentes sobre o APK medido. Atlas fecha a versão com os dois pareceres separados e lista explicitamente as pendências de KI-001 e DEC-RAES-002.

## Tarefas
- `V11-01` (forma, impl): Eliminar a colisão entre Play/Pause e Próxima com teste geométrico por fração de progresso
- `V11-02` (forma, impl): Garantir a legibilidade dos rótulos flutuantes com contraste calculado
- `V11-03` (forge, impl): Corrigir i18n, acessibilidade e motor simulado de baixo risco
- `V11-04` (sentinel, gates): Gerar e identificar o APK de entrega com os gates objetivos
- `V11-05` (sentinel, device): Instalar no OPPO e coletar capturas e quadros do mesmo APK
- `V11-06` (lens, audit): Emitir parecer visual independente sobre o APK medido
- `V11-07` (pulse, audit): Avaliar o desempenho Hybrid/Off e explicitar os limites da medição
- `V11-08` (archivist, docs): Consolidar memória, achados e pareceres de prontidão

## Bloqueios estratégicos
- KI-001: os originais visuais aprovados da V8 estão ausentes. O Design Freeze final depende de Felipe recuperar esses originais ou aprovar explicitamente uma referência substituta (a Lens propõe uma na V11-06).
- DEC-RAES-002: o primeiro provedor e o licenciamento seguem pendentes (conjuntos de dados, atribuição, termos de uso, limite de requisições, User-Agent). Nenhuma tarefa externa foi planejada, e o piloto de catálogo real continua inelegível.
- V9-05-F01 e F02: Prism e BitChord são GPL-3.0, e as políticas do YouTube impedem usar a Data API como fonte de áudio. Qualquer caminho de integração com YouTube Music exige decisão estratégica de Felipe.
- Dispositivo físico: a V11-05 depende do OPPO autorizado via ADB. Sem ele, functional_tests e performance ficam bloqueados com o comando documentado.
- perf_gfxinfo não tem implementação automática. Desempenho continua sendo análise manual de framestats, com limites explícitos.

## Alterações de roadmap
- Desvio declarado: o RM-V11 (Playback Engine) é adiado. A V11 conclui a remediação da cadeia bloqueada da V10 (V10-03 a V10-08), porque o Design Freeze não foi aprovado e o plano V10 condiciona o catálogo real aos dois pareceres.
- O piloto de catálogo real (segunda metade do RM-V10, desdobrado na V10) continua como próximo marco elegível. Ele passa para a V12, condicionado ao Design Freeze aprovado, à Integration Readiness aprovada e à decisão DEC-RAES-002.
- Playback Engine, Advanced Music Experience, Android Ecosystem, Personalization e Production Readiness conservam a ordem relativa e se deslocam uma versão (V13 a V17), sujeitos a reavaliação no fechamento da V11.
- A refatoração de CatalogRepository e do modelo de domínio (V9-03-F01, F02, F05, F07) fica explicitamente na especificação do primeiro adaptador, na versão do piloto de catálogo, e não na V11.
