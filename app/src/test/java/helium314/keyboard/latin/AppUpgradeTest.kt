// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

/** An update between LiBoard versions must keep the user's choices (Michelle 16.10.: 0.1.0 → 0.1.1 lost "Deutsch (Deutschland)"). */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class])
class AppUpgradeTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)

    @Test fun updateKeepsUserChoices() {
        val prefs = latinIME.prefs()
        val keyGap = createPrefKeyForBooleanSettings(Settings.PREF_KEY_GAP_SCALE_PREFIX, 0, 2)
        val deDe = SubtypeSettings.getResourceSubtypesForLocale("de_DE".constructLocale())
            .first { it.toSettingsSubtype().mainLayoutName() == "qwertz+" }.toSettingsSubtype().toPref()
        for (oldLiBoardVersion in 1 until BuildConfig.VERSION_CODE) {
            prefs.edit {
                putInt(Settings.PREF_VERSION_CODE, oldLiBoardVersion)
                putString(Settings.PREF_ENABLED_SUBTYPES, deDe)
                putString(Settings.PREF_SELECTED_SUBTYPE, deDe)
                putFloat(keyGap, 1f)
                putBoolean(Settings.PREF_BIGRAM_PREDICTIONS, true)
                putBoolean(Settings.PREF_SUGGEST_PUNCTUATION, true)
            }
            checkVersionUpgrade(latinIME)
            assertEquals(deDe, prefs.getString(Settings.PREF_ENABLED_SUBTYPES, ""), "enabled after update from $oldLiBoardVersion")
            assertEquals(deDe, prefs.getString(Settings.PREF_SELECTED_SUBTYPE, ""), "selected after update from $oldLiBoardVersion")
            // HeliBoard 3901 set the key gaps to 1.75, 3201 tied punctuation suggestions to next-word predictions
            assertEquals(1f, prefs.getFloat(keyGap, 0f), "key gap after update from $oldLiBoardVersion")
            assertEquals(true, prefs.getBoolean(Settings.PREF_SUGGEST_PUNCTUATION, false), "punctuation after update from $oldLiBoardVersion")
            assertEquals(BuildConfig.VERSION_CODE, prefs.getInt(Settings.PREF_VERSION_CODE, 0))
        }
    }
}
