package dev.hsbrysk.regexptrie

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EscapeTest {
    @Test
    fun metaCharactersAreEscaped() {
        assertEquals("""(?:a\.b)""", RegexpTrie("a.b").toRegexString())
        assertEquals("""(?:a\+b\*c)""", RegexpTrie("a+b*c").toRegexString())
        assertEquals("""(?:\^foo\$)""", RegexpTrie("^foo$").toRegexString())
        assertEquals("""(?:a\|b)""", RegexpTrie("a|b").toRegexString())
        assertEquals("""(?:\(x\))""", RegexpTrie("(x)").toRegexString())
        assertEquals("""(?:\[x\])""", RegexpTrie("[x]").toRegexString())
        assertEquals("""(?:\{x\})""", RegexpTrie("{x}").toRegexString())
        assertEquals("""(?:a\\b)""", RegexpTrie("""a\b""").toRegexString())
        assertEquals("""(?:a\?)""", RegexpTrie("a?").toRegexString())
    }

    @Test
    fun singleMetaCharacterWord() {
        val trie = RegexpTrie(".")
        assertEquals("""(?:\.)""", trie.toRegexString())
        assertTrue(trie.toRegex().matches("."))
        assertFalse(trie.toRegex().matches("x"))
    }

    @Test
    fun metaCharactersInsideCharacterClass() {
        // `-`(0x2D), `]`(0x5D), `^`(0x5E) sorted by code point; all must be escaped in a class.
        assertEquals("""(?:a[\-\]\^])""", RegexpTrie("a-", "a]", "a^").toRegexString())
        // `.` and `|` need no escaping inside a class.
        assertEquals("(?:[.|])", RegexpTrie(".", "|").toRegexString())
    }

    @Test
    fun rangeEndpointsAreEscaped() {
        // `[`(0x5B), `\`(0x5C), `]`(0x5D), `^`(0x5E) form a consecutive run; both endpoints need
        // escaping inside a class.
        val words = listOf("[", "\\", "]", "^")
        val trie = RegexpTrie(words)
        assertEquals("""(?:[\[-\^])""", trie.toRegexString())

        val regex = trie.toRegex()
        for (word in words) {
            assertTrue(regex.matches(word), "should match $word")
        }
        assertFalse(regex.matches("Z")) // 0x5A, just below the range
        assertFalse(regex.matches("_")) // 0x5F, just above the range
    }

    @Test
    fun hyphenInsideRangeIsCoveredByTheRange() {
        // `,`(0x2C), `-`(0x2D), `.`(0x2E) collapse into a range whose endpoints need no
        // escaping; the `-` member is covered by the range itself.
        val words = listOf(",", "-", ".")
        val trie = RegexpTrie(words)
        assertEquals("(?:[,-.])", trie.toRegexString())

        val regex = trie.toRegex()
        for (word in words) {
            assertTrue(regex.matches(word), "should match $word")
        }
        assertFalse(regex.matches("+")) // 0x2B, just below the range
        assertFalse(regex.matches("/")) // 0x2F, just above the range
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
