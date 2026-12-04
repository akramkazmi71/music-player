package com.sonicflow.music.domain.library

data class DuplicateTrack(
    val songId: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val sizeBytes: Long,
)

object PotentialDuplicateFinder {
    private const val DURATION_TOLERANCE_MS = 1_000L

    fun find(tracks: List<DuplicateTrack>): List<List<DuplicateTrack>> {
        return tracks
            .filter { it.title.isNotBlank() && it.durationMs > 0L }
            .distinctBy(DuplicateTrack::songId)
            .groupBy { track ->
                track.title.normalizedDuplicateKey() to track.artist.normalizedDuplicateKey()
            }
            .values
            .flatMap { sameMetadata ->
                val remaining = sameMetadata.sortedBy(DuplicateTrack::durationMs).toMutableList()
                buildList {
                    while (remaining.isNotEmpty()) {
                        val first = remaining.first()
                        val matches = mutableListOf(first)
                        var index = 1
                        while (index < remaining.size) {
                            val candidate = remaining[index]
                            if (candidate.durationMs - first.durationMs > DURATION_TOLERANCE_MS) break
                            if (
                                first.sizeBytes <= 0L ||
                                candidate.sizeBytes <= 0L ||
                                first.sizeBytes == candidate.sizeBytes
                            ) {
                                matches += candidate
                                remaining.removeAt(index)
                            } else {
                                index++
                            }
                        }
                        remaining.removeAt(0)
                        if (matches.size > 1) add(matches)
                    }
                }
            }
            .sortedWith(compareBy({ it.first().title.lowercase() }, { it.first().artist.lowercase() }))
    }

    private fun String.normalizedDuplicateKey(): String =
        trim().replace(Regex("\\s+"), " ").lowercase()
}
