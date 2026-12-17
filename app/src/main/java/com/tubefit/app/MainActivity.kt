package com.tubefit.app

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.EditText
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
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showCreateCategoryDialog() {
        val isChannel = activeTag == TAG_CHANNELS
        val input = EditText(this).apply {
            hint = getString(R.string.category_name_hint)
            setSingleLine(true)
            setPadding(48, 32, 48, 16)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(if (isChannel) R.string.new_channel_category else R.string.new_saved_category)
            .setView(input)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.create) { _, _ ->
                val name = input.text?.toString()?.trim().orEmpty()
                if (name.isBlank()) return@setPositiveButton
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        val db = AppDatabase.get(this@MainActivity)
                        if (isChannel) db.channelDao().insertCategory(ChannelCategory(name))
                        else db.savedVideoDao().insertCategory(SavedVideoCategory(name))
                    }
                    Toast.makeText(this@MainActivity, R.string.category_created, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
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
