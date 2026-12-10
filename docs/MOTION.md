# Motion System global — obrigatório
Centralize tokens em MotionSystem/CompositionLocal ou MotionScheme Material 3 Expressive compatível. Use spatial/effects/gesture, springs amortecidas sem overshoot excessivo, animações interrompíveis e reversíveis; não bloquear interação. Durações iniciais: feedback 100–150ms, mudanças de estado 200–350ms, transições imersivas 350–550ms; cor 300–500ms. Ajustar em dispositivo. Redução de movimento respeita escala do sistema: remover loops decorativos e transformações grandes, manter feedback essencial. Nenhum efeito contínuo fora de viewport ou quando app em background.
## Contratos por tela
- Início: entrada discreta do primeiro conteúdo, sem animar toda lista a cada recomposição; toque de capa responde imediatamente e transição compartilhada à tela de detalhes. Preservar scroll ao voltar.
- Buscar: expansão do input, foco/IME coordenados com insets, troca recentes/resultados com fade curto, sem reanimar cada tecla; debounce da consulta.
- Biblioteca: indicador de filtros e mudanças lista/grade com chaves estáveis; manter posição e seleção.
- Álbum/playlist: arte e cabeçalho colapsam progressivamente com nested scroll; título emerge sem salto; ações com feedback, cor contextual animada.
- Artista: hero e conteúdo movem coordenadamente; seguir/salvar com morph e haptic leve.
- Navegação: indicador selecionado interpola tamanho/posição/forma; troca de aba curta; preservar back stacks; predictive back quando suportado.
- Mini player → player: mesma fonte de estado e elemento visual compartilhado; arrastar acompanha dedo, spring até âncora ao soltar, suporte a cancelamento, retorno reversível, sem duplicar capa. Tap e ação de acessibilidade equivalentes.
- Player: troca de faixa com crossfade da arte e paleta sincronizadas; play/pause morph do botão; slider onda durante play, estático na pausa; seek interativo e sem falso espectro de áudio. Não animar progresso por recomposição do app inteiro.
- Letras: scroll até verso ativo suave; manual suspende auto-scroll até retomar; reduzir movimento usa salto direto.
- Fila: bottom sheet/rota conforme referência; drag com elevação tonal, reordenação animada e haptic ao cruzar posição; alternativa acessível.
- Menus e configurações: expansão contextual, sheets com gesto e dismiss, toggles com feedback consistente; loading/error/empty transições discretas.
## Haptics e desempenho
Use feedback nativo contextual em confirmação, seleção e drag; não vibrar a cada frame/scroll. Compose Animation, SharedTransitionLayout quando compatível, Animatable, spring, AnchoredDraggable ou APIs estáveis equivalentes. Verificar versões e opt-ins. Animar transformações em draw/graphicsLayer quando possível; Lazy layouts, chaves estáveis, cache paletas/imagens, derivedStateOf quando útil. Alvo 60/90/120Hz conforme hardware, não promessa. Medir jank, frame timing e startup com ferramentas disponíveis; 120Hz tem orçamento ~8.3ms. Testar gestos rápidos, reversão, rotação, pause/resume, animações desligadas. Não usar delay arbitrário como lógica de navegação.

## Transformações V3

A transformação do player compartilha um único progresso e uma única capa. O deslocamento do dedo muda o progresso diretamente. O container cresce a partir dos limites medidos da miniatura. A tela anterior permanece disponível sob a camada e reaparece no recolhimento. Fila e Letras preservam a entrada de origem. Cancelar um ponteiro volta à âncora que iniciou o gesto.

A Biblioteca usa chaves da coleção para animar as capas entre lista e grade. O hero do artista recebe uma toolbar sobreposta com proteção que acompanha o recolhimento. [Evidências V3](../validation/ui-review-v3/REPORT.md)

## V8 · capa e controle compartilhados

O gesto conserva um único progresso entre 0 e 1. A capa interpola posição, dimensões e raio entre Proposta A e player expandido. A face principal segue os limites medidos de Orbital até Sculpted e interpola o raio de destino, sem incluir os outros controles no elemento compartilhado. O aviso de reprodução simulada entra no trecho final, após a passagem dos metadados.

O slider mantém a fase de desenho no Canvas e reaproveita as amostras trigonométricas quando a geometria permanece estável. O relógio de reprodução e as sondas continuam separados do estado da raiz. As sondas somente ativam desvios no ensaio.


## V8 consolidada e continuidade das superfícies

O progresso único da expansão regula a opacidade da navegação e a área de proteção inferior. A navegação fica interativa no repouso da exploração. A continuidade superior lê a rolagem na fase de desenho, e o espaço reservado ao fim do conteúdo permanece estável durante o arrasto.

### Passagem dos títulos em detalhes

A distância medida entre o título editorial e a linha dos controles governa posição, tamanho tipográfico e proteção tonal. O título permanece nítido e opaco durante a transformação. O SurfaceContinuity desenha o conteúdo, o desfoque localizado e a proteção em sequência, sob os controles. A rolagem pode parar ou reverter em qualquer ponto da trajetória.

## Busca e Podcasts

- Buscar e Podcasts compartilham a expansão horizontal do campo em foco. A expansão é reversível, usa a mola de MotionSystem e acompanha o foco sem controlar o teclado.
- O carregamento inicial de Programas em destaque ocupa a mesma faixa horizontal, largura de capa e altura de texto dos cartões carregados. Os placeholders usam o shimmer global, que fica estático com movimento reduzido.
- A Action Bar Pill conserva o espaço do botão principal ao alternar entre reproduzir, retomar e pausar. O fade afeta o conteúdo visual, enquanto o rótulo acessível segue o estado atual.

## Movimento reduzido no player

Com as animações do sistema desativadas, o título longo fica estático com reticências, a capa mantém a escala ao reproduzir ou pausar e o arrasto continua a responder ao toque. O gesto direto desloca a capa sem os efeitos decorativos de escala, rotação ou transparência.
