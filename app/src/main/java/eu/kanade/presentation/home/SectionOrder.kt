package eu.kanade.presentation.home

/** The order of the sections of a page, with those that are hidden. */
data class SectionOrder<T : Enum<T>>(val items: List<Item<T>>) {

    data class Item<T : Enum<T>>(val section: T, val isVisible: Boolean)

    val visible: List<T> get() = items.filter { it.isVisible }.map { it.section }

    fun move(from: Int, to: Int): SectionOrder<T> {
        return copy(items = items.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun setVisible(section: T, isVisible: Boolean): SectionOrder<T> {
        return copy(items = items.map { if (it.section == section) it.copy(isVisible = isVisible) else it })
    }

    fun toNames(): List<String> = items.map { if (it.isVisible) it.section.name else HIDDEN + it.section.name }

    companion object {
        private const val HIDDEN = "-"

        /** Sections that an update added aren't in [names] yet, so they come last. */
        fun <T : Enum<T>> fromNames(names: List<String>, all: List<T>): SectionOrder<T> {
            val saved = names.mapNotNull { name ->
                val section = all.find { it.name == name.removePrefix(HIDDEN) } ?: return@mapNotNull null
                Item(section, isVisible = !name.startsWith(HIDDEN))
            }
                .distinctBy { it.section }
            val savedSections = saved.map { it.section }
            return SectionOrder(saved + (all - savedSections.toSet()).map { Item(it, isVisible = true) })
        }
    }
}
