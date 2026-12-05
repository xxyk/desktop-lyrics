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

    @Test
    fun qualityRankPrioritizesQqThenNetEaseThenLrcLibInAutoMode() {
        val repo = DirectLyricsRepository()
        val qq = DirectLyricsRepository.Result(
            lyrics = "[00:01]Line 1\n[00:05]Line 2",
            source = "QQ音乐",
            score = 95
        )
        val netease = DirectLyricsRepository.Result(
            lyrics = "[00:01]Line 1\n[00:05]Line 2",
            translatedLyrics = "[00:01]行1\n[00:05]行2",
            wordLyrics = "[1000,1000](1000,500)Line 1",
            source = "网易云音乐",
            score = 100
        )
        val lrclib = DirectLyricsRepository.Result(
            lyrics = "[00:01]Line 1\n[00:05]Line 2",
            source = "LRCLIB",
            score = 100
        )
        assertTrue(repo.qualityRank(qq, "auto") > repo.qualityRank(netease, "auto"))
        assertTrue(repo.qualityRank(netease, "auto") > repo.qualityRank(lrclib, "auto"))
        assertTrue(repo.qualityRank(netease, "网易云音乐") > repo.qualityRank(qq, "网易云音乐"))
        assertTrue(repo.qualityRank(lrclib, "LRCLIB") > repo.qualityRank(qq, "LRCLIB"))
    }

    @Test
    fun lyricsContainingInstrumentalMarkerAreTreatedAsUnmatched() {
        val repo = DirectLyricsRepository()
        assertFalse(repo.isUsableLyrics("[00:00.00]纯音乐，请欣赏"))
        assertFalse(repo.isUsableLyrics("[00:00.00]純音樂，請欣賞"))
        assertFalse(
            repo.isUsableLyrics(
                "[00:01.00]这是一段很长的纯音乐伴奏提示文案\n" +
                    "[00:10.00]感谢您的聆听与支持请欣赏完整旋律"
            )
        )
        assertTrue(repo.isUsableLyrics("[00:01.00]夜に駆ける\n[00:05.00]騒がしい日々に"))
    }
}
