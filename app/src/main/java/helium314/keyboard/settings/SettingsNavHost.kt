// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import helium314.keyboard.settings.screens.AboutScreen
import helium314.keyboard.settings.screens.AdvancedSettingsScreen
import helium314.keyboard.settings.screens.AppearanceScreen
import helium314.keyboard.settings.screens.ColorsScreen
import helium314.keyboard.settings.screens.DebugScreen
import helium314.keyboard.settings.screens.DictionaryScreen
import helium314.keyboard.settings.screens.GestureTypingScreen
import helium314.keyboard.settings.screens.LanguageScreen
import helium314.keyboard.settings.screens.MainSettingsScreen
import helium314.keyboard.settings.screens.PersonalDictionariesScreen
import helium314.keyboard.settings.screens.PersonalDictionaryScreen
import helium314.keyboard.settings.screens.PreferencesScreen
import helium314.keyboard.settings.screens.SecondaryLayoutScreen
import helium314.keyboard.settings.screens.SubtypeScreen
import helium314.keyboard.settings.screens.TextCorrectionScreen
import helium314.keyboard.settings.screens.ToolbarScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@Composable
fun SettingsNavHost(
    onClickBack: () -> Unit,
    startDestination: String? = null,
) {
    // LiBoard (card f97a1bd3): pages on LiMaterial's page stack like every Li app – iOS 27's measured springs (forward
    // 0.30 s, back 0.28 s), the page below glides 30 % along and darkens, the back swipe follows the finger 1:1, and a
    // long first frame of a heavy page (Darstellung) no longer swallows the movement (Michelle 24.10.: 0.1.11 jumped).
    val target = SettingsDestination.navTarget.collectAsState()
    val stapel = remember { mutableStateListOf(startDestination ?: SettingsDestination.Settings) }

    fun goBack() {
        if (stapel.size > 1) stapel.removeAt(stapel.lastIndex) else onClickBack()
    }

    fun navigate(route: String) {
        stapel.add(route)
    }

    val seiten = stapel.mapIndexed { i, route -> i to route }
    li.material.LiSeitenstapel(
        seiten = seiten,
        schluessel = { (i, route) -> "$i:$route" },
        zurueck = ::goBack,
        zurueckErlaubt = stapel.size > 1,
    ) { (i, route) ->
        // LiBoard: back button labelled with the previous page, sub pages with their own (iOS, LiMail) – per page, so the
        // page underneath keeps its titles while the top one slides
        androidx.compose.runtime.CompositionLocalProvider(
            LocalBackTitle provides routeTitle(stapel.getOrNull(i - 1)),
            LocalPageTitle provides routeTitle(route),
        ) {
            Ziel(route, ::navigate, ::goBack)
        }
    }
    LaunchedEffect(target.value) {
        if (target.value != SettingsDestination.Settings) navigate(target.value)
    }
}

/** What each route shows (formerly the NavHost's destinations). */
@Composable
private fun Ziel(route: String, navigate: (String) -> Unit, goBack: () -> Unit) {
    fun nach(prefix: String) = route.removePrefix(prefix).takeIf { route.startsWith(prefix) }
    when {
        route == SettingsDestination.Settings -> MainSettingsScreen(
            onClickAbout = { navigate(SettingsDestination.About) },
            onClickTypingTest = { navigate(SettingsDestination.TypingTest) },
            onClickTextCorrection = { navigate(SettingsDestination.TextCorrection) },
            onClickPreferences = { navigate(SettingsDestination.Preferences) },
            onClickToolbar = { navigate(SettingsDestination.Toolbar) },
            onClickGestureTyping = { navigate(SettingsDestination.GestureTyping) },
            onClickAdvanced = { navigate(SettingsDestination.Advanced) },
            onClickAppearance = { navigate(SettingsDestination.Appearance) },
            onClickLanguage = { navigate(SettingsDestination.Languages) },
            onClickLayouts = { navigate(SettingsDestination.Layouts) },
            onClickDictionaries = { navigate(SettingsDestination.Dictionaries) },
            onClickBack = goBack,
        )
        route == SettingsDestination.About -> AboutScreen(onClickBack = goBack)
        route == SettingsDestination.TypingTest -> helium314.keyboard.settings.screens.TypingTestScreen(onClickBack = goBack)
        route == SettingsDestination.TextCorrection -> TextCorrectionScreen(onClickBack = goBack)
        route == SettingsDestination.TextCorrectionAdvanced -> TextCorrectionScreen(onClickBack = goBack, advanced = true)
        route == SettingsDestination.Preferences -> PreferencesScreen(onClickBack = goBack)
        route == SettingsDestination.Toolbar -> ToolbarScreen(onClickBack = goBack)
        route == SettingsDestination.GestureTyping -> GestureTypingScreen(onClickBack = goBack)
        route == SettingsDestination.Advanced -> AdvancedSettingsScreen(onClickBack = goBack)
        route == SettingsDestination.Developer -> AdvancedSettingsScreen(onClickBack = goBack, developer = true)
        route == SettingsDestination.Debug -> DebugScreen(onClickBack = goBack)
        route == SettingsDestination.Appearance -> AppearanceScreen(onClickBack = goBack)
        route == SettingsDestination.ColorSchemes -> helium314.keyboard.settings.screens.ColorSchemesScreen(onClickBack = goBack)
        nach(SettingsDestination.PersonalDictionary) != null -> PersonalDictionaryScreen(onClickBack = goBack,
            locale = nach(SettingsDestination.PersonalDictionary)?.takeIf { it.isNotBlank() }?.constructLocale())
        route == SettingsDestination.PersonalDictionaries -> PersonalDictionariesScreen(onClickBack = goBack)
        route == SettingsDestination.Languages -> LanguageScreen(onClickBack = goBack)
        route == SettingsDestination.Dictionaries -> DictionaryScreen(onClickBack = goBack)
        route == SettingsDestination.Layouts -> SecondaryLayoutScreen(onClickBack = goBack)
        nach(SettingsDestination.ColorsNight) != null -> ColorsScreen(isNight = true, theme = nach(SettingsDestination.ColorsNight), onClickBack = goBack)
        nach(SettingsDestination.Colors) != null -> ColorsScreen(isNight = false, theme = nach(SettingsDestination.Colors), onClickBack = goBack)
        nach(SettingsDestination.Subtype) != null -> SubtypeScreen(initialSubtype = nach(SettingsDestination.Subtype)!!.toSettingsSubtype(), onClickBack = goBack)
        else -> MainSettingsScreen(onClickAbout = {}, onClickTypingTest = {}, onClickTextCorrection = {}, onClickPreferences = {},
            onClickToolbar = {}, onClickGestureTyping = {}, onClickAdvanced = {}, onClickAppearance = {},
            onClickLanguage = {}, onClickLayouts = {}, onClickDictionaries = {}, onClickBack = goBack)
    }
}

object SettingsDestination {
    const val Settings = "settings"
    const val About = "about"
    const val TypingTest = "typing_test"   // LiBoard
    const val TextCorrection = "text_correction"
    const val TextCorrectionAdvanced = "text_correction_advanced" // LiBoard
    const val Developer = "developer" // LiBoard
    const val Preferences = "preferences"
    const val Toolbar = "toolbar"
    const val GestureTyping = "gesture_typing"
    const val Advanced = "advanced"
    const val Debug = "debug"
    const val Appearance = "appearance"
    const val ColorSchemes = "color_schemes" // LiBoard
    const val Colors = "colors/"
    const val ColorsNight = "colors_night/"
    const val PersonalDictionaries = "personal_dictionaries"
    const val PersonalDictionary = "personal_dictionary/"
    const val Languages = "languages"
    const val Subtype = "subtype/"
    const val Layouts = "layouts"
    const val Dictionaries = "dictionaries"
    val navTarget = MutableStateFlow(Settings)

    private val navScope = CoroutineScope(Dispatchers.Default)
    fun navigateTo(target: String) {
        if (navTarget.value == target) {
            // triggers recompose twice, but that's ok as it's a rare event
            navTarget.value = Settings
            navScope.launch { delay(10); navTarget.value = target }
        } else
            navTarget.value = target
        navScope.launch { delay(50); navTarget.value = Settings }
    }
}
