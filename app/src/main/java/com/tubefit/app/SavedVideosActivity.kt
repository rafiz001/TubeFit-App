package com.tubefit.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.tubefit.app.databinding.ActivitySavedVideosBinding
import kotlinx.coroutines.launch

class SavedVideosActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySavedVideosBinding
    private lateinit var adapter: SavedVideoAdapter
    private val dao by lazy { AppDatabase.get(this).savedVideoDao() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivitySavedVideosBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        applyInsets()

        adapter = SavedVideoAdapter(onClick = { video -> openPlayer(video) })
        binding.savedVideoList.layoutManager = LinearLayoutManager(this)
        binding.savedVideoList.adapter = adapter

        lifecycleScope.launch {
            dao.observeAll().collect { videos ->
                adapter.submitList(videos)
                binding.emptyView.visibility =
                    if (videos.isEmpty()) View.VISIBLE else View.GONE
            }
        }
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

    private fun openPlayer(video: SavedVideo) {
        startActivity(Intent(this, PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_VIDEO_ID, video.videoId)
            putExtra(PlayerActivity.EXTRA_VIDEO_TITLE, video.title)
        })
    }
}
