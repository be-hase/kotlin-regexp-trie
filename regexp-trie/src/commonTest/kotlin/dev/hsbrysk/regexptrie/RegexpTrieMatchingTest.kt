package dev.hsbrysk.regexptrie

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RegexpTrieMatchingTest {
    private val words = listOf(
        "java", "javascript", "typescript", "kotlin", "scala", "swift", "rust", "go", "golang",
        "python", "ruby", "perl", "php", "haskell", "ocaml", "erlang", "elixir", "clojure",
        "c", "c++", "c#", "objective-c", "f#", "visual basic", "fortran", "cobol", "lisp",
        "プログラミング", "プログラム", "正規表現", "正規化", "トライ木", "トライアル",
        "😀", "😀😁", "a😀b",
    )

    @Test
    fun matchesAllAddedWords() {
        val regex = RegexpTrie.union(words)
        for (word in words) {
            assertTrue(regex.matches(word), "should match $word")
        }
    }

    @Test
    fun doesNotMatchOtherWords() {
        val regex = RegexpTrie.union(words)
        for (word in listOf("j", "jav", "javascripts", "kotlin2", "goland", "プログ", "正規", "😁😀", "")) {
            assertFalse(regex.matches(word), "should not match $word")
        }
    }

    @Test
    fun containsMatchIn() {
        val regex = RegexpTrie.union(words)
        assertTrue(regex.containsMatchIn("I love kotlin!"))
        assertTrue(regex.containsMatchIn("正規表現は楽しい"))
        assertFalse(regex.containsMatchIn("I love K0tlin!"))
    }

    @Test
    fun findAll() {
        val regex = RegexpTrie.union("foobar", "fooxar", "foozap", "fooza")
        val found = regex.findAll("foobar fooza foozap").map { it.value }.toList()
        assertEquals(listOf("foobar", "fooza", "foozap"), found)
    }

    @Test
    fun ignoreCaseOption() {
        val regex = RegexpTrie.union(listOf("foo", "bar"), setOf(RegexOption.IGNORE_CASE))
        assertTrue(regex.matches("FOO"))
        assertTrue(regex.matches("Bar"))
        assertFalse(regex.matches("baz"))

        val singleOption = RegexpTrie("foo").toRegex(RegexOption.IGNORE_CASE)
        assertTrue(singleOption.matches("FoO"))
    }

    @Test
    fun emptyUnionMatchesNothing() {
        val regex = RegexpTrie.union(emptyList())
        assertFalse(regex.matches(""))
        assertFalse(regex.matches("a"))
        assertFalse(regex.containsMatchIn("abc"))
    }

    @Test
    fun prefixSets() {
        val regex = RegexpTrie.union("a", "ab", "abc", "b")
        assertTrue(regex.matches("a"))
        assertTrue(regex.matches("ab"))
        assertTrue(regex.matches("abc"))
        assertTrue(regex.matches("b"))
        assertFalse(regex.matches("abcd"))
        assertFalse(regex.matches("bc"))
    }
}
