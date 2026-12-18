package com.tubefit.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.tubefit.app.databinding.ActivityChannelVideosBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChannelVideosActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_CHANNEL_ID = "channel_id"
        const val EXTRA_CHANNEL_NAME = "channel_name"
    }

    private lateinit var binding: ActivityChannelVideosBinding
    private lateinit var adapter: VideoAdapter
    private var channelId: String = ""
    private var channelName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityChannelVideosBinding.inflate(layoutInflater)
        setContentView(binding.root)

        channelId = intent.getStringExtra(EXTRA_CHANNEL_ID).orEmpty()
        channelName = intent.getStringExtra(EXTRA_CHANNEL_NAME).orEmpty()

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = channelName.ifBlank { getString(R.string.recent_videos) }
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        applyInsets()

        adapter = VideoAdapter { video -> openPlayer(video) }
        binding.videoList.layoutManager = LinearLayoutManager(this)
        binding.videoList.adapter = adapter

        binding.swipeRefresh.setOnRefreshListener {
            binding.swipeRefresh.isRefreshing = false
            if (binding.progress.visibility != View.VISIBLE) loadVideos()
        }

        if (channelId.isBlank()) {
            Toast.makeText(this, R.string.error_loading_feed, Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        loadVideos()
    }

    private fun applyInsets() {
        val initialTop = binding.toolbar.paddingTop
        ViewCompat.setOnApplyWindowInsetsListener(binding.toolbar) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.updatePadding(top = initialTop + bars.top)
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun loadVideos() {
        binding.emptyView.visibility = View.GONE
        if (!binding.swipeRefresh.isRefreshing) binding.progress.visibility = View.VISIBLE

        lifecycleScope.launch {
            val videos = withContext(Dispatchers.IO) {
                try {
                    YouTubeUtils.fetchVideos(channelId)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            binding.progress.visibility = View.GONE
            binding.swipeRefresh.isRefreshing = false
            adapter.submitList(videos)
            binding.emptyView.visibility = if (videos.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun openPlayer(video: Video) {
        val intent = Intent(this, PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_VIDEO_ID, video.id)
            putExtra(PlayerActivity.EXTRA_VIDEO_TITLE, video.title)
        }
        startActivity(intent)
    }
}
