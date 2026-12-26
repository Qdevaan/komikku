package eu.kanade.tachiyomi.data.saver

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SavedPagesTest {

    @Test
    fun `a page saved before its title became private is private`() {
        isOfPrivateTitle("My Title - Chapter 1 - 003.jpg", listOf("Other", "My Title")) shouldBe true
        isOfPrivateTitle("Another - Chapter 1 - 003.jpg", listOf("Other", "My Title")) shouldBe false
    }

    @Test
    fun `an empty title is nobody's`() {
        isOfPrivateTitle("Another - Chapter 1 - 003.jpg", listOf("")) shouldBe false
        isOfPrivateTitle("Another - Chapter 1 - 003.jpg", emptyList()) shouldBe false
    }
}
