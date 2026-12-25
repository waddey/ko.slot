package fyi.slot.konkr

import org.junit.Assert.*
import org.junit.Test

class DuplicateRomFinderTest {
    private fun rom(uri: String, filename: String, platform: String, size: Long = 1024L) =
        RomLibrary.IndexEntry(uri = uri, title = filename, filename = filename, platform = platform,
            code = "", colorOnly = false, size = size, modified = 0L)

    @Test fun keepsBestRegionAndRevisionAndRemovesBetaOrBadDump() {
        val entries = listOf(
            rom("u1", "Super Mario World (Beta).sfc", "SNES", 512),
            rom("u2", "Super Mario World (USA) (Rev 1).sfc", "SNES", 1024),
            rom("u3", "Super Mario World (USA) [b1].sfc", "SNES", 1024),
            rom("u4", "Super Mario World (Europe).sfc", "SNES", 1024),
        )
        val report = DuplicateRomFinder.findDuplicates(entries)
        assertEquals(1, report.groups.size)
        assertEquals("u2", report.groups[0].keep.uri)
        assertEquals(3, report.totalDuplicates)
        assertEquals(2560L, report.reclaimableBytes)
    }

    @Test fun neverMergesSameTitleAcrossDifferentPlatforms() {
        val entries = listOf(
            rom("gb1", "Tetris (World).gb", "GB"),
            rom("nes1", "Tetris (USA).nes", "NES"),
        )
        val report = DuplicateRomFinder.findDuplicates(entries)
        assertTrue(report.groups.isEmpty())
        assertEquals(0, report.totalDuplicates)
    }

    @Test fun protectsFavoritesAndRecentsOverHigherScoredCopies() {
        val entries = listOf(
            rom("fav", "Pokemon Emerald (Europe).gba", "GBA"),
            rom("usa", "Pokemon Emerald (USA) (Rev 2) [!].gba", "GBA"),
            rom("rec", "Metroid Fusion (Japan).gba", "GBA"),
            rom("mfu", "Metroid Fusion (USA).gba", "GBA"),
        )
        val report = DuplicateRomFinder.findDuplicates(
            entries,
            favorites = setOf("fav"),
            recents = listOf("rec"),
        )
        assertEquals(2, report.groups.size)
        assertEquals("fav", report.groups.first { it.normalizedTitle == "pokemon emerald" }.keep.uri)
        assertEquals("rec", report.groups.first { it.normalizedTitle == "metroid fusion" }.keep.uri)
    }

    @Test fun ignoresSploreAndUniqueLibrary() {
        val entries = listOf(
            rom(Systems.SPLORE_URI, "Splore.p8", "PICO8"),
            rom("a", "Zelda (USA).nes", "NES"),
            rom("b", "Metroid (USA).nes", "NES"),
        )
        val report = DuplicateRomFinder.findDuplicates(entries)
        assertEquals(0, report.totalDuplicates)
    }
}
