# Plano V10: Validação do player e das superfícies flutuantes antes do catálogo real

**Objetivo:** Concluir a rastreabilidade herdada da V9, corrigir as quebras visuais reproduzidas e medir a transição do player no OPPO. Encerrar a versão com pareceres separados de Design Freeze e Integration Readiness, cada um sustentado por evidências da revisão avaliada.

**Justificativa:** A V9 terminou com `passed_with_blocked`. Build e testes passaram, mas o relatório reprovou fidelidade visual, contraste, motion e rastreabilidade. A correção de largura já está integrada e tem teste para 288 dp. Na V9-08, os gates documentais passaram. A última revisão recebeu HTTP 400 porque o esquema enviado omitia `file` da lista de campos obrigatórios de cada achado. O esquema presente no disco já inclui o campo, o que justifica reaproveitar o trabalho e conferir o esquema efetivamente enviado na próxima revisão. O plano usa a revisão local 6d34345 como referência. As verificações da V10 abaixo ainda serão executadas.

## Critérios de aceitação
- Os cinco relatórios V9-03 a V9-07 estão acessíveis pelo índice de memória e vinculados aos requisitos correspondentes, com estado, evidência e revisão independente.
- As capturas no OPPO permitem verificar a leitura dos rótulos sobre conteúdo claro e escuro. Nas posições intermediárias avaliadas, as faces visíveis de Play/Pause e Próxima têm interseção de área zero. A navegação conserva o máximo de 288 dp nas escalas de fonte 1,0 e 1,5.
- O APK debug final tem revisão e SHA-256 registrados. Build, testes unitários, lint e compilação dos testes instrumentados têm resultados da V10. Instalação, abertura e testes físicos têm resultado próprio ou bloqueio ADB documentado.
- A comparação Hybrid/Off identifica APK, frequência ativa, duração e número de quadros por janela. Uma conclusão sobre latência exige eventos de entrada e apresentação correlacionados.
- Atlas registra o que foi aprovado, o que continua pendente e qual evidência falta para cada parecer. Uma pendência física, visual, de desempenho ou de licenciamento continua explícita no fechamento.

## Tarefas
- `V10-01` (archivist, docs): Recuperar a rastreabilidade da V9 e concluir a revisão independente
- `V10-02` (sentinel, device): Estabelecer a referência física após a correção de 288 dp
- `V10-03` (forma, impl): Verificar e corrigir legibilidade e colisão durante o gesto
- `V10-04` (sentinel, gates): Validar e identificar o APK de entrega
- `V10-05` (sentinel, device): Instalar e testar a entrega no OPPO
- `V10-06` (forge, docs): Coletar capturas e tempos de quadro do mesmo APK
- `V10-07` (lens, audit): Emitir parecer visual independente sobre o APK medido
- `V10-08` (pulse, audit): Avaliar desempenho e explicitar os limites da medição

## Bloqueios estratégicos
- Os originais visuais aprovados da V8 continuam ausentes segundo KI-001. A inspeção no OPPO permite julgar legibilidade e geometria. A comparação final com a referência aprovada depende da recuperação dos originais ou de uma decisão explícita de Felipe sobre a referência substituta.
- A matriz automática de desempenho aponta para `perf_gfxinfo`, ainda sem implementação. Se permanecer `not_measured`, Atlas deve registrar essa limitação no parecer de prontidão. As medições e a análise local podem prosseguir.
- A escolha do primeiro provedor e a decisão de licenciamento continuam pendentes em DEC-RAES-002. MusicBrainz é candidato a um piloto de metadados. Antes de qualquer tarefa externa, Felipe precisa decidir sobre conjuntos de dados, atribuição, condições de uso, limite de requisições e identificação do cliente. A auditoria V9-05 registrou acesso incompleto às fontes primárias.

## Alterações de roadmap
- Dividir RM-V10 em duas entregas. Esta V10 fecha as pendências verificáveis da V9. O piloto de catálogo real passa a ser o próximo marco elegível, condicionado aos dois pareceres de prontidão e à decisão de licenciamento.
- Conservar a ordem posterior de catálogo, motor de reprodução, experiência musical avançada, ecossistema Android, personalização e produção. Definir a numeração na próxima consolidação conforme o resultado da V10.
- Manter os achados de domínio, i18n, persistência e acessibilidade vinculados aos requisitos e às limitações da V9. Atravessamentos de CatalogRepository e dependências de recursos Android devem ser reavaliados ao especificar o primeiro adaptador.
