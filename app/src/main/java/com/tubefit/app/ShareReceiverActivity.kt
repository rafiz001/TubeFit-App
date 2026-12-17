package com.tubefit.app

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Share-sheet target for text/links from other apps.
 * Saves the shared YouTube link to manual videos, then opens it in the embedded player.
 */
class ShareReceiverActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
        val videoId = YouTubeUtils.extractVideoId(text)
        if (videoId.isNullOrBlank()) {
            Toast.makeText(this, R.string.invalid_youtube_url, Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val title = titleFromSharedText(text, videoId)
        val video = SavedVideo(
            videoId = videoId,
            title = title,
            url = YouTubeUtils.canonicalVideoUrl(videoId),
            category = SavedVideo.DEFAULT_CATEGORY
        )

        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                AppDatabase.get(this@ShareReceiverActivity).savedVideoDao().insert(video)
            }
            Toast.makeText(
                this@ShareReceiverActivity,
                R.string.shared_video_saved,
                Toast.LENGTH_SHORT
            ).show()

            startActivity(Intent(this@ShareReceiverActivity, PlayerActivity::class.java).apply {
                putExtra(PlayerActivity.EXTRA_VIDEO_ID, videoId)
                putExtra(PlayerActivity.EXTRA_VIDEO_TITLE, title)
            })
            finish()
        }
    }

    private fun titleFromSharedText(text: String, videoId: String): String {
        val withoutLinks = Regex("""https?://[^\s]+""").replace(text, " ")
        val cleaned = withoutLinks
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('"', '\'', '“', '”')
            .trim()
        return if (cleaned.isEmpty()) "Video $videoId" else cleaned.take(120)
    }
}
