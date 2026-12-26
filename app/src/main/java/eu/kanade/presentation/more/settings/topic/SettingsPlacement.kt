package eu.kanade.presentation.more.settings.topic

/** Where a setting comes from, with the texts it has there. */
data class SettingOrigin(val source: SettingsSource, val group: String?, val title: String)

/** Picks the settings of [source] under the heading [group] with one of [titles], or any when these are left out. */
data class SettingsSelector(
    val source: SettingsSource,
    val group: String? = null,
    val titles: Set<String> = emptySet(),
) {
    fun matches(origin: SettingOrigin): Boolean {
        return origin.source == source &&
            (group == null || group == origin.group) &&
            (titles.isEmpty() || origin.title in titles)
    }
}

/** Puts what [selector] picks on the page [topic], under [section] or else the heading that it had. */
data class SettingsMove(val selector: SettingsSelector, val topic: SettingsTopic, val section: String? = null)

/** @property topic Null for the sources that keep a page of their own. */
data class SettingPlace(val topic: SettingsTopic?, val section: String?)

/**
 * Decides which page has which setting.
 *
 * What no move mentions stays on the page of its source, so a setting that is new in Komikku always shows up somewhere.
 */
class SettingsPlacement(moves: List<SettingsMove>, private val expert: List<SettingsSelector>) {

    // The ones that name settings go before the ones for everything else under the same heading
    private val moves = moves.sortedBy { it.selector.titles.isEmpty() }

    fun placeOf(origin: SettingOrigin): SettingPlace {
        val move = moves.firstOrNull { it.selector.matches(origin) }
        return if (move != null) {
            SettingPlace(move.topic, move.section ?: origin.group)
        } else {
            SettingPlace(origin.source.home, origin.group)
        }
    }

    /** Whether to leave it out until the user asks for all settings. */
    fun isExpert(origin: SettingOrigin): Boolean = expert.any { it.matches(origin) }

    /** The sources that have settings for [topic]. */
    fun sourcesOf(topic: SettingsTopic): List<SettingsSource> {
        return SettingsSource.entries.filter { source ->
            source.home == topic || moves.any { it.topic == topic && it.selector.source == source }
        }
            // Its own settings go first
            .sortedByDescending { it.home == topic }
    }
}
