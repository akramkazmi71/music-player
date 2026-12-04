package com.sonicflow.music.domain.playlist

data class M3uEntry(
    val location: String,
    val durationSeconds: Long?,
    val title: String?,
)

object M3uPlaylistCodec {
    fun parse(contents: String): List<M3uEntry> {
        val entries = mutableListOf<M3uEntry>()
        var durationSeconds: Long? = null
        var title: String? = null

        contents.lineSequence().forEach { rawLine ->
            val line = rawLine.removePrefix("\uFEFF").trim()
            if (line.isEmpty()) return@forEach

            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val metadata = line.substringAfter(':', "")
                val separator = metadata.indexOf(',')
                val duration = if (separator >= 0) metadata.substring(0, separator) else metadata
                durationSeconds = duration.toLongOrNull()?.takeIf { it >= 0L }
                title = if (separator >= 0) metadata.substring(separator + 1).trim().takeIf(String::isNotEmpty) else null
            } else if (!line.startsWith("#")) {
                entries += M3uEntry(line, durationSeconds, title)
                durationSeconds = null
                title = null
            }
        }
        return entries
    }

    fun encode(entries: List<M3uEntry>): String = buildString {
        appendLine("#EXTM3U")
        entries.forEach { entry ->
            require(entry.location.isNotBlank()) { "Playlist entries must have a location." }
            val safeTitle = entry.title?.replace('\n', ' ')?.replace('\r', ' ')
            if (safeTitle != null || entry.durationSeconds != null) {
                append("#EXTINF:")
                append(entry.durationSeconds ?: -1L)
                append(',')
                appendLine(safeTitle.orEmpty())
            }
            appendLine(entry.location)
        }
    }
}
