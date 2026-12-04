package eu.kanade.tachiyomi.ui.reader.setting

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.CompositionLocalProvider
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.presentation.more.settings.screen.UpscalingHubScreen
import eu.kanade.presentation.more.settings.screen.reader.ReaderSettingsCoverScreen
import eu.kanade.presentation.util.DefaultNavigatorScreenTransition
import eu.kanade.presentation.util.LocalBackPress
import eu.kanade.tachiyomi.ui.base.activity.BaseActivity
import eu.kanade.tachiyomi.util.view.setComposeContent

/**
 * MIKO — R3.1: Settings › Reader opened from the reader's quick sheet ("All reader settings",
 * "Set up image enhancement") without leaving the chapter: back returns to the page being read.
 * The reader applies the changed preferences as it does today, through their flows.
 */
class ReaderSettingsActivity : BaseActivity() {

    init {
        registerSecureActivity(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val openEnhancement = intent.getBooleanExtra(EXTRA_ENHANCEMENT, false)
        // Batch F (B5): from the reader's "Set up", Back returns to the page, not to Settings › Reader
        val screens = if (openEnhancement) {
            listOf(UpscalingHubScreen())
        } else {
            listOf(ReaderSettingsCoverScreen)
        }
        setComposeContent {
            Navigator(screens = screens) { navigator ->
                CompositionLocalProvider(
                    LocalBackPress provides { if (navigator.canPop) navigator.pop() else finish() },
                ) {
                    DefaultNavigatorScreenTransition(navigator = navigator)
                }
            }
        }
    }

    companion object {
        private const val EXTRA_ENHANCEMENT = "miko.reader_settings.enhancement"

        /** [enhancement] opens the image-enhancement screen alone: Back returns to the reader. */
        fun newIntent(context: Context, enhancement: Boolean = false): Intent =
            Intent(context, ReaderSettingsActivity::class.java)
                .putExtra(EXTRA_ENHANCEMENT, enhancement)
    }
}
