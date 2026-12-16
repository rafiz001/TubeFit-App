package com.tubefit.app

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.tubefit.app.databinding.FragmentChannelsBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChannelsFragment : Fragment() {

    private var _binding: FragmentChannelsBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: ChannelAdapter
    private val dao by lazy { AppDatabase.get(requireContext()).channelDao() }

    private val qrScanLauncher = registerForActivityResult(ScanContract()) { result ->
        val contents = result.contents?.trim().orEmpty()
        if (contents.isNotEmpty()) {
            addChannelFromInput(contents, dialog = null)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentChannelsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = ChannelAdapter(
            onClick = { channel -> openChannel(channel) },
            onDelete = { channel -> confirmDelete(channel) }
        )
        binding.channelList.layoutManager = LinearLayoutManager(requireContext())
        binding.channelList.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            dao.observeAll().collect { channels ->
                adapter.submitList(channels)
                binding.emptyView.visibility =
                    if (channels.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    fun showAddDialog() {
        val ctx = requireContext()
        val input = EditText(ctx).apply {
            hint = getString(R.string.channel_hint)
            setSingleLine(true)
            setPadding(48, 32, 48, 16)
        }

        val dialog = MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.add_channel)
            .setView(input)
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(R.string.scan_qr, null)
            .setPositiveButton(R.string.add, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value = input.text?.toString()?.trim().orEmpty()
                if (value.isEmpty()) {
                    input.error = getString(R.string.channel_hint)
                    return@setOnClickListener
                }
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).isEnabled = false
                addChannelFromInput(value, dialog)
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
            setPrompt(getString(R.string.scan_channel_qr_prompt))
            setBeepEnabled(true)
            setCameraId(0)
            setOrientationLocked(true)
        }
        qrScanLauncher.launch(options)
    }

    private fun addChannelFromInput(input: String, dialog: AlertDialog?) {
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    YouTubeUtils.resolveChannel(input)
                } catch (_: Exception) {
                    null
                }
            }

            if (!isAdded) return@launch
            if (result == null) {
                Toast.makeText(requireContext(), R.string.error_resolving_channel, Toast.LENGTH_LONG).show()
                dialog?.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = true
                dialog?.getButton(AlertDialog.BUTTON_NEUTRAL)?.isEnabled = true
                return@launch
            }

            val (channelId, name) = result
            val channel = Channel(
                channelId = channelId,
                name = name,
                url = "https://www.youtube.com/channel/$channelId"
            )
            val rowId = withContext(Dispatchers.IO) { dao.insert(channel) }
            if (rowId == -1L) {
                Toast.makeText(requireContext(), R.string.channel_exists, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(requireContext(), R.string.channel_added, Toast.LENGTH_SHORT).show()
            }
            dialog?.dismiss()
        }
    }

    private fun confirmDelete(channel: Channel) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_channel_title)
            .setMessage(getString(R.string.delete_channel_message, channel.name))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.remove) { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) { dao.delete(channel) }
            }
            .show()
    }

    private fun openChannel(channel: Channel) {
        val intent = Intent(requireContext(), ChannelVideosActivity::class.java).apply {
            putExtra(ChannelVideosActivity.EXTRA_CHANNEL_ID, channel.channelId)
            putExtra(ChannelVideosActivity.EXTRA_CHANNEL_NAME, channel.name)
        }
        startActivity(intent)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
