// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.view.inputmethod.EditorInfo
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyDetector
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardId
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.MainKeyboardView
import helium314.keyboard.keyboard.LetterTrie
import helium314.keyboard.keyboard.NextLetterOdds
import helium314.keyboard.keyboard.internal.KeyboardBuilder
import helium314.keyboard.keyboard.internal.KeyboardParams
import helium314.keyboard.keyboard.internal.UniqueKeysCache
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.SureTaps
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
import kotlin.test.assertFalse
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

    /** Befund dbf9274c: the top edge of the top row, and a tap just above it, stay on the key – also with hit correction. */
    @Test fun topRowReachesUpToTheStrip() {
        val d = detector(null)
        d.setHitCorrectionY(-MainKeyboardView.hitCorrection(16, keyboard.mMostCommonKeyHeight)) // 6 dp at 2.625
        val top = keyboard.sortedKeys.filter { !it.isSpacer && it.y == keyboard.sortedKeys.minOf { k -> k.y } }
        assertTrue(top.size >= 10, "top row: ${top.size} keys")
        for (key in top) for (y in listOf(key.y + 1, key.y - 1, key.y - 30)) {
            assertEquals(key, d.detectHitKey(cx(key).toInt(), y), "${key.label} at y $y (row top ${key.y})")
        }
    }

    /**
     * Michelle 16.10.: a tap 2–11 px inside the top edge of space became "v", one on Shift became "a". The hit correction
     * only moves between letters – a function key is never taken and never given, with or without language model.
     */
    @Test fun hitCorrectionLeavesFunctionKeysAlone() {
        val plain = detector(null)
        val correction = -MainKeyboardView.hitCorrection(16, keyboard.mMostCommonKeyHeight) // 6 dp at 2.625
        for (prior in listOf(null, against(null))) {
            val d = detector(prior).apply { setHitCorrectionY(correction) }
            for (y in 0 until keyboard.mOccupiedHeight step 2) for (x in 0 until keyboard.mOccupiedWidth step 3) {
                val before = plain.detectHitKey(x, y)
                val after = d.detectHitKey(x, y)
                if (before == null || before === after) continue
                assertTrue(before.isLetter() && after != null && after.isLetter(), "($x, $y): ${before.label ?: before.code} → ${after?.label ?: after?.code}")
            }
        }
        val space = keyboard.getKey(' '.code)!!
        val d = detector(against(null)).apply { setHitCorrectionY(correction) }
        for (dy in listOf(1, 2, 10, 11)) assertEquals(space, d.detectHitKey(cx(space).toInt(), space.y + dy), "space top + $dy")
    }

    /**
     * Michelle 16.10. (0.1.5): 3 px above the visible top of space became "v". The lower half of that gap is space if the
     * word more likely ends than goes on with the letter above; the upper half and a keyboard without model stay a letter.
     */
    @Test fun gapAboveSpaceFollowsWordEnd() {
        val space = keyboard.getKey(' '.code)!!
        val gap = keyboard.mVerticalGap
        val x = cx(space).toInt()
        val above = detector(null).detectHitKey(x, space.y - gap + 1)!!
        assertTrue(above.isLetter(), "above space: ${above.code}")
        val letter = String(Character.toChars(above.code))
        fun model(endWeight: Double, letterWeight: Double): KeyDetector.LetterPrior {
            val trie = LetterTrie.fromWords(listOf("ab" to endWeight, "ab$letter" to letterWeight))
            return KeyDetector.LetterPrior { NextLetterOdds(trie, trie.node("ab")) }
        }
        val correction = -MainKeyboardView.hitCorrection(16, keyboard.mMostCommonKeyHeight)
        val wordEnds = detector(model(10.0, 1.0)).apply { setHitCorrectionY(correction) }
        val wordGoesOn = detector(model(1.0, 10.0)).apply { setHitCorrectionY(correction) }
        val plain = detector(null).apply { setHitCorrectionY(correction) }
        for (dy in listOf(1, 3, gap / 2 - 1)) {
            assertEquals(space, wordEnds.detectHitKey(x, space.y - dy), "word ends, space top - $dy")
            assertEquals(above, wordGoesOn.detectHitKey(x, space.y - dy), "word goes on, space top - $dy")
            assertEquals(above, plain.detectHitKey(x, space.y - dy), "no model, space top - $dy")
        }
        for (dy in listOf(gap / 2 + 2, gap - 1)) assertEquals(above, wordEnds.detectHitKey(x, space.y - dy), "upper half, space top - $dy")
    }

    /** Step 3: which letters of [word] count as surely tapped, tapping each key at (center + [offset] × key size). */
    private fun KeyDetector.sure(word: String, offset: Map<Int, Float> = emptyMap()) = word.codePoints().toArray().let { cps ->
        BooleanArray(cps.size) { i ->
            val k = keyboard.getKey(cps[i]) ?: keyboard.getKey(Character.toLowerCase(cps[i]))!!
            val o = offset[i] ?: 0f
            isSureTap(cps[i], (cx(k) + o * k.width).toInt(), cy(k).toInt())
        }
    }

    @Test fun sureTapsAreNotTreatedAsTypos() {
        val d = detector(null)
        d.setHitCorrectionY(-MainKeyboardView.hitCorrection(16, keyboard.mMostCommonKeyHeight))
        // Befund 5542ee71: u → ü has its own key on qwertz+, and the doubled r is dropped
        assertTrue(SureTaps.vetoes("schnurrt", d.sure("schnurrt"), "schnürt", d))
        assertTrue(SureTaps.vetoes("Schnurrt", d.sure("Schnurrt"), "Schnürt", d))
        // TESTPLAN Abnahme 5: never split a word typed surely
        assertTrue(SureTaps.vetoes("umbrechen", d.sure("umbrechen"), "um brechen", d))
        // a surely tapped p is meant, its neighbour o is not a typo fix …
        assertTrue(SureTaps.vetoes("hallp", d.sure("hallp"), "hallo", d))
        // … but at the edge of the key it may well have been the o
        assertFalse(SureTaps.vetoes("hallp", d.sure("hallp", mapOf(4 to -0.4f)), "hallo", d))
        // spelling stays correctable: t and d are no neighbours, and forgotten letters may be added
        assertFalse(SureTaps.vetoes("Standart", d.sure("Standart"), "Standard", d))
        assertFalse(SureTaps.vetoes("Wasserkoher", d.sure("Wasserkoher"), "Wasserkocher", d))
        // accents without their own key stay correctable (é is only on long press)
        assertFalse(SureTaps.vetoes("cafe", d.sure("cafe"), "café", d))
        // nothing typed surely → no veto
        assertFalse(SureTaps.vetoes("hallp", BooleanArray(5), "hallo", d))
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
