package com.groovedeck.app.spotify

import com.groovedeck.app.model.SpotifyDevice
import com.groovedeck.app.model.SpotifyUser
import com.groovedeck.app.model.VinylAlbum
import com.groovedeck.app.model.VinylTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import kotlin.math.abs

data class SpotifyPlaybackSnapshot(
    val isPlaying: Boolean,
    val progressMs: Long,
    val durationMs: Long,
    val trackId: String?,
    val albumId: String?,
    val deviceName: String?
)

/**
 * Coroutine-based Spotify Web API client for Personal-tier compatible endpoints:
 * user profile, saved albums crate, playback devices, and turntable playback control.
 */
class SpotifyApiClient(
    private val authManager: SpotifyAuthManager,
    private val httpClient: OkHttpClient = OkHttpClient()
) {
    companion object {
        private const val BASE_URL = "https://api.spotify.com/v1"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        // Collectible vinyl wax palettes assigned deterministically per Spotify album
        private val WAX_PRESSINGS = listOf(
            VinylPalette(0xFFE5A952, 0xFF2E2219, 0xFF101012, 0xFF33312F, "180G BLACK"),
            VinylPalette(0xFFFF6B57, 0xFF331819, 0xFF3C0E14, 0xFF83222E, "RUBY WAX"),
            VinylPalette(0xFFF2BC64, 0xFF2F2414, 0xFF3E260C, 0xFF8C5B1F, "AMBER WAX"),
            VinylPalette(0xFF63B8F6, 0xFF13243B, 0xFF0E213C, 0xFF285591, "COBALT WAX"),
            VinylPalette(0xFF74D69B, 0xFF162D23, 0xFF102A1F, 0xFF245D44, "EMERALD WAX"),
            VinylPalette(0xFFE6D4B8, 0xFF2D2720, 0xFF27221D, 0xFF544B41, "CREAM SMOKE")
        )
    }

    private data class VinylPalette(
        val accent: Long,
        val secondary: Long,
        val wax: Long,
        val sheen: Long,
        val pressingLabel: String
    )

    suspend fun getCurrentUser(): Result<SpotifyUser> = authedGet("/me") { raw ->
        val json = JSONObject(raw)
        SpotifyUser(
            id = json.optString("id"),
            displayName = json.optString("display_name").ifBlank { json.optString("id", "Spotify Listener") },
            product = json.optString("product", "unknown")
        )
    }

    suspend fun getSavedAlbums(limit: Int = 24): Result<List<VinylAlbum>> =
        authedGet("/me/albums?limit=$limit") { raw ->
            val root = JSONObject(raw)
            val items = root.optJSONArray("items") ?: return@authedGet emptyList()
            val albums = mutableListOf<VinylAlbum>()
            for (i in 0 until items.length()) {
                val albumJson = items.optJSONObject(i)?.optJSONObject("album") ?: continue
                val id = albumJson.optString("id")
                val uri = albumJson.optString("uri")
                val title = albumJson.optString("name", "Untitled Album")
                val releaseDate = albumJson.optString("release_date", "")
                val year = releaseDate.take(4).ifBlank { "LP" }

                val artistsArr = albumJson.optJSONArray("artists")
                val artistNames = buildList {
                    if (artistsArr != null) {
                        for (a in 0 until artistsArr.length()) {
                            artistsArr.optJSONObject(a)?.optString("name")?.takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }.joinToString(", ").ifBlank { "Unknown Artist" }

                val imagesArr = albumJson.optJSONArray("images")
                val coverUrl = imagesArr?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }

                val tracksItems = albumJson.optJSONObject("tracks")?.optJSONArray("items")
                val tracks = buildList {
                    if (tracksItems != null) {
                        for (t in 0 until tracksItems.length()) {
                            val tJson = tracksItems.optJSONObject(t) ?: continue
                            add(
                                VinylTrack(
                                    id = tJson.optString("id", "$id-$t"),
                                    uri = tJson.optString("uri"),
                                    title = tJson.optString("name", "Track ${t + 1}"),
                                    trackNumber = tJson.optInt("track_number", t + 1),
                                    durationMs = tJson.optLong("duration_ms", 180_000L).coerceAtLeast(10_000L)
                                )
                            )
                        }
                    }
                }

                val palette = WAX_PRESSINGS[abs(id.hashCode()) % WAX_PRESSINGS.size]
                albums += VinylAlbum(
                    id = id,
                    uri = uri,
                    title = title,
                    artist = artistNames,
                    year = year,
                    catalogCode = "SPOTIFY • ${palette.pressingLabel}",
                    genre = "Saved LP",
                    coverUrl = coverUrl,
                    accentColor = palette.accent,
                    secondaryColor = palette.secondary,
                    vinylColor = palette.wax,
                    vinylSheenColor = palette.sheen,
                    synthStyle = null,
                    tracks = tracks.ifEmpty {
                        listOf(VinylTrack("$id-0", uri, title, 1, 210_000L))
                    },
                    isDemo = false
                )
            }
            albums
        }

    suspend fun getDevices(): Result<List<SpotifyDevice>> = authedGet("/me/player/devices") { raw ->
        val arr = JSONObject(raw).optJSONArray("devices") ?: return@authedGet emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val d = arr.optJSONObject(i) ?: continue
                add(
                    SpotifyDevice(
                        id = d.optString("id"),
                        name = d.optString("name", "Spotify Device"),
                        type = d.optString("type", "Speaker"),
                        isActive = d.optBoolean("is_active", false),
                        volumePercent = d.optInt("volume_percent", 80)
                    )
                )
            }
        }
    }

    suspend fun getPlaybackState(): Result<SpotifyPlaybackSnapshot?> = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken().getOrElse { return@withContext Result.failure(it) }
        val request = Request.Builder()
            .url("$BASE_URL/me/player")
            .header("Authorization", "Bearer $token")
            .get()
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (response.code == 204) return@use null
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException(parseSpotifyError(response.code, raw))
                }
                val json = JSONObject(raw)
                val item = json.optJSONObject("item")
                val album = item?.optJSONObject("album")
                val device = json.optJSONObject("device")
                SpotifyPlaybackSnapshot(
                    isPlaying = json.optBoolean("is_playing", false),
                    progressMs = json.optLong("progress_ms", 0L),
                    durationMs = item?.optLong("duration_ms", 180_000L) ?: 180_000L,
                    trackId = item?.optString("id"),
                    albumId = album?.optString("id"),
                    deviceName = device?.optString("name")
                )
            }
        }
    }

    suspend fun playAlbum(
        albumUri: String,
        trackIndex: Int,
        positionMs: Long = 0L,
        deviceId: String? = null
    ): Result<Unit> {
        val payload = JSONObject().apply {
            put("context_uri", albumUri)
            put("offset", JSONObject().put("position", trackIndex.coerceAtLeast(0)))
            put("position_ms", positionMs.coerceAtLeast(0L))
        }.toString()
        val query = if (!deviceId.isNullOrBlank()) "?device_id=$deviceId" else ""
        return authedCommand("PUT", "/me/player/play$query", payload)
    }

    suspend fun pause(deviceId: String? = null): Result<Unit> {
        val query = if (!deviceId.isNullOrBlank()) "?device_id=$deviceId" else ""
        return authedCommand("PUT", "/me/player/pause$query", "")
    }

    suspend fun seek(positionMs: Long, deviceId: String? = null): Result<Unit> {
        val deviceQuery = if (!deviceId.isNullOrBlank()) "&device_id=$deviceId" else ""
        return authedCommand("PUT", "/me/player/seek?position_ms=${positionMs.coerceAtLeast(0L)}$deviceQuery", "")
    }

    private suspend fun <T> authedGet(path: String, parser: (String) -> T): Result<T> =
        withContext(Dispatchers.IO) {
            val token = authManager.getValidAccessToken().getOrElse { return@withContext Result.failure(it) }
            val request = Request.Builder()
                .url("$BASE_URL$path")
                .header("Authorization", "Bearer $token")
                .get()
                .build()

            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IllegalStateException(parseSpotifyError(response.code, raw))
                    }
                    parser(raw)
                }
            }
        }

    private suspend fun authedCommand(method: String, path: String, jsonBody: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val token = authManager.getValidAccessToken().getOrElse { return@withContext Result.failure(it) }
            val requestBody = jsonBody.toRequestBody(JSON_MEDIA)
            val builder = Request.Builder()
                .url("$BASE_URL$path")
                .header("Authorization", "Bearer $token")
            val request = when (method) {
                "PUT" -> builder.put(requestBody).build()
                "POST" -> builder.post(requestBody).build()
                else -> builder.get().build()
            }

            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful || response.code == 204) return@use
                    val raw = response.body?.string().orEmpty()
                    throw IllegalStateException(parseSpotifyError(response.code, raw))
                }
            }
        }

    private fun parseSpotifyError(statusCode: Int, rawBody: String): String {
        val apiMessage = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        return when (statusCode) {
            401 -> "Spotify session expired. Please sign in again."
            403 -> if (apiMessage.contains("PREMIUM", ignoreCase = true)) {
                "Spotify Premium is required to control playback."
            } else {
                "Spotify denied access ($apiMessage). Ensure your account is allowlisted in your Spotify Developer Dashboard."
            }
            404 -> "No active Spotify device found. Open Spotify on your tablet, phone, or speaker first."
            429 -> "Spotify rate limit reached—slow down scrubbing briefly."
            else -> apiMessage.ifBlank { "Spotify API error ($statusCode)" }
        }
    }
}
