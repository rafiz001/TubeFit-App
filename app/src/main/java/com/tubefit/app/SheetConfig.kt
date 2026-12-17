package com.tubefit.app

import android.content.Context
import android.net.Uri

data class SheetConfig(
    val sheetId: String,
    val categoriesGid: String,
    val channelsGid: String,
    val savedVideosGid: String
) {
    fun isValid(): Boolean = sheetId.isNotBlank()

    fun categoriesUrl(): String = gvizUrl(categoriesGid)
    fun channelsUrl(): String = gvizUrl(channelsGid)
    fun savedVideosUrl(): String = gvizUrl(savedVideosGid)

    private fun gvizUrl(gid: String): String {
        val cleanGid = gid.trim().ifBlank { "0" }
        return "https://docs.google.com/spreadsheets/d/$sheetId/gviz/tq?gid=$cleanGid&headers=1&tqx=out:json"
    }

    companion object {
        private const val PREFS = "sheet_config"
        private const val KEY_SHEET_ID = "sheet_id"
        private const val KEY_CATEGORIES_GID = "categories_gid"
        private const val KEY_CHANNELS_GID = "channels_gid"
        private const val KEY_SAVED_VIDEOS_GID = "saved_videos_gid"

        // Defaults based on the provided testing sheet.
        const val DEFAULT_SHEET_URL =
            "https://docs.google.com/spreadsheets/d/1_2wN6tHFjbP637zE2qUEvELZ2ywPS-1qdfUwf7O84t4/edit?gid=0#gid=0"
        const val DEFAULT_SHEET_ID = "1_2wN6tHFjbP637zE2qUEvELZ2ywPS-1qdfUwf7O84t4"
        const val DEFAULT_CATEGORIES_GID = "0"
        const val DEFAULT_CHANNELS_GID = "532800483"
        const val DEFAULT_SAVED_VIDEOS_GID = "993636027"

        fun load(context: Context): SheetConfig {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return SheetConfig(
                sheetId = p.getString(KEY_SHEET_ID, DEFAULT_SHEET_ID).orEmpty().trim(),
                categoriesGid = p.getString(KEY_CATEGORIES_GID, DEFAULT_CATEGORIES_GID).orEmpty().trim().ifBlank { DEFAULT_CATEGORIES_GID },
                channelsGid = p.getString(KEY_CHANNELS_GID, DEFAULT_CHANNELS_GID).orEmpty().trim().ifBlank { DEFAULT_CHANNELS_GID },
                savedVideosGid = p.getString(KEY_SAVED_VIDEOS_GID, DEFAULT_SAVED_VIDEOS_GID).orEmpty().trim().ifBlank { DEFAULT_SAVED_VIDEOS_GID }
            )
        }

        fun save(context: Context, config: SheetConfig) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_SHEET_ID, config.sheetId.trim())
                .putString(KEY_CATEGORIES_GID, config.categoriesGid.trim().ifBlank { DEFAULT_CATEGORIES_GID })
                .putString(KEY_CHANNELS_GID, config.channelsGid.trim().ifBlank { DEFAULT_CHANNELS_GID })
                .putString(KEY_SAVED_VIDEOS_GID, config.savedVideosGid.trim().ifBlank { DEFAULT_SAVED_VIDEOS_GID })
                .apply()
        }

        /**
         * Extracts the spreadsheet ID from a Google Sheets URL.
         * Accepts URLs like:
         * https://docs.google.com/spreadsheets/d/<ID>/edit?gid=0#gid=0
         */
        fun extractSheetId(input: String): String? {
            val raw = input.trim()
            if (raw.isEmpty()) return null
            // If the user pasted just the ID
            if (Regex("^[a-zA-Z0-9-_]{20,}$").matches(raw)) return raw
            return try {
                val uri = Uri.parse(raw)
                val segments = uri.pathSegments
                val dIndex = segments.indexOf("d")
                if (dIndex >= 0 && dIndex + 1 < segments.size) {
                    segments[dIndex + 1].takeIf { it.isNotBlank() }
                } else null
            } catch (_: Exception) {
                // Fallback regex
                Regex("/spreadsheets/d/([a-zA-Z0-9-_]+)").find(raw)?.groupValues?.getOrNull(1)
            }
        }

        /**
         * Extracts gid from a URL if present (query or fragment), else null.
         */
        fun extractGid(input: String): String? {
            val raw = input.trim()
            if (raw.isEmpty()) return null
            return try {
                val uri = Uri.parse(raw)
                uri.getQueryParameter("gid")
                    ?: Regex("[#&?]gid=([0-9]+)").find(raw)?.groupValues?.getOrNull(1)
            } catch (_: Exception) {
                Regex("[#&?]gid=([0-9]+)").find(raw)?.groupValues?.getOrNull(1)
            }
        }
    }
}
