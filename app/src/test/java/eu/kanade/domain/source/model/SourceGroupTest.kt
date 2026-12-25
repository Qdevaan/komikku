package eu.kanade.domain.source.model

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SourceGroupTest {

    private fun groups(
        sourceIds: Set<Long> = setOf(1, 2, 3),
        nsfw: Set<Long> = emptySet(),
        categories: Set<String> = emptySet(),
        disabled: Set<String> = emptySet(),
        excludeNsfw: Boolean = false,
    ) = buildSourceGroups(sourceIds, nsfw, categories, disabled, excludeNsfw)

    @Test
    fun `No groups without 18+ sources or categories`() {
        groups() shouldBe emptyList()
    }

    @Test
    fun `The 18+ group only holds sources that are shown`() {
        groups(nsfw = setOf(2, 9)) shouldBe listOf(SourceGroup(SourceGroup.Type.Nsfw, listOf(2), true))
    }

    @Test
    fun `The 18+ group stays while excluded, so it can be included again`() {
        groups(excludeNsfw = true) shouldBe listOf(SourceGroup(SourceGroup.Type.Nsfw, emptyList(), false))
    }

    @Test
    fun `A category is included when none of its sources is disabled`() {
        groups(
            categories = setOf("1|manhwa", "2|manhwa", "3|Action|Fantasy", "9|Gone", "x|Broken"),
            disabled = setOf("2"),
        ) shouldBe listOf(
            SourceGroup(SourceGroup.Type.Category("Action|Fantasy"), listOf(3), true),
            SourceGroup(SourceGroup.Type.Category("manhwa"), listOf(1, 2), false),
        )
    }
}
