package eu.kanade.presentation.privatelibrary

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

/**
 * Switches between the main and the private entries with a horizontal swipe. If [content] has pages of its own, like
 * the categories of the library, they go first: only a swipe past the first or last one switches.
 */
@Composable
fun PrivateLibrarySwipeBox(
    showPrivate: Boolean,
    onShowPrivateChange: (Boolean) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val threshold = with(LocalDensity.current) { SWIPE_THRESHOLD.toPx() }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val swipe = remember(threshold, isRtl) { PrivateTabSwipe(threshold, isRtl) }

    val onSwipeEnd by rememberUpdatedState(
        newValue = {
            val target = swipe.end()
            if (enabled && target != null && target != showPrivate) onShowPrivateChange(target)
        },
    )
    val pagesConnection = remember(swipe) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    swipe.drag(available.x, pagesMoved = consumed.x != 0f)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                onSwipeEnd()
                return Velocity.Zero
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(pagesConnection)
            // For everything that has no pages, such as the history or the lock screen
            .draggable(
                state = rememberDraggableState { swipe.drag(it) },
                orientation = Orientation.Horizontal,
                enabled = enabled,
                onDragStopped = { onSwipeEnd() },
            ),
    ) {
        // Each tab starts with its own scroll position and page
        key(showPrivate) {
            content()
        }
    }
}

/**
 * Follows one swipe at a time and tells which tab it leads to.
 */
internal class PrivateTabSwipe(
    private val threshold: Float,
    private val isRtl: Boolean = false,
) {
    private var distance = 0f
    private var hasMovedPages = false

    /**
     * @param delta How far the finger moved, negative to the left.
     * @param pagesMoved Whether the swipe is used to turn a page instead.
     */
    fun drag(delta: Float, pagesMoved: Boolean = false) {
        distance += delta
        hasMovedPages = hasMovedPages || pagesMoved
    }

    /**
     * Ends the swipe.
     *
     * @return True for the private tab, false for the main one, or null if it wasn't a swipe between them.
     */
    fun end(): Boolean? {
        val towardsEnd = if (isRtl) distance else -distance
        val isPageTurn = hasMovedPages
        distance = 0f
        hasMovedPages = false
        return when {
            isPageTurn -> null
            towardsEnd >= threshold -> true
            towardsEnd <= -threshold -> false
            else -> null
        }
    }
}

private val SWIPE_THRESHOLD = 64.dp
