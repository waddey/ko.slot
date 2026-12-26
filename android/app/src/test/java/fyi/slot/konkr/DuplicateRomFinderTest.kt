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

    @Test fun matchesPortableKeysForFavoritesRecentsAndSaves() {
        val entries = listOf(
            rom("content://roms/1", "Pokemon Emerald (Europe).gba", "GBA"),
            rom("content://roms/2", "Pokemon Emerald (USA) (Rev 2) [!].gba", "GBA"),
            rom("content://roms/3", "Golden Sun (Japan).gba", "GBA"),
            rom("content://roms/4", "Golden Sun (USA).gba", "GBA"),
        )
        val keyOf: (RomLibrary.IndexEntry) -> String = { "${it.platform.lowercase()}/${it.filename.lowercase()}" }
        val report = DuplicateRomFinder.findDuplicates(
            entries = entries,
            favorites = setOf("gba/pokemon emerald (europe).gba"),
            saved = setOf("gba/golden sun (japan).gba"),
            keyOf = keyOf,
        )
        assertEquals(2, report.groups.size)
        assertEquals("content://roms/1", report.groups.first { it.normalizedTitle == "pokemon emerald" }.keep.uri)
        assertEquals("content://roms/3", report.groups.first { it.normalizedTitle == "golden sun" }.keep.uri)
    }

    @Test fun neverRemovesAnyProtectedCopyWhenMultipleAreProtected() {
        val entries = listOf(
            rom("fav", "Super Metroid (Japan).sfc", "SNES"),
            rom("rec", "Super Metroid (Europe).sfc", "SNES"),
            rom("sav", "Super Metroid (USA).sfc", "SNES"),
            rom("bad", "Super Metroid (USA) [b1].sfc", "SNES"),
        )
        val report = DuplicateRomFinder.findDuplicates(
            entries = entries,
            favorites = setOf("fav"),
            recents = listOf("rec"),
            saved = setOf("sav"),
        )
        assertEquals(1, report.groups.size)
        assertEquals(listOf("bad"), report.groups[0].remove.map { it.uri })

        // When every copy is protected, no deletion group is emitted at all.
        val allProtected = DuplicateRomFinder.findDuplicates(
            entries = entries.take(3),
            favorites = setOf("fav"),
            recents = listOf("rec"),
            saved = setOf("sav"),
        )
        assertEquals(0, allProtected.totalDuplicates)
        assertTrue(allProtected.groups.isEmpty())
    }

    @Test fun preservesMultiDiscHacksAndFanTranslations() {
        val entries = listOf(
            rom("d1", "Final Fantasy VII (USA) (Disc 1).chd", "PSX"),
            rom("d2", "Final Fantasy VII (USA) (Disc 2).chd", "PSX"),
            rom("s1", "Metroid (Japan) (Side A).fds", "NES"),
            rom("s2", "Metroid (Japan) (Side B).fds", "NES"),
            rom("orig", "Super Mario World (USA).sfc", "SNES"),
            rom("hack", "Super Mario World (Kaizo).sfc", "SNES"),
            rom("jp", "Mother 3 (Japan).gba", "GBA"),
            rom("en1", "Mother 3 (English).gba", "GBA"),
            rom("en2", "Mother 3 (Japan) [T+Eng1.2].gba", "GBA"),
        )
        val report = DuplicateRomFinder.findDuplicates(entries)
        assertEquals(0, report.totalDuplicates)
        assertTrue(report.groups.isEmpty())
    }

    @Test fun honorsRegionPriorityAndSha1ExactDuplicates() {
        val entries = listOf(
            rom("eu", "Advance Wars (Europe).gba", "GBA", size = 8_000_000L),
            rom("us", "Advance Wars (USA).gba", "GBA", size = 8_000_000L),
            rom("jp", "Advance Wars (Japan).gba", "GBA", size = 8_000_000L),
        )
        val euReport = DuplicateRomFinder.findDuplicates(entries, regionPriority = DuplicateRomFinder.RegionPriority.EUROPE_FIRST)
        assertEquals("eu", euReport.groups.single().keep.uri)

        val jpReport = DuplicateRomFinder.findDuplicates(entries, regionPriority = DuplicateRomFinder.RegionPriority.JAPAN_FIRST)
        assertEquals("jp", jpReport.groups.single().keep.uri)

        val renamed = listOf(
            rom("a", "Game Alpha.gba", "GBA", size = 4_000_000L),
            rom("b", "Totally Different Name.gba", "GBA", size = 4_000_000L),
            rom("c", "Other Game.gba", "GBA", size = 4_000_000L),
        )
        val hashes = mapOf("a" to "deadbeef", "b" to "deadbeef", "c" to "cafebabe")
        val shaReport = DuplicateRomFinder.findDuplicates(
            entries = renamed,
            favorites = setOf("b"),
            hashOf = { hashes[it.uri] },
        )
        assertEquals(1, shaReport.groups.size)
        assertEquals("b", shaReport.groups[0].keep.uri)
        assertEquals(listOf("a"), shaReport.groups[0].remove.map { it.uri })
    }
}
