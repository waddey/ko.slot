package fyi.slot.konkr

import android.view.KeyEvent
import android.view.MotionEvent
import fyi.slot.konkr.input.ConsoleAction
import fyi.slot.konkr.input.ConsoleKeyEngine
import fyi.slot.konkr.input.KeyTrigger
import fyi.slot.konkr.input.RetroButton
import fyi.slot.konkr.ui.ConsoleTheme
import fyi.slot.konkr.ui.ControllerProfile
import fyi.slot.konkr.ui.ThemeMode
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

    @Test
    fun migrates_v1_keymap_removing_legacy_ayaneo_keys_from_menu_and_pause() {
        val v1Json = """
            {
              "global": {
                "MENU": ["k:${KeyEvent.KEYCODE_BUTTON_START}", "k:753", "k:754"],
                "PAUSE_MENU": ["k:${KeyEvent.KEYCODE_BUTTON_MODE}", "k:753", "s:754"]
              }
            }
        """.trimIndent()
        val engine = ConsoleKeyEngine(null)
        engine.fromJson(v1Json)
        assertFalse(engine.globalTriggers(ConsoleAction.MENU).contains("k:753"))
        assertFalse(engine.globalTriggers(ConsoleAction.MENU).contains("k:754"))
        assertFalse(engine.globalTriggers(ConsoleAction.PAUSE_MENU).contains("k:753"))
        assertFalse(engine.globalTriggers(ConsoleAction.PAUSE_MENU).contains("s:754"))
        assertTrue(engine.globalTriggers(ConsoleAction.MENU).contains("k:${KeyEvent.KEYCODE_BUTTON_START}"))
    }

    @Test
    fun classifies_controller_profiles_accurately() {
        assertEquals(
            ControllerProfile.PLAYSTATION,
            ConsoleKeyEngine.classifyProfile("DualSense Wireless Controller", 0x054c, 0x0ce6, true),
        )
        assertEquals(
            ControllerProfile.PLAYSTATION,
            ConsoleKeyEngine.classifyProfile("Wireless Controller", 0x054c, 0x09cc, true),
        )
        assertEquals(
            ControllerProfile.XBOX,
            ConsoleKeyEngine.classifyProfile("Xbox Wireless Controller", 0x045e, 0x0b13, true),
        )
        assertEquals(
            ControllerProfile.NINTENDO,
            ConsoleKeyEngine.classifyProfile("Pro Controller", 0x057e, 0x2009, true),
        )
        assertEquals(
            ControllerProfile.NINTENDO,
            ConsoleKeyEngine.classifyProfile("Retroid Pocket Gamepad", 0x2022, 0x3002, false),
        )
        assertEquals(
            ControllerProfile.NINTENDO,
            ConsoleKeyEngine.classifyProfile("Retrogame_Joypad", 0x0000, 0x0000, true),
        )
        assertEquals(
            ControllerProfile.NINTENDO,
            ConsoleKeyEngine.classifyProfile("8BitDo Pro 2", 0x2dc8, 0x6006, true),
        )
        assertEquals(
            ControllerProfile.XBOX,
            ConsoleKeyEngine.classifyProfile("AYANEO Controller", 0x045e, 0x028e, false),
        )
        assertEquals(
            ControllerProfile.XBOX,
            ConsoleKeyEngine.classifyProfile("AYN Odin 2", 0x0000, 0x0000, false),
        )
        assertEquals(
            ControllerProfile.XBOX,
            ConsoleKeyEngine.classifyProfile("GameSir G8+", 0x3537, 0x1010, true),
        )
        assertEquals(
            ControllerProfile.XBOX,
            ConsoleKeyEngine.classifyProfile("Steam Deck", 0x28de, 0x1205, false),
        )
        assertEquals(
            ControllerProfile.XBOX,
            ConsoleKeyEngine.classifyProfile("ROG Ally Gamepad", 0x0b05, 0x1abe, false),
        )
        assertEquals(
            ControllerProfile.GENERIC,
            ConsoleKeyEngine.classifyProfile("USB HID Gamepad", 0x1234, 0x5678, true),
        )
    }

    @Test
    fun formats_vendor_and_custom_key_labels_clearly() {
        assertEquals("EXTRA 753", KeyTrigger.Key(753, 753).label())
        assertEquals("EXTRA 754", KeyTrigger.Key(0, 754).label())
        assertEquals("SCAN 812", KeyTrigger.Key(0, 812).label())
        assertEquals("KEY 320", KeyTrigger.Key(320, 0).label())
        assertEquals("F10", KeyTrigger.Key(KeyEvent.KEYCODE_F10, 0).label())
        assertEquals("BTN 13", KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_13, 0).label())
    }

    @Test
    fun theme_modes_apply_distinct_dark_amoled_and_light_palettes() {
        ConsoleTheme.applyTheme(ThemeMode.AMOLED)
        assertEquals(ThemeMode.AMOLED, ConsoleTheme.currentTheme)
        assertEquals(0xFF000000.toInt(), ConsoleTheme.bg)

        ConsoleTheme.applyTheme(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, ConsoleTheme.currentTheme)
        assertEquals(0xFFF4F6FA.toInt(), ConsoleTheme.bg)
        assertEquals(0xFF0F172A.toInt(), ConsoleTheme.ink)

        ConsoleTheme.applyTheme(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, ConsoleTheme.currentTheme)
        assertEquals(0xFF0E1014.toInt(), ConsoleTheme.bg)
    }

    @Test
    fun swap_ab_flips_confirm_and_back_in_ui_actions() {
        val engine = ConsoleKeyEngine(null)
        assertEquals(ConsoleAction.CONFIRM, engine.matchUiAction(KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_A), swapAb = false))
        assertEquals(ConsoleAction.BACK, engine.matchUiAction(KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_B), swapAb = false))
        assertEquals(ConsoleAction.BACK, engine.matchUiAction(KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_A), swapAb = true))
        assertEquals(ConsoleAction.CONFIRM, engine.matchUiAction(KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_B), swapAb = true))
    }
}
