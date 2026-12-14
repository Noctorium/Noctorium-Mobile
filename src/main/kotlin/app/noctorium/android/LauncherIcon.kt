package app.noctorium.android

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import app.noctorium.settings.AppIconStyle

/**
 * Which icon the home screen shows: one launcher entry per picture (activity-aliases in the manifests), exactly one
 * of them switched on. The TV's entries are separate, since its home screen opens TvActivity, and only exist in that
 * build; the ones a build lacks are skipped.
 *
 * Switching takes the launcher a moment, and a launcher may drop an icon pinned to the home screen with the old
 * entry: Android has no way to change an app's icon in place.
 */
internal object LauncherIcon {
    private val ENTRIES = mapOf(
        AppIconStyle.NEW to listOf("IconNew", "TvIconNew"),
        AppIconStyle.CLASSIC to listOf("IconClassic", "TvIconClassic"),
    )

    fun apply(context: Context, style: AppIconStyle) {
        val pm = context.packageManager
        for ((entryStyle, names) in ENTRIES) for (name in names) {
            val component = ComponentName(context.packageName, "app.noctorium.android.$name")
            val info = runCatching { pm.getActivityInfo(component, PackageManager.MATCH_DISABLED_COMPONENTS) }.getOrNull() ?: continue
            val on = when (pm.getComponentEnabledSetting(component)) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> info.enabled
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                else -> false
            }
            // Only a real change is written: every write makes the launcher reload Noctorium's entries.
            if (on == (entryStyle == style)) continue
            val state = if (entryStyle == style) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            pm.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
        }
    }
}
