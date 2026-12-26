package fyi.slot.konkr

import org.junit.Assert.*
import org.junit.Test

class SlotUpdatePolicyTest {
    private val day = SlotUpdatePolicy.DAY_MS
    @Test fun installerWaitsForForegroundAndFocusAndIsConsumedOnce() {
        val pending = PendingUpdateInstall<String>()
        pending.offer("verified.apk")
        assertNull(pending.take(false, true, false))
        assertTrue(pending.hasPending)
        assertNull(pending.take(true, false, false))
        assertTrue(pending.hasPending)
        assertEquals("verified.apk", pending.take(true, true, false))
        assertFalse(pending.hasPending)
        assertNull(pending.take(true, true, false))
    }

    @Test fun startingAGameCancelsOnlyTheAutomaticHandoff() {
        val pending = PendingUpdateInstall<String>()
        pending.offer("verified.apk")
        assertNull(pending.take(true, true, true))
        assertFalse(pending.hasPending)
        assertNull(pending.take(true, true, false))
        // An explicit retry can offer the same verified file again.
        pending.offer("verified.apk")
        assertEquals("verified.apk", pending.take(true, true, false))
    }

    @Test fun cachedApkMustMatchItsEntireDigestAndSize() {
        val file = java.io.File.createTempFile("slot-update-test", ".apk")
        try {
            val bytes = ByteArray(4096) { (it % 251).toByte() }
            file.writeBytes(bytes)
            val sha = java.security.MessageDigest.getInstance("SHA-256")
                .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
            assertTrue(SlotUpdatePolicy.matchesApk(file, sha, 8192))
            assertTrue(SlotUpdatePolicy.matchesApk(file, sha.uppercase(), 8192))
            assertFalse(SlotUpdatePolicy.matchesApk(file, sha, 2048))
            assertFalse(SlotUpdatePolicy.matchesApk(file, "", 8192))
            bytes[100] = 9
            file.writeBytes(bytes)
            assertFalse(SlotUpdatePolicy.matchesApk(file, sha, 8192))
            file.writeBytes(ByteArray(100))
            assertFalse(SlotUpdatePolicy.matchesApk(file, sha, 8192))
        } finally { file.delete() }
    }

    @Test fun automaticChecksRunOnlyAfter24Hours() {
        assertFalse(SlotUpdatePolicy.due(day, 1, 0))
        assertTrue(SlotUpdatePolicy.due(day + 1, 1, 0))
        assertFalse(SlotUpdatePolicy.due(day + 1, 1, day))
        assertTrue(SlotUpdatePolicy.due(day + SlotUpdatePolicy.RETRY_MS + 1, 1, day))
        assertTrue(SlotUpdatePolicy.due(day, 0, 0))
    }

    @Test fun onlyPublishedStableIsEligibleForStableInstallations() {
        assertTrue(SlotUpdatePolicy.eligible("1.1.0", "1.2.0", false))
        assertFalse(SlotUpdatePolicy.eligible("1.1.0", "1.2.0-beta2", true))
        assertFalse(SlotUpdatePolicy.eligible("1.1.0", "1.2.0-beta2", false))
        assertFalse(SlotUpdatePolicy.eligible("1.2.0", "1.2.0-beta3", true))
    }

    @Test fun betaCanUpdateToAnotherBetaOrNewStable() {
        assertTrue(SlotUpdatePolicy.eligible("1.2.0-beta2", "1.2.0-beta3", true))
        assertTrue(SlotUpdatePolicy.eligible("1.2.0-beta2", "1.2.0", false))
        assertFalse(SlotUpdatePolicy.eligible("1.2.0-beta2", "1.1.0", false))
        assertFalse(SlotUpdatePolicy.newer("1.2.0-beta1", "1.2.0-beta2"))
        assertTrue(SlotUpdatePolicy.newer("1.2.0-beta10", "1.2.0-beta2"))
        assertFalse(SlotUpdatePolicy.newer("1.2.0-beta2", "1.2.0-beta10"))
    }

    @Test fun invalidOrForgedVersionCannotBeAnUpgrade() {
        assertFalse(SlotUpdatePolicy.newer("beta-latest", "1.1.0"))
        assertFalse(SlotUpdatePolicy.newer("1.2.0-extra", "1.2.0"))
        assertFalse(SlotUpdatePolicy.newer("1.1.0", "1.1.0"))
        assertFalse(SlotUpdatePolicy.newer("v1.1.0", "1.2.0-beta2"))
    }

    @Test fun installedStableGreaterThanOlderRelease() {
        assertTrue(SlotUpdatePolicy.newer("v1.2.0", "1.1.0"))
        assertTrue(SlotUpdatePolicy.newer("1.3.0", "1.2.99"))
    }

    @Test fun onlyThisRepositoryIsAccepted() {
        assertFalse(SlotUpdatePolicy.releasePage("https://github.com/Baggio94/slot-for-android/releases/tag/v1.3.6"))
        assertFalse(SlotUpdatePolicy.releasePage("https://github.com/Baggio94/slot-for-kpa/releases/tag/konkr-v1.3.5"))
        assertTrue(SlotUpdatePolicy.releasePage("https://github.com/waddey/ko.slot/releases/tag/v4.3.1-modern"))
        assertFalse(SlotUpdatePolicy.releasePage("https://github.com/waddey/ko.slotx/releases/tag/v4.3.1-modern"))
        assertFalse(SlotUpdatePolicy.releasePage("https://github.com/someone/ko.slot/releases/tag/v4.3.1-modern"))
        assertFalse(SlotUpdatePolicy.releasePage("https://github.com/waddey/slot-for-android-lowram/releases/tag/v3.4.0-lowram.2"))
        assertFalse(SlotUpdatePolicy.assetPath("/Baggio94/slot-for-android/releases/download/v1.3.6/a.apk"))
        assertTrue(SlotUpdatePolicy.assetPath("/waddey/ko.slot/releases/download/v4.3.1-modern/a.apk"))
        assertFalse(SlotUpdatePolicy.assetPath("/waddey/ko.slot/archive/v4.3.1-modern.zip"))
        assertFalse(SlotUpdatePolicy.assetPath("/waddey/slot-for-android-lowram/releases/download/v3.4.0-lowram.2/a.apk"))
    }

    @Test fun releaseTagsNameTheirVersion() {
        assertNull(SlotUpdatePolicy.tagVersion("konkr-v1.3.5"))
        assertEquals("1.3.6", SlotUpdatePolicy.tagVersion("v1.3.6"))
        assertEquals("1.3.6-beta2", SlotUpdatePolicy.tagVersion("v1.3.6-beta2"))
        assertTrue(SlotUpdatePolicy.eligible("4.0.0-modern", "4.0.1-modern", false))
        assertEquals(1, SlotUpdatePolicy.apkRank("slot-for-android-4.0.1-modern-arm64.apk", "4.0.1-modern"))
        assertTrue(SlotUpdatePolicy.eligible("4.0.1-modern", "4.1.0-modern", false))
        assertEquals(1, SlotUpdatePolicy.apkRank("slot-for-android-4.1.0-modern-arm64.apk", "4.1.0-modern"))
        assertTrue(SlotUpdatePolicy.eligible("4.1.0-modern", "4.2.0-modern", false))
        assertEquals(1, SlotUpdatePolicy.apkRank("slot-for-android-4.2.0-modern-arm64.apk", "4.2.0-modern"))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-slot-4.2.0-modern-arm64.apk", "4.2.0-modern"))
        assertTrue(SlotUpdatePolicy.eligible("4.2.0-modern", "4.3.0-modern", false))
        assertEquals(1, SlotUpdatePolicy.apkRank("slot-for-android-4.3.0-modern-arm64.apk", "4.3.0-modern"))
        assertTrue(SlotUpdatePolicy.eligible("4.3.0-modern", "4.3.1-modern", false))
        assertEquals(1, SlotUpdatePolicy.apkRank("slot-for-android-4.3.1-modern-arm64.apk", "4.3.1-modern"))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-slot-4.3.1-modern-arm64.apk", "4.3.1-modern"))
        assertTrue(SlotUpdatePolicy.eligible("4.3.1-modern", "4.3.2-modern", false))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-slot-4.3.2-modern-arm64.apk", "4.3.2-modern"))
        assertTrue(SlotUpdatePolicy.eligible("4.3.2-modern", "4.3.3-modern", false))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-slot-4.3.3-modern-arm64.apk", "4.3.3-modern"))
        assertTrue(SlotUpdatePolicy.eligible("4.3.3-modern", "4.3.4-modern", false))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-slot-4.3.4-modern-arm64.apk", "4.3.4-modern"))
        assertTrue(SlotUpdatePolicy.eligible("4.3.4-modern", "4.3.5-modern", false))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-slot-4.3.5-modern-arm64.apk", "4.3.5-modern"))
        assertTrue(SlotUpdatePolicy.eligible("4.3.5-modern", "4.3.6-modern", false))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-slot-4.3.6-modern-arm64.apk", "4.3.6-modern"))
        assertTrue(SlotUpdatePolicy.eligible("4.3.6-modern", "4.4.0-beta1", true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-slot-4.4.0-beta1-arm64.apk", "4.4.0-beta1"))
        assertTrue(SlotUpdatePolicy.eligible("4.4.0-beta1", "4.4.0-beta2", true))
        assertEquals(1, SlotUpdatePolicy.apkRank("ko-slot-4.4.0-beta2-arm64.apk", "4.4.0-beta2"))
        assertNull(SlotUpdatePolicy.tagVersion("1.3.6"))
        assertNull(SlotUpdatePolicy.tagVersion("konkr-1.3.6"))
        assertNull(SlotUpdatePolicy.tagVersion("other-v1.3.6"))
    }

    @Test fun onlyTheReleasesApkIsTaken() {
        assertEquals(1, SlotUpdatePolicy.apkRank("slot-for-android-1.3.6-arm64.apk", "1.3.6"))
        assertEquals(0, SlotUpdatePolicy.apkRank("slot-for-konkr-1.3.6-arm64.apk", "1.3.6"))
        assertEquals(0, SlotUpdatePolicy.apkRank("slot-for-android-1.3.5-arm64.apk", "1.3.6"))
        assertEquals(0, SlotUpdatePolicy.apkRank("SHA256SUMS.txt", "1.3.6"))
    }
}
