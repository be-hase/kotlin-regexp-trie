package dev.hsbrysk.regexptrie

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RegexpTrieTest {
    @Test
    fun canonicalExample() {
        val trie = RegexpTrie("foobar", "fooxar", "foozap", "fooza")
        assertEquals("(?:foo(?:bar|xar|zap?))", trie.toRegexString())
    }

    @Test
    fun singleWord() {
        assertEquals("(?:foo)", RegexpTrie("foo").toRegexString())
    }

    @Test
    fun singleCharacterWord() {
        assertEquals("(?:a)", RegexpTrie("a").toRegexString())
    }

    @Test
    fun characterClassOptimization() {
        assertEquals("(?:[abc])", RegexpTrie("a", "b", "c").toRegexString())
        assertEquals("(?:a[bc])", RegexpTrie("ab", "ac").toRegexString())
    }

    @Test
    fun latinOneCharactersNeverBecomeRanges() {
        // Below U+0100 an enumerated class compiles to java.util.regex's bitmap (O(1) membership)
        // while a range compiles to comparisons, so runs of ASCII/Latin-1 stay flat on purpose.
        assertEquals("(?:[0123456789])", RegexpTrie(('0'..'9').map { it.toString() }).toRegexString())
        assertEquals("(?:[abxyz])", RegexpTrie("a", "b", "x", "y", "z").toRegexString())
        assertEquals("(?:[¡¢£])", RegexpTrie("¡", "¢", "£").toRegexString()) // U+00A1..U+00A3
    }

    @Test
    fun characterClassRangesAboveLatinOne() {
        // `Ā`(U+0100), `ā`(U+0101), `Ă`(U+0102): the lowest code points that range-compress.
        assertEquals("(?:[Ā-Ă])", RegexpTrie("Ā", "ā", "Ă").toRegexString())
        // Mixed: flat ASCII singles followed by a range above U+00FF.
        assertEquals("(?:[abĀ-Ă])", RegexpTrie("a", "b", "Ā", "ā", "Ă").toRegexString())
    }

    @Test
    fun runStraddlingLatinOneBoundaryStaysFlat() {
        // `þ`(U+00FE), `ÿ`(U+00FF), `Ā`(U+0100): consecutive, but the run starts at or below
        // U+00FF, so it stays flat.
        assertEquals("(?:[þÿĀ])", RegexpTrie("þ", "ÿ", "Ā").toRegexString())
    }

    @Test
    fun twoConsecutiveCharactersStayFlat() {
        // `[ぁあ]` is shorter than `[ぁ-あ]`; ranges only pay off from 3 characters.
        assertEquals("(?:[ぁあ])", RegexpTrie("ぁ", "あ").toRegexString())
    }

    @Test
    fun optionalCharacterClassRange() {
        assertEquals("(?:x[ぁ-ぃ]?)", RegexpTrie("x", "xぁ", "xあ", "xぃ").toRegexString())
    }

    @Test
    fun singleCharacterClassCandidateIsNotWrappedInClass() {
        assertEquals("(?:ab)", RegexpTrie("ab").toRegexString())
    }

    @Test
    fun optionalSuffix() {
        assertEquals("(?:foo(?:bar)?)", RegexpTrie("foo", "foobar").toRegexString())
        assertEquals("(?:zap?)", RegexpTrie("za", "zap").toRegexString())
        assertEquals("(?:a[bc]?)", RegexpTrie("a", "ab", "ac").toRegexString())
    }

    @Test
    fun optionalAlternation() {
        assertEquals("(?:a(?:bc|de)?)", RegexpTrie("a", "abc", "ade").toRegexString())
    }

    @Test
    fun mixedAlternativesAndCharacterClass() {
        assertEquals("(?:ab|cd|[ef])", RegexpTrie("ab", "cd", "e", "f").toRegexString())
    }

    @Test
    fun deterministicOutputRegardlessOfInsertionOrder() {
        val words = listOf("foobar", "fooxar", "foozap", "fooza", "a", "ab", "ac")
        val expected = RegexpTrie(words).toRegexString()
        assertEquals(expected, RegexpTrie(words.reversed()).toRegexString())
        assertEquals(expected, RegexpTrie(words.sortedDescending()).toRegexString())
    }

    @Test
    fun duplicateAddsAreIdempotent() {
        val trie = RegexpTrie("foo", "foo", "bar")
        assertEquals(RegexpTrie("foo", "bar").toRegexString(), trie.toRegexString())
    }

    @Test
    fun dslBuilder() {
        val trie = buildRegexpTrie {
            +"foobar"
            +"fooxar"
            addAll(listOf("foozap", "fooza"))
        }
        assertEquals("(?:foo(?:bar|xar|zap?))", trie.toRegexString())
    }

    @Test
    fun fluentChaining() {
        val trie = RegexpTrie()
            .add("foo")
            .add("bar")
            .addAll(listOf("baz"))
        assertEquals("(?:ba[rz]|foo)", trie.toRegexString())
    }

    @Test
    fun emptyTrieMatchesNothing() {
        assertEquals("(?!)", RegexpTrie().toRegexString())
    }

    @Test
    fun emptyStringOnly() {
        assertEquals("(?:)", RegexpTrie("").toRegexString())
    }

    @Test
    fun emptyStringMakesWholePatternOptional() {
        assertEquals("(?:(?:foo)?)", RegexpTrie("foo", "").toRegexString())
    }

    @Test
    fun emptyStringPatternsCompileAndMatch() {
        val emptyOnly = RegexpTrie("").toRegex()
        assertTrue(emptyOnly.matches(""))
        assertFalse(emptyOnly.matches("a"))

        val optional = RegexpTrie("foo", "").toRegex()
        assertTrue(optional.matches(""))
        assertTrue(optional.matches("foo"))
        assertFalse(optional.matches("f"))
    }

    @Test
    fun veryLongWordDoesNotOverflowTheStack() {
        val word = "a".repeat(10_000)
        val trie = RegexpTrie(word, word + "b")
        assertEquals("(?:${word}b?)", trie.toRegexString())
        assertTrue(trie.toRegex().matches(word))
    }
}
