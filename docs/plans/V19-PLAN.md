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
