package eu.kanade.tachiyomi.source

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import tachiyomi.domain.source.model.StubSource

@Execution(ExecutionMode.CONCURRENT)
class StubSourceChangesTest {

    private fun stub(id: Long, name: String, lang: String = "en") = StubSource(id = id, lang = lang, name = name)

    @Test
    fun `sources equal to their stored row are not changes`() {
        val stored = listOf(stub(1, "A"), stub(2, "B"))
        findStubSourceChanges(stored, loaded = listOf(stub(2, "B"), stub(1, "A"))) shouldBe emptyList()
    }

    @Test
    fun `new, renamed and relabelled sources are changes`() {
        val stored = listOf(stub(1, "A"), stub(2, "B"), stub(3, "Not loaded"))
        val loaded = listOf(stub(1, "A2"), stub(2, "B", lang = "es"), stub(4, "New"))
        findStubSourceChanges(stored, loaded) shouldBe listOf(
            StubSourceChange(stub(1, "A"), stub(1, "A2")),
            StubSourceChange(stub(2, "B"), stub(2, "B", lang = "es")),
            StubSourceChange(null, stub(4, "New")),
        )
    }

    @Test
    fun `the last loaded source with a repeated id wins`() {
        val loaded = listOf(stub(1, "First"), stub(1, "Last"))
        findStubSourceChanges(stored = listOf(stub(1, "Last")), loaded) shouldBe emptyList()
    }
}
