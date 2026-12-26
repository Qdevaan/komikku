package eu.kanade.presentation.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val OuterCorner = 24.dp
private val InnerCorner = 6.dp

/**
 * An item of a list whose neighbors belong together, so they look like one card.
 *
 * @param isShown Whether [content] takes any space. The gap to the next item isn't needed otherwise.
 */
@Composable
fun GroupedItem(
    isFirst: Boolean,
    isLast: Boolean,
    modifier: Modifier = Modifier,
    isShown: Boolean = true,
    content: @Composable () -> Unit,
) {
    val top = if (isFirst) OuterCorner else InnerCorner
    val bottom = if (isLast) OuterCorner else InnerCorner
    Surface(
        modifier = modifier.padding(horizontal = 16.dp, vertical = if (isShown) 1.dp else 0.dp),
        shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
        color = MaterialTheme.colorScheme.surfaceContainer,
        content = content,
    )
}
