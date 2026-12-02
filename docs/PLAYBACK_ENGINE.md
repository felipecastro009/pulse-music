# Motor de reprodução real com Media3 (V16-09)

Decisões da V16-09, registradas a partir de [DECISIONS](DECISIONS.md).

- `androidx.media3` exoplayer e session 1.11.1, fixados em `gradle/libs.versions.toml` (DEC-RAES-015, item 4).
- `TransportPlaybackEngine` implementa `PlaybackController` reaproveitando a fila do `SimulatedPlaybackEngine` (shuffle, repeat, fila, histórico) e troca só o relógio: posição e fim de faixa vêm de um `AudioTransport`. `Media3Transport` é o transporte real (ExoPlayer com foco de áudio e `MediaSession`); os testes JVM usam um transporte falso (`TransportPlaybackEngineTest`) e o teste instrumentado `Media3TransportTest` toca um WAV de silêncio gerado pelo próprio teste.
- Flag `BuildConfig.REAL_PLAYBACK`: sempre `false` em release; em debug só liga com `RESONANCE_REAL_PLAYBACK=1` no build. O motor simulado continua padrão.
- Sem rede nem fonte externa: com a flag ligada, cada faixa toca `filesDir/audio/<track id>` se o arquivo existir; sem arquivo a fase vira `Failed` e nada toca.
- O motor decide entre recarregar e só rebobinar pela URI carregada, não pelo `entryId`, porque ids posicionais (`play:0`, `mostarda:N`) se repetem entre filas diferentes. Mesma URI rebobina (repeat One/All); URI diferente recarrega.
- Composição inalterada. Limitação conhecida: o rótulo "Reprodução simulada" do player continua visível com o motor real; não há serviço em primeiro plano, então o áudio não continua com o app em segundo plano além do ciclo de vida do `MusicModel`.
