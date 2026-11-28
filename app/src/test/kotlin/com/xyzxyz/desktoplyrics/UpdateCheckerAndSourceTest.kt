package com.xyzxyz.desktoplyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerAndSourceTest {
    @Test
    fun updateCheckerTargetsXxykRepository() {
        assertEquals(
            "https://github.com/xxyk/desktop-lyrics/releases/latest",
            UpdateChecker.RELEASES_LATEST_URL
        )
    }

    @Test
    fun updateCheckerComparesSemverCorrectly() {
        assertTrue(UpdateChecker.isNewer("1.01", "1.00"))
        assertTrue(UpdateChecker.isNewer("v1.10.0", "1.02"))
        assertFalse(UpdateChecker.isNewer("1.00", "1.00"))
        assertFalse(UpdateChecker.isNewer("0.99", "1.00"))
    }

    @Test
    fun qualityRankRespectsPreferredSourceWhenScoresAreComparable() {
        val repo = DirectLyricsRepository()
        val netease = DirectLyricsRepository.Result(
            lyrics = "[00:01]Line 1\n[00:05]Line 2",
            translatedLyrics = "[00:01]行1\n[00:05]行2",
            source = "网易云音乐",
            score = 95
        )
        val lrclib = DirectLyricsRepository.Result(
            lyrics = "[00:01]Line 1\n[00:05]Line 2",
            source = "LRCLIB",
            score = 95
        )
        assertTrue(repo.qualityRank(netease, "auto") > repo.qualityRank(lrclib, "auto"))
        assertTrue(repo.qualityRank(lrclib, "LRCLIB") > repo.qualityRank(netease, "LRCLIB"))
    }
}
