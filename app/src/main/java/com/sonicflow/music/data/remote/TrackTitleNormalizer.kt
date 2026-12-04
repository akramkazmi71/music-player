package com.sonicflow.music.data.remote

/** Cleans common video/download suffixes for metadata searches without changing local tags. */
object TrackTitleNormalizer {
    private val bracketSuffix = Regex("\\s*[\\(\\[\\{].*$")
    private val featureSuffix = Regex("\\s+(?:ft|feat|featuring)(?:\\.|\\b).*$", RegexOption.IGNORE_CASE)
    private val labeledSuffix = Regex(
        "\\s+[-–—|•·]\\s*(?:(?:official|lyrics?|lyrical|video|audio|visuali[sz]er|remaster(?:ed)?|full song|music video|hd|4k)\\b.*|[.?!…\\s]*)$",
        RegexOption.IGNORE_CASE,
    )
    private val trailingNoise = Regex("\\s*[-–—|•·:]+\\s*$")
    private val whitespace = Regex("\\s+")

    fun normalize(value: String): String {
        var result = value.trim()
            .replace(Regex("\\.(?:mp3|m4a|aac|flac|ogg|opus|wav)$", RegexOption.IGNORE_CASE), "")
            .replace(bracketSuffix, "")
            .replace(featureSuffix, "")
            .replace(labeledSuffix, "")
            .replace(trailingNoise, "")
            .trim()
        result = whitespace.replace(result, " ")
        return result.trim(' ', '.', ',', ';', ':', '!', '?', '…', '-', '–', '—', '|', '•', '·')
    }
}
