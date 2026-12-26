package eu.kanade.presentation.home

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SectionOrderTest {

    private enum class Section { A, B, C }

    private fun parse(vararg names: String) = SectionOrder.fromNames(names.toList(), Section.entries)

    @Test
    fun `everything is visible at first`() {
        parse().visible shouldBe listOf(Section.A, Section.B, Section.C)
    }

    @Test
    fun `the order and what is hidden are kept`() {
        val order = parse().move(from = 2, to = 0).setVisible(Section.A, false)

        order.toNames() shouldBe listOf("C", "-A", "B")
        parse("C", "-A", "B") shouldBe order
        order.visible shouldBe listOf(Section.C, Section.B)
    }

    @Test
    fun `new sections come last and unknown ones are left out`() {
        parse("C", "REMOVED", "A", "A").visible shouldBe listOf(Section.C, Section.A, Section.B)
    }
}
