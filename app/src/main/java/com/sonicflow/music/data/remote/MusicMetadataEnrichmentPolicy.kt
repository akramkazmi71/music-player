package com.sonicflow.music.data.remote

import com.sonicflow.music.domain.model.Song

object MusicMetadataEnrichmentPolicy {
    private const val MIN_AUTOMATIC_MATCH_SCORE = 95

    fun needsLookup(song: Song): Boolean = needsLookup(song.title, song.artist, song.album, song.year)

    fun needsLookup(title: String, artist: String, album: String, year: Int?): Boolean =
        TrackTitleNormalizer.normalize(title).let { it.isNotBlank() && it != title.trim() } ||
            artist.isMissingTag() || album.isMissingTag() || year == null

    fun bestAutomaticMatch(song: Song, results: List<MusicBrainzRecording>): MusicBrainzRecording? =
        bestAutomaticMatch(song.title, song.artist, results)

    fun bestAutomaticMatch(title: String, artist: String, results: List<MusicBrainzRecording>): MusicBrainzRecording? {
        val normalizedTitle = TrackTitleNormalizer.normalize(title).normalizedKey()
        if (normalizedTitle.isBlank()) return null
        val exactTitleMatches = results.filter {
            it.score >= MIN_AUTOMATIC_MATCH_SCORE && TrackTitleNormalizer.normalize(it.title).normalizedKey() == normalizedTitle
        }
        if (exactTitleMatches.isEmpty()) return null

        val artistIsKnown = !artist.isMissingTag()
        return if (artistIsKnown) {
            val artistKey = artist.normalizedKey()
            exactTitleMatches.firstOrNull { it.artist.normalizedKey() == artistKey }
        } else {
            exactTitleMatches.distinctBy { it.artist.normalizedKey() }.singleOrNull()
        }
    }

    fun mergedMetadata(song: Song, match: MusicBrainzRecording): Song = song.copy(
        title = if (TrackTitleNormalizer.normalize(song.title).isNotBlank()) match.title else song.title,
        artist = if (song.artist.isMissingTag()) match.artist else song.artist,
        album = if (song.album.isMissingTag()) match.album ?: song.album else song.album,
        year = song.year ?: match.releaseDate?.take(4)?.toIntOrNull()?.takeIf { it in 1000..9999 },
    )

    private fun String.isMissingTag(): Boolean = trim().isEmpty() || equals("unknown", true) ||
        equals("unknown artist", true) || equals("unknown album", true) || equals("<unknown>", true)

    private fun String.normalizedKey(): String = lowercase().filter(Char::isLetterOrDigit)
}
