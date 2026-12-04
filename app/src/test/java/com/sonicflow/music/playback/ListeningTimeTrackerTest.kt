package com.sonicflow.music.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class ListeningTimeTrackerTest {
    @Test
    fun recordsOnlyTimeWhilePlayingAndFlushesWhenPaused() {
        val tracker = ListeningTimeTracker()
        tracker.onTrackChanged(7L, 0L)
        tracker.onIsPlayingChanged(true, 1_000L)

        assertEquals(emptyList<ListeningDuration>(), tracker.sample(4_000L))
        assertEquals(
            listOf(ListeningDuration(7L, 5_000L)),
            tracker.onIsPlayingChanged(false, 6_000L),
        )
    }

    @Test
    fun flushesAtIntervalAndAttributesRemainderToTheNextTrack() {
        val tracker = ListeningTimeTracker(flushIntervalMs = 3_000L)
        tracker.onTrackChanged(11L, 0L)
        tracker.onIsPlayingChanged(true, 0L)

        assertEquals(listOf(ListeningDuration(11L, 3_000L)), tracker.sample(3_000L))
        assertEquals(
            listOf(ListeningDuration(11L, 2_000L)),
            tracker.onTrackChanged(12L, 5_000L),
        )
        assertEquals(listOf(ListeningDuration(12L, 2_000L)), tracker.flush(7_000L))
    }

    @Test
    fun ignoresNegativeClockMovementAndMissingTracks() {
        val tracker = ListeningTimeTracker()
        tracker.onTrackChanged(null, 0L)
        tracker.onIsPlayingChanged(true, 0L)
        assertEquals(emptyList<ListeningDuration>(), tracker.flush(10_000L))

        tracker.onTrackChanged(5L, 20_000L)
        assertEquals(emptyList<ListeningDuration>(), tracker.flush(19_000L))
        tracker.onIsPlayingChanged(true, 20_000L)
        assertEquals(listOf(ListeningDuration(5L, 5_000L)), tracker.flush(25_000L))
    }
}
