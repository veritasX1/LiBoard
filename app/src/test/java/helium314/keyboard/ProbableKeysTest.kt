// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.view.inputmethod.EditorInfo
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyDetector
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardId
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.LetterTrie
import helium314.keyboard.keyboard.NextLetterOdds
import helium314.keyboard.keyboard.internal.KeyboardBuilder
import helium314.keyboard.keyboard.internal.KeyboardParams
import helium314.keyboard.keyboard.internal.UniqueKeysCache
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.RichInputMethodSubtype
import helium314.keyboard.latin.utils.SubtypeUtilsAdditional
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Card 77ea3c4c step 2: the safety rules of the probability hit zones, against a language model that
 * pushes as hard as possible towards the wrong key.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [
    ShadowInputMethodManager2::class,
    ShadowProximityInfo::class,
])
class ProbableKeysTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val keyboard by lazy { buildKeyboard() }
    private val letters by lazy { keyboard.sortedKeys.filter { it.isLetter() } }

    private fun Key.isLetter() = code > 0 && Character.isLetter(code)
    private fun cx(k: Key) = k.x + k.width / 2f
    private fun cy(k: Key) = k.y + k.height / 2f

    /** All letters likely, except [unlikely], which never comes next. */
    private fun against(unlikely: Key?): KeyDetector.LetterPrior {
        val trie = LetterTrie.fromWords(letters.filter { it !== unlikely }.map { String(Character.toChars(it.code)) to 1.0 })
        return KeyDetector.LetterPrior { NextLetterOdds(trie, trie.node("")) }
    }

    private fun detector(prior: KeyDetector.LetterPrior?): KeyDetector {
        val d = KeyDetector()
        d.setKeyboard(keyboard, 0f, 0f)
        d.setLetterPrior(prior)
        return d
    }

    @Test fun coreAlwaysStaysOnItsKey() {
        val plain = detector(null)
        for (key in letters) {
            val d = detector(against(key))
            val core = KeyDetector.sCore * 0.99f
            for (fx in listOf(-core, 0f, core)) for (fy in listOf(-core, 0f, core)) {
                val x = (cx(key) + fx * key.width).toInt(); val y = (cy(key) + fy * key.height).toInt()
                if (plain.detectHitKey(x, y) !== key) continue // gaps between keys belong to no key's core
                assertEquals(key, d.detectHitKey(x, y), "core of ${key.label} at $fx/$fy")
            }
        }
    }

    @Test fun onlyLettersChangeAndOnlyTowardsTheNeighbour() {
        val plain = detector(null)
        var changed = 0
        for (unlikely in letters) {
            val d = detector(against(unlikely))
            for (y in 0 until keyboard.mOccupiedHeight step 3) for (x in 0 until keyboard.mOccupiedWidth step 3) {
                val before = plain.detectHitKey(x, y)
                val after = d.detectHitKey(x, y)
                if (before === after) continue
                changed++
                // Enter, Delete, Shift, "123", space: never taken, never given
                assertTrue(before!!.isLetter() && after!!.isLetter(), "($x, $y): ${before.label} → ${after?.label}")
                // outside the core of the touched key, in its half facing the neighbour
                val dx = (x - cx(before)) / before.width; val dy = (y - cy(before)) / before.height
                assertTrue(abs(dx) > KeyDetector.sCore || abs(dy) > KeyDetector.sCore, "core of ${before.label} lost at ($x, $y)")
                val nx = (cx(after) - cx(before)) / before.width; val ny = (cy(after) - cy(before)) / before.height
                assertTrue(dx * nx + dy * ny > 0, "($x, $y): ${before.label} → ${after.label} away from the neighbour")
            }
        }
        assertTrue(changed > 0, "the language model never changed anything")
    }

    @Test fun readsTheMainDictionary() {
        val trie = LetterTrie.fromDictionary(File("src/main/assets/dicts/main_de.dict").readBytes())!!
        val sch = trie.node("sch")
        // "sch" is mostly followed by w, l, r (Python check: w 21 %, l 19 %, e 5 %), hardly ever by x
        val e = trie.probability(sch, 'e'.code); val x = trie.probability(sch, 'x'.code)
        assertTrue(e > 100 * x && trie.probability(sch, 'w'.code) > 0.1f, "sch+e $e")
        assertTrue(x < 0.001f, "sch+x $x")
        assertEquals(-1, trie.node("qxq"))
        val gru = trie.probability(trie.node("Gr"), 'ü'.code)
        assertTrue(gru > 0f, "gr+ü $gru") // case-insensitive, umlauts
    }

    private fun buildKeyboard(): Keyboard {
        val layoutParams = KeyboardLayoutSet.Params()
        fun set(field: String, value: Any) = KeyboardLayoutSet.Params::class.java.getDeclaredField(field)
            .apply { isAccessible = true }.set(layoutParams, value)
        set("editorInfo", EditorInfo())
        set("subtype", RichInputMethodSubtype.get(SubtypeUtilsAdditional.createEmojiCapableAdditionalSubtype(Locale.GERMANY, "qwertz+", true)))
        set("keyboardWidth", 1080)
        set("keyboardHeight", 602)
        val builder = KeyboardBuilder(latinIME, KeyboardParams(UniqueKeysCache.NO_CACHE))
        builder.load(KeyboardId(KeyboardElement.ALPHABET, layoutParams))
        return builder.build()
    }
}
