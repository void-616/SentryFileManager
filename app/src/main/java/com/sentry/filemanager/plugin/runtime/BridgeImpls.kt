package com.sentry.filemanager.plugin.runtime

import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.sentry.filemanager.plugin.api.PluginCapability
import com.sentry.filemanager.plugin.api.bridge.*
import java.io.File
import java.io.InputStream
import java.io.OutputStream

// ── FileBridge ────────────────────────────────────────────────────────────────

class DefaultFileBridge(private val context: Context) : FileBridge {
    override fun listFiles(path: String): List<PluginFileInfo> =
        File(path).listFiles()?.map { it.toInfo() } ?: emptyList()

    override fun readFile(path: String): InputStream = File(path).inputStream()
    override fun writeFile(path: String): OutputStream = File(path).outputStream()
    override fun deleteFile(path: String): Boolean = File(path).deleteRecursively()
    override fun exists(path: String): Boolean = File(path).exists()
    override fun stat(path: String): PluginFileInfo? = File(path).takeIf { it.exists() }?.toInfo()

    private fun File.toInfo() = PluginFileInfo(
        path = absolutePath, name = name, size = length(),
        lastModified = lastModified(), isDirectory = isDirectory,
        mimeType = if (isDirectory) null else
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
    )
}

class GatedFileBridge(
    private val gate: PluginCapabilityGate,
    private val delegate: FileBridge
) : FileBridge {
    override fun listFiles(path: String) = gate.require(PluginCapability.BROWSE_FILES).let { delegate.listFiles(path) }
    override fun readFile(path: String) = gate.require(PluginCapability.READ_FILES).let { delegate.readFile(path) }
    override fun writeFile(path: String) = gate.require(PluginCapability.WRITE_FILES).let { delegate.writeFile(path) }
    override fun deleteFile(path: String) = gate.require(PluginCapability.DELETE_FILES).let { delegate.deleteFile(path) }
    override fun exists(path: String) = delegate.exists(path)
    override fun stat(path: String) = delegate.stat(path)
}

// ── ViewerBridge ──────────────────────────────────────────────────────────────

class DefaultViewerBridge(private val context: Context) : ViewerBridge {
    override fun openFile(path: String) = openFileWith(path, guessMime(path) ?: "*/*")
    override fun openFileWith(path: String, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", File(path))
        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }
    private fun guessMime(path: String) =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(File(path).extension)
}

class GatedViewerBridge(
    private val gate: PluginCapabilityGate,
    private val delegate: ViewerBridge
) : ViewerBridge {
    override fun openFile(path: String) = gate.require(PluginCapability.OPEN_IN_VIEWER).let { delegate.openFile(path) }
    override fun openFileWith(path: String, mimeType: String) = gate.require(PluginCapability.OPEN_IN_VIEWER).let { delegate.openFileWith(path, mimeType) }
}

// ── MenuBridge ────────────────────────────────────────────────────────────────

class DefaultMenuBridge : MenuBridge {
    private val items = mutableListOf<PluginMenuItem>()
    override fun registerMenuItem(label: String, iconRes: Int?, onSelected: (List<String>) -> Unit) {
        items += PluginMenuItem(label, iconRes, onSelected)
    }
    override fun getMenuItems(): List<PluginMenuItem> = items.toList()
}

class GatedMenuBridge(
    private val gate: PluginCapabilityGate,
    private val delegate: MenuBridge
) : MenuBridge {
    override fun registerMenuItem(label: String, iconRes: Int?, onSelected: (List<String>) -> Unit) =
        gate.require(PluginCapability.REGISTER_MENU_ITEMS).let { delegate.registerMenuItem(label, iconRes, onSelected) }
    override fun getMenuItems() = delegate.getMenuItems()
}
