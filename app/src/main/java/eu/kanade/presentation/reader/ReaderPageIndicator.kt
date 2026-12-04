package eu.kanade.presentation.reader

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.theme.TachiyomiPreviewTheme

@Composable
fun ReaderPageIndicator(
    // SY -->
    currentPage: String,
    // SY <--
    totalPages: Int,
    modifier: Modifier = Modifier,
) {
    if (currentPage.isEmpty() || totalPages <= 0) return

    val text = "$currentPage / $totalPages"

    // MIKO --> F-05 (proposal §3.6, mockup 08): a pill of `inverseSurface` at 80 % with
    // `inverseOnSurface` text, 24 dp tall, so the number reads at 4.5:1 or more over dark, light
    // and mid-tone art (the outlined primary text gave 2.26:1 on dark art, C2-29).
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            // Batch F (mockup 08): centred on the compact indicator's line (8 dp + (32 - 24) / 2)
            .padding(bottom = 12.dp)
            .heightIn(min = 24.dp)
            .background(
                // Batch G (mockup 08): a dark pill in any theme, like the indicator beside it
                color = MaterialTheme.colorScheme.scrim.copy(alpha = PILL_ALPHA),
                shape = RoundedCornerShape(50),
            )
            .padding(horizontal = 10.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            ),
            color = Color.White,
        )
    }
    // MIKO <--
}

// MIKO -->
/**
 * Batch G (mockup 08): the page number shares the enhancement indicator's line, which follows
 * the navigation bar only while it shows (batch F reserved it always, 58 px above the indicator).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Modifier.pageIndicatorInsets(): Modifier {
    // Batch H: in landscape the system buttons slide in over the page without reporting an
    // inset, and sat on the pill ("1-2 / 20" under Back/Home); there the bar's room is kept.
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    return windowInsetsPadding(
        if (landscape) WindowInsets.navigationBarsIgnoringVisibility else WindowInsets.navigationBars,
    )
}
private const val PILL_ALPHA = 0.72f
// MIKO <--

@PreviewLightDark
@Composable
private fun ReaderPageIndicatorPreview() {
    TachiyomiPreviewTheme {
        Surface {
            ReaderPageIndicator(currentPage = "10", totalPages = 69)
        }
    }
}
