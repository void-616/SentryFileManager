package com.sentry.filemanager.plugin.runtime

import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri

object ApkPluginDiscovery {

    private const val AUTHORITY_SUFFIX = ".sentry_plugin"
    private const val META_ID = "sentry_plugin_id"
    private const val META_NAME = "sentry_plugin_name"
    private const val META_VERSION = "sentry_plugin_version"
    private const val META_ENTRY = "sentry_plugin_entry"
    private const val META_CAPS = "sentry_plugin_capabilities"
    private const val META_ISOLATION = "sentry_plugin_isolation"

    fun discover(context: Context) {
        val pm = context.packageManager
        val providers = pm.queryContentProviders(null, 0, PackageManager.GET_META_DATA)
        for (info in providers) {
            val authority = info.authority ?: continue
            if (!authority.endsWith(AUTHORITY_SUFFIX)) continue
            val meta = info.metaData ?: continue
            runCatching {
                val id = meta.getString(META_ID) ?: return@runCatching
                val name = meta.getString(META_NAME) ?: id
                val version = meta.getString(META_VERSION) ?: "1.0"
                val entry = meta.getString(META_ENTRY) ?: return@runCatching
                val capsRaw = meta.getString(META_CAPS) ?: ""
                val isolation = meta.getString(META_ISOLATION) ?: "SANDBOXED"

                val caps = capsRaw.split(",")
                    .mapNotNull { runCatching {
                        com.sentry.filemanager.plugin.api.PluginCapability.valueOf(it.trim().uppercase())
                    }.getOrNull() }
                    .toSet()

                val manifest = com.sentry.filemanager.plugin.api.PluginManifest(
                    id = id, name = name, version = version, entryPoint = entry,
                    isolation = com.sentry.filemanager.plugin.api.PluginManifest.IsolationLevel
                        .valueOf(isolation.uppercase()),
                    capabilities = caps
                )

                // Load the plugin's APK dex directly
                val appInfo = pm.getApplicationInfo(info.packageName, 0)
                val apkPath = appInfo.sourceDir
                val optDir = java.io.File(context.codeCacheDir, "plugin_dex/$id").also { it.mkdirs() }
                val classLoader = dalvik.system.DexClassLoader(
                    apkPath, optDir.absolutePath, null, context.classLoader
                )
                val clazz = classLoader.loadClass(entry)
                val instance = clazz.getDeclaredConstructor().newInstance()
                    as com.sentry.filemanager.plugin.api.SentryPlugin

                val gate = PluginCapabilityGate(manifest)
                val pluginContext = com.sentry.filemanager.plugin.api.PluginContext(
                    appContext = context.applicationContext,
                    manifest = manifest,
                    files = GatedFileBridge(gate, DefaultFileBridge(context)),
                    viewer = GatedViewerBridge(gate, DefaultViewerBridge(context)),
                    menu = GatedMenuBridge(gate, DefaultMenuBridge())
                )
                instance.context = pluginContext
                instance.onAttach()

                PluginRegistry.registerExternal(manifest.id,
                    PluginLoader.LoadedPlugin(manifest, instance,
                        classLoader as dalvik.system.DexClassLoader))

            }.onFailure {
                android.util.Log.e("ApkPluginDiscovery", "Failed to load APK plugin from ${info.packageName}: ${it.message}")
            }
        }
    }
}
