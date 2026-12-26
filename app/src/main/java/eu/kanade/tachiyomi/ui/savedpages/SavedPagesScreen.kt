package eu.kanade.tachiyomi.ui.savedpages

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.CoverGridPlaceholder
import eu.kanade.presentation.savedpages.SavedPageDialog
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.data.saver.SavedPage
import eu.kanade.tachiyomi.util.system.toShareIntent
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The pages that were saved while reading. */
class SavedPagesScreen : Screen() {

    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { SavedPagesScreenModel() }
        val state by screenModel.state.collectAsState()

        Scaffold(
            topBar = { scrollBehavior ->
                AppBar(
                    title = stringResource(KMR.strings.label_saved_pages),
                    navigateUp = navigator::pop,
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { contentPadding ->
            val pages = state.pages
            when {
                pages == null -> CoverGridPlaceholder(contentPadding = contentPadding)
                pages.isEmpty() -> EmptyScreen(
                    stringRes = KMR.strings.saved_pages_empty,
                    modifier = Modifier.padding(contentPadding),
                )
                else -> PagesGrid(
                    months = state.months,
                    contentPadding = contentPadding,
                    onClick = screenModel::open,
                )
            }
        }

        state.open?.let { page ->
            SavedPageDialog(
                page = page,
                onPrevious = state.previous?.let { { screenModel.open(it) } },
                onNext = state.next?.let { { screenModel.open(it) } },
                onShare = { context.startActivity(screenModel.getShareUri(page).toShareIntent(context)) },
                onDelete = { screenModel.delete(page) },
                onMoveToPictures = { screenModel.moveToPictures(page) }.takeIf { page.isInApp },
                onDismissRequest = { screenModel.open(null) },
            )
        }
    }

    @Composable
    private fun PagesGrid(
        months: Map<YearMonth, List<SavedPage>>,
        contentPadding: PaddingValues,
        onClick: (SavedPage) -> Unit,
    ) {
        val monthFormat = remember {
            val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMMy")
            DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 110.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = MaterialTheme.padding.small),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
        ) {
            months.forEach { (month, pages) ->
                item(key = month.toString(), span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = month.format(monthFormat),
                        modifier = Modifier.padding(MaterialTheme.padding.small),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                items(pages, key = { it.uri.toString() }) { page ->
                    Box(modifier = Modifier.animateItem()) {
                        AsyncImage(
                            model = page.uri,
                            contentDescription = page.name,
                            modifier = Modifier
                                .fillMaxSize()
                                .aspectRatio(2 / 3f)
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onClick(page) },
                            contentScale = ContentScale.Crop,
                        )
                        if (page.isPrivate) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(MaterialTheme.padding.extraSmall),
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = stringResource(KMR.strings.saved_pages_is_private),
                                    modifier = Modifier.padding(MaterialTheme.padding.extraSmall),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
