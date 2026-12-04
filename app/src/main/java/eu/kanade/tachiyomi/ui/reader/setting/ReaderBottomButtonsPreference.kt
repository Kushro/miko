package eu.kanade.tachiyomi.ui.reader.setting

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import tachiyomi.core.common.preference.Preference

/**
 * MIKO — F-15 (proposal §2.5.2): the "Bottom buttons" choice, with the image-enhancement button
 * in it. The button was always shown, so its visibility lives in a preference of its own that
 * defaults to shown ([enhance]) instead of in the saved set ([buttons]): a set saved before this
 * version has no enhancement entry, and reading that as "hidden" would take the button away from
 * everyone who ever changed their bottom buttons. Neither saved value is rewritten.
 *
 * Reads as one set of [ReaderBottomButton] values, so the inherited multi-select and the bar
 * keep working on a set; the key is the inherited one, which places the row in the settings tree
 * and the search exactly where it was.
 */
class ReaderBottomButtonsPreference(
    private val buttons: Preference<Set<String>>,
    private val enhance: Preference<Boolean>,
) : Preference<Set<String>> {

    override fun key(): String = buttons.key()

    override fun get(): Set<String> = combined(buttons.get(), enhance.get())

    override fun set(value: Set<String>) {
        enhance.set(ENHANCE in value)
        buttons.set(value - ENHANCE)
    }

    override fun isSet(): Boolean = buttons.isSet() || enhance.isSet()

    override fun delete() {
        buttons.delete()
        enhance.delete()
    }

    override fun defaultValue(): Set<String> = combined(buttons.defaultValue(), enhance.defaultValue())

    override fun changes(): Flow<Set<String>> = combine(buttons.changes(), enhance.changes(), ::combined)

    override fun stateIn(scope: CoroutineScope): StateFlow<Set<String>> =
        changes().stateIn(scope, SharingStarted.Eagerly, get())

    companion object {
        private val ENHANCE = ReaderBottomButton.ImageEnhancement.value

        fun combined(buttons: Set<String>, enhance: Boolean): Set<String> =
            if (enhance) buttons + ENHANCE else buttons - ENHANCE
    }
}
