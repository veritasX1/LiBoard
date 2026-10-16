// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.content.Context
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.dictionary.DictionaryFactory
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.DictionaryInfoUtils
import helium314.keyboard.latin.utils.Log
import java.io.File
import java.util.Locale
import kotlin.math.ln

/**
 * Card 77ea3c4c step 2: how likely is each next letter, given the letters of the current word so far?
 * Built once per language from the main dictionary (most frequent words only), queried on every touch.
 *
 * Layout: one node per prefix, children of a node are consecutive, sorted by char.
 * A query walks the prefix (a few array reads), so it never slows down typing.
 */
class LetterTrie private constructor(
    private val chars: CharArray,
    private val firstChild: IntArray,
    private val childCount: ByteArray,
    private val weight: FloatArray,
) {
    val nodes get() = chars.size

    /** Node of [prefix] (case-insensitive), or -1 if no frequent word starts like that. */
    fun node(prefix: CharSequence): Int {
        var n = 0
        for (c in prefix) {
            n = child(n, Character.toLowerCase(c))
            if (n < 0) return -1
        }
        return n
    }

    /** Probability that the word continues with [codePoint] after [node]. */
    fun probability(node: Int, codePoint: Int): Float {
        if (node < 0 || codePoint > Char.MAX_VALUE.code) return 0f
        val c = child(node, Character.toLowerCase(codePoint.toChar()))
        return if (c < 0) 0f else weight[c] / weight[node]
    }

    /** Probability that the word ends after [node]; 0 at the root and for prefixes no frequent word starts with. */
    fun endProbability(node: Int): Float {
        if (node <= 0) return 0f
        var children = 0f
        val first = firstChild[node]
        for (i in first until first + (childCount[node].toInt() and 0xFF)) children += weight[i]
        return ((weight[node] - children) / weight[node]).coerceAtLeast(0f)
    }

    private fun child(node: Int, c: Char): Int {
        val first = firstChild[node]
        for (i in first until first + (childCount[node].toInt() and 0xFF)) {
            if (chars[i] == c) return i
            if (chars[i] > c) return -1
        }
        return -1
    }

    companion object {
        private const val TAG = "LetterTrie"

        /** Words beyond this rank add little and cost memory (60k words ≈ 180k nodes ≈ 2 MB for de). */
        const val MAX_WORDS = 60_000

        /**
         * Reads a read-only main dictionary (format 202, see FormatSpec) without the native library.
         * Returns null for other formats.
         */
        fun fromDictionary(bytes: ByteArray, maxWords: Int = MAX_WORDS): LetterTrie? {
            val words = readWords(bytes) ?: return null
            if (words.isEmpty()) return null
            words.sortByDescending { it.second }
            val top = words.take(maxWords)
                .groupBy({ it.first.lowercase(Locale.ROOT) }, { it.second })
                // probability byte is logarithmic: Zipf over the German list gives ~32 steps per factor 10
                .map { (w, p) -> w to p.sumOf { Math.pow(10.0, it / 32.0) } }
                .sortedBy { it.first }
            return build(top)
        }

        fun fromWords(words: List<Pair<String, Double>>) =
            build(words.groupBy({ it.first.lowercase(Locale.ROOT) }, { it.second }).map { (w, f) -> w to f.sum() }.sortedBy { it.first })

        private fun build(sorted: List<Pair<String, Double>>): LetterTrie {
            val cumulative = DoubleArray(sorted.size + 1)
            sorted.forEachIndexed { i, (_, f) -> cumulative[i + 1] = cumulative[i] + f }
            val chars = ArrayList<Char>(); val first = ArrayList<Int>(); val count = ArrayList<Int>(); val weight = ArrayList<Float>()
            chars.add(' '); first.add(0); count.add(0); weight.add(cumulative.last().toFloat())
            // breadth first: node, word range [lo, hi), depth
            val queue = ArrayDeque<IntArray>()
            queue.add(intArrayOf(0, 0, sorted.size, 0))
            while (queue.isNotEmpty()) {
                val (node, lo0, hi, depth) = queue.removeFirst()
                var lo = lo0
                while (lo < hi && sorted[lo].first.length <= depth) lo++ // words ending here
                first[node] = chars.size
                var n = 0
                var i = lo
                while (i < hi) {
                    val c = sorted[i].first[depth]
                    var j = i + 1
                    while (j < hi && sorted[j].first[depth] == c) j++
                    val child = chars.size
                    chars.add(c); first.add(0); count.add(0); weight.add((cumulative[j] - cumulative[i]).toFloat())
                    queue.add(intArrayOf(child, i, j, depth + 1))
                    n++
                    i = j
                }
                count[node] = n.coerceAtMost(255)
            }
            return LetterTrie(chars.toCharArray(), first.toIntArray(), ByteArray(count.size) { count[it].toByte() }, weight.toFloatArray())
        }

        private fun readWords(b: ByteArray): MutableList<Pair<String, Int>>? {
            fun u8(p: Int) = b[p].toInt() and 0xFF
            if (b.size < 12 || (u8(0) shl 24 or (u8(1) shl 16) or (u8(2) shl 8) or u8(3)) != 0x9BC13AFE.toInt()) return null
            val version = u8(4) shl 8 or u8(5)
            if (version != 202) {
                Log.i(TAG, "dictionary version $version not supported")
                return null
            }
            val headerSize = u8(8) shl 24 or (u8(9) shl 16) or (u8(10) shl 8) or u8(11)
            val words = ArrayList<Pair<String, Int>>(220_000)
            val word = StringBuilder()
            var p = 0
            // returns code point, or -1 for the terminator; advances p
            fun readChar(): Int {
                val c = u8(p)
                if (c == 0x1F) { p++; return -1 }
                if (c < 0x20) { val cp = c shl 16 or (u8(p + 1) shl 8) or u8(p + 2); p += 3; return cp }
                p++
                return c
            }
            // iterative depth first over node arrays: (position of next node in array, nodes left, word length)
            val stack = ArrayDeque<IntArray>()
            var count = u8(headerSize)
            p = headerSize + 1
            if (count and 0x80 != 0) { count = (count and 0x7F) shl 8 or u8(p); p++ }
            stack.add(intArrayOf(p, count, 0))
            try {
                while (stack.isNotEmpty()) {
                    val top = stack.last()
                    if (top[1] == 0) { stack.removeLast(); continue }
                    top[1]--
                    p = top[0]
                    word.setLength(top[2])
                    val flags = u8(p++)
                    if (flags and 0x20 != 0) {
                        while (true) { val c = readChar(); if (c < 0) break; word.appendCodePoint(c) }
                    } else word.appendCodePoint(readChar())
                    val probability = if (flags and 0x10 != 0) u8(p++) else -1
                    val addressSize = (flags and 0xC0) shr 6
                    var child = -1
                    if (addressSize > 0) {
                        var offset = 0
                        repeat(addressSize) { offset = offset shl 8 or u8(p + it) }
                        child = p + offset // relative to the address field
                        p += addressSize
                    }
                    if (flags and 0x08 != 0) p += u8(p) shl 8 or u8(p + 1) // shortcut list, size includes itself
                    if (flags and 0x04 != 0) { // bigrams
                        while (true) {
                            val f = u8(p++)
                            p += (f and 0x30) shr 4
                            if (f and 0x80 == 0) break
                        }
                    }
                    top[0] = p
                    if (probability >= 0 && flags and 0x02 == 0 && word.codePointCount(0, word.length) == word.length)
                        words.add(word.toString() to probability)
                    if (child >= 0) {
                        var n = u8(child)
                        var q = child + 1
                        if (n and 0x80 != 0) { n = (n and 0x7F) shl 8 or u8(q); q++ }
                        stack.add(intArrayOf(q, n, word.length))
                    }
                }
            } catch (e: IndexOutOfBoundsException) {
                Log.w(TAG, "broken dictionary", e)
                return null
            }
            return words
        }
    }
}

/** Probabilities of the next letter for one touch; [of] is cheap. */
class NextLetterOdds(private val trie: LetterTrie, private val node: Int) {
    fun of(codePoint: Int) = trie.probability(node, codePoint)
    fun logOf(codePoint: Int, floor: Float) = ln(of(codePoint).coerceAtLeast(floor))
    fun ofWordEnd() = trie.endProbability(node)
}

/**
 * Glue between the touch handling (UI thread) and the current word. Loaded on the dictionary thread.
 */
object NextLetters {
    private const val TAG = "NextLetters"
    @Volatile private var trie: LetterTrie? = null
    @Volatile private var trieLocale: Locale? = null

    fun interface WordSource { fun wordBeforeCursor(): CharSequence }

    /** Letters of the current word before the cursor, set by LatinIME. */
    @JvmStatic var wordSource = WordSource { "" }

    /** Characters of fingers still down (rollover): typed, but not yet in the text. Set around key detection. */
    @JvmStatic var pending: CharSequence = ""

    @JvmStatic fun odds(): NextLetterOdds? {
        val t = trie ?: return null
        val settings = Settings.getValues() ?: return null
        if (!settings.mProbableKeys || settings.mInputAttributes.mIsPasswordField) return null
        val p = pending
        val cut = p.indexOfLast { !it.isLetter() }
        val node = when {
            p.isEmpty() -> t.node(wordSource.wordBeforeCursor())
            cut >= 0 -> t.node(p.subSequence(cut + 1, p.length)) // a pending space or punctuation ends the word
            else -> t.node(StringBuilder(wordSource.wordBeforeCursor()).append(p))
        }
        return if (node < 0) null else NextLetterOdds(t, node)
    }

    /** Call off the UI thread. Keeps the current model if the locale did not change. */
    @JvmStatic fun load(context: Context, locale: Locale) {
        if (locale == trieLocale && trie != null) return
        val file = mainDictionary(context, locale)
        val bytes = try { file?.readBytes() } catch (e: Exception) { null }
        val start = System.nanoTime()
        val t = bytes?.let { LetterTrie.fromDictionary(it) }
        Log.i(TAG, "$locale: ${t?.nodes ?: 0} nodes from ${file?.name} in ${(System.nanoTime() - start) / 1_000_000} ms")
        trie = t
        trieLocale = locale
    }

    private fun mainDictionary(context: Context, locale: Locale): File? {
        val (extracted, assets) = DictionaryFactory.getAvailableDictsForLocale(locale, context, false)
        val main = extracted.filter { it.name.substringBefore("_").substringBefore(".") == Dictionary.TYPE_MAIN }
            .sortedBy { !it.name.endsWith(DictionaryInfoUtils.USER_DICTIONARY_SUFFIX) }
        if (main.isNotEmpty()) return main.first()
        val asset = assets.firstOrNull { it.substringBefore("_") == Dictionary.TYPE_MAIN } ?: return null
        return DictionaryInfoUtils.extractAssetsDictionary(asset, locale, context)
    }
}
