package com.sonicflow.music.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.PlaybackParameters
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class PlaybackParameterControllerTest {
    @Test
    fun mediaSessionAcceptsIndependentSpeedAndPitchValues() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val controller = MediaController.Builder(context, token).buildAsync().get(10, TimeUnit.SECONDS)

        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                controller.setPlaybackParameters(PlaybackParameters(1.5f, 0.75f))
                assertEquals(1.5f, controller.playbackParameters.speed)
                assertEquals(0.75f, controller.playbackParameters.pitch)
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync { controller.release() }
        }
    }
}
