// MIKO --> Link improvements: the phone's source groups (SY source categories), pure parts.
package eu.kanade.tachiyomi.link.backend

import tachiyomi.link.api.SourcePresetDto

/**
 * Pure rules for source presets. A preset is a SY source category: its name lives in
 * `sources_tab_categories` and each membership is a `"<sourceId>|<preset>"` entry of
 * `sources_tab_source_categories` (split on the first `'|'`).
 */
object LinkPresets {

    /** Why a name cannot be used; null when it can. `|` is the membership separator. */
    fun invalidNameReason(name: String): String? = when {
        name.isBlank() -> "The name is empty"
        '|' in name -> "The name cannot contain '|'"
        else -> null
    }

    /** Ids of the members of [preset] in [membership]. */
    fun membersOf(membership: Set<String>, preset: String): Set<Long> = membership.mapNotNullTo(mutableSetOf()) {
        val separator = it.indexOf('|')
        if (separator <= 0 || it.substring(separator + 1) != preset) null else it.substring(0, separator).toLongOrNull()
    }

    /**
     * [membership] with the members of [preset] that the web can see replaced by [members]. Members
     * the web cannot see (another language, a disabled source) are kept, as hidden categories are.
     */
    fun replaceVisibleMembers(
        membership: Set<String>,
        preset: String,
        members: Set<Long>,
        visibleIds: Set<Long>,
    ): Set<String> {
        val kept = membership.filterNot { entry ->
            val separator = entry.indexOf('|')
            separator > 0 &&
                entry.substring(separator + 1) == preset &&
                entry.substring(0, separator).toLongOrNull() in visibleIds
        }
        return (kept + members.map { "$it|$preset" }).toSet()
    }

    /** Presets for the web, sorted as the phone shows them, members limited to [visibleIds] in [order]. */
    fun toDtos(
        presets: Set<String>,
        membership: Set<String>,
        activePreset: String,
        visibleIds: List<Long>,
    ): List<SourcePresetDto> = presets
        .sortedWith(String.CASE_INSENSITIVE_ORDER)
        .map { name ->
            val members = membersOf(membership, name)
            SourcePresetDto(
                name = name,
                sourceIds = visibleIds.filter { it in members }.map(Long::toString),
                active = name == activePreset,
            )
        }
}
// MIKO <--
