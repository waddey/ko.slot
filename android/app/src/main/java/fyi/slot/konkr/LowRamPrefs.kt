package fyi.slot.konkr

import android.view.KeyEvent

/**
 * Shared low-RAM, compact label, and Ayaneo extra-key preferences mirrored
 * from native Settings via MainActivity.nativeLowRamOptions().
 */
internal object LowRamPrefs {
    const val TIER_FULL = 0
    const val TIER_BALANCED = 1
    const val TIER_ULTRA = 2

    const val EXTRA_KEYS_SLOT_CAP = 0
    const val EXTRA_KEYS_EJECT = 1
    const val EXTRA_KEYS_OFF = 2

    @Volatile
    var packed: Int = 0

    val tier: Int get() = packed and 3
    val compactLabels: Boolean get() = (packed and 4) != 0
    val extraKeysMode: Int get() = (packed ushr 3) and 3

    fun isAyaneoExtraKey(keyCode: Int, event: KeyEvent): Boolean =
        keyCode == 753 || keyCode == 754 || event.scanCode == 753 || event.scanCode == 754
}
