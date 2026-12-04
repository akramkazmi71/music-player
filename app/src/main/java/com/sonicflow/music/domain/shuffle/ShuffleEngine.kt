package com.sonicflow.music.domain.shuffle

import kotlin.random.Random

data class ShuffleSnapshot(
    val originalPlaylist: List<Long>,
    val playbackQueue: List<Long>,
    val currentIndex: Int,
    val mode: ShuffleMode,
    val repeatMode: RepeatMode,
    val cycleNumber: Int,
    val recentPlayedAt: Map<Long, Long>,
)

class ShuffleEngine(
    private val random: Random = Random.Default,
    smartExclusionMs: Long = DEFAULT_SMART_EXCLUSION_MS,
) {
    private var smartExclusionMs = smartExclusionMs
    private var originalPlaylist = emptyList<Long>()
    private var playbackQueue = emptyList<Long>()
    private var currentIndex = -1
    var mode: ShuffleMode = ShuffleMode.SEQUENTIAL
        private set
    var repeatMode: RepeatMode = RepeatMode.OFF
        private set
    var cycleNumber: Int = 1
        private set
    private val recentPlayedAt = mutableMapOf<Long, Long>()

    val currentSongId: Long?
        get() = playbackQueue.getOrNull(currentIndex)

    val totalSongs: Int
        get() = originalPlaylist.size

    val completedSongsInCycle: Int
        get() = if (currentIndex < 0) 0 else currentIndex

    val remainingSongs: Int
        get() = (playbackQueue.size - currentIndex - 1).coerceAtLeast(0)

    fun load(
        songIds: List<Long>,
        mode: ShuffleMode = ShuffleMode.SEQUENTIAL,
        currentSongId: Long? = null,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        originalPlaylist = songIds.distinct()
        this.mode = mode
        cycleNumber = 1
        currentIndex = -1
        playbackQueue = makeQueue(originalPlaylist, mode, nowMs, previousLast = null)
        val requestedCurrent = currentSongId?.takeIf { it in originalPlaylist }
        if (requestedCurrent != null) {
            playbackQueue = playbackQueue.toMutableList().apply {
                remove(requestedCurrent)
                add(0, requestedCurrent)
            }
        }
        currentIndex = playbackQueue.indices.firstOrNull() ?: -1
    }

    fun setMode(newMode: ShuffleMode, nowMs: Long = System.currentTimeMillis()) {
        if (mode == newMode) return
        val current = currentSongId
        if (newMode == ShuffleMode.SEQUENTIAL) {
            mode = newMode
            playbackQueue = originalPlaylist.toList()
            currentIndex = current?.let(playbackQueue::indexOf)?.takeIf { it >= 0 } ?: -1
            return
        }
        val prefix = if (currentIndex >= 0) playbackQueue.take(currentIndex + 1) else emptyList()
        val played = prefix.toSet()
        val remaining = originalPlaylist.filterNot { it in played }
        mode = newMode
        playbackQueue = prefix + makeQueue(remaining, newMode, nowMs, previousLast = prefix.lastOrNull())
        currentIndex = if (current == null) -1 else prefix.lastIndex
    }

    fun setRepeatMode(newMode: RepeatMode) {
        repeatMode = newMode
    }

    fun setSmartExclusionPeriodMs(periodMs: Long) {
        require(periodMs >= 0L) { "Smart shuffle exclusion period cannot be negative." }
        smartExclusionMs = periodMs
    }

    fun next(nowMs: Long = System.currentTimeMillis()): Long? {
        val current = currentSongId ?: return playbackQueue.firstOrNull()?.also { currentIndex = 0 }
        if (repeatMode == RepeatMode.ONE) return current
        recentPlayedAt[current] = nowMs
        if (currentIndex < playbackQueue.lastIndex) {
            currentIndex += 1
            return currentSongId
        }
        val shouldCreateNextCycle = repeatMode == RepeatMode.ALL || mode != ShuffleMode.SEQUENTIAL
        if (!shouldCreateNextCycle || originalPlaylist.isEmpty()) return null

        cycleNumber += 1
        playbackQueue = makeQueue(
            originalPlaylist,
            mode,
            nowMs,
            previousLast = current,
        )
        currentIndex = if (playbackQueue.isEmpty()) -1 else 0
        return currentSongId
    }

    fun previous(): Long? {
        if (currentIndex <= 0) return currentSongId
        currentIndex -= 1
        return currentSongId
    }

    fun moveTo(songId: Long, markPreviousPlayed: Boolean = false, nowMs: Long = System.currentTimeMillis()) {
        val index = playbackQueue.indexOf(songId)
        if (index >= 0) {
            if (markPreviousPlayed && index != currentIndex) {
                currentSongId?.let { recentPlayedAt[it] = nowMs }
            }
            currentIndex = index
        }
    }

    fun addToQueue(songId: Long) {
        if (songId in originalPlaylist) return
        originalPlaylist = originalPlaylist + songId
        playbackQueue = playbackQueue + songId
        if (currentIndex < 0) currentIndex = 0
    }

    fun playNext(songId: Long) {
        if (songId in originalPlaylist) return
        originalPlaylist = originalPlaylist + songId
        val insertionIndex = (currentIndex + 1).coerceAtLeast(0).coerceAtMost(playbackQueue.size)
        playbackQueue = playbackQueue.toMutableList().apply { add(insertionIndex, songId) }
        if (currentIndex < 0) currentIndex = 0
    }

    fun moveInQueue(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in playbackQueue.indices || toIndex !in playbackQueue.indices || fromIndex == toIndex) return
        val movedQueue = playbackQueue.toMutableList()
        val songId = movedQueue.removeAt(fromIndex)
        movedQueue.add(toIndex, songId)
        playbackQueue = movedQueue
        currentIndex = when {
            currentIndex == fromIndex -> toIndex
            fromIndex < currentIndex && toIndex >= currentIndex -> currentIndex - 1
            fromIndex > currentIndex && toIndex <= currentIndex -> currentIndex + 1
            else -> currentIndex
        }
    }

    fun remove(songId: Long) {
        val originalIndex = originalPlaylist.indexOf(songId)
        if (originalIndex < 0) return
        originalPlaylist = originalPlaylist.toMutableList().apply { removeAt(originalIndex) }
        val queueIndex = playbackQueue.indexOf(songId)
        if (queueIndex < 0) return
        playbackQueue = playbackQueue.toMutableList().apply { removeAt(queueIndex) }
        when {
            playbackQueue.isEmpty() -> currentIndex = -1
            queueIndex < currentIndex -> currentIndex -= 1
            queueIndex == currentIndex -> currentIndex = currentIndex.coerceAtMost(playbackQueue.lastIndex)
        }
    }

    fun snapshot(): ShuffleSnapshot = ShuffleSnapshot(
        originalPlaylist = originalPlaylist.toList(),
        playbackQueue = playbackQueue.toList(),
        currentIndex = currentIndex,
        mode = mode,
        repeatMode = repeatMode,
        cycleNumber = cycleNumber,
        recentPlayedAt = recentPlayedAt.toMap(),
    )

    fun restore(snapshot: ShuffleSnapshot) {
        require(snapshot.originalPlaylist.distinct().size == snapshot.originalPlaylist.size)
        require(snapshot.playbackQueue.distinct().size == snapshot.playbackQueue.size)
        require(snapshot.playbackQueue.size == snapshot.originalPlaylist.size)
        require(snapshot.playbackQueue.toSet() == snapshot.originalPlaylist.toSet())
        require(snapshot.currentIndex in -1..snapshot.playbackQueue.lastIndex)
        originalPlaylist = snapshot.originalPlaylist.toList()
        playbackQueue = snapshot.playbackQueue.toList()
        currentIndex = snapshot.currentIndex
        mode = snapshot.mode
        repeatMode = snapshot.repeatMode
        cycleNumber = snapshot.cycleNumber.coerceAtLeast(1)
        recentPlayedAt.clear()
        recentPlayedAt.putAll(snapshot.recentPlayedAt)
    }

    private fun makeQueue(
        songs: List<Long>,
        mode: ShuffleMode,
        nowMs: Long,
        previousLast: Long?,
    ): List<Long> {
        val ordered = when (mode) {
            ShuffleMode.SEQUENTIAL -> songs.toList()
            ShuffleMode.PURE -> songs.shuffled(random)
            ShuffleMode.SMART -> smartQueue(songs, nowMs)
        }.toMutableList()
        if (ordered.size > 1 && ordered.firstOrNull() == previousLast) {
            val replacementIndex = (1 until ordered.size).firstOrNull { ordered[it] != previousLast }
            if (replacementIndex != null) {
                val first = ordered[0]
                ordered[0] = ordered[replacementIndex]
                ordered[replacementIndex] = first
            }
        }
        return ordered
    }

    private fun smartQueue(songs: List<Long>, nowMs: Long): List<Long> {
        val cutoff = nowMs - smartExclusionMs
        val (older, recent) = songs.partition { (recentPlayedAt[it] ?: Long.MIN_VALUE) < cutoff }
        return older.shuffled(random) + recent.sortedBy { recentPlayedAt[it] ?: Long.MIN_VALUE }
    }

    companion object {
        const val DEFAULT_SMART_EXCLUSION_MS = 7L * 24 * 60 * 60 * 1_000
    }
}
