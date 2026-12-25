package fyi.slot.konkr

import android.content.Context
import android.view.KeyEvent
import fyi.slot.konkr.ui.ConsoleStore
import fyi.slot.konkr.ui.SpaceKeyAction

/**
 * A controller key as ko.slot's menus read it, honoring A/B swap and Space-as-SELECT.
 */
internal object SlotKeys {
    /** A controller key with no action: the page ignores it. */
    const val NONE = -1

    @JvmStatic private external fun nativeMenuKey(device: Int, code: Int): Int

    fun menuCode(event: KeyEvent, context: Context? = null): Int {
        val isSpace = LowRamPrefs.isAyaneoExtraKey(event.keyCode, event) ||
            (context != null && ConsoleStore.spaceKeyTrigger(context)?.let { learned ->
                val id = fyi.slot.konkr.input.KeyTrigger.fromKeyEvent(event.keyCode, event.scanCode).id
                id == learned || (event.scanCode > 0 && "s:${event.scanCode}" == learned)
            } == true)
        val rawCode = if (isSpace && (context == null || ConsoleStore.spaceKeyAction(context) == SpaceKeyAction.SELECT)) {
            KeyEvent.KEYCODE_BUTTON_SELECT
        } else event.keyCode
        if (context != null && ConsoleStore.isSwapAb(context)) {
            if (rawCode == KeyEvent.KEYCODE_BUTTON_A) return KeyEvent.KEYCODE_BUTTON_B
            if (rawCode == KeyEvent.KEYCODE_BUTTON_B) return KeyEvent.KEYCODE_BUTTON_A
        }
        val device = event.device ?: return rawCode
        if (device.isVirtual || event.deviceId <= 0) return rawCode
        if ((event.flags and KeyEvent.FLAG_FALLBACK) != 0) return rawCode
        val dpad = rawCode == KeyEvent.KEYCODE_DPAD_UP || rawCode == KeyEvent.KEYCODE_DPAD_DOWN ||
            rawCode == KeyEvent.KEYCODE_DPAD_LEFT || rawCode == KeyEvent.KEYCODE_DPAD_RIGHT
        if (!dpad && !KeyEvent.isGamepadButton(rawCode)) return rawCode
        return try {
            nativeMenuKey(event.deviceId, rawCode)
        } catch (_: UnsatisfiedLinkError) {
            rawCode
        }
    }
}
