package tachiyomi.presentation.core.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource

// MIKO --> R4.2: one pattern for empty, error and offline screens (DESIGN-target "StateScreen").
// A neutral face from a font-safe set, a message, the cause when it is known and one main action.
// The technical detail, when there is one, stays behind "Details" so the screen never shows an
// exception. Inherited screens keep calling EmptyScreen, which now draws the same neutral faces.

/** What the screen is telling the reader. It only picks the face and how the message is announced. */
enum class EmptyStateTone {
    /** Nothing here yet: an empty library, no categories, no results. */
    EMPTY,

    /** Something failed (network, server, source). The message is announced when it appears. */
    ERROR,
}

/**
 * Faces that every glyph of ships in the fonts of Android 8+ (Roboto plus Noto CJK), so none
 * draws half-broken the way " ˙ᯅ˙)" did (SET-27), and none of them is angry or crying: an empty
 * list is not the reader's fault (C3-31).
 */
internal val EMPTY_STATE_FACES = listOf("(˘･_･˘)", "(･_･)", "(・ω・)")
internal val ERROR_STATE_FACES = listOf("(･o･;)", "(-_-;)", "(・_・;)")

/**
 * The face for a screen. It is chosen from [key] (usually the message) so the same screen always
 * shows the same face instead of a new one at every visit.
 */
fun emptyStateFace(tone: EmptyStateTone, key: String): String {
    val faces = when (tone) {
        EmptyStateTone.EMPTY -> EMPTY_STATE_FACES
        EmptyStateTone.ERROR -> ERROR_STATE_FACES
    }
    return faces[Math.floorMod(key.hashCode(), faces.size)]
}

@Immutable
data class EmptyStateAction(
    val label: String,
    val icon: ImageVector? = null,
    val onClick: () -> Unit,
)

@Composable
fun EmptyState(
    message: String,
    modifier: Modifier = Modifier,
    cause: String? = null,
    tone: EmptyStateTone = EmptyStateTone.EMPTY,
    primaryAction: EmptyStateAction? = null,
    secondaryActions: ImmutableList<EmptyStateAction> = persistentListOf(),
    details: String? = null,
) {
    val face = remember(tone, message) { emptyStateFace(tone, message) }
    var showDetails by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                text = face,
                // A kaomoji read aloud is noise: TalkBack starts at the message.
                modifier = Modifier.clearAndSetSemantics {},
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.displayMedium,
            )
        }
        Spacer(Modifier.size(24.dp))
        Text(
            text = message,
            modifier = Modifier.semantics {
                if (tone == EmptyStateTone.ERROR) liveRegion = LiveRegionMode.Polite
            },
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        if (!cause.isNullOrBlank()) {
            Text(
                text = cause,
                modifier = Modifier.padding(top = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
        if (primaryAction != null) {
            Button(
                onClick = primaryAction.onClick,
                modifier = Modifier.padding(top = 24.dp),
                contentPadding = if (primaryAction.icon != null) {
                    ButtonDefaults.ButtonWithIconContentPadding
                } else {
                    ButtonDefaults.ContentPadding
                },
            ) {
                if (primaryAction.icon != null) {
                    Icon(
                        imageVector = primaryAction.icon,
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                }
                Text(text = primaryAction.label)
            }
        }
        if (secondaryActions.isNotEmpty() || !details.isNullOrBlank()) {
            FlowRow(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                secondaryActions.forEach { action ->
                    TextButton(onClick = action.onClick) {
                        if (action.icon != null) {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = null,
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        }
                        Text(text = action.label)
                    }
                }
                if (!details.isNullOrBlank()) {
                    TextButton(onClick = { showDetails = !showDetails }) {
                        val label = if (showDetails) {
                            MKMR.strings.empty_state_hide_details
                        } else {
                            MKMR.strings.empty_state_details
                        }
                        Text(text = stringResource(label))
                    }
                }
            }
        }
        if (showDetails && !details.isNullOrBlank()) {
            SelectionContainer {
                Text(
                    text = details,
                    modifier = Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
// MIKO <--
