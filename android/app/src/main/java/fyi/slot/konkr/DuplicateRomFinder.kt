package fyi.slot.konkr

import java.util.Locale

/**
 * Pure-Kotlin smart duplicate ROM detector with zero Android dependencies so
 * rules are thoroughly unit tested. Always groups strictly within the same
 * platform, protects every favorite, recent, and saved ROM, preserves multi-disc
 * and hack/translation variants, and prefers clean verified releases.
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

    private val PAREN_TAG = Regex("""\(([^)]*)\)""")
    private val BRACKET_TAG = Regex("""\[([^\]]*)\]""")
    private val NON_ALNUM = Regex("""[^a-z0-9]+""")
    private val REV_NUM = Regex("""\(\s*rev\s*([0-9]+|[a-z])\s*\)""", RegexOption.IGNORE_CASE)
    private val VER_NUM = Regex("""\(\s*v(\d+)(?:\.(\d+))?\s*\)""", RegexOption.IGNORE_CASE)
    private val KNOWN_EXTS = Regex("""\.(p8\.png|zip|7z|gba|gb|gbc|nes|fc|unf|unif|sfc|smc|md|gen|smd|bin|sms|gg|ngp|ngc|ngpc|ws|wsc|lnx|lyx|min|p8|png|neo|pce|sgx|chd|cue|iso)$""", RegexOption.IGNORE_CASE)

    private val REGION_TOKENS = setOf(
        "u", "e", "j", "w", "f", "g", "i", "s", "a", "k", "c", "b", "d", "h", "nl", "sw", "uk", "pd",
        "usa", "europe", "japan", "world", "france", "germany", "italy", "spain", "australia",
        "korea", "china", "taiwan", "brazil", "canada", "netherlands", "sweden", "asia",
        "uk", "united kingdom", "latin america", "scandinavia", "unknown",
    )
    private val LANG_CODES = setOf(
        "en", "fr", "de", "es", "it", "ja", "ko", "zh", "nl", "pt", "sv", "no", "da", "fi", "pl", "ru", "ca",
    )
    private val METADATA_PAREN = Regex(
        """^(?:rev(?:\s*[0-9a-z]+)?|v\d+(?:\.\d+)*|ver\.?\s*\d+(?:\.\d+)*|beta(?:\s*[0-9a-z.-]*)?|proto(?:\s*[0-9a-z.-]*)?|sample(?:\s*[0-9a-z.-]*)?|demo(?:\s*[0-9a-z.-]*)?|unl|unlicensed|pirate|aftermarket|virtual\s+console|switch\s+online|sgb\s+enhanced|gb\s+compatible|np|alt(?:\s*\d+)?|bad(?:\s+dump)?|kiosk|competition\s+cart|promo|playchoice-10|fds\s+conversion|\d{4}(?:-\d{2}(?:-\d{2})?)?)$""",
        RegexOption.IGNORE_CASE,
    )
    private val DUMP_BRACKET = Regex(
        """^(?:!|p|c|x|[abfhopt]\d*[a-z]?|m\d+|s|bios|!p)$""",
        RegexOption.IGNORE_CASE,
    )

    private fun isMetadataParenTag(innerRaw: String): Boolean {
        val inner = innerRaw.trim()
        if (inner.isEmpty()) return true
        if (METADATA_PAREN.matches(inner)) return true
        val parts = inner.split(',', '/', '+').map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return true
        if (parts.all { it in REGION_TOKENS }) return true
        if (parts.all { it in LANG_CODES }) return true
        return false
    }

    private fun isDumpBracketTag(innerRaw: String): Boolean {
        val inner = innerRaw.trim()
        if (inner.isEmpty()) return true
        // Preserve fan-translation tags like [T+Eng1.2] or [T-Eng] so translated ROMs are not merged with originals.
        if (inner.startsWith("T+", ignoreCase = true) || inner.startsWith("T-", ignoreCase = true)) return false
        return DUMP_BRACKET.matches(inner)
    }

    fun normalizeTitle(entry: RomLibrary.IndexEntry): String {
        val raw = entry.filename.ifBlank { entry.displayTitle.ifBlank { entry.title } }
        var s = raw.replace(KNOWN_EXTS, "")
        s = PAREN_TAG.replace(s) { m -> if (isMetadataParenTag(m.groupValues[1])) " " else " ${m.groupValues[1]} " }
        s = BRACKET_TAG.replace(s) { m -> if (isDumpBracketTag(m.groupValues[1])) " " else " ${m.groupValues[1]} " }
        s = s.lowercase(Locale.ROOT).replace(NON_ALNUM, " ").trim()
        return s
    }

    private fun matchesAny(entry: RomLibrary.IndexEntry, keys: Set<String>, keyOf: (RomLibrary.IndexEntry) -> String): Boolean {
        if (keys.isEmpty()) return false
        if (entry.uri in keys) return true
        val key = keyOf(entry)
        return key.isNotEmpty() && key in keys
    }

    private fun score(
        entry: RomLibrary.IndexEntry,
        favoriteKeys: Set<String>,
        recentKeys: Set<String>,
        savedKeys: Set<String>,
        keyOf: (RomLibrary.IndexEntry) -> String,
    ): Int {
        var sc = 0
        if (matchesAny(entry, favoriteKeys, keyOf)) sc += 1000
        if (matchesAny(entry, savedKeys, keyOf)) sc += 800
        if (matchesAny(entry, recentKeys, keyOf)) sc += 500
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
        saved: Set<String> = emptySet(),
        keyOf: (RomLibrary.IndexEntry) -> String = { it.uri },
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
                compareByDescending<RomLibrary.IndexEntry> { score(it, favorites, recentSet, saved, keyOf) }
                    .thenByDescending { it.size }
                    .thenBy { it.filename.length }
            )
            val keep = sorted.first()
            val remove = sorted.drop(1).filterNot { candidate ->
                matchesAny(candidate, favorites, keyOf) ||
                    matchesAny(candidate, recentSet, keyOf) ||
                    matchesAny(candidate, saved, keyOf)
            }
            if (remove.isEmpty()) continue
            groups.add(DuplicateGroup(key.first, key.second, keep, remove))
            totalDupes += remove.size
            for (r in remove) {
                if (r.size > 0L) totalBytes += r.size
            }
        }
        return DuplicateReport(groups, totalDupes, totalBytes)
    }
}
