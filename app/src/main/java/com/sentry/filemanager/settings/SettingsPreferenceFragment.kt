@file:Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
package com.sentry.filemanager.settings

import android.content.Intent
import android.os.Build
import android.os.Bundle
import com.sentry.filemanager.R
import com.sentry.filemanager.crash.CrashLogActivity
import com.sentry.filemanager.crash.CrashLogger
import com.sentry.filemanager.theme.custom.CustomThemeHelper
import com.sentry.filemanager.theme.custom.ThemeColor
import com.sentry.filemanager.theme.night.NightMode
import com.sentry.filemanager.theme.night.NightModeHelper
import com.sentry.filemanager.ui.PreferenceFragmentCompat
import com.sentry.filemanager.automation.AutomationEngine

class SettingsPreferenceFragment : PreferenceFragmentCompat() {

    private lateinit var localePreference: LocalePreference

    override fun onCreatePreferencesFix(savedInstanceState: Bundle?, rootKey: String?) {
        // One-time upgrade migration: earlier builds persisted Charcoal as the
        // default. Replace that old default with Blue so existing installs
        // receive the new default as well as fresh installs.
        val preferences = requireNotNull(preferenceManager.sharedPreferences) {
            "Launcher icon selection requires the default SharedPreferences store"
        }
        val iconColorKey = "ogdr_launcher_icon_color"
        val blueDefaultMigrationKey = "ogdr_launcher_icon_blue_default_migrated"
        if (!preferences.getBoolean(blueDefaultMigrationKey, false)) {
            val savedColor = preferences.getString(iconColorKey, null)
            val editor = preferences.edit().putBoolean(blueDefaultMigrationKey, true)
            if (savedColor == null || savedColor == "charcoal") {
                editor.putString(iconColorKey, "blue")
            }
            editor.commit()
        }

        addPreferencesFromResource(R.xml.settings)

        preferenceScreen.findPreference<androidx.preference.ListPreference>(iconColorKey)
            ?.setOnPreferenceChangeListener { _, newValue ->
                val selectedColor = newValue as? String
                    ?: return@setOnPreferenceChangeListener false

                // Save before changing aliases because PackageManager may stop
                // this process after its atomic package-change notification.
                val currentPreferences = requireNotNull(preferenceManager.sharedPreferences)
                if (!currentPreferences.edit()
                        .putString(iconColorKey, selectedColor)
                        .commit()) {
                    return@setOnPreferenceChangeListener false
                }

                LauncherIconManager.apply(requireContext(), selectedColor)
                true
            }
        LauncherIconManager.apply(
            requireContext(),
            preferenceScreen.findPreference<androidx.preference.ListPreference>("ogdr_launcher_icon_color")?.value ?: "blue"
        )

        localePreference = preferenceScreen.findPreference(getString(R.string.pref_key_locale))!!
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            localePreference.setApplicationLocalesPre33 = { locales ->
                val activity = requireActivity() as SettingsActivity
                activity.setApplicationLocalesPre33(locales)
            }
        }

        // ── SentryFM preference handlers ─────────────────────────────────────

        preferenceScreen.findPreference<androidx.preference.Preference>("sentry_cache_cleaner")
            ?.setOnPreferenceClickListener {
                startActivity(android.content.Intent(requireContext(), com.sentry.filemanager.cleaner.CacheCleanerActivity::class.java))
                true
            }

        preferenceScreen.findPreference<androidx.preference.Preference>("sentry_crash_logs")
            ?.setOnPreferenceClickListener {
                startActivity(Intent(requireContext(), CrashLogActivity::class.java))
                true
            }

        preferenceScreen.findPreference<androidx.preference.ListPreference>("sentry_crash_log_retention")
            ?.setOnPreferenceChangeListener { _, newValue ->
                val days = (newValue as? String)?.toIntOrNull() ?: 7
                CrashLogger.retentionDays = days
                true
            }

        preferenceScreen.findPreference<androidx.preference.SwitchPreferenceCompat>("sentry_automation_tasker_bridge")
            ?.setOnPreferenceChangeListener { _, newValue ->
                AutomationEngine.setTaskerBridgeEnabled(requireContext(), newValue as Boolean)
                true
            }

        preferenceScreen.findPreference<androidx.preference.Preference>("sentry_automation_rules")
            ?.setOnPreferenceClickListener {
                startActivity(Intent(requireContext(), com.sentry.filemanager.automation.AutomationRulesActivity::class.java))
                true
            }



        // Conflict resolution — enable sub-prefs only when AUTO mode is selected
        val conflictModePref = preferenceScreen.findPreference<rikka.preference.SimpleMenuPreference>(
            getString(R.string.pref_key_conflict_resolution_mode)
        )
        val conflictFolderPref = preferenceScreen.findPreference<androidx.preference.Preference>(
            getString(R.string.pref_key_conflict_auto_folder_action)
        )
        val conflictFilePref = preferenceScreen.findPreference<androidx.preference.Preference>(
            getString(R.string.pref_key_conflict_auto_file_action)
        )
        fun updateConflictSubPrefs(value: String?) {
            val isAuto = value == "2"
            conflictFolderPref?.isEnabled = isAuto
            conflictFilePref?.isEnabled = isAuto
        }
        updateConflictSubPrefs(conflictModePref?.value)
        conflictModePref?.setOnPreferenceChangeListener { _, newValue ->
            updateConflictSubPrefs(newValue as? String)
            true
        }
    }

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        Settings.THEME_COLOR.observe(viewLifecycleOwner, this::onThemeColorChanged)
        Settings.MATERIAL_DESIGN_3.observe(viewLifecycleOwner, this::onMaterialDesign3Changed)
        Settings.NIGHT_MODE.observe(viewLifecycleOwner, this::onNightModeChanged)
        Settings.BLACK_NIGHT_MODE.observe(viewLifecycleOwner, this::onBlackNightModeChanged)
    }

    private fun onThemeColorChanged(themeColor: ThemeColor) { CustomThemeHelper.sync() }
    private fun onMaterialDesign3Changed(isMaterialDesign3: Boolean) { CustomThemeHelper.sync() }
    private fun onNightModeChanged(nightMode: NightMode) { NightModeHelper.sync() }
    private fun onBlackNightModeChanged(blackNightMode: Boolean) { CustomThemeHelper.sync() }

    override fun onResume() {
        super.onResume()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            localePreference.notifyChanged()
        }
    }
}
