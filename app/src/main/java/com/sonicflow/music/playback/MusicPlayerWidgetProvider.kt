package com.sonicflow.music.playback

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.RemoteViews
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.core.content.ContextCompat
import com.sonicflow.music.MainActivity
import com.sonicflow.music.R
import java.util.concurrent.TimeUnit

class MusicPlayerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { id ->
            renderWidget(context, appWidgetManager, id, "SonicFlow", "Nothing playing", false)
        }
        refreshFromController(context, goAsync())
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TOGGLE,
            ACTION_NEXT -> sendPlaybackCommand(context, intent.action!!)
        }
    }

    private fun sendPlaybackCommand(context: Context, action: String) {
        val pendingResult = goAsync()
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                var controller: MediaController? = null
                try {
                    controller = future.get(10, TimeUnit.SECONDS)
                    when (action) {
                        ACTION_TOGGLE -> if (controller.isPlaying) controller.pause() else controller.play()
                        ACTION_NEXT -> if (controller.isCommandAvailable(androidx.media3.common.Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)) {
                            controller.seekToNextMediaItem()
                        }
                    }
                    refreshWidgets(
                        context,
                        controller.mediaMetadata.title?.toString().orEmpty().ifBlank { "SonicFlow" },
                        controller.mediaMetadata.artist?.toString().orEmpty().ifBlank { "Nothing playing" },
                        controller.isPlaying,
                    )
                } catch (error: Exception) {
                    Log.e(TAG, "The playback widget could not control the player.", error)
                } finally {
                    controller?.release()
                    pendingResult.finish()
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private fun refreshFromController(context: Context, pendingResult: PendingResult) {
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                var controller: MediaController? = null
                try {
                    controller = future.get(10, TimeUnit.SECONDS)
                    refreshWidgets(
                        context,
                        controller.mediaMetadata.title?.toString().orEmpty().ifBlank { "SonicFlow" },
                        controller.mediaMetadata.artist?.toString().orEmpty().ifBlank { "Nothing playing" },
                        controller.isPlaying,
                    )
                } catch (error: Exception) {
                    Log.e(TAG, "The playback widget could not load the current track.", error)
                } finally {
                    controller?.release()
                    pendingResult.finish()
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    companion object {
        const val ACTION_TOGGLE = "com.sonicflow.music.widget.TOGGLE"
        const val ACTION_NEXT = "com.sonicflow.music.widget.NEXT"
        private const val TAG = "MusicPlayerWidget"

        fun publishPlaybackState(context: Context, title: CharSequence?, artist: CharSequence?, isPlaying: Boolean) {
            refreshWidgets(
                context,
                title?.toString().orEmpty().ifBlank { "SonicFlow" },
                artist?.toString().orEmpty().ifBlank { "Nothing playing" },
                isPlaying,
            )
        }

        private fun refreshWidgets(context: Context, title: String, artist: String, isPlaying: Boolean) {
            val manager = AppWidgetManager.getInstance(context)
            val provider = ComponentName(context, MusicPlayerWidgetProvider::class.java)
            manager.getAppWidgetIds(provider).forEach { id ->
                renderWidget(context, manager, id, title, artist, isPlaying)
            }
        }

        private fun renderWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            title: String,
            artist: String,
            isPlaying: Boolean,
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_music_player).apply {
                setTextViewText(R.id.widget_song_title, title)
                setTextViewText(R.id.widget_song_artist, artist)
                setTextViewText(R.id.widget_play_pause, if (isPlaying) "Pause" else "Play")
                setOnClickPendingIntent(
                    R.id.widget_play_pause,
                    broadcastIntent(context, ACTION_TOGGLE, 1),
                )
                setOnClickPendingIntent(
                    R.id.widget_next,
                    broadcastIntent(context, ACTION_NEXT, 2),
                )
                setOnClickPendingIntent(
                    R.id.widget_root,
                    PendingIntent.getActivity(
                        context,
                        3,
                        Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
            }
            manager.updateAppWidget(widgetId, views)
        }

        private fun broadcastIntent(context: Context, action: String, requestCode: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                requestCode,
                Intent(context, MusicPlayerWidgetProvider::class.java)
                    .setAction(action)
                    .setData(Uri.parse("sonicflow-widget://$action")),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}
