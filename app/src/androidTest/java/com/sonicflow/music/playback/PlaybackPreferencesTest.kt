package com.sonicflow.music.playback

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PlaybackPreferencesTest {
    @Test
    fun playbackSpeedAndPitchArePersistedTogether() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "playback-preferences-${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { file })
        val preferences = PlaybackPreferences(dataStore)
        val settings = PlaybackParameterSettings(speed = 1.5f, pitch = 0.75f)

        try {
            assertEquals(PlaybackParameterSettings(), preferences.playbackParameters.first())
            preferences.setPlaybackParameters(settings)
            assertEquals(settings, preferences.playbackParameters.first())
        } finally {
            file.delete()
        }
    }
}
