package eu.kanade.presentation.more.settings.screen

import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.File

/** MIKO — R3.4: the sections of "Image enhancement" the settings search opens. */
class UpscalingHubSectionsTest {

    private val screenSource: String by lazy {
        val path = "eu/kanade/presentation/more/settings/screen/UpscalingHubScreen.kt"
        listOf(File("src/main/java/$path"), File("app/src/main/java/$path")).first { it.exists() }.readText()
    }

    @Test
    fun `the section keys are the item keys of the screen, in its order`() {
        val keys = Regex("""item\(key = "(\w+)"\)""").findAll(screenSource).map { it.groupValues[1] }.toList()
        assertEquals(UpscalingHubSection.entries.map { it.key }, keys)
    }

    @Test
    fun `each mode shows its own sections below the mode control`() {
        val none = UpscalingHubSections.visible(EnhancementMode.NONE)
        val remote = UpscalingHubSections.visible(EnhancementMode.REMOTE)
        val local = UpscalingHubSections.visible(EnhancementMode.LOCAL)

        assertEquals(
            listOf(
                UpscalingHubSection.STATUS,
                UpscalingHubSection.MODE,
                UpscalingHubSection.STORAGE,
                UpscalingHubSection.HISTORY,
                UpscalingHubSection.DIAGNOSTICS,
            ),
            none,
        )
        assertEquals(
            listOf(UpscalingHubSection.SERVER, UpscalingHubSection.SENDING),
            remote.subList(2, 4),
        )
        assertEquals(UpscalingHubSection.LOCAL, local[2])
        listOf(remote, local).forEach {
            assertEquals(true, UpscalingHubSection.READING in it && UpscalingHubSection.DOWNLOAD in it)
        }
    }

    @Test
    fun `a section the mode hides opens at the mode control`() {
        assertEquals(1, UpscalingHubSections.scrollIndex(UpscalingHubSection.SERVER, EnhancementMode.NONE))
        assertEquals(1, UpscalingHubSections.scrollIndex(UpscalingHubSection.LOCAL, EnhancementMode.REMOTE))
        assertEquals(2, UpscalingHubSections.scrollIndex(UpscalingHubSection.SERVER, EnhancementMode.REMOTE))
        assertEquals(4, UpscalingHubSections.scrollIndex(UpscalingHubSection.DIAGNOSTICS, EnhancementMode.NONE))
    }

    @Test
    fun `every search label is listed once and is not also a section title`() {
        val labels = UpscalingHubSections.searchLabels.map { it.first }
        assertEquals(labels.size, labels.toSet().size, "a label is indexed twice")
        val titles = UpscalingHubSection.entries.map { it.titleRes }
        assertEquals(titles.size, titles.toSet().size, "two sections share a title")
        assertEquals(emptySet<Any>(), labels.toSet().intersect(titles.toSet()))
    }

    @Test
    fun `every control label of the search is drawn by the screen or its parts`() {
        val parts = listOf(
            "eu/kanade/presentation/more/settings/screen/UpscalingHubScreen.kt",
            "eu/kanade/presentation/reader/settings/UpscalingSettings.kt",
            "eu/kanade/presentation/reader/settings/UpscalingPage.kt",
            "eu/kanade/presentation/reader/settings/UpscaleServerForm.kt",
        ).joinToString("\n") { path ->
            listOf(File("src/main/java/$path"), File("app/src/main/java/$path")).first { it.exists() }.readText()
        }
        val sectionsSource = listOf(
            File("src/main/java/eu/kanade/presentation/more/settings/screen/UpscalingHubSections.kt"),
            File("app/src/main/java/eu/kanade/presentation/more/settings/screen/UpscalingHubSections.kt"),
        ).first { it.exists() }.readText()
        val names = Regex("""MKMR\.strings\.(\w+) to UpscalingHubSection""")
            .findAll(sectionsSource)
            .map { it.groupValues[1] }
            .toList()

        assertEquals(UpscalingHubSections.searchLabels.size, names.size)
        assertEquals(emptyList<String>(), names.filterNot { "MKMR.strings.$it" in parts })
    }
}
