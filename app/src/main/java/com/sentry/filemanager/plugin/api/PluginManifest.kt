package com.sentry.filemanager.plugin.api

data class PluginManifest(
    val id: String,
    val name: String,
    val version: String,
    val entryPoint: String,
    val isolation: IsolationLevel,
    val capabilities: Set<PluginCapability>
) {
    enum class IsolationLevel { SANDBOXED, SHARED }
}
