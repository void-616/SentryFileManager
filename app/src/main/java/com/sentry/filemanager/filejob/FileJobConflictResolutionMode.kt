package com.sentry.filemanager.filejob

enum class FileJobConflictResolutionMode {
    ASK_ON_FIRST,
    PRE_FLIGHT,
    AUTO
}

enum class FileJobAutoFolderAction {
    MERGE,
    RENAME,
    SKIP
}

enum class FileJobAutoFileAction {
    OVERWRITE,
    RENAME,
    SKIP,
    KEEP_NEWER,
    KEEP_LARGER
}
