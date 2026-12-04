package eu.kanade.presentation.more.settings.widget

/**
 * MIKO — C3-45: the account name a tracker row can show, or null when what the tracker stored is
 * not a name a person would recognise. AniList, Shikimori and MangaUpdates store a numeric user id
 * and the self-hosted trackers store the placeholder "user"; those rows just say "Connected".
 */
object TrackerAccountName {

    private const val PLACEHOLDER = "user"

    fun displayName(stored: String): String? {
        val name = stored.trim()
        return name.takeUnless { it.isEmpty() || it.all(Char::isDigit) || it == PLACEHOLDER }
    }
}
