# V19 · Dados reais e Letras

A DEC-RAES-022 permite iniciar o trabalho em worktree própria enquanto a V18 conclui os pareceres. Começar do último commit integrado da V18 e incorporar as correções finais antes da integração. Registrar commit, SHA-256 e evidência do APK da V19.

## Ordem de implementação

1. **Início:** ligar as seções e capas aos contratos do provedor. Verificar estados de carregamento, erro, offline e capa indisponível.
2. **Álbum, Artista e Playlist:** ligar navegação e detalhes a identificadores do provedor. Conferir paginação e retorno à origem.
3. **Biblioteca local:** persistir favoritos, histórico e playlists em Room. Verificar migração de favoritos, funcionamento offline e persistência após relançamento. Coordenar a separação do estado do MusicModel prevista na DEC-RAES-021.
4. **Fila e Tocando agora:** ligar controles e metadados à sessão de reprodução. Verificar avanço, reordenação e estado vazio.
5. **Fixtures:** manter dados simulados nos testes e verificar a resiliência da interface no OPPO com fonte em 1,5×. Conferir também as divergências de Início e Player registradas na DEC-RAES-021 contra os PNGs do Stitch.

## Letras

- Projetar um provedor separado do catálogo e da reprodução. Conferir título, artista e duração antes de associar uma letra à gravação.
- Validar sincronização por linha, busca na linha do tempo e os estados de texto simples e indisponível com letras originais ou licenciadas de teste.
- Avaliar o LRCLIB para consulta sob demanda. Confirmar permissão de exibição e condições de uso antes de ligar o catálogo real. A documentação da API descreve formato e acesso. [LRCLIB](https://lrclib.net/docs)

Consultar [DEC-RAES-020 a 022](../DECISIONS.md) para escopo, critérios visuais e integração.

## Primeira fatia · Lançamentos do Início

A primeira fatia usa os metadados CC0 do MusicBrainz já aprovados. Quando esse provedor está ativado, a prateleira distingue carregamento, ausência de resultados e falha com nova tentativa. Cada cartão abre o detalhe pelo identificador remoto. Capas ausentes usam a superfície tonal, conforme a DEC-RAES-020. Capas externas ficam condicionadas às fontes aprovadas e à associação por identidade. As demais seções do Início ainda usam o catálogo anterior.

## Entrega ao Felipe no OPPO

Ao fechar a V19, gerar e instalar um APK de debug de uso com `RESONANCE_YTM_PILOT=1` e `RESONANCE_REAL_PLAYBACK=1`. Incluir as funcionalidades da V19 que passaram no aceite. Fixar o commit e o SHA-256 desse APK. Instalar por atualização (`adb install -r`) e verificar a abertura e os fluxos antes de entregar o aparelho.

- Conferir busca no YouTube Music, resultados com capas oficiais e fallback tonal quando uma capa está indisponível.
- Reproduzir uma faixa no aparelho e conferir pausa, retomada, avanço e fila. Registrar separadamente o resultado anônimo e o resultado após o login.
- Confirmar que a opção de login aparece no build de debug. Felipe faz o login Google manualmente na WebView e testa busca, capas e áudio com a própria sessão. A validação automatizada usa apenas dados e sessões de teste.

## Validação dos provedores

O MusicBrainz fornece metadados de lançamentos, artistas e faixas. A busca no YouTube Music fornece faixas e capas oficiais atrás da flag do piloto. Para tocar uma faixa a partir de um lançamento do MusicBrainz, a V19 exige correspondência de título, crédito de artista e duração e recusa resultados ambíguos. A biblioteca persiste playlists locais em Room. O filtro Playlists de Buscar usa o contrato de playlists remotas do provedor de debug e carrega o detalhe por identificador, com paginação. A sessão real inicia com a fila vazia. O histórico aparece após a reprodução avançar.

A biblioteca usa Room com migração dos identificadores de favoritos do armazenamento anterior. Favoritos reais guardam metadados locais para consulta offline. Playlists locais podem ser criadas a partir do menu de uma faixa e preservam a ordem de inclusão. O piloto usa os resultados reais em Início, Buscar e Fila. As rotas de fixture e o APK de regressão continuam usando o catálogo determinístico.

A tela de Letras lê versos com marcação em milissegundos na validação com material original. No piloto, faixas reais exibem a indisponibilidade de Letras até a aprovação da fonte de conteúdo.

## Critérios de regressão registrados no OPPO

A [DEC-RAES-023](../DECISIONS.md) consolida os ajustes solicitados por Felipe. Conferir vidro do mini player e da barra sobre conteúdo em rolagem, nitidez da capa ampliada, filtro Artistas e abertura do perfil, ausência do rótulo de fonte nos resultados normais, e detalhe de lançamento com a hierarquia de Álbum e Playlist. Confirmar a disponibilidade do login no APK de uso, com busca, capas e áudio real habilitados.
