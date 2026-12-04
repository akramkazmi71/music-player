package com.sonicflow.music.domain.model

object FolderExclusion {
    fun excludes(folderPath: String, excludedFolders: Collection<String>): Boolean {
        val normalizedSongPath = normalize(folderPath)
        if (normalizedSongPath.isEmpty()) return false
        return excludedFolders.any { excluded ->
            val normalizedExcluded = normalize(excluded)
            normalizedExcluded.isNotEmpty() &&
                (normalizedSongPath == normalizedExcluded || normalizedSongPath.startsWith("$normalizedExcluded/"))
        }
    }

    private fun normalize(path: String): String = path
        .replace('\\', '/')
        .trim('/')
        .lowercase()
}
