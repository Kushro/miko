package eu.kanade.domain.source.service

import mihon.domain.migration.models.MigrationFlag
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore

/**
 * MIKO — migrating must not delete downloads unless the user asked for it.
 */
class MigrationFlagsPreferenceTest {

    @Test
    fun `downloads are kept when the preference was never set`() {
        val flags = SourcePreferences(InMemoryPreferenceStore()).migrationFlags().get()

        assertEquals(MigrationFlag.entries.toSet() - MigrationFlag.REMOVE_DOWNLOAD, flags)
    }

    @Test
    fun `a saved choice to delete downloads is respected`() {
        val saved = setOf(MigrationFlag.CHAPTER, MigrationFlag.REMOVE_DOWNLOAD)
        val store = InMemoryPreferenceStore(
            sequenceOf(InMemoryPreferenceStore.InMemoryPreference("migration_flags", saved, emptySet())),
        )

        assertEquals(saved, SourcePreferences(store).migrationFlags().get())
    }
}
