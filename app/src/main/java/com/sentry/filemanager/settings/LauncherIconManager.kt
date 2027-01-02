/*
 * OGDR launcher icon selection.
 *
 * Update inactive aliases first without killing the app, then enable the
 * selected alias last. The final state change sends the package-changed
 * notification after the other alias states have already been committed.
 */
package com.sentry.filemanager.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log

object LauncherIconManager {
    private const val TAG = "LauncherIconManager"
    private val colors = listOf("blue", "charcoal", "cyan", "purple", "red")

    fun apply(context: Context, selected: String) {
        val chosen = selected.takeIf { it in colors } ?: "blue"
        val pm = context.packageManager

        fun component(color: String) = ComponentName(
            context.packageName,
            "${context.packageName}.LauncherIcon${color.replaceFirstChar { it.uppercase() }}"
        )

        // Disable every non-selected alias first. DONT_KILL_APP lets this
        // finish before the final update notifies the launcher.
        colors.filter { it != chosen }.forEach { color ->
            pm.setComponentEnabledSetting(
                component(color),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        }

        // Enable the requested alias last. Using flags=0 makes PackageManager
        // send its package-changed notification immediately, after the other
        // aliases have their final disabled state.
        pm.setComponentEnabledSetting(
            component(chosen),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            0
        )

        // Verify the persisted component override rather than assuming that
        // a successful call means Android accepted the intended alias state.
        val enabledAliases = colors.filter { color ->
            pm.getComponentEnabledSetting(component(color)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
        if (enabledAliases != listOf(chosen)) {
            Log.e(
                TAG,
                "Launcher alias mismatch. Requested=$chosen, enabled=$enabledAliases"
            )
        } else {
            Log.i(TAG, "Launcher icon alias changed to $chosen")
        }
    }
}
