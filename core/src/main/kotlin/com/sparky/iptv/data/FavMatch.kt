package com.sparky.iptv.data

/**
 * Finds a provider's favorites in another provider's lineup (3.2). Strongest first:
 * 1. the same guide id (non-empty);
 * 2. the same cleaned-up name (no region or provider prefix, no quality tag, no punctuation),
 *    ties going to the same region, then the best quality;
 * 3. a close name (word similarity ≥ [SIMILAR]): never applied by itself, only suggested.
 */
object FavMatch {
    const val SIMILAR = 0.8

    /** One item that can be matched: a channel, movie or series in either lineup. */
    data class Item(val key: String, val name: String, val epg: String? = null, val region: String? = null)

    enum class How { GUIDE_ID, NAME, SUGGESTED, NOT_FOUND }

    /** A source favorite and what was found for it. [options] are the alternatives offered on the review screen. */
    data class Found(val source: String, val sourceName: String, val how: How, val target: String?, val options: List<Item>)

    private val prefixes = listOf(
        Regex("""^\s*[\[(]\s*[A-Za-z]{2,4}\s*[\])]\s*[-:|]?\s*"""),         // [CA] News, (UK) - News
        Regex("""^\s*\|\s*[A-Za-z]{2,4}\s*\|\s*"""),                        // |US| News
        Regex("""^\s*[A-Za-z]{2,4}(?:[ \-][A-Za-z0-9+]{1,4})?\s*[|│┃:]\s*"""), // US| News, US: News, UK - News handled below
        Regex("""^\s*[A-Za-z]{2,3}\s+-\s+"""),                              // UK - News
    )
    private val tags = Regex(
        """\b(hd|fhd|uhd|sd|4k|8k|hevc|h\.?265|h\.?264|hdr|60\s?fps|50\s?fps|backup|raw|vip|multi|\d{3,4}p)\b""",
        RegexOption.IGNORE_CASE,
    )

    /** "US: CNN HD" → "cnn"; "|UK| Sky Sports Main Event FHD" → "sky sports main event". */
    fun clean(name: String): String {
        var s = name
        for (p in prefixes) s = s.replaceFirst(p, "")
        s = s.lowercase().replace(tags, " ")
        s = s.replace(Regex("""[^\p{L}\p{N}]+"""), " ").trim().replace(Regex("""\s+"""), " ")
        return s.ifEmpty { name.lowercase().trim() }
    }

    /** Region code of a name ("US| CNN" → "US"), using the same reading as the group lists. */
    fun region(name: String): String? = Names.region(name)
        ?: Regex("""^\s*[\[(|]\s*([A-Za-z]{2,4})\s*[\])|]""").find(name)?.groupValues?.get(1)?.uppercase()
        ?: Regex("""^\s*([A-Za-z]{2,3})\s*(?::|\s-)\s""").find(name)?.groupValues?.get(1)?.uppercase()

    /** Higher is better: 4K/UHD 3, FHD 2, HD 1, other 0; backup or raw copies −1. */
    fun quality(name: String): Int {
        val n = name.lowercase()
        val base = when {
            Regex("""\b(4k|uhd|2160p)\b""").containsMatchIn(n) -> 3
            Regex("""\b(fhd|1080p)\b""").containsMatchIn(n) -> 2
            Regex("""\bhd\b|\b720p\b""").containsMatchIn(n) -> 1
            else -> 0
        }
        return base - if (Regex("""\b(backup|raw)\b""").containsMatchIn(n)) 1 else 0
    }

    /** Dice similarity of the two names' word sets (0…1). */
    fun similarity(a: String, b: String): Double {
        val x = a.split(' ').filter { it.isNotEmpty() }.toSet()
        val y = b.split(' ').filter { it.isNotEmpty() }.toSet()
        if (x.isEmpty() || y.isEmpty()) return 0.0
        return 2.0 * x.intersect(y).size / (x.size + y.size)
    }

    private fun best(list: List<Item>, region: String?): Item =
        list.sortedWith(compareByDescending<Item> { region != null && it.region == region }.thenByDescending { quality(it.name) }).first()

    /**
     * Matches [sources] against [targets] (same type: "live:", "movie:" or "series:" keys). Targets
     * already taken by an earlier source aren't used twice.
     */
    fun match(sources: List<Item>, targets: List<Item>): List<Found> {
        val byEpg = HashMap<String, MutableList<Item>>()
        val byName = HashMap<String, MutableList<Item>>()
        val byWord = HashMap<String, MutableList<Pair<Item, String>>>()
        for (t in targets) {
            t.epg?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let { byEpg.getOrPut(it) { ArrayList() }.add(t) }
            val c = clean(t.name)
            byName.getOrPut(c) { ArrayList() }.add(t)
            c.split(' ').firstOrNull { it.length >= 2 }?.let { byWord.getOrPut(it) { ArrayList() }.add(t to c) }
        }
        val taken = HashSet<String>()
        val out = ArrayList<Found>()
        for (s in sources) {
            val region = s.region ?: region(s.name)
            val c = clean(s.name)
            val epgHits = s.epg?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let { byEpg[it] }?.filter { it.key !in taken }
            val nameHits = byName[c]?.filter { it.key !in taken }
            // Close names: candidates sharing a word, scored, best first.
            val words = c.split(' ').filter { it.length >= 2 }.toSet()
            val close = words.asSequence().flatMap { byWord[it].orEmpty().asSequence() }
                .filter { it.first.key !in taken }
                .distinctBy { it.first.key }
                .map { it.first to similarity(c, it.second) }
                .filter { it.second >= 0.5 }
                .sortedWith(compareByDescending<Pair<Item, Double>> { it.second }.thenByDescending { region != null && it.first.region == region })
                .take(5).toList()
            val found = when {
                !epgHits.isNullOrEmpty() -> {
                    // Several channels can share a guide id (HD, FHD, backup): prefer the one with the same name, then region and quality.
                    val pick = epgHits.filter { clean(it.name) == c }.ifEmpty { epgHits }
                    Found(s.key, s.name, How.GUIDE_ID, best(pick, region).key, emptyList())
                }
                !nameHits.isNullOrEmpty() -> Found(s.key, s.name, How.NAME, best(nameHits, region).key, emptyList())
                close.isNotEmpty() && close.first().second >= SIMILAR ->
                    Found(s.key, s.name, How.SUGGESTED, close.first().first.key, close.map { it.first })
                else -> Found(s.key, s.name, How.NOT_FOUND, null, close.map { it.first })
            }
            if (found.how == How.GUIDE_ID || found.how == How.NAME) found.target?.let { taken.add(it) }
            out.add(found)
        }
        return out
    }
}
