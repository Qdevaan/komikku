package tachiyomi.presentation.widget

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.graphics.drawable.toBitmap
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.fillMaxSize
import androidx.glance.unit.ColorProvider
import coil3.asDrawable
import coil3.executeBlocking
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.util.system.dpToPx
import kotlinx.coroutines.flow.map
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.history.interactor.GetContinueReading
import tachiyomi.domain.manga.model.MangaCover
import tachiyomi.presentation.widget.components.ContinueReadingWidget
import tachiyomi.presentation.widget.components.CoverHeight
import tachiyomi.presentation.widget.components.CoverWidth
import tachiyomi.presentation.widget.components.LockedWidget
import tachiyomi.presentation.widget.util.appWidgetBackgroundRadius
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** What the user was reading. A tap opens the chapter right away. */
class ContinueReadingGlanceWidget(
    private val context: Context = Injekt.get<Application>(),
    private val getContinueReading: GetContinueReading = Injekt.get(),
    private val preferences: SecurityPreferences = Injekt.get(),
) : GlanceAppWidget() {

    override val sizeMode = SizeMode.Exact

    @SuppressLint("RestrictedApi")
    private val foreground = ColorProvider(R.color.appwidget_on_secondary_container)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val isLocked = preferences.useAuthenticator.get()
        val modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.appwidget_background))
            .appWidgetBackground()
            .appWidgetBackgroundRadius()

        provideContent {
            if (isLocked) {
                LockedWidget(foreground = foreground, modifier = modifier)
                return@provideContent
            }
            val flow = remember {
                getContinueReading.subscribe(MAX_ITEMS).map { items -> items.map { it to loadCover(it.coverData) } }
            }
            val items by flow.collectAsState(initial = null)
            ContinueReadingWidget(items = items, contentColor = foreground, modifier = modifier)
        }
    }

    private suspend fun loadCover(cover: MangaCover): Bitmap? = withIOContext {
        val request = ImageRequest.Builder(context)
            .data(cover)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .precision(Precision.EXACT)
            .size(CoverWidth.value.toInt().dpToPx, CoverHeight.value.toInt().dpToPx)
            .scale(Scale.FILL)
            .build()
        context.imageLoader.executeBlocking(request)
            .image
            ?.asDrawable(context.resources)
            ?.toBitmap()
    }

    companion object {
        // All the covers together have to fit in one message to the home screen
        const val MAX_ITEMS = 6
    }
}
