package com.sentry.filemanager.plugin.runtime

import android.content.Context
import com.sentry.filemanager.plugin.api.PluginCapability
import com.sentry.filemanager.plugin.api.SentryPlugin

object PluginRegistry {

    private val plugins = mutableMapOf<String, PluginLoader.LoadedPlugin>()

    fun loadAll(context: Context) {
        val sfpFiles = PluginStorageManager.scanForPlugins(context)
        for (sfp in sfpFiles) {
            runCatching {
                val loaded = PluginLoader.load(context, sfp)
                plugins[loaded.manifest.id] = loaded
            }.onFailure {
                android.util.Log.e("PluginRegistry", "Failed to load ${sfp.name}: ${it.message}")
            }
        }
    }

    fun registerExternal(id: String, loaded: PluginLoader.LoadedPlugin) {
        plugins[id] = loaded
    }

    fun getPlugin(id: String): SentryPlugin? = plugins[id]?.instance

    fun getAll(): List<PluginLoader.LoadedPlugin> = plugins.values.toList()

    fun getByCapability(cap: PluginCapability): List<SentryPlugin> =
        plugins.values.filter { cap in it.manifest.capabilities }.map { it.instance }

    fun unload(id: String) {
        plugins[id]?.instance?.onDetach()
        plugins.remove(id)
    }

    fun unloadAll() {
        plugins.values.forEach { it.instance.onDetach() }
        plugins.clear()
    }
}
