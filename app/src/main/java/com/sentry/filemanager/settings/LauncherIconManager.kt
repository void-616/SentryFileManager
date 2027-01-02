/*
 * OGDR launcher icon selection.
 * Updates launcher aliases atomically on Android 13 and newer.
 */
package com.sentry.filemanager.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

object LauncherIconManager {
    private val colors = listOf("blue", "charcoal", "cyan", "purple", "red")

    fun apply(context: Context, selected: String) {
        val chosen = selected.takeIf { it in colors } ?: "blue"
        val pm = context.packageManager

        fun component(color: String) = ComponentName(
            context.packageName,
            "${context.packageName}.LauncherIcon${color.replaceFirstChar { it.uppercase() }}"
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android applies all alias state changes atomically through this API.
            // Keep the current app session alive and complete the state update before returning.
            val updates = colors.map { color ->
                PackageManager.ComponentEnabledSetting(
                    component(color),
                    if (color == chosen) {
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    } else {
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    },
                    PackageManager.DONT_KILL_APP or PackageManager.SYNCHRONOUS
                )
            }
            pm.setComponentEnabledSettings(updates)
        } else {
            // Compatibility path for Android 6–12.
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
}
