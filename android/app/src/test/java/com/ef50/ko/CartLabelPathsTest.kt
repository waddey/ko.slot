package com.ef50.ko

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CartLabelPathsTest {
    @Test fun matchesNativeUnsignedFnvForOpaqueUri() {
        val expected = File("/data/data/com.ef50.ko/files/Labels/dbb1dc49de8ac75d.png")
        assertEquals(expected,
            CartLabelPaths.file(File("/data/data/com.ef50.ko/files"),
                "content://roms/Pokemon.gba"))
    }

    @Test fun identicalFileNamesInDifferentFoldersDoNotShareArt() {
        val files = File("/tmp/app-files")
        assertNotEquals(
            CartLabelPaths.file(files, "content://storage/a/Pokemon.gba"),
            CartLabelPaths.file(files, "content://storage/b/Pokemon.gba"))
    }
}
