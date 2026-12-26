// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.LiFarben
import helium314.keyboard.latin.common.LiKeys
import helium314.keyboard.latin.common.LiScheme
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ResourceUtils
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.IosFooter
import helium314.keyboard.settings.IosGroup
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.iosCellColor
import helium314.keyboard.settings.preferences.Preference

/** Darstellung › Farbkombination (830eb614): as in LiChat – seven combinations, below them the palettes with a search.
 *  A tap applies to day and night at once. */
@Composable
fun ColorSchemesScreen(onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    val schemes = LiFarben.of(ctx)
    var chosen by remember { mutableStateOf(LiFarben.chosen(prefs)) }
    val foreign = remember { chosen?.let { schemes.find(it) }?.foreign == true }
    var more by rememberSaveable { mutableStateOf(foreign) }
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(query) { query.trim().let { q -> if (q.isEmpty()) schemes.more else schemes.more.filter { it.name.contains(q, ignoreCase = true) } } }
    val isNight = ResourceUtils.isNight(ctx.resources) && prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, Defaults.PREF_THEME_DAY_NIGHT)
    val whole: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
    val grid = rememberLazyGridState()
    var searching by remember { mutableStateOf(false) }
    val room = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    // the search moves to the top, or the keyboard would cover it and what it finds
    LaunchedEffect(searching, room, query) { if (searching) grid.animateScrollToItem(schemes.own.size + 1) }
    fun choose(scheme: LiScheme) {
        chosen = scheme.id
        LiFarben.choose(prefs, scheme.id)
        KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }
    SearchSettingsScreen(onClickBack, stringResource(R.string.liboard_colors), emptyList()) {
        val bottom = WindowInsets.ime.union(WindowInsets.navigationBars).asPaddingValues().calculateBottomPadding()
        LazyVerticalGrid(
            GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), grid,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottom + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(schemes.own, key = { it.id }, contentType = { "karte" }) { SchemeCard(it, it.id == chosen, isNight) { choose(it) } }
            item(key = "mehr", span = whole) {
                Column(Modifier.outset()) {
                    IosGroup(
                        footer = if (more) stringResource(R.string.liboard_colors_more_footer, schemes.more.size) else stringResource(R.string.liboard_colors_footer),
                        items = listOf { Preference(stringResource(if (more) R.string.liboard_colors_less else R.string.liboard_colors_more), { more = !more; query = "" }) }
                    )
                }
            }
            if (more) {
                item(key = "suche", span = whole) {
                    val hint = stringResource(R.string.liboard_colors_search)
                    BasicTextField(
                        query, { query = it }, singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { searching = it.isFocused }.clip(RoundedCornerShape(12.dp)).background(iosCellColor())
                            .padding(horizontal = 16.dp, vertical = 12.dp).semantics { contentDescription = hint },
                        decorationBox = { inner -> Box {
                            if (query.isEmpty()) Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            inner()
                        } }
                    )
                }
                if (found.isEmpty()) item(key = "nichts", span = whole) {
                    Text(stringResource(R.string.liboard_colors_none), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(found, key = { it.id }, contentType = { "karte" }) { SchemeCard(it, it.id == chosen, isNight) { choose(it) } }
            }
        }
    }
}

/** [IosGroup] brings its own 16 dp at the sides, the grid too. */
private fun Modifier.outset() = layout { inner, room ->
    val side = 16.dp.roundToPx()
    val placed = inner.measure(room.copy(minWidth = room.maxWidth + 2 * side, maxWidth = room.maxWidth + 2 * side))
    layout(room.maxWidth, placed.height) { placed.place(-side, 0) }
}

/** A small keyboard in the combination's own colours, its name below, the chosen one with a check. */
@Composable
private fun SchemeCard(scheme: LiScheme, chosen: Boolean, isNight: Boolean, onChoose: () -> Unit) {
    val look = remember(scheme, isNight) { scheme.keys(isNight) }
    val name = LiFarben.name(LocalContext.current, scheme)
    val scheme3 = MaterialTheme.colorScheme
    Column(Modifier.clip(RoundedCornerShape(12.dp)).selectable(chosen, role = Role.RadioButton, onClick = onChoose)
        .semantics(mergeDescendants = true) { contentDescription = name }) {
        SmallKeyboard(look, Modifier.border(if (chosen) 2.dp else 0.5.dp, if (chosen) scheme3.primary else scheme3.outlineVariant, RoundedCornerShape(12.dp)))
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp).clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), fontSize = 13.sp, fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
                color = scheme3.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (chosen) Text("✓", color = scheme3.primary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }
    }
}

@Composable
private fun SmallKeyboard(look: LiKeys, modifier: Modifier) {
    @Composable
    fun RowScope.key(label: String, color: Int, onIt: Int, weight: Float = 1f, icon: Int? = null) =
        Box(Modifier.weight(weight).height(21.dp).clip(RoundedCornerShape(5.dp)).background(Color(color)), contentAlignment = Alignment.Center) {
            if (icon != null) Icon(painterResource(icon), null, Modifier.size(14.dp), tint = Color(onIt))
            else Text(label, color = Color(onIt), fontSize = 11.sp, lineHeight = 13.sp, maxLines = 1)
        }
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(look.tray)).padding(8.dp).clearAndSetSemantics { },
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { "QWERTZ".forEach { key("$it", look.key, look.text) } }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            key("", look.functional, look.text, 1.3f, R.drawable.sym_keyboard_shift_rounded)
            "YXCV".forEach { key("$it", look.key, look.text) }
            key("", look.functional, look.text, 1.3f, R.drawable.sym_keyboard_delete_rounded)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            key("123", look.functional, look.text, 1.5f)
            key("", look.key, look.text, 3.4f)
            key("", look.action, look.onAction, 1.7f, R.drawable.sym_keyboard_return_rounded)
        }
    }
}
