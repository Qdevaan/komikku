package eu.kanade.domain.source.model

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.extension.model.Extension
import tachiyomi.domain.source.model.Source
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// KMK -->
private const val ICON_SIZE = 144

/** Reads the file of the extension, so don't use this on the main thread. */
// KMK <--
val Source.icon: ImageBitmap?
    get() {
        return Injekt.get<ExtensionManager>().getAppIconForSource(id)
            // KMK -->
            ?.toBitmap(ICON_SIZE, ICON_SIZE)
            // KMK <--
            ?.asImageBitmap()
    }

// AM (BROWSE) -->
// Add an extra property to Source for it to get access to ExtensionManager
val Source.installedExtension: Extension.Installed?
    get() {
        // KMK -->
        return Injekt.get<ExtensionManager>().getInstalledExtension(id)
        // KMK <--
    }
// <-- AM (BROWSE)
