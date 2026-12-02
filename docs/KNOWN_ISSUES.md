# Problemas conhecidos

Mantido pelo RAES a cada consolidação (IDs `<tarefa>-F<nn>`). Itens iniciais herdados da documentação:

| ID | Severidade | Estado | Título |
|---|---|---|---|
| KI-001 | medium | mitigated (DEC-RAES-008: substituta aprovada, pendente da V12-07) | Originais de imagem aprovados da V8 ausentes; sem comparação visual direta possível |
| KI-002 | medium | open | TalkBack, redução de movimento, escala ampliada e navegação por três botões não validados |
| KI-003 | low | open | Fila e Letras usam proteção tonal local, sem o backdrop localizado da Opção F |
| KI-004 | low | open | Retrato bloqueado no manifesto; layouts adaptativos pendentes |
| KI-005 | medium | open | Desempenho: análise causal e cobertura de diferentes taxas de atualização pendentes |
| V9-04-F02 | low | resolved (visual, ressalva de densidade) | Navegação flutuante acima de 288dp em fonte 1,5x. V14-07 (`validation/raes/V14/reports/V14-07.md:27`) confirma visualmente a cápsula igual em 1,0x e 1,5x, sem corte; a conversão px→dp aguarda o registro de `wm density` |
| V14-01-F03 | medium | resolved | Gate instrumented quebrado. Passou na V14-06 (`instrumented=pass`, `validation/raes/V14/REPORT.md:17`) |
| V14-01-F04 | medium | open (runtime em `raes/`) | Assinatura constante do gate instrumented: `sha(msg)` sobre mensagem fixa (`validation/raes/V14/reports/V14-01.md:41`). Correção só por Felipe |
| V14-07-F02 | low | resolved (divergência de REPORT) | Achado baseado no REPORT anterior à reexecução de V14-05 e V14-06; o REPORT regenerado (`validation/raes/V14/REPORT.md:16-17`) registra ambas DONE. Ver FM-012 |
| V14-08-F01 | low | resolved (divergência de REPORT) | Mesma causa de V14-07-F02, conforme o REPORT regenerado (`validation/raes/V14/REPORT.md:16-17`). Ver FM-012 |
