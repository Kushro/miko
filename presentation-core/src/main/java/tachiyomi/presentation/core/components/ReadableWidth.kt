package tachiyomi.presentation.core.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// MIKO --> L18: list screens Miko owns stop stretching their rows across a landscape tablet
// (Activity reached 1280 dp). The content keeps a readable width and is centred; the gutters
// stay part of the screen's background.

/** The widest a single-column list or form gets: Material's "expanded" breakpoint. */
val ReadableContentMaxWidth: Dp = 840.dp

/** Fills the width up to [ReadableContentMaxWidth], centred in whatever room is left. */
fun Modifier.readableContentWidth(): Modifier = this
    .fillMaxWidth()
    .wrapContentWidth(Alignment.CenterHorizontally)
    .widthIn(max = ReadableContentMaxWidth)
// MIKO <--
