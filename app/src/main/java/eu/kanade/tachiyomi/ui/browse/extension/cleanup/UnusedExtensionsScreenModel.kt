package eu.kanade.tachiyomi.ui.browse.extension.cleanup

import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.extension.model.Extension
import kotlinx.coroutines.flow.update
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.manga.repository.MangaRepository
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.time.Duration.Companion.days

class UnusedExtensionsScreenModel(
    private val extensionManager: ExtensionManager = Injekt.get(),
    private val mangaRepository: MangaRepository = Injekt.get(),
    private val sourcePreferences: SourcePreferences = Injekt.get(),
) : StateScreenModel<UnusedExtensionsScreenModel.State>(State()) {

    init {
        screenModelScope.launchIO {
            val readAfter = System.currentTimeMillis() - UNUSED_AFTER.inWholeMilliseconds
            val usedSourceIds = mangaRepository.getUsedSourceIds(readAfter) +
                sourcePreferences.pinnedSources.get().mapNotNull(String::toLongOrNull) +
                sourcePreferences.lastUsedSource.get()
            // Also loads them if that wasn't finished yet
            extensionManager.getInstalledExtensions()
            extensionManager.installedExtensionsFlow.collect { extensions ->
                val unused = extensions.findUnused(usedSourceIds)
                mutableState.update { it.copy(isLoading = false, extensions = unused) }
            }
        }
    }

    fun toggle(extension: Extension.Installed) {
        mutableState.update {
            val pkgName = extension.pkgName
            it.copy(kept = if (pkgName in it.kept) it.kept - pkgName else it.kept + pkgName)
        }
    }

    fun toggleAll() {
        mutableState.update {
            it.copy(kept = if (it.toRemove.isEmpty()) emptySet() else it.extensions.mapTo(HashSet()) { it.pkgName })
        }
    }

    fun remove() = state.value.toRemove.forEach(extensionManager::uninstallExtension)

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val extensions: List<Extension.Installed> = emptyList(),
        /** Packages that the user wants to keep. */
        val kept: Set<String> = emptySet(),
    ) {
        val toRemove = extensions.filter { it.pkgName !in kept }
    }

    private companion object {
        val UNUSED_AFTER = 90.days
    }
}

/** Extensions of which no source is used. */
internal fun List<Extension.Installed>.findUnused(usedSourceIds: Set<Long>): List<Extension.Installed> {
    return filter { extension -> extension.sources.none { it.id in usedSourceIds } }
        .sortedBy { it.name.lowercase() }
}
