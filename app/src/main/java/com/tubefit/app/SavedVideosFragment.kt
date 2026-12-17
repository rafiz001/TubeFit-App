package com.tubefit.app

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.tubefit.app.databinding.FragmentSavedVideosBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SavedVideosFragment : Fragment() {

    private var _binding: FragmentSavedVideosBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: SavedVideoAdapter
    private val dao by lazy { AppDatabase.get(requireContext()).savedVideoDao() }
    private var categories: List<String> = emptyList()

    private val qrScanLauncher = registerForActivityResult(ScanContract()) { result ->
        val contents = result.contents?.trim().orEmpty()
        if (contents.isNotEmpty()) {
            saveVideoFromInput(contents, titleOverride = null, category = SavedVideo.DEFAULT_CATEGORY, dialog = null)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSavedVideosBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = SavedVideoAdapter(
            onClick = { video -> openPlayer(video) },
            onDelete = { video -> confirmDelete(video) },
            onEditCategory = { video -> showChangeCategoryDialog(video) }
        )
        binding.savedVideoList.layoutManager = LinearLayoutManager(requireContext())
        binding.savedVideoList.adapter = adapter

        binding.swipeRefresh.setOnRefreshListener {
            binding.swipeRefresh.isRefreshing = false
            if (binding.progress.visibility != View.VISIBLE) syncFromSheet()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            dao.observeAll().collect { videos ->
                adapter.submitList(SavedVideoAdapter.buildItems(videos))
                binding.emptyView.visibility =
                    if (videos.isEmpty()) View.VISIBLE else View.GONE
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            dao.observeCategories().collect { categories = it }
        }
    }

    private fun syncFromSheet() {
        binding.progress.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            val result = try {
                SheetSync.sync(requireContext())
            } catch (e: Exception) {
                SheetSync.SyncResult(0, 0, 0, listOf(e.message ?: "Sync failed"))
            }
            if (!isAdded) return@launch
            binding.swipeRefresh.isRefreshing = false
            binding.progress.visibility = View.GONE
            val msg = if (result.errors.isEmpty()) {
                getString(R.string.sync_complete, result.categories, result.channels, result.videos)
            } else {
                getString(
                    R.string.sync_complete_with_errors,
                    result.categories,
                    result.channels,
                    result.videos,
                    result.errors.take(2).joinToString("; ")
                )
            }
            Toast.makeText(requireContext(), msg, Toast.LENGTH_LONG).show()
        }
    }

    fun showAddDialog() {
        val ctx = requireContext()
        val linkInput = EditText(ctx).apply {
            hint = getString(R.string.saved_video_hint)
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setPadding(48, 24, 48, 16)
        }
        val titleInput = EditText(ctx).apply {
            hint = getString(R.string.saved_video_title_hint)
            setSingleLine(true)
            setPadding(48, 8, 48, 16)
        }
        val categoryLabel = TextView(ctx).apply {
            text = getString(R.string.category_label)
            setPadding(48, 8, 48, 0)
        }
        val categorySpinner = Spinner(ctx).apply { setPadding(24, 8, 24, 8) }
        val newCategoryInput = EditText(ctx).apply {
            hint = getString(R.string.new_category_hint)
            setSingleLine(true)
            setPadding(48, 8, 48, 16)
        }
        val options = mutableListOf(SavedVideo.DEFAULT_CATEGORY).apply {
            addAll(categories.filter { !it.equals(SavedVideo.DEFAULT_CATEGORY, ignoreCase = true) })
            add(getString(R.string.new_category_option))
        }
        categorySpinner.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, options)
        newCategoryInput.visibility = View.GONE
        categorySpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, v: View?, position: Int, id: Long) {
                val isNew = options[position] == getString(R.string.new_category_option)
                newCategoryInput.visibility = if (isNew) View.VISIBLE else View.GONE
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

        val fields = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 0)
            addView(linkInput)
            addView(titleInput)
            addView(categoryLabel)
            addView(categorySpinner)
            addView(newCategoryInput)
        }

        val dialog = MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.add_saved_video)
            .setView(fields)
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(R.string.scan_qr, null)
            .setPositiveButton(R.string.add, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val raw = linkInput.text?.toString()?.trim().orEmpty()
                val title = titleInput.text?.toString()?.trim().orEmpty()
                val selected = categorySpinner.selectedItem?.toString().orEmpty()
                val category = if (selected == getString(R.string.new_category_option)) {
                    newCategoryInput.text?.toString()?.trim().orEmpty().ifBlank { SavedVideo.DEFAULT_CATEGORY }
                } else {
                    selected.ifBlank { SavedVideo.DEFAULT_CATEGORY }
                }
                saveVideoFromInput(raw, titleOverride = title, category = category, dialog = dialog)
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                dialog.dismiss()
                launchQrScanner()
            }
        }
        dialog.show()
    }

    private fun launchQrScanner() {
        val options = ScanOptions().apply {
            setCaptureActivity(PortraitCaptureActivity::class.java)
            setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            setPrompt(getString(R.string.scan_video_qr_prompt))
            setBeepEnabled(true)
            setCameraId(0)
            setOrientationLocked(true)
        }
        qrScanLauncher.launch(options)
    }

    private fun saveVideoFromInput(raw: String, titleOverride: String?, category: String, dialog: AlertDialog?) {
        val videoId = YouTubeUtils.extractVideoId(raw)
        if (videoId.isNullOrBlank()) {
            Toast.makeText(requireContext(), R.string.invalid_youtube_url, Toast.LENGTH_SHORT).show()
            return
        }

        val title = titleOverride?.trim().orEmpty().ifBlank { "Video $videoId" }
        val finalCategory = category.ifBlank { SavedVideo.DEFAULT_CATEGORY }
        dialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = false
        dialog?.getButton(AlertDialog.BUTTON_NEUTRAL)?.isEnabled = false

        viewLifecycleOwner.lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                dao.insertCategory(Category(finalCategory))
                dao.insert(
                    SavedVideo(
                        videoId = videoId,
                        title = title,
                        url = YouTubeUtils.canonicalVideoUrl(videoId),
                        category = finalCategory
                    )
                )
            }
            if (!isAdded) return@launch
            Toast.makeText(requireContext(), R.string.video_saved, Toast.LENGTH_SHORT).show()
            dialog?.dismiss()
        }
    }

    private fun confirmDelete(video: SavedVideo) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_video_title)
            .setMessage(getString(R.string.delete_video_message, video.title))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.remove) { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) { dao.delete(video) }
            }
            .show()
    }

    private fun showChangeCategoryDialog(video: SavedVideo) {
        val ctx = requireContext()
        val categorySpinner = Spinner(ctx).apply { setPadding(24, 16, 24, 8) }
        val newCategoryInput = EditText(ctx).apply {
            hint = getString(R.string.new_category_hint)
            setSingleLine(true)
            setPadding(48, 8, 48, 16)
        }
        val options = mutableListOf(SavedVideo.DEFAULT_CATEGORY).apply {
            addAll(categories.filter { !it.equals(SavedVideo.DEFAULT_CATEGORY, ignoreCase = true) })
            add(getString(R.string.new_category_option))
        }
        categorySpinner.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, options)
        val currentIndex = options.indexOfFirst { it.equals(video.category, ignoreCase = true) }
        if (currentIndex >= 0) categorySpinner.setSelection(currentIndex)
        newCategoryInput.visibility = View.GONE
        categorySpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, v: View?, position: Int, id: Long) {
                val isNew = options[position] == getString(R.string.new_category_option)
                newCategoryInput.visibility = if (isNew) View.VISIBLE else View.GONE
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 0)
            addView(categorySpinner)
            addView(newCategoryInput)
        }

        MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.change_category)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                val selected = categorySpinner.selectedItem?.toString().orEmpty()
                val category = if (selected == getString(R.string.new_category_option)) {
                    newCategoryInput.text?.toString()?.trim().orEmpty().ifBlank { SavedVideo.DEFAULT_CATEGORY }
                } else {
                    selected.ifBlank { SavedVideo.DEFAULT_CATEGORY }
                }
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    dao.insertCategory(Category(category))
                    dao.updateCategory(video.videoId, category)
                }
            }
            .show()
    }

    private fun openPlayer(video: SavedVideo) {
        startActivity(Intent(requireContext(), PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_VIDEO_ID, video.videoId)
            putExtra(PlayerActivity.EXTRA_VIDEO_TITLE, video.title)
        })
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
