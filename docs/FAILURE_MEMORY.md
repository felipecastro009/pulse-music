# Memória de falhas

Abordagens que não funcionaram. Não repetir sem uma razão nova.

- FM-001. Material 3 pelo BOM resolvia 1.4.0, onde as APIs Expressive eram internas. Fixado em 1.5.0.
- FM-002. Espresso transitivo falhava ao localizar `InputManager.getInstance` no SDK 37. Fixado em 3.7.0.
- FM-003. Implementação intermediária da V7 usou navegação horizontal; descartada em favor de ícones acima do texto.
- FM-004. Chamadas headless do Claude com configuração padrão custaram US$ 1,42 cada por carregar MCPs, skills e hooks globais (353 mil tokens). Mitigação: `--strict-mcp-config --mcp-config '{"mcpServers":{}}' --setting-sources project --disable-slash-commands` (US$ 0,033).
- FM-005. Gate de testes que roda a suíte inteira em tarefas paralelas independentes bloqueia a primeira tarefa por stubs da segunda (selftest do RAES). Cada tarefa deve ter o gate do próprio módulo.

## FM-007: revisão visual exigida em tarefa impl sem evidência possível

- **Sintoma:** V12-02 e V12-03 esgotaram 3 tentativas com `request_changes` da Lens por "sem screenshots após a mudança", embora build, unit, scope e secrets passassem.
- **Causa:** a captura do APK só existe na tarefa device (V12-06), que depende das tarefas impl. O critério era inalcançável dentro da tarefa. Em V12-03 havia também defeito real: função de largura não ligada à produção porque `MainActivity.kt` estava fora do escopo.
- **Mitigação:** tarefas `impl` são revisadas por código, testes e gates (`runtime.py`, `prompts.py`); evidência visual fica para device e para o parecer da Lens. O planejador deve incluir no escopo todo arquivo que precise consumir uma função extraída.

## FM-008: queda de rede consumiu tentativas

- **Sintoma:** V12-04 e V12-09 bloquearam com falha idêntica 3x (`Can't reach the API server (ENOTFOUND)`); V12-02 e V12-03 perderam tentativas.
- **Causa:** DNS/internet indisponível na máquina; o erro não casava com o padrão de falha transitória.
- **Mitigação:** `ENOTFOUND`, `EAI_AGAIN`, `ETIMEDOUT`, `ECONNRESET` e `Can't reach the API server` entram em `RATE_RE` (agents.py): pausa com backoff, sem gastar tentativa.

## FM-009: pausa durante a revisão reexecuta a implementação

- **Sintoma:** V12-08 passou nos gates na tentativa 2, o orçamento pausou o runtime na revisão, e a retomada rodou a tentativa 3 como nova implementação até esgotar as tentativas.
- **Causa:** `_change` recomeça sempre em IMPLEMENTING; não há retomada na revisão.
- **Mitigação:** pendente. Proposta: guardar a fase em que a pausa ocorreu e retomar da revisão sem gastar tentativa. A branch `raes/v12/v12-08` tem conteúdo baseado numa revisão desatualizada e não deve ser mergeada.
