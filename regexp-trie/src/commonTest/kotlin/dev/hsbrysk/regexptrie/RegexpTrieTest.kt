package dev.hsbrysk.regexptrie

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RegexpTrieTest {
    @Test
    fun canonicalExample() {
        val trie = RegexpTrie.of("foobar", "fooxar", "foozap", "fooza")
        assertEquals("(?:foo(?:bar|xar|zap?))", trie.toRegexString())
    }

    @Test
    fun singleWord() {
        assertEquals("(?:foo)", RegexpTrie.of("foo").toRegexString())
    }

    @Test
    fun singleCharacterWord() {
        assertEquals("(?:a)", RegexpTrie.of("a").toRegexString())
    }

    @Test
    fun characterClassOptimization() {
        assertEquals("(?:[abc])", RegexpTrie.of("a", "b", "c").toRegexString())
        assertEquals("(?:a[bc])", RegexpTrie.of("ab", "ac").toRegexString())
    }

    @Test
    fun singleCharacterClassCandidateIsNotWrappedInClass() {
        assertEquals("(?:ab)", RegexpTrie.of("ab").toRegexString())
    }

    @Test
    fun optionalSuffix() {
        assertEquals("(?:foo(?:bar)?)", RegexpTrie.of("foo", "foobar").toRegexString())
        assertEquals("(?:zap?)", RegexpTrie.of("za", "zap").toRegexString())
        assertEquals("(?:a[bc]?)", RegexpTrie.of("a", "ab", "ac").toRegexString())
    }

    @Test
    fun optionalAlternation() {
        assertEquals("(?:a(?:bc|de)?)", RegexpTrie.of("a", "abc", "ade").toRegexString())
    }

    @Test
    fun mixedAlternativesAndCharacterClass() {
        assertEquals("(?:ab|cd|[ef])", RegexpTrie.of("ab", "cd", "e", "f").toRegexString())
    }

    @Test
    fun deterministicOutputRegardlessOfInsertionOrder() {
        val words = listOf("foobar", "fooxar", "foozap", "fooza", "a", "ab", "ac")
        val expected = RegexpTrie.of(words).toRegexString()
        assertEquals(expected, RegexpTrie.of(words.reversed()).toRegexString())
        assertEquals(expected, RegexpTrie.of(words.sortedDescending()).toRegexString())
    }

    @Test
    fun duplicateAddsAreIdempotent() {
        val trie = RegexpTrie.of("foo", "foo", "bar")
        assertEquals(RegexpTrie.of("foo", "bar").toRegexString(), trie.toRegexString())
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
        assertEquals("(?:)", RegexpTrie.of("").toRegexString())
    }

    @Test
    fun emptyStringMakesWholePatternOptional() {
        assertEquals("(?:(?:foo)?)", RegexpTrie.of("foo", "").toRegexString())
    }

    @Test
    fun emptyStringPatternsCompileAndMatch() {
        val emptyOnly = RegexpTrie.of("").toRegex()
        assertTrue(emptyOnly.matches(""))
        assertFalse(emptyOnly.matches("a"))

        val optional = RegexpTrie.of("foo", "").toRegex()
        assertTrue(optional.matches(""))
        assertTrue(optional.matches("foo"))
        assertFalse(optional.matches("f"))
    }

    @Test
    fun veryLongWordDoesNotOverflowTheStack() {
        val word = "a".repeat(10_000)
        val trie = RegexpTrie.of(word, word + "b")
        assertEquals("(?:${word}b?)", trie.toRegexString())
        assertTrue(trie.toRegex().matches(word))
    }
}
