# Componentes
MusicActionGroup: definição única usada por álbum/playlist/artista. Referência definitiva é álbum da última exportação. Container externo tonal contínuo, 56dp de altura, raio 28dp. Ação Reproduzir com ícone 24dp e label 14–15sp sem quebra, idealmente 50–55% da largura quando couber. Ações secundárias só ícones 22–24dp, sem fundos circulares independentes, targets 48dp. Em telas estreitas reduzir quantidade de ações visíveis e mover excedentes para menu; nunca comprimir targets ou texto. Mesma geometria, padding e estados em todos contextos, apenas cores e ações variam.
ContentTopBar: 64dp + inset do sistema, margem 16dp, círculo visual 44dp, alvo 48dp, ícone voltar 24dp, ações 8dp de distância quando couber. Mesmo estilo para álbum/playlist/artista; back funcional.
TrackListItem: altura mínima 64dp, padding horizontal 16dp, título 15–16sp, subtítulo 13sp, thumbnail 44dp raio 10dp ou número 28dp em álbum; menu visual 40dp com alvo 48dp. Crescer para font scale elevado. Faixa ativa: texto primário, equalizador e tint 8%; pausa congela equalizador. Fila com handle acessível e alternativa de mover acima/abaixo. Sem cards individuais.
FloatingNavigation: 4 células (Início, Podcasts, Buscar e Biblioteca), ícone acima do texto, indicador com morphing; altura padrão 56dp, largura padrão de 288dp com expansão para textos longos até o espaço disponível, margens laterais de 16dp e espaço de 12dp acima do inset. MiniPlayer: altura mínima 60dp, raio 20dp, alinhamento central e mesmas margens laterais da navegação. Capa 42dp, botão de reprodução visual de 38dp com alvo de 48dp e progresso integrado. PlayerControls: grupo conectado anterior/play-pause/próximo, botão central maior, cantos internos menores, área tátil 48dp. ExpressiveProgress: onda visual decorativa durante play, reta/estática na pausa, slider acessível, seek contínuo.
Estados comuns: enabled, pressed, focused, selected, disabled, loading, error, empty; ripple/tint e semântica. Use previews e testes com temas jade, mostarda, âmbar, neutro, arte ausente e fonte grande.

## V5 · variantes de faixas

A base das linhas em `MusicTracks.kt` concentra tipografia Outfit, alvo mínimo das ações, divisórias discretas, estados semânticos e superfície tonal. Cada contexto possui composição própria.

| Variante | Anatomia |
| --- | --- |
| AlbumTrackItem | Número com dois dígitos ou equalizador, título, artistas e duração na linha secundária, download simulado, coração e menu. Sem miniatura individual. |
| PlaylistTrackItem | Posição original ou equalizador, capa da faixa ou placeholder, título e artistas, download simulado quando marcado, duração em coluna e menu. Favorito disponível pelo menu. |
| ArtistPopularTrackItem | Posição ou equalizador, capa individual, título, metadados, coração e menu. Ver tudo abre uma lista dedicada. |
| QueueTrackItem | Arte e metadados comuns, área de reordenação e remoção por ocorrência. O cartão Tocando agora mantém o slider e o controle de reprodução. |

Em modo de seleção, tocar uma faixa disponível alterna o estado da caixa. Reproduzir monta uma fila com as escolhas na ordem da lista. Cancelar, Voltar e trocar o filtro encerram a seleção. O equalizador congela na pausa e respeita a redução de movimento existente.

## V6 · superfícies flutuantes e fila

`FloatingTokens` concentra as superfícies neutras, o contorno, as dimensões e o realce contextual. A navegação usa o contexto do destino e pode ser renderizada sobre superfície clara ou escura. Os três destinos reais continuam sobre a superfície escura do aplicativo. Mini player e player usam a paleta do lançamento da faixa atual e compartilham a mesma arte individual durante o gesto.

Na fila, o seletor usa uma cápsula com indicador móvel. O cartão Tocando agora conserva a base neutra com gradiente contextual, duração no cabeçalho, metadados de artista e lançamento e uma variante do slider sem rótulos inferiores. A onda permanece estática durante a pausa. Aleatório e Repetir dividem a cápsula inferior. A lista continua com QueueTrackItem e identidade de ocorrência estável.

Limpar fila exige confirmação e retira apenas as próximas faixas. A reprodução atual, o histórico e os identificadores já existentes são preservados.

## V7 · listas e navegação flutuante

Busca, Biblioteca, Músicas curtidas e Downloads usam `SearchTrackItem`. A linha mantém a capa, separa a duração e reserva um lugar próprio para o equalizador e para o indicador de download. Álbum, playlist, artista, fila, histórico e recomendações mantêm as variantes que atendem a seus contextos.

Os três destinos flutuantes usam ícone acima do rótulo. A cápsula externa conserva o tom neutro da interface. O indicador arredondado e o texto ativo usam um tom de destaque da mesma paleta musical do mini player. Antes da primeira reprodução, o indicador usa o tema neutro. A cor musical acompanha a faixa pausada depois da primeira reprodução.

## V8 · Orbital e Sculpted

Orbital mantém dois alvos adjacentes de 48 dp e um disco visual de 40 dp. O disco preserva a forma circular em Play e Pause. A Proposta A usa capa quadrada de 48 dp com raio de 12 dp, margem de 10 dp e distância de 12 dp até os metadados. Uma região de progresso vem após 6 dp de separação. O favorito permanece no player expandido.

Sculpted usa três superfícies independentes. A largura se adapta à área disponível. A altura nominal do botão central é 71% da largura e a dos laterais é 57%, com alvos de pelo menos 48 dp. O centro muda o raio entre reprodução e pausa. Letras reutiliza Sculpted. A fila mantém o comando circular.

A navegação usa grafite sem mídia. Sua pigmentação durante reprodução considera luminosidade e dispersão cromática. A pausa preserva a mídia e sua paleta. O término natural sem repetição encerra a mídia e remove o mini player. Limpar a fila mantém a faixa atual.


## V8 consolidada e continuidade das superfícies

O AppScaffold calcula FloatingVisibility a partir da hierarquia de destinos, faixa carregada, teclado e progresso de expansão. SurfaceContinuity centraliza os tons, a translucidez de fundo e os limites do desfoque. Os controles e rótulos continuam opacos. A fila e as letras usam proteção tonal local.

### AdaptiveCollapsingHeader

Álbum, playlist e artista compartilham o cabeçalho adaptativo. Um único título visível e acessível percorre os limites medidos entre o hero e a posição ao lado do botão voltar. O texto usa os estilos Outfit do hero e do cabeçalho. Na posição fixa, ocupa uma linha e usa reticências se necessário. O botão permanece fixo e o conteúdo continua rolando sob a proteção tonal.
