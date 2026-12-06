package raito.domain.author

import java.text.Normalizer

/**
 * Sources store a credit line as one string ("Yeong Wan, Im Seongwook", "A / B", "A & B"). These helpers
 * turn that line into the separate people it names, and compare two names the way a reader would.
 */

// Separators that always divide two people. The katakana middle dot is left alone: it sits inside one name.
private val SEPARATORS = Regex("""\s*(?:[,;/\\|&+、，；＆／]|\s(?:and|und|et|x)\s)\s*""", RegexOption.IGNORE_CASE)

// "(Art)", "[Story]", "(Illustrator)": a role tag some sources append to a name, not part of it.
private val ROLE_TAG = Regex(
    """\s*[(\[（]\s*(?:story|art|artist|author|writer|illustrator|original(?:\s+(?:story|work|creator))?|""" +
        """original\s+concept|script|composition|translator|translation|아트|글|그림|原作|作画|漫画|イラスト|著)\s*[)\]）]\s*""",
    RegexOption.IGNORE_CASE,
)

private val PLACEHOLDERS = setOf("unknown", "unknown author", "n/a", "na", "none", "null", "-", "--", "?", "anonymous")

/**
 * The people named by a credit line, in order, each trimmed and listed once. A blank line, or one that is
 * only a placeholder like "Unknown", names nobody.
 */
fun splitAuthorNames(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    val seen = HashSet<String>()
    return raw
        .replace(ROLE_TAG, " ")
        .split(SEPARATORS)
        .map { it.trim().trim('.', '-', '_', '"', '\'').trim() }
        .filter { it.isNotEmpty() && it.lowercase() !in PLACEHOLDERS }
        .filter { seen.add(foldName(it)) }
}

/** Every person credited on an entry, author line first and then artist line, each once. */
fun creditedNames(author: String?, artist: String?): List<String> {
    val seen = HashSet<String>()
    return (splitAuthorNames(author) + splitAuthorNames(artist)).filter { seen.add(foldName(it)) }
}

/** Lower case, accents removed, everything that is not a letter or digit dropped, words kept apart by one space. */
internal fun foldName(name: String): String =
    Normalizer.normalize(name, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase()
        .map { if (it.isLetterOrDigit()) it else ' ' }
        .joinToString("")
        .trim()
        .replace(Regex("\\s+"), " ")

/**
 * Whether two names are the same person: the same letters ignoring case, accents, punctuation and spacing
 * ("Seong Wook" = "Seongwook"), or the same words in another order ("Im Seongwook" = "Seongwook Im").
 */
fun authorNamesMatch(a: String, b: String): Boolean {
    val fa = foldName(a)
    val fb = foldName(b)
    if (fa.isEmpty() || fb.isEmpty()) return false
    if (fa.replace(" ", "") == fb.replace(" ", "")) return true
    val ta = fa.split(' ').sorted().joinToString("")
    val tb = fb.split(' ').sorted().joinToString("")
    return ta == tb
}

/** Whether [target] is one of the people a credit line [credit] names. */
fun creditMentions(credit: String?, target: String): Boolean =
    splitAuthorNames(credit).any { authorNamesMatch(it, target) }
