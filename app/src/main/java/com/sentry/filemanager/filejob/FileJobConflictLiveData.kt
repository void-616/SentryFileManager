package com.sentry.filemanager.filejob

import androidx.lifecycle.MutableLiveData
import com.sentry.filemanager.file.FileItem

data class FileJobConflictEvent(
    val sourceFile: FileItem,
    val targetFile: FileItem,
    val type: CopyMoveType,
    val remainingConflicts: Int,
    val onResult: (FileJobConflictAction, String?, Boolean) -> Unit
)

object FileJobConflictLiveData : MutableLiveData<FileJobConflictEvent?>()
