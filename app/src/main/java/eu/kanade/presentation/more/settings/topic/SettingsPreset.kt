package eu.kanade.presentation.more.settings.topic

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.DataSaverOn
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.ui.graphics.vector.ImageVector
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.i18n.kmk.KMR

/** Changes many settings at once for one purpose. */
enum class SettingsPreset(val titleRes: StringResource, val summaryRes: StringResource, val icon: ImageVector) {
    BATTERY(KMR.strings.preset_battery, KMR.strings.preset_battery_summary, Icons.Outlined.BatterySaver),
    DATA(KMR.strings.preset_data, KMR.strings.preset_data_summary, Icons.Outlined.DataSaverOn),
    QUALITY(KMR.strings.preset_quality, KMR.strings.preset_quality_summary, Icons.Outlined.HighQuality),
    NIGHT(KMR.strings.preset_night, KMR.strings.preset_night_summary, Icons.Outlined.Bedtime),
}

/** @property descriptionRes Says what it does, for the list that the user sees before. */
class PresetChange<T>(
    val descriptionRes: StringResource,
    private val preference: Preference<T>,
    private val value: T,
) {
    val isNeeded: Boolean
        get() = preference.get() != value

    /** Returns what undoes it. */
    fun apply(): () -> Unit {
        val wasSet = preference.isSet()
        val previous = preference.get()
        preference.set(value)
        return { if (wasSet) preference.set(previous) else preference.delete() }
    }
}

class SettingsPresets(
    private val ui: UiPreferences,
    private val reader: ReaderPreferences,
    private val library: LibraryPreferences,
    private val downloads: DownloadPreferences,
    private val sources: SourcePreferences,
) {
    fun changesOf(preset: SettingsPreset): List<PresetChange<*>> = when (preset) {
        SettingsPreset.BATTERY -> listOf(
            PresetChange(
                KMR.strings.preset_update_charging,
                library.autoUpdateDeviceRestrictions,
                library.autoUpdateDeviceRestrictions.get() + LibraryPreferences.DEVICE_CHARGING,
            ),
            PresetChange(KMR.strings.preset_no_animations_paged, reader.pageTransitionsPager, false),
            PresetChange(KMR.strings.preset_no_animations_long_strip, reader.pageTransitionsWebtoon, false),
            PresetChange(KMR.strings.preset_screen_turns_off, reader.keepScreenOn, false),
            PresetChange(KMR.strings.preset_few_pages_ahead, reader.preloadSize, FEW_PAGES),
            PresetChange(KMR.strings.preset_not_whole_chapter, reader.aggressivePageLoading, false),
        )
        SettingsPreset.DATA -> listOf(
            PresetChange(KMR.strings.preset_download_wifi, downloads.downloadOnlyOverWifi, true),
            PresetChange(
                KMR.strings.preset_update_wifi,
                library.autoUpdateDeviceRestrictions,
                library.autoUpdateDeviceRestrictions.get() + LibraryPreferences.DEVICE_ONLY_ON_WIFI,
            ),
            PresetChange(KMR.strings.preset_few_pages_ahead, reader.preloadSize, FEW_PAGES),
            PresetChange(KMR.strings.preset_not_whole_chapter, reader.aggressivePageLoading, false),
            PresetChange(KMR.strings.preset_no_suggestions, sources.relatedMangas, false),
            PresetChange(KMR.strings.preset_no_metadata, library.autoUpdateMetadata, false),
        )
        SettingsPreset.QUALITY -> listOf(
            PresetChange(KMR.strings.preset_original_images, sources.dataSaver, SourcePreferences.DataSaver.NONE),
            PresetChange(KMR.strings.preset_many_pages_ahead, reader.preloadSize, MANY_PAGES),
            PresetChange(KMR.strings.preset_more_page_space, reader.cacheSize, LARGE_CACHE_MB),
            PresetChange(KMR.strings.preset_animations_paged, reader.pageTransitionsPager, true),
            PresetChange(KMR.strings.preset_animations_long_strip, reader.pageTransitionsWebtoon, true),
        )
        SettingsPreset.NIGHT -> listOf(
            PresetChange(KMR.strings.preset_dark, ui.themeMode, ThemeMode.DARK),
            PresetChange(KMR.strings.preset_black, ui.themeDarkAmoled, true),
            PresetChange(KMR.strings.preset_reader_black, reader.readerTheme, READER_BLACK),
            PresetChange(KMR.strings.preset_reader_dim, reader.customBrightness, true),
            PresetChange(KMR.strings.preset_reader_dim_value, reader.customBrightnessValue, NIGHT_BRIGHTNESS),
            PresetChange(KMR.strings.preset_reader_warm, reader.colorFilter, true),
            PresetChange(KMR.strings.preset_reader_warm_value, reader.colorFilterValue, WARM_COLOR),
        )
    }

    private companion object {
        const val FEW_PAGES = 4
        const val MANY_PAGES = 14
        const val LARGE_CACHE_MB = "500"
        const val READER_BLACK = 1
        const val NIGHT_BRIGHTNESS = 5
        const val WARM_COLOR = 0x30FF8C00
    }
}
