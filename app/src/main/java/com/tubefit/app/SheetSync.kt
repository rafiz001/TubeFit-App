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

        // 1) Categories (central, shared for both)
        val categoryNames = mutableListOf<String>()
        try {
            val rows = fetchRows(cfg.categoriesUrl())
            for (row in rows) {
                val name = row.getOrNull(0)?.trim().orEmpty()
                if (name.isNotEmpty()) categoryNames += name
            }
            for (name in categoryNames.distinctBy { it.lowercase() }) {
                categoryDao.insert(Category(name))
            }
        } catch (e: Exception) {
            errors += "Categories: ${e.message ?: "failed"}"
        }

        // 2) Channels
        var channelsAdded = 0
        try {
            val rows = fetchRows(cfg.channelsUrl())
            for (row in rows) {
                val url = row.getOrNull(0)?.trim().orEmpty()
                if (url.isBlank()) continue
                val category = row.getOrNull(1)?.trim().orEmpty().ifBlank { Channel.DEFAULT_CATEGORY }
                // ensure category exists
                categoryDao.insert(Category(category))
                try {
                    val resolved = YouTubeUtils.resolveChannel(url)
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
                        if (rowId != -1L) channelsAdded++
                        else {
                            // Update category for existing channel to reflect sheet
                            channelDao.updateCategory(channelId, category)
                        }
                    } else {
                        errors += "Channel not resolved: $url"
                    }
                } catch (e: Exception) {
                    errors += "Channel $url: ${e.message ?: "failed"}"
                }
            }
        } catch (e: Exception) {
            errors += "Channels: ${e.message ?: "failed"}"
        }

        // 3) Saved videos
        // Supported layouts:
        //  - [url, category]                (legacy)
        //  - [url, title, category]         (current: title optional)
        var videosAdded = 0
        try {
            val rows = fetchRows(cfg.savedVideosUrl())
            for (row in rows) {
                val url = row.getOrNull(0)?.trim().orEmpty()
                if (url.isBlank()) continue

                val col1 = row.getOrNull(1)?.trim().orEmpty()
                val col2 = row.getOrNull(2)?.trim().orEmpty()
                val (titleFromSheet, category) = if (col2.isNotBlank() || looksLikeCategoryHeaderless(col1, col2, row)) {
                    // 3-column form: [url, title(optional), category]
                    col1 to col2.ifBlank { SavedVideo.DEFAULT_CATEGORY }
                } else {
                    // legacy 2-column form: [url, category]
                    "" to col1.ifBlank { SavedVideo.DEFAULT_CATEGORY }
                }

                categoryDao.insert(Category(category))
                val videoId = YouTubeUtils.extractVideoId(url)
                if (videoId.isNullOrBlank()) {
                    errors += "Invalid video URL: $url"
                    continue
                }
                val title = titleFromSheet.ifBlank { "Video $videoId" }
                val rowId = videoDao.insert(
                    SavedVideo(
                        videoId = videoId,
                        title = title,
                        url = YouTubeUtils.canonicalVideoUrl(videoId),
                        category = category
                    )
                )
                if (rowId != -1L) {
                    videosAdded++
                } else {
                    // Existing row: update category; update title only when sheet provides one.
                    videoDao.updateCategory(videoId, category)
                    if (titleFromSheet.isNotBlank()) {
                        videoDao.updateTitle(videoId, titleFromSheet)
                    }
                }
            }
        } catch (e: Exception) {
            errors += "Videos: ${e.message ?: "failed"}"
        }

        SyncResult(
            categories = categoryNames.distinctBy { it.lowercase() }.size,
            channels = channelsAdded,
            videos = videosAdded,
            errors = errors
        )
    }

    /**
     * Heuristic for 3-column rows where title is blank but category is present.
     * If there is a 3rd cell at all, treat as [url,title,category].
     */
    private fun looksLikeCategoryHeaderless(col1: String, col2: String, row: List<String>): Boolean {
        return row.size >= 3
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
