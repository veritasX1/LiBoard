// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodSubtype
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyDetector
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardId
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.internal.KeyboardBuilder
import helium314.keyboard.keyboard.internal.KeyboardParams
import helium314.keyboard.keyboard.internal.UniqueKeysCache
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.RichInputMethodSubtype
import helium314.keyboard.latin.utils.SubtypeUtilsAdditional
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.test.Test

/**
 * Card 77ea3c4c (typing like Apple): replays Michelle's tap sequences (~/Team/Michelle/liboard-tippen,
 * TESTPLAN.md) against the real key detection and reports how many taps hit the intended key.
 * Measurement only, never fails: the numbers go to stdout and build/tippen/.
 * Folder via -Dliboard.tippen=… or env LIBOARD_TIPPEN; skipped if it does not exist.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [
    ShadowInputMethodManager2::class,
    ShadowProximityInfo::class,
])
class TapAccuracyTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val dir = File(System.getProperty("liboard.tippen") ?: System.getenv("LIBOARD_TIPPEN")
        ?: (System.getProperty("user.home") + "/Team/Michelle/liboard-tippen"))
    private val out = File("build/tippen").apply { mkdirs() }

    // Michelle's phone in portrait (1080 px wide, row pitch 145.7 px); detection only depends on proportions and gaps
    private val width = 1080
    private val height = 602

    @Test fun measure() {
        assumeTrue("no tap sequences in $dir", dir.isDirectory)
        val report = StringBuilder("# Treffer der Tastenerkennung (Karte 77ea3c4c)\n\n")
        // de_DE has its own keys for ü, ö, ä (qwertz+), like the iPhone; the English sentences are typed on it too
        val keyboard = buildKeyboard(SubtypeUtilsAdditional.createEmojiCapableAdditionalSubtype(Locale.GERMANY, "qwertz+", true))
        val geometry = Geometry(keyboard)
        File(out, "geometrie-de_DE.json").writeText(geometry.toJson().toString(1))
        val detector = KeyDetector().apply { setKeyboard(keyboard, 0f, 0f) }
        // sanity: the center of every key must hit that key (spacers excluded)
        val selfMiss = keyboard.sortedKeys.count { k ->
            !k.isSpacer && detector.detectHitKey(k.x + k.width / 2, k.y + k.height / 2) !== k
        }
        report.append("de_DE, qwertz+, ${keyboard.sortedKeys.size} Tasten, Tastenmitte daneben: $selfMiss\n\n")
        for (name in listOf("de", "en")) {
            val folder = File(dir, "folgen-$name")
            report.append("## $name\n\n")
            report.append("| Folge | Tipps | daneben roh (Michelle) | daneben absolut | daneben relativ |\n|---|---|---|---|---|\n")
            folder.listFiles { f -> f.name.endsWith(".json") }!!.sorted().forEach { file ->
                val data = JSONObject(file.readText())
                val modelKeys = data.getJSONObject("tastatur")
                var taps = 0; var rawMiss = 0; var absMiss = 0; var relMiss = 0
                val misses = StringBuilder()
                val sentences = data.getJSONArray("saetze")
                for (s in 0 until sentences.length()) {
                    val tapsJson = sentences.getJSONObject(s).getJSONArray("tipps")
                    for (t in 0 until tapsJson.length()) {
                        val tap = tapsJson.getJSONObject(t)
                        val wanted = tap.getString("taste")
                        val target = geometry.find(wanted) ?: continue
                        taps++
                        if (tap.getString("roh") != wanted) rawMiss++
                        val x = tap.getDouble("x"); val y = tap.getDouble("y")
                        // absolute: Michelle's coordinates as they are (keyboard width fraction, row units)
                        val abs = detector.detectHitKey(geometry.px(x), geometry.py(y))
                        if (abs !== target) { absMiss++; misses.append("${file.name} $s/$t $wanted → ${abs.name()} abs\n") }
                        // relative: same error measured in key widths, applied to the real key
                        val model = modelKeys.optJSONObject(wanted) ?: continue
                        val dx = (x - model.getDouble("x")) / model.getDouble("breite")
                        val dy = y - model.getDouble("y")
                        val rel = detector.detectHitKey(
                            (target.x + target.width / 2.0 + dx * target.width).roundToInt(),
                            (geometry.centerY(target) + dy * geometry.pitch).roundToInt())
                        if (rel !== target) { relMiss++; misses.append("${file.name} $s/$t $wanted → ${rel.name()} rel\n") }
                    }
                }
                fun pct(n: Int) = "%.1f %%".format(Locale.GERMAN, 100.0 * n / taps)
                report.append("| ${file.nameWithoutExtension} | $taps | ${pct(rawMiss)} | ${pct(absMiss)} | ${pct(relMiss)} |\n")
                File(out, "daneben-$name-${file.nameWithoutExtension}.txt").writeText(misses.toString())
            }
            report.append("\n")
        }
        File(out, "BERICHT.md").writeText(report.toString())
        println(report)
    }

    private fun Key?.name() = this?.let { it.label ?: it.code.toString() } ?: "nichts"

    /** Real key positions, addressed with Michelle's key names. */
    private class Geometry(val keyboard: Keyboard) {
        val keys = keyboard.sortedKeys
        val rows = keys.groupBy { it.y }.toSortedMap().values.toList()
        private val q = find("q") ?: find("a")!!
        val pitch = rows[1].first().y - rows[0].first().y.toDouble()

        fun find(name: String): Key? = keys.firstOrNull { when (name) {
            "shift" -> it.code == KeyCode.SHIFT
            "delete" -> it.code == KeyCode.DELETE
            "space" -> it.code == ' '.code
            "period" -> it.code == '.'.code
            else -> name.length == 1 && it.code == name[0].code
        } }
        fun centerY(key: Key) = key.y + key.height / 2.0
        fun px(x: Double) = (x * keyboard.mOccupiedWidth).roundToInt()
        // row k of Michelle's model spans y in [k, k+1]; map onto the real row k
        fun py(y: Double): Int {
            val k = y.toInt().coerceIn(0, rows.size - 1)
            val row = rows[k].first()
            return (centerY(row) + (y - k - 0.5) * pitch).roundToInt()
        }
        fun toJson() = JSONObject().apply {
            put("breite_px", keyboard.mOccupiedWidth); put("hoehe_px", keyboard.mOccupiedHeight); put("zeilenabstand_px", pitch)
            put("tasten", JSONArray().apply { keys.forEach { k -> put(JSONObject().apply {
                put("label", k.label ?: ""); put("code", k.code)
                put("x", k.x.toDouble() / keyboard.mOccupiedWidth); put("breite", k.width.toDouble() / keyboard.mOccupiedWidth)
                put("zeile", rows.indexOfFirst { r -> k in r }); put("y_px", k.y); put("hoehe_px", k.height)
            }) } })
        }
    }

    private fun buildKeyboard(subtype: InputMethodSubtype): Keyboard {
        val layoutParams = KeyboardLayoutSet.Params()
        fun set(field: String, value: Any) = KeyboardLayoutSet.Params::class.java.getDeclaredField(field)
            .apply { isAccessible = true }.set(layoutParams, value)
        set("editorInfo", EditorInfo())
        set("subtype", RichInputMethodSubtype.get(subtype))
        set("keyboardWidth", width)
        set("keyboardHeight", height)
        val builder = KeyboardBuilder(latinIME, KeyboardParams(UniqueKeysCache.NO_CACHE))
        builder.load(KeyboardId(KeyboardElement.ALPHABET, layoutParams))
        return builder.build()
    }
}
