package fyi.slot.konkr.ui

import android.content.Context
import fyi.slot.konkr.GameKeys
import fyi.slot.konkr.input.ConsoleKeyEngine
import org.json.JSONArray
import java.io.File
import java.util.Locale

internal enum class ThemeMode(val label: String) {
    DARK("Dark"),
    AMOLED("AMOLED Black"),
    LIGHT("Light"),
}

internal enum class BatteryDisplayMode(val label: String) {
    BOTH("Icon + %"),
    ICON("Icon Only"),
    PERCENT("Percentage Only"),
    HIDDEN("Hidden"),
}

internal enum class ControllerProfile(val label: String, val shortLabel: String) {
    AUTO("Auto-Detect", "AUTO"),
    XBOX("Xbox / PC (A·B·X·Y)", "XBOX"),
    NINTENDO("Nintendo (B·A·Y·X)", "NINTENDO"),
    PLAYSTATION("PlayStation (✕·○·□·△)", "PS4/PS5"),
    GENERIC("Generic Handheld", "GENERIC"),
}

internal enum class SpaceKeyAction(val label: String) {
    SELECT("SELECT (Default)"),
    PAUSE_MENU("In-Game Pause Menu"),
    SETTINGS("Home Settings"),
    SEARCH("Quick Search"),
    EXIT_GAME("Save & Exit"),
    DISABLED("Disabled"),
}

/**
 * Shared persistence bridge between ko.slot's Kotlin console UI and Slot's existing
 * data files (favorites, recents, hidden platforms, scale, controller profile, Space key & haptics).
 */
internal object ConsoleStore {
    private const val UI_PREFS = "slot-modern-ui"
    private const val KEY_MODERN_UI = "modern_ui_enabled"
    private const val KEY_HAPTIC_NAV = "haptic_nav"
    private const val KEY_SWAP_AB = "menu_swap_ab"
    private const val KEY_UI_SCALE_STEP = "ui_scale_step"
    private const val KEY_CONTROLLER_PROFILE = "controller_profile"
    private const val KEY_SPACE_KEY_ACTION = "space_key_action"
    private const val KEY_SPACE_KEY_TRIGGER = "space_key_trigger"
    private const val KEY_EXTRA_KEY_TRIGGERS = "extra_key_triggers"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_KID_SAFE_MODE = "kid_safe_mode"
    private const val KEY_BATTERY_DISPLAY_MODE = "battery_display_mode"
    private const val KEY_SHOW_WIFI_ICON = "show_wifi_icon"
    private const val KEY_SHOW_BT_ICON = "show_bt_icon"

    private const val FAVORITES_FILE = "konkr-favorites.json"
    private const val RECENTS_FILE = "konkr-recents.json"

    private val SCALE_FACTORS = floatArrayOf(0.85f, 1.0f, 1.15f, 1.30f)
    private val SCALE_LABELS = arrayOf("Compact (85%)", "Standard (100%)", "Large (115%)", "Extra Large (130%)")

    fun isModernUiEnabled(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = true

    fun setModernUiEnabled(@Suppress("UNUSED_PARAMETER") context: Context, @Suppress("UNUSED_PARAMETER") enabled: Boolean) {
        // Classic Cartridge UI has been retired; slot. Lite always runs the pure-Kotlin UI.
    }

    fun isHapticEnabled(context: Context): Boolean =
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).getBoolean(KEY_HAPTIC_NAV, true)

    fun setHapticEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_HAPTIC_NAV, enabled).apply()
    }

    fun isSwapAb(context: Context): Boolean =
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SWAP_AB, false)

    fun setSwapAb(context: Context, swap: Boolean) {
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_SWAP_AB, swap).apply()
    }

    fun uiScaleStep(context: Context): Int =
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_UI_SCALE_STEP, 1)
            .coerceIn(0, SCALE_FACTORS.lastIndex)

    fun setUiScaleStep(context: Context, step: Int) {
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_UI_SCALE_STEP, step.coerceIn(0, SCALE_FACTORS.lastIndex)).apply()
    }

    fun uiScaleFloat(context: Context): Float = SCALE_FACTORS[uiScaleStep(context)]
    fun uiScaleLabel(step: Int): String = SCALE_LABELS[step.coerceIn(0, SCALE_LABELS.lastIndex)]
    fun uiScaleStepCount(): Int = SCALE_FACTORS.size

    fun controllerProfile(context: Context): ControllerProfile {
        val raw = context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CONTROLLER_PROFILE, ControllerProfile.AUTO.name)
        if (raw == "AYANEO") return ControllerProfile.XBOX
        return ControllerProfile.entries.firstOrNull { it.name == raw } ?: ControllerProfile.AUTO
    }

    fun setControllerProfile(context: Context, profile: ControllerProfile) {
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_CONTROLLER_PROFILE, profile.name).apply()
    }

    fun effectiveProfile(context: Context): ControllerProfile {
        val selected = controllerProfile(context)
        return if (selected == ControllerProfile.AUTO) {
            ConsoleKeyEngine.detectHardwareProfile()
        } else selected
    }

    fun spaceKeyAction(context: Context): SpaceKeyAction {
        val raw = context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SPACE_KEY_ACTION, SpaceKeyAction.SELECT.name)
        return SpaceKeyAction.entries.firstOrNull { it.name == raw } ?: SpaceKeyAction.SELECT
    }

    fun setSpaceKeyAction(context: Context, action: SpaceKeyAction) {
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_SPACE_KEY_ACTION, action.name).apply()
    }

    fun spaceKeyTrigger(context: Context): String? =
        extraKeyTriggers(context).firstOrNull()

    fun setSpaceKeyTrigger(context: Context, triggerId: String?) {
        if (triggerId.isNullOrBlank()) clearExtraKeyTriggers(context)
        else {
            val prefs = context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
            prefs.edit()
                .remove(KEY_SPACE_KEY_TRIGGER)
                .putStringSet(KEY_EXTRA_KEY_TRIGGERS, setOf(triggerId))
                .apply()
        }
    }

    fun extraKeyTriggers(context: Context): LinkedHashSet<String> {
        val prefs = context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
        val out = LinkedHashSet<String>()
        prefs.getStringSet(KEY_EXTRA_KEY_TRIGGERS, null)?.forEach {
            if (!it.isNullOrBlank()) out.add(it)
        }
        val legacy = prefs.getString(KEY_SPACE_KEY_TRIGGER, null)
        if (!legacy.isNullOrBlank()) out.add(legacy)
        return out
    }

    fun addExtraKeyTrigger(context: Context, triggerId: String) {
        if (triggerId.isBlank()) return
        val next = extraKeyTriggers(context)
        next.add(triggerId)
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_SPACE_KEY_TRIGGER)
            .putStringSet(KEY_EXTRA_KEY_TRIGGERS, next)
            .apply()
    }

    fun clearExtraKeyTriggers(context: Context) {
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_SPACE_KEY_TRIGGER)
            .remove(KEY_EXTRA_KEY_TRIGGERS)
            .apply()
    }

    fun themeMode(context: Context): ThemeMode {
        val raw = context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_THEME_MODE, ThemeMode.DARK.name)
        return ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.DARK
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun isKidSafeMode(context: Context): Boolean =
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).getBoolean(KEY_KID_SAFE_MODE, false)

    fun setKidSafeMode(context: Context, enabled: Boolean) {
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_KID_SAFE_MODE, enabled).apply()
    }

    fun batteryDisplayMode(context: Context): BatteryDisplayMode {
        val raw = context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_BATTERY_DISPLAY_MODE, BatteryDisplayMode.BOTH.name)
        return BatteryDisplayMode.entries.firstOrNull { it.name == raw } ?: BatteryDisplayMode.BOTH
    }

    fun setBatteryDisplayMode(context: Context, mode: BatteryDisplayMode) {
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_BATTERY_DISPLAY_MODE, mode.name).apply()
    }

    fun showWifiIcon(context: Context): Boolean =
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SHOW_WIFI_ICON, true)

    fun setShowWifiIcon(context: Context, show: Boolean) {
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_SHOW_WIFI_ICON, show).apply()
    }

    fun showBluetoothIcon(context: Context): Boolean =
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SHOW_BT_ICON, true)

    fun setShowBluetoothIcon(context: Context, show: Boolean) {
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_SHOW_BT_ICON, show).apply()
    }

    fun selectedCoreFor(filesDir: File, uri: String): String? = runCatching {
        val file = File(File(filesDir, "Config"), "selected_core.ini")
        if (!file.isFile) return null
        val key = GameKeys.key(uri)
        file.useLines(Charsets.UTF_8) { lines ->
            lines.firstOrNull { it.substringBefore('=').trim() == key }
                ?.substringAfter('=', "")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        }
    }.getOrNull()

    fun loadFavorites(filesDir: File): LinkedHashSet<String> = loadStringList(File(filesDir, FAVORITES_FILE))
    fun loadRecents(filesDir: File): List<String> = loadStringList(File(filesDir, RECENTS_FILE)).toList().take(20)

    private fun loadStringList(file: File): LinkedHashSet<String> {
        val out = LinkedHashSet<String>()
        if (!file.isFile) return out
        runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) out.add(item)
            }
        }
        return out
    }

    private fun saveStringList(file: File, items: Collection<String>) {
        runCatching {
            val arr = JSONArray()
            items.forEach { arr.put(it) }
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(arr.toString(2), Charsets.UTF_8)
            tmp.renameTo(file)
        }
    }

    fun isFavorite(favorites: Set<String>, uri: String): Boolean {
        if (uri in favorites) return true
        val key = safeGameKey(uri)
        return key != null && key in favorites
    }

    fun toggleFavorite(filesDir: File, uri: String): Boolean {
        val file = File(filesDir, FAVORITES_FILE)
        val set = loadStringList(file)
        val key = safeGameKey(uri) ?: uri
        val removed = set.remove(uri) || (key != uri && set.remove(key))
        val added = if (removed) false else {
            set.add(key)
            true
        }
        saveStringList(file, set)
        return added
    }

    fun recordRecent(filesDir: File, uri: String) {
        val file = File(filesDir, RECENTS_FILE)
        val key = safeGameKey(uri) ?: uri
        val old = loadStringList(file)
        val next = ArrayList<String>(12)
        next.add(key)
        for (item in old) {
            if (next.size >= 10) break
            if (item != key && item != uri) next.add(item)
        }
        saveStringList(file, next)
    }

    private fun safeGameKey(uri: String): String? = try {
        GameKeys.name(uri).takeIf { it.isNotEmpty() }
    } catch (_: Throwable) {
        null
    }

    fun ramSummary(): Pair<Long, Int> {
        val memKb = try {
            File("/proc/meminfo").useLines { lines ->
                lines.firstOrNull { it.startsWith("MemTotal:") }
                    ?.split(Regex("\\s+"))?.getOrNull(1)?.toLongOrNull()
            }
        } catch (_: Exception) {
            null
        } ?: 0L
        val tier = when {
            memKb in 1L..2_300_000L -> 2
            memKb in 1L..3_600_000L -> 1
            else -> 0
        }
        return (memKb / 1024L) to tier
    }

    fun tierLabel(tier: Int): String = when (tier) {
        2 -> "ULTRA 1×"
        1 -> "BALANCED 4/3×"
        else -> "FULL"
    }

    fun platformKeyLower(platform: String): String = platform.lowercase(Locale.ROOT)
}
