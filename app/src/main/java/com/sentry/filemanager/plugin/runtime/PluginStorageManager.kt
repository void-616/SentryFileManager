package com.sentry.filemanager.plugin.runtime

import android.content.Context
import java.io.File
import java.util.zip.ZipFile

object PluginStorageManager {

    private const val PREF_KEY = "plugin_folder_path"

    fun getPluginFolder(context: Context): File? {
        val prefs = context.getSharedPreferences("sentry_plugin_prefs", Context.MODE_PRIVATE)
        val path = prefs.getString(PREF_KEY, null) ?: return null
        return File(path).takeIf { it.exists() && it.isDirectory }
    }

    fun setPluginFolder(context: Context, path: String) {
        context.getSharedPreferences("sentry_plugin_prefs", Context.MODE_PRIVATE)
            .edit().putString(PREF_KEY, path).apply()
    }

    /** Returns all .sfp files in the user-chosen folder. */
    fun scanForPlugins(context: Context): List<File> {
        val folder = getPluginFolder(context) ?: return emptyList()
        return folder.listFiles { f -> f.extension == "sfp" }?.toList() ?: emptyList()
    }

    /** Extracts a .sfp to app's private plugin cache dir. Returns extraction dir. */
    fun extractPlugin(context: Context, sfpFile: File): File {
        val outDir = File(context.filesDir, "plugin_cache/${sfpFile.nameWithoutExtension}")
        if (outDir.exists()) outDir.deleteRecursively()
        outDir.mkdirs()
        ZipFile(sfpFile).use { zip ->
            zip.entries().asSequence().forEach { entry ->
                val target = File(outDir, entry.name)
                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
        }
        return outDir
    }
}
