package eu.kanade.tachiyomi.ui.reader.setting

import android.view.KeyEvent
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR

/**
 * What a press on the button of a pen does in the reader.
 *
 * @property keyCode the key that does the same in every viewer.
 */
enum class PenButtonAction(val titleRes: StringResource, val keyCode: Int?) {
    NONE(MR.strings.off, null),
    NEXT(KMR.strings.pref_pen_button_next, KeyEvent.KEYCODE_PAGE_DOWN),
    PREVIOUS(KMR.strings.pref_pen_button_previous, KeyEvent.KEYCODE_PAGE_UP),
}
