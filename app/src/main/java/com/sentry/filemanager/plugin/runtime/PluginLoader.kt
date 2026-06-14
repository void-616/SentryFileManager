package com.sentry.filemanager.plugin.runtime

import android.content.Context
import dalvik.system.DexClassLoader
import com.sentry.filemanager.plugin.api.*
import com.sentry.filemanager.plugin.api.bridge.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object PluginLoader {

    data class LoadedPlugin(
        val manifest: PluginManifest,
        val instance: SentryPlugin,
        val classLoader: DexClassLoader
    )

    fun load(context: Context, sfpFile: File): LoadedPlugin {
        val extractDir = PluginStorageManager.extractPlugin(context, sfpFile)
        val manifest = parseManifest(File(extractDir, "plugin.json"))
        val dexFile = File(extractDir, "classes.dex")
        require(dexFile.exists()) { "Missing classes.dex in ${sfpFile.name}" }

        val optimizedDir = File(context.codeCacheDir, "plugin_dex/${manifest.id}").also { it.mkdirs() }
        val classLoader = DexClassLoader(
            dexFile.absolutePath,
            optimizedDir.absolutePath,
            null,
            if (manifest.isolation == PluginManifest.IsolationLevel.SANDBOXED)
                context.classLoader   // sandboxed: parent is app loader
            else
                ClassLoader.getSystemClassLoader()
        )

        val clazz = classLoader.loadClass(manifest.entryPoint)
        val instance = clazz.getDeclaredConstructor().newInstance() as SentryPlugin

        val gate = PluginCapabilityGate(manifest)
        val pluginContext = PluginContext(
            appContext = context.applicationContext,
            manifest = manifest,
            files = GatedFileBridge(gate, DefaultFileBridge(context)),
            viewer = GatedViewerBridge(gate, DefaultViewerBridge(context)),
            menu = GatedMenuBridge(gate, DefaultMenuBridge())
        )
        instance.context = pluginContext
        instance.onAttach()

        return LoadedPlugin(manifest, instance, classLoader)
    }

    private fun parseManifest(file: File): PluginManifest {
        val json = JSONObject(file.readText())
        val caps = json.optJSONArray("capabilities") ?: JSONArray()
        return PluginManifest(
            id = json.getString("id"),
            name = json.getString("name"),
            version = json.getString("version"),
            entryPoint = json.getString("entryPoint"),
            isolation = PluginManifest.IsolationLevel.valueOf(
                json.optString("isolation", "SANDBOXED").uppercase()
            ),
            capabilities = (0 until caps.length())
                .map { PluginCapability.valueOf(caps.getString(it).uppercase()) }
                .toSet()
        )
    }
}
