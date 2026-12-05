package eu.kanade.presentation.more.settings.screen.appearance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.more.settings.Preference
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.SHEET_SIDE_MIN_ROOM_DP
import tachiyomi.presentation.core.components.SheetPlacement
import tachiyomi.presentation.core.components.SheetSide
import tachiyomi.presentation.core.components.SheetSideAlignment
import tachiyomi.presentation.core.components.resolveSheetSide
import tachiyomi.presentation.core.components.sheetSideAlignmentApplies
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> side sheets: Settings › Appearance › "Menus and panels". Two list rows (the list
// dialog already draws selectable cards): where menus and panels open, and how short side panels
// align. The summaries say what the setting does on this window, from the same pure resolvers the
// sheets use, so a rotation or a resize updates them.

@Composable
fun getSheetPlacementGroup(): Preference.PreferenceGroup {
    val uiPreferences = remember { Injekt.get<UiPreferences>() }
    val placementPref = uiPreferences.sheetPlacement()
    val alignmentPref = uiPreferences.sheetSideAlignment()
    val placement by placementPref.collectAsState()

    val configuration = LocalConfiguration.current
    val widthDp = configuration.screenWidthDp
    val heightDp = configuration.screenHeightDp
    val alignmentApplies = sheetSideAlignmentApplies(placement, widthDp, heightDp)

    val placementTitle = stringResource(MKMR.strings.pref_sheet_placement)
    val placementEntries = persistentMapOf(
        SheetPlacement.AUTO to stringResource(MKMR.strings.sheet_placement_auto),
        SheetPlacement.BOTTOM to stringResource(MKMR.strings.sheet_placement_bottom),
        SheetPlacement.LEFT to stringResource(MKMR.strings.sheet_placement_left),
        SheetPlacement.RIGHT to stringResource(MKMR.strings.sheet_placement_right),
    )
    val effectiveSide = resolveSheetSide(placement, widthDp, heightDp)
    val placementSummary = if (widthDp < SHEET_SIDE_MIN_ROOM_DP && placement != SheetPlacement.BOTTOM) {
        stringResource(MKMR.strings.sheet_placement_too_narrow)
    } else {
        stringResource(
            MKMR.strings.sheet_placement_effective,
            placementEntries.getValue(placement),
            stringResource(effectiveSide.effectiveRes()),
        )
    }

    val alignmentSummary = if (alignmentApplies) {
        stringResource(MKMR.strings.sheet_side_alignment_summary)
    } else {
        stringResource(MKMR.strings.sheet_side_alignment_unavailable)
    }

    return Preference.PreferenceGroup(
        title = stringResource(MKMR.strings.pref_group_sheet_placement),
        preferenceItems = persistentListOf(
            Preference.PreferenceItem.ListPreference(
                preference = placementPref,
                entries = placementEntries,
                title = placementTitle,
                subtitleProvider = { _, _ -> placementSummary },
            ),
            Preference.PreferenceItem.ListPreference(
                preference = alignmentPref,
                entries = persistentMapOf(
                    SheetSideAlignment.CENTER to stringResource(MKMR.strings.sheet_side_alignment_center),
                    SheetSideAlignment.TOP to stringResource(MKMR.strings.sheet_side_alignment_top),
                    SheetSideAlignment.BOTTOM to stringResource(MKMR.strings.sheet_side_alignment_bottom),
                ),
                title = stringResource(MKMR.strings.pref_sheet_side_alignment),
                subtitleProvider = { value, entries ->
                    if (alignmentApplies) "${entries[value]}. $alignmentSummary" else alignmentSummary
                },
                enabled = alignmentApplies,
            ),
        ),
    )
}

private fun SheetSide.effectiveRes() = when (this) {
    SheetSide.BOTTOM -> MKMR.strings.sheet_side_effective_bottom
    SheetSide.LEFT -> MKMR.strings.sheet_side_effective_left
    SheetSide.RIGHT -> MKMR.strings.sheet_side_effective_right
}
// MIKO <--
