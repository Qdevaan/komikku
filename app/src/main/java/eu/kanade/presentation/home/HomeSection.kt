package eu.kanade.presentation.home

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.kmk.KMR

/** What Home shows below the titles to go on with. The user can hide them and change their order. */
enum class HomeSection(val titleRes: StringResource) {
    NEW_CHAPTERS(KMR.strings.home_new_chapters),
    READ_NEXT(KMR.strings.label_read_next),
    FOR_YOU(KMR.strings.home_for_you),
    RELATED(KMR.strings.home_related),
    GOAL(KMR.strings.reading_goal),
}
