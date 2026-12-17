package com.tubefit.app

import android.content.Intent
import android.os.Bundle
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
import com.tubefit.app.databinding.FragmentChannelsBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChannelsFragment : Fragment() {

    private var _binding: FragmentChannelsBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: ChannelAdapter
    private val dao by lazy { AppDatabase.get(requireContext()).channelDao() }
    private var categories: List<String> = emptyList()

    private val qrScanLauncher = registerForActivityResult(ScanContract()) { result ->
        val contents = result.contents?.trim().orEmpty()
        if (contents.isNotEmpty()) {
            addChannelFromInput(contents, category = Channel.DEFAULT_CATEGORY, dialog = null)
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
            onDelete = { channel -> confirmDelete(channel) },
            onEditCategory = { channel -> showChangeCategoryDialog(channel) }
        )
        binding.channelList.layoutManager = LinearLayoutManager(requireContext())
        binding.channelList.adapter = adapter

        binding.swipeRefresh.setOnRefreshListener {
            binding.swipeRefresh.isRefreshing = false
            if (binding.progress.visibility != View.VISIBLE) syncFromSheet()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            dao.observeAll().collect { channels ->
                adapter.submitList(ChannelAdapter.buildItems(channels))
                binding.emptyView.visibility =
                    if (channels.isEmpty()) View.VISIBLE else View.GONE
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
        val input = EditText(ctx).apply {
            hint = getString(R.string.channel_hint)
            setSingleLine(true)
            setPadding(48, 24, 48, 16)
        }
        val categoryLabel = TextView(ctx).apply {
            text = getString(R.string.category_label)
            setPadding(48, 8, 48, 0)
        }
        val categorySpinner = Spinner(ctx).apply {
            setPadding(24, 8, 24, 8)
        }
        val newCategoryInput = EditText(ctx).apply {
            hint = getString(R.string.new_category_hint)
            setSingleLine(true)
            setPadding(48, 8, 48, 16)
        }
        val options = mutableListOf(Channel.DEFAULT_CATEGORY).apply {
            addAll(categories.filter { !it.equals(Channel.DEFAULT_CATEGORY, ignoreCase = true) })
            add(getString(R.string.new_category_option))
        }
        categorySpinner.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, options)

        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 0)
            addView(input)
            addView(categoryLabel)
            addView(categorySpinner)
            addView(newCategoryInput)
        }
        newCategoryInput.visibility = View.GONE
        categorySpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, v: View?, position: Int, id: Long) {
                val isNew = options[position] == getString(R.string.new_category_option)
                newCategoryInput.visibility = if (isNew) View.VISIBLE else View.GONE
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

        val dialog = MaterialAlertDialogBuilder(ctx)
            .setTitle(R.string.add_channel)
            .setView(container)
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
                val selected = categorySpinner.selectedItem?.toString().orEmpty()
                val category = if (selected == getString(R.string.new_category_option)) {
                    newCategoryInput.text?.toString()?.trim().orEmpty()
                        .ifBlank { Channel.DEFAULT_CATEGORY }
                } else {
                    selected.ifBlank { Channel.DEFAULT_CATEGORY }
                }
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).isEnabled = false
                addChannelFromInput(value, category, dialog)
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

    private fun addChannelFromInput(input: String, category: String, dialog: AlertDialog?) {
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
                url = "https://www.youtube.com/channel/$channelId",
                category = category.ifBlank { Channel.DEFAULT_CATEGORY }
            )
            val rowId = withContext(Dispatchers.IO) {
                val d = dao
                d.insertCategory(Category(channel.category))
                d.insert(channel)
            }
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

    private fun showChangeCategoryDialog(channel: Channel) {
        val ctx = requireContext()
        val categorySpinner = Spinner(ctx).apply { setPadding(24, 16, 24, 8) }
        val newCategoryInput = EditText(ctx).apply {
            hint = getString(R.string.new_category_hint)
            setSingleLine(true)
            setPadding(48, 8, 48, 16)
        }
        val options = mutableListOf(Channel.DEFAULT_CATEGORY).apply {
            addAll(categories.filter { !it.equals(Channel.DEFAULT_CATEGORY, ignoreCase = true) })
            add(getString(R.string.new_category_option))
        }
        categorySpinner.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, options)
        val currentIndex = options.indexOfFirst { it.equals(channel.category, ignoreCase = true) }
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
                    newCategoryInput.text?.toString()?.trim().orEmpty().ifBlank { Channel.DEFAULT_CATEGORY }
                } else {
                    selected.ifBlank { Channel.DEFAULT_CATEGORY }
                }
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    dao.insertCategory(Category(category))
                    dao.updateCategory(channel.channelId, category)
                }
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
