// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodSubtype
import androidx.core.content.edit
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyDetector
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardId
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.LetterTrie
import helium314.keyboard.keyboard.MainKeyboardView
import helium314.keyboard.keyboard.NextLetterOdds
import helium314.keyboard.keyboard.internal.KeyboardBuilder
import helium314.keyboard.keyboard.internal.KeyboardParams
import helium314.keyboard.keyboard.internal.UniqueKeysCache
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.RichInputMethodSubtype
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.utils.prefs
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
    // Olaf's phone (Michelle 16.10.: 1080×2400, rows 146 px apart, keys 108 px high, gaps 38 px vertical and 21–22 px
    // horizontal): key gap 1.75 and 586 px give the same key edges to ±1 px
    private val width = 1080
    private val height = 586
    private val keyGapScale = 1.75f
    private val density = 2.625f // 1080 px = 411 dp
    private val defaultDp = 6    // config_keyboard_hit_correction
    private val corrections = listOf(0, 4, defaultDp, 8, 10)

    @Test fun measure() {
        assumeTrue("no tap sequences in $dir", dir.isDirectory)
        val report = StringBuilder("# Treffer der Tastenerkennung (Karte 77ea3c4c)\n\n")
        // de_DE has its own keys for ü, ö, ä (qwertz+), like the iPhone; the English sentences are typed on it too
        val keyboard = buildKeyboard(SubtypeUtilsAdditional.createEmojiCapableAdditionalSubtype(Locale.GERMANY, "qwertz+", true))
        val geometry = Geometry(keyboard)
        File(out, "geometrie-de_DE.json").writeText(geometry.toJson().toString(1))
        val detector = KeyDetector().apply { setKeyboard(keyboard, 0f, 0f) }
        fun correct(dp: Int) = detector.setHitCorrectionY(
            -MainKeyboardView.hitCorrection((dp * density).roundToInt(), keyboard.mMostCommonKeyHeight))
        // sanity: the center of every key must hit that key (spacers excluded), with and without correction
        val selfMiss = corrections.associateWith { dp ->
            correct(dp)
            keyboard.sortedKeys.count { k -> !k.isSpacer && detector.detectHitKey(k.x + k.width / 2, k.y + k.height / 2) !== k }
        }
        report.append("de_DE, qwertz+, ${keyboard.sortedKeys.size} Tasten. Tastenmitte daneben je Ausgleich: $selfMiss\n")
        report.append("Ausgleich = Tastenwahl um so viele dp nach oben (Dichte $density), App-Standard $defaultDp dp.\n\n")
        for (name in listOf("de", "en")) {
            val folder = File(dir, "folgen-$name")
            report.append("## $name: Tipps auf der falschen Taste\n\n")
            report.append("| Folge | Tipps | roh (Michelle) | ${corrections.joinToString(" | ") { "$it dp" }} |\n")
            report.append("|---|---|---|${corrections.joinToString("") { "---|" }}\n")
            folder.listFiles { f -> f.name.endsWith(".json") }!!.sorted().forEach { file ->
                val sentences = JSONObject(file.readText()).getJSONArray("saetze")
                var taps = 0; var rawMiss = 0
                val miss = IntArray(corrections.size)
                val misses = StringBuilder()
                for (s in 0 until sentences.length()) {
                    val tapsJson = sentences.getJSONObject(s).getJSONArray("tipps")
                    for (t in 0 until tapsJson.length()) {
                        val tap = tapsJson.getJSONObject(t)
                        val wanted = tap.getString("taste")
                        val target = geometry.find(wanted) ?: continue
                        taps++
                        if (tap.getString("roh") != wanted) rawMiss++
                        val x = geometry.px(tap.getDouble("x")); val y = geometry.py(tap.getDouble("y"))
                        corrections.forEachIndexed { i, dp ->
                            correct(dp)
                            val hit = detector.detectHitKey(x, y)
                            if (hit !== target) {
                                miss[i]++
                                if (dp == 0 || dp == defaultDp) misses.append("${file.name} $s/$t $wanted → ${hit.name()} bei $dp dp\n")
                            }
                        }
                    }
                }
                fun pct(n: Int) = "%.1f %%".format(Locale.GERMAN, 100.0 * n / taps)
                report.append("| ${file.nameWithoutExtension} | $taps | ${pct(rawMiss)} | ${miss.joinToString(" | ") { pct(it) }} |\n")
                File(out, "daneben-$name-${file.nameWithoutExtension}.txt").writeText(misses.toString())
            }
            report.append("\n")
        }
        File(out, "BERICHT.md").writeText(report.toString())
        println(report)
    }

    /**
     * Step 2: invisible hit zones from the next-letter probability, on top of step 1 (6 dp).
     * The word so far is what the detector actually typed (mistakes carry over), like on the phone.
     * More variants for tuning: build/tippen/varianten.txt, one "core,sigma,alpha,floor" per line.
     */
    @Test fun measureProbableKeys() {
        assumeTrue("no tap sequences in $dir", dir.isDirectory)
        val dict = File("src/main/assets/dicts/main_de.dict")
        assumeTrue("no dictionary at ${dict.absolutePath}", dict.isFile)
        var start = System.nanoTime()
        val trie = LetterTrie.fromDictionary(dict.readBytes())!!
        val buildMs = (System.nanoTime() - start) / 1_000_000
        val keyboard = buildKeyboard(SubtypeUtilsAdditional.createEmojiCapableAdditionalSubtype(Locale.GERMANY, "qwertz+", true))
        val geometry = Geometry(keyboard)
        val detector = KeyDetector().apply { setKeyboard(keyboard, 0f, 0f) }
        detector.setHitCorrectionY(-MainKeyboardView.hitCorrection((defaultDp * density).roundToInt(), keyboard.mMostCommonKeyHeight))
        val word = StringBuilder()
        var queries = 0L; var queryNs = 0L
        val prior = KeyDetector.LetterPrior {
            val t = System.nanoTime()
            val node = trie.node(word)
            queryNs += System.nanoTime() - t; queries++
            if (node < 0) null else NextLetterOdds(trie, node)
        }
        val defaults = floatArrayOf(KeyDetector.sCore, KeyDetector.sSigma, KeyDetector.sAlpha, KeyDetector.sFloor)
        // variants: name to (core, sigma, alpha, floor); null = step 2 off
        val variants = linkedMapOf<String, FloatArray?>("aus" to null, "Standard" to defaults)
        File(out, "varianten.txt").takeIf { it.isFile }?.readLines()?.filter { it.isNotBlank() }?.forEach { v ->
            variants[v.trim()] = v.trim().split(",").map { it.toFloat() }.toFloatArray()
        }
        val report = StringBuilder("# Schritt 2: Trefferzonen nach Wahrscheinlichkeit (Karte 77ea3c4c)\n\n")
        report.append("Wörterbuch main_de: ${trie.nodes} Knoten, gebaut in $buildMs ms. Ausgleich $defaultDp dp immer an.\n")
        report.append("Varianten (Kern, Streuung, Gewicht, Untergrenze): ${variants.entries.joinToString { "${it.key} = ${it.value?.joinToString("/") ?: "-"}" }}\n\n")
        for (name in listOf("de", "en")) {
            report.append("## $name: Tipps auf der falschen Taste / Wörter mit Fehler\n\n")
            report.append("| Folge | Tipps | Wörter | ${variants.keys.joinToString(" | ")} |\n|---|---|---|${variants.keys.joinToString("") { "---|" }}\n")
            File(dir, "folgen-$name").listFiles { f -> f.name.endsWith(".json") }!!.sorted().forEach { file ->
                val sentences = JSONObject(file.readText()).getJSONArray("saetze")
                val cells = variants.map { (vname, v) ->
                    detector.setLetterPrior(if (v == null) null else prior)
                    if (v != null) { KeyDetector.sCore = v[0]; KeyDetector.sSigma = v[1]; KeyDetector.sAlpha = v[2]; KeyDetector.sFloor = v[3] }
                    var taps = 0; var miss = 0; var words = 0; var wrongWords = 0
                    val misses = StringBuilder()
                    for (s in 0 until sentences.length()) {
                        val tapsJson = sentences.getJSONObject(s).getJSONArray("tipps")
                        word.setLength(0)
                        var wordWrong = false
                        fun endWord() { if (word.isNotEmpty()) { words++; if (wordWrong) wrongWords++ }; word.setLength(0); wordWrong = false }
                        for (t in 0 until tapsJson.length()) {
                            val tap = tapsJson.getJSONObject(t)
                            val wanted = tap.getString("taste")
                            val target = geometry.find(wanted) ?: continue
                            taps++
                            val hit = detector.detectHitKey(geometry.px(tap.getDouble("x")), geometry.py(tap.getDouble("y")))
                            if (hit !== target) {
                                miss++; wordWrong = true
                                misses.append("$s/$t „$word“ + $wanted → ${hit.name()}\n")
                            }
                            val code = hit?.code ?: 0
                            if (code > 0 && Character.isLetter(code)) word.appendCodePoint(Character.toLowerCase(code))
                            else if (code != KeyCode.SHIFT) endWord()
                        }
                        endWord()
                    }
                    File(out, "schritt2-$name-${file.nameWithoutExtension}-$vname.txt").writeText(misses.toString())
                    Triple(taps, words, "%.1f %% / %d".format(Locale.GERMAN, 100.0 * miss / taps, wrongWords))
                }
                report.append("| ${file.nameWithoutExtension} | ${cells[0].first} | ${cells[0].second} | ${cells.joinToString(" | ") { it.third }} |\n")
            }
            report.append("\n")
        }
        KeyDetector.sCore = defaults[0]; KeyDetector.sSigma = defaults[1]; KeyDetector.sAlpha = defaults[2]; KeyDetector.sFloor = defaults[3]
        report.append("Abfrage des Wörterbuchs: ${queries} Mal, im Mittel ${"%.1f".format(Locale.GERMAN, queryNs / 1000.0 / queries.coerceAtLeast(1))} µs.\n")
        File(out, "SCHRITT2.md").writeText(report.toString())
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
        latinIME.prefs().edit { putFloat(createPrefKeyForBooleanSettings(Settings.PREF_KEY_GAP_SCALE_PREFIX, 0, 2), keyGapScale) }
        Settings.getInstance().onSharedPreferenceChanged(latinIME.prefs(), Settings.PREF_KEY_GAP_SCALE_PREFIX)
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
