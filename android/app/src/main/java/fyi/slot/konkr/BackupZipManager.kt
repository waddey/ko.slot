package fyi.slot.konkr

import android.content.Context
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * One-press ZIP backup & restore for Saves, Config, Favorites, Recents,
 * Collections, Playtime, and ko.slot SharedPreferences.
 * Includes strict zip-slip path validation and a 256 MiB import cap.
 */
internal object BackupZipManager {
    private const val PREFS_ENTRY = "prefs/slot-modern-ui.json"
    private const val MAX_RESTORE_BYTES = 256L * 1024L * 1024L
    private const val MAX_ENTRIES = 10_000

    data class Result(val files: Int, val bytes: Long)

    fun exportFiles(filesDir: File, prefsJson: String?, out: OutputStream): Result {
        var count = 0
        var total = 0L
        ZipOutputStream(BufferedOutputStream(out)).use { zip ->
            val roots = listOf("Saves", "Config")
            for (dirName in roots) {
                val dir = File(filesDir, dirName)
                if (!dir.isDirectory) continue
                dir.walkTopDown().filter { it.isFile }.forEach { f ->
                    val rel = f.relativeTo(filesDir).path.replace('\\', '/')
                    if (!isSafeEntryName(rel)) return@forEach
                    zip.putNextEntry(ZipEntry(rel))
                    f.inputStream().use { inp ->
                        total += inp.copyTo(zip)
                    }
                    zip.closeEntry()
                    count++
                }
            }
            filesDir.listFiles()?.forEach { f ->
                if (f.isFile && f.name.startsWith("konkr-") && f.name.endsWith(".json")) {
                    zip.putNextEntry(ZipEntry(f.name))
                    f.inputStream().use { inp -> total += inp.copyTo(zip) }
                    zip.closeEntry()
                    count++
                }
            }
            if (!prefsJson.isNullOrBlank()) {
                val bytes = prefsJson.toByteArray(Charsets.UTF_8)
                zip.putNextEntry(ZipEntry(PREFS_ENTRY))
                zip.write(bytes)
                zip.closeEntry()
                total += bytes.size
                count++
            }
        }
        return Result(count, total)
    }

    fun exportBackupZip(context: Context, out: OutputStream): Result {
        val prefs = context.getSharedPreferences("slot-modern-ui", Context.MODE_PRIVATE)
        val obj = JSONObject()
        for ((k, v) in prefs.all) {
            when (v) {
                is Boolean, is Int, is Long, is String -> obj.put(k, v)
                is Set<*> -> obj.put(k, org.json.JSONArray(v.filterIsInstance<String>()))
            }
        }
        return exportFiles(context.filesDir, obj.toString(), out)
    }

    fun importFiles(filesDir: File, inp: InputStream, onPrefsJson: ((String) -> Unit)? = null): Result {
        var count = 0
        var total = 0L
        val canonicalRoot = filesDir.canonicalFile
        ZipInputStream(BufferedInputStream(inp)).use { zip ->
            var seen = 0
            while (seen++ < MAX_ENTRIES) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                val name = entry.name.replace('\\', '/')
                if (!isSafeEntryName(name)) {
                    throw SecurityException("Unsafe backup entry path: $name")
                }
                if (name == PREFS_ENTRY) {
                    val buf = java.io.ByteArrayOutputStream()
                    val tmp = ByteArray(8192)
                    while (true) {
                        val n = zip.read(tmp)
                        if (n < 0) break
                        total += n
                        if (total > MAX_RESTORE_BYTES) throw IllegalStateException("Backup exceeds 256 MiB limit")
                        buf.write(tmp, 0, n)
                    }
                    onPrefsJson?.invoke(buf.toString(Charsets.UTF_8.name()))
                    count++
                    continue
                }
                val allowed = name.startsWith("Saves/") || name.startsWith("Config/") ||
                    (name.startsWith("konkr-") && name.endsWith(".json") && '/' !in name)
                if (!allowed) continue
                val target = File(canonicalRoot, name).canonicalFile
                if (!target.path.startsWith(canonicalRoot.path + File.separator)) {
                    throw SecurityException("Backup entry escapes filesDir: $name")
                }
                target.parentFile?.mkdirs()
                target.outputStream().buffered().use { os ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = zip.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_RESTORE_BYTES) throw IllegalStateException("Backup exceeds 256 MiB limit")
                        os.write(buf, 0, n)
                    }
                }
                count++
            }
        }
        return Result(count, total)
    }

    fun importBackupZip(context: Context, inp: InputStream): Result {
        return importFiles(context.filesDir, inp) { rawJson ->
            runCatching {
                val obj = JSONObject(rawJson)
                val editor = context.getSharedPreferences("slot-modern-ui", Context.MODE_PRIVATE).edit()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.get(k)
                    when (v) {
                        is Boolean -> editor.putBoolean(k, v)
                        is Int -> editor.putInt(k, v)
                        is Long -> editor.putLong(k, v)
                        is String -> editor.putString(k, v)
                        is org.json.JSONArray -> {
                            val set = LinkedHashSet<String>()
                            for (i in 0 until v.length()) {
                                val s = v.optString(i)
                                if (s.isNotEmpty()) set.add(s)
                            }
                            editor.putStringSet(k, set)
                        }
                    }
                }
                editor.apply()
            }
        }
    }

    internal fun isSafeEntryName(name: String): Boolean {
        if (name.isEmpty() || name.startsWith("/") || name.contains(':') || name.contains('\u0000')) return false
        val parts = name.split('/')
        return parts.none { it == ".." || it.isEmpty() }
    }
}
