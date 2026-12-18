package com.tubefit.app

import android.content.Context
import android.net.Uri

data class SheetConfig(
    val sheetId: String
) {
    fun isValid(): Boolean = sheetId.isNotBlank()

    fun sheetUrl(): String = "https://docs.google.com/spreadsheets/d/$sheetId/edit?gid=0#gid=0"

    fun gvizUrl(): String =
        "https://docs.google.com/spreadsheets/d/$sheetId/gviz/tq?gid=0&headers=1&tqx=out:json"

    companion object {
        private const val PREFS = "sheet_config"
        private const val KEY_SHEET_ID = "sheet_id"

        // Default testing sheet (single-sheet format).
        const val DEFAULT_SHEET_URL =
            "https://docs.google.com/spreadsheets/d/1_2wN6tHFjbP637zE2qUEvELZ2ywPS-1qdfUwf7O84t4/edit?gid=0#gid=0"
        const val DEFAULT_SHEET_ID = "1_2wN6tHFjbP637zE2qUEvELZ2ywPS-1qdfUwf7O84t4"

        fun load(context: Context): SheetConfig {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return SheetConfig(
                sheetId = p.getString(KEY_SHEET_ID, DEFAULT_SHEET_ID).orEmpty().trim()
            )
        }

        fun save(context: Context, config: SheetConfig) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_SHEET_ID, config.sheetId.trim())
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
    }
}
