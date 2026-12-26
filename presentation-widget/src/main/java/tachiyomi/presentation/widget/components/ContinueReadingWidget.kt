package tachiyomi.presentation.widget.components

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.CircularProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import tachiyomi.core.common.Constants
import tachiyomi.domain.history.interactor.GetContinueReading
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource

/** @param items With their covers, or null while they're loading. */
@Composable
fun ContinueReadingWidget(
    items: List<Pair<GetContinueReading.Item, Bitmap?>>?,
    contentColor: ColorProvider,
    modifier: GlanceModifier = GlanceModifier,
) {
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        when {
            items == null -> CircularProgressIndicator(color = contentColor)
            items.isEmpty() -> Text(
                text = stringResource(KMR.strings.widget_continue_empty),
                style = TextStyle(color = contentColor),
            )
            else -> LazyColumn {
                items(items, itemId = { (item, _) -> item.mangaId }) { (item, cover) ->
                    ContinueRow(item, cover, contentColor)
                }
            }
        }
    }
}

@Composable
private fun ContinueRow(
    item: GetContinueReading.Item,
    cover: Bitmap?,
    contentColor: ColorProvider,
) {
    val intent = Intent(LocalContext.current, Class.forName(Constants.READER_ACTIVITY)).apply {
        putExtra("manga", item.mangaId)
        putExtra("chapter", item.chapter.id)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        // Android takes intents that only have other extras for the same one
        addCategory("${item.chapter.id}")
    }
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clickable(actionStartActivity(intent)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UpdatesMangaCover(cover = cover)
        Column(modifier = GlanceModifier.padding(start = 12.dp)) {
            Text(
                text = item.title,
                maxLines = 2,
                style = TextStyle(color = contentColor, fontSize = 15.sp, fontWeight = FontWeight.Medium),
            )
            Text(
                text = item.chapter.name,
                maxLines = 1,
                style = TextStyle(color = contentColor, fontSize = 13.sp),
            )
        }
    }
}
