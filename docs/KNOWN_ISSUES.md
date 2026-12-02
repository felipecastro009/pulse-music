# Problemas conhecidos

Mantido pelo RAES a cada consolidação (IDs `<tarefa>-F<nn>`). Itens iniciais herdados da documentação:

| ID | Severidade | Estado | Título |
|---|---|---|---|
| KI-001 | medium | mitigated (DEC-RAES-008: substituta aprovada, pendente da V12-07) | Originais de imagem aprovados da V8 ausentes; sem comparação visual direta possível |
| KI-002 | medium | open | TalkBack, redução de movimento, escala ampliada e navegação por três botões não validados |
| KI-003 | low | open | Fila e Letras usam proteção tonal local, sem o backdrop localizado da Opção F |
| KI-004 | low | open | Retrato bloqueado no manifesto; layouts adaptativos pendentes |
| KI-005 | medium | open | Desempenho: análise causal e cobertura de diferentes taxas de atualização pendentes |
| V9-07-F01 | low | open | Capas que repetem o alvo da legenda ainda expõem contentDescription próprio. Adiado na V12-04: o agente não tinha como executar build nem TalkBack para validar a mudança, e o escopo obrigatório era F03/F06 de V9-03 |
| V9-07-F03 | low | open | Versos das letras sem role Button e onClickLabel. Adiado na V12-04 pela mesma razão; requer validação com TalkBack (KI-002) |
