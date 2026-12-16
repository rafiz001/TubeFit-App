package com.tubefit.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.tubefit.app.databinding.ActivityMainBinding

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
