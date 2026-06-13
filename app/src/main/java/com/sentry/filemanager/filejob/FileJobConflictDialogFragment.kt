@file:Suppress("DEPRECATION", "USELESS_ELVIS", "UNNECESSARY_SAFE_CALL")
package com.sentry.filemanager.filejob

import android.content.Context
import android.os.Bundle
import android.os.Parcel
import kotlinx.parcelize.Parceler
import kotlinx.parcelize.Parcelize
import kotlinx.parcelize.WriteWith
import com.sentry.filemanager.file.FileItem
import com.sentry.filemanager.util.ParcelableArgs
import com.sentry.filemanager.util.RemoteCallback
import com.sentry.filemanager.util.getArgs
import com.sentry.filemanager.util.putArgs
import com.sentry.filemanager.util.readParcelable

// Fragment kept as shell — dialog is now handled by FileJobConflictDialogActivity directly
class FileJobConflictDialogFragment {

    companion object {
        fun getTitle(sourceFile: FileItem, targetFile: FileItem, context: Context): String {
            val isMerge = sourceFile.attributesNoFollowLinks.isDirectory &&
                    targetFile.attributesNoFollowLinks.isDirectory
            return if (isMerge)
                context.getString(com.sentry.filemanager.R.string.file_job_merge_title_format,
                    targetFile.path.fileName)
            else
                context.getString(com.sentry.filemanager.R.string.file_job_replace_title_format,
                    targetFile.path.fileName)
        }

        fun getMessage(
            sourceFile: FileItem,
            targetFile: FileItem,
            type: CopyMoveType,
            context: Context
        ): String {
            val isMerge = sourceFile.attributesNoFollowLinks.isDirectory &&
                    targetFile.attributesNoFollowLinks.isDirectory
            val messageRes = if (isMerge) {
                type.getResourceId(
                    com.sentry.filemanager.R.string.file_job_merge_copy_message_format,
                    com.sentry.filemanager.R.string.file_job_merge_extract_message_format,
                    com.sentry.filemanager.R.string.file_job_merge_move_message_format
                )
            } else {
                com.sentry.filemanager.R.string.file_job_replace_message_format
            }
            return context.getString(messageRes, targetFile.path.parent.fileName)
        }
    }

    @Parcelize
    class Args(
        val sourceFile: FileItem,
        val targetFile: FileItem,
        val type: CopyMoveType,
        val remainingConflicts: Int = 0,
        val listener: @WriteWith<ListenerParceler>()
        (FileJobConflictAction, String?, Boolean) -> Unit
    ) : ParcelableArgs {
        object ListenerParceler : Parceler<(FileJobConflictAction, String?, Boolean) -> Unit> {
            override fun create(parcel: Parcel): (FileJobConflictAction, String?, Boolean) -> Unit =
                parcel.readParcelable<RemoteCallback>()!!.let {
                    { action, name, isAll ->
                        it.sendResult(Bundle().putArgs(ListenerArgs(action, name, isAll)))
                    }
                }

            override fun ((FileJobConflictAction, String?, Boolean) -> Unit).write(
                parcel: Parcel,
                flags: Int
            ) {
                parcel.writeParcelable(
                    RemoteCallback {
                        val args = it.getArgs<ListenerArgs>()
                        this(args.action, args.name, args.isAll)
                    }, flags
                )
            }

            @Parcelize
            private class ListenerArgs(
                val action: FileJobConflictAction,
                val name: String?,
                val isAll: Boolean
            ) : ParcelableArgs
        }
    }
}
