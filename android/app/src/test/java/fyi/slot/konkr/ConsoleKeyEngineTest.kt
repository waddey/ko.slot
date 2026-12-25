package fyi.slot.konkr

import android.view.KeyEvent
import android.view.MotionEvent
import fyi.slot.konkr.input.ConsoleAction
import fyi.slot.konkr.input.ConsoleKeyEngine
import fyi.slot.konkr.input.KeyTrigger
import fyi.slot.konkr.input.RetroButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsoleKeyEngineTest {
    @Test
    fun parses_and_labels_keys_scancodes_and_axes() {
        val k = KeyTrigger.parse("k:${KeyEvent.KEYCODE_BUTTON_A}")
        assertEquals(KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_A, 0), k)
        val s = KeyTrigger.parse("s:753")
        assertEquals(KeyTrigger.Key(0, 753), s)
        assertEquals("EXTRA 753", s?.label())
        val a = KeyTrigger.parse("a:${MotionEvent.AXIS_LTRIGGER}:+")
        assertEquals(KeyTrigger.Axis(MotionEvent.AXIS_LTRIGGER, true), a)
        assertEquals("L2-TRIG", a?.label())
        assertNull(KeyTrigger.parse("bogus"))
    }

    @Test
    fun round_trips_global_and_platform_bindings_json() {
        val engine = ConsoleKeyEngine(null)
        engine.setGlobalPrimary(ConsoleAction.PAUSE_MENU, KeyTrigger.Key(753, 753))
        engine.setPlatformBinding(Systems.GBA, RetroButton.A, KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_B))
        val json = engine.toJson()

        val restored = ConsoleKeyEngine(null)
        restored.fromJson(json)
        assertEquals(ConsoleAction.PAUSE_MENU, restored.matchInGameAction(KeyTrigger.Key(753, 753)))
        assertEquals(
            KeyEvent.KEYCODE_BUTTON_A,
            restored.remapForPlatform(Systems.GBA, KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_B), KeyEvent.KEYCODE_BUTTON_B),
        )
    }

    @Test
    fun all_consoles_fallback_and_presets_work() {
        val engine = ConsoleKeyEngine(null)
        assertFalse(engine.isXboxLayout(ConsoleKeyEngine.ALL_CONSOLES_SCOPE))
        engine.applyXboxSwapPreset(ConsoleKeyEngine.ALL_CONSOLES_SCOPE)
        assertTrue(engine.isXboxLayout(ConsoleKeyEngine.ALL_CONSOLES_SCOPE))
        assertEquals(
            KeyEvent.KEYCODE_BUTTON_B,
            engine.remapForPlatform(Systems.SNES, KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_A), KeyEvent.KEYCODE_BUTTON_A),
        )
        engine.applyNintendoPreset(ConsoleKeyEngine.ALL_CONSOLES_SCOPE)
        assertFalse(engine.isXboxLayout(ConsoleKeyEngine.ALL_CONSOLES_SCOPE))
        assertEquals(
            KeyEvent.KEYCODE_BUTTON_A,
            engine.remapForPlatform(Systems.SNES, KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_A), KeyEvent.KEYCODE_BUTTON_A),
        )
    }

    @Test
    fun ayaneo_extra_keys_not_in_menu_or_pause_defaults() {
        val defaults = ConsoleKeyEngine.defaultGlobalBindings()
        assertFalse(defaults[ConsoleAction.MENU]!!.contains("k:753"))
        assertFalse(defaults[ConsoleAction.MENU]!!.contains("k:754"))
        assertFalse(defaults[ConsoleAction.PAUSE_MENU]!!.contains("k:753"))
        assertFalse(defaults[ConsoleAction.PAUSE_MENU]!!.contains("k:754"))
    }
}
