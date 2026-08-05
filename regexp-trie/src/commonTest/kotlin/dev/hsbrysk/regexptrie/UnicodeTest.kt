package dev.hsbrysk.regexptrie

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UnicodeTest {
    // Built at runtime: the Kotlin/JS compiler cannot serialize a lone surrogate string
    // *literal* into the emitted .js file and replaces it with `?`, which would silently turn
    // these tests into something else entirely.
    private val loneHighSurrogate = Char(0xD83D).toString()

    @Test
    fun bmpCharactersUseCharacterClass() {
        assertEquals("(?:あ[いう])", RegexpTrie.of("あい", "あう").toRegexString())
    }

    @Test
    fun surrogatePairsAreNeverPutInCharacterClass() {
        // Putting surrogate halves into `[...]` would break matching on the JVM, which matches
        // character classes per code point.
        val trie = RegexpTrie.of("😀", "😁")
        assertEquals("(?:😀|😁)", trie.toRegexString())

        val regex = trie.toRegex()
        assertTrue(regex.matches("😀"))
        assertTrue(regex.matches("😁"))
        assertFalse(regex.matches(loneHighSurrogate))
        assertFalse(regex.matches("a"))
    }

    @Test
    fun surrogatePairsMixedWithBmpCharacters() {
        val trie = RegexpTrie.of("😀", "a")
        assertEquals("(?:😀|a)", trie.toRegexString())
        assertTrue(trie.toRegex().matches("😀"))
        assertTrue(trie.toRegex().matches("a"))
    }

    @Test
    fun surrogatePairsSharesPrefix() {
        assertEquals("(?:😀[ab])", RegexpTrie.of("😀a", "😀b").toRegexString())
    }

    @Test
    fun optionalSurrogatePairIsGrouped() {
        // `😀?` would quantify only the low surrogate on JS, so the pair must be grouped.
        val trie = RegexpTrie.of("a", "a😀")
        assertEquals("(?:a(?:😀)?)", trie.toRegexString())

        val regex = trie.toRegex()
        assertTrue(regex.matches("a"))
        assertTrue(regex.matches("a😀"))
        assertFalse(regex.matches("a$loneHighSurrogate"))
    }

    @Test
    fun isolatedSurrogateDoesNotCrash() {
        assertEquals("(?:$loneHighSurrogate)", RegexpTrie.of(loneHighSurrogate).toRegexString())
    }
}
