package com.sentry.filemanager.plugin.api

abstract class SentryPlugin {
    lateinit var context: PluginContext
        internal set

    /** Called once after the plugin is loaded and context is set. */
    open fun onAttach() {}

    /** Called when the plugin is being unloaded or app is shutting down. */
    open fun onDetach() {}
}
