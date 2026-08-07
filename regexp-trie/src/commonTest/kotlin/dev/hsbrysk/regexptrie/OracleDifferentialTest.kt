package dev.hsbrysk.regexptrie

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Differential tests against a regex-free oracle: for any set of words, `matches(s)` must equal
 * set membership and `containsMatchIn(text)` must equal naive substring search. Random word sets
 * are drawn from alphabets chosen to fire the character-class optimizations (single-character
 * words, consecutive code-point runs, class meta characters, surrogate pairs).
 *
 * The seed is fixed, so every platform checks the same cases.
 */
class OracleDifferentialTest {
    @Test
    fun denseAlphabet() {
        // Consecutive ASCII letters: single-character word sets and shared prefixes produce
        // (always flat) character classes.
        runTrials(alphabet = ('a'..'e').map { it.toString() }, seed = 1)
    }

    @Test
    fun classMetaCharacters() {
        // `,`(0x2C), `-`(0x2D), `.`(0x2E) and `Z[\]^_`(0x5A-0x5F): consecutive runs (kept flat)
        // whose members need class escaping.
        runTrials(alphabet = ",-.Z[\\]^_".map { it.toString() }, seed = 2)
    }

    @Test
    fun consecutiveKanaAlphabet() {
        // `ぁ`(U+3041)..`ぉ`(U+3049): consecutive code points above U+00FF, the only region
        // where range compression fires.
        runTrials(alphabet = ('ぁ'..'ぉ').map { it.toString() }, seed = 4)
    }

    @Test
    fun emojiMixedWithBmpCharacters() {
        // Surrogate pairs must stay out of character classes; dropping a Char in a mutation also
        // produces lone-surrogate candidates. Keep the BMP part of this alphabet distinct from
        // the emojis' surrogate code units: the `containsMatchIn` oracle searches per UTF-16
        // unit, while Unicode-aware engines never match starting inside a surrogate pair.
        runTrials(alphabet = listOf("😀", "😁", "😂", "a", "b", "c"), seed = 3)
    }

    private fun runTrials(
        alphabet: List<String>,
        seed: Int,
        trials: Int = 150,
    ) {
        val random = Random(seed)
        repeat(trials) {
            val words = buildSet {
                repeat(random.nextInt(1, 20)) {
                    add((0 until random.nextInt(0, 6)).joinToString("") { alphabet.random(random) })
                }
            }
            val regex = RegexpTrie(words).toRegex()

            for (candidate in candidates(words, alphabet, random)) {
                assertEquals(
                    candidate in words,
                    regex.matches(candidate),
                    "matches(${candidate.encodeToDebugString()}) for words $words",
                )
            }

            repeat(5) {
                val text = (0 until random.nextInt(0, 8)).joinToString("") {
                    if (random.nextBoolean()) words.random(random) else alphabet.random(random)
                }
                assertEquals(
                    words.any { text.contains(it) },
                    regex.containsMatchIn(text),
                    "containsMatchIn(${text.encodeToDebugString()}) for words $words",
                )
            }
        }
    }

    /** The added words plus near-miss mutations and random non-members. */
    private fun candidates(
        words: Set<String>,
        alphabet: List<String>,
        random: Random,
    ): Set<String> = buildSet {
        addAll(words)
        for (word in words) {
            add(word.drop(1))
            add(word.dropLast(1))
            add(word + alphabet.random(random))
            add(alphabet.random(random) + word)
        }
        repeat(10) {
            add((0 until random.nextInt(0, 6)).joinToString("") { alphabet.random(random) })
        }
    }

    // Candidates can contain lone surrogates, which break test report output on some platforms;
    // keep failure messages ASCII-only.
    private fun String.encodeToDebugString(): String =
        map { "\\u" + it.code.toString(16).padStart(4, '0') }.joinToString("")
}
