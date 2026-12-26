package fyi.slot.konkr.input

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import fyi.slot.konkr.LowRamPrefs
import fyi.slot.konkr.ui.ConsoleStore
import fyi.slot.konkr.ui.ControllerProfile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Universal console key & analog trigger/stick detector, binding table, and
 * JSON persistence engine. Captures standard Android gamepad keys, D-pad,
 * hat axes, analog triggers (L2/R2/Brake/Gas), sticks (with hysteresis), and
 * vendor/custom scanCodes (Ayaneo 753/754, Anbernic F10, paddles, etc.).
 */
internal sealed class KeyTrigger {
    abstract val id: String
    abstract fun label(): String

    data class Key(val keyCode: Int, val scanCode: Int = 0) : KeyTrigger() {
        override val id: String
            get() = if (keyCode > 0) "k:$keyCode" else "s:$scanCode"

        override fun label(): String {
            if (scanCode in setOf(753, 754) || keyCode in setOf(753, 754)) {
                return "EXTRA ${if (keyCode in setOf(753, 754)) keyCode else scanCode}"
            }
            return when (keyCode) {
                0 -> "SCAN $scanCode"
                KeyEvent.KEYCODE_BUTTON_A -> "A"
                KeyEvent.KEYCODE_BUTTON_B -> "B"
                KeyEvent.KEYCODE_BUTTON_X -> "X"
                KeyEvent.KEYCODE_BUTTON_Y -> "Y"
                KeyEvent.KEYCODE_BUTTON_L1 -> "L1"
                KeyEvent.KEYCODE_BUTTON_R1 -> "R1"
                KeyEvent.KEYCODE_BUTTON_L2 -> "L2"
                KeyEvent.KEYCODE_BUTTON_R2 -> "R2"
                KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3"
                KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3"
                KeyEvent.KEYCODE_BUTTON_START -> "START"
                KeyEvent.KEYCODE_BUTTON_SELECT -> "SELECT"
                KeyEvent.KEYCODE_BUTTON_MODE -> "MODE"
                KeyEvent.KEYCODE_BUTTON_C -> "C"
                KeyEvent.KEYCODE_BUTTON_Z -> "Z"
                in KeyEvent.KEYCODE_BUTTON_1..KeyEvent.KEYCODE_BUTTON_16 ->
                    "BTN ${keyCode - KeyEvent.KEYCODE_BUTTON_1 + 1}"
                in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 ->
                    "F${keyCode - KeyEvent.KEYCODE_F1 + 1}"
                KeyEvent.KEYCODE_DPAD_UP -> "D-UP"
                KeyEvent.KEYCODE_DPAD_DOWN -> "D-DOWN"
                KeyEvent.KEYCODE_DPAD_LEFT -> "D-LEFT"
                KeyEvent.KEYCODE_DPAD_RIGHT -> "D-RIGHT"
                KeyEvent.KEYCODE_DPAD_CENTER -> "CENTER"
                KeyEvent.KEYCODE_BACK -> "BACK"
                KeyEvent.KEYCODE_ENTER -> "ENTER"
                KeyEvent.KEYCODE_MENU -> "MENU"
                KeyEvent.KEYCODE_SEARCH -> "SEARCH"
                KeyEvent.KEYCODE_VOLUME_UP -> "VOL+"
                KeyEvent.KEYCODE_VOLUME_DOWN -> "VOL-"
                else -> if (keyCode > 280) "KEY $keyCode"
                else KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_").removePrefix("BUTTON_")
            }
        }
    }

    data class Axis(val axis: Int, val positive: Boolean) : KeyTrigger() {
        override val id: String get() = "a:$axis:${if (positive) "+" else "-"}"

        override fun label(): String = when (axis) {
            MotionEvent.AXIS_HAT_X -> if (positive) "HAT-RIGHT" else "HAT-LEFT"
            MotionEvent.AXIS_HAT_Y -> if (positive) "HAT-DOWN" else "HAT-UP"
            MotionEvent.AXIS_X -> if (positive) "LS-RIGHT" else "LS-LEFT"
            MotionEvent.AXIS_Y -> if (positive) "LS-DOWN" else "LS-UP"
            MotionEvent.AXIS_Z -> if (positive) "RS-RIGHT" else "RS-LEFT"
            MotionEvent.AXIS_RZ -> if (positive) "RS-DOWN" else "RS-UP"
            MotionEvent.AXIS_LTRIGGER -> "L2-TRIG"
            MotionEvent.AXIS_RTRIGGER -> "R2-TRIG"
            MotionEvent.AXIS_BRAKE -> "BRAKE"
            MotionEvent.AXIS_GAS -> "GAS"
            else -> "${MotionEvent.axisToString(axis).removePrefix("AXIS_")}${if (positive) "+" else "-"}"
        }
    }

    companion object {
        fun parse(id: String): KeyTrigger? {
            if (id.startsWith("k:")) {
                val code = id.removePrefix("k:").toIntOrNull() ?: return null
                return Key(code, 0)
            }
            if (id.startsWith("s:")) {
                val scan = id.removePrefix("s:").toIntOrNull() ?: return null
                return Key(0, scan)
            }
            if (id.startsWith("a:")) {
                val parts = id.split(':')
                if (parts.size != 3) return null
                val axis = parts[1].toIntOrNull() ?: return null
                return Axis(axis, parts[2] == "+")
            }
            return null
        }

        fun fromKeyEvent(keyCode: Int, scanCode: Int): KeyTrigger =
            if (keyCode == 0 || keyCode > 280 || scanCode in setOf(753, 754)) {
                Key(if (keyCode > 0) keyCode else 0, scanCode)
            } else {
                Key(keyCode, 0)
            }
    }
}

internal enum class ConsoleAction(val title: String, val category: String) {
    // UI navigation & shell actions
    CONFIRM("Confirm / Play", "UI"),
    BACK("Back / Close", "UI"),
    OPTIONS("Game Options", "UI"),
    FAVORITE("Toggle Favorite", "UI"),
    PREV_PLATFORM("Previous Platform", "UI"),
    NEXT_PLATFORM("Next Platform", "UI"),
    SEARCH("Quick Search", "UI"),
    LETTER_JUMP("A–Z Letter Jump", "UI"),
    MENU("Open Settings Menu", "UI"),
    // In-game hotkeys
    PAUSE_MENU("In-Game Menu", "In-Game"),
    EXIT_GAME("Save & Exit Game", "In-Game"),
    QUICK_SAVE("Quick Save (Native)", "In-Game"),
    QUICK_LOAD("Quick Load (Native)", "In-Game"),
    FAST_FORWARD("Fast Forward", "In-Game"),
    REWIND("Rewind", "In-Game"),
}

internal enum class RetroButton(val title: String, val androidCode: Int) {
    A("A Button", KeyEvent.KEYCODE_BUTTON_A),
    B("B Button", KeyEvent.KEYCODE_BUTTON_B),
    X("X Button", KeyEvent.KEYCODE_BUTTON_X),
    Y("Y Button", KeyEvent.KEYCODE_BUTTON_Y),
    L1("L1 / L Shoulder", KeyEvent.KEYCODE_BUTTON_L1),
    R1("R1 / R Shoulder", KeyEvent.KEYCODE_BUTTON_R1),
    L2("L2 Trigger", KeyEvent.KEYCODE_BUTTON_L2),
    R2("R2 Trigger", KeyEvent.KEYCODE_BUTTON_R2),
    START("Start", KeyEvent.KEYCODE_BUTTON_START),
    SELECT("Select", KeyEvent.KEYCODE_BUTTON_SELECT),
    L3("L3 (Left Stick)", KeyEvent.KEYCODE_BUTTON_THUMBL),
    R3("R3 (Right Stick)", KeyEvent.KEYCODE_BUTTON_THUMBR),
    UP("D-Pad Up", KeyEvent.KEYCODE_DPAD_UP),
    DOWN("D-Pad Down", KeyEvent.KEYCODE_DPAD_DOWN),
    LEFT("D-Pad Left", KeyEvent.KEYCODE_DPAD_LEFT),
    RIGHT("D-Pad Right", KeyEvent.KEYCODE_DPAD_RIGHT),
}

internal data class ConnectedController(
    val id: Int,
    val name: String,
    val vidPid: String,
    val external: Boolean,
    val hasSticks: Boolean,
    val hasTriggers: Boolean,
    val hasBackButtons: Boolean,
    val detectedProfile: ControllerProfile = ControllerProfile.GENERIC,
)

internal data class CapturedInput(
    val trigger: KeyTrigger,
    val keyCode: Int,
    val scanCode: Int,
    val deviceId: Int,
    val deviceName: String,
    val pressed: Boolean,
)

internal class ConsoleKeyEngine(private val filesDir: File? = null) {
    companion object {
        const val KEYMAP_FILE = "console_keymap.json"
        const val GLOBAL_SCOPE = "GLOBAL"
        const val ALL_CONSOLES_SCOPE = "ALL_CONSOLES"
        private const val PRESS_THRESHOLD = 0.42f
        private const val CAPTURE_STICK_THRESHOLD = 0.72f
        private const val RELEASE_THRESHOLD = 0.24f
        private const val KEYMAP_SCHEMA_VERSION = 2

        private val NOISE_DEVICE_TOKENS = listOf(
            "motion sensor", "touchpad", "imu", "accdet", "mtk-kpd", "mtk-tpd",
            "hyn_ts", "consumer control", "fingerprint", "gpio-keys", "headset",
        )

        fun classifyProfile(name: String, vendorId: Int, productId: Int, external: Boolean): ControllerProfile {
            val lower = name.lowercase()
            if (vendorId == 0x054c || lower.contains("dualsense") || lower.contains("dualshock") ||
                lower.contains("playstation") || lower.contains("ps4") || lower.contains("ps5") ||
                lower.contains("ps3") || lower.contains("sixaxis") ||
                (lower.contains("wireless controller") && !lower.contains("xbox") && vendorId != 0x045e)
            ) return ControllerProfile.PLAYSTATION
            if (vendorId == 0x057e || vendorId == 0x2dc8 || vendorId == 0x2022 ||
                lower.contains("nintendo") || lower.contains("pro controller") ||
                lower.contains("joy-con") || lower.contains("switch") ||
                lower.contains("retroid") || lower.contains("anbernic") ||
                lower.contains("retrogame_joypad") || lower.contains("powkiddy") ||
                lower.contains("trimui") || lower.contains("miyoo") || lower.contains("moorechip") ||
                lower.contains("rg35") || lower.contains("rg40") || lower.contains("rg55") ||
                lower.contains("rg cube") || lower.contains("rg arc") ||
                lower.contains("rg28") || lower.contains("rg50")
            ) return ControllerProfile.NINTENDO
            if (vendorId == 0x045e || vendorId == 0x3537 || vendorId == 0x358a ||
                vendorId == 0x1532 || vendorId == 0x046d || vendorId == 0x28de ||
                vendorId == 0x0b05 || vendorId == 0x17ef ||
                lower.contains("xbox") || lower.contains("x-box") || lower.contains("xinput") ||
                lower.contains("ayaneo") || lower.contains("konkr") || lower.contains("pocket air") ||
                lower.contains("pocket s") || lower.contains("pocket dmg") ||
                lower.contains("pocket micro") || lower.contains("pocket evo") ||
                lower.contains("odin") || lower.contains("ayn") || lower.contains("gpd") ||
                lower.contains("abxylute") || lower.contains("flydigi") ||
                lower.contains("gulikit") || lower.contains("kingkong") ||
                lower.contains("kishi") || lower.contains("gamesir") ||
                lower.contains("backbone") || lower.contains("steam") ||
                lower.contains("rog") || lower.contains("legion")
            ) return ControllerProfile.XBOX
            val mfr = Build.MANUFACTURER.orEmpty()
            val model = Build.MODEL.orEmpty()
            if (!external) {
                val host = "$mfr $model".lowercase()
                if (host.contains("retroid") || host.contains("anbernic") ||
                    host.contains("powkiddy") || host.contains("trimui") ||
                    host.contains("miyoo") || host.contains("moorechip")
                ) return ControllerProfile.NINTENDO
                if (host.contains("ayaneo") || host.contains("ayn") || host.contains("gpd") ||
                    host.contains("asus") || host.contains("lenovo") || host.contains("logitech") ||
                    host.contains("abxylute") || host.contains("razer")
                ) return ControllerProfile.XBOX
            }
            return ControllerProfile.GENERIC
        }

        fun detectHardwareProfile(): ControllerProfile {
            val pads = try { connectedControllers() } catch (_: Throwable) { emptyList() }
            val chosen = pads.firstOrNull { it.external && it.detectedProfile != ControllerProfile.GENERIC }
                ?: pads.firstOrNull { it.detectedProfile != ControllerProfile.GENERIC }
                ?: pads.firstOrNull()
            if (chosen != null && chosen.detectedProfile != ControllerProfile.GENERIC) {
                return chosen.detectedProfile
            }
            val host = "${Build.MANUFACTURER.orEmpty()} ${Build.MODEL.orEmpty()}".lowercase()
            return when {
                host.contains("retroid") || host.contains("anbernic") ||
                    host.contains("powkiddy") || host.contains("trimui") ||
                    host.contains("miyoo") || host.contains("moorechip") -> ControllerProfile.NINTENDO
                host.contains("ayaneo") || host.contains("ayn") || host.contains("gpd") ||
                    host.contains("asus") || host.contains("lenovo") || host.contains("logitech") ||
                    host.contains("abxylute") || host.contains("razer") -> ControllerProfile.XBOX
                else -> ControllerProfile.GENERIC
            }
        }

        val TRACKED_AXES = intArrayOf(
            MotionEvent.AXIS_HAT_X,
            MotionEvent.AXIS_HAT_Y,
            MotionEvent.AXIS_X,
            MotionEvent.AXIS_Y,
            MotionEvent.AXIS_Z,
            MotionEvent.AXIS_RZ,
            MotionEvent.AXIS_LTRIGGER,
            MotionEvent.AXIS_RTRIGGER,
            MotionEvent.AXIS_BRAKE,
            MotionEvent.AXIS_GAS,
        )

        val TRIGGER_AXES = setOf(
            MotionEvent.AXIS_LTRIGGER,
            MotionEvent.AXIS_RTRIGGER,
            MotionEvent.AXIS_BRAKE,
            MotionEvent.AXIS_GAS,
        )

        fun defaultGlobalBindings(): LinkedHashMap<ConsoleAction, MutableList<String>> = linkedMapOf(
            ConsoleAction.CONFIRM to mutableListOf("k:${KeyEvent.KEYCODE_BUTTON_A}", "k:${KeyEvent.KEYCODE_ENTER}", "k:${KeyEvent.KEYCODE_DPAD_CENTER}"),
            ConsoleAction.BACK to mutableListOf("k:${KeyEvent.KEYCODE_BUTTON_B}", "k:${KeyEvent.KEYCODE_BACK}"),
            ConsoleAction.OPTIONS to mutableListOf("k:${KeyEvent.KEYCODE_BUTTON_X}"),
            ConsoleAction.FAVORITE to mutableListOf("k:${KeyEvent.KEYCODE_BUTTON_Y}"),
            ConsoleAction.PREV_PLATFORM to mutableListOf("k:${KeyEvent.KEYCODE_BUTTON_L1}"),
            ConsoleAction.NEXT_PLATFORM to mutableListOf("k:${KeyEvent.KEYCODE_BUTTON_R1}"),
            ConsoleAction.SEARCH to mutableListOf("k:${KeyEvent.KEYCODE_BUTTON_L2}", "a:${MotionEvent.AXIS_LTRIGGER}:+"),
            ConsoleAction.LETTER_JUMP to mutableListOf("k:${KeyEvent.KEYCODE_BUTTON_R2}", "a:${MotionEvent.AXIS_RTRIGGER}:+"),
            ConsoleAction.MENU to mutableListOf("k:${KeyEvent.KEYCODE_BUTTON_START}", "k:${KeyEvent.KEYCODE_BUTTON_MODE}"),
            ConsoleAction.PAUSE_MENU to mutableListOf("k:${KeyEvent.KEYCODE_BUTTON_MODE}"),
            ConsoleAction.EXIT_GAME to mutableListOf(),
            ConsoleAction.QUICK_SAVE to mutableListOf(),
            ConsoleAction.QUICK_LOAD to mutableListOf(),
            ConsoleAction.FAST_FORWARD to mutableListOf("k:${KeyEvent.KEYCODE_BUTTON_R2}", "a:${MotionEvent.AXIS_RTRIGGER}:+"),
            ConsoleAction.REWIND to mutableListOf("k:${KeyEvent.KEYCODE_BUTTON_L2}", "a:${MotionEvent.AXIS_LTRIGGER}:+"),
        )

        fun connectedControllers(): List<ConnectedController> {
            val out = ArrayList<ConnectedController>()
            for (id in InputDevice.getDeviceIds()) {
                val d = InputDevice.getDevice(id) ?: continue
                if (d.isVirtual || id <= 0) continue
                val devName = d.name.orEmpty()
                val lowerName = devName.lowercase()
                if (NOISE_DEVICE_TOKENS.any { lowerName.contains(it) }) continue
                val src = d.sources
                val isGamepad = (src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
                val isJoystickWithAxes = (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK &&
                    (d.getMotionRange(MotionEvent.AXIS_X) != null || d.getMotionRange(MotionEvent.AXIS_Y) != null)
                val hasFaceKeys = runCatching {
                    d.hasKeys(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B).any { it }
                }.getOrDefault(false)
                if (lowerName.contains("uinput") && !isGamepad && !hasFaceKeys) continue
                if (!isGamepad && !isJoystickWithAxes && !hasFaceKeys) continue
                val hasSticks = d.getMotionRange(MotionEvent.AXIS_X) != null && d.getMotionRange(MotionEvent.AXIS_Y) != null
                val hasTriggers = d.getMotionRange(MotionEvent.AXIS_LTRIGGER) != null || d.getMotionRange(MotionEvent.AXIS_BRAKE) != null
                val hasBack = runCatching {
                    d.hasKeys(KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1).all { it }
                }.getOrDefault(false)
                val profile = classifyProfile(devName, d.vendorId, d.productId, d.isExternal)
                out.add(
                    ConnectedController(
                        id = id,
                        name = devName.ifBlank { "Controller" },
                        vidPid = "%04x:%04x".format(d.vendorId, d.productId),
                        external = d.isExternal,
                        hasSticks = hasSticks,
                        hasTriggers = hasTriggers,
                        hasBackButtons = hasBack,
                        detectedProfile = profile,
                    )
                )
            }
            return out
        }

        fun formatTriggerList(ids: List<String>): String =
            if (ids.isEmpty()) "Unbound"
            else ids.mapNotNull { KeyTrigger.parse(it)?.label() }.distinct().joinToString(" · ")
    }

    // Global UI + hotkey bindings: ConsoleAction -> list of KeyTrigger.id
    val globalBindings: LinkedHashMap<ConsoleAction, MutableList<String>> = defaultGlobalBindings()

    // Per-platform retro core remaps: platform -> (triggerId -> target Android KEYCODE_*)
    val platformBindings: LinkedHashMap<String, LinkedHashMap<String, Int>> = linkedMapOf()

    // Optional live capture listener used by KeyMapperOverlay
    @Volatile
    var captureListener: ((CapturedInput) -> Unit)? = null

    // Hysteresis state per (deviceId, axisId) for clean analog -> digital edges
    private val axisState = HashMap<Long, Int>()
    @Volatile
    private var lastAxisDpadAt: Long = 0L
    @Volatile
    private var lastDigitalTriggerAt: Long = 0L
    @Volatile
    private var lastAnalogTriggerAt: Long = 0L

    fun isRecentAxisDpad(): Boolean = (SystemClock.uptimeMillis() - lastAxisDpadAt) < 140L

    /** Matches built-in extra keys (753/754) OR any custom keys learned in Settings. */
    fun isSpaceOrExtraKey(context: Context, keyCode: Int, event: KeyEvent): Boolean {
        if (LowRamPrefs.isAyaneoExtraKey(keyCode, event)) return true
        val learned = ConsoleStore.extraKeyTriggers(context)
        if (learned.isEmpty()) return false
        val id = KeyTrigger.fromKeyEvent(keyCode, event.scanCode).id
        return id in learned || (event.scanCode > 0 && "s:${event.scanCode}" in learned)
    }

    /** Human-readable description of what ko.slot currently maps [trigger] to. */
    fun describeMapping(context: Context, trigger: KeyTrigger): String {
        val learned = ConsoleStore.extraKeyTriggers(context)
        val isExtra = trigger.id in learned ||
            (trigger is KeyTrigger.Key && (trigger.keyCode in setOf(753, 754) || trigger.scanCode in setOf(753, 754)))
        if (isExtra) {
            return "Extra Key → ${ConsoleStore.spaceKeyAction(context).label}"
        }
        val swap = ConsoleStore.isSwapAb(context)
        val ui = matchUiAction(trigger, swapAb = swap)
        if (ui != null) return "Home: ${ui.title}"
        val game = matchInGameAction(trigger)
        if (game != null) return "In-Game: ${game.title}"
        val mapped = platformBindings[ALL_CONSOLES_SCOPE]?.get(trigger.id)
        if (mapped != null) {
            val btn = RetroButton.entries.firstOrNull { it.androidCode == mapped }?.title ?: "Key $mapped"
            return "Game: $btn"
        }
        return "Unmapped"
    }

    init {
        load()
    }

    fun globalTriggers(action: ConsoleAction): List<String> = globalBindings[action].orEmpty()

    fun setGlobalPrimary(action: ConsoleAction, trigger: KeyTrigger) {
        val list = globalBindings.getOrPut(action) { mutableListOf() }
        // Remove conflicting trigger from same action category if needed
        if (action.category == "UI") {
            for ((other, otherList) in globalBindings) {
                if (other != action && other.category == "UI") {
                    otherList.remove(trigger.id)
                }
            }
        }
        list.remove(trigger.id)
        list.add(0, trigger.id)
        save()
    }

    fun clearGlobal(action: ConsoleAction) {
        globalBindings[action]?.clear()
        save()
    }

    fun platformTriggerFor(platform: String, button: RetroButton): String? =
        platformBindings[platform]?.entries?.firstOrNull { it.value == button.androidCode }?.key

    fun setPlatformBinding(platform: String, button: RetroButton, trigger: KeyTrigger) {
        val map = platformBindings.getOrPut(platform) { linkedMapOf() }
        map.entries.removeAll { it.value == button.androidCode || it.key == trigger.id }
        map[trigger.id] = button.androidCode
        save()
    }

    fun clearPlatformButton(platform: String, button: RetroButton) {
        platformBindings[platform]?.entries?.removeAll { it.value == button.androidCode }
        if (platformBindings[platform]?.isEmpty() == true) platformBindings.remove(platform)
        save()
    }

    fun resetScope(scope: String) {
        if (scope == GLOBAL_SCOPE) {
            globalBindings.clear()
            globalBindings.putAll(defaultGlobalBindings())
        } else {
            platformBindings.remove(scope)
        }
        save()
    }

    fun applyXboxSwapPreset(scope: String) {
        if (scope == GLOBAL_SCOPE) {
            setGlobalPrimary(ConsoleAction.CONFIRM, KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_B))
            setGlobalPrimary(ConsoleAction.BACK, KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_A))
            setGlobalPrimary(ConsoleAction.OPTIONS, KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_Y))
            setGlobalPrimary(ConsoleAction.FAVORITE, KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_X))
        } else {
            val map = platformBindings.getOrPut(scope) { linkedMapOf() }
            map["k:${KeyEvent.KEYCODE_BUTTON_A}"] = KeyEvent.KEYCODE_BUTTON_B
            map["k:${KeyEvent.KEYCODE_BUTTON_B}"] = KeyEvent.KEYCODE_BUTTON_A
            map["k:${KeyEvent.KEYCODE_BUTTON_X}"] = KeyEvent.KEYCODE_BUTTON_Y
            map["k:${KeyEvent.KEYCODE_BUTTON_Y}"] = KeyEvent.KEYCODE_BUTTON_X
            save()
        }
    }

    fun applyNintendoPreset(scope: String) {
        if (scope == GLOBAL_SCOPE) {
            setGlobalPrimary(ConsoleAction.CONFIRM, KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_A))
            setGlobalPrimary(ConsoleAction.BACK, KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_B))
            setGlobalPrimary(ConsoleAction.OPTIONS, KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_X))
            setGlobalPrimary(ConsoleAction.FAVORITE, KeyTrigger.Key(KeyEvent.KEYCODE_BUTTON_Y))
        } else {
            platformBindings[scope]?.let { map ->
                map.remove("k:${KeyEvent.KEYCODE_BUTTON_A}")
                map.remove("k:${KeyEvent.KEYCODE_BUTTON_B}")
                map.remove("k:${KeyEvent.KEYCODE_BUTTON_X}")
                map.remove("k:${KeyEvent.KEYCODE_BUTTON_Y}")
                if (map.isEmpty()) platformBindings.remove(scope)
            }
            save()
        }
    }

    fun isXboxLayout(scope: String): Boolean {
        val map = platformBindings[scope] ?: return false
        return map["k:${KeyEvent.KEYCODE_BUTTON_A}"] == KeyEvent.KEYCODE_BUTTON_B &&
            map["k:${KeyEvent.KEYCODE_BUTTON_B}"] == KeyEvent.KEYCODE_BUTTON_A
    }

    fun matchUiAction(trigger: KeyTrigger, swapAb: Boolean = false): ConsoleAction? {
        for ((action, ids) in globalBindings) {
            if (action.category != "UI") continue
            if (trigger.id in ids) {
                return if (swapAb) {
                    when (action) {
                        ConsoleAction.CONFIRM -> ConsoleAction.BACK
                        ConsoleAction.BACK -> ConsoleAction.CONFIRM
                        else -> action
                    }
                } else action
            }
        }
        return null
    }

    fun matchInGameAction(trigger: KeyTrigger): ConsoleAction? {
        for ((action, ids) in globalBindings) {
            if (action.category != "In-Game") continue
            if (trigger.id in ids) return action
        }
        return null
    }

    fun remapForPlatform(platform: String?, trigger: KeyTrigger, fallbackKeyCode: Int): Int {
        if (platform != null) {
            platformBindings[platform]?.get(trigger.id)?.let { return it }
            platformBindings[ALL_CONSOLES_SCOPE]?.get(trigger.id)?.let { return it }
        }
        // Universal trigger-to-button fallback for analog triggers
        if (trigger is KeyTrigger.Axis) {
            return when (trigger.axis) {
                MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE -> KeyEvent.KEYCODE_BUTTON_L2
                MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS -> KeyEvent.KEYCODE_BUTTON_R2
                MotionEvent.AXIS_HAT_X -> if (trigger.positive) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
                MotionEvent.AXIS_HAT_Y -> if (trigger.positive) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_UP
                MotionEvent.AXIS_X -> if (trigger.positive) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
                MotionEvent.AXIS_Y -> if (trigger.positive) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_UP
                else -> fallbackKeyCode
            }
        }
        return fallbackKeyCode
    }

    /** Process a raw KeyEvent and return true if live capture consumed it. */
    fun captureKeyEvent(event: KeyEvent): Boolean {
        val listener = captureListener ?: return false
        if (event.repeatCount > 0) return true
        val now = SystemClock.uptimeMillis()
        if ((event.keyCode == KeyEvent.KEYCODE_BUTTON_L2 || event.keyCode == KeyEvent.KEYCODE_BUTTON_R2)) {
            if (now - lastAnalogTriggerAt < 90L) return true
            lastDigitalTriggerAt = now
        }
        if ((event.flags and KeyEvent.FLAG_FALLBACK) != 0 &&
            event.keyCode in setOf(
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            ) && isRecentAxisDpad()
        ) {
            return true
        }
        val pressed = event.action == KeyEvent.ACTION_DOWN
        val trigger = KeyTrigger.fromKeyEvent(event.keyCode, event.scanCode)
        val deviceName = event.device?.name ?: "Built-in"
        listener(CapturedInput(trigger, event.keyCode, event.scanCode, event.deviceId, deviceName, pressed))
        return true
    }

    /**
     * Convert analog MotionEvent axes into clean digital edge transitions using hysteresis.
     * Works for HAT D-pad, left/right sticks, and L2/R2/Brake/Gas analog triggers.
     */
    fun extractAxisEdges(event: MotionEvent): List<Pair<KeyTrigger.Axis, Boolean>> {
        val edges = ArrayList<Pair<KeyTrigger.Axis, Boolean>>(4)
        val deviceId = event.deviceId
        val device = event.device ?: return edges
        val capturing = captureListener != null
        val now = SystemClock.uptimeMillis()
        for (axis in TRACKED_AXES) {
            if (device.getMotionRange(axis) == null) continue
            val value = event.getAxisValue(axis)
            val key = (deviceId.toLong() shl 32) or (axis.toLong() and 0xffffffffL)
            val prev = axisState[key] ?: 0
            val isStick = axis == MotionEvent.AXIS_X || axis == MotionEvent.AXIS_Y ||
                axis == MotionEvent.AXIS_Z || axis == MotionEvent.AXIS_RZ
            val threshold = if (capturing && isStick) CAPTURE_STICK_THRESHOLD else PRESS_THRESHOLD
            val next = if (axis in TRIGGER_AXES) {
                when {
                    prev == 0 && value >= threshold -> 1
                    prev == 1 && value <= RELEASE_THRESHOLD -> 0
                    else -> prev
                }
            } else {
                when {
                    value >= threshold -> 1
                    value <= -threshold -> -1
                    kotlin.math.abs(value) <= RELEASE_THRESHOLD -> 0
                    else -> prev
                }
            }
            if (next != prev) {
                axisState[key] = next
                if (axis in TRIGGER_AXES) {
                    if (now - lastDigitalTriggerAt < 90L) continue
                    lastAnalogTriggerAt = now
                }
                if (axis == MotionEvent.AXIS_HAT_X || axis == MotionEvent.AXIS_HAT_Y ||
                    axis == MotionEvent.AXIS_X || axis == MotionEvent.AXIS_Y
                ) {
                    lastAxisDpadAt = now
                }
                if (prev == 1) edges.add(KeyTrigger.Axis(axis, true) to false)
                if (prev == -1) edges.add(KeyTrigger.Axis(axis, false) to false)
                if (next == 1) edges.add(KeyTrigger.Axis(axis, true) to true)
                if (next == -1) edges.add(KeyTrigger.Axis(axis, false) to true)
            }
        }
        return edges
    }

    fun toJson(): String {
        val root = JSONObject()
        root.put("version", KEYMAP_SCHEMA_VERSION)
        val globalObj = JSONObject()
        for ((action, ids) in globalBindings) {
            val arr = JSONArray()
            ids.forEach { arr.put(it) }
            globalObj.put(action.name, arr)
        }
        root.put("global", globalObj)

        val platObj = JSONObject()
        for ((plat, map) in platformBindings) {
            val pObj = JSONObject()
            for ((trig, code) in map) pObj.put(trig, code)
            platObj.put(plat, pObj)
        }
        root.put("platforms", platObj)
        return root.toString(2)
    }

    fun fromJson(json: String) {
        val root = JSONObject(json)
        val version = root.optInt("version", 1)
        root.optJSONObject("global")?.let { g ->
            for (action in ConsoleAction.entries) {
                val arr = g.optJSONArray(action.name) ?: continue
                val list = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i)
                    if (KeyTrigger.parse(id) != null) list.add(id)
                }
                // Migrate v1 -> v2: remove legacy hardcoded Ayaneo 753/754 from MENU/PAUSE_MENU
                // so the Space key consistently acts as SELECT (or the user's chosen Space action).
                if (version < 2 && (action == ConsoleAction.MENU || action == ConsoleAction.PAUSE_MENU)) {
                    list.remove("k:753")
                    list.remove("k:754")
                    list.remove("s:753")
                    list.remove("s:754")
                }
                globalBindings[action] = list
            }
        }
        platformBindings.clear()
        root.optJSONObject("platforms")?.let { p ->
            val keys = p.keys()
            while (keys.hasNext()) {
                val plat = keys.next()
                val obj = p.optJSONObject(plat) ?: continue
                val map = linkedMapOf<String, Int>()
                val tk = obj.keys()
                while (tk.hasNext()) {
                    val trig = tk.next()
                    if (KeyTrigger.parse(trig) != null) {
                        map[trig] = obj.optInt(trig)
                    }
                }
                if (map.isNotEmpty()) platformBindings[plat] = map
            }
        }
    }

    private fun load() {
        val dir = filesDir ?: return
        val file = File(dir, KEYMAP_FILE)
        if (!file.isFile) return
        runCatching { fromJson(file.readText(Charsets.UTF_8)) }
    }

    fun save() {
        val dir = filesDir ?: return
        runCatching {
            dir.mkdirs()
            val target = File(dir, KEYMAP_FILE)
            val tmp = File(dir, "$KEYMAP_FILE.tmp")
            tmp.writeText(toJson(), Charsets.UTF_8)
            tmp.renameTo(target)
        }
    }
}
