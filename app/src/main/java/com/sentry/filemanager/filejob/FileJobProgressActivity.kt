package com.sentry.filemanager.filejob

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.core.view.isVisible
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.sentry.filemanager.R
import com.sentry.filemanager.app.AppActivity
import com.sentry.filemanager.file.fileSize
import com.sentry.filemanager.file.formatShort
import com.sentry.filemanager.file.lastModifiedInstant
import com.sentry.filemanager.util.setTextWithSelection

class FileJobProgressActivity : AppActivity() {

    private lateinit var titleText: TextView
    private lateinit var percentText: TextView
    private lateinit var currentFileText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var transferredSizeText: TextView
    private lateinit var totalSizeText: TextView
    private lateinit var toggleLogText: TextView
    private lateinit var logList: ListView
    private lateinit var cancelButton: Button
    private lateinit var hideButton: Button

    // Conflict views
    private lateinit var conflictSection: android.view.View
    private lateinit var conflictTitle: TextView
    private lateinit var conflictSubtitle: TextView
    private lateinit var conflictSourceName: TextView
    private lateinit var conflictSourceDesc: TextView
    private lateinit var conflictSourceNewer: TextView
    private lateinit var conflictTargetName: TextView
    private lateinit var conflictTargetDesc: TextView
    private lateinit var conflictTargetNewer: TextView
    private lateinit var conflictOptionsGroup: RadioGroup
    private lateinit var conflictNameLayout: TextInputLayout
    private lateinit var conflictNameEdit: TextInputEditText
    private lateinit var conflictAllCheck: CheckBox
    private lateinit var conflictSkipBtn: Button
    private lateinit var conflictConfirmBtn: Button

    private val logAdapter by lazy {
        ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, mutableListOf())
    }

    private var jobId: Int = -1
    private var logExpanded = false
    private var currentConflictEvent: FileJobConflictEvent? = null
    private var originalTargetFileName: String = ""
    private var conflictRenameOptionId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
        setContentView(R.layout.activity_file_job_progress)

        titleText = findViewById(R.id.titleText)
        percentText = findViewById(R.id.percentText)
        currentFileText = findViewById(R.id.currentFileText)
        progressBar = findViewById(R.id.progressBar)
        transferredSizeText = findViewById(R.id.transferredSizeText)
        totalSizeText = findViewById(R.id.totalSizeText)
        toggleLogText = findViewById(R.id.toggleLogText)
        logList = findViewById(R.id.logList)
        cancelButton = findViewById(R.id.cancelButton)
        hideButton = findViewById(R.id.hideButton)

        conflictSection = findViewById(R.id.conflictSection)
        conflictTitle = findViewById(R.id.conflictTitle)
        conflictSubtitle = findViewById(R.id.conflictSubtitle)
        conflictSourceName = findViewById(R.id.conflictSourceName)
        conflictSourceDesc = findViewById(R.id.conflictSourceDesc)
        conflictSourceNewer = findViewById(R.id.conflictSourceNewer)
        conflictTargetName = findViewById(R.id.conflictTargetName)
        conflictTargetDesc = findViewById(R.id.conflictTargetDesc)
        conflictTargetNewer = findViewById(R.id.conflictTargetNewer)
        conflictOptionsGroup = findViewById(R.id.conflictOptionsGroup)
        conflictNameLayout = findViewById(R.id.conflictNameLayout)
        conflictNameEdit = findViewById(R.id.conflictNameEdit)
        conflictAllCheck = findViewById(R.id.conflictAllCheck)
        conflictSkipBtn = findViewById(R.id.conflictSkipBtn)
        conflictConfirmBtn = findViewById(R.id.conflictConfirmBtn)

        logList.adapter = logAdapter

        toggleLogText.setOnClickListener {
            logExpanded = !logExpanded
            logList.visibility = if (logExpanded) android.view.View.VISIBLE else android.view.View.GONE
            toggleLogText.text = if (logExpanded) "▼ Hide details" else "▶ Show details"
        }

        hideButton.setOnClickListener {
            userDismissed = true
            finish()
        }

        cancelButton.setOnClickListener {
            if (jobId != -1) {
                FileJobService.cancelJob(jobId)
                FileJobService.cancelNotification(jobId)
            }
            FileJobProgressLiveData.postValue(null)
            FileJobConflictLiveData.postValue(null)
            finish()
        }

        conflictSkipBtn.setOnClickListener {
            resolveConflict(FileJobConflictAction.SKIP, null, conflictAllCheck.isChecked)
        }

        conflictConfirmBtn.setOnClickListener {
            confirmConflict()
        }

        // Observe progress
        FileJobProgressLiveData.observe(this) { event ->
            if (event == null) { finish(); return@observe }
            jobId = event.jobId
            updateUi(event)
            if (event.isFinished) finish()
        }

        // Observe conflict events
        FileJobConflictLiveData.observe(this) { event ->
            if (event == null) {
                conflictSection.isVisible = false
                currentConflictEvent = null
                return@observe
            }
            currentConflictEvent = event
            showConflictUi(event)
        }
    }

    private fun showConflictUi(event: FileJobConflictEvent) {
        val sourceFile = event.sourceFile
        val targetFile = event.targetFile
        val isMerge = sourceFile.attributesNoFollowLinks.isDirectory &&
                targetFile.attributesNoFollowLinks.isDirectory

        // Header
        val fileName = targetFile.path.fileName.toString()
        conflictTitle.text = if (isMerge) "Folder already exists" else "File already exists"
        conflictSubtitle.text = "\"$fileName\" already exists at the destination."

        // File cards
        conflictSourceName.text = sourceFile.path.fileName.toString()
        conflictTargetName.text = targetFile.path.fileName.toString()

        val srcAttrs = sourceFile.attributes
        val tgtAttrs = targetFile.attributes
        val srcDesc = "${srcAttrs.lastModifiedInstant.formatShort(this)}  ${srcAttrs.fileSize.formatHumanReadable(this)}"
        val tgtDesc = "${tgtAttrs.lastModifiedInstant.formatShort(this)}  ${tgtAttrs.fileSize.formatHumanReadable(this)}"
        conflictSourceDesc.text = srcDesc
        conflictTargetDesc.text = tgtDesc

        if (!isMerge) {
            val srcTime = srcAttrs.lastModifiedTime().toMillis()
            val tgtTime = tgtAttrs.lastModifiedTime().toMillis()
            when {
                srcTime > tgtTime -> {
                    conflictSourceNewer.text = "newer"
                    conflictSourceNewer.setTextColor(0xFF3B6D11.toInt())
                    conflictSourceNewer.setBackgroundResource(R.drawable.file_job_conflict_newer_badge_background)
                    conflictSourceNewer.isVisible = true
                    conflictTargetNewer.text = "older"
                    conflictTargetNewer.setTextColor(0xFFA32D2D.toInt())
                    conflictTargetNewer.setBackgroundResource(R.drawable.file_job_conflict_old_badge_background)
                    conflictTargetNewer.isVisible = true
                }
                tgtTime > srcTime -> {
                    conflictTargetNewer.text = "newer"
                    conflictTargetNewer.setTextColor(0xFF3B6D11.toInt())
                    conflictTargetNewer.setBackgroundResource(R.drawable.file_job_conflict_newer_badge_background)
                    conflictTargetNewer.isVisible = true
                    conflictSourceNewer.text = "older"
                    conflictSourceNewer.setTextColor(0xFFA32D2D.toInt())
                    conflictSourceNewer.setBackgroundResource(R.drawable.file_job_conflict_old_badge_background)
                    conflictSourceNewer.isVisible = true
                }
                else -> {
                    conflictSourceNewer.isVisible = false
                    conflictTargetNewer.isVisible = false
                }
            }
        }

        // Build radio options dynamically
        conflictOptionsGroup.removeAllViews()
        val options = if (isMerge) {
            listOf(
                R.id.optionMerge to "Merge contents",
                R.id.optionFolderRename to "Rename the copy",
                R.id.optionFolderSkip to "Skip this folder",
                R.id.optionReplaceFolder to "Replace destination folder"
            )
        } else {
            listOf(
                R.id.optionOverwrite to "Overwrite",
                R.id.optionFileRename to "Rename the copy",
                R.id.optionFileSkip to "Skip this file",
                R.id.optionKeepNewer to "Keep newer",
                R.id.optionKeepLarger to "Keep larger"
            )
        }

        options.forEach { (id, label) ->
            val rb = RadioButton(this).apply {
                this.id = id
                text = label
                textSize = 14f
                setPadding(48, 28, 48, 28)
                if (id == R.id.optionReplaceFolder) setTextColor(0xFFCC3333.toInt())
            }
            conflictOptionsGroup.addView(rb)
        }

        // Default selection
        val defaultId = if (isMerge) R.id.optionMerge else R.id.optionOverwrite
        conflictOptionsGroup.check(defaultId)

        // Show/hide rename field
        val renameId = if (isMerge) R.id.optionFolderRename else R.id.optionFileRename
        conflictRenameOptionId = renameId
        originalTargetFileName = fileName
        conflictNameEdit.setTextWithSelection(fileName)
        conflictNameLayout.isVisible = false

        conflictOptionsGroup.setOnCheckedChangeListener { _, checkedId ->
            conflictNameLayout.isVisible = checkedId == renameId
            conflictAllCheck.isEnabled = checkedId != renameId
            if (checkedId == renameId) conflictAllCheck.isChecked = false
        }

        // Apply-to-all label
        val remaining = if (event.remainingConflicts > 0) " (${event.remainingConflicts} remaining)" else ""
        conflictAllCheck.text = if (isMerge)
            "Apply to all folder conflicts$remaining"
        else
            "Apply to all file conflicts$remaining"
        conflictAllCheck.isChecked = false

        conflictSection.isVisible = true
    }

    private fun confirmConflict() {
        val event = currentConflictEvent ?: return
        val isMerge = event.sourceFile.attributesNoFollowLinks.isDirectory &&
                event.targetFile.attributesNoFollowLinks.isDirectory
        val renameId = if (isMerge) R.id.optionFolderRename else R.id.optionFileRename
        val checkedId = conflictOptionsGroup.checkedRadioButtonId
        val action = when (checkedId) {
            R.id.optionMerge -> FileJobConflictAction.MERGE_OR_REPLACE
            R.id.optionFolderRename -> FileJobConflictAction.RENAME
            R.id.optionFolderSkip -> FileJobConflictAction.SKIP
            R.id.optionReplaceFolder -> FileJobConflictAction.REPLACE_FOLDER
            R.id.optionOverwrite -> FileJobConflictAction.MERGE_OR_REPLACE
            R.id.optionFileRename -> FileJobConflictAction.RENAME
            R.id.optionFileSkip -> FileJobConflictAction.SKIP
            R.id.optionKeepNewer -> FileJobConflictAction.KEEP_NEWER
            R.id.optionKeepLarger -> FileJobConflictAction.KEEP_LARGER
            else -> FileJobConflictAction.RENAME
        }
        val name = if (checkedId == conflictRenameOptionId) conflictNameEdit.text.toString() else null
        resolveConflict(action, name, conflictAllCheck.isChecked)
    }

    private fun resolveConflict(action: FileJobConflictAction, name: String?, isAll: Boolean) {
        val event = currentConflictEvent ?: return
        currentConflictEvent = null
        conflictSection.isVisible = false
        FileJobConflictLiveData.postValue(null)
        event.onResult(action, name, isAll)
    }

    private fun updateUi(event: FileJobProgressEvent) {
        titleText.text = event.title
        percentText.text = "${event.percent}%"
        currentFileText.text = event.currentFile
        progressBar.progress = event.percent

        if (event.transferredSize == -1L) {
            transferredSizeText.text = "${event.transferredFiles} files"
            totalSizeText.text = "/ ${event.totalFiles} total"
        } else {
            transferredSizeText.text = formatSize(event.transferredSize)
            totalSizeText.text = "/ ${formatSize(event.totalSize)}"
        }

        logAdapter.clear()
        logAdapter.addAll(event.logLines)
        logAdapter.notifyDataSetChanged()
        if (logExpanded && logAdapter.count > 0) {
            logList.setSelection(logAdapter.count - 1)
        }
    }

    private fun formatSize(bytes: Long): String {
        return when {
            bytes >= 1_073_741_824L -> "%.1f GB".format(bytes / 1_073_741_824.0)
            bytes >= 1_048_576L -> "%.1f MB".format(bytes / 1_048_576.0)
            bytes >= 1_024L -> "%.1f KB".format(bytes / 1_024.0)
            else -> "$bytes B"
        }
    }

    companion object {
        var userDismissed = false

        fun start(context: Context) {
            if (userDismissed) return
            val intent = Intent(context, FileJobProgressActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            context.startActivity(intent)
        }
    }
}
