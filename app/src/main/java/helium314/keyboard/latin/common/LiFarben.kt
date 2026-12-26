// SPDX-License-Identifier: GPL-3.0-only
// LiBoard (830eb614): the colour combinations of LiChat for the keyboard. One source for both apps, LiChat's
// shared/farben/farben.json: LiChat's own seven and the palettes of the GNOME terminal Ptyxis (GPL-3.0-or-later).
package helium314.keyboard.latin.common

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import androidx.core.content.edit
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.toColorInt
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.brighten
import helium314.keyboard.latin.utils.darken
import helium314.keyboard.latin.utils.getStringResourceOrName
import helium314.keyboard.latin.utils.isDarkColor
import org.json.JSONObject

/** LiChat's colours of one version: ground, text, the others' bubble, my bubble with its text, accent. */
class LiShades(val dark: Boolean, val ground: Int, val text: Int, val theirs: Int, val mine: Int, val onMine: Int, val accent: Int)

/** Blau has no versions: it is LiBoard's own iOS look. A combination with a single version is used in light and dark. */
class LiScheme(val id: String, val name: String, val light: LiShades?, val dark: LiShades?, val foreign: Boolean) {
    fun keys(isNight: Boolean): LiKeys = (if (isNight) dark ?: light else light ?: dark)?.let { LiKeys(it) } ?: LiKeys.own(isNight)
}

/** The colours of the keyboard: ground = tray, the others' bubble = keys, my bubble = return key and selection. Everything
 *  written on them is moved towards white or black until it reaches 4.5:1 – also in previews and popups. */
class LiKeys private constructor(
    val dark: Boolean, val tray: Int, val key: Int, val functional: Int, val action: Int,
    val onAction: Int, val text: Int, val hint: Int, val signs: Int,
) {
    companion object {
        operator fun invoke(s: LiShades): LiKeys {
            val away = if (ColorUtils.calculateLuminance(s.text) > ColorUtils.calculateLuminance(s.theirs)) Color.BLACK else Color.WHITE
            // Three palettes have a medium grey ground on which neither white nor black is readable: there tray and keys move, too.
            for (step in 0..25) {
                val tray = mixed(s.ground, away, step / 50f)
                val key = mixed(s.theirs, away, step / 50f)
                // the function keys a little apart from the letters; on medium tones away from the text
                val apart = listOf(mixed(key, s.text, 0.1f), mixed(key, away, 0.12f), mixed(key, tray, 0.4f))
                for (functional in apart) {
                    val on = surfaces(tray, key, functional)
                    val text = readable(s.text, on)
                    if (functional == key || on.any { contrast(text, it) < READABLE }) continue
                    val hint = (20 downTo 1).map { mixed(text, tray, it / 50f) }.firstOrNull { c -> on.all { contrast(c, it) >= READABLE } } ?: text
                    return LiKeys(s.dark, tray, key, functional, s.mine, readable(s.onMine, listOf(s.mine)), text, hint, readable(s.accent, on))
                }
            }
            return own(s.dark)
        }

        /** Only for the preview of „Blau“; the keyboard itself uses THEME_LIBOARD_LIGHT and _DARK. */
        fun own(isNight: Boolean) = if (isNight) {
            val key = "#5C5C60".toColorInt()
            LiKeys(true, "#2A2A2C".toColorInt(), key, key, "#0088FF".toColorInt(), Color.WHITE, Color.WHITE, "#B0B0B5".toColorInt(), "#0088FF".toColorInt())
        } else LiKeys(false, "#D1D3D9".toColorInt(), Color.WHITE, Color.WHITE, "#0088FF".toColorInt(), Color.WHITE, Color.BLACK, "#6E727A".toColorInt(), "#0088FF".toColorInt())

        /** Everything [DefaultColors] makes of these three and writes on. */
        fun surfaces(tray: Int, key: Int, functional: Int): List<Int> {
            val adjust: (Int) -> Int = if (isDarkColor(tray)) ::brighten else ::darken
            return listOf(tray, adjust(tray), adjust(adjust(tray)), key, functional)
        }

        const val READABLE = 4.5
        /** Opaque whatever the rounding does to the alpha. */
        private fun mixed(a: Int, b: Int, part: Float) = ColorUtils.setAlphaComponent(ColorUtils.blendARGB(a, b, part), 255)
        fun contrast(a: Int, b: Int) = ColorUtils.calculateContrast(a, b)

        /** [color], moved only as far as it takes to be readable on all [grounds]. */
        private fun readable(color: Int, grounds: List<Int>): Int {
            val pole = listOf(Color.WHITE, Color.BLACK).maxBy { p -> grounds.minOf { contrast(p, it) } }
            return (0..50).map { mixed(color, pole, it / 50f) }.firstOrNull { c -> grounds.all { contrast(c, it) >= READABLE } } ?: pole
        }
    }
}

class LiFarben(json: String) {
    private val root = JSONObject(json)
    private fun read(list: String, foreign: Boolean) = root.getJSONArray(list).let { all -> List(all.length()) { i ->
        val e = all.getJSONObject(i)
        fun version(name: String) = e.optJSONObject(name)?.let { v ->
            fun color(key: String) = v.getString(key).toColorInt()
            LiShades(name == "dunkel", color("grund"), color("text"), color("fremd"), color("eigen"), color("eigentext"), color("akzent"))
        }
        LiScheme(e.getString("id"), e.getString("name"), version("hell"), version("dunkel"), foreign)
    } }
    val own = read("kombinationen", false)
    val more = read("paletten", true)
    fun find(id: String) = own.firstOrNull { it.id == id } ?: more.firstOrNull { it.id == id }

    companion object {
        const val BLUE = "blau"
        /** How a combination is stored in the theme settings. */
        private const val PREFIX = "li-farben/"

        @Volatile private var loaded: LiFarben? = null
        fun of(context: Context) = loaded
            ?: LiFarben(context.assets.open("farben.json").use { it.readBytes().decodeToString() }).also { loaded = it }

        fun isScheme(theme: String) = theme.startsWith(PREFIX)

        /** null: no combination, or one that no longer exists. */
        fun ofTheme(context: Context, theme: String) = if (isScheme(theme)) of(context).find(theme.removePrefix(PREFIX)) else null

        /** The combination chosen for day and night; null when the two were set separately to something else. */
        fun chosen(prefs: SharedPreferences): String? {
            val day = prefs.getString(Settings.PREF_THEME_COLORS, Defaults.PREF_THEME_COLORS)!!
            val night = prefs.getString(Settings.PREF_THEME_COLORS_NIGHT, Defaults.PREF_THEME_COLORS_NIGHT)!!
            return when {
                day == KeyboardTheme.THEME_LIBOARD_LIGHT && night == KeyboardTheme.THEME_LIBOARD_DARK -> BLUE
                day == night && isScheme(day) -> day.removePrefix(PREFIX)
                else -> null
            }
        }

        fun choose(prefs: SharedPreferences, id: String) = prefs.edit {
            putString(Settings.PREF_THEME_COLORS, if (id == BLUE) KeyboardTheme.THEME_LIBOARD_LIGHT else PREFIX + id)
            putString(Settings.PREF_THEME_COLORS_NIGHT, if (id == BLUE) KeyboardTheme.THEME_LIBOARD_DARK else PREFIX + id)
        }

        fun name(context: Context, scheme: LiScheme) =
            if (scheme.foreign) scheme.name else scheme.id.getStringResourceOrName("liboard_colors_", context).let { if (it == scheme.id) scheme.name else it }

        /** The name of any theme as shown in the settings. */
        fun themeName(context: Context, theme: String) = ofTheme(context, theme)?.let { name(context, it) } ?: theme.getStringResourceOrName("theme_name_", context)
    }
}
