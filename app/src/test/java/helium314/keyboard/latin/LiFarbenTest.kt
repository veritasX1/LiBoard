// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.ColorType.*
import helium314.keyboard.latin.common.LiFarben
import helium314.keyboard.latin.common.LiKeys
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsActivity
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class LiFarbenTest {
    private val ctx = ApplicationProvider.getApplicationContext<App>()
    private val prefs = ctx.prefs()
    private val farben = LiFarben.of(ctx)

    @BeforeTest fun start() { prefs.edit().remove("theme_colors").remove("theme_colors_night").commit() }
    @AfterTest fun cleanUp() { SettingsActivity.forceNight = null }

    @Test fun `the same list as in LiChat`() {
        assertEquals(listOf("Blau", "Indigo", "Violett", "Beere", "Terrakotta", "Petrol", "Graphit"), farben.own.map { it.name })
        assertEquals(244, farben.more.size)
    }

    @Test fun `everything written on the keyboard is readable in every combination`() {
        val bad = mutableListOf<String>()
        for (scheme in farben.own.drop(1) + farben.more) for (night in listOf(false, true)) {
            LiFarben.choose(prefs, scheme.id)
            SettingsActivity.forceNight = night
            val c = KeyboardTheme.getColorsForCurrentTheme(ctx)
            fun check(text: ColorType, vararg on: ColorType) = on.forEach {
                val k = LiKeys.contrast(c.get(text), c.get(it) or 0xFF000000.toInt())
                if (k < 4.5) bad += "${scheme.name} ${if (night) "dunkel" else "hell"}: $text auf $it %.2f".format(k)
            }
            check(KEY_TEXT, KEY_BACKGROUND, FUNCTIONAL_KEY_BACKGROUND, SPACE_BAR_BACKGROUND, MAIN_BACKGROUND)
            check(KEY_HINT_TEXT, KEY_BACKGROUND, FUNCTIONAL_KEY_BACKGROUND)
            check(SPACE_BAR_TEXT, SPACE_BAR_BACKGROUND)
            check(ACTION_KEY_ICON, ACTION_KEY_BACKGROUND)
            check(SHIFT_KEY_ICON, KEY_BACKGROUND, FUNCTIONAL_KEY_BACKGROUND, MAIN_BACKGROUND)
            check(POPUP_KEY_TEXT, POPUP_KEYS_BACKGROUND)
            check(KEY_PREVIEW_TEXT, KEY_PREVIEW_BACKGROUND)
            check(SUGGESTED_WORD, MAIN_BACKGROUND)
            check(SUGGESTION_AUTO_CORRECT, MAIN_BACKGROUND)
            check(CLIPBOARD_SUGGESTION_ICON, CLIPBOARD_SUGGESTION_BACKGROUND)
            assertNotEquals(c.get(KEY_BACKGROUND), c.get(FUNCTIONAL_KEY_BACKGROUND), scheme.name)
        }
        assertTrue(bad.isEmpty(), "${bad.size}: ${bad.map { it.substringBefore(" hell").substringBefore(" dunkel") }.toSet()} ${bad.take(8)}")
    }

    @Test fun `out of the box nothing changes and blue leads back`() {
        assertEquals(LiFarben.BLUE, LiFarben.chosen(prefs))
        fun look() = listOf(false, true).map { night ->
            SettingsActivity.forceNight = night
            KeyboardTheme.getColorsForCurrentTheme(ctx).let { c -> ColorType.entries.map { c.get(it) } }
        }
        val before = look()
        LiFarben.choose(prefs, "petrol")
        assertEquals("petrol", LiFarben.chosen(prefs))
        assertNotEquals(before, look())
        LiFarben.choose(prefs, LiFarben.BLUE)
        assertEquals(before, look())
        assertEquals(before[0][ColorType.SHIFT_KEY_ICON.ordinal], before[0][ColorType.ACTION_KEY_BACKGROUND.ordinal])
    }

    @Test fun `an unknown combination falls back and mixed settings are nobody's`() {
        prefs.edit().putString("theme_colors", "li-farben/gibt-es-nicht").commit()
        KeyboardTheme.getColorsForCurrentTheme(ctx)
        assertNull(LiFarben.chosen(prefs))
    }
}
