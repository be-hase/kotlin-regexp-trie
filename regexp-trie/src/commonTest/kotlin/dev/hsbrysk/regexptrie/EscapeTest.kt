package dev.hsbrysk.regexptrie

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EscapeTest {
    @Test
    fun metaCharactersAreEscaped() {
        assertEquals("""(?:a\.b)""", RegexpTrie.of("a.b").toRegexString())
        assertEquals("""(?:a\+b\*c)""", RegexpTrie.of("a+b*c").toRegexString())
        assertEquals("""(?:\^foo\$)""", RegexpTrie.of("^foo$").toRegexString())
        assertEquals("""(?:a\|b)""", RegexpTrie.of("a|b").toRegexString())
        assertEquals("""(?:\(x\))""", RegexpTrie.of("(x)").toRegexString())
        assertEquals("""(?:\[x\])""", RegexpTrie.of("[x]").toRegexString())
        assertEquals("""(?:\{x\})""", RegexpTrie.of("{x}").toRegexString())
        assertEquals("""(?:a\\b)""", RegexpTrie.of("""a\b""").toRegexString())
        assertEquals("""(?:a\?)""", RegexpTrie.of("a?").toRegexString())
    }

    @Test
    fun singleMetaCharacterWord() {
        val trie = RegexpTrie.of(".")
        assertEquals("""(?:\.)""", trie.toRegexString())
        assertTrue(trie.toRegex().matches("."))
        assertFalse(trie.toRegex().matches("x"))
    }

    @Test
    fun metaCharactersInsideCharacterClass() {
        // `-`(0x2D), `]`(0x5D), `^`(0x5E) sorted by code point; all must be escaped in a class.
        assertEquals("""(?:a[\-\]\^])""", RegexpTrie.of("a-", "a]", "a^").toRegexString())
        // `.` and `|` need no escaping inside a class.
        assertEquals("(?:[.|])", RegexpTrie.of(".", "|").toRegexString())
    }

    @Test
    fun escapedPatternsCompileAndMatch() {
        val words = listOf("a.b", "a+b*c", "^foo$", "(x)", "[x]", "{x}", """a\b""", "a-", "a]", "a^", ".", "|")
        val regex = RegexpTrie.union(words)
        for (word in words) {
            assertTrue(regex.matches(word), "should match $word")
        }
        assertFalse(regex.matches("aXb"))
        assertFalse(regex.matches("foo"))
    }
}
