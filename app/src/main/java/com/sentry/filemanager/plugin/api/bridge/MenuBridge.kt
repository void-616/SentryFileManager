package com.sentry.filemanager.plugin.api.bridge

interface MenuBridge {
    fun registerMenuItem(label: String, iconRes: Int?, onSelected: (List<String>) -> Unit)
    fun getMenuItems(): List<PluginMenuItem>
}

data class PluginMenuItem(
    val label: String,
    val iconRes: Int?,
    val onSelected: (List<String>) -> Unit
)
