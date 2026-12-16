package com.tubefit.app

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySavedVideosBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        adapter = SavedVideoAdapter(
            onClick = { video -> openPlayer(video) },
            onDelete = { video -> confirmDelete(video) }
        )
        binding.savedVideoList.layoutManager = LinearLayoutManager(this)
        binding.savedVideoList.adapter = adapter

        binding.fabAdd.setOnClickListener { showAddDialog() }

        lifecycleScope.launch {
            dao.observeAll().collect { videos ->
                adapter.submitList(videos)
                binding.emptyView.visibility =
                    if (videos.isEmpty()) View.VISIBLE else View.GONE
            }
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
        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 0)
            addView(linkInput)
            addView(titleInput)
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
                val button = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                button.isEnabled = false

                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        dao.insert(
                            SavedVideo(
                                videoId = videoId,
                                title = title,
                                url = YouTubeUtils.canonicalVideoUrl(videoId)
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

    private fun openPlayer(video: SavedVideo) {
        startActivity(Intent(this, PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_VIDEO_ID, video.videoId)
            putExtra(PlayerActivity.EXTRA_VIDEO_TITLE, video.title)
        })
    }
}
