package eu.kanade.presentation.manga.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// MIKO --> R4.3 (C1-26): the "Start"/"Resume" button floats over the chapter list. The list ends
// this much lower so its last chapter, with its download button, can be scrolled clear of it:
// a 56 dp extended FAB, its 16 dp margin and 8 dp of air.
val MangaFabClearance: Dp = 80.dp
// MIKO <--

// MIKO --> L18 (tablet bug 9): in two panes the "Start" button also keeps this far from the end
// edge, past the chapters' download button (40 dp wide, inside the row's 8 dp end padding), so no
// row's download button sits under it while the list scrolls.
val MangaFabDownloadClearance: Dp = 40.dp
// MIKO <--
