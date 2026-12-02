# V8 auditada no contexto da V9

Esta revisão interna verifica a base V8 presente na árvore da V9. A ausência do ZIP V8 consolidado nesta árvore impede reaplicar seus checks com o APK histórico exato. As comparações recuperadas identificam os recortes intermediários da V7/V8. Os PNGs de Stitch são referências históricas e as decisões geométricas textuais continuam vigentes.

| Elemento | Implementação identificada | Como verificar e limites |
|---|---|---|
| Orbital | Cápsula, alvo e botão separados, com dimensões e contraste em FloatingTokens | PlaybackGeometryTest verifica medidas e separação. Recorte do mini player evidencia a cápsula e os controles |
| Proposta A | Arte e margens controladas por tokens; fallback para arte indisponível | PlaybackGeometryTest e fixtures. Checagem física sob escala extrema segue pendente |
| Sculpted | Três superfícies com alturas e geometria próprias; ação central muda de forma | Recortes do player, teste de navegação. Os originais visuais definitivos estão ausentes |
| Navegação tonal e grafite | Altura, cápsula e ícones acima dos rótulos. AppScaffold deriva a aba e a visibilidade | FloatingNavigationTest e CatalogNavigationTest. Capturas de navegação apresentam estados de mídia e detalhes onde disponíveis |
| Paletas em conflito | O mini player conserva a cor da faixa. A V9 usa as cores da página no ambiente do detalhe e no tratamento inferior | Capturas de detalhes com a faixa carregada. Aprovação perceptual externa pendente |
| Opção F | Proteção superior por rolagem e inferior por ocupação; backdrop localizado com fallback tonal | Condições hybrid/off e capturas de continuidade. Fila e letras ainda usam proteção tonal local |
| Cabeçalhos | Um único título acessível com trajetória e tamanho guiados pela geometria, dock ao lado de voltar e proteção por baixo | CollapsingHeaderTest verifica alinhamento, exclusividade e retorno. Capturas sequenciais mostram álbum, playlist e artista onde disponível. Revisão de escalas ampliadas e títulos longos pendente |
| Visibilidade | Política central diferencia exploração, teclado e modos imersivos; mídia pausada continua carregada | FloatingVisibilityTest e CatalogNavigationTest. Histórico está na fila nesta árvore; não há tela de histórico da Biblioteca nem autenticação |
| Data-Ready | Fixtures implementam espera, skeleton, vazio, erro, retry, parcial, indisponível e listas grandes | Evidências indicadas no manifesto. Home geral e menus ainda exigem expansão |
| Acessibilidade | Rótulos, semântica e áreas de toque exercitados em testes; preservação da escala no Compose | TalkBack, redução de movimento, três botões e validação de traduções por idioma permanecem abertos |
| Desempenho | Registros V7/V8 indicam sensibilidade a progresso e desenho. A V9 mede o mesmo APK com opções de continuidade distintas | Consultar condições no relatório V9. Comparação causal e cobertura de frequências físicas seguem abertas |

O parecer V8 continua pendente de auditoria externa. A revisão V9 não constitui aprovação de Design Freeze.
