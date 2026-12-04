package com.sonicflow.music.playback

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sonicflow.music.domain.shuffle.RepeatMode
import com.sonicflow.music.domain.shuffle.ShuffleMode
import com.sonicflow.music.domain.shuffle.ShuffleSnapshot
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PlaybackSessionStoreTest {
    @Test
    fun sessionRoundTripsQueueAndPlaybackStateThenCanBeCleared() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "playback-session-${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { file })
        val store = PlaybackSessionStore(dataStore)
        val session = SavedPlaybackSession(
            snapshot = ShuffleSnapshot(
                originalPlaylist = listOf(12L, 24L, 36L),
                playbackQueue = listOf(24L, 12L, 36L),
                currentIndex = 1,
                mode = ShuffleMode.SMART,
                repeatMode = RepeatMode.ALL,
                cycleNumber = 4,
                recentPlayedAt = mapOf(24L to 1_234L),
            ),
            positionMs = 45_678L,
            wasPlaying = true,
        )

        try {
            store.save(session)
            assertEquals(session, store.load())
            store.clear()
            assertNull(store.load())
        } finally {
            file.delete()
        }
    }
}
