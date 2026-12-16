package com.tubefit.app

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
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

    private val qrScanLauncher = registerForActivityResult(ScanContract()) { result ->
        val contents = result.contents?.trim().orEmpty()
        if (contents.isNotEmpty()) {
            saveVideoFromInput(contents, titleOverride = null, dialog = null)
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
            onDelete = { video -> confirmDelete(video) }
        )
        binding.savedVideoList.layoutManager = LinearLayoutManager(requireContext())
        binding.savedVideoList.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            dao.observeAll().collect { videos ->
                adapter.submitList(videos)
                binding.emptyView.visibility =
                    if (videos.isEmpty()) View.VISIBLE else View.GONE
            }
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
        val fields = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 0)
            addView(linkInput)
            addView(titleInput)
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
                saveVideoFromInput(raw, titleOverride = title, dialog = dialog)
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

    private fun saveVideoFromInput(raw: String, titleOverride: String?, dialog: AlertDialog?) {
        val videoId = YouTubeUtils.extractVideoId(raw)
        if (videoId.isNullOrBlank()) {
            if (dialog != null) {
                // Show inline error when dialog is present
                // (The link field is the first EditText in the dialog view; safest to toast + keep dialog)
                Toast.makeText(requireContext(), R.string.invalid_youtube_url, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(requireContext(), R.string.invalid_youtube_url, Toast.LENGTH_SHORT).show()
            }
            return
        }

        val title = titleOverride?.trim().orEmpty().ifBlank { "Video $videoId" }
        dialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = false
        dialog?.getButton(AlertDialog.BUTTON_NEUTRAL)?.isEnabled = false

        viewLifecycleOwner.lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                dao.insert(
                    SavedVideo(
                        videoId = videoId,
                        title = title,
                        url = YouTubeUtils.canonicalVideoUrl(videoId)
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
