package eu.kanade.presentation.more.settings.topic

import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.presentation.privatelibrary.TemporaryPreferenceStore
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.library.service.LibraryPreferences

class SettingsPresetsTest {
    private val store = TemporaryPreferenceStore()
    private val ui = UiPreferences(store)
    private val reader = ReaderPreferences(store)
    private val library = LibraryPreferences(store)
    private val downloads = DownloadPreferences(store)
    private val presets = SettingsPresets(ui, reader, library, downloads, SourcePreferences(store))

    @ParameterizedTest
    @EnumSource
    fun `nothing is left to change after it was applied`(preset: SettingsPreset) {
        presets.changesOf(preset).forEach { it.apply() }

        presets.changesOf(preset).filter { it.isNeeded }.shouldBeEmpty()
    }

    @Test
    fun `undo brings back what the user had`() {
        ui.themeMode.set(ThemeMode.LIGHT)

        val undo = presets.changesOf(SettingsPreset.NIGHT).map { it.apply() }
        ui.themeMode.get() shouldBe ThemeMode.DARK
        undo.forEach { it() }

        ui.themeMode.get() shouldBe ThemeMode.LIGHT
        ui.themeDarkAmoled.get() shouldBe false
        ui.themeDarkAmoled.isSet() shouldBe false
    }

    @Test
    fun `saving battery keeps the other limits on updates`() {
        library.autoUpdateDeviceRestrictions.set(setOf(LibraryPreferences.DEVICE_NETWORK_NOT_METERED))

        presets.changesOf(SettingsPreset.BATTERY).forEach { it.apply() }

        library.autoUpdateDeviceRestrictions.get() shouldBe
            setOf(LibraryPreferences.DEVICE_NETWORK_NOT_METERED, LibraryPreferences.DEVICE_CHARGING)
    }
}
