package com.sonicflow.music.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand

object ChannelBalanceCommand {
    const val ACTION = "com.sonicflow.music.SET_CHANNEL_BALANCE"
    const val BALANCE = "channel_balance"
    val command = SessionCommand(ACTION, Bundle.EMPTY)
}
