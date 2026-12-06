package raito.domain.author

import java.text.Normalizer

/**
 * Collapses the same title listed by several sources under slightly different names. Matching is
 * deliberately conservative: two titles merge only when they differ by case, punctuation, spacing,
 * a bracketed tag or a release word like "Official", or when nearly all their words are shared.
 * Distinct works that merely share a word (a sequel, a spin-off) stay apart.
 */

private val BRACKETED = Regex("""[(\[{（【「『].*?[)\]}）】」』]""")
private val NOISE_WORDS = setOf(
    "official", "raw", "raws", "uncensored", "colored", "colour", "color", "digital", "eng", "english",
    "webtoon", "novel", "manga", "manhwa", "manhua", "light", "ln", "completed", "complete", "ongoing",
    // size words translators swap freely: "The Swordmaster's Son" / "Swordmaster's Youngest Son"
    "youngest", "eldest", "oldest",
)
/** Joining words and the possessive "s" that spellings of one title add or drop. */
private val FILLER_WORDS = setOf("s", "the", "a", "an", "and", "of")
private val LEADING_ARTICLE = Regex("^(the|a|an)\\s+")

/** The comparable form of a title. */
fun normalizeTitle(title: String): String {
    val stripped = Normalizer.normalize(title, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase()
        .replace(BRACKETED, " ")
        .map { if (it.isLetterOrDigit()) it else ' ' }
        .joinToString("")
    val words = stripped.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val kept = words.filter { it !in NOISE_WORDS }.ifEmpty { words } // a title that is only noise keeps its words
    val core = kept.filter { it !in FILLER_WORDS }.ifEmpty { kept }
    return core.joinToString(" ").replace(LEADING_ARTICLE, "")
}

/** Whether two titles are one work under two spellings. */
fun titlesLikelySame(a: String, b: String): Boolean {
    val na = normalizeTitle(a)
    val nb = normalizeTitle(b)
    if (na.isEmpty() || nb.isEmpty()) return false
    if (na == nb) return true
    // "Solo Leveling" = "SoloLeveling"
    if (na.replace(" ", "") == nb.replace(" ", "")) return true
    val wa = na.split(' ').toSet()
    val wb = nb.split(' ').toSet()
    if (minOf(wa.size, wb.size) < 3) return false // short titles share words by chance
    val shared = wa.intersect(wb).size.toDouble()
    return shared / wa.union(wb).size >= 0.8
}

/** One title found by a source: [id] is the caller's own handle on it. */
class TitleCandidate<T>(val title: String, val item: T)

/**
 * Groups [candidates] so each group is one work, keeping the order each first appeared in. A group's
 * representative is its first member, so list the preferred source's results first.
 */
fun <T> dedupeByTitle(candidates: List<TitleCandidate<T>>): List<List<TitleCandidate<T>>> {
    val groups = ArrayList<MutableList<TitleCandidate<T>>>()
    for (candidate in candidates) {
        val home = groups.firstOrNull { group -> group.any { titlesLikelySame(it.title, candidate.title) } }
        if (home != null) home += candidate else groups += mutableListOf(candidate)
    }
    return groups
}
