package eu.kanade.tachiyomi.ui.main

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.R
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/** The button in the quick settings of the phone that turns incognito mode on and off. */
class IncognitoTileService : TileService() {

    private val incognitoMode by lazy { Injekt.get<BasePreferences>().incognitoMode }

    override fun onStartListening() = showState(incognitoMode.get())

    override fun onClick() {
        val isOn = !incognitoMode.get()
        incognitoMode.set(isOn)
        showState(isOn)
    }

    private fun showState(isOn: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (isOn) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    companion object {
        /** Asks the user to add the button. Before Android 13 they can only do it in the quick settings themselves. */
        @RequiresApi(Build.VERSION_CODES.TIRAMISU)
        fun requestAdd(context: Context) {
            context.getSystemService<StatusBarManager>()?.requestAddTileService(
                ComponentName(context, IncognitoTileService::class.java),
                context.stringResource(MR.strings.pref_incognito_mode),
                Icon.createWithResource(context, R.drawable.ic_glasses_with_hat_24dp),
                ContextCompat.getMainExecutor(context),
            ) {}
        }
    }
}
