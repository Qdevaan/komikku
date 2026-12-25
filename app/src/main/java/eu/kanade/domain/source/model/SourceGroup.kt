package eu.kanade.domain.source.model

/**
 * Sources that can be included or excluded together.
 */
data class SourceGroup(
    val type: Type,
    val sourceIds: List<Long>,
    val isIncluded: Boolean,
) {
    sealed interface Type {
        data object Nsfw : Type

        /** One of the source categories made by the user. */
        data class Category(val name: String) : Type
    }
}

/**
 * @param sourceIds All the sources that are shown.
 * @param sourcesInCategories Entries of `sourceId|category`, as they're saved in the preferences.
 */
fun buildSourceGroups(
    sourceIds: Set<Long>,
    nsfwSourceIds: Set<Long>,
    sourcesInCategories: Set<String>,
    disabledSources: Set<String>,
    excludeNsfw: Boolean,
): List<SourceGroup> {
    val nsfwIds = sourceIds.filter { it in nsfwSourceIds }
    val nsfwGroup = SourceGroup(SourceGroup.Type.Nsfw, nsfwIds, isIncluded = !excludeNsfw)
        // Keep it while excluded, or there would be no way to turn it back on
        .takeIf { nsfwIds.isNotEmpty() || excludeNsfw }

    val categoryGroups = sourcesInCategories
        .mapNotNull { entry ->
            val id = entry.substringBefore('|').toLongOrNull()?.takeIf { it in sourceIds } ?: return@mapNotNull null
            entry.substringAfter('|') to id
        }
        .groupBy({ it.first }, { it.second })
        .toSortedMap(String.CASE_INSENSITIVE_ORDER.thenBy { it })
        .map { (name, ids) ->
            SourceGroup(
                type = SourceGroup.Type.Category(name),
                sourceIds = ids,
                isIncluded = ids.none { it.toString() in disabledSources },
            )
        }

    return listOfNotNull(nsfwGroup) + categoryGroups
}
