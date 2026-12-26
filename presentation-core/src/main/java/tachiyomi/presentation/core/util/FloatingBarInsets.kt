package tachiyomi.presentation.core.util

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.compositionLocalOf

/** The space that a bar floating over the bottom of the content needs, including the one of the system. */
val LocalFloatingBarInsets = compositionLocalOf { WindowInsets(0) }
