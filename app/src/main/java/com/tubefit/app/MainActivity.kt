package com.tubefit.app

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.tubefit.app.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var activeTag: String = TAG_CHANNELS

    companion object {
        private const val TAG_CHANNELS = "channels"
        private const val TAG_SAVED = "saved"
        private const val STATE_ACTIVE_TAG = "active_tag"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        activeTag = savedInstanceState?.getString(STATE_ACTIVE_TAG) ?: TAG_CHANNELS
        setupFragments(activeTag)
        syncUiFor(activeTag)

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_channels -> {
                    showFragment(TAG_CHANNELS)
                    true
                }
                R.id.nav_saved -> {
                    showFragment(TAG_SAVED)
                    true
                }
                else -> false
            }
        }

        binding.bottomNav.setOnItemReselectedListener { /* no-op */ }

        binding.fabAdd.setOnClickListener {
            when (activeTag) {
                TAG_SAVED -> currentSavedFragment()?.showAddDialog()
                else -> currentChannelsFragment()?.showAddDialog()
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_new_category -> {
                showCreateCategoryDialog()
                true
            }
            R.id.action_sync_sheet -> {
                syncFromSheet()
                true
            }
            R.id.action_sheet_settings -> {
                showSheetSettingsDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showCreateCategoryDialog() {
        val input = EditText(this).apply {
            hint = getString(R.string.category_name_hint)
            setSingleLine(true)
            setPadding(48, 32, 48, 16)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.new_category)
            .setView(input)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.create) { _, _ ->
                val name = input.text?.toString()?.trim().orEmpty()
                if (name.isBlank()) return@setPositiveButton
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        AppDatabase.get(this@MainActivity).categoryDao().insert(Category(name))
                    }
                    Toast.makeText(this@MainActivity, R.string.category_created, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun showSheetSettingsDialog() {
        val cfg = SheetConfig.load(this)

        val urlInput = EditText(this).apply {
            hint = getString(R.string.sheet_url_hint)
            setSingleLine(true)
            setText(SheetConfig.DEFAULT_SHEET_URL.replace(SheetConfig.DEFAULT_SHEET_ID, cfg.sheetId))
            setPadding(48, 24, 48, 16)
        }
        val categoriesGidInput = EditText(this).apply {
            hint = getString(R.string.categories_gid_hint)
            setSingleLine(true)
            setText(cfg.categoriesGid)
            setPadding(48, 8, 48, 8)
        }
        val channelsGidInput = EditText(this).apply {
            hint = getString(R.string.channels_gid_hint)
            setSingleLine(true)
            setText(cfg.channelsGid)
            setPadding(48, 8, 48, 8)
        }
        val savedGidInput = EditText(this).apply {
            hint = getString(R.string.saved_videos_gid_hint)
            setSingleLine(true)
            setText(cfg.savedVideosGid)
            setPadding(48, 8, 48, 16)
        }

        fun label(textRes: Int) = TextView(this).apply {
            setText(textRes)
            setPadding(48, 8, 48, 0)
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 0)
            addView(label(R.string.sheet_url_label))
            addView(urlInput)
            addView(label(R.string.categories_gid_label))
            addView(categoriesGidInput)
            addView(label(R.string.channels_gid_label))
            addView(channelsGidInput)
            addView(label(R.string.saved_videos_gid_label))
            addView(savedGidInput)
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.sheet_settings)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save) { _, _ ->
                val url = urlInput.text?.toString()?.trim().orEmpty()
                val sheetId = SheetConfig.extractSheetId(url) ?: cfg.sheetId
                val categoriesGid = categoriesGidInput.text?.toString()?.trim().orEmpty().ifBlank { SheetConfig.DEFAULT_CATEGORIES_GID }
                val channelsGid = channelsGidInput.text?.toString()?.trim().orEmpty().ifBlank { SheetConfig.DEFAULT_CHANNELS_GID }
                val savedGid = savedGidInput.text?.toString()?.trim().orEmpty().ifBlank { SheetConfig.DEFAULT_SAVED_VIDEOS_GID }
                // If user pasted a full URL with gid and left category gid default-like, prefer extracted gid for categories only when it makes sense.
                val urlGid = SheetConfig.extractGid(url)
                val finalCategoriesGid = if (categoriesGidInput.text.isNullOrBlank() && urlGid != null) urlGid else categoriesGid
                SheetConfig.save(
                    this,
                    SheetConfig(
                        sheetId = sheetId,
                        categoriesGid = finalCategoriesGid,
                        channelsGid = channelsGid,
                        savedVideosGid = savedGid
                    )
                )
                Toast.makeText(this, R.string.sheet_settings_saved, Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun syncFromSheet() {
        binding.progress.visibility = android.view.View.VISIBLE
        binding.fabAdd.isEnabled = false
        lifecycleScope.launch {
            val result = try {
                SheetSync.sync(this@MainActivity)
            } catch (e: Exception) {
                SheetSync.SyncResult(0, 0, 0, listOf(e.message ?: "Sync failed"))
            }
            binding.progress.visibility = android.view.View.GONE
            binding.fabAdd.isEnabled = true
            val message = if (result.errors.isEmpty()) {
                getString(R.string.sync_complete, result.categories, result.channels, result.videos)
            } else {
                getString(
                    R.string.sync_complete_with_errors,
                    result.categories,
                    result.channels,
                    result.videos,
                    result.errors.take(3).joinToString("\n")
                )
            }
            Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_ACTIVE_TAG, activeTag)
    }

    private fun setupFragments(initialTag: String) {
        val fm = supportFragmentManager
        val existingChannels = fm.findFragmentByTag(TAG_CHANNELS) as? ChannelsFragment
        val existingSaved = fm.findFragmentByTag(TAG_SAVED) as? SavedVideosFragment

        val channels = existingChannels ?: ChannelsFragment()
        val saved = existingSaved ?: SavedVideosFragment()

        val tx = fm.beginTransaction()
        if (existingChannels == null) tx.add(R.id.fragmentContainer, channels, TAG_CHANNELS)
        if (existingSaved == null) tx.add(R.id.fragmentContainer, saved, TAG_SAVED)

        if (initialTag == TAG_SAVED) {
            tx.hide(channels)
            tx.show(saved)
        } else {
            tx.hide(saved)
            tx.show(channels)
        }
        tx.commitNowAllowingStateLoss()

        binding.bottomNav.selectedItemId =
            if (initialTag == TAG_SAVED) R.id.nav_saved else R.id.nav_channels
    }

    private fun showFragment(tag: String) {
        if (tag == activeTag) return
        val fm = supportFragmentManager
        val channels = fm.findFragmentByTag(TAG_CHANNELS) ?: return
        val saved = fm.findFragmentByTag(TAG_SAVED) ?: return
        fm.beginTransaction()
            .hide(if (tag == TAG_SAVED) channels else saved)
            .show(if (tag == TAG_SAVED) saved else channels)
            .commit()
        activeTag = tag
        syncUiFor(tag)
    }

    private fun syncUiFor(tag: String) {
        when (tag) {
            TAG_SAVED -> {
                binding.toolbar.title = getString(R.string.saved_videos)
                binding.fabAdd.contentDescription = getString(R.string.add_saved_video)
            }
            else -> {
                binding.toolbar.title = getString(R.string.app_name)
                binding.fabAdd.contentDescription = getString(R.string.add_channel)
            }
        }
    }

    private fun currentChannelsFragment(): ChannelsFragment? =
        supportFragmentManager.findFragmentByTag(TAG_CHANNELS) as? ChannelsFragment

    private fun currentSavedFragment(): SavedVideosFragment? =
        supportFragmentManager.findFragmentByTag(TAG_SAVED) as? SavedVideosFragment
}
