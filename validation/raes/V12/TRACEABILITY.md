# Rastreabilidade V12

| Tarefa | Critérios | Gates (último estado) | Commit | Revisor independente |
|---|---|---|---|---|
| V12-01 | A causa da saída vazia está identificada com evidência ou, se não for possível identificá-la, as hipóteses descartadas estão listadas com o motivo., O canário passa pelo caminho agente de implementação mais gate do módulo e produz saída não vazia com gate verde., FM-006 descreve a causa e a mitigação. Nenhum arquivo protegido foi alterado. | audit:nexus=pass |  | n/a |
| V12-02 | A função de geometria é pura e testada na JVM, sem dispositivo., A interseção entre Play/Pause e Próxima tem área zero em 0,0, 0,25, 0,5, 0,75, 1,0 e na varredura de 0,01., O player usa a função extraída. Os nomes e a composição Orbital e Sculpted estão preservados. | scope_guard=pass, secrets_scan=pass, build=pass, unit=pass, review:lens=fail | 87c9d705f0 | sim |
| V12-03 | O contraste calculado é de pelo menos 4,5:1 no pior caso composto, claro e escuro, para a navegação e o mini player., A largura da navegação é de até 288 dp nas escalas 1,0 e 1,5, verificada por teste JVM., A Opção F continua reconhecível: a navegação é mais translúcida que o mini player. | scope_guard=pass, secrets_scan=pass, build=pass, unit=pass, review:lens=fail | 74e629b7c5 | sim |
| V12-04 | V9-03-F03 e V9-03-F06 estão corrigidos, cada um com teste JVM que passa., V9-07-F01 e V9-07-F03 estão corrigidos ou registrados com justificativa em KNOWN_ISSUES., Não há alteração de arquitetura nem nova dependência. |  |  | n/a |
| V12-05 | GATES.md tem o hash do commit, o SHA-256 do APK e o resultado de build, unit, lint e compilação dos testes instrumentados., Os gates obrigatórios automated_tests, build e security estão medidos., Nenhum resultado foi inferido sem execução. |  |  | n/a |
| V12-06 | Capturas e framestats saem do APK com o SHA-256 registrado na V12-05., A escala de fonte do aparelho foi restaurada., Sem dispositivo, o bloqueio fica documentado com o comando exato. |  |  | n/a |
| V12-07 | O parecer é independente e cita a captura de cada achado., Os achados V9-04 estão com estado confirmado ou refutado., A proposta de referência substituta para KI-001 está explícita e marcada como pendente de Felipe. |  |  | n/a |
| V12-08 | Cada achado tratado na V12 tem estado e tarefa de correção atualizados., Os pareceres de Design Freeze e Integration Readiness estão separados e citam evidências da mesma revisão., As decisões pendentes de Felipe estão listadas explicitamente. |  |  | n/a |
| V12-09 | architecture |  |  | n/a |
