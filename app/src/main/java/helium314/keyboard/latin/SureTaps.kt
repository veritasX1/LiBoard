// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import java.text.Normalizer

/**
 * Card 77ea3c4c step 3 "Autokorrektur-Disziplin": a letter tapped inside the core of its key was meant. The
 * autocorrection may still fix spelling and add forgotten letters, but it must not treat a surely tapped letter
 * as a typo: not replace it by a neighbouring key, not by its accented or plain variant when that has its own key
 * (u → ü on qwertz+), not drop it (a doubled letter), and not split a word whose letters were all tapped surely.
 */
object SureTaps {
    interface Keys {
        fun areNeighbours(a: Int, b: Int): Boolean
        fun hasKey(code: Int): Boolean
    }

    /** True if correcting [typed] to [correction] would undo a surely tapped letter ([sure] per code point). */
    fun vetoes(typed: String, sure: BooleanArray, correction: String, keys: Keys): Boolean {
        val a = typed.lowercase().codePoints().toArray()
        val b = correction.lowercase().codePoints().toArray()
        fun sure(i: Int) = sure.getOrElse(i) { false }
        if (a.indices.none { sure(it) }) return false
        val allSure = a.indices.all { sure(it) }
        // edit distance, then walk back along one cheapest alignment
        val d = Array(a.size + 1) { i -> IntArray(b.size + 1) { j -> if (i == 0) j else if (j == 0) i else 0 } }
        for (i in 1..a.size) for (j in 1..b.size)
            d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        var i = a.size
        var j = b.size
        while (i > 0 || j > 0) {
            if (i > 0 && j > 0 && d[i][j] == d[i - 1][j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1) {
                val x = a[i - 1]
                val y = b[j - 1]
                if (x != y && sure(i - 1) && (keys.areNeighbours(x, y) || (sameBase(x, y) && keys.hasKey(y)))) return true
                i--; j--
            } else if (i > 0 && d[i][j] == d[i - 1][j] + 1) {
                if (sure(i - 1)) return true // a surely tapped letter would be dropped
                i--
            } else {
                if (b[j - 1] == ' '.code && allSure) return true // "umbrechen" never becomes "um brechen"
                j--
            }
        }
        return false
    }

    private fun sameBase(x: Int, y: Int) = base(x) == base(y)

    private fun base(c: Int) = Normalizer.normalize(String(Character.toChars(c)), Normalizer.Form.NFD).codePointAt(0)
}
