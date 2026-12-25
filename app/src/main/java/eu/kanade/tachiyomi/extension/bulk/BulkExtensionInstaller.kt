package eu.kanade.tachiyomi.extension.bulk

import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.base.BasePreferences.ExtensionInstaller
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

/**
 * Installs all the available extensions. It isn't tied to a screen, so it goes on when the user leaves the list.
 */
class BulkExtensionInstaller(
    private val extensionManager: ExtensionManager,
    private val sourcePreferences: SourcePreferences,
    private val basePreferences: BasePreferences,
) {
    private val queue = BulkInstallQueue(extensionManager.scope, ::install)

    val state: StateFlow<BulkInstallQueue.State<Extension.Available>?> = queue.state

    fun findExtensions(onlyEnabledLanguages: Boolean, includeNsfw: Boolean): List<Extension.Available> {
        val present = extensionManager.installedExtensionsFlow.value.map { it.pkgName } +
            extensionManager.untrustedExtensionsFlow.value.map { it.pkgName }
        return extensionManager.availableExtensionsFlow.value.selectForBulkInstall(
            presentPkgNames = present.toSet(),
            languages = sourcePreferences.enabledLanguages.get().takeIf { onlyEnabledLanguages },
            // The app doesn't load 18+ extensions while they're turned off in its settings
            includeNsfw = includeNsfw && sourcePreferences.showNsfwSource.get(),
        )
    }

    fun start(extensions: List<Extension.Available>) {
        val parallelInstalls = when (basePreferences.extensionInstaller.get()) {
            ExtensionInstaller.PRIVATE, ExtensionInstaller.SHIZUKU -> 4
            // Android asks to confirm each one, so don't pile up the dialogs
            ExtensionInstaller.PACKAGEINSTALLER, ExtensionInstaller.LEGACY -> 1
        }
        queue.start(extensions, parallelInstalls)
    }

    fun retryFailed() {
        start(state.value?.failed.orEmpty())
    }

    fun cancel() = queue.cancel()

    fun dismiss() = queue.dismiss()

    private suspend fun install(extension: Extension.Available): InstallStep {
        var isDone = false
        try {
            return extensionManager.installExtension(extension)
                .first { it.isCompleted() }
                .also { isDone = true }
        } finally {
            if (!isDone) extensionManager.cancelInstallUpdateExtension(extension)
        }
    }
}

/**
 * @param presentPkgNames Packages that are installed already. Only one extension per package can be installed.
 * @param languages Null for all languages.
 */
internal fun List<Extension.Available>.selectForBulkInstall(
    presentPkgNames: Set<String>,
    languages: Set<String>?,
    includeNsfw: Boolean,
): List<Extension.Available> {
    return filter { extension ->
        extension.pkgName !in presentPkgNames &&
            (includeNsfw || !extension.isNsfw) &&
            (languages == null || extension.sources.any { it.lang in languages })
    }
        // Several stores can offer the same package
        .groupBy { it.pkgName }
        .map { (_, samePackage) -> samePackage.maxBy { it.versionCode } }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
}
