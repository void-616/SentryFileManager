/*
 * OGDR launcher icon selection.
 *
 * The modern path updates aliases as one PackageManager transaction, then lets
 * PackageManager send its immediate package-changed notification so launchers
 * refresh the icon after the full transaction has completed.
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
            // Only update components whose effective enabled state is different.
            // This avoids restarting the app when Settings is merely opened.
            val updates = colors.mapNotNull { color ->
                val name = component(color)
                val shouldBeEnabled = color == chosen
                val isEnabled = try {
                    pm.getActivityInfo(name, 0)
                    true
                } catch (_: PackageManager.NameNotFoundException) {
                    false
                }

                if (isEnabled == shouldBeEnabled) {
                    null
                } else {
                    PackageManager.ComponentEnabledSetting(
                        name,
                        if (shouldBeEnabled) {
                            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                        } else {
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                        },
                        0
                    )
                }
            }

            if (updates.isNotEmpty()) {
                // No DONT_KILL_APP: PackageManager sends the package-changed
                // notification immediately. All alias states are already
                // committed atomically before that notification can stop us.
                pm.setComponentEnabledSettings(updates)
            }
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
