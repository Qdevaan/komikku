package eu.kanade.presentation.manga.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.rating.model.TitleRating
import tachiyomi.domain.rating.service.TitleRatings
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** The user's own stars, and whether they gave up on it. */
@Composable
internal fun TitleRatingRow(manga: Manga, modifier: Modifier = Modifier) {
    val ratings = remember { Injekt.get<TitleRatings>() }
    val rating by remember(manga.id) { ratings.subscribe(manga) }.collectAsState(initial = TitleRating.NONE)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (star in 1..TitleRating.MAX_STARS) {
            val isFilled = star <= rating.stars
            IconToggleButton(
                checked = isFilled,
                onCheckedChange = {
                    // The same star again takes them all away
                    ratings.set(manga, rating.copy(stars = if (star == rating.stars) 0 else star))
                },
            ) {
                Icon(
                    imageVector = if (isFilled) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = stringResource(KMR.strings.rating_stars, star),
                    tint = if (isFilled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        FilterChip(
            selected = rating.isDropped,
            onClick = { ratings.set(manga, rating.copy(isDropped = !rating.isDropped)) },
            label = { Text(stringResource(KMR.strings.rating_dropped)) },
            modifier = Modifier.padding(end = MaterialTheme.padding.small),
        )
    }
}
