/*
 * OGDR launcher icon selection.
 *
 * On Android 13+, set every launcher alias explicitly in one PackageManager
 * transaction. Do not infer enabled state from getActivityInfo(): component
 * lookup and component enabled state are separate things, and querying an
 * existing disabled alias can make it look like it is already enabled.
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
            // Always send the complete desired state. Looking up ActivityInfo
            // does not reliably tell us whether a disabled alias is enabled.
            // Applying all five states together also avoids an intermediate
            // state with no launcher entry or two active launcher entries.
            val updates = colors.map { color ->
                PackageManager.ComponentEnabledSetting(
                    component(color),
                    if (color == chosen) {
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    } else {
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    },
                    0
                )
            }

            // The complete alias state is committed atomically. Android may
            // restart this process after notifying launchers of the change.
            pm.setComponentEnabledSettings(updates)
        } else {
            // Compatibility path for Android 6–12. Enable the new alias first
            // and retain the process while the remaining aliases are disabled.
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
