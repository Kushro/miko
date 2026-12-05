// MIKO --> Link: the "Link" row of More, right under "Download queue".
package eu.kanade.presentation.more.link

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import cafe.adriel.voyager.navigator.LocalNavigator
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.tachiyomi.link.service.LinkController
import eu.kanade.tachiyomi.link.service.LinkState
import eu.kanade.tachiyomi.ui.link.LinkScreen
import tachiyomi.i18n.miko.MKMR
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** "Link" with its status: "Off", "Starting…" or "Active · 192.168.1.42:4567". */
@Composable
fun LinkMoreRow() {
    val navigator = LocalNavigator.current
    val controller = remember { Injekt.get<LinkController>() }
    val state by controller.state.collectAsState()
    TextPreferenceWidget(
        title = stringResource(MKMR.strings.link_title),
        subtitle = when (val link = state) {
            is LinkState.Running -> stringResource(MKMR.strings.link_more_active, "${link.address}:${link.port}")
            LinkState.Starting -> stringResource(MKMR.strings.link_status_starting)
            is LinkState.Off, is LinkState.Failed -> stringResource(MKMR.strings.link_status_off)
        },
        icon = Icons.Outlined.CastConnected,
        onPreferenceClick = { navigator?.push(LinkScreen()) },
    )
}
// MIKO <--
