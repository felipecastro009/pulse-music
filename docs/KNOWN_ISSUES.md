# Problemas conhecidos

Mantido pelo RAES a cada consolidação (IDs `<tarefa>-F<nn>`). Itens iniciais herdados da documentação:

| ID | Severidade | Estado | Título |
|---|---|---|---|
| KI-001 | medium | mitigated (DEC-RAES-008: substituta aprovada, pendente da V12-07) | Originais de imagem aprovados da V8 ausentes; sem comparação visual direta possível |
| KI-002 | medium | open | TalkBack, redução de movimento, escala ampliada e navegação por três botões não validados |
| KI-003 | low | open | Fila e Letras usam proteção tonal local, sem o backdrop localizado da Opção F |
| KI-004 | low | open | Retrato bloqueado no manifesto; layouts adaptativos pendentes |
| KI-005 | medium | open | Desempenho: análise causal e cobertura de diferentes taxas de atualização pendentes |

## Reconciliação da V18

| ID | Severidade | Estado na V18 | Tarefa ou decisão | Achado original |
|---|---|---|---|---|
| V12-09-F02 | high | corrigido | DEC-RAES-015 | O Resonance não tem LICENSE; incorporar código GPLv3 obriga a relicenciar o APK |
| V15-03-F04 | medium | corrigido | V18-03 | Traceability: KNOWN_ISSUES.md não registra os achados abertos e tem KIs sem tarefa |
| V16-08-F03 | high | corrigido | V18-03 | KNOWN_ISSUES não lista os achados herdados (V16-03 não concluída) |
| V17-07-F01 | high | refutado | FM-012 | Evidência da V17-05 e da V17-06 ausente: freeze não avaliável |
| V17-07-F02 | high | refutado | FM-012 | SHA-256 do APK da V17 não registrado |
| V17-07-F03 | high | a medir | V18-05 | Contraste da V17-03 sem verificação em pixels |
| V17-07-F04 | high | a medir | V18-05 | Motion e slider de 48 dp sem medição no aparelho |
| V17-07-F05 | low | aberto | - | Letras sincronizadas sem PNG de referência |
| V17-07-F06 | info | adiado para V19 | DEC-RAES-021 | Divergências de Home e Player registradas como pendentes (DEC-RAES-P02) |
| V17-08-F01 | high | corrigido | V17-FIX-10b9a6 | UI acessa provedores concretos fora do CatalogRepository |
| V17-08-F02 | high | evidência parcial | V18-05 | V17-05 e V17-06 inexistentes: persistência e recomposição não medidas |
| V17-08-F03 | medium | aceito na V18 | DEC-RAES-021 | MusicModel.kt segue pendente de decisão (DEC-RAES-P01) |
| V17-08-F04 | medium | corrigido | V18-03 | KNOWN_ISSUES desatualizado depois da V17-04 |
| V17-08-F05 | low | corrigido | V18-01 | Strings do login YTM só em pt-BR e textos fixos residuais |
| V17-08-F06 | low | decisão pendente | DEC-RAES-P03 | NewPipe, Media3 e OkHttp entram no APK de release |
| V17-08-F07 | low | corrigido | V18-02 | Cabeçalho de origem incompleto em YouTubeMusic.kt |
| V9-05-F01 | critical | resolvido por decisão | DEC-RAES-006/015 | Prism e BitChord são GPL-3.0, e o Prism ainda depende do NewPipe Extractor (GPL-3.0) |

### Evidência da reconciliação

- O arquivo [LICENSE](../LICENSE) registra a GPLv3 aprovada na DEC-RAES-015. A DEC-RAES-006 e a DEC-RAES-015 definem os requisitos de atribuição.
- A identidade do APK e os dados de desempenho da V17 existem no checkout principal. A FM-012 explica por que os pareceres deixaram de encontrá-los. As medições de contraste, animação e persistência da V18 exigem evidência própria.
- A V17-FIX-10b9a6 isolou os provedores concretos no modelo. A DEC-RAES-021 aceita o vínculo com Android na V18 e adia as divergências visuais para a V19.
- A V18-01 traduz o login e as strings residuais de Browse. A V18-02 completa as atribuições. A DEC-RAES-P03 mantém a decisão de empacotamento aberta.
