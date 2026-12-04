package com.sonicflow.music.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class SleepTimerCommandTest {
    @Test
    fun sleepTimerAcceptsValidDurationsAndRejectsInvalidDurations() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val controller = MediaController.Builder(context, token).buildAsync().get(10, TimeUnit.SECONDS)

        try {
            val startResult = sendCommand(controller, 60_000L)
            assertEquals(SessionResult.RESULT_SUCCESS, startResult.resultCode)

            val cancelResult = sendCommand(controller, 0L)
            assertEquals(SessionResult.RESULT_SUCCESS, cancelResult.resultCode)

            val invalidResult = sendCommand(controller, -1L)
            assertEquals(SessionResult.RESULT_ERROR_BAD_VALUE, invalidResult.resultCode)
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync { controller.release() }
        }
    }

    private fun sendCommand(controller: MediaController, durationMs: Long): SessionResult {
        lateinit var result: java.util.concurrent.Future<SessionResult>
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            result = controller.sendCustomCommand(
                SleepTimerCommand.command,
                Bundle().apply { putLong(SleepTimerCommand.DURATION_MS, durationMs) },
            )
        }
        return result.get(10, TimeUnit.SECONDS)
    }
}
