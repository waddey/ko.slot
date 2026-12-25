package fyi.slot.konkr

import java.util.Locale

/**
 * Pure-Kotlin smart duplicate ROM detector with zero Android dependencies so
 * rules are thoroughly unit tested. Always groups strictly within the same
 * platform, protects favorites and recents, and prefers clean verified releases.
 */
internal object DuplicateRomFinder {
    data class DuplicateGroup(
        val platform: String,
        val normalizedTitle: String,
        val keep: RomLibrary.IndexEntry,
        val remove: List<RomLibrary.IndexEntry>,
    )

    data class DuplicateReport(
        val groups: List<DuplicateGroup>,
        val totalDuplicates: Int,
        val reclaimableBytes: Long,
    )

    private val PAREN_TAG = Regex("""\([^)]*\)""")
    private val BRACKET_TAG = Regex("""\[[^\]]*\]""")
    private val NON_ALNUM = Regex("""[^a-z0-9]+""")
    private val REV_NUM = Regex("""\(\s*rev\s*([0-9]+|[a-z])\s*\)""", RegexOption.IGNORE_CASE)
    private val VER_NUM = Regex("""\(\s*v(\d+)(?:\.(\d+))?\s*\)""", RegexOption.IGNORE_CASE)
    private val KNOWN_EXTS = Regex("""\.(p8\.png|zip|7z|gba|gb|gbc|nes|fc|unf|unif|sfc|smc|md|gen|smd|bin|sms|gg|ngp|ngc|ngpc|ws|wsc|lnx|lyx|min|p8|png|neo|pce|sgx)$""", RegexOption.IGNORE_CASE)

    fun normalizeTitle(entry: RomLibrary.IndexEntry): String {
        val raw = entry.filename.ifBlank { entry.displayTitle.ifBlank { entry.title } }
        var s = raw.replace(KNOWN_EXTS, "")
        s = s.replace(PAREN_TAG, " ")
        s = s.replace(BRACKET_TAG, " ")
        s = s.lowercase(Locale.ROOT).replace(NON_ALNUM, " ").trim()
        return s
    }

    private fun score(
        entry: RomLibrary.IndexEntry,
        favoriteKeys: Set<String>,
        recentKeys: Set<String>,
    ): Int {
        var sc = 0
        if (entry.uri in favoriteKeys) sc += 1000
        if (entry.uri in recentKeys) sc += 500
        val name = entry.filename.ifBlank { entry.title }.lowercase(Locale.ROOT)
        if (name.contains("(usa)") || name.contains("(u)") || name.contains("(world)")) sc += 40
        else if (name.contains("(europe)") || name.contains("(e)")) sc += 25
        else if (name.contains("(japan)") || name.contains("(j)")) sc += 10
        if (name.contains("[!]")) sc += 20

        REV_NUM.find(name)?.groupValues?.getOrNull(1)?.let { token ->
            val rev = token.toIntOrNull() ?: (token.first().lowercaseChar() - 'a' + 1)
            sc += rev.coerceIn(1, 15)
        }
        VER_NUM.find(name)?.let { m ->
            val maj = m.groupValues[1].toIntOrNull() ?: 0
            val min = m.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
            sc += (maj * 3 + min).coerceIn(1, 15)
        }

        if (name.contains("[b") || name.contains("(bad")) sc -= 100
        if (name.contains("(beta") || name.contains("(proto") ||
            name.contains("(sample") || name.contains("(demo")
        ) sc -= 60
        if (name.contains("[h") || name.contains("[t") || name.contains("[f")) sc -= 40
        if (name.contains("(unl)")) sc -= 30
        return sc
    }

    fun findDuplicates(
        entries: List<RomLibrary.IndexEntry>,
        favorites: Set<String> = emptySet(),
        recents: List<String> = emptyList(),
    ): DuplicateReport {
        val recentSet = recents.toSet()
        val buckets = LinkedHashMap<Pair<String, String>, MutableList<RomLibrary.IndexEntry>>()
        for (entry in entries) {
            if (entry.uri == Systems.SPLORE_URI) continue
            val norm = normalizeTitle(entry)
            if (norm.length < 2) continue
            buckets.getOrPut(entry.platform to norm) { mutableListOf() }.add(entry)
        }

        val groups = ArrayList<DuplicateGroup>()
        var totalDupes = 0
        var totalBytes = 0L
        for ((key, list) in buckets) {
            if (list.size <= 1) continue
            val sorted = list.sortedWith(
                compareByDescending<RomLibrary.IndexEntry> { score(it, favorites, recentSet) }
                    .thenByDescending { it.size }
                    .thenBy { it.filename.length }
            )
            val keep = sorted.first()
            val remove = sorted.drop(1)
            groups.add(DuplicateGroup(key.first, key.second, keep, remove))
            totalDupes += remove.size
            for (r in remove) {
                if (r.size > 0L) totalBytes += r.size
            }
        }
        return DuplicateReport(groups, totalDupes, totalBytes)
    }
}
