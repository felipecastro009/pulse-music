package com.resonance.music

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "favorites")
internal data class LibraryFavorite(@PrimaryKey val id: String, val snapshot: String? = null)

@Entity(tableName = "listening_history")
internal data class LibraryHistory(@PrimaryKey val id: String, val snapshot: String, val playedAt: Long)

@Entity(tableName = "playlists")
internal data class LocalPlaylist(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Entity(
    tableName = "playlist_entries",
    foreignKeys = [ForeignKey(entity = LocalPlaylist::class, parentColumns = ["id"],
        childColumns = ["playlistId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("playlistId")]
)
internal data class LocalPlaylistEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val snapshot: String
)

@Dao
internal abstract class LibraryDao {
    @Query("SELECT * FROM favorites ORDER BY id")
    abstract fun favorites(): Flow<List<LibraryFavorite>>

    @Query("DELETE FROM favorites WHERE id = :id")
    abstract suspend fun removeFavorite(id: String): Int

    @Insert
    abstract suspend fun insertFavorite(favorite: LibraryFavorite)

    @Transaction
    open suspend fun toggleFavorite(favorite: LibraryFavorite) {
        if (removeFavorite(favorite.id) == 0) insertFavorite(favorite)
    }

    @Upsert
    abstract suspend fun recordPlayback(entry: LibraryHistory)

    @Query("SELECT * FROM listening_history ORDER BY playedAt DESC, id LIMIT 50")
    abstract fun history(): Flow<List<LibraryHistory>>

    @Query("SELECT * FROM playlists ORDER BY id DESC")
    abstract fun playlists(): Flow<List<LocalPlaylist>>

    @Query("SELECT * FROM playlist_entries WHERE playlistId = :playlistId ORDER BY id")
    abstract fun entries(playlistId: Long): Flow<List<LocalPlaylistEntry>>

    @Insert
    abstract suspend fun insertPlaylist(playlist: LocalPlaylist): Long

    @Insert
    abstract suspend fun addEntry(entry: LocalPlaylistEntry)

    @Query("DELETE FROM playlist_entries WHERE id = :entryId AND playlistId = :playlistId")
    abstract suspend fun removeEntry(playlistId: Long, entryId: Long)

    @Query("DELETE FROM playlist_entries WHERE playlistId = :playlistId")
    abstract suspend fun clearEntries(playlistId: Long)

    /** Persists a new order: the entries are re-inserted so the `ORDER BY id` of [entries] follows [ordered]. */
    @Transaction
    open suspend fun reorderEntries(playlistId: Long, ordered: List<LocalPlaylistEntry>) {
        clearEntries(playlistId)
        ordered.forEach { addEntry(it.copy(id = 0, playlistId = playlistId)) }
    }

    @Transaction
    open suspend fun createPlaylistWithTrack(name: String, snapshot: String) {
        val id = insertPlaylist(LocalPlaylist(name = name))
        addEntry(LocalPlaylistEntry(playlistId = id, snapshot = snapshot))
    }
}

@Database(
    entities = [LibraryFavorite::class, LibraryHistory::class, LocalPlaylist::class, LocalPlaylistEntry::class],
    version = 1, exportSchema = false
)
internal abstract class LocalLibrary : RoomDatabase() {
    abstract fun dao(): LibraryDao

    companion object {
        private var instance: LocalLibrary? = null

        @Synchronized fun get(context: Context, legacyFavorites: Set<String>): LocalLibrary =
            instance ?: Room.databaseBuilder(context.applicationContext, LocalLibrary::class.java, "resonance-library.db")
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        for (id in legacyFavorites) db.execSQL("INSERT INTO favorites (id) VALUES (?)", arrayOf(id))
                    }
                }).build().also { instance = it }
    }
}

internal fun Track.librarySnapshot(): String = JSONObject()
    .put("id", id).put("title", title).put("seconds", seconds).put("artists", JSONArray(artists))
    .put("recordId", record.id).put("recordName", record.name).put("recordArtist", record.artist)
    .put("genre", record.genre).put("recordArt", record.art.name).put("artworkUrl", record.artworkUrl)
    .put("artwork", artwork?.name).put("available", available).toString()

internal fun libraryTrack(snapshot: String): Track = JSONObject(snapshot).run {
    val artists = getJSONArray("artists")
    val record = Record(getString("recordId"), getString("recordName"), getString("recordArtist"),
        getString("genre"), ArtKey.valueOf(getString("recordArt")), optString("artworkUrl").ifEmpty { null })
    Track(getString("id"), getString("title"), record, getInt("seconds"),
        List(artists.length()) { artists.getString(it) }, optString("artwork").ifEmpty { null }?.let(ArtKey::valueOf),
        getBoolean("available"))
}
