package eu.kanade.presentation.more.settings.topic

import androidx.compose.runtime.Composable
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.util.LocalBackPress

/** What the back arrow does. Null if there is nowhere to go, like next to the list of pages on a tablet. */
@Composable
internal fun getNavigateUp(): (() -> Unit)? {
    val navigator = LocalNavigator.currentOrThrow
    val handleBack = LocalBackPress.current
    if (handleBack != null) return handleBack
    if (!navigator.canPop) return null
    return { navigator.pop() }
}
