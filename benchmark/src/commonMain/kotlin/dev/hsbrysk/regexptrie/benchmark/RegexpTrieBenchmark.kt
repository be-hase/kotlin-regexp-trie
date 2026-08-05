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
 * trie-optimized pattern produced by [RegexpTrie].
 *
 * The setup is fully deterministic (fixed seed): a vocabulary of syllable-based words (which
 * naturally share prefixes, like real dictionaries do), of which [wordCount] words become the
 * keyword list, and a text of [TEXT_TOKENS] vocabulary words to scan.
 */
@State(Scope.Benchmark)
class RegexpTrieBenchmark {
    @Param("100", "1000")
    var wordCount = 0

    private lateinit var words: List<String>
    private lateinit var naiveRegex: Regex
    private lateinit var trieRegex: Regex
    private lateinit var text: String

    @Setup
    fun setup() {
        val random = Random(SEED)
        // Vocabulary is larger than the keyword list so the text contains non-keywords too.
        val vocabulary = generateWords(wordCount * 2, random)
        words = vocabulary.shuffled(random).take(wordCount)
        // Longest-first so the naive alternation also prefers the longest keyword, like the trie
        // pattern's greedy quantifiers do; otherwise the two would match different ranges when
        // one keyword is a prefix of another.
        naiveRegex = Regex(words.sortedByDescending { it.length }.joinToString("|", "(?:", ")"))
        trieRegex = RegexpTrie.of(words).toRegex()
        text = List(TEXT_TOKENS) { vocabulary.random(random) }.joinToString(" ")
    }

    @Benchmark
    fun naiveAlternationFindAll(): Int = naiveRegex.findAll(text).count()

    @Benchmark
    fun regexpTrieFindAll(): Int = trieRegex.findAll(text).count()

    @Benchmark
    fun buildPattern(): String = RegexpTrie.of(words).toRegexString()

    private fun generateWords(
        count: Int,
        random: Random,
    ): List<String> {
        val result = LinkedHashSet<String>()
        while (result.size < count) {
            val syllableCount = random.nextInt(2, 6)
            result.add((1..syllableCount).joinToString("") { SYLLABLES.random(random) })
        }
        return result.toList()
    }

    companion object {
        private const val SEED = 42
        private const val TEXT_TOKENS = 1_000

        private val SYLLABLES = listOf(
            "ka", "ki", "ku", "ke", "ko", "sa", "shi", "su", "se", "so",
            "ta", "chi", "tsu", "te", "to", "na", "ni", "nu", "ne", "no",
            "ha", "hi", "fu", "he", "ho", "ma", "mi", "mu", "me", "mo",
            "ra", "ri", "ru", "re", "ro", "ya", "yu", "yo", "wa", "n",
        )
    }
}
