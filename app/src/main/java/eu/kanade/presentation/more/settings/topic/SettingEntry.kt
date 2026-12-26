package eu.kanade.presentation.more.settings.topic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.core.screen.Screen
import eu.kanade.presentation.more.settings.Preference
import kotlinx.collections.immutable.toImmutableList
import tachiyomi.core.common.preference.Preference as PreferenceData

/**
 * One setting, with the page that it's on.
 *
 * @property id Stays the same when the app restarts, so it can be saved.
 * @property item With the name that [SettingsLayout] gives it.
 * @property isExpert Whether to leave it out until the user asks for all settings.
 * @property keywords Other words to find it by.
 */
data class SettingEntry(
    val id: String,
    val source: SettingsSource,
    val topic: SettingsTopic?,
    val section: String?,
    val item: Preference.PreferenceItem<*, *>,
    val isExpert: Boolean,
    val keywords: String,
) {
    /** The page that has it. */
    fun getPage(): Screen = topic?.let(::SettingsTopicScreen) ?: source.screen
}

@Composable
fun rememberSettingsLayout(): SettingsLayout {
    val context = LocalContext.current
    // The texts change with the language
    return remember(context, LocalConfiguration.current) { SettingsLayout(context) }
}

/** The settings of [sources], in the order that their screens have them. */
@Composable
fun getSettingEntries(layout: SettingsLayout, sources: Collection<SettingsSource>): List<SettingEntry> {
    val entries = mutableListOf<SettingEntry>()
    for (source in sources) {
        key(source) {
            if (source.screen.isEnabled()) {
                source.screen.getPreferences().forEach { preference ->
                    when (preference) {
                        is Preference.PreferenceGroup -> {
                            if (preference.enabled) {
                                preference.preferenceItems.mapTo(entries) { toEntry(layout, source, preference.title, it) }
                            }
                        }
                        is Preference.PreferenceItem<*, *> -> entries += toEntry(layout, source, null, preference)
                    }
                }
            }
        }
    }
    // Lists need a different id for each of them
    val counts = mutableMapOf<String, Int>()
    return entries.map { entry ->
        val count = counts.merge(entry.id, 1, Int::plus) ?: 1
        if (count == 1) entry else entry.copy(id = "${entry.id}|$count")
    }
}

private fun toEntry(
    layout: SettingsLayout,
    source: SettingsSource,
    group: String?,
    item: Preference.PreferenceItem<*, *>,
): SettingEntry {
    val origin = SettingOrigin(source, group, item.title)
    val place = layout.placement.placeOf(origin)
    val name = layout.nameOf(origin)
    return SettingEntry(
        id = "${source.name}|${item.data?.key() ?: item.title}",
        source = source,
        topic = place.topic,
        section = place.section,
        item = if (name != null) item.withName(name) else item,
        isExpert = layout.placement.isExpert(origin),
        keywords = layout.keywordsOf(origin),
    )
}

/** Puts them under their headings. Those without a heading go first. */
@Suppress("UNCHECKED_CAST")
fun List<SettingEntry>.toPreferences(): List<Preference> {
    val (loose, grouped) = partition { it.section == null }
    return loose.map { it.item } + grouped.groupBy { it.section }.map { (section, entries) ->
        Preference.PreferenceGroup(
            title = section.orEmpty(),
            // Without this, a heading stays when everything below it is hidden
            enabled = entries.any { it.item.enabled },
            preferenceItems = entries
                // The values of a setting are never null
                .map { it.item as Preference.PreferenceItem<out Any, out Any> }
                .toImmutableList(),
        )
    }
}

/** Where its value is saved, for the settings that have only one value. */
val Preference.PreferenceItem<*, *>.data: PreferenceData<*>?
    get() = when (this) {
        is Preference.PreferenceItem.SwitchPreference -> preference
        is Preference.PreferenceItem.SliderPreference -> preference
        is Preference.PreferenceItem.ListPreference<*> -> preference
        is Preference.PreferenceItem.MultiSelectListPreference -> preference
        is Preference.PreferenceItem.EditTextPreference -> preference
        else -> null
    }

val Preference.PreferenceItem<*, *>.isChanged: Boolean
    get() = data?.let { it.isSet() && it.get() != it.defaultValue() } == true

/**
 * Goes back to the value that a new installation has.
 *
 * It's handled like a choice of the user: for example, turning off the app lock still asks for the fingerprint.
 */
suspend fun Preference.PreferenceItem<*, *>.reset() {
    when (this) {
        is Preference.PreferenceItem.SwitchPreference -> preference.resetIf(onValueChanged)
        is Preference.PreferenceItem.MultiSelectListPreference -> preference.resetIf(onValueChanged)
        is Preference.PreferenceItem.EditTextPreference -> preference.resetIf(onValueChanged)
        is Preference.PreferenceItem.ListPreference<*> -> preference.resetIf { internalOnValueChanged(it!!) }
        is Preference.PreferenceItem.SliderPreference -> preference?.delete()
        else -> Unit
    }
}

private suspend fun <T> PreferenceData<T>.resetIf(isAllowed: suspend (T) -> Boolean) {
    if (isAllowed(defaultValue())) delete()
}

private fun Preference.PreferenceItem<*, *>.withName(name: SettingsLayout.Text): Preference.PreferenceItem<*, *> {
    return when (this) {
        is Preference.PreferenceItem.TextPreference -> copy(title = name.title, subtitle = name.summary ?: subtitle)
        is Preference.PreferenceItem.SwitchPreference -> copy(title = name.title, subtitle = name.summary ?: subtitle)
        is Preference.PreferenceItem.SliderPreference -> copy(title = name.title, subtitle = name.summary ?: subtitle)
        is Preference.PreferenceItem.ListPreference<*> -> copy(title = name.title)
        is Preference.PreferenceItem.MultiSelectListPreference -> copy(title = name.title)
        is Preference.PreferenceItem.EditTextPreference -> copy(title = name.title)
        is Preference.PreferenceItem.InfoPreference -> copy(title = name.title)
        else -> this
    }
}
