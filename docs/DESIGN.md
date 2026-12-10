# Design consolidado
Material 3 Expressive, nativo, editorial, imersivo; Brink é referência de linguagem, não de controles de podcast. Início, Podcasts, Buscar e Biblioteca são os destinos primários. Navegação em pílula flutuante centralizada, independente das bordas, acima do inset de gesto; mini player alinhado e visualmente integrado, não fundido em uma barra fixa. Profundidade tonal e refração cromática discreta opcional, sem Liquid Glass, blur exagerado ou estética iOS.
Tema global escuro: surface #111318, onSurface #E2E2E9, primary #A8C7FA, onPrimary #083063; demais papéis no DESIGN.md resonance_expressive_m3. Tema contextual extraído da arte (álbum, playlist, artista, player e letras), com paletas claras ou escuras, cores dominantes nas superfícies e contraste verificado. Exemplos e não cores fixas: álbum jade #32E3A0, playlist dourado #F5BA31, artista âmbar #FFB77C. Cache por identidade da arte; fallback global; não bloquear UI. Mini player mantém tema da faixa, navegação mantém tema global em destinos principais. Respeite insets, fontes escaláveis, modo escuro, contraste mínimo 4.5:1 para texto comum e 3:1 para elementos pertinentes. A margem base é 16dp, com grid de 4dp; ajuste conforme PNG, sem sacrificar acessibilidade. Imagens musicais originais/licenciadas, sem screenshot dentro de capa; preservar proporção. Full bleed onde referência exigir; gradiente tonal contínuo, sem cards desnecessários.
## Tipografia

Outfit Variable é a família de toda a interface Compose, incluindo o campo de busca e os controles do Material 3. A versão original do [repositório Google Fonts](https://github.com/google/fonts/tree/main/ofl/outfit) está em `res/font/outfit_variable.ttf`, com o texto da licença SIL Open Font License 1.1 em `assets/licenses/outfit_ofl.txt`. O carregamento é local. O Android usa a fonte padrão quando o recurso não pode ser carregado e recorre às fontes do sistema para glifos ausentes.

`ResonanceTypography.kt` é a fonte dos tokens do Material 3. A família registra o eixo `wght` de 100 a 900 em etapas de 100. A hierarquia segue a composição Stitch.

| Uso | Token Material 3 | Tamanho / linha | Peso |
| --- | --- | --- | --- |
| Títulos expressivos, álbuns, artistas e letras sincronizadas | `headlineLarge` | 32 / 38 sp | 700 |
| Títulos de tela e do player | `headlineSmall` | 22 / 28 sp | 500 |
| Seções | `titleLarge` | 18 / 24 sp | 500 |
| Títulos de faixa e listas | `titleMedium` | 15 / 20 sp | 500 |
| Controle e botões | `labelLarge` | 14 / 20 sp | 500 |
| Marcadores de tempo | `labelMedium` | 12 / 16 sp | 500, números tabulares |
| Navegação | `labelSmall` | 11 / 15 sp | 500 |
| Metadados | `bodySmall` | 13 / 18 sp | 400 |

Tamanhos e alturas de linha usam `sp` para acompanhar a escala do Android. A navegação posiciona ícone e texto na vertical quando a escala chega a 1,3 e permite quebra de linha. A validação em dispositivo deve conferir acentos pt-BR, leitura com TalkBack, truncamento em listas e o alinhamento dos controles com fonte ampliada.

## Telas
Início editorial: recentes, mixes, álbuns, artistas; evitar carrosséis monótonos. Busca: campo expansível, recentes, gêneros, resultados. Biblioteca: filtros e lista/grade, favoritos. Álbum e playlist: cabeçalho, arte integrada, metadata, MusicActionGroup idêntico, lista contínua. Artista: hero e ações compartilhadas, discografia e faixas. Player: capa protagonista, título/artista, anterior/play-pause/próxima conectados, shuffle/repeat, progresso, letras, fila, ações extras; sem controles de podcast. Mini player: capa, metadata, play/pause, próximo quando couber, progresso; gesto vertical. Fila: faixa atual, próximos, drag reorder. Letras: verso ativo, scroll sincronizado, retorno à sincronização depois de scroll manual; conteúdo fictício. Nenhum título técnico tipo 'Reprodução Maximizada'.

## V8 · precedência das referências

As especificações aprovadas de Orbital, Proposta A, Sculpted e navegação tonal governam os componentes flutuantes e os controles principais. Stitch e Brink permanecem como contexto histórico. A ficha em `references/approved/README.md` registra a indisponibilidade dos arquivos originais destas variantes.


## V8 consolidada e continuidade das superfícies

As telas de exploração mantêm a navegação flutuante, inclusive em páginas de detalhe. A origem continua selecionada ao navegar para álbum, playlist ou artista. A Opção F preserva o hero no topo e aplica proteção tonal progressiva durante a rolagem. A extensão inferior acompanha a presença do mini player e da navegação.
