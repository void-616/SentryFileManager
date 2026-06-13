/*
 * Copyright (c) 2020 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package com.sentry.filemanager.filejob

enum class FileJobConflictAction {
    MERGE_OR_REPLACE,
    REPLACE_FOLDER,
    RENAME,
    KEEP_NEWER,
    KEEP_LARGER,
    SKIP,
    CANCEL,
    CANCELED
}
