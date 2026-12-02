# Memória de falhas

Abordagens que não funcionaram. Não repetir sem uma razão nova.

- FM-001. Material 3 pelo BOM resolvia 1.4.0, onde as APIs Expressive eram internas. Fixado em 1.5.0.
- FM-002. Espresso transitivo falhava ao localizar `InputManager.getInstance` no SDK 37. Fixado em 3.7.0.
- FM-003. Implementação intermediária da V7 usou navegação horizontal; descartada em favor de ícones acima do texto.
- FM-004. Chamadas headless do Claude com configuração padrão custaram US$ 1,42 cada por carregar MCPs, skills e hooks globais (353 mil tokens). Mitigação: `--strict-mcp-config --mcp-config '{"mcpServers":{}}' --setting-sources project --disable-slash-commands` (US$ 0,033).
- FM-005. Gate de testes que roda a suíte inteira em tarefas paralelas independentes bloqueia a primeira tarefa por stubs da segunda (selftest do RAES). Cada tarefa deve ter o gate do próprio módulo.

## V10: abordagens que não funcionaram
- **V10-03** (3 tentativas, assinatura `fb7ab4fb74c750aa`): tentativas esgotadas (3). Não repetir a mesma abordagem; replanejar com abordagem diferente.
- **V10-04** (0 tentativas, assinatura `None`): dependência bloqueada. Não repetir a mesma abordagem; replanejar com abordagem diferente.
- **V10-05** (0 tentativas, assinatura `None`): dependência bloqueada. Não repetir a mesma abordagem; replanejar com abordagem diferente.
- **V10-06** (0 tentativas, assinatura `None`): dependência bloqueada. Não repetir a mesma abordagem; replanejar com abordagem diferente.
