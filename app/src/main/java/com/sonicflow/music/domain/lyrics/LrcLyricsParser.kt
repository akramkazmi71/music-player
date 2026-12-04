package com.sonicflow.music.domain.lyrics

data class LyricLine(
    val timestampMs: Long?,
    val text: String,
)

object LrcLyricsParser {
    private val timestampPattern = Regex("""\[(\d{1,3}):(\d{2})(?:\.(\d{1,3}))?]""")
    private val metadataPattern = Regex("""\[[a-zA-Z]+:.*]""")

    fun parse(contents: String): List<LyricLine> =
        contents.lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .flatMap { line ->
                val timestamps = timestampPattern.findAll(line).toList()
                val text = timestampPattern.replace(line, "").trim()
                when {
                    timestamps.isNotEmpty() -> timestamps.mapNotNull { match ->
                        val minutes = match.groupValues[1].toLong()
                        val seconds = match.groupValues[2].toLong()
                        if (seconds >= 60L) return@mapNotNull null
                        val fraction = match.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
                        LyricLine((minutes * 60 + seconds) * 1_000 + fraction, text)
                    }.asSequence()
                    metadataPattern.matches(line) -> emptySequence()
                    else -> sequenceOf(LyricLine(null, line))
                }
            }
            .sortedWith(compareBy<LyricLine> { it.timestampMs == null }.thenBy { it.timestampMs })
            .toList()

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long, syncOffsetMs: Long = 0L): Int {
        val adjustedPositionMs = when {
            syncOffsetMs > 0 && positionMs < syncOffsetMs -> -1L
            syncOffsetMs < 0 && positionMs > Long.MAX_VALUE + syncOffsetMs -> Long.MAX_VALUE
            else -> positionMs - syncOffsetMs
        }
        return lines.indices.lastOrNull { index ->
            lines[index].timestampMs?.let { it <= adjustedPositionMs } == true
        } ?: -1
    }
}
