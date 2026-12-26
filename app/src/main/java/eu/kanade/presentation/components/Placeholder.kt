package eu.kanade.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import tachiyomi.presentation.core.components.material.padding

/** A plain shape in the place of something that is still loading. */
@Composable
fun Placeholder(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

/**
 * Lets a group of placeholders pulse softly. They fade in, so nothing flashes when loading takes only a moment.
 *
 * Used once around the whole group: an animation for each shape would be a lot of work for nothing.
 */
@Composable
fun Modifier.placeholderPulse(): Modifier {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, tween(durationMillis = 300, delayMillis = 100))
        alpha.animateTo(0.5f, infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse))
    }
    // Read while drawing only, so nothing is laid out again on each frame
    return graphicsLayer { this.alpha = alpha.value }
}

/** In the place of a grid of covers. */
@Composable
fun CoverGridPlaceholder(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    columns: GridCells = GridCells.Adaptive(minSize = 128.dp),
) {
    LazyVerticalGrid(
        columns = columns,
        modifier = modifier
            .fillMaxSize()
            .placeholderPulse(),
        contentPadding = contentPadding,
        userScrollEnabled = false,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        items(count = GRID_PLACEHOLDERS) {
            Column(
                modifier = Modifier.padding(MaterialTheme.padding.extraSmall),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                Placeholder(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f),
                )
                Placeholder(
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(12.dp),
                )
            }
        }
    }
}

/** In the place of a row of covers. */
@Composable
fun CoverRowPlaceholder(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .placeholderPulse()
            .padding(MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        repeat(4) {
            Placeholder(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(2f / 3f),
            )
        }
    }
}

/** In the place of a list with a small picture and two lines in each row. */
@Composable
fun ListPlaceholder(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .placeholderPulse(),
    ) {
        repeat(LIST_PLACEHOLDERS) { ListRowPlaceholder() }
    }
}

/** In the place of a title page. */
@Composable
fun TitlePagePlaceholder(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .placeholderPulse()
            .padding(top = 64.dp),
    ) {
        Row(
            modifier = Modifier.padding(MaterialTheme.padding.medium),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Placeholder(modifier = Modifier.size(width = 100.dp, height = 150.dp))
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
                Placeholder(modifier = Modifier.size(width = 200.dp, height = 24.dp))
                Placeholder(modifier = Modifier.size(width = 120.dp, height = 14.dp))
                Placeholder(modifier = Modifier.size(width = 150.dp, height = 14.dp))
            }
        }
        Placeholder(
            modifier = Modifier
                .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small)
                .fillMaxWidth()
                .height(48.dp),
            shape = MaterialTheme.shapes.extraLarge,
        )
        repeat(LIST_PLACEHOLDERS) { ListRowPlaceholder(hasPicture = false) }
    }
}

@Composable
private fun ListRowPlaceholder(hasPicture: Boolean = true) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasPicture) Placeholder(modifier = Modifier.size(48.dp))
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small)) {
            Placeholder(modifier = Modifier.fillMaxWidth(0.7f).height(14.dp))
            Placeholder(modifier = Modifier.width(100.dp).height(10.dp))
        }
    }
}

private const val GRID_PLACEHOLDERS = 24
private const val LIST_PLACEHOLDERS = 12
