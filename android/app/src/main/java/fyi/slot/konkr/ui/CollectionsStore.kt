package fyi.slot.konkr.ui

import fyi.slot.konkr.GameKeys
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Pure-Kotlin custom game collections (`konkr-collections.json`).
 * Collections appear as tabs alongside Recents & Favorites on the home strip.
 */
internal object CollectionsStore {
    private const val FILE_NAME = "konkr-collections.json"
    val STARTER_NAMES = listOf("Kids Picks", "Multiplayer", "RPGs", "Quick Play")

    fun loadAll(filesDir: File): LinkedHashMap<String, LinkedHashSet<String>> {
        val file = File(filesDir, FILE_NAME)
        val out = LinkedHashMap<String, LinkedHashSet<String>>()
        if (!file.isFile) return out
        runCatching {
            val obj = JSONObject(file.readText(Charsets.UTF_8))
            val keys = obj.keys()
            while (keys.hasNext()) {
                val rawName = keys.next().trim()
                if (rawName.isEmpty()) continue
                val arr = obj.optJSONArray(rawName) ?: continue
                val set = LinkedHashSet<String>()
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) set.add(item)
                }
                out[rawName] = set
            }
        }
        return out
    }

    private fun saveAll(filesDir: File, map: Map<String, Set<String>>) {
        runCatching {
            val root = JSONObject()
            for ((name, items) in map) {
                val arr = JSONArray()
                items.forEach { arr.put(it) }
                root.put(name, arr)
            }
            val file = File(filesDir, FILE_NAME)
            val tmp = File(filesDir, "$FILE_NAME.tmp")
            tmp.writeText(root.toString(2), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.delete()
                if (!tmp.renameTo(file)) {
                    file.writeText(root.toString(2), Charsets.UTF_8)
                    tmp.delete()
                }
            }
        }
    }

    fun create(filesDir: File, rawName: String): Boolean {
        val name = rawName.trim().take(32)
        if (name.isEmpty()) return false
        val map = loadAll(filesDir)
        if (map.keys.any { it.equals(name, ignoreCase = true) }) return false
        map[name] = LinkedHashSet()
        saveAll(filesDir, map)
        return true
    }

    fun delete(filesDir: File, name: String): Boolean {
        val map = loadAll(filesDir)
        val removed = map.remove(name) != null
        if (removed) saveAll(filesDir, map)
        return removed
    }

    fun rename(filesDir: File, oldName: String, rawNewName: String): Boolean {
        val newName = rawNewName.trim().take(32)
        if (newName.isEmpty()) return false
        val map = loadAll(filesDir)
        val items = map[oldName] ?: return false
        if (!oldName.equals(newName, ignoreCase = true) && map.keys.any { it.equals(newName, ignoreCase = true) }) {
            return false
        }
        val next = LinkedHashMap<String, LinkedHashSet<String>>()
        for ((k, v) in map) {
            if (k == oldName) next[newName] = items else next[k] = v
        }
        saveAll(filesDir, next)
        return true
    }

    fun toggleGame(filesDir: File, collectionName: String, uri: String): Boolean {
        val map = loadAll(filesDir)
        val set = map.getOrPut(collectionName) { LinkedHashSet() }
        val key = safeKey(uri)
        val removed = set.remove(uri) || (key != uri && set.remove(key))
        val added = if (removed) false else {
            set.add(key)
            true
        }
        saveAll(filesDir, map)
        return added
    }

    fun contains(items: Set<String>, uri: String): Boolean {
        if (uri in items) return true
        val key = safeKey(uri)
        return key in items
    }

    fun collectionsForGame(map: Map<String, Set<String>>, uri: String): List<String> =
        map.entries.filter { contains(it.value, uri) }.map { it.key }

    private fun safeKey(uri: String): String = try {
        GameKeys.name(uri).ifBlank { uri }
    } catch (_: Throwable) {
        uri
    }
}
