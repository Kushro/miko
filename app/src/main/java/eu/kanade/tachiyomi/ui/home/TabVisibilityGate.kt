package eu.kanade.tachiyomi.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest

/**
 * MIKO — R1.7b. Master switch of the hidden-tab gate. `false` turns [TabVisibilityGate.gate] into the
 * identity, which is exactly the pre-R1.7b behaviour (the islands in the screen models and tabs can
 * then stay or be removed at leisure).
 */
const val GATE_HIDDEN_TAB_PIPELINES = true

/**
 * MIKO — R1.7b. Lets a home tab's screen model stop collecting its heavy pipeline while the tab is not
 * on screen: another tab is selected, or another Voyager screen is pushed over the home tabs.
 *
 * The tab's content reports itself with [ReportTabVisibility]; the screen model wraps its pipeline
 * with [gate]. While hidden, the upstream is cancelled (no database subscription, no recomputation)
 * and the screen model keeps the last state it published. On re-entry the upstream is collected
 * again from scratch, so it emits the current data once and replaces the old state in place: there is
 * no empty or loading frame in between.
 *
 * Visibility is a holder count, not a boolean, because the tab's `AnimatedContent` can briefly hold
 * an exiting and an entering composition of the same tab: the exiting one's dispose must not close
 * the gate under the entering one. The gate starts open so the first composition does not wait for
 * the effect to run.
 */
class TabVisibilityGate(
    private val enabled: Boolean = GATE_HIDDEN_TAB_PIPELINES,
) {
    private var holders = 0
    private val _isVisible = MutableStateFlow(true)
    val isVisible: StateFlow<Boolean> = _isVisible.asStateFlow()

    @Synchronized
    fun show() {
        holders++
        _isVisible.value = true
    }

    @Synchronized
    fun hide() {
        holders = (holders - 1).coerceAtLeast(0)
        _isVisible.value = holders > 0
    }

    /** [upstream] collected only while the tab is visible; the identity when the gate is disabled. */
    fun <T> gate(upstream: Flow<T>): Flow<T> {
        if (!enabled) return upstream
        return isVisible.flatMapLatest { visible -> if (visible) upstream else emptyFlow() }
    }
}

/** MIKO — R1.7b. Shorthand so a pipeline gains one line, not a wrapper around its whole body. */
fun <T> Flow<T>.whileTabVisible(gate: TabVisibilityGate): Flow<T> = gate.gate(this)

/** MIKO — R1.7b. Call once from the tab's `Content()`: open while composed, closed once disposed. */
@Composable
fun ReportTabVisibility(gate: TabVisibilityGate) {
    DisposableEffect(gate) {
        gate.show()
        onDispose { gate.hide() }
    }
}
