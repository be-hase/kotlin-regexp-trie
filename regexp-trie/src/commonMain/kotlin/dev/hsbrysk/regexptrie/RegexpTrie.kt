package dev.hsbrysk.regexptrie

/**
 * Builds an optimized regular expression from a set of words, using a trie to factor out common
 * prefixes. For example, `foobar`, `fooxar`, `foozap` and `fooza` become
 * `(?:foo(?:bar|xar|zap?))`, which matches without the heavy backtracking a naive
 * `foobar|fooxar|foozap|fooza` alternation can trigger.
 *
 * This is a Kotlin Multiplatform port of Perl's
 * [Regexp::Trie](https://metacpan.org/pod/Regexp::Trie). The generated pattern only uses
 * non-capturing groups `(?:...)`, alternation `|`, character classes `[...]` (with ranges such
 * as `[ぁ-ぃ]` for consecutive code points above U+00FF) and the `?` quantifier, and every meta
 * character is escaped individually, so the output is identical and valid on every Kotlin
 * platform (JVM, JS, Wasm, Native).
 *
 * Words are added per code point, so words containing surrogate pairs (e.g. emoji) are handled
 * correctly on all platforms.
 *
 * An empty trie produces `(?!)`, a pattern that matches nothing.
 *
 * Instances are mutable builders and are not thread-safe.
 */
public class RegexpTrie public constructor(vararg words: String) {
    private val root = TrieNode()
    private var wordCount = 0

    /**
     * Creates a [RegexpTrie] containing all [words].
     */
    public constructor(words: Iterable<String>) : this() {
        addAll(words)
    }

    init {
        words.forEach { add(it) }
    }

    /**
     * Adds [word] to the trie. Adding the same word twice is a no-op.
     */
    public fun add(word: String): RegexpTrie {
        var node = root
        var index = 0
        while (index < word.length) {
            val end = if (word.hasSurrogatePairAt(index)) index + 2 else index + 1
            node = node.children.getOrPut(word.substring(index, end)) { TrieNode() }
            index = end
        }
        if (!node.isTerminal) {
            node.isTerminal = true
            wordCount++
        }
        return this
    }

    /**
     * Adds all [words] to the trie.
     */
    public fun addAll(words: Iterable<String>): RegexpTrie {
        words.forEach { add(it) }
        return this
    }

    /**
     * Adds this string to the trie; DSL sugar for [add] inside [buildRegexpTrie].
     */
    public operator fun String.unaryPlus() {
        add(this)
    }

    /**
     * Returns the optimized regular expression pattern for all added words, e.g.
     * `(?:foo(?:bar|xar|zap?))`. The output is deterministic: it depends only on the set of added
     * words, not on their insertion order. The pattern is always wrapped in a non-capturing group,
     * so it can be safely embedded in a larger pattern.
     */
    public fun toRegexString(): String {
        if (!root.isTerminal && root.children.isEmpty()) {
            return MATCH_NOTHING
        }
        val body = buildPattern(root) ?: ""
        // When the root is not terminal, a body starting with "(?:" can only be a single group
        // wrapping the whole pattern (alternatives always start with an escaped literal), so
        // wrapping it again would be redundant.
        return if (!root.isTerminal && body.startsWith("(?:")) body else "(?:$body)"
    }

    /**
     * Compiles [toRegexString] into a [Regex] with the given [options].
     *
     * Only options that do not change how the pattern itself is parsed are supported — in
     * practice the common ones, [RegexOption.IGNORE_CASE] and [RegexOption.MULTILINE]. JVM-only
     * options such as `COMMENTS` or `LITERAL` change pattern parsing and break the generated
     * pattern.
     *
     * Case folding details under [RegexOption.IGNORE_CASE] (e.g. Greek final sigma) follow the
     * platform's Regex engine and may differ slightly between platforms.
     */
    public fun toRegex(options: Set<RegexOption> = emptySet()): Regex = Regex(toRegexString(), options)

    /**
     * Compiles [toRegexString] into a [Regex] with the given [option].
     * See the [Set] overload of [toRegex] for the supported options.
     */
    public fun toRegex(option: RegexOption): Regex = toRegex(setOf(option))

    override fun toString(): String = "RegexpTrie(wordCount=$wordCount)"

    /**
     * Returns the pattern matching every word stored under the given node, or `null` when it is
     * a leaf (i.e. it only matches the empty suffix). [DeepRecursiveFunction] keeps the recursion
     * depth (proportional to the longest word) off the call stack.
     */
    private val buildPattern = DeepRecursiveFunction<TrieNode, String?> { node ->
        if (node.children.isEmpty()) {
            return@DeepRecursiveFunction null
        }

        val alternatives = mutableListOf<String>()
        // Single non-surrogate characters leading to a leaf; they can be merged into one
        // character class. Surrogates are excluded for two reasons: a lone high and a lone low
        // surrogate sorted next to each other inside `[...]` would combine into a single code
        // point (a class built from the lone surrogates 0xD83D and 0xDE00 becomes a class
        // containing only 😀), and Unicode-aware engines (the JVM, JS with the `u` flag) match
        // character classes per code point, so half of a surrogate pair inside a class would not
        // match the original pair.
        val charClassChars = mutableListOf<Char>()
        for ((edge, child) in node.children.entries.sortedBy { it.key }) {
            val sub = callRecursive(child)
            if (sub == null && edge.length == 1 && !edge[0].isSurrogate()) {
                charClassChars.add(edge[0])
            } else {
                alternatives.add(escapeLiteral(edge) + (sub ?: ""))
            }
        }

        val (combined, isAtom) = combine(alternatives, charClassChars)
        when {
            !node.isTerminal -> combined
            // A quantifier can be appended directly only to a single atom (a possibly escaped
            // character, a character class or a group); anything else must be grouped first.
            isAtom -> "$combined?"
            else -> "(?:$combined)?"
        }
    }

    private fun combine(
        alternatives: List<String>,
        charClassChars: List<Char>,
    ): Pair<String, Boolean> {
        val all = alternatives.toMutableList()
        when {
            charClassChars.size == 1 -> all.add(escapeLiteral(charClassChars[0].toString()))
            charClassChars.size > 1 -> all.add(buildCharClass(charClassChars))
        }
        return if (all.size == 1) {
            // The only entry is an atom when it came from the character class candidates.
            all[0] to alternatives.isEmpty()
        } else {
            all.joinToString("|", "(?:", ")") to true
        }
    }

    private class TrieNode {
        val children: MutableMap<String, TrieNode> = mutableMapOf()
        var isTerminal: Boolean = false
    }

    public companion object {
        // A negative lookahead that can never succeed; the conventional "match nothing" pattern.
        private const val MATCH_NOTHING = "(?!)"

        /**
         * Returns a [Regex] matching exactly the given [words], compiled with [options].
         * See [toRegex] for the supported options.
         */
        public fun union(
            vararg words: String,
            options: Set<RegexOption> = emptySet(),
        ): Regex = RegexpTrie(*words).toRegex(options)

        /**
         * Returns a [Regex] matching exactly the given [words], compiled with [options].
         * See [toRegex] for the supported options.
         */
        public fun union(
            words: Iterable<String>,
            options: Set<RegexOption> = emptySet(),
        ): Regex = RegexpTrie(words).toRegex(options)
    }
}

/**
 * Builds a [RegexpTrie] with a DSL, in the style of [buildString]:
 *
 * ```kotlin
 * val regex = buildRegexpTrie {
 *     +"foobar"
 *     +"fooxar"
 *     addAll(otherWords)
 * }.toRegex()
 * ```
 */
public fun buildRegexpTrie(block: RegexpTrie.() -> Unit): RegexpTrie = RegexpTrie().apply(block)

private fun String.hasSurrogatePairAt(index: Int): Boolean =
    this[index].isHighSurrogate() && index + 1 < length && this[index + 1].isLowSurrogate()

// Do not use `Regex.escape`; on the JVM it produces `\Q...\E` blocks, which would make the
// generated pattern differ between platforms. Escaping each meta character individually keeps
// the output identical everywhere.
private const val META_CHARS = "\\^\$.|?*+()[]{}"
private const val META_CHARS_IN_CHAR_CLASS = "\\]^-["

private fun escapeLiteral(edge: String): String = if (edge.length == 1 && edge[0] in META_CHARS) "\\" + edge else edge

private fun escapeInCharClass(char: Char): String =
    if (char in META_CHARS_IN_CHAR_CLASS) "\\" + char else char.toString()

/**
 * Renders [chars] (sorted by code point, distinct, non-surrogate) as a character class,
 * collapsing each maximal run of 3 or more consecutive code points into a range (`[ぁ-ぃ]`) —
 * but only when the whole run lies above U+00FF. `java.util.regex` compiles classes that
 * enumerate characters below U+0100 into a bitmap with O(1) membership tests, while a range
 * becomes a pair of comparisons that measurably loses to the bitmap; above U+00FF enumerations
 * fall back to a linear union chain and ranges win on both size and speed. Two-character runs
 * stay flat because `[ab]` is shorter than `[a-b]`. Every character that needs in-class escaping
 * is below U+0100, so range endpoints are never escaped and the only unescaped `-` in the output
 * is a range hyphen.
 */
private fun buildCharClass(chars: List<Char>): String = buildString {
    append('[')
    var start = 0
    while (start < chars.size) {
        var end = start
        while (end + 1 < chars.size && chars[end + 1] == chars[end] + 1) {
            end++
        }
        if (end - start >= 2 && chars[start] > '\u00FF') {
            append(chars[start])
            append('-')
            append(chars[end])
        } else {
            for (index in start..end) {
                append(escapeInCharClass(chars[index]))
            }
        }
        start = end + 1
    }
    append(']')
}
