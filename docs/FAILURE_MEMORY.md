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

## FM-010: instrumentados rodam com APK de teste desatualizado

- **Sintoma:** V13-05 instalou o APK de teste e deu `NoSuchFieldError: No field INSTANCE ... DemoFixtures` em CompactLayoutTest (1 de 16 testes). A V14-02 foi planejada para corrigir código do app que já estava certo.
- **Causa:** a V13-02 mudou `DemoFixtures` de object para class; o `androidtest_build` falhou na V13-04, o APK de teste antigo permaneceu, e o gate `instrumented` o instalou contra o app novo.
- **Mitigação:** `Device.instrumented` recusa APK de teste mais antigo que o APK do app (`adb.py`). Tarefas condicionais ("só corrige se o diagnóstico mandar") não devem bloquear dependentes quando terminam sem alteração.

## FM-011: ninguém registra o SHA-256 do APK

- **Sintoma:** V12, V13 e V14 ficaram sem Design Freeze porque a Lens não achou o SHA-256 do APK, exigido pela DEC-RAES-008 para a referência substituta.
- **Causa:** o gate `build` só compila e a tarefa `gates` não grava nada; os agentes de auditoria não tinham ferramenta de escrita (FM-008).
- **Mitigação:** gate builtin `apk_identity` grava `apk_identity.txt` (SHA-256, commit, tamanho) na evidência da tarefa e entra nos gates padrão de tarefas `gates` (`gates.py`, `planner.py`). Falha se o APK não existe.

## V16: abordagens que não funcionaram
- **V16-FIX-67973e** (1 tentativas, assinatura `None`): merge na integração falhou: Auto-merging app/src/main/java/com/resonance/music/NowPlaying.kt
CONFLICT (content): Merge conflict in app/src/main/java/com/resonance/music/NowPlaying.kt
Automatic merge failed; fix conflicts and the. Não repetir a mesma abordagem; replanejar com abordagem diferente.

## FM-012 · Auditoria diz "sem evidência" por ler a worktree em vez do checkout principal
- **Sintoma:** o parecer da Lens da V17-07 declarou "sem capturas e sem SHA-256", embora as 10 capturas e o `apk_identity.txt` existissem em `validation/raes/V17/evidence/` do checkout principal.
- **Causa:** a worktree da tarefa não contém a evidência; o spec gerado pelo Atlas não trazia o caminho absoluto.
- **Mitigação:** `report_prompt` injeta o caminho absoluto da evidência da versão e `claude_extra_dirs` libera a leitura de `validation/`. Auditorias listam essa pasta antes de concluir "sem evidência".
