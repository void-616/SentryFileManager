package com.sentry.filemanager.filelist.archive

import android.os.Bundle
import android.view.*
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.sentry.filemanager.R
import com.sentry.filemanager.databinding.CreateArchiveBottomSheetBinding
import com.sentry.filemanager.filelist.FileItemSet
import me.zhanghai.android.libarchive.Archive

class CreateArchiveBottomSheet : BottomSheetDialogFragment() {

    private lateinit var files: FileItemSet
    private lateinit var listener: Listener
    private var _binding: CreateArchiveBottomSheetBinding? = null
    private val binding get() = _binding!!

    interface Listener {
        fun archive(files: FileItemSet, name: String, format: Int, filter: Int, password: String?, compressionLevel: Int)
    }

    companion object {
        fun show(files: FileItemSet, fragment: Fragment) {
            val sheet = CreateArchiveBottomSheet()
            sheet.files = files
            sheet.listener = fragment as Listener
            sheet.show(fragment.childFragmentManager, "create_archive")
        }

        private data class FormatEntry(
            val label: String, val ext: String, val format: Int, val filter: Int,
            val description: String, val supportsPassword: Boolean
        )

        private data class LevelEntry(val level: Int, val description: String)

        private val FORMATS = listOf(
            FormatEntry("ZIP",     "zip",     Archive.FORMAT_ZIP,  Archive.FILTER_NONE,  "Most compatible. Works on Windows, Mac and Linux without extra apps.", true),
            FormatEntry("7Z",      "7z",      Archive.FORMAT_7ZIP, Archive.FILTER_NONE,  "Excellent compression. Open format, great for sharing large files.", false),
            FormatEntry("TAR",     "tar",     Archive.FORMAT_TAR,  Archive.FILTER_NONE,  "No compression — just bundles files. Fast, common on Linux servers.", false),
            FormatEntry("TAR.GZ",  "tar.gz",  Archive.FORMAT_TAR,  Archive.FILTER_GZIP,  "Standard on Linux and Mac. Good compression, widely supported.", false),
            FormatEntry("TAR.BZ2", "tar.bz2", Archive.FORMAT_TAR,  Archive.FILTER_BZIP2, "Better compression than GZ, slower. Good for archives you keep long term.", false),
            FormatEntry("TAR.XZ",  "tar.xz",  Archive.FORMAT_TAR,  Archive.FILTER_XZ,    "Best compression of TAR formats. Slowest to create, smallest result.", false),
            FormatEntry("TAR.ZST", "tar.zst", Archive.FORMAT_TAR,  Archive.FILTER_ZSTD,  "Modern format. Fast as GZ but compresses like BZ2. Best all-rounder.", false),
        )

        private val LEVELS = mapOf(
            R.id.lvlStore   to LevelEntry(0, "No compression. Files bundled together instantly. Same size as original."),
            R.id.lvlFast    to LevelEntry(3, "Light compression. Very quick with a small size reduction."),
            R.id.lvlNormal  to LevelEntry(5, "Balanced. Good size reduction without taking too long. Best for everyday use."),
            R.id.lvlMaximum to LevelEntry(7, "Strong compression. Noticeably smaller files, takes more time."),
            R.id.lvlUltra   to LevelEntry(9, "Best compression possible. Smallest size, but can be slow on large files."),
        )

        private val FORMAT_IDS = listOf(
            R.id.fmtZip, R.id.fmt7z, R.id.fmtTar, R.id.fmtTarGz,
            R.id.fmtTarBz2, R.id.fmtTarXz, R.id.fmtTarZst
        )
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = CreateArchiveBottomSheetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Expand and lock — user must tap Cancel to close
        (dialog as? com.google.android.material.bottomsheet.BottomSheetDialog)?.behavior?.apply {
            state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
            skipCollapsed = true
            isDraggable = false
        }

        // Subtitle
        binding.tvSubtitle.text = if (files.size == 1) "Archiving: ${files.first().path.fileName}"
                                   else "Archiving ${files.size} items"

        // Default name
        val suggestedName = if (files.size == 1) files.first().path.fileName.toString()
                            else files.first().path.parent?.fileName?.toString() ?: "archive"
        binding.nameEdit.setText("$suggestedName.zip")

        // Format default + listener
        binding.formatGroup.check(R.id.fmtZip)
        binding.tvFormatDesc.text = FORMATS[0].description
        binding.formatGroup.setOnCheckedChangeListener { _, checkedId ->
            val idx = FORMAT_IDS.indexOf(checkedId)
            val fmt = FORMATS.getOrNull(idx) ?: return@setOnCheckedChangeListener
            binding.tvFormatDesc.text = fmt.description
            binding.passwordLayout.isVisible = fmt.supportsPassword
            binding.tvPasswordLabel.isVisible = fmt.supportsPassword
            updateExtension(fmt)
        }

        // Level default + listener
        binding.levelGroup.check(R.id.lvlNormal)
        binding.tvLevelDesc.text = LEVELS[R.id.lvlNormal]?.description ?: ""
        binding.levelGroup.setOnCheckedChangeListener { _, checkedId ->
            binding.tvLevelDesc.text = LEVELS[checkedId]?.description ?: ""
        }

        // Buttons
        binding.btnCancel.setOnClickListener { dismiss() }
        binding.btnCreate.setOnClickListener { onCreateClicked() }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun updateExtension(fmt: FormatEntry) {
        val current = binding.nameEdit.text.toString()
        val base = FORMATS.fold(current) { acc, f ->
            if (acc.endsWith(".${f.ext}")) acc.dropLast(f.ext.length + 1) else acc
        }
        binding.nameEdit.setText("$base.${fmt.ext}")
        binding.nameEdit.setSelection(binding.nameEdit.text?.length ?: 0)
    }

    private fun onCreateClicked() {
        val idx = FORMAT_IDS.indexOf(binding.formatGroup.checkedRadioButtonId)
        val fmt = FORMATS.getOrNull(idx) ?: return
        val lvl = LEVELS[binding.levelGroup.checkedRadioButtonId] ?: LEVELS[R.id.lvlNormal]!!
        val name = binding.nameEdit.text.toString().trim()
            .ifEmpty { "${files.first().path.fileName}.${fmt.ext}" }
        val password = if (fmt.supportsPassword)
            binding.passwordEdit.text.toString().takeIf { it.isNotEmpty() } else null
        listener.archive(files, name, fmt.format, fmt.filter, password, lvl.level)
        dismiss()
    }
}
