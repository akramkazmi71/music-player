package com.sonicflow.music.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderExclusionTest {
    @Test
    fun excludesExactFolderAndDescendantsButNotSimilarNames() {
        val excluded = listOf("Music/Podcasts")

        assertTrue(FolderExclusion.excludes("Music/Podcasts", excluded))
        assertTrue(FolderExclusion.excludes("Music/Podcasts/Interviews", excluded))
        assertFalse(FolderExclusion.excludes("Music/Podcasts-old", excluded))
        assertFalse(FolderExclusion.excludes("Music/Albums", excluded))
    }

    @Test
    fun matchingIsCaseAndSeparatorInsensitive() {
        assertTrue(FolderExclusion.excludes("music\\PODCASTS\\News", listOf("/Music/Podcasts/")))
    }

    @Test
    fun emptyFolderPathsAreNotExcluded() {
        assertFalse(FolderExclusion.excludes("", listOf("Music")))
    }
}
