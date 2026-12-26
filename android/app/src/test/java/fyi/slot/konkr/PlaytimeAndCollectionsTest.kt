package fyi.slot.konkr

import fyi.slot.konkr.ui.CollectionsStore
import fyi.slot.konkr.ui.PlaytimeStore
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PlaytimeAndCollectionsTest {

    @Test fun playtimeFormattingAndPersistence() {
        assertEquals("", PlaytimeStore.formatDuration(0))
        assertEquals("<1m", PlaytimeStore.formatDuration(45))
        assertEquals("14m", PlaytimeStore.formatDuration(14 * 60))
        assertEquals("2h", PlaytimeStore.formatDuration(2 * 3600))
        assertEquals("2h 14m", PlaytimeStore.formatDuration(2 * 3600 + 14 * 60))

        val now = 1_700_000_000_000L
        assertEquals("Today", PlaytimeStore.formatLastPlayed(now - 3600_000L, now))
        assertEquals("Yesterday", PlaytimeStore.formatLastPlayed(now - 25 * 3600_000L, now))
        assertEquals("3d ago", PlaytimeStore.formatLastPlayed(now - 3 * 24 * 3600_000L, now))

        val dir = Files.createTempDirectory("ko-slot-pt").toFile()
        try {
            PlaytimeStore.recordSession(dir, "content://roms/zelda.gba", 120, now)
            PlaytimeStore.recordSession(dir, "content://roms/zelda.gba", 300, now + 1000)
            val loaded = PlaytimeStore.loadAll(dir)
            val entry = PlaytimeStore.get(loaded, "content://roms/zelda.gba")!!
            assertEquals(420L, entry.seconds)
            assertEquals(2, entry.sessions)
            PlaytimeStore.clear(dir)
            assertTrue(PlaytimeStore.loadAll(dir).isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun collectionsCrudAndToggle() {
        val dir = Files.createTempDirectory("ko-slot-col").toFile()
        try {
            assertTrue(CollectionsStore.create(dir, "Kids Picks"))
            assertFalse(CollectionsStore.create(dir, "kids picks"))
            assertTrue(CollectionsStore.toggleGame(dir, "Kids Picks", "content://roms/mario.nes"))
            var loaded = CollectionsStore.loadAll(dir)
            assertTrue(CollectionsStore.contains(loaded["Kids Picks"]!!, "content://roms/mario.nes"))
            assertTrue(CollectionsStore.rename(dir, "Kids Picks", "Family"))
            loaded = CollectionsStore.loadAll(dir)
            assertNull(loaded["Kids Picks"])
            assertEquals(1, loaded["Family"]!!.size)
            assertFalse(CollectionsStore.toggleGame(dir, "Family", "content://roms/mario.nes"))
            assertTrue(CollectionsStore.delete(dir, "Family"))
            assertTrue(CollectionsStore.loadAll(dir).isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun backupZipRoundTripAndZipSlipRejection() {
        val src = Files.createTempDirectory("ko-slot-bak-src").toFile()
        val dst = Files.createTempDirectory("ko-slot-bak-dst").toFile()
        try {
            File(src, "Saves/mGBA").apply { mkdirs() }
            File(src, "Saves/mGBA/Test.srm").writeText("SAVE_DATA")
            File(src, "Config").apply { mkdirs() }
            File(src, "Config/selected_core.ini").writeText("abc=gpsp\n")
            File(src, "konkr-favorites.json").writeText("[\"gba/test.gba\"]")

            val baos = ByteArrayOutputStream()
            val exp = BackupZipManager.exportFiles(src, "{\"theme_mode\":\"AMOLED\"}", baos)
            assertEquals(4, exp.files)

            var restoredPrefs = ""
            val imp = BackupZipManager.importFiles(dst, ByteArrayInputStream(baos.toByteArray())) {
                restoredPrefs = it
            }
            assertEquals(4, imp.files)
            assertEquals("SAVE_DATA", File(dst, "Saves/mGBA/Test.srm").readText())
            assertEquals("{\"theme_mode\":\"AMOLED\"}", restoredPrefs)

            // Zip-slip entry must throw SecurityException
            val bad = ByteArrayOutputStream()
            ZipOutputStream(bad).use { z ->
                z.putNextEntry(ZipEntry("../evil.txt"))
                z.write("boom".toByteArray())
                z.closeEntry()
            }
            try {
                BackupZipManager.importFiles(dst, ByteArrayInputStream(bad.toByteArray()))
                fail("Expected SecurityException for zip-slip entry")
            } catch (_: SecurityException) {
                // expected
            }
        } finally {
            src.deleteRecursively()
            dst.deleteRecursively()
        }
    }

    @Test fun hardwareCapabilitiesAcrossGpusAndLimits() {
        val flagship = HardwareCapabilities.evaluate(
            HardwareCapabilities.DeviceSpec(
                socName = "SM8550", cpuCores = 8, supportedAbis = listOf("arm64-v8a"),
                totalRamMb = 8192, glesVersionHex = 0x30002,
                gpuRenderer = "Adreno (TM) 740", gpuVendor = "Qualcomm",
                hasVibrator = true, hasBluetooth = true, hasWifi = true, hasPspCore = true,
            )
        )
        assertEquals(HardwareCapabilities.PspTier.FULL_3X, flagship.pspTier)
        assertEquals(3, flagship.recommendedPspRes)
        assertNull(flagship.warningForPspRes(3))

        val midMali = HardwareCapabilities.evaluate(
            HardwareCapabilities.DeviceSpec(
                socName = "MT8185V", cpuCores = 8, supportedAbis = listOf("arm64-v8a"),
                totalRamMb = 3072, glesVersionHex = 0x30002,
                gpuRenderer = "Mali-G52 MC2", gpuVendor = "ARM",
                hasVibrator = true, hasBluetooth = true, hasWifi = true, hasPspCore = true,
            )
        )
        assertEquals(HardwareCapabilities.PspTier.BALANCED_2X, midMali.pspTier)
        assertEquals(2, midMali.recommendedPspRes)
        assertNotNull(midMali.warningForPspRes(3))

        val legacyGles2 = HardwareCapabilities.evaluate(
            HardwareCapabilities.DeviceSpec(
                socName = "Legacy", cpuCores = 4, supportedAbis = listOf("arm64-v8a"),
                totalRamMb = 2048, glesVersionHex = 0x20000,
                gpuRenderer = "PowerVR Rogue GE8300", gpuVendor = "Imagination",
                hasVibrator = false, hasBluetooth = false, hasWifi = true, hasPspCore = true,
            )
        )
        assertEquals(HardwareCapabilities.PspTier.LIMITED_1X, legacyGles2.pspTier)
        assertEquals(1, legacyGles2.recommendedPspRes)
        assertFalse(legacyGles2.spec.hasVibrator)
        assertFalse(legacyGles2.spec.hasBluetooth)

        val unsupportedAbi = HardwareCapabilities.evaluate(
            HardwareCapabilities.DeviceSpec(
                socName = "Old32", cpuCores = 4, supportedAbis = listOf("armeabi-v7a"),
                totalRamMb = 2048, glesVersionHex = 0x30000,
                gpuRenderer = "Mali-T720", gpuVendor = "ARM",
                hasVibrator = false, hasBluetooth = true, hasWifi = true, hasPspCore = true,
            )
        )
        assertEquals(HardwareCapabilities.PspTier.UNSUPPORTED, unsupportedAbi.pspTier)
        assertNotNull(unsupportedAbi.pspBlockReason)
    }
}
