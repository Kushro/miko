package eu.kanade.presentation.category.components

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** MIKO — the rename dialog shows no "required" hint until an empty submit. */
class RenameFieldMessageTest {

    @Test
    fun `nothing is shown before a submit`() {
        renameFieldMessage(nameAlreadyExists = false, emptySubmitted = false) shouldBe null
    }

    @Test
    fun `an empty submit asks for a name`() {
        renameFieldMessage(nameAlreadyExists = false, emptySubmitted = true) shouldBe NameFieldMessage.Required
    }

    @Test
    fun `an existing name wins over the empty-submit error`() {
        renameFieldMessage(nameAlreadyExists = true, emptySubmitted = false) shouldBe NameFieldMessage.AlreadyExists
        renameFieldMessage(nameAlreadyExists = true, emptySubmitted = true) shouldBe NameFieldMessage.AlreadyExists
    }
}
