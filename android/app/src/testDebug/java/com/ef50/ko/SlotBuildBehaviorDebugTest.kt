package com.ef50.ko

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** These assertions apply only to the test/debug APK, never production. */
class SlotBuildBehaviorDebugTest {
    @Test fun ordinaryInstallKeepsSharedStorage() {
        val policy = SlotBuildBehavior.storagePolicy(
            "com.ef50.ko", "content://saves", "content://states", true)
        assertEquals("content://saves", policy.savesRoot)
        assertEquals("content://states", policy.statesRoot)
        assertTrue(policy.shareGbaSaves)
        assertNull(SlotBuildBehavior.externalFolderRestrictionMessage("com.ef50.ko"))
    }

    @Test fun emulationLabIsStorageIsolatedFromVerifiedAndBetaSlot() {
        val policy = SlotBuildBehavior.storagePolicy(
            "com.ef50.ko.diag", "content://saves", "content://states", true)
        assertNull(policy.savesRoot)
        assertNull(policy.statesRoot)
        assertFalse(policy.shareGbaSaves)
        assertNotNull(
            SlotBuildBehavior.externalFolderRestrictionMessage("com.ef50.ko.diag"))
    }

    @Test fun multiplayerQaInstallIsAlwaysStorageIsolated() {
        val policy = SlotBuildBehavior.storagePolicy(
            "com.ef50.ko.lab", "content://saves", "content://states", true)
        assertNull(policy.savesRoot)
        assertNull(policy.statesRoot)
        assertFalse(policy.shareGbaSaves)
        assertNotNull(SlotBuildBehavior.externalFolderRestrictionMessage("com.ef50.ko.lab"))
    }
}
