package eu.kanade.tachiyomi.ui.reader

import io.kotest.matchers.collections.shouldContainExactly
import org.junit.jupiter.api.Test

class PenButtonTest {

    @Test
    fun `holding the button is one press`() {
        val button = PenButton()
        listOf(false, true, true, true, false, true, false).map(button::update) shouldContainExactly
            listOf(false, true, false, false, false, true, false)
    }
}
