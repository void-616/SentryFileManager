/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * Copyright (c) 2026 Sentry Project
 * All Rights Reserved.
 */

@file:Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
package com.sentry.filemanager.about

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.sentry.filemanager.BuildConfig
import com.sentry.filemanager.R
import com.sentry.filemanager.databinding.AboutFragmentBinding
import com.sentry.filemanager.ui.LicensesDialogFragment
import com.sentry.filemanager.util.createViewIntent
import com.sentry.filemanager.util.startActivitySafe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

class AboutFragment : Fragment() {
    private lateinit var binding: AboutFragmentBinding

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View =
        AboutFragmentBinding.inflate(inflater, container, false)
            .also { binding = it }
            .root

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)

        val activity = requireActivity() as AppCompatActivity
        activity.setSupportActionBar(binding.toolbar)
        activity.supportActionBar!!.setDisplayHomeAsUpEnabled(true)

        binding.versionSummary.text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"

        binding.gitHubLayout.setOnClickListener {
            startActivitySafe(GITHUB_URI.createViewIntent())
        }
        binding.releaseNotesLayout.setOnClickListener {
            startActivitySafe(RELEASE_NOTES_URI.createViewIntent())
        }
        binding.checkUpdatesLayout.setOnClickListener {
            checkForUpdates()
        }
        binding.changelogLayout.setOnClickListener {
            startActivitySafe(CHANGELOG_URI.createViewIntent())
        }
        binding.telegramLayout.setOnClickListener {
            startActivitySafe(TELEGRAM_URI.createViewIntent())
        }
        binding.licensesLayout.setOnClickListener {
            LicensesDialogFragment.show(this)
        }
        binding.aboutSentryLayout.setOnClickListener {
            startActivity(SentryAboutActivity.createIntent(requireContext()))
        }
    }

    private fun checkForUpdates() {
        Toast.makeText(requireContext(), "Checking for updates…", Toast.LENGTH_SHORT).show()

        lifecycleScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val json = URL(GITHUB_API_RELEASES).readText()
                    val release = JSONObject(json)
                    val latestTag = release.getString("tag_name").trimStart('v')
                    val body = release.optString("body", "No release notes available.")
                    val assets = release.optJSONArray("assets")
                    var apkUrl: String? = null
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.getJSONObject(i)
                            val name = asset.getString("name")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.getString("browser_download_url")
                                break
                            }
                        }
                    }
                    Triple(latestTag, body, apkUrl)
                }

                val (latestVersion, releaseNotes, apkUrl) = result
                val currentVersion = BuildConfig.VERSION_NAME

                if (latestVersion == currentVersion) {
                    Toast.makeText(
                        requireContext(),
                        "You're on the latest version (v$currentVersion)",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }

                showUpdateDialog(latestVersion, currentVersion, releaseNotes, apkUrl)

            } catch (e: Exception) {
                Toast.makeText(
                    requireContext(),
                    "Could not check for updates. Check your connection.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun showUpdateDialog(
        latestVersion: String,
        currentVersion: String,
        releaseNotes: String,
        apkUrl: String?
    ) {
        val ctx = requireContext()

        // Build dialog content view
        val container = LayoutInflater.from(ctx)
            .inflate(R.layout.dialog_update, null, false)

        container.findViewById<TextView>(R.id.tv_update_version).text =
            "v$latestVersion is available  ·  you have v$currentVersion"

        container.findViewById<TextView>(R.id.tv_release_notes).text =
            releaseNotes.trim()

        val dialog = AlertDialog.Builder(ctx)
            .setView(container)
            .setPositiveButton(if (apkUrl != null) "Update now" else "View release") { _, _ ->
                if (apkUrl != null) {
                    downloadApk(apkUrl, latestVersion)
                } else {
                    startActivitySafe(RELEASE_NOTES_URI.createViewIntent())
                }
            }
            .setNegativeButton("Later", null)
            .create()

        dialog.show()
    }

    private fun downloadApk(apkUrl: String, version: String) {
        try {
            val dm = requireContext().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val fileName = "SentryFileManager-v$version.apk"
            val request = DownloadManager.Request(Uri.parse(apkUrl)).apply {
                setTitle("SentryFM v$version")
                setDescription("Downloading update…")
                setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                setMimeType("application/vnd.android.package-archive")
            }
            dm.enqueue(request)
            Toast.makeText(
                requireContext(),
                "Downloading update to Downloads/$fileName",
                Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            // Fallback to browser if download manager fails
            startActivitySafe(RELEASE_NOTES_URI.createViewIntent())
        }
    }

    companion object {
        private val GITHUB_URI = Uri.parse("https://github.com/void-616/SentryFileManager")
        private val RELEASE_NOTES_URI = Uri.parse("https://github.com/void-616/SentryFileManager/releases")
        private val CHANGELOG_URI = Uri.parse("https://github.com/void-616/SentryFileManager/commits/master")
        private val TELEGRAM_URI = Uri.parse("https://t.me/SentryFileManager")
        private const val GITHUB_API_RELEASES =
            "https://api.github.com/repos/void-616/SentryFileManager/releases/latest"
    }
}
