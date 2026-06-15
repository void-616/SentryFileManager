package com.sentry.filemanager.settings

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.sentry.filemanager.R
import com.sentry.filemanager.plugin.runtime.PluginRegistry
import com.sentry.filemanager.plugin.runtime.PluginStorageManager

class PluginSettingsFragment : Fragment() {

    private val folderPicker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: return@registerForActivityResult
            // Persist permission
            requireContext().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            val path = uriToPath(uri) ?: uri.path ?: return@registerForActivityResult
            PluginStorageManager.setPluginFolder(requireContext(), path)
            refreshUI()
            // Reload plugins from new folder
            PluginRegistry.unloadAll()
            PluginRegistry.loadAll(requireContext())
            refreshPluginList()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_plugin_settings, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        refreshUI()
        refreshPluginList()

        view.findViewById<View>(R.id.btn_pick_plugin_folder).setOnClickListener {
            folderPicker.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE))
        }

        view.findViewById<View>(R.id.btn_reload_plugins).setOnClickListener {
            PluginRegistry.unloadAll()
            PluginRegistry.loadAll(requireContext())
            // Re-discover APK plugins
            com.sentry.filemanager.plugin.runtime.ApkPluginDiscovery.discover(requireContext())
            refreshPluginList()
            Toast.makeText(context, "Plugins reloaded", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshUI() {
        val view = view ?: return
        val folder = PluginStorageManager.getPluginFolder(requireContext())
        view.findViewById<TextView>(R.id.tv_plugin_folder_path).text =
            folder?.absolutePath ?: "No folder selected"
    }

    private fun refreshPluginList() {
        val view = view ?: return
        val ll = view.findViewById<LinearLayout>(R.id.ll_plugin_list)
        ll.removeAllViews()
        val plugins = PluginRegistry.getAll()

        view.findViewById<TextView>(R.id.tv_no_plugins).isVisible = plugins.isEmpty()
        ll.isVisible = plugins.isNotEmpty()

        for (loaded in plugins) {
            val row = LayoutInflater.from(context)
                .inflate(R.layout.item_plugin_row, ll, false)
            row.findViewById<TextView>(R.id.tv_plugin_name).text = loaded.manifest.name
            row.findViewById<TextView>(R.id.tv_plugin_version).text = "v${loaded.manifest.version}"
            row.findViewById<TextView>(R.id.tv_plugin_id).text = loaded.manifest.id
            row.findViewById<TextView>(R.id.tv_plugin_caps).text =
                loaded.manifest.capabilities.joinToString(" · ") {
                    it.name.lowercase().replace('_', ' ')
                }
            row.findViewById<View>(R.id.btn_unload_plugin).setOnClickListener {
                PluginRegistry.unload(loaded.manifest.id)
                refreshPluginList()
            }
            ll.addView(row)
        }
    }

    private fun uriToPath(uri: android.net.Uri): String? {
        val path = uri.path ?: return null
        val parts = path.split(":")
        return if (parts.size >= 2) "/storage/emulated/0/${parts.last()}" else null
    }
}
