package fyi.slot.konkr.ui

import android.content.Context
import fyi.slot.konkr.GameKeys
import org.json.JSONArray
import java.io.File
import java.util.Locale

/**
 * Shared persistence bridge between the Kotlin console UI and Slot's existing
 * data files (favorites, recents, hidden platforms, UI mode & haptics).
 */
internal object ConsoleStore {
    private const val UI_PREFS = "slot-modern-ui"
    private const val KEY_MODERN_UI = "modern_ui_enabled"
    private const val KEY_HAPTIC_NAV = "haptic_nav"
    private const val KEY_SWAP_AB = "menu_swap_ab"

    private const val FAVORITES_FILE = "konkr-favorites.json"
    private const val RECENTS_FILE = "konkr-recents.json"

    fun isModernUiEnabled(context: Context): Boolean =
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).getBoolean(KEY_MODERN_UI, true)

    fun setModernUiEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_MODERN_UI, enabled).apply()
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
