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
    private val loneLowSurrogate = Char(0xDE00).toString()

    @Test
    fun bmpCharactersUseCharacterClass() {
        assertEquals("(?:あ[いう])", RegexpTrie.of("あい", "あう").toRegexString())
    }

    @Test
    fun surrogatePairsAreNeverPutInCharacterClass() {
        // Unicode-aware engines (the JVM, JS with the `u` flag) match character classes per code
        // point, so surrogate halves inside `[...]` would not match the original pair.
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
        // On engines without Unicode mode, `😀?` would quantify only the low surrogate. Kotlin's
        // own regexes are Unicode-aware everywhere (Kotlin/JS compiles with the `u` flag), but
        // grouping keeps the generated pattern portable to any engine.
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

    @Test
    fun loneSurrogatesAreNeverMergedIntoCharacterClass() {
        // Sorted next to each other inside `[...]`, a lone high + low surrogate would combine
        // into a single code point (a class containing only 😀), matching neither added word.
        val trie = RegexpTrie.of(loneHighSurrogate, loneLowSurrogate)
        assertEquals("(?:$loneHighSurrogate|$loneLowSurrogate)", trie.toRegexString())

        val regex = trie.toRegex()
        assertTrue(regex.matches(loneHighSurrogate))
        assertTrue(regex.matches(loneLowSurrogate))
        assertFalse(regex.matches("😀"))
    }

    @Test
    fun combiningCharactersAndZwjSequencesMatchPerCodePoint() {
        // Grapheme clusters are handled per code point — exactly like a naive alternation would;
        // this pins that no grapheme-boundary handling sneaks in.
        val family = "\uD83D\uDC68\u200D\uD83D\uDC69" // man + ZWJ + woman (family ZWJ sequence)
        val umbrella = "\u2602\uFE0F" // umbrella + variation selector-16
        val accented = "e\u0301" // e + combining acute accent

        val regex = RegexpTrie.of(family, umbrella, accented).toRegex()
        assertTrue(regex.matches(family))
        assertTrue(regex.matches(umbrella))
        assertTrue(regex.matches(accented))
        assertFalse(regex.matches("👨")) // prefix of the ZWJ sequence is not a member
        assertFalse(regex.matches("☂"))
        assertFalse(regex.matches("e"))
    }

    @Test
    fun loneSurrogatesWithSharedPrefixAreNeverMergedIntoCharacterClass() {
        val trie = RegexpTrie.of("x$loneHighSurrogate", "x$loneLowSurrogate")
        assertEquals("(?:x(?:$loneHighSurrogate|$loneLowSurrogate))", trie.toRegexString())

        val regex = trie.toRegex()
        assertTrue(regex.matches("x$loneHighSurrogate"))
        assertTrue(regex.matches("x$loneLowSurrogate"))
        assertFalse(regex.matches("x😀"))
    }
}
