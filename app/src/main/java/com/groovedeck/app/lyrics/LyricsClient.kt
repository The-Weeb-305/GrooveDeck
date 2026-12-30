package com.groovedeck.app.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Zero-key coroutine client for LRCLIB (https://lrclib.net) providing time-synced LRC
 * and plain fallback lyrics for tracks spinning on the turntable.
 */
class LyricsClient(
    private val httpClient: OkHttpClient = OkHttpClient()
) {
    companion object {
        private const val BASE_URL = "https://lrclib.net/api"
        private const val USER_AGENT = "Scratchify/3.1.0 (https://github.com/The-Weeb-305/GrooveDeck)"
    }

    private data class CacheEntry(val lyrics: SongLyrics?)
    private val cache = ConcurrentHashMap<String, CacheEntry>()

    fun buildKey(trackTitle: String, artistName: String): String {
        return "${cleanTrackTitle(trackTitle).lowercase()}|${primaryArtist(artistName).lowercase()}"
    }

    fun getCached(trackTitle: String, artistName: String): SongLyrics? {
        return cache[buildKey(trackTitle, artistName)]?.lyrics
    }

    fun hasCachedResult(trackTitle: String, artistName: String): Boolean {
        return cache.containsKey(buildKey(trackTitle, artistName))
    }

    suspend fun fetchLyrics(
        trackTitle: String,
        artistName: String,
        albumTitle: String,
        durationMs: Long
    ): Result<SongLyrics?> = withContext(Dispatchers.IO) {
        val key = buildKey(trackTitle, artistName)
        cache[key]?.let { return@withContext Result.success(it.lyrics) }

        runCatching {
            val primaryArt = primaryArtist(artistName)
            val cleanTitle = cleanTrackTitle(trackTitle)
            val durationSec = (durationMs / 1000L).coerceAtLeast(1L)

            // 1. Exact lookup via /api/get
            val exactUrl = "$BASE_URL/get?track_name=${enc(trackTitle)}" +
                "&artist_name=${enc(primaryArt)}" +
                "&album_name=${enc(albumTitle)}" +
                "&duration=$durationSec"
            val exactResult = executeGetJson(exactUrl)?.let { parseLrclibObject(JSONObject(it), key) }
            if (exactResult != null) {
                cache[key] = CacheEntry(exactResult)
                return@runCatching exactResult
            }

            // 2. Fallback search via /api/search with cleaned remaster/feature title
            val searchUrl = "$BASE_URL/search?track_name=${enc(cleanTitle)}&artist_name=${enc(primaryArt)}"
            val rawArr = executeGetJson(searchUrl)
            val best = if (!rawArr.isNullOrBlank()) {
                pickBestSearchMatch(JSONArray(rawArr), durationSec, key)
            } else null

            cache[key] = CacheEntry(best)
            best
        }
    }

    private fun executeGetJson(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            return resp.body?.string()
        }
    }

    private fun parseLrclibObject(obj: JSONObject, key: String): SongLyrics? {
        if (obj.optBoolean("instrumental", false)) {
            return SongLyrics(
                trackKey = key,
                lines = emptyList(),
                isSynced = false,
                isInstrumental = true
            )
        }
        val syncedRaw = obj.optString("syncedLyrics", "").trim()
        if (syncedRaw.isNotEmpty() && syncedRaw != "null") {
            LrcParser.parseSyncedLrc(syncedRaw, key)?.let { return it }
        }
        val plainRaw = obj.optString("plainLyrics", "").trim()
        if (plainRaw.isNotEmpty() && plainRaw != "null") {
            LrcParser.parsePlainLyrics(plainRaw, key)?.let { return it }
        }
        return null
    }

    private fun pickBestSearchMatch(arr: JSONArray, targetDurationSec: Long, key: String): SongLyrics? {
        var bestSynced: Pair<Long, SongLyrics>? = null
        var bestPlain: Pair<Long, SongLyrics>? = null

        for (i in 0 until arr.length().coerceAtMost(12)) {
            val item = arr.optJSONObject(i) ?: continue
            val parsed = parseLrclibObject(item, key) ?: continue
            val itemDur = item.optDouble("duration", targetDurationSec.toDouble()).toLong()
            val diff = abs(itemDur - targetDurationSec)
            if (diff > 25L && i > 0) continue

            if (parsed.isSynced) {
                if (bestSynced == null || diff < bestSynced.first) {
                    bestSynced = diff to parsed
                }
            } else if (bestPlain == null || diff < bestPlain.first) {
                bestPlain = diff to parsed
            }
        }
        return bestSynced?.second ?: bestPlain?.second
    }

    private fun primaryArtist(artist: String): String {
        return artist
            .substringBefore(" · ")
            .substringBefore(",")
            .trim()
            .ifBlank { artist.trim() }
    }

    private fun cleanTrackTitle(title: String): String {
        return title
            .replace(Regex("""\s*-\s*(\d{4}\s*)?Remaster(ed)?.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\((feat\.|ft\.|with\s|\d{4}\s*Remaster).*?\)$""", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { title.trim() }
    }

    private fun enc(value: String): String = URLEncoder.encode(value.trim(), "UTF-8")
}
