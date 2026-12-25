package eu.kanade.presentation.privatelibrary

import android.app.Activity
import android.app.ActivityManager.TaskDescription
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.DrawableRes
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.R
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR

/**
 * The icon and name on the home screen. Each one is an activity-alias in the manifest, and only one of them is enabled.
 *
 * @property aliasName the name of the activity-alias. Don't change it, or the app disappears from the home screen of
 * people who use it.
 */
enum class AppDisguise(val aliasName: String, val title: StringResource, @DrawableRes val icon: Int) {
    NONE("eu.kanade.tachiyomi.launcher.Default", MR.strings.app_name, R.mipmap.ic_launcher),
    CALCULATOR(
        "eu.kanade.tachiyomi.launcher.Calculator",
        KMR.strings.disguise_calculator,
        R.mipmap.ic_disguise_calculator,
    ),
    NOTES("eu.kanade.tachiyomi.launcher.Notes", KMR.strings.disguise_notes, R.mipmap.ic_disguise_notes),
    WEATHER("eu.kanade.tachiyomi.launcher.Weather", KMR.strings.disguise_weather, R.mipmap.ic_disguise_weather),
    ;

    /** Android may close the app when this changes. */
    fun apply(context: Context) {
        // The new one first, so there always is an icon
        context.setAliasEnabled(this, true)
        entries.filter { it != this }.forEach { context.setAliasEnabled(it, false) }
    }

    /** Changes the name and icon in the list of recent apps. */
    fun applyToRecents(activity: Activity) {
        val label = activity.stringResource(title)
        activity.setTaskDescription(
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    TaskDescription.Builder().setLabel(label).setIcon(icon).build()
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                    @Suppress("DEPRECATION")
                    TaskDescription(label, icon)
                }
                else -> {
                    @Suppress("DEPRECATION")
                    TaskDescription(label)
                }
            },
        )
    }

    companion object {
        fun get(context: Context): AppDisguise {
            return entries.find {
                context.packageManager.getComponentEnabledSetting(it.getComponentName(context)) ==
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } ?: NONE
        }

        private fun AppDisguise.getComponentName(context: Context) = ComponentName(context.packageName, aliasName)

        private fun Context.setAliasEnabled(disguise: AppDisguise, isEnabled: Boolean) {
            packageManager.setComponentEnabledSetting(
                disguise.getComponentName(this),
                if (isEnabled) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                },
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
