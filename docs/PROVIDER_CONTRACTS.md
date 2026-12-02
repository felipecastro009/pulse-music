# V9 · domínio, catálogo e reprodução

O app permanece em um módulo Gradle. MusicModel é o ponto de composição e mantém a biblioteca. As telas usam CatalogRepository. A reprodução usa PlaybackController e SimulatedPlaybackEngine. O motor recebe o escopo, catálogo, relógio e política de publicação. A implementação simulada é explícita no bootstrap.

Track possui identidade musical própria. TrackEntry e os IDs do Playback distinguem ocorrências, inclusive repetidas. Track admite múltiplos artistas, capa ausente, duração desconhecida e indisponibilidade. Record ainda representa a coleção e carrega referência Android de arte. CatalogSearch agrega resultados; CatalogPage pagina por offset. Busca e sugestões retornam dados determinísticos. Os filtros e o debounce continuam na apresentação, com cancelamento ao trocar a entrada.

PlaybackPhase substitui booleanos independentes. Idle e Ended ocultam o mini player. Paused mantém a faixa carregada. Preparing, Buffering e Failed estão definidos e ainda não são emitidos pelo simulador. A fila interna pressupõe um catálogo inicial com faixas disponíveis. Estado e progresso são fluxos distintos. O clock usa tempo monotônico, e o simulador continua limitado ao primeiro plano.

Adotar consultas suspensas, cursor opaco, cancelamento ponta a ponta e estados tipados de parcial e falha quando houver I/O real. Os fixtures atuais exercitam a apresentação de estados. A paginação implementada no contrato local ainda não alimenta a Home. Separar Album, Artist e Playlist de Record e remover IDs de recursos Android do domínio quando o adapter precisar de tais metadados. Disponibilidade regional e referências de provedores dependem de evidência desse adapter.

Avaliar Media3 ExoPlayer e MediaSessionService com áudio autorizado. Mapear estado da sessão para o controller e resolver mídia fora da UI, em uma fronteira própria depois de aprovada uma origem legítima. Testar com arquivos próprios, IDs de ocorrência, foco de áudio, retomada e encerramento. [Media3 · serviço de reprodução](https://developer.android.com/media/media3/session/background-playback)
