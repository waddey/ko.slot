package com.ef50.ko

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The production behavior must never remap hardware input or mask saved folders. */
class SlotBuildBehaviorReleaseTest {
    @Test fun konKrSavesAndShareSavesRemainUnchanged() {
        val policy = SlotBuildBehavior.storagePolicy(
            "com.ef50.ko", "content://saves", "content://states", true)
        assertEquals("content://saves", policy.savesRoot)
        assertEquals("content://states", policy.statesRoot)
        assertTrue(policy.shareGbaSaves)
        assertNull(SlotBuildBehavior.externalFolderRestrictionMessage("com.ef50.ko"))
    }

    @Test fun releaseBuildContainsNoAlternateLabBehavior() {
        val policy = SlotBuildBehavior.storagePolicy(
            "com.ef50.ko.lab", "content://saves", "content://states", true)
        assertEquals("content://saves", policy.savesRoot)
        assertEquals("content://states", policy.statesRoot)
        assertTrue(policy.shareGbaSaves)
        assertNull(SlotBuildBehavior.externalFolderRestrictionMessage("com.ef50.ko.lab"))
        assertNull(SlotBuildBehavior.emulatorButton(54))
    }
}
