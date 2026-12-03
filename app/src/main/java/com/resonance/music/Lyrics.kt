package com.resonance.music

internal data class LyricLine(val atMs: Long, val text: String)

internal sealed interface Lyrics {
    data class Synced(val lines: List<LyricLine>) : Lyrics
    data class Plain(val lines: List<String>) : Lyrics
    data object Unavailable : Lyrics
}

internal fun interface LyricsRepository {
    fun forTrack(track: Track): Lyrics
}

private val originalVerses = listOf(
    "Quando a cidade apaga", "Resta uma luz no cais", "O vento atravessa a janela",
    "E muda o rumo dos sinais", "Há um caminho sob a água", "Que a maré deixou escrever",
    "Se a noite demora na areia", "Deixo o silêncio responder", "O céu se dobra no espelho",
    "A madrugada chega devagar", "Guardo um pedaço do horizonte", "Até a luz voltar"
)

internal val originalLyrics = LyricsRepository { track ->
    val durationMs = (track.seconds.takeIf { it > 0 } ?: 180) * 1000L
    Lyrics.Synced(originalVerses.mapIndexed { index, verse ->
        LyricLine(index * durationMs / originalVerses.size, verse)
    })
}

internal fun activeLyricLine(lines: List<LyricLine>, positionMs: Long) =
    lines.indexOfLast { it.atMs <= positionMs }.coerceAtLeast(0)
