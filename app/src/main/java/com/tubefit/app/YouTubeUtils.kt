package com.tubefit.app

import android.net.Uri
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

object YouTubeUtils {
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val channelIdPattern = Pattern.compile("^UC[\\w-]{22}$")
    private val channelIdInUrlPattern = Pattern.compile("/channel/(UC[\\w-]{22})")

    fun isChannelId(input: String): Boolean = channelIdPattern.matcher(input.trim()).matches()

    fun extractVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val trimmed = url.trim()

        // Raw 11-char id
        if (trimmed.matches(Regex("^[\\w-]{11}$"))) return trimmed

        return try {
            val uri = Uri.parse(trimmed)
            val host = (uri.host ?: "").lowercase()
            when {
                host == "youtu.be" || host.endsWith(".youtu.be") -> {
                    uri.lastPathSegment?.takeIf { it.matches(Regex("^[\\w-]{11}$")) }
                }
                host.contains("youtube.com") -> {
                    val v = uri.getQueryParameter("v")
                    if (!v.isNullOrBlank() && v.matches(Regex("^[\\w-]{11}$"))) {
                        v
                    } else {
                        val segments = uri.pathSegments
                        val idx = segments.indexOfFirst { it == "embed" || it == "shorts" || it == "live" || it == "v" }
                        if (idx >= 0 && idx + 1 < segments.size) {
                            segments[idx + 1].takeIf { it.matches(Regex("^[\\w-]{11}$")) }
                        } else {
                            // sometimes /watch/<id> or other forms
                            segments.lastOrNull()?.takeIf { it.matches(Regex("^[\\w-]{11}$")) }
                        }
                    }
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun canonicalVideoUrl(videoId: String): String = "https://www.youtube.com/watch?v=$videoId"

    /**
     * Resolves a user-provided channel input (URL, @handle, or UC... id) to a Pair(channelId, name).
     */
    fun resolveChannel(input: String): Pair<String, String>? {
        val raw = input.trim()
        if (raw.isEmpty()) return null

        // Direct channel ID
        if (isChannelId(raw)) {
            val name = fetchChannelNameFromFeed(raw) ?: raw
            return raw to name
        }

        // Try to extract /channel/UC... from URL
        val m = channelIdInUrlPattern.matcher(raw)
        if (m.find()) {
            val id = m.group(1)!!
            val name = fetchChannelNameFromFeed(id) ?: id
            return id to name
        }

        // Normalize to a URL we can fetch
        val url = normalizeChannelUrl(raw) ?: return null
        return resolveChannelFromPage(url)
    }

    private fun normalizeChannelUrl(input: String): String? {
        var s = input.trim()
        // Handle @handle alone
        if (s.startsWith("@")) {
            return "https://www.youtube.com/${s}"
        }
        // Handle missing scheme
        if (!s.startsWith("http://") && !s.startsWith("https://")) {
            s = if (s.contains("youtube.com") || s.contains("youtu.be")) "https://$s" else "https://www.youtube.com/$s"
        }
        val uri = try { Uri.parse(s) } catch (_: Exception) { return null }
        val host = (uri.host ?: "").lowercase()
        if (!host.contains("youtube.com")) return null
        return s
    }

    private fun resolveChannelFromPage(url: String): Pair<String, String>? {
        val html = fetchString(url) ?: return null

        // Look for "channelId":"UC..."
        val id = extractByPatterns(
            html,
            listOf(
                "\"channelId\"\\s*:\\s*\"(UC[\\w-]{22})\"",
                "<meta\\s+itemprop=\"channelId\"\\s+content=\"(UC[\\w-]{22})\"",
                "\"externalId\"\\s*:\\s*\"(UC[\\w-]{22})\"",
                "/channel/(UC[\\w-]{22})"
            )
        ) ?: return null

        // Try to get a friendly name
        var name = extractByPatterns(
            html,
            listOf(
                "<meta\\s+property=\"og:title\"\\s+content=\"([^\"]+)\"",
                "\"channelMetadataRenderer\"\\s*:\\s*\\{[^}]*\"title\"\\s*:\\s*\"([^\"]+)\"",
                "<meta\\s+name=\"title\"\\s+content=\"([^\"]+)\"",
                "\"ownerChannelName\"\\s*:\\s*\"([^\"]+)\""
            )
        )
        name = name?.replace("\\u0026", "&")
            ?.replace("&#39;", "'")
            ?.replace("&amp;", "&")
            ?.trim()
        if (name.isNullOrEmpty()) {
            name = fetchChannelNameFromFeed(id) ?: id
        }
        // Strip trailing " - YouTube"
        if (name.endsWith(" - YouTube")) name = name.removeSuffix(" - YouTube").trim()
        return id to name
    }

    private fun extractByPatterns(text: String, patterns: List<String>): String? {
        for (p in patterns) {
            val m = Pattern.compile(p).matcher(text)
            if (m.find()) return m.group(1)
        }
        return null
    }

    fun fetchChannelNameFromFeed(channelId: String): String? {
        val xml = fetchString("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId") ?: return null
        return parseFeedTitle(xml)
    }

    fun fetchString(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36")
                .header("Accept-Language", "en-US,en;q=0.9")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                resp.body?.string()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseFeedTitle(xml: String): String? {
        return try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = true
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))
            var event = parser.eventType
            var inFeed = false
            var inEntry = false
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "feed" -> inFeed = true
                        "entry" -> inEntry = true
                        "title" -> if (inFeed && !inEntry) {
                            return parser.nextText()?.trim()
                        }
                    }
                } else if (event == XmlPullParser.END_TAG) {
                    when (parser.name) {
                        "feed" -> inFeed = false
                        "entry" -> inEntry = false
                    }
                }
                event = parser.next()
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun fetchVideos(channelId: String): List<Video> {
        val xml = fetchString("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId")
            ?: return emptyList()
        return parseFeedVideos(xml)
    }

    private fun parseFeedVideos(xml: String): List<Video> {
        val videos = mutableListOf<Video>()
        try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = true
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            var event = parser.eventType
            var inEntry = false
            var currentTitle: String? = null
            var currentVideoId: String? = null
            var currentPublished: String? = null
            var currentChannelName: String? = null
            var feedAuthor: String? = null
            var inAuthor = false
            var authorName: String? = null

            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name
                        when {
                            name == "entry" -> {
                                inEntry = true
                                currentTitle = null
                                currentVideoId = null
                                currentPublished = null
                                currentChannelName = null
                                inAuthor = false
                                authorName = null
                            }
                            name == "author" -> {
                                inAuthor = true
                                authorName = null
                            }
                            name == "name" && inAuthor -> {
                                val n = parser.nextText()?.trim()
                                if (inEntry) authorName = n else feedAuthor = n
                            }
                            name == "title" && inEntry -> currentTitle = parser.nextText()?.trim()
                            name == "videoId" -> if (inEntry) currentVideoId = parser.nextText()?.trim()
                            name == "published" && inEntry -> currentPublished = parser.nextText()?.trim()
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val name = parser.name
                        when (name) {
                            "author" -> {
                                if (inEntry) currentChannelName = authorName
                                inAuthor = false
                            }
                            "entry" -> {
                                val vid = currentVideoId
                                val title = currentTitle
                                if (!vid.isNullOrEmpty() && !title.isNullOrEmpty()) {
                                    videos.add(
                                        Video(
                                            id = vid,
                                            title = title,
                                            published = formatDate(currentPublished),
                                            thumbnailUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                                            channelName = currentChannelName ?: feedAuthor ?: ""
                                        )
                                    )
                                }
                                inEntry = false
                            }
                        }
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
            // return what we have
        }
        return videos
    }

    private fun formatDate(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        // Input like 2024-05-10T14:30:00+00:00 -> show 2024-05-10
        return try {
            if (raw.length >= 10) raw.substring(0, 10) else raw
        } catch (_: Exception) {
            raw
        }
    }
}
