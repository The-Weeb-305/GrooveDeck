package com.groovedeck.app.spotify

import com.groovedeck.app.model.SpotifyDevice
import com.groovedeck.app.model.SpotifyUser
import com.groovedeck.app.model.VinylAlbum
import com.groovedeck.app.model.VinylItemType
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
 * user profile, saved albums, user playlists, playlist tracks, devices, and turntable playback control.
 */
class SpotifyApiClient(
    private val authManager: SpotifyAuthManager,
    private val httpClient: OkHttpClient = OkHttpClient()
) {
    companion object {
        private const val BASE_URL = "https://api.spotify.com/v1"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        private val WAX_PRESSINGS = listOf(
            VinylPalette(0xFFE5A952, 0xFF2E2219, 0xFF101012, 0xFF33312F, "180G BLACK"),
            VinylPalette(0xFFFF6B57, 0xFF331819, 0xFF3C0E14, 0xFF83222E, "RUBY WAX"),
            VinylPalette(0xFF5BD4B0, 0xFF142E2B, 0xFF102A26, 0xFF25645A, "TEAL WAX"),
            VinylPalette(0xFF63B8F6, 0xFF13243B, 0xFF0E213C, 0xFF285591, "COBALT WAX"),
            VinylPalette(0xFFB084F7, 0xFF241638, 0xFF1B122B, 0xFF4F3280, "VIOLET WAX"),
            VinylPalette(0xFFFF8F4C, 0xFF381D14, 0xFF2D1610, 0xFF7B3B25, "AMBER WAX")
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
                                    artist = artistNames,
                                    trackNumber = tJson.optInt("track_number", t + 1),
                                    durationMs = tJson.optLong("duration_ms", 180_000L).coerceAtLeast(10_000L)
                                )
                            )
                        }
                    }
                }

                val palette = WAX_PRESSINGS[abs(id.hashCode()) % WAX_PRESSINGS.size]
                albums += VinylAlbum(
                    id = "sp-album-$id",
                    uri = uri,
                    title = title,
                    artist = artistNames,
                    year = year,
                    catalogCode = "SPOTIFY LP",
                    genre = "Saved Album",
                    itemType = VinylItemType.ALBUM,
                    coverUrl = coverUrl,
                    accentColor = palette.accent,
                    secondaryColor = palette.secondary,
                    vinylColor = palette.wax,
                    vinylSheenColor = palette.sheen,
                    synthStyle = null,
                    tracks = tracks.ifEmpty {
                        listOf(VinylTrack("$id-0", uri, title, artistNames, 1, 210_000L))
                    },
                    isDemo = false,
                    totalTrackCount = albumJson.optInt("total_tracks", tracks.size)
                )
            }
            albums
        }

    suspend fun getUserPlaylists(limit: Int = 20): Result<List<VinylAlbum>> =
        authedGet("/me/playlists?limit=$limit") { raw ->
            val root = JSONObject(raw)
            val items = root.optJSONArray("items") ?: return@authedGet emptyList()
            val playlists = mutableListOf<VinylAlbum>()
            for (i in 0 until items.length()) {
                val pl = items.optJSONObject(i) ?: continue
                val id = pl.optString("id")
                val uri = pl.optString("uri")
                if (id.isBlank() || uri.isBlank()) continue
                val title = pl.optString("name", "Untitled Playlist")
                val owner = pl.optJSONObject("owner")?.optString("display_name")
                    ?.takeIf { it.isNotBlank() } ?: "Spotify Playlist"
                val imagesArr = pl.optJSONArray("images")
                val coverUrl = imagesArr?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
                val totalTracks = pl.optJSONObject("tracks")?.optInt("total", 0)
                    ?: pl.optJSONObject("items")?.optInt("total", 0)
                    ?: 0
                val palette = WAX_PRESSINGS[abs(id.hashCode()) % WAX_PRESSINGS.size]

                playlists += VinylAlbum(
                    id = "sp-playlist-$id",
                    uri = uri,
                    title = title,
                    artist = owner,
                    year = "PLAYLIST",
                    catalogCode = "SPOTIFY MIX",
                    genre = "Playlist",
                    itemType = VinylItemType.PLAYLIST,
                    coverUrl = coverUrl,
                    accentColor = palette.accent,
                    secondaryColor = palette.secondary,
                    vinylColor = palette.wax,
                    vinylSheenColor = palette.sheen,
                    synthStyle = null,
                    tracks = listOf(
                        VinylTrack("$id-loading", uri, title, owner, 1, 210_000L)
                    ),
                    isDemo = false,
                    totalTrackCount = totalTracks.coerceAtLeast(1)
                )
            }
            playlists
        }

    suspend fun getPlaylistTracks(playlistSpotifyId: String, limit: Int = 30): Result<List<VinylTrack>> {
        // Spotify Dec 2026 Personal tier uses /playlists/{id}/items; fall back to /tracks if needed
        val primary = authedGet("/playlists/$playlistSpotifyId/items?limit=$limit") { raw ->
            parsePlaylistTracksJson(raw, playlistSpotifyId)
        }
        if (primary.isSuccess && primary.getOrNull()?.isNotEmpty() == true) return primary

        return authedGet("/playlists/$playlistSpotifyId/tracks?limit=$limit") { raw ->
            parsePlaylistTracksJson(raw, playlistSpotifyId)
        }
    }

    private fun parsePlaylistTracksJson(raw: String, playlistId: String): List<VinylTrack> {
        val arr = JSONObject(raw).optJSONArray("items") ?: return emptyList()
        val result = mutableListOf<VinylTrack>()
        for (i in 0 until arr.length()) {
            val wrapper = arr.optJSONObject(i) ?: continue
            val tJson = wrapper.optJSONObject("item") ?: wrapper.optJSONObject("track") ?: continue
            val name = tJson.optString("name").takeIf { it.isNotBlank() } ?: continue
            val artistsArr = tJson.optJSONArray("artists")
            val artistName = buildList {
                if (artistsArr != null) {
                    for (a in 0 until artistsArr.length()) {
                        artistsArr.optJSONObject(a)?.optString("name")?.takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }.joinToString(", ")

            result += VinylTrack(
                id = tJson.optString("id", "$playlistId-$i"),
                uri = tJson.optString("uri"),
                title = name,
                artist = artistName,
                trackNumber = result.size + 1,
                durationMs = tJson.optLong("duration_ms", 180_000L).coerceAtLeast(10_000L)
            )
        }
        return result
    }

    /**
     * Searches the global Spotify catalog for albums and playlists not in the user's library.
     * Respects Spotify's 2026 Personal-tier maximum of 10 results per type.
     */
    suspend fun searchCatalog(query: String, limit: Int = 10): Result<List<VinylAlbum>> {
        val clean = query.trim()
        if (clean.isBlank()) return Result.success(emptyList())
        val encoded = java.net.URLEncoder.encode(clean, "UTF-8")
        val safeLimit = limit.coerceIn(1, 10)
        return authedGet("/search?q=$encoded&type=album,playlist&limit=$safeLimit") { raw ->
            val root = JSONObject(raw)
            val results = mutableListOf<VinylAlbum>()

            // 1. Catalog Albums
            val albumsArr = root.optJSONObject("albums")?.optJSONArray("items")
            if (albumsArr != null) {
                for (i in 0 until albumsArr.length()) {
                    val a = albumsArr.optJSONObject(i) ?: continue
                    val id = a.optString("id")
                    val uri = a.optString("uri")
                    if (id.isBlank() || uri.isBlank()) continue
                    val title = a.optString("name", "Untitled Album")
                    val year = a.optString("release_date", "").take(4).ifBlank { "LP" }
                    val artistsArr = a.optJSONArray("artists")
                    val artistNames = buildList {
                        if (artistsArr != null) {
                            for (k in 0 until artistsArr.length()) {
                                artistsArr.optJSONObject(k)?.optString("name")
                                    ?.takeIf { it.isNotBlank() }?.let(::add)
                            }
                        }
                    }.joinToString(", ").ifBlank { "Unknown Artist" }
                    val coverUrl = a.optJSONArray("images")?.optJSONObject(0)
                        ?.optString("url")?.takeIf { it.isNotBlank() }
                    val totalTracks = a.optInt("total_tracks", 1).coerceAtLeast(1)
                    val palette = WAX_PRESSINGS[abs(id.hashCode()) % WAX_PRESSINGS.size]

                    results += VinylAlbum(
                        id = "sp-album-$id",
                        uri = uri,
                        title = title,
                        artist = artistNames,
                        year = year,
                        catalogCode = "SPOTIFY CATALOG",
                        genre = "Spotify Album",
                        itemType = VinylItemType.ALBUM,
                        coverUrl = coverUrl,
                        accentColor = palette.accent,
                        secondaryColor = palette.secondary,
                        vinylColor = palette.wax,
                        vinylSheenColor = palette.sheen,
                        synthStyle = null,
                        tracks = listOf(
                            VinylTrack("$id-loading", uri, title, artistNames, 1, 210_000L)
                        ),
                        isDemo = false,
                        totalTrackCount = totalTracks
                    )
                }
            }

            // 2. Catalog Playlists (Spotify search can contain null entries in playlists.items)
            val playlistsArr = root.optJSONObject("playlists")?.optJSONArray("items")
            if (playlistsArr != null) {
                for (i in 0 until playlistsArr.length()) {
                    val p = playlistsArr.optJSONObject(i) ?: continue
                    val id = p.optString("id")
                    val uri = p.optString("uri")
                    if (id.isBlank() || uri.isBlank()) continue
                    val title = p.optString("name", "Untitled Playlist")
                    val owner = p.optJSONObject("owner")?.optString("display_name")
                        ?.takeIf { it.isNotBlank() } ?: "Spotify"
                    val coverUrl = p.optJSONArray("images")?.optJSONObject(0)
                        ?.optString("url")?.takeIf { it.isNotBlank() }
                    val totalTracks = p.optJSONObject("tracks")?.optInt("total", 1)
                        ?: p.optJSONObject("items")?.optInt("total", 1)
                        ?: 1
                    val palette = WAX_PRESSINGS[abs(id.hashCode()) % WAX_PRESSINGS.size]

                    results += VinylAlbum(
                        id = "sp-playlist-$id",
                        uri = uri,
                        title = title,
                        artist = owner,
                        year = "PLAYLIST",
                        catalogCode = "SPOTIFY SEARCH",
                        genre = "Spotify Playlist",
                        itemType = VinylItemType.PLAYLIST,
                        coverUrl = coverUrl,
                        accentColor = palette.accent,
                        secondaryColor = palette.secondary,
                        vinylColor = palette.wax,
                        vinylSheenColor = palette.sheen,
                        synthStyle = null,
                        tracks = listOf(
                            VinylTrack("$id-loading", uri, title, owner, 1, 210_000L)
                        ),
                        isDemo = false,
                        totalTrackCount = totalTracks.coerceAtLeast(1)
                    )
                }
            }

            results
        }
    }

    suspend fun getAlbumTracks(albumSpotifyId: String, artistFallback: String = ""): Result<List<VinylTrack>> =
        authedGet("/albums/$albumSpotifyId/tracks?limit=30") { raw ->
            val items = JSONObject(raw).optJSONArray("items") ?: return@authedGet emptyList()
            buildList {
                for (i in 0 until items.length()) {
                    val t = items.optJSONObject(i) ?: continue
                    val name = t.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val artistsArr = t.optJSONArray("artists")
                    val artistName = buildList {
                        if (artistsArr != null) {
                            for (a in 0 until artistsArr.length()) {
                                artistsArr.optJSONObject(a)?.optString("name")
                                    ?.takeIf { it.isNotBlank() }?.let(::add)
                            }
                        }
                    }.joinToString(", ").ifBlank { artistFallback }
                    add(
                        VinylTrack(
                            id = t.optString("id", "$albumSpotifyId-$i"),
                            uri = t.optString("uri"),
                            title = name,
                            artist = artistName,
                            trackNumber = t.optInt("track_number", i + 1),
                            durationMs = t.optLong("duration_ms", 180_000L).coerceAtLeast(10_000L)
                        )
                    )
                }
            }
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
                        volumePercent = d.optInt("volume_percent", 80),
                        supportsVolume = d.optBoolean("supports_volume", true)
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

    suspend fun playContext(
        contextUri: String,
        trackIndex: Int,
        positionMs: Long = 0L,
        deviceId: String? = null
    ): Result<Unit> {
        val payload = JSONObject().apply {
            put("context_uri", contextUri)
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

    suspend fun skipNext(deviceId: String? = null): Result<Unit> {
        val query = if (!deviceId.isNullOrBlank()) "?device_id=$deviceId" else ""
        return authedCommand("POST", "/me/player/next$query", "")
    }

    suspend fun skipPrevious(deviceId: String? = null): Result<Unit> {
        val query = if (!deviceId.isNullOrBlank()) "?device_id=$deviceId" else ""
        return authedCommand("POST", "/me/player/previous$query", "")
    }

    suspend fun transferPlayback(deviceId: String, play: Boolean = true): Result<Unit> {
        val payload = JSONObject().apply {
            put("device_ids", org.json.JSONArray().put(deviceId))
            put("play", play)
        }.toString()
        return authedCommand("PUT", "/me/player", payload)
    }

    suspend fun setVolume(volumePercent: Int, deviceId: String? = null): Result<Unit> {
        val clamped = volumePercent.coerceIn(0, 100)
        val deviceQuery = if (!deviceId.isNullOrBlank()) "&device_id=$deviceId" else ""
        return authedCommand("PUT", "/me/player/volume?volume_percent=$clamped$deviceQuery", "")
    }

    suspend fun setShuffle(enabled: Boolean, deviceId: String? = null): Result<Unit> {
        val deviceQuery = if (!deviceId.isNullOrBlank()) "&device_id=$deviceId" else ""
        return authedCommand("PUT", "/me/player/shuffle?state=$enabled$deviceQuery", "")
    }

    suspend fun setRepeat(state: String, deviceId: String? = null): Result<Unit> {
        val deviceQuery = if (!deviceId.isNullOrBlank()) "&device_id=$deviceId" else ""
        return authedCommand("PUT", "/me/player/repeat?state=$state$deviceQuery", "")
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
            403 -> when {
                apiMessage.contains("volume", ignoreCase = true) ->
                    "This Spotify Connect device (e.g. Fire TV / TV) controls volume with its own remote."
                apiMessage.contains("PREMIUM", ignoreCase = true) ->
                    "Spotify Premium is required to control playback."
                else ->
                    "Spotify denied access ($apiMessage). Ensure your account is allowlisted in your Spotify Developer Dashboard."
            }
            404 -> "No active Spotify device found. Open Spotify on your tablet, phone, or speaker first."
            429 -> "Spotify rate limit reached—slow down scrubbing briefly."
            else -> apiMessage.ifBlank { "Spotify API error ($statusCode)" }
        }
    }
}
