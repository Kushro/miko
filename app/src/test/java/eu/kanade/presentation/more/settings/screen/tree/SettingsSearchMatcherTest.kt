package eu.kanade.presentation.more.settings.screen.tree

import eu.kanade.presentation.more.settings.screen.tree.SettingsSearchMatcher.Entry
import eu.kanade.presentation.more.settings.screen.tree.SettingsSearchMatcher.Kind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** MIKO — R3.4: settings search matching (C3-21). */
class SettingsSearchMatcherTest {

    private fun entry(
        title: String,
        kind: Kind = Kind.ROW,
        summary: String? = null,
        breadcrumbs: String = "Ajustes",
        route: String = title,
    ) = Entry(route, title, summary, breadcrumbs, kind, highlightKey = null)

    private fun titles(results: List<Entry<String>>) = results.map { it.title }

    @Test
    fun `accents and case are ignored`() {
        assertEquals("categorias de la biblioteca", SettingsSearchMatcher.normalize("  Categorías  de la Biblioteca "))
        val results = SettingsSearchMatcher.search(listOf(entry("Categorías")), "categorias")
        assertEquals(listOf("Categorías"), titles(results))
    }

    @Test
    fun `the query has to start a word`() {
        assertTrue(SettingsSearchMatcher.startsWord("modo de fuentes", "fuen"))
        assertTrue(SettingsSearchMatcher.startsWord("contenido +18", "18"))
        assertFalse(SettingsSearchMatcher.startsWord("sistema de sugerencias", "tema"))

        val results = SettingsSearchMatcher.search(
            listOf(entry("Sistema de sugerencias"), entry("Tema", Kind.GROUP)),
            "tema",
        )
        assertEquals(listOf("Tema"), titles(results))
    }

    @Test
    fun `a screen comes before the rows that share its name`() {
        val results = SettingsSearchMatcher.search(
            listOf(
                entry("Descargas automáticas"),
                entry("Descargar solo con wifi"),
                entry("Descargas", Kind.SCREEN),
            ),
            "descargas",
        )
        assertEquals(listOf("Descargas", "Descargas automáticas"), titles(results))
    }

    @Test
    fun `a keyword counts like the start of the title`() {
        val results = SettingsSearchMatcher.search(
            listOf(
                entry("Tema según la portada"),
                Entry("theme", "Esquema de colores", null, "Apariencia", Kind.GROUP, null, keywords = "tema, modo oscuro"),
            ),
            "tema",
        )
        assertEquals(listOf("Esquema de colores", "Tema según la portada"), titles(results))
    }

    @Test
    fun `a title match beats a summary match`() {
        val results = SettingsSearchMatcher.search(
            listOf(
                entry("Mejora de imagen", Kind.SCREEN, summary = "upscaling, waifu2x"),
                entry("Upscaling en el lector"),
            ),
            "upscaling",
        )
        assertEquals(listOf("Upscaling en el lector", "Mejora de imagen"), titles(results))
    }

    @Test
    fun `a cover row and the subpage it opens appear once`() {
        val results = SettingsSearchMatcher.search(
            listOf(
                entry("Paginado", Kind.ROW, breadcrumbs = "Lector", route = "cover"),
                entry("Paginado", Kind.SCREEN, breadcrumbs = "Lector", route = "subpage"),
                entry("Paginado", Kind.GROUP, breadcrumbs = "Lector > Otros", route = "others"),
            ),
            "paginado",
        )
        assertEquals(listOf("subpage", "others"), results.map { it.route })
    }

    @Test
    fun `ties keep the order of the tree`() {
        val results = SettingsSearchMatcher.search(
            listOf(entry("Tema de la app", breadcrumbs = "A"), entry("Tema oscuro", breadcrumbs = "B")),
            "tema",
        )
        assertEquals(listOf("Tema de la app", "Tema oscuro"), titles(results))
    }

    @Test
    fun `an empty or blank query finds nothing`() {
        assertEquals(emptyList<Entry<String>>(), SettingsSearchMatcher.search(listOf(entry("Tema")), "  "))
    }

    @Test
    fun `results are capped`() {
        val many = (1..50).map { entry("Tema $it", breadcrumbs = "$it") }
        assertEquals(SettingsSearchMatcher.DEFAULT_LIMIT, SettingsSearchMatcher.search(many, "tema").size)
    }

    @Test
    fun `breadcrumbs follow the reading direction`() {
        assertEquals("Lector > Paginado", SettingsSearchMatcher.breadcrumbs(listOf("Lector", "Paginado"), isLtr = true))
        assertEquals("Paginado < Lector", SettingsSearchMatcher.breadcrumbs(listOf("Lector", "Paginado"), isLtr = false))
    }
}
