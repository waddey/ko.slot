package fyi.slot.konkr

import java.util.Locale

/**
 * Pure-Kotlin smart duplicate ROM detector with zero Android dependencies so
 * rules are thoroughly unit tested. Always groups strictly within the same
 * platform, protects every favorite, recent, and saved ROM, preserves multi-disc
 * and hack/translation variants, and prefers clean verified releases.
 */
internal object DuplicateRomFinder {
    enum class RegionPriority(val label: String) {
        USA_FIRST("USA First"),
        EUROPE_FIRST("Europe First"),
        JAPAN_FIRST("Japan First"),
        WORLD_FIRST("World First"),
    }

    enum class DuplicateScanMode(val label: String) {
        SMART_TITLE("Smart Title Match"),
        TITLE_AND_SHA1("Title + Exact SHA-1"),
    }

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
        regionPriority: RegionPriority,
    ): Int {
        var sc = 0
        if (matchesAny(entry, favoriteKeys, keyOf)) sc += 1000
        if (matchesAny(entry, savedKeys, keyOf)) sc += 800
        if (matchesAny(entry, recentKeys, keyOf)) sc += 500
        val name = entry.filename.ifBlank { entry.title }.lowercase(Locale.ROOT)
        val hasUsa = name.contains("(usa)") || name.contains("(u)")
        val hasEur = name.contains("(europe)") || name.contains("(e)")
        val hasJpn = name.contains("(japan)") || name.contains("(j)")
        val hasWorld = name.contains("(world)") || name.contains("(w)")
        sc += when (regionPriority) {
            RegionPriority.USA_FIRST -> when {
                hasUsa || hasWorld -> 40
                hasEur -> 25
                hasJpn -> 10
                else -> 0
            }
            RegionPriority.EUROPE_FIRST -> when {
                hasEur -> 40
                hasWorld -> 35
                hasUsa -> 25
                hasJpn -> 10
                else -> 0
            }
            RegionPriority.JAPAN_FIRST -> when {
                hasJpn -> 40
                hasWorld -> 30
                hasUsa -> 20
                hasEur -> 10
                else -> 0
            }
            RegionPriority.WORLD_FIRST -> when {
                hasWorld -> 45
                hasUsa -> 35
                hasEur -> 25
                hasJpn -> 10
                else -> 0
            }
        }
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
        regionPriority: RegionPriority = RegionPriority.USA_FIRST,
        hashOf: ((RomLibrary.IndexEntry) -> String?)? = null,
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
        val claimedUris = HashSet<String>()
        var totalDupes = 0
        var totalBytes = 0L

        fun emitGroup(platform: String, label: String, list: List<RomLibrary.IndexEntry>) {
            val sorted = list.sortedWith(
                compareByDescending<RomLibrary.IndexEntry> {
                    score(it, favorites, recentSet, saved, keyOf, regionPriority)
                }
                    .thenByDescending { it.size }
                    .thenBy { it.filename.length }
            )
            val keep = sorted.first()
            val remove = sorted.drop(1).filterNot { candidate ->
                matchesAny(candidate, favorites, keyOf) ||
                    matchesAny(candidate, recentSet, keyOf) ||
                    matchesAny(candidate, saved, keyOf)
            }
            if (remove.isEmpty()) return
            groups.add(DuplicateGroup(platform, label, keep, remove))
            claimedUris.add(keep.uri)
            totalDupes += remove.size
            for (r in remove) {
                claimedUris.add(r.uri)
                if (r.size > 0L) totalBytes += r.size
            }
        }

        for ((key, list) in buckets) {
            if (list.size <= 1) continue
            emitGroup(key.first, key.second, list)
        }

        // Optional exact SHA-1 pass: only hashes same-platform, same-size files
        // not already grouped by normalized title (catches renamed duplicates).
        if (hashOf != null) {
            val bySize = LinkedHashMap<Pair<String, Long>, MutableList<RomLibrary.IndexEntry>>()
            for (entry in entries) {
                if (entry.uri == Systems.SPLORE_URI || entry.uri in claimedUris || entry.size <= 0L) continue
                bySize.getOrPut(entry.platform to entry.size) { mutableListOf() }.add(entry)
            }
            for ((key, sameSize) in bySize) {
                if (sameSize.size <= 1) continue
                val byHash = LinkedHashMap<String, MutableList<RomLibrary.IndexEntry>>()
                for (entry in sameSize) {
                    val digest = hashOf(entry)?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: continue
                    byHash.getOrPut(digest) { mutableListOf() }.add(entry)
                }
                for ((digest, list) in byHash) {
                    if (list.size <= 1) continue
                    emitGroup(key.first, "exact:${digest.take(8)}", list)
                }
            }
        }
        return DuplicateReport(groups, totalDupes, totalBytes)
    }
}
