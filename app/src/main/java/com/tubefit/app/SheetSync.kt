package com.tubefit.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

object SheetSync {

    data class SyncResult(
        val categories: Int,
        val channels: Int,
        val videos: Int,
        val errors: List<String> = emptyList()
    )

    suspend fun sync(context: Context): SyncResult = withContext(Dispatchers.IO) {
        val cfg = SheetConfig.load(context)
        if (!cfg.isValid()) {
            return@withContext SyncResult(0, 0, 0, listOf("Sheet ID not configured"))
        }
        val db = AppDatabase.get(context)
        val channelDao = db.channelDao()
        val videoDao = db.savedVideoDao()
        val categoryDao = db.categoryDao()
        val errors = mutableListOf<String>()

        val categories = linkedSetOf<String>()
        var channelsAdded = 0
        var videosAdded = 0

        try {
            val rows = fetchRows(cfg.gvizUrl())
            for (row in rows) {
                val channelUrl = row.getOrNull(0)?.trim().orEmpty()
                val channelCategory = row.getOrNull(1)?.trim().orEmpty()
                val videoUrl = row.getOrNull(4)?.trim().orEmpty()
                val videoTitle = row.getOrNull(5)?.trim().orEmpty()
                val videoCategory = row.getOrNull(6)?.trim().orEmpty()

                // Channels section (columns A:B): [URL, Category]
                if (channelUrl.isNotBlank() && !isHeaderValue(channelUrl, "url", "channels", "channel")) {
                    val category = channelCategory.ifBlank { Channel.DEFAULT_CATEGORY }
                    categories += category
                    categoryDao.insert(Category(category))
                    try {
                        val resolved = YouTubeUtils.resolveChannel(channelUrl)
                        if (resolved != null) {
                            val (channelId, name) = resolved
                            val rowId = channelDao.insert(
                                Channel(
                                    channelId = channelId,
                                    name = name,
                                    url = "https://www.youtube.com/channel/$channelId",
                                    category = category
                                )
                            )
                            if (rowId != -1L) channelsAdded++ else channelDao.updateCategory(channelId, category)
                        } else {
                            errors += "Channel not resolved: $channelUrl"
                        }
                    } catch (e: Exception) {
                        errors += "Channel $channelUrl: ${e.message ?: "failed"}"
                    }
                }

                // Videos section (columns E:G): [URL, Name, Category]
                if (videoUrl.isNotBlank() && !isHeaderValue(videoUrl, "url", "videos", "video")) {
                    val category = videoCategory.ifBlank { SavedVideo.DEFAULT_CATEGORY }
                    categories += category
                    categoryDao.insert(Category(category))

                    val videoId = YouTubeUtils.extractVideoId(videoUrl)
                    if (videoId.isNullOrBlank()) {
                        errors += "Invalid video URL: $videoUrl"
                    } else {
                        val title = if (isHeaderValue(videoTitle, "name", "title")) "" else videoTitle
                        val finalTitle = title.ifBlank { "Video $videoId" }
                        val rowId = videoDao.insert(
                            SavedVideo(
                                videoId = videoId,
                                title = finalTitle,
                                url = YouTubeUtils.canonicalVideoUrl(videoId),
                                category = category
                            )
                        )
                        if (rowId != -1L) {
                            videosAdded++
                        } else {
                            // Existing row: keep sheet as source of truth for category/title.
                            videoDao.updateCategory(videoId, category)
                            if (title.isNotBlank()) {
                                videoDao.updateTitle(videoId, title)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            errors += "Sheet: ${e.message ?: "failed"}"
        }

        SyncResult(
            categories = categories.count { it.isNotBlank() },
            channels = channelsAdded,
            videos = videosAdded,
            errors = errors
        )
    }

    private fun isHeaderValue(value: String, vararg headers: String): Boolean {
        val v = value.trim().lowercase()
        return headers.any { it == v }
    }

    /**
     * Fetches a gviz JSON sheet and returns rows as lists of string cell values.
     * Uses the public gviz endpoint (no official Sheets API).
     */
    private fun fetchRows(url: String): List<List<String>> {
        val body = YouTubeUtils.fetchString(url) ?: throw IllegalStateException("Network error")
        val json = extractJson(body)
        val root = JSONObject(json)
        val status = root.optString("status")
        if (status != "ok") {
            val msg = root.optJSONArray("errors")?.optJSONObject(0)?.optString("detailed_message")
                ?: root.optString("status", "error")
            throw IllegalStateException(msg)
        }
        val table = root.getJSONObject("table")
        val rowsJson = table.optJSONArray("rows") ?: return emptyList()
        val out = mutableListOf<List<String>>()
        for (i in 0 until rowsJson.length()) {
            val rowObj = rowsJson.optJSONObject(i) ?: continue
            val cArr = rowObj.optJSONArray("c") ?: continue
            val cells = mutableListOf<String>()
            for (j in 0 until cArr.length()) {
                val cell = cArr.optJSONObject(j)
                val v = cell?.opt("v")
                val s = when (v) {
                    null, JSONObject.NULL -> ""
                    is Number -> {
                        // gid-like numbers should not become 1.23E...; but our gids/names are strings.
                        val asLong = v.toLong()
                        if (v.toDouble() == asLong.toDouble()) asLong.toString() else v.toString()
                    }
                    else -> v.toString()
                }
                cells += s
            }
            // Skip completely empty rows
            if (cells.any { it.isNotBlank() }) out += cells
        }
        return out
    }

    /**
     * gviz returns:  /*O_o*/\ngoogle.visualization.Query.setResponse({...});
     * Extract the JSON object inside.
     */
    private fun extractJson(body: String): String {
        val start = body.indexOf('{')
        val end = body.lastIndexOf('}')
        if (start < 0 || end <= start) throw IllegalStateException("Invalid sheet response")
        return body.substring(start, end + 1)
    }
}
