package com.sentry.filemanager.plugin.api.bridge

interface ViewerBridge {
    fun openFile(path: String)
    fun openFileWith(path: String, mimeType: String)
}
