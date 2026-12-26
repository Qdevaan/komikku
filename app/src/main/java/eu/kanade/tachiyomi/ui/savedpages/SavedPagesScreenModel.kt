package eu.kanade.tachiyomi.ui.savedpages

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import eu.kanade.tachiyomi.data.saver.SavedPage
import eu.kanade.tachiyomi.data.saver.SavedPages
import eu.kanade.tachiyomi.data.saver.isOfPrivateTitle
import eu.kanade.tachiyomi.util.storage.DiskUtil
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.manga.interactor.GetManga
import tachiyomi.domain.privatelibrary.service.PrivateLibrary
import tachiyomi.domain.privatelibrary.service.PrivateLibraryLock
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

class SavedPagesScreenModel(
    private val context: Application = Injekt.get(),
    private val savedPages: SavedPages = SavedPages(context, Injekt.get()),
    private val getManga: GetManga = Injekt.get(),
    private val privateLibrary: PrivateLibrary = Injekt.get(),
    private val lock: PrivateLibraryLock = Injekt.get(),
) : StateScreenModel<SavedPagesScreenModel.State>(State()) {

    private val changes = MutableStateFlow(0)

    init {
        screenModelScope.launchIO {
            combine(changes, privateLibrary.subscribeIds(), lock.isUnlocked) { _, ids, isUnlocked -> ids to isUnlocked }
                .collectLatest { (privateIds, isUnlocked) ->
                    if (!isUnlocked) {
                        // Right away, and not only once the rest is loaded
                        mutableState.update { state -> state.copy(pages = state.pages?.filterNot { it.isPrivate }) }
                    }
                    val privateTitles = privateIds.mapNotNull { getManga.await(it) }
                        .flatMap { listOf(it.title, it.ogTitle) }
                        .distinct()
                        .map { DiskUtil.buildValidFilename(it) }
                    val pages = savedPages.getAll()
                        .map { it.copy(isPrivate = it.isPrivate || isOfPrivateTitle(it.name, privateTitles)) }
                        .filter { isUnlocked || !it.isPrivate }
                    mutableState.update { it.copy(pages = pages) }
                }
        }
    }

    fun reload() = changes.update { it + 1 }

    fun open(page: SavedPage?) = mutableState.update { it.copy(openPage = page?.uri) }

    fun getShareUri(page: SavedPage): Uri = savedPages.getShareUri(page)

    /** Shows the next page after it, if there is one. */
    fun delete(page: SavedPage) {
        screenModelScope.launchIO {
            if (savedPages.delete(page)) {
                mutableState.update { state ->
                    state.copy(pages = state.pages?.minus(page), openPage = (state.next ?: state.previous)?.uri)
                }
            } else {
                withUIContext { context.toast(KMR.strings.saved_pages_delete_failed) }
            }
            reload()
        }
    }

    fun moveToPictures(page: SavedPage) {
        screenModelScope.launchIO {
            try {
                savedPages.moveToPictures(page)
                withUIContext { context.toast(KMR.strings.saved_pages_moved) }
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e)
                withUIContext { context.toast(e.message) }
            }
            open(null)
            reload()
        }
    }

    /**
     * @property pages Null while they're loading.
     * @property openPage The one that fills the screen.
     */
    @Immutable
    data class State(
        val pages: List<SavedPage>? = null,
        private val openPage: Uri? = null,
    ) {
        private val openIndex: Int = pages.orEmpty().indexOfFirst { it.uri == openPage }

        /** Null as well if it isn't in the list any more, such as when the private library locks. */
        val open: SavedPage? = pages?.getOrNull(openIndex)
        val previous: SavedPage? = if (open == null) null else pages?.getOrNull(openIndex - 1)
        val next: SavedPage? = if (open == null) null else pages?.getOrNull(openIndex + 1)

        val months: Map<YearMonth, List<SavedPage>> = pages.orEmpty().groupBy {
            YearMonth.from(Instant.ofEpochMilli(it.savedAt).atZone(ZoneId.systemDefault()))
        }
    }
}
