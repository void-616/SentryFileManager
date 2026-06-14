package com.sentry.filemanager.plugin.runtime

import com.sentry.filemanager.plugin.api.PluginCapability
import com.sentry.filemanager.plugin.api.PluginManifest

class PluginCapabilityGate(private val manifest: PluginManifest) {

    fun require(cap: PluginCapability) {
        check(cap in manifest.capabilities) {
            "Plugin '${manifest.id}' does not have capability $cap"
        }
    }

    fun has(cap: PluginCapability): Boolean = cap in manifest.capabilities
}
