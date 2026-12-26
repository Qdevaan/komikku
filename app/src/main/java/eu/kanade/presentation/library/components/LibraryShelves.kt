package eu.kanade.presentation.library.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import eu.kanade.tachiyomi.ui.library.LibraryShelf
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/** Shows only the titles of one shelf when it's tapped, and all of them when it's tapped again. */
@Composable
internal fun LibraryShelves(
    shelves: List<LibraryShelf>,
    selected: LibraryShelf?,
    onSelect: (LibraryShelf?) -> Unit,
) {
    if (shelves.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = MaterialTheme.padding.medium),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        shelves.forEach { shelf ->
            FilterChip(
                selected = shelf == selected,
                onClick = { onSelect(shelf.takeIf { it != selected }) },
                label = { Text(text = stringResource(shelf.titleRes)) },
                shape = CircleShape,
            )
        }
    }
}
