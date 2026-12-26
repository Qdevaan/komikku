package eu.kanade.presentation.more.settings.topic

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SettingsPlacementTest {
    private val placement = SettingsPlacement(
        moves = listOf(
            SettingsMove(SettingsSelector(SettingsSource.READER, "Fork"), SettingsTopic.READER_PERFORMANCE, "Loading"),
            SettingsMove(
                SettingsSelector(SettingsSource.READER, titles = setOf("Page layout")),
                SettingsTopic.READER_PAGED,
            ),
            SettingsMove(SettingsSelector(SettingsSource.ADVANCED, "Reader"), SettingsTopic.READER_PERFORMANCE),
        ),
        expert = listOf(
            SettingsSelector(SettingsSource.READER, "Paged", setOf("Pan")),
            SettingsSelector(SettingsSource.ADVANCED, "Reader"),
        ),
    )

    private fun reader(group: String?, title: String) = SettingOrigin(SettingsSource.READER, group, title)

    @Test
    fun `a setting that isn't mentioned stays on the page of its screen`() {
        placement.placeOf(reader("Display", "New in Komikku")) shouldBe
            SettingPlace(SettingsTopic.READER_GENERAL, "Display")
        placement.placeOf(reader(null, "Without a heading")) shouldBe SettingPlace(SettingsTopic.READER_GENERAL, null)
    }

    @Test
    fun `naming a setting is stronger than naming its heading`() {
        placement.placeOf(reader("Fork", "Page layout")) shouldBe SettingPlace(SettingsTopic.READER_PAGED, "Fork")
        placement.placeOf(reader("Fork", "Retry")) shouldBe SettingPlace(SettingsTopic.READER_PERFORMANCE, "Loading")
    }

    @Test
    fun `the same heading on another screen isn't moved`() {
        placement.placeOf(SettingOrigin(SettingsSource.LIBRARY, "Reader", "Other")) shouldBe
            SettingPlace(SettingsTopic.LIBRARY, "Reader")
    }

    @Test
    fun `a screen that is still a page keeps its settings`() {
        placement.placeOf(SettingOrigin(SettingsSource.DISCORD, null, "Status")) shouldBe SettingPlace(null, null)
    }

    @Test
    fun `only leaves out what is for experts`() {
        placement.isExpert(reader("Paged", "Pan")) shouldBe true
        placement.isExpert(reader("Long strip", "Pan")) shouldBe false
        placement.isExpert(SettingOrigin(SettingsSource.ADVANCED, "Reader", "Decoder")) shouldBe true
    }

    @Test
    fun `knows which screens a page needs`() {
        placement.sourcesOf(SettingsTopic.READER_PERFORMANCE) shouldContainExactly
            listOf(SettingsSource.READER, SettingsSource.ADVANCED)
        placement.sourcesOf(SettingsTopic.BACKUP) shouldContainExactly listOf(SettingsSource.DATA)
        placement.sourcesOf(SettingsTopic.READER) shouldContainExactly emptyList()
    }
}
