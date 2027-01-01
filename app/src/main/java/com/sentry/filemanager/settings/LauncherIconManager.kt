/*
 * OGDR launcher icon selection.
 * Keeps the application ID and target activity unchanged.
 */
package com.sentry.filemanager.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

object LauncherIconManager {
    private val colors = listOf("charcoal", "blue", "cyan", "purple", "red")

    fun apply(context: Context, selected: String) {
        val chosen = selected.takeIf { it in colors } ?: "charcoal"
        val pm = context.packageManager
        colors.forEach { color ->
            val component = ComponentName(context, "com.sentry.filemanager.LauncherIcon${color.replaceFirstChar { it.uppercase() }}")
            pm.setComponentEnabledSetting(
                component,
                if (color == chosen) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
