package com.tubefit.app

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.tubefit.app.databinding.ActivityMainBinding
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var activeTag: String = TAG_SAVED

    private val qrScanLauncher = registerForActivityResult(ScanContract()) { result ->
        val contents = result.contents?.trim().orEmpty()
        if (contents.isNotEmpty()) {
            applyScannedSheetUrl(contents)
        }
    }

    companion object {
        private const val TAG_CHANNELS = "channels"
        private const val TAG_SAVED = "saved"
        private const val STATE_ACTIVE_TAG = "active_tag"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        applyInsets()

        activeTag = savedInstanceState?.getString(STATE_ACTIVE_TAG) ?: TAG_SAVED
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
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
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

    private fun showSheetSettingsDialog() {
        val cfg = SheetConfig.load(this)

        val urlInput = EditText(this).apply {
            hint = getString(R.string.sheet_url_hint)
            setSingleLine(true)
            setText(cfg.sheetUrl())
            setPadding(48, 24, 48, 16)
        }

        val note = TextView(this).apply {
            setText(R.string.sheet_sync_only_note)
            setPadding(48, 8, 48, 8)
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 0)
            addView(note)
            addView(urlInput)
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.sheet_settings)
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(R.string.scan_qr, null)
            .setPositiveButton(R.string.save) { _, _ ->
                val url = urlInput.text?.toString()?.trim().orEmpty()
                val sheetId = SheetConfig.extractSheetId(url) ?: cfg.sheetId
                SheetConfig.save(this, SheetConfig(sheetId = sheetId))
                Toast.makeText(this, R.string.sheet_settings_saved, Toast.LENGTH_SHORT).show()
            }
            .create()

        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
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
            setPrompt(getString(R.string.scan_sheet_qr_prompt))
            setBeepEnabled(true)
            setCameraId(0)
            setOrientationLocked(true)
        }
        qrScanLauncher.launch(options)
    }

    private fun applyScannedSheetUrl(contents: String) {
        val sheetId = SheetConfig.extractSheetId(contents)
        if (sheetId.isNullOrBlank()) {
            Toast.makeText(this, R.string.invalid_sheet_qr, Toast.LENGTH_LONG).show()
            return
        }
        SheetConfig.save(this, SheetConfig(sheetId = sheetId))
        Toast.makeText(this, R.string.sheet_settings_saved, Toast.LENGTH_SHORT).show()
        syncFromSheet()
    }

    private fun syncFromSheet() {
        binding.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            val result = try {
                SheetSync.sync(this@MainActivity)
            } catch (e: Exception) {
                SheetSync.SyncResult(0, 0, 0, listOf(e.message ?: "Sync failed"))
            }
            binding.progress.visibility = View.GONE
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

    private fun applyInsets() {
        val initialAppBarPaddingTop = binding.appBar.paddingTop
        val initialBottomNavPaddingBottom = binding.bottomNav.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.appBar) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.updatePadding(top = initialAppBarPaddingTop + bars.top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNav) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.updatePadding(bottom = initialBottomNavPaddingBottom + bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)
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
        binding.toolbar.title = getString(R.string.app_name)
    }

    private fun currentChannelsFragment(): ChannelsFragment? =
        supportFragmentManager.findFragmentByTag(TAG_CHANNELS) as? ChannelsFragment

    private fun currentSavedFragment(): SavedVideosFragment? =
        supportFragmentManager.findFragmentByTag(TAG_SAVED) as? SavedVideosFragment
}
