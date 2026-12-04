package eu.kanade.presentation.more.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import eu.kanade.tachiyomi.R
import soup.compose.material.motion.animation.materialSharedAxisX
import soup.compose.material.motion.animation.rememberSlideDistance
import tachiyomi.core.common.Constants
import tachiyomi.i18n.MR
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.InfoScreen

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    onRestoreBackup: () -> Unit,
) {
    val slideDistance = rememberSlideDistance()

    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    val steps = remember {
        listOf(
            ThemeStep(),
            StorageStep(),
            PermissionStep(),
            GuidesStep(onRestoreBackup = onRestoreBackup),
        )
    }
    val isLastStep = currentStep == steps.lastIndex

    BackHandler(enabled = currentStep != 0, onBack = { currentStep-- })

    // MIKO --> R0.8: one heading per step plus "Step n of 4", instead of the same greeting on every step
    val (stepHeading, stepDescription) = when (steps[currentStep]) {
        is StorageStep -> stringResource(MKMR.strings.onboarding_step_storage_title) to
            stringResource(MKMR.strings.onboarding_step_storage_hint, Constants.MIKO_APP_NAME)
        is PermissionStep -> stringResource(MKMR.strings.onboarding_step_permissions_title) to
            stringResource(MKMR.strings.onboarding_step_permissions_description)
        is GuidesStep -> stringResource(MKMR.strings.onboarding_step_guides_title) to
            stringResource(MKMR.strings.onboarding_step_guides_description)
        // MIKO --> F-27 (proposal §3.12): step 1 is titled "Theme", not the greeting
        else -> stringResource(MKMR.strings.onboarding_step_theme_title) to
            stringResource(MKMR.strings.onboarding_step_theme_description, Constants.MIKO_APP_NAME)
        // MIKO <--
    }
    val stepProgress = stringResource(MKMR.strings.onboarding_step_progress, currentStep + 1, steps.size)
    // MIKO <--

    InfoScreen(
        // MIKO --> F-27: the torii mark instead of Material's rocket
        icon = ImageVector.vectorResource(R.drawable.ic_komikku),
        // MIKO <--
        // MIKO -->
        headingText = stepHeading,
        subtitleText = "$stepProgress\n$stepDescription",
        // MIKO <--
        acceptText = stringResource(
            if (isLastStep) {
                MR.strings.onboarding_action_finish
            } else {
                MR.strings.onboarding_action_next
            },
        ),
        canAccept = steps[currentStep].isComplete,
        onAcceptClick = {
            if (isLastStep) {
                onComplete()
            } else {
                currentStep++
            }
        },
    ) {
        Box(
            modifier = Modifier
                .padding(vertical = MaterialTheme.padding.small)
                .clip(MaterialTheme.shapes.small)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AnimatedContent(
                targetState = currentStep,
                transitionSpec = {
                    materialSharedAxisX(
                        forward = targetState > initialState,
                        slideDistance = slideDistance,
                    )
                },
                label = "stepContent",
            ) {
                steps[it].Content()
            }
        }
    }
}
