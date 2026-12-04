package com.sonicflow.music.domain.shuffle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

class ShuffleEngineTest {
    @Test
    fun progressCountsCompletedCurrentAndRemainingSongs() {
        val engine = ShuffleEngine(Random(29))
        engine.load((1L..4L).toList(), ShuffleMode.PURE)

        assertEquals(0, engine.completedSongsInCycle)
        assertEquals(3, engine.remainingSongs)

        engine.next()

        assertEquals(1, engine.completedSongsInCycle)
        assertEquals(2, engine.remainingSongs)
    }

    @Test
    fun pureShufflePlaysEverySongExactlyOnceBeforeNextCycle() {
        val ids = (1L..500L).toList()
        val engine = ShuffleEngine(Random(29))
        engine.load(ids, ShuffleMode.PURE)
        engine.setRepeatMode(RepeatMode.ALL)

        val played = listOf(engine.currentSongId!!) + List(ids.lastIndex) { engine.next()!! }

        assertEquals(ids.size, played.size)
        assertEquals(ids.toSet(), played.toSet())
        assertEquals(ids.lastIndex, engine.completedSongsInCycle)
        val firstOfNextCycle = engine.next()
        assertEquals(2, engine.cycleNumber)
        assertNotEquals(played.last(), firstOfNextCycle)
        assertEquals(ids.lastIndex, engine.remainingSongs)
    }

    @Test
    fun shuffleAutomaticallyStartsANewCycleWhenRepeatIsOff() {
        val engine = ShuffleEngine(Random(41))
        val ids = (1L..12L).toList()
        engine.load(ids, ShuffleMode.PURE)
        val firstCycle = engine.snapshot().playbackQueue
        repeat(ids.lastIndex) { engine.next() }
        val previousLast = engine.currentSongId

        val firstOfNextCycle = engine.next()

        assertEquals(2, engine.cycleNumber)
        assertNotEquals(previousLast, firstOfNextCycle)
        assertEquals(ids.toSet(), engine.snapshot().playbackQueue.toSet())
        assertEquals(ids.lastIndex, engine.remainingSongs)
        assertEquals(ids.size, firstCycle.size)
    }

    @Test
    fun nextCycleDoesNotBeginWithPreviousCycleFinalSong() {
        val engine = ShuffleEngine(Random(4))
        engine.load(listOf(1, 2, 3, 4).map(Int::toLong), ShuffleMode.PURE)
        engine.setRepeatMode(RepeatMode.ALL)
        repeat(3) { engine.next() }
        val previousLast = engine.currentSongId
        val firstOfNextCycle = engine.next()

        assertNotEquals(previousLast, firstOfNextCycle)
    }

    @Test
    fun enablingShuffleKeepsCurrentAndPlayedPrefix() {
        val engine = ShuffleEngine(Random(10))
        engine.load((1L..10L).toList())
        repeat(4) { engine.next() }
        val current = engine.currentSongId
        val playedPrefix = engine.snapshot().playbackQueue.take(engine.snapshot().currentIndex + 1)

        engine.setMode(ShuffleMode.PURE)

        assertEquals(current, engine.currentSongId)
        assertEquals(playedPrefix, engine.snapshot().playbackQueue.take(5))
        assertEquals((1L..10L).toSet(), engine.snapshot().playbackQueue.toSet())
    }

    @Test
    fun disablingShuffleReturnsToOriginalOrderAtCurrentSong() {
        val engine = ShuffleEngine(Random(10))
        engine.load((1L..8L).toList(), ShuffleMode.PURE)
        repeat(3) { engine.next() }
        val current = engine.currentSongId

        engine.setMode(ShuffleMode.SEQUENTIAL)

        assertEquals(current, engine.currentSongId)
        assertEquals((1L..8L).toList(), engine.snapshot().playbackQueue)
        assertEquals(current, engine.snapshot().playbackQueue[engine.snapshot().currentIndex])
    }

    @Test
    fun playNextAndRemoveMaintainQueueAndCurrentIndex() {
        val engine = ShuffleEngine()
        engine.load(listOf(1, 2, 3, 4).map(Int::toLong))
        engine.playNext(9)
        assertEquals(listOf(1L, 9L, 2L, 3L, 4L), engine.snapshot().playbackQueue)
        engine.remove(1)

        assertEquals(9L, engine.currentSongId)
        assertEquals(listOf(9L, 2L, 3L, 4L), engine.snapshot().playbackQueue)
        assertFalse(engine.snapshot().originalPlaylist.contains(1L))
    }

    @Test
    fun movingQueueItemsPreservesCurrentSongAndUpdatesPosition() {
        val engine = ShuffleEngine()
        engine.load((1L..5L).toList())
        engine.moveTo(3L)

        engine.moveInQueue(fromIndex = 0, toIndex = 4)

        assertEquals(3L, engine.currentSongId)
        assertEquals(listOf(2L, 3L, 4L, 5L, 1L), engine.snapshot().playbackQueue)
        assertEquals(1, engine.snapshot().currentIndex)

        engine.moveInQueue(fromIndex = 1, toIndex = 3)

        assertEquals(3L, engine.currentSongId)
        assertEquals(3, engine.snapshot().currentIndex)
    }

    @Test
    fun smartShuffleRetainsAllSongsAndMovesRecentlyPlayedSongsLater() {
        val engine = ShuffleEngine(Random(3), smartExclusionMs = 1_000)
        engine.restore(
            ShuffleSnapshot(
                originalPlaylist = listOf(1, 2, 3, 4).map(Int::toLong),
                playbackQueue = listOf(1, 2, 3, 4).map(Int::toLong),
                currentIndex = 3,
                mode = ShuffleMode.SMART,
                repeatMode = RepeatMode.ALL,
                cycleNumber = 1,
                recentPlayedAt = mapOf(1L to 9_900L, 2L to 9_500L),
            ),
        )
        engine.setRepeatMode(RepeatMode.ALL)
        engine.next(nowMs = 10_000)

        assertEquals(setOf(1L, 2L, 3L, 4L), engine.snapshot().playbackQueue.toSet())
        assertEquals(listOf(1L, 4L), engine.snapshot().playbackQueue.takeLast(2))
        assertEquals(listOf(2L, 1L, 4L), engine.snapshot().playbackQueue.takeLast(3))
    }

    @Test
    fun smartExclusionPeriodCanBeChangedForFutureCycles() {
        val engine = ShuffleEngine(Random(3), smartExclusionMs = 100_000)
        engine.restore(
            ShuffleSnapshot(
                originalPlaylist = listOf(1, 2, 3, 4).map(Int::toLong),
                playbackQueue = listOf(1, 2, 3, 4).map(Int::toLong),
                currentIndex = 3,
                mode = ShuffleMode.SMART,
                repeatMode = RepeatMode.ALL,
                cycleNumber = 1,
                recentPlayedAt = mapOf(1L to 9_900L, 2L to 9_500L),
            ),
        )
        engine.setSmartExclusionPeriodMs(1_000)
        engine.next(nowMs = 10_000)

        assertEquals(listOf(2L, 1L, 4L), engine.snapshot().playbackQueue.takeLast(3))
    }

    @Test
    fun repeatOneKeepsCurrentSongAndRepeatOffStopsAtTheEnd() {
        val engine = ShuffleEngine()
        engine.load(listOf(1, 2).map(Int::toLong))
        engine.setRepeatMode(RepeatMode.ONE)

        assertEquals(1L, engine.next())
        assertEquals(0, engine.completedSongsInCycle)

        engine.setRepeatMode(RepeatMode.OFF)
        assertEquals(2L, engine.next())
        assertNull(engine.next())
        assertEquals(2L, engine.currentSongId)
    }

    @Test
    fun removingCurrentSongKeepsNextSongAtCurrentIndex() {
        val engine = ShuffleEngine()
        engine.load(listOf(1, 2, 3).map(Int::toLong))
        engine.moveTo(2)
        engine.remove(2)

        assertEquals(3L, engine.currentSongId)
        assertEquals(listOf(1L, 3L), engine.snapshot().playbackQueue)
    }

    @Test
    fun snapshotRestoresQueueAndCurrentPositionWithoutReshuffling() {
        val engine = ShuffleEngine(Random(17))
        engine.load((1L..20L).toList(), ShuffleMode.PURE)
        repeat(7) { engine.next() }
        val saved = engine.snapshot()
        val restored = ShuffleEngine(Random(999))
        restored.restore(saved)

        assertEquals(saved, restored.snapshot())
        assertEquals(engine.currentSongId, restored.currentSongId)
        assertEquals(saved.playbackQueue[saved.currentIndex + 1], restored.next())
    }
}
