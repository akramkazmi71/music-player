package com.sonicflow.music.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand

object SleepTimerCommand {
    const val ACTION = "com.sonicflow.music.action.SET_SLEEP_TIMER"
    const val DURATION_MS = "duration_ms"
    val command = SessionCommand(ACTION, Bundle.EMPTY)
}
