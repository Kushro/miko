package eu.kanade.presentation.manga.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// MIKO --> R4.3 (C1-26): the "Start"/"Resume" button floats over the chapter list. The list ends
// this much lower so its last chapter, with its download button, can be scrolled clear of it:
// a 56 dp extended FAB, its 16 dp margin and 8 dp of air.
val MangaFabClearance: Dp = 80.dp
// MIKO <--
