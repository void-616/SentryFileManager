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

        fun component(color: String) = ComponentName(
            context,
            "com.sentry.filemanager.LauncherIcon${color.replaceFirstChar { it.uppercase() }}"
        )

        // Enable the new launcher entry FIRST. Disabling the alias that launched
        // this process can terminate it, so doing that first can interrupt the
        // loop before the newly selected alias is enabled.
        pm.setComponentEnabledSetting(
            component(chosen),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )

        colors.filter { it != chosen }.forEach { color ->
            pm.setComponentEnabledSetting(
                component(color),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}
