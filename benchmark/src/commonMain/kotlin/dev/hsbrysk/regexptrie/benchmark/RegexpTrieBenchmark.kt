package dev.hsbrysk.regexptrie.benchmark

import dev.hsbrysk.regexptrie.RegexpTrie
import kotlinx.benchmark.Benchmark
import kotlinx.benchmark.Param
import kotlinx.benchmark.Scope
import kotlinx.benchmark.Setup
import kotlinx.benchmark.State
import kotlin.random.Random

/**
 * Compares scanning a text for a keyword list with a naive `word1|word2|...` alternation vs the
 * trie-optimized pattern produced by [RegexpTrie]. A third variant recompiles the trie pattern
 * with every character-class range expanded back to its flat form (`[ぁ-ぃ]` → `[ぁあぃ]`),
 * isolating what range compression itself buys on each engine.
 *
 * The setup is fully deterministic (fixed seed): a vocabulary of [wordCount] words drawn from a
 * generator selected by [vocabulary], and a text of [TEXT_TOKENS] vocabulary words to scan.
 *
 * - `syllable` — syllable-based words, which naturally share prefixes like real dictionaries do.
 *   Trailing sibling branches are small (`[bc]`-sized classes), so character-class ranges rarely
 *   fire.
 * - `ids` — blocks of sequential ids (`user123`..`user172`). Classes saturate (`[0123456789]`),
 *   but they are ASCII, so range compression intentionally leaves them flat (below U+0100 an
 *   enumerated class compiles to java.util.regex's bitmap, which beats a range).
 * - `kanaIds` — the same sequential blocks with the number written in "kana digits" (contiguous
 *   code points above U+00FF), the region where ranges do fire; this is the vocabulary that
 *   exercises the ranged-vs-flat comparison.
 */
@State(Scope.Benchmark)
class RegexpTrieBenchmark {
    @Param("100", "1000")
    var wordCount = 0

    @Param("syllable", "ids", "kanaIds")
    var vocabulary = ""

    private lateinit var words: List<String>
    private lateinit var naiveRegex: Regex
    private lateinit var trieRegex: Regex
    private lateinit var trieFlatClassRegex: Regex
    private lateinit var text: String

    @Setup
    fun setup() {
        val random = Random(SEED)
        // Vocabulary is larger than the keyword list so the text contains non-keywords too.
        val pool = generateWords(wordCount * 2, random)
        // For the id vocabularies, keep the sequential blocks intact; random sampling would
        // punch holes in them.
        words = if (vocabulary == "syllable") pool.shuffled(random).take(wordCount) else pool.take(wordCount)
        // Longest-first so the naive alternation also prefers the longest keyword, like the trie
        // pattern's greedy quantifiers do; otherwise the two would match different ranges when
        // one keyword is a prefix of another.
        naiveRegex = Regex(words.sortedByDescending { it.length }.joinToString("|", "(?:", ")"))
        val triePattern = RegexpTrie(words).toRegexString()
        trieRegex = Regex(triePattern)
        trieFlatClassRegex = Regex(expandClassRanges(triePattern))
        text = List(TEXT_TOKENS) { pool.random(random) }.joinToString(" ")
    }

    @Benchmark
    fun naiveAlternationFindAll(): Int = naiveRegex.findAll(text).count()

    @Benchmark
    fun regexpTrieFindAll(): Int = trieRegex.findAll(text).count()

    @Benchmark
    fun regexpTrieFlatClassFindAll(): Int = trieFlatClassRegex.findAll(text).count()

    @Benchmark
    fun buildPattern(): String = RegexpTrie(words).toRegexString()

    private fun generateWords(
        count: Int,
        random: Random,
    ): List<String> {
        val result = LinkedHashSet<String>()
        while (result.size < count) {
            when (vocabulary) {
                "syllable" -> {
                    val syllableCount = random.nextInt(2, 6)
                    result.add((1..syllableCount).joinToString("") { SYLLABLES.random(random) })
                }
                "ids" -> {
                    // A block of sequential ids sharing a random prefix, e.g. user123..user172.
                    val prefix = (1..random.nextInt(3, 6)).joinToString("") { ('a'..'z').random(random).toString() }
                    val start = random.nextInt(100, 950)
                    repeat(ID_BLOCK_SIZE) { offset ->
                        if (result.size < count) result.add(prefix + (start + offset))
                    }
                }
                "kanaIds" -> {
                    // Same shape as ids, but the number is written in base-50 "kana digits"
                    // (contiguous code points from U+3041), where range compression fires.
                    val prefix = (1..random.nextInt(3, 6)).joinToString("") { ('a'..'z').random(random).toString() }
                    val start = random.nextInt(100, 950)
                    repeat(ID_BLOCK_SIZE) { offset ->
                        if (result.size < count) result.add(prefix + toKanaDigits(start + offset))
                    }
                }
                else -> error("unknown vocabulary: $vocabulary")
            }
        }
        return result.toList()
    }

    /** Two base-50 "kana digits" over the contiguous hiragana block starting at U+3041. */
    private fun toKanaDigits(value: Int): String {
        val high = Char(KANA_DIGIT_BASE.code + (value / 50) % 50)
        val low = Char(KANA_DIGIT_BASE.code + value % 50)
        return "$high$low"
    }

    /**
     * Expands every character-class range (`[ぁ-ぃ]` → `[ぁあぃ]`) back to its flat form — exactly
     * what `RegexpTrie` generated before range compression — so the two patterns can be compared
     * head-to-head. In the generated pattern the only unescaped `-` inside a class is a range
     * hyphen, so the parse below is exact.
     */
    private fun expandClassRanges(pattern: String): String {
        val sb = StringBuilder()
        var i = 0
        var inClass = false
        var lastChar = ' '
        while (i < pattern.length) {
            val c = pattern[i]
            when {
                !inClass -> {
                    sb.append(c)
                    if (c == '\\') {
                        sb.append(pattern[i + 1])
                        i++
                    } else if (c == '[') {
                        inClass = true
                    }
                    i++
                }
                c == '\\' -> {
                    lastChar = pattern[i + 1]
                    sb.append(c).append(lastChar)
                    i += 2
                }
                c == ']' -> {
                    inClass = false
                    sb.append(c)
                    i++
                }
                c == '-' -> {
                    i++
                    if (pattern[i] == '\\') i++
                    val end = pattern[i]
                    i++
                    appendEscapedMembers(sb, (lastChar + 1)..end)
                    lastChar = end
                }
                else -> {
                    lastChar = c
                    sb.append(c)
                    i++
                }
            }
        }
        return sb.toString()
    }

    private fun appendEscapedMembers(
        sb: StringBuilder,
        members: CharRange,
    ) {
        for (member in members) {
            if (member in CLASS_META_CHARS) sb.append('\\')
            sb.append(member)
        }
    }

    companion object {
        private const val SEED = 42
        private const val TEXT_TOKENS = 1_000
        private const val ID_BLOCK_SIZE = 50
        private const val KANA_DIGIT_BASE = 'ぁ' // U+3041
        private const val CLASS_META_CHARS = "\\]^-["

        private val SYLLABLES = listOf(
            "ka", "ki", "ku", "ke", "ko", "sa", "shi", "su", "se", "so",
            "ta", "chi", "tsu", "te", "to", "na", "ni", "nu", "ne", "no",
            "ha", "hi", "fu", "he", "ho", "ma", "mi", "mu", "me", "mo",
            "ra", "ri", "ru", "re", "ro", "ya", "yu", "yo", "wa", "n",
        )
    }
}
