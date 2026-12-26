package eu.kanade.presentation.privatelibrary

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Switches the library or history between the main and the private entries.
 */
@Composable
fun PrivateLibraryTabs(
    showPrivate: Boolean,
    onShowPrivateChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.padding.medium, vertical = MaterialTheme.padding.extraSmall)
            .height(44.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
            .padding(4.dp)
            .selectableGroup(),
    ) {
        Segment(
            text = stringResource(KMR.strings.label_main_library),
            isSelected = !showPrivate,
            onClick = { onShowPrivateChange(false) },
            modifier = Modifier.weight(1f),
        )
        Segment(
            text = stringResource(KMR.strings.label_private_library),
            isSelected = showPrivate,
            onClick = { onShowPrivateChange(true) },
            modifier = Modifier.weight(1f),
            icon = Icons.Outlined.Lock,
        )
    }
}

@Composable
private fun Segment(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val background by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.primary.copy(alpha = if (isSelected) 1f else 0f),
        label = "segment",
    )
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(CircleShape)
            .background(background)
            .selectable(selected = isSelected, role = Role.Tab, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = contentColor,
            )
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = contentColor)
    }
}
