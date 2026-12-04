package com.sonicflow.music.playback

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sonicflow.music.domain.shuffle.RepeatMode
import com.sonicflow.music.domain.shuffle.ShuffleMode
import com.sonicflow.music.domain.shuffle.ShuffleSnapshot
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class SavedPlaybackSession(
    val snapshot: ShuffleSnapshot,
    val positionMs: Long,
    val wasPlaying: Boolean,
)

private val Context.playbackDataStore by preferencesDataStore(name = "playback_session")

class PlaybackSessionStore(private val dataStore: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.playbackDataStore)

    suspend fun save(session: SavedPlaybackSession) {
        dataStore.edit { preferences ->
            preferences[SESSION_KEY] = session.toJson().toString()
        }
    }

    suspend fun clear() {
        dataStore.edit { preferences ->
            preferences.remove(SESSION_KEY)
        }
    }

    suspend fun load(): SavedPlaybackSession? {
        val encoded = dataStore.data.first()[SESSION_KEY] ?: return null
        return try {
            encoded.toSession()
        } catch (error: JSONException) {
            throw IllegalStateException("The saved playback session is corrupted.", error)
        } catch (error: IllegalArgumentException) {
            throw IllegalStateException("The saved playback session is invalid.", error)
        }
    }

    private fun SavedPlaybackSession.toJson(): JSONObject {
        val playedAt = JSONObject()
        snapshot.recentPlayedAt.forEach { (songId, timestamp) ->
            playedAt.put(songId.toString(), timestamp)
        }
        return JSONObject()
            .put("original", snapshot.originalPlaylist.toJsonArray())
            .put("queue", snapshot.playbackQueue.toJsonArray())
            .put("index", snapshot.currentIndex)
            .put("shuffle", snapshot.mode.name)
            .put("repeat", snapshot.repeatMode.name)
            .put("cycle", snapshot.cycleNumber)
            .put("playedAt", playedAt)
            .put("position", positionMs.coerceAtLeast(0))
            .put("wasPlaying", wasPlaying)
    }

    private fun List<Long>.toJsonArray(): JSONArray = JSONArray().also { array ->
        forEach(array::put)
    }

    private fun String.toSession(): SavedPlaybackSession {
        val json = JSONObject(this)
        val original = json.getJSONArray("original").toLongList()
        val queue = json.getJSONArray("queue").toLongList()
        val playedAtJson = json.getJSONObject("playedAt")
        val playedAt = buildMap {
            val keys = playedAtJson.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                put(key.toLong(), playedAtJson.getLong(key))
            }
        }
        return SavedPlaybackSession(
            snapshot = ShuffleSnapshot(
                originalPlaylist = original,
                playbackQueue = queue,
                currentIndex = json.getInt("index"),
                mode = ShuffleMode.valueOf(json.getString("shuffle")),
                repeatMode = RepeatMode.valueOf(json.getString("repeat")),
                cycleNumber = json.getInt("cycle"),
                recentPlayedAt = playedAt,
            ),
            positionMs = json.getLong("position").coerceAtLeast(0),
            wasPlaying = json.getBoolean("wasPlaying"),
        ).also { session ->
            require(session.snapshot.originalPlaylist.distinct().size == original.size)
            require(session.snapshot.playbackQueue.distinct().size == queue.size)
            require(queue.toSet() == original.toSet())
            require(session.snapshot.currentIndex in -1..queue.lastIndex)
        }
    }

    private fun JSONArray.toLongList(): List<Long> = List(length()) { index ->
        getLong(index)
    }

    private companion object {
        val SESSION_KEY = stringPreferencesKey("session")
    }
}
