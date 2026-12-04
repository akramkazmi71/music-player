package com.sonicflow.music.playback

import android.Manifest
import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionToken
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class MediaLibraryBrowsingTest {
    @Test
    fun exposesBrowsableRootAndLibraryCategoriesToMediaBrowserClients() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val browser = MediaBrowser.Builder(context, token).buildAsync().get(10, TimeUnit.SECONDS)

        try {
            instrumentation.uiAutomation.adoptShellPermissionIdentity(
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.READ_EXTERNAL_STORAGE,
            )
            lateinit var rootFuture: ListenableFuture<LibraryResult<MediaItem>>
            instrumentation.runOnMainSync {
                rootFuture = browser.getLibraryRoot(null)
            }
            val rootResult = rootFuture.get(10, TimeUnit.SECONDS)
            assertEquals(LibraryResult.RESULT_SUCCESS, rootResult.resultCode)
            val root = checkNotNull(rootResult.value)
            assertEquals("sonicflow-root", root.mediaId)

            lateinit var childrenFuture: ListenableFuture<LibraryResult<ImmutableList<MediaItem>>>
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                childrenFuture = browser.getChildren(root.mediaId, 0, 10, null)
            }
            val children = childrenFuture
                .get(10, TimeUnit.SECONDS)
                .value
                .orEmpty()
            assertEquals(listOf("All songs", "Albums"), children.map { it.mediaMetadata.title.toString() })

            lateinit var songsFuture: ListenableFuture<LibraryResult<ImmutableList<MediaItem>>>
            instrumentation.runOnMainSync {
                songsFuture = browser.getChildren("sonicflow-songs", 0, 10, null)
            }
            val songsResult = songsFuture.get(10, TimeUnit.SECONDS)
            assertEquals(LibraryResult.RESULT_SUCCESS, songsResult.resultCode)
            assertTrue(songsResult.value.orEmpty().all { it.mediaMetadata.isPlayable == true })
        } finally {
            instrumentation.uiAutomation.dropShellPermissionIdentity()
            instrumentation.runOnMainSync { browser.release() }
        }
    }
}
