# V9 · domínio, catálogo e reprodução

O app permanece em um módulo Gradle. MusicModel é o ponto de composição e mantém a biblioteca. As telas usam CatalogRepository. A reprodução usa PlaybackController e SimulatedPlaybackEngine. O motor recebe o escopo, catálogo, relógio e política de publicação. A implementação simulada é explícita no bootstrap.

Track possui identidade musical própria. TrackEntry e os IDs do Playback distinguem ocorrências, inclusive repetidas. Track admite múltiplos artistas, capa ausente, duração desconhecida e indisponibilidade. Record ainda representa a coleção e carrega referência Android de arte. CatalogSearch agrega resultados; CatalogPage pagina por offset. Busca e sugestões retornam dados determinísticos. Os filtros e o debounce continuam na apresentação, com cancelamento ao trocar a entrada.

PlaybackPhase substitui booleanos independentes. Idle e Ended ocultam o mini player. Paused mantém a faixa carregada. Preparing, Buffering e Failed estão definidos e ainda não são emitidos pelo simulador. A fila interna pressupõe um catálogo inicial com faixas disponíveis. A fila inicial começa na primeira faixa do último lançamento, sem índice fixo, e desligar o aleatório restaura a ordem original das entradas, não a ordem do catálogo. `next()` depois de Ended volta a tocar. Estado e progresso são fluxos distintos. O clock usa tempo monotônico, e o simulador continua limitado ao primeiro plano.

## V13 · contrato suspenso (V13-02)

CatalogRepository expõe três consultas suspensas, sem rede, sem User-Agent e sem credenciais:

| Consulta | Retorno |
|---|---|
| `searchTracks(query, cursor, limit)` | `CatalogResult<Track>` |
| `artistReleases(artist, cursor, limit)` | `CatalogResult<Record>` |
| `releaseEntries(releaseId, cursor, limit)` | `CatalogResult<TrackEntry>` |

- `CatalogCursor` é opaco: o chamador só devolve o valor recebido em `Success.next`. Na fonte simulada, o token é o deslocamento; um adapter real pode usar o token do provedor sem mudar a assinatura.
- `CatalogResult` distingue `Success(items, next)`, `Empty`, `Offline` e `Failure(reason)`. A fonte simulada emite apenas `Success`, `Empty` e `Failure` (cursor inválido). `Offline` fica reservado ao primeiro adapter com I/O.
- Cancelamento cooperativo: cada consulta passa por `yield()` antes e depois de carregar a lista, e a `CancellationException` nunca vira `Failure`.
- A implementação padrão fica na própria interface e usa `records`, `tracks` e `entriesFor`. Assim, `Catalog` (fonte simulada) é a implementação padrão.
- `searchPage`/`CatalogPage` (offset) continuam disponíveis para os testes existentes. As telas ainda usam as consultas síncronas; migrá-las às suspensas é o passo seguinte da V10_PROPOSAL.

Favoritos usam chaves por espaço de ID tipado: `libraryKey(LibraryKind.Track|Release|Artist, id)` gera `track:<id>`, `release:<id>` e `artist:<id>`. `typedLibraryKey` (MusicModel.kt) migra o conjunto legado `saved` (IDs de Record, de Track e `artist-<id>` misturados) na leitura.

Pendente: V9-03-F02. `Record.art` e `Track.artwork` continuam como IDs de drawable, porque o mapeamento para uma referência de arte independente exige mudar Design.kt (decodificação e tons), fora do escopo da V13-02. Também fora do escopo: `WarmCatalogArtwork` (Design.kt) ainda lê `Catalog.records` diretamente.

Adotar estados tipados de parcial e cancelamento ponta a ponta na UI quando houver I/O real. Os fixtures atuais exercitam a apresentação de estados. A paginação implementada no contrato local ainda não alimenta a Home. Separar Album, Artist e Playlist de Record e remover IDs de recursos Android do domínio quando o adapter precisar de tais metadados. Disponibilidade regional e referências de provedores dependem de evidência desse adapter.

Avaliar Media3 ExoPlayer e MediaSessionService com áudio autorizado. Mapear estado da sessão para o controller e resolver mídia fora da UI, em uma fronteira própria depois de aprovada uma origem legítima. Testar com arquivos próprios, IDs de ocorrência, foco de áudio, retomada e encerramento. [Media3 · serviço de reprodução](https://developer.android.com/media/media3/session/background-playback)
