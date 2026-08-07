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
        assertEquals("(?:[a-c])", RegexpTrie("a", "b", "c").toRegexString())
        assertEquals("(?:a[bc])", RegexpTrie("ab", "ac").toRegexString())
    }

    @Test
    fun twoConsecutiveCharactersStayFlat() {
        // `[ab]` is shorter than `[a-b]`; ranges only pay off from 3 characters.
        assertEquals("(?:[ab])", RegexpTrie("a", "b").toRegexString())
    }

    @Test
    fun characterClassRanges() {
        assertEquals("(?:[0-9])", RegexpTrie(('0'..'9').map { it.toString() }).toRegexString())
        assertEquals("(?:[abx-z])", RegexpTrie("a", "b", "x", "y", "z").toRegexString())
        assertEquals("(?:[a-cm-o])", RegexpTrie("a", "b", "c", "m", "n", "o").toRegexString())
    }

    @Test
    fun optionalCharacterClassRange() {
        assertEquals("(?:x[a-c]?)", RegexpTrie("x", "xa", "xb", "xc").toRegexString())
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
