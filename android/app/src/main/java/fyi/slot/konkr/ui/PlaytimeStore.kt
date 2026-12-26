package fyi.slot.konkr.ui

import fyi.slot.konkr.GameKeys
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight local playtime tracker (`konkr-playtime.json`).
 * Zero background threads or polling: written only when a game exits or pauses.
 */
internal object PlaytimeStore {
    private const val FILE_NAME = "konkr-playtime.json"

    data class Entry(
        val seconds: Long,
        val sessions: Int,
        val lastPlayedMs: Long,
    )

    fun loadAll(filesDir: File): Map<String, Entry> {
        val file = File(filesDir, FILE_NAME)
        if (!file.isFile) return emptyMap()
        return runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val out = LinkedHashMap<String, Entry>(obj.length())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val item = obj.optJSONObject(k) ?: continue
                val secs = item.optLong("secs", 0L).coerceAtLeast(0L)
                val sessions = item.optInt("sessions", 0).coerceAtLeast(0)
                val lastMs = item.optLong("lastMs", 0L).coerceAtLeast(0L)
                if (secs > 0L || sessions > 0 || lastMs > 0L) {
                    out[k] = Entry(secs, sessions, lastMs)
                }
            }
            out
        }.getOrDefault(emptyMap())
    }

    private fun saveAll(filesDir: File, map: Map<String, Entry>) {
        runCatching {
            val root = JSONObject()
            for ((k, v) in map) {
                root.put(
                    k,
                    JSONObject()
                        .put("secs", v.seconds)
                        .put("sessions", v.sessions)
                        .put("lastMs", v.lastPlayedMs),
                )
            }
            val file = File(filesDir, FILE_NAME)
            val tmp = File(filesDir, "$FILE_NAME.tmp")
            tmp.writeText(root.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.delete()
                if (!tmp.renameTo(file)) {
                    file.writeText(root.toString(), Charsets.UTF_8)
                    tmp.delete()
                }
            }
        }
    }

    fun recordSession(filesDir: File, uri: String, elapsedSeconds: Long, nowMs: Long = System.currentTimeMillis()) {
        if (uri.isBlank() || elapsedSeconds <= 0L) return
        val key = safeKey(uri)
        val map = LinkedHashMap(loadAll(filesDir))
        val prev = map[key]
        map[key] = Entry(
            seconds = (prev?.seconds ?: 0L) + elapsedSeconds,
            sessions = (prev?.sessions ?: 0) + 1,
            lastPlayedMs = nowMs,
        )
        saveAll(filesDir, map)
    }

    fun get(map: Map<String, Entry>, uri: String): Entry? {
        map[uri]?.let { return it }
        val key = safeKey(uri)
        return map[key]
    }

    fun clear(filesDir: File) {
        runCatching {
            File(filesDir, FILE_NAME).delete()
            File(filesDir, "$FILE_NAME.tmp").delete()
        }
    }

    fun formatDuration(totalSeconds: Long): String {
        if (totalSeconds <= 0L) return ""
        val mins = totalSeconds / 60L
        if (mins < 1L) return "<1m"
        val hours = mins / 60L
        val remMins = mins % 60L
        return when {
            hours <= 0L -> "${mins}m"
            remMins == 0L -> "${hours}h"
            else -> "${hours}h ${remMins}m"
        }
    }

    fun formatLastPlayed(lastPlayedMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (lastPlayedMs <= 0L) return ""
        val diffMs = (nowMs - lastPlayedMs).coerceAtLeast(0L)
        val dayMs = 24L * 60L * 60L * 1000L
        val days = diffMs / dayMs
        return when {
            days == 0L -> "Today"
            days == 1L -> "Yesterday"
            days < 7L -> "${days}d ago"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(lastPlayedMs))
        }
    }

    private fun safeKey(uri: String): String = try {
        GameKeys.name(uri).ifBlank { uri }
    } catch (_: Throwable) {
        uri
    }
}
