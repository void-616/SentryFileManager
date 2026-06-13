package com.sentry.filemanager.filejob

import android.os.Bundle
import android.view.WindowManager
import androidx.core.view.isVisible
import coil.dispose
import coil.load
import android.widget.ImageView
import android.widget.TextView
import com.sentry.filemanager.R
import com.sentry.filemanager.app.AppActivity
import com.sentry.filemanager.coil.AppIconPackageName
import com.sentry.filemanager.databinding.FileJobConflictDialogViewBinding
import com.sentry.filemanager.file.FileItem
import com.sentry.filemanager.file.fileSize
import com.sentry.filemanager.file.formatShort
import com.sentry.filemanager.file.iconRes
import com.sentry.filemanager.file.lastModifiedInstant
import com.sentry.filemanager.filelist.appDirectoryPackageName
import com.sentry.filemanager.filelist.supportsThumbnail
import com.sentry.filemanager.provider.common.isEncrypted
import com.sentry.filemanager.util.args
import com.sentry.filemanager.util.setTextWithSelection
import com.sentry.filemanager.util.showSoftInput

class FileJobConflictDialogActivity : AppActivity() {
    private val args by args<FileJobConflictDialogFragment.Args>()
    private lateinit var binding: FileJobConflictDialogViewBinding
    private var notified = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        binding = FileJobConflictDialogViewBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val sourceFile = args.sourceFile
        val targetFile = args.targetFile
        val isMerge = sourceFile.attributesNoFollowLinks.isDirectory &&
                targetFile.attributesNoFollowLinks.isDirectory
        val remainingConflicts = args.remainingConflicts

        // Header
        val fileName = targetFile.path.fileName.toString()
        binding.headerTitle.text = if (isMerge) "Folder already exists" else "File already exists"
        binding.headerSubtitle.text = if (isMerge)
            "A folder named \"$fileName\" already exists at the destination. Choose what to do."
        else
            "A file named \"$fileName\" already exists at the destination. Choose what to do."
        binding.sectionLabel.text = if (isMerge) "What to do with this folder" else "What to do with this file"

        // Bind file cards — source (copying) on left, target (destination) on right
        bindFileItem(sourceFile, binding.sourceIconImage, binding.sourceThumbnailImage,
            binding.sourceAppIconBadgeImage, binding.sourceBadgeImage,
            binding.sourceNameText, binding.sourceDescriptionText)
        bindFileItem(targetFile, binding.targetIconImage, binding.targetThumbnailImage,
            binding.targetAppIconBadgeImage, binding.targetBadgeImage,
            binding.targetNameText, binding.targetDescriptionText)

        // Newer/older badges (files only)
        if (!isMerge) {
            val srcTime = sourceFile.attributes.lastModifiedTime().toMillis()
            val tgtTime = targetFile.attributes.lastModifiedTime().toMillis()
            when {
                srcTime > tgtTime -> {
                    binding.sourceNewerBadge.text = "newer"
                    binding.sourceNewerBadge.setTextColor(0xFF3B6D11.toInt())
                    binding.sourceNewerBadge.setBackgroundResource(R.drawable.file_job_conflict_newer_badge_background)
                    binding.sourceNewerBadge.isVisible = true
                    binding.targetNewerBadge.text = "older"
                    binding.targetNewerBadge.setTextColor(0xFFA32D2D.toInt())
                    binding.targetNewerBadge.setBackgroundResource(R.drawable.file_job_conflict_old_badge_background)
                    binding.targetNewerBadge.isVisible = true
                }
                tgtTime > srcTime -> {
                    binding.targetNewerBadge.text = "newer"
                    binding.targetNewerBadge.setTextColor(0xFF3B6D11.toInt())
                    binding.targetNewerBadge.setBackgroundResource(R.drawable.file_job_conflict_newer_badge_background)
                    binding.targetNewerBadge.isVisible = true
                    binding.sourceNewerBadge.text = "older"
                    binding.sourceNewerBadge.setTextColor(0xFFA32D2D.toInt())
                    binding.sourceNewerBadge.setBackgroundResource(R.drawable.file_job_conflict_old_badge_background)
                    binding.sourceNewerBadge.isVisible = true
                }
                else -> {
                    binding.sourceNewerBadge.isVisible = false
                    binding.targetNewerBadge.isVisible = false
                }
            }
        }

        // Show correct option group
        if (isMerge) {
            binding.folderOptionsGroup.isVisible = true
            binding.fileOptionsGroup.isVisible = false
            binding.optionMerge.isChecked = true
        } else {
            binding.folderOptionsGroup.isVisible = false
            binding.fileOptionsGroup.isVisible = true
            val autoFileAction = com.sentry.filemanager.settings.Settings
                .CONFLICT_AUTO_FILE_ACTION.value ?: FileJobAutoFileAction.RENAME
            when (autoFileAction) {
                FileJobAutoFileAction.OVERWRITE -> binding.optionOverwrite.isChecked = true
                FileJobAutoFileAction.RENAME -> binding.optionFileRename.isChecked = true
                FileJobAutoFileAction.SKIP -> binding.optionFileSkip.isChecked = true
                FileJobAutoFileAction.KEEP_NEWER -> binding.optionKeepNewer.isChecked = true
                FileJobAutoFileAction.KEEP_LARGER -> binding.optionKeepLarger.isChecked = true
            }
        }

        // Apply-to-all label
        val remaining = if (remainingConflicts > 0) " ($remainingConflicts remaining)" else ""
        binding.allCheck.text = if (isMerge)
            "Apply to all folder conflicts$remaining"
        else
            "Apply to all file conflicts$remaining"

        // Show/hide rename field based on selection
        val renameId = if (isMerge) R.id.optionFolderRename else R.id.optionFileRename
        val group = if (isMerge) binding.folderOptionsGroup else binding.fileOptionsGroup
        group.setOnCheckedChangeListener { _, checkedId ->
            val showRename = checkedId == renameId
            binding.nameLayout.isVisible = showRename
            binding.allCheck.isEnabled = !showRename
            if (showRename) {
                binding.allCheck.isChecked = false
                binding.nameEdit.requestFocus()
                binding.nameEdit.showSoftInput()
            }
        }

        // Rename field default
        val targetFileName = targetFile.path.fileName.toString()
        binding.nameEdit.setTextWithSelection(targetFileName)
        binding.nameLayout.setEndIconOnClickListener {
            binding.nameEdit.setTextWithSelection(targetFileName)
        }

        // Buttons
        binding.btnConfirm.setOnClickListener { confirm(isMerge) }
        binding.btnSkip.setOnClickListener {
            notify(FileJobConflictAction.SKIP, null, binding.allCheck.isChecked)
        }
        binding.btnCancel.setOnClickListener {
            notify(FileJobConflictAction.CANCEL, null, false)
        }
    }

    private fun confirm(isMerge: Boolean) {
        val action: FileJobConflictAction
        val name: String?
        if (isMerge) {
            action = when (binding.folderOptionsGroup.checkedRadioButtonId) {
                R.id.optionMerge -> FileJobConflictAction.MERGE_OR_REPLACE
                R.id.optionFolderRename -> FileJobConflictAction.RENAME
                R.id.optionFolderSkip -> FileJobConflictAction.SKIP
                R.id.optionReplaceFolder -> FileJobConflictAction.REPLACE_FOLDER
                else -> FileJobConflictAction.MERGE_OR_REPLACE
            }
            name = if (action == FileJobConflictAction.RENAME)
                binding.nameEdit.text.toString() else null
        } else {
            action = when (binding.fileOptionsGroup.checkedRadioButtonId) {
                R.id.optionOverwrite -> FileJobConflictAction.MERGE_OR_REPLACE
                R.id.optionFileRename -> FileJobConflictAction.RENAME
                R.id.optionFileSkip -> FileJobConflictAction.SKIP
                R.id.optionKeepNewer -> FileJobConflictAction.KEEP_NEWER
                R.id.optionKeepLarger -> FileJobConflictAction.KEEP_LARGER
                else -> FileJobConflictAction.RENAME
            }
            name = if (action == FileJobConflictAction.RENAME)
                binding.nameEdit.text.toString() else null
        }
        notify(action, name, binding.allCheck.isChecked)
    }

    private fun notify(action: FileJobConflictAction, name: String?, isAll: Boolean) {
        if (notified) return
        notified = true
        args.listener(action, name, isAll)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing && !notified) {
            notified = true
            args.listener(FileJobConflictAction.CANCELED, null, false)
        }
    }

    private fun bindFileItem(
        file: FileItem,
        iconImage: ImageView,
        thumbnailImage: ImageView,
        appIconBadgeImage: ImageView,
        badgeImage: ImageView,
        nameText: TextView,
        descriptionText: TextView
    ) {
        val path = file.path
        iconImage.isVisible = true
        iconImage.setImageResource(file.mimeType.iconRes)
        val attributes = file.attributes
        thumbnailImage.dispose()
        thumbnailImage.setImageDrawable(null)
        val supportsThumbnail = file.supportsThumbnail
        thumbnailImage.isVisible = supportsThumbnail
        if (supportsThumbnail) {
            thumbnailImage.load(path to attributes) {
                listener { _, _ -> iconImage.isVisible = false }
            }
        }
        appIconBadgeImage.dispose()
        appIconBadgeImage.setImageDrawable(null)
        val appDirPkg = file.appDirectoryPackageName
        appIconBadgeImage.isVisible = appDirPkg != null
        if (appDirPkg != null) appIconBadgeImage.load(AppIconPackageName(appDirPkg))
        val badgeIconRes = if (file.attributesNoFollowLinks.isSymbolicLink) {
            if (file.isSymbolicLinkBroken) R.drawable.error_badge_icon_18dp
            else R.drawable.symbolic_link_badge_icon_18dp
        } else if (file.attributesNoFollowLinks.isEncrypted()) {
            R.drawable.encrypted_badge_icon_18dp
        } else null
        badgeImage.isVisible = badgeIconRes != null
        if (badgeIconRes != null) badgeImage.setImageResource(badgeIconRes)
        else badgeImage.setImageDrawable(null)
        nameText.text = path.fileName.toString()
        val lastMod = attributes.lastModifiedInstant.formatShort(descriptionText.context)
        val size = attributes.fileSize.formatHumanReadable(descriptionText.context)
        val sep = getString(R.string.file_item_description_separator)
        descriptionText.text = listOf(lastMod, size).joinToString(sep)
    }
}
