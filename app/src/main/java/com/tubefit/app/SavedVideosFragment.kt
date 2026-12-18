package com.tubefit.app

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.tubefit.app.databinding.FragmentSavedVideosBinding
import kotlinx.coroutines.launch

class SavedVideosFragment : Fragment() {

    private var _binding: FragmentSavedVideosBinding? = null
    private val binding get() = _binding!!

    private lateinit var categoryAdapter: CategoryGridAdapter
    private lateinit var videoAdapter: SavedVideoAdapter
    private val dao by lazy { AppDatabase.get(requireContext()).savedVideoDao() }

    private var allVideos: List<SavedVideo> = emptyList()
    private var selectedCategory: String? = null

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

        categoryAdapter = CategoryGridAdapter { category ->
            selectedCategory = category.name
            render()
        }
        videoAdapter = SavedVideoAdapter(onClick = { video -> openPlayer(video) })

        binding.backToCategoriesButton.setOnClickListener {
            selectedCategory = null
            render()
        }

        binding.swipeRefresh.setOnRefreshListener {
            binding.swipeRefresh.isRefreshing = false
            if (binding.progress.visibility != View.VISIBLE) syncFromSheet()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            dao.observeAll().collect { videos ->
                allVideos = videos
                if (selectedCategory != null && videos.none { it.categoryDisplay() == selectedCategory }) {
                    selectedCategory = null
                }
                render()
            }
        }

        render()
    }

    private fun render() {
        val category = selectedCategory
        if (category == null) {
            val summaries = allVideos
                .groupBy { it.categoryDisplay() }
                .map { (name, items) -> CategorySummary(name, items.size) }
                .sortedBy { it.name.lowercase() }

            binding.savedVideoList.layoutManager = GridLayoutManager(requireContext(), 2)
            binding.savedVideoList.adapter = categoryAdapter
            categoryAdapter.submitList(summaries)

            binding.backToCategoriesButton.visibility = View.GONE
            binding.sectionTitle.text = getString(R.string.categories_title)
            binding.emptyView.text = getString(R.string.no_saved_videos)
            binding.emptyView.visibility = if (summaries.isEmpty()) View.VISIBLE else View.GONE
        } else {
            val filtered = allVideos.filter { it.categoryDisplay() == category }
            binding.savedVideoList.layoutManager = LinearLayoutManager(requireContext())
            binding.savedVideoList.adapter = videoAdapter
            videoAdapter.submitList(filtered)

            binding.backToCategoriesButton.visibility = View.VISIBLE
            binding.sectionTitle.text = category
            binding.emptyView.text = getString(R.string.no_saved_videos)
            binding.emptyView.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    fun syncFromSheet() {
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

    private fun openPlayer(video: SavedVideo) {
        startActivity(Intent(requireContext(), PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_VIDEO_ID, video.videoId)
            putExtra(PlayerActivity.EXTRA_VIDEO_TITLE, video.title)
        })
    }

    private fun SavedVideo.categoryDisplay(): String = category.ifBlank { SavedVideo.DEFAULT_CATEGORY }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
