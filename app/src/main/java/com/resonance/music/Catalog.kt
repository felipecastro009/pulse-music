package com.resonance.music

import java.text.Normalizer
import java.util.Locale

data class Record(val id: String, val name: String, val artist: String, val genre: String, val art: Int)
data class Track(
    val id: String, val title: String, val record: Record, val seconds: Int,
    val artists: List<String> = listOf(record.artist),
    val artwork: Int? = record.art,
    val available: Boolean = true
) {
    val artistLabel get() = artists.joinToString(", ").ifBlank { "Artista desconhecido" }
    val durationLabel get() = if (seconds > 0) formatTime(seconds) else "—"
}

data class TrackEntry(val id: String, val track: Track)

data class CatalogPage<T>(val items: List<T>, val nextOffset: Int?)

data class CatalogSearch(val tracks: List<Track>, val collections: List<Record>, val artists: List<Record>)

interface CatalogRepository {
    val records: List<Record>
    val tracks: List<Track>
    fun entriesFor(record: Record): List<TrackEntry>
    fun tracksFor(record: Record): List<Track>
    fun search(query: String): List<Track>
    fun matches(query: String, metadata: String): Boolean

    fun results(query: String): CatalogSearch = CatalogSearch(
        search(query),
        records.filter { matches(query, it.name) },
        records.filter { matches(query, it.artist) }
    )

    fun suggestions(query: String, recent: List<String>, limit: Int): List<String> {
        if (query.isBlank()) return emptyList()
        return sequence {
            yieldAll(recent)
            yieldAll(tracks.map { it.title })
            for (record in records) {
                yield(record.name)
                yield(record.artist)
            }
        }.filter { matches(query, it) && !matches(it, query) }.distinct().take(limit).toList()
    }

    fun searchPage(query: String, offset: Int, limit: Int): CatalogPage<Track> {
        require(offset >= 0 && limit > 0)
        val matching = search(query)
        val start = offset.coerceAtMost(matching.size)
        val end = start + limit.coerceAtMost(matching.size - start)
        return CatalogPage(matching.subList(start, end), end.takeIf { it < matching.size })
    }
}

// Deterministic offline provider used by the prototype and its fixtures.
object Catalog : CatalogRepository {
    override val records = listOf(
        Record("horizonte", "Horizonte Submerso", "Céu & Bogarins", "Indie MPB", R.drawable.jade),
        Record("mostarda", "Mostarda & Vinil", "Rádio Resonance", "MPB", R.drawable.mustard),
        Record("acustico", "Acústico & Brisa", "Lucas Veloso", "Folk", R.drawable.amber),
        Record("neon", "Maré de Neon", "Silva Norte", "Eletrônica", R.drawable.neon)
    )
    private val playlistArtists = listOf(
        listOf("Lina Moura"), listOf("Grupo Girassol"), listOf("Tom Valença", "Lina Moura"),
        listOf("Céu & Bogarins"), listOf("Bento Luz"), emptyList()
    )
    private val playlistArtwork = listOf(
        R.drawable.destaque_noite, R.drawable.amber, R.drawable.destaque_foco,
        R.drawable.jade, R.drawable.neon, null
    )
    private val artistArtwork = listOf(R.drawable.amber, R.drawable.destaque_foco, R.drawable.neon, R.drawable.jade)
    override val tracks = listOf(
        listOf("Maré de Esmeralda", "Brisa de Petróleo", "Farol do Atlântico", "Espelho D’Água", "Sinal de Neblina", "Corais Noturnos"),
        listOf("Sol de Outono", "Café com Vinil", "Brisa da Guanabara (Sessão Acústica ao Entardecer, Edição Estendida)", "Horas Douradas", "Samba em Dó Menor", "Maré Mansa"),
        listOf("Vento Sul", "Acústico na Estrada", "Rádio Baixo", "Janela Aberta"),
        listOf("Cidade à Meia-Noite", "Frequência Urbana", "Luzes de Mercúrio", "Depois da Chuva")
    ).flatMapIndexed { group, titles ->
        titles.mapIndexed { index, title ->
            val record = records[group]
            val track = Track("${record.id}-$index", title, record, 202 + (index * 37 + group * 11) % 88)
            when (record.id) {
                "mostarda" -> track.copy(
                    artists = playlistArtists[index],
                    artwork = playlistArtwork[index],
                    seconds = if (index == 5) 0 else track.seconds,
                    available = index != 5
                )
                "acustico" -> track.copy(artwork = artistArtwork[index])
                else -> track
            }
        }
    }

    private val playlistEntries = tracks.filter { it.record.id == "mostarda" }
        .mapIndexed { index, track -> TrackEntry("mostarda:${index + 1}", track) }

    override fun entriesFor(record: Record) = if (record.id == "mostarda") playlistEntries
        else tracksFor(record).map { TrackEntry(it.id, it) }

    override fun tracksFor(record: Record) = tracks.filter { it.record == record }
    override fun search(query: String): List<Track> = tracks.filter { track ->
        matches(query, "${track.title} ${track.artistLabel} ${track.record.name} ${track.record.artist} ${track.record.genre}")
    }

    override fun matches(query: String, metadata: String): Boolean {
        val terms = normalized(query).split(Regex("\\s+")).filter(String::isNotEmpty)
        val text = normalized(metadata)
        return terms.all { it in text }
    }

    private fun normalized(value: String) =
        Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
}
