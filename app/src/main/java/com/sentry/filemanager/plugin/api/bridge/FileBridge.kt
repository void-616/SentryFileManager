package com.sentry.filemanager.plugin.api.bridge

import java.io.InputStream
import java.io.OutputStream

interface FileBridge {
    fun listFiles(path: String): List<PluginFileInfo>
    fun readFile(path: String): InputStream
    fun writeFile(path: String): OutputStream
    fun deleteFile(path: String): Boolean
    fun exists(path: String): Boolean
    fun stat(path: String): PluginFileInfo?
}

data class PluginFileInfo(
    val path: String,
    val name: String,
    val size: Long,
    val lastModified: Long,
    val isDirectory: Boolean,
    val mimeType: String?
)
