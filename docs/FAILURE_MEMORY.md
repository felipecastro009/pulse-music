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

## V12: abordagens que não funcionaram
- **V12-02** (3 tentativas, assinatura `ad381cc9dbfad29b`): tentativas esgotadas (3). Não repetir a mesma abordagem; replanejar com abordagem diferente.
- **V12-03** (3 tentativas, assinatura `ad381cc9dbfad29b`): tentativas esgotadas (3). Não repetir a mesma abordagem; replanejar com abordagem diferente.
- **V12-04** (3 tentativas, assinatura `ad381cc9dbfad29b`): sem progresso: falha idêntica 3x (assinatura ad381cc9dbfad29b). Não repetir a mesma abordagem; replanejar com abordagem diferente.
- **V12-05** (0 tentativas, assinatura `None`): dependência bloqueada. Não repetir a mesma abordagem; replanejar com abordagem diferente.
- **V12-06** (0 tentativas, assinatura `None`): dependência bloqueada. Não repetir a mesma abordagem; replanejar com abordagem diferente.
- **V12-07** (0 tentativas, assinatura `None`): dependência bloqueada. Não repetir a mesma abordagem; replanejar com abordagem diferente.
- **V12-08** (0 tentativas, assinatura `None`): dependência bloqueada. Não repetir a mesma abordagem; replanejar com abordagem diferente.
- **V12-09** (3 tentativas, assinatura `7bd366072aa8a5a6`): sem progresso: falha idêntica 3x (assinatura 7bd366072aa8a5a6). Não repetir a mesma abordagem; replanejar com abordagem diferente.
