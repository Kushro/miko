package eu.kanade.presentation.reader.settings

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** MIKO — batch K: the connection error card's bold title and body (mockup 12). */
class ServerResultTextTest {

    @Test
    fun `the first sentence is the title and the rest the body`() {
        val text = "Nadie responde en 192.168.1.20:8283. Comprueba el puerto. El puerto habitual es 8282."
        assertEquals(
            "Nadie responde en 192.168.1.20:8283." to "Comprueba el puerto. El puerto habitual es 8282.",
            splitResultSentence(text),
        )
    }

    @Test
    fun `one sentence has no body`() {
        assertEquals("Conectado · 935 ms" to null, splitResultSentence("Conectado · 935 ms"))
        assertEquals("Sin servidor." to null, splitResultSentence("Sin servidor."))
    }
}
