package com.tubefit.app

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.tubefit.app.databinding.ActivitySavedVideosBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SavedVideosActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySavedVideosBinding
    private lateinit var adapter: SavedVideoAdapter
    private val dao by lazy { AppDatabase.get(this).savedVideoDao() }
    private var categories: List<String> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySavedVideosBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        adapter = SavedVideoAdapter(
            onClick = { video -> openPlayer(video) },
            onDelete = { video -> confirmDelete(video) },
            onEditCategory = { video -> showChangeCategoryDialog(video) }
        )
        binding.savedVideoList.layoutManager = LinearLayoutManager(this)
        binding.savedVideoList.adapter = adapter

        binding.fabAdd.setOnClickListener { showAddDialog() }

        lifecycleScope.launch {
            dao.observeAll().collect { videos ->
                adapter.submitList(SavedVideoAdapter.buildItems(videos))
                binding.emptyView.visibility =
                    if (videos.isEmpty()) View.VISIBLE else View.GONE
            }
        }
        lifecycleScope.launch {
            dao.observeCategories().collect { categories = it }
        }
    }

    private fun showAddDialog() {
        val linkInput = EditText(this).apply {
            hint = getString(R.string.saved_video_hint)
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setPadding(48, 24, 48, 16)
        }
        val titleInput = EditText(this).apply {
            hint = getString(R.string.saved_video_title_hint)
            setSingleLine(true)
            setPadding(48, 8, 48, 16)
        }
        val categoryLabel = TextView(this).apply {
            text = getString(R.string.category_label)
            setPadding(48, 8, 48, 0)
        }
        val categorySpinner = Spinner(this).apply { setPadding(24, 8, 24, 8) }
        val newCategoryInput = EditText(this).apply {
            hint = getString(R.string.new_category_hint)
            setSingleLine(true)
            setPadding(48, 8, 48, 16)
        }
        val options = mutableListOf(SavedVideo.DEFAULT_CATEGORY).apply {
            addAll(categories.filter { !it.equals(SavedVideo.DEFAULT_CATEGORY, ignoreCase = true) })
            add(getString(R.string.new_category_option))
        }
        categorySpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, options)
        newCategoryInput.visibility = View.GONE
        categorySpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, v: View?, position: Int, id: Long) {
                val isNew = options[position] == getString(R.string.new_category_option)
                newCategoryInput.visibility = if (isNew) View.VISIBLE else View.GONE
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }
        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 0)
            addView(linkInput)
            addView(titleInput)
            addView(categoryLabel)
            addView(categorySpinner)
            addView(newCategoryInput)
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.add_saved_video)
            .setView(fields)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.add, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val raw = linkInput.text?.toString()?.trim().orEmpty()
                val videoId = YouTubeUtils.extractVideoId(raw)
                if (videoId.isNullOrBlank()) {
                    linkInput.error = getString(R.string.invalid_youtube_url)
                    return@setOnClickListener
                }

                val title = titleInput.text?.toString()?.trim().orEmpty()
                    .ifBlank { "Video $videoId" }
                val selected = categorySpinner.selectedItem?.toString().orEmpty()
                val category = if (selected == getString(R.string.new_category_option)) {
                    newCategoryInput.text?.toString()?.trim().orEmpty().ifBlank { SavedVideo.DEFAULT_CATEGORY }
                } else {
                    selected.ifBlank { SavedVideo.DEFAULT_CATEGORY }
                }
                val button = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                button.isEnabled = false

                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        dao.insertCategory(SavedVideoCategory(category))
                        dao.insert(
                            SavedVideo(
                                videoId = videoId,
                                title = title,
                                url = YouTubeUtils.canonicalVideoUrl(videoId),
                                category = category
                            )
                        )
                    }
                    Toast.makeText(
                        this@SavedVideosActivity,
                        R.string.video_saved,
                        Toast.LENGTH_SHORT
                    ).show()
                    dialog.dismiss()
                }
            }
        }
        dialog.show()
    }

    private fun confirmDelete(video: SavedVideo) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_video_title)
            .setMessage(getString(R.string.delete_video_message, video.title))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.remove) { _, _ ->
                lifecycleScope.launch(Dispatchers.IO) { dao.delete(video) }
            }
            .show()
    }

    private fun showChangeCategoryDialog(video: SavedVideo) {
        val categorySpinner = Spinner(this).apply { setPadding(24, 16, 24, 8) }
        val newCategoryInput = EditText(this).apply {
            hint = getString(R.string.new_category_hint)
            setSingleLine(true)
            setPadding(48, 8, 48, 16)
        }
        val options = mutableListOf(SavedVideo.DEFAULT_CATEGORY).apply {
            addAll(categories.filter { !it.equals(SavedVideo.DEFAULT_CATEGORY, ignoreCase = true) })
            add(getString(R.string.new_category_option))
        }
        categorySpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, options)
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
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 0)
            addView(categorySpinner)
            addView(newCategoryInput)
        }

        MaterialAlertDialogBuilder(this)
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
                lifecycleScope.launch(Dispatchers.IO) {
                    dao.insertCategory(SavedVideoCategory(category))
                    dao.updateCategory(video.videoId, category)
                }
            }
            .show()
    }

    private fun openPlayer(video: SavedVideo) {
        startActivity(Intent(this, PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_VIDEO_ID, video.videoId)
            putExtra(PlayerActivity.EXTRA_VIDEO_TITLE, video.title)
        })
    }
}
