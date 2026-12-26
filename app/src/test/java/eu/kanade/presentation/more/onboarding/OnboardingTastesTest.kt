package eu.kanade.presentation.more.onboarding

import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.ui.reader.setting.ReadingMode
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test

class OnboardingTastesTest {

    @Test
    fun `one taste decides how pages turn`() {
        setOf(ReadingTaste.WEBTOON).toReadingMode() shouldBe ReadingMode.WEBTOON
        setOf(ReadingTaste.COMIC).toReadingMode() shouldBe ReadingMode.LEFT_TO_RIGHT
        setOf(ReadingTaste.COMIC, ReadingTaste.MANGA).toReadingMode() shouldBe null
        emptySet<ReadingTaste>().toReadingMode() shouldBe null
    }

    @Test
    fun `only well-known sources for the tastes are suggested`() {
        val available = listOf("Webtoons.com", "Some Scans", "Manga Plus by Shueisha", "MangaDex").map(::extension)

        available.suggestFor(setOf(ReadingTaste.MANGA)).map { it.name } shouldContainExactly
            listOf("MangaDex", "Manga Plus by Shueisha")
        available.suggestFor(emptySet()).map { it.name } shouldContainExactly
            listOf("MangaDex", "Manga Plus by Shueisha", "Webtoons.com")
    }

    private fun extension(name: String): Extension.Available = mockk { every { this@mockk.name } returns name }
}
