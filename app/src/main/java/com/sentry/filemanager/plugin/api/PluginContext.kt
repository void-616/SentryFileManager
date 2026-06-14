package com.sentry.filemanager.plugin.api

import android.content.Context
import com.sentry.filemanager.plugin.api.bridge.FileBridge
import com.sentry.filemanager.plugin.api.bridge.MenuBridge
import com.sentry.filemanager.plugin.api.bridge.ViewerBridge

class PluginContext(
    val appContext: Context,
    val manifest: PluginManifest,
    val files: FileBridge,
    val viewer: ViewerBridge,
    val menu: MenuBridge
) {
    fun hasCapability(cap: PluginCapability): Boolean =
        cap in manifest.capabilities
}
