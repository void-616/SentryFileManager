package com.sentry.filemanager.plugin.runtime

import android.content.Context
import android.content.pm.PackageManager
import com.sentry.filemanager.plugin.api.PluginCapability
import com.sentry.filemanager.plugin.api.PluginManifest
import com.sentry.filemanager.plugin.api.SentryPlugin
import com.sentry.filemanager.plugin.api.PluginContext
import dalvik.system.DexClassLoader
import java.io.File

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
                    .mapNotNull { runCatching { PluginCapability.valueOf(it.trim().uppercase()) }.getOrNull() }
                    .toSet()

                val manifest = PluginManifest(
                    id = id, name = name, version = version, entryPoint = entry,
                    isolation = PluginManifest.IsolationLevel.valueOf(isolation.uppercase()),
                    capabilities = caps
                )

                val appInfo = pm.getApplicationInfo(info.packageName, 0)

                // Include split APKs in dex path
                val dexPaths = mutableListOf(appInfo.sourceDir)
                appInfo.splitSourceDirs?.let { dexPaths.addAll(it) }
                val dexPathString = dexPaths.joinToString(File.pathSeparator)

                val optDir = File(context.codeCacheDir, "plugin_dex/$id").also { it.mkdirs() }

                // IMPORTANT: Use context.classLoader as parent so SentryPlugin
                // resolves to the SAME class as in the main app — avoiding ClassCastException
                val classLoader = DexClassLoader(
                    dexPathString,
                    optDir.absolutePath,
                    appInfo.nativeLibraryDir,
                    context.classLoader  // parent = main app classloader
                )

                // Load and instantiate — cast works because parent classloader
                // provides SentryPlugin from main app, not plugin-api stub
                val clazz = classLoader.loadClass(entry)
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

                PluginRegistry.registerExternal(
                    manifest.id,
                    PluginLoader.LoadedPlugin(manifest, instance, classLoader)
                )
                android.util.Log.i("ApkPluginDiscovery", "Successfully loaded: $id")

            }.onFailure {
                android.util.Log.e("ApkPluginDiscovery", "Failed to load APK plugin from ${info.packageName}: ${it.message}\n${it.stackTraceToString()}")
            }
        }
    }
}
