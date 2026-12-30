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
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import kotlin.math.abs

data class SpotifyPlaybackSnapshot(
    val isPlaying: Boolean,
    val progressMs: Long,
    val durationMs: Long,
    val trackId: String?,
    val linkedFromTrackId: String? = null,
    val trackUri: String? = null,
    val trackTitle: String? = null,
    val artistName: String? = null,
    val albumId: String?,
    val deviceName: String?,
    val shuffleState: Boolean? = null
)

/**
 * Coroutine-based Spotify Web API client supporting 2026 Personal-tier endpoints:
 * Saved Albums, User Playlists, Recently Played, Liked Songs, Global Search (Albums/Playlists/Songs),
 * Save/Remove Library Albums, Live Queue, Devices, and Turntable Playback Control.
 */
class SpotifyApiClient(
    private val authManager: SpotifyAuthManager,
    private val httpClient: OkHttpClient = OkHttpClient()
) {
    companion object {
        private const val BASE_URL = "https://api.spotify.com/v1"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        // Neutral/subtle wax fallbacks until AlbumColorExtractor extracts real cover colors
        private val WAX_PRESSINGS = listOf(
            VinylPalette(0xFFB8B4AC, 0xFF222124, 0xFF101012, 0xFF33312F, "180G BLACK"),
            VinylPalette(0xFF9EAAC2, 0xFF18202E, 0xFF121620, 0xFF2D3952, "SMOKE WAX"),
            VinylPalette(0xFFC7A88C, 0xFF261E18, 0xFF1B1510, 0xFF473729, "WARM WAX"),
            VinylPalette(0xFF9EC2B0, 0xFF16261F, 0xFF101C17, 0xFF294A3B, "SAGE WAX")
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
            val items = JSONObject(raw).optJSONArray("items") ?: return@authedGet emptyList()
            buildList {
                for (i in 0 until items.length()) {
                    val albumJson = items.optJSONObject(i)?.optJSONObject("album") ?: continue
                    parseSavedAlbumObject(albumJson)?.let(::add)
                }
            }
        }

    private fun parseSavedAlbumObject(albumJson: JSONObject): VinylAlbum? {
        val id = albumJson.optString("id")
        val uri = albumJson.optString("uri")
        if (id.isBlank() || uri.isBlank()) return null
        val title = albumJson.optString("name", "Untitled Album")
        val year = albumJson.optString("release_date", "").take(4).ifBlank { "LP" }
        val artistNames = parseArtists(albumJson.optJSONArray("artists"))
        val coverUrl = albumJson.optJSONArray("images")?.optJSONObject(0)
            ?.optString("url")?.takeIf { it.isNotBlank() }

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
        return VinylAlbum(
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
                listOf(VinylTrack("$id-loading", uri, title, artistNames, 1, 210_000L))
            },
            isDemo = false,
            totalTrackCount = albumJson.optInt("total_tracks", tracks.size).coerceAtLeast(1),
            rawSpotifyAlbumId = id
        )
    }

    suspend fun getUserPlaylists(limit: Int = 20): Result<List<VinylAlbum>> =
        authedGet("/me/playlists?limit=$limit") { raw ->
            val items = JSONObject(raw).optJSONArray("items") ?: return@authedGet emptyList()
            buildList {
                for (i in 0 until items.length()) {
                    val pl = items.optJSONObject(i) ?: continue
                    val id = pl.optString("id")
                    val uri = pl.optString("uri")
                    if (id.isBlank() || uri.isBlank()) continue
                    val title = pl.optString("name", "Untitled Playlist")
                    val owner = pl.optJSONObject("owner")?.optString("display_name")
                        ?.takeIf { it.isNotBlank() } ?: "Spotify Playlist"
                    val coverUrl = pl.optJSONArray("images")?.optJSONObject(0)
                        ?.optString("url")?.takeIf { it.isNotBlank() }
                    val totalTracks = pl.optJSONObject("tracks")?.optInt("total", 0)
                        ?: pl.optJSONObject("items")?.optInt("total", 0)
                        ?: 0
                    val palette = WAX_PRESSINGS[abs(id.hashCode()) % WAX_PRESSINGS.size]

                    add(
                        VinylAlbum(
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
                            tracks = listOf(VinylTrack("$id-loading", uri, title, owner, 1, 210_000L)),
                            isDemo = false,
                            totalTrackCount = totalTracks.coerceAtLeast(1)
                        )
                    )
                }
            }
        }

    suspend fun getRecentlyPlayedAlbums(limit: Int = 20): Result<List<VinylAlbum>> =
        authedGet("/me/player/recently-played?limit=${limit.coerceIn(1, 30)}") { raw ->
            val items = JSONObject(raw).optJSONArray("items") ?: return@authedGet emptyList()
            val seen = HashSet<String>()
            buildList {
                for (i in 0 until items.length()) {
                    val trackObj = items.optJSONObject(i)?.optJSONObject("track") ?: continue
                    val albumObj = trackObj.optJSONObject("album") ?: continue
                    val albumId = albumObj.optString("id")
                    if (albumId.isBlank() || !seen.add(albumId)) continue
                    val parsed = parseSavedAlbumObject(albumObj) ?: continue
                    val trackNumber = trackObj.optInt("track_number", 1).coerceAtLeast(1)
                    add(
                        parsed.copy(
                            catalogCode = "RECENTLY SPUN",
                            genre = "Recently Played",
                            initialTrackIndex = (trackNumber - 1).coerceAtLeast(0)
                        )
                    )
                }
            }
        }

    suspend fun getLikedSongsAlbum(limit: Int = 50): Result<VinylAlbum?> =
        authedGet("/me/tracks?limit=${limit.coerceIn(1, 50)}") { raw ->
            val items = JSONObject(raw).optJSONArray("items") ?: return@authedGet null
            if (items.length() == 0) return@authedGet null
            var firstCover: String? = null
            val tracks = buildList {
                for (i in 0 until items.length()) {
                    val t = items.optJSONObject(i)?.optJSONObject("track") ?: continue
                    val name = t.optString("name").takeIf { it.isNotBlank() } ?: continue
                    if (firstCover == null) {
                        firstCover = t.optJSONObject("album")?.optJSONArray("images")
                            ?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
                    }
                    add(
                        VinylTrack(
                            id = t.optString("id", "liked-$i"),
                            uri = t.optString("uri"),
                            title = name,
                            artist = parseArtists(t.optJSONArray("artists")),
                            trackNumber = size + 1,
                            durationMs = t.optLong("duration_ms", 180_000L).coerceAtLeast(10_000L)
                        )
                    )
                }
            }
            if (tracks.isEmpty()) return@authedGet null
            VinylAlbum(
                id = "sp-liked-songs",
                uri = "spotify:collection:tracks",
                title = "Liked Songs",
                artist = "Your Spotify Favorites",
                year = "LIKED",
                catalogCode = "SAVED TRACKS LP",
                genre = "Liked Collection",
                itemType = VinylItemType.PLAYLIST,
                coverUrl = firstCover,
                accentColor = 0xFF7B68EE,
                secondaryColor = 0xFF1F1940,
                vinylColor = 0xFF16132B,
                vinylSheenColor = 0xFF3E3478,
                synthStyle = null,
                tracks = tracks,
                isDemo = false,
                totalTrackCount = JSONObject(raw).optInt("total", tracks.size)
            )
        }

    suspend fun getPlaylistTracks(playlistSpotifyId: String, limit: Int = 50): Result<List<VinylTrack>> {
        val safeLimit = limit.coerceIn(1, 50)
        val primary = authedGet("/playlists/$playlistSpotifyId/items?limit=$safeLimit") { raw ->
            parsePlaylistTracksJson(raw, playlistSpotifyId)
        }
        if (primary.isSuccess && primary.getOrNull()?.isNotEmpty() == true) return primary

        return authedGet("/playlists/$playlistSpotifyId/tracks?limit=$safeLimit") { raw ->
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
            result += VinylTrack(
                id = tJson.optString("id", "$playlistId-$i"),
                uri = tJson.optString("uri"),
                title = name,
                artist = parseArtists(tJson.optJSONArray("artists")),
                trackNumber = result.size + 1,
                durationMs = tJson.optLong("duration_ms", 180_000L).coerceAtLeast(10_000L)
            )
        }
        return result
    }

    /**
     * Searches the global Spotify catalog for Albums, Playlists, and individual Songs.
     * Respects Spotify's 2026 Personal-tier maximum of 10 results per type.
     */
    suspend fun searchCatalog(query: String, limit: Int = 10): Result<List<VinylAlbum>> {
        val clean = query.trim()
        if (clean.isBlank()) return Result.success(emptyList())
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val safeLimit = limit.coerceIn(1, 10)
        return authedGet("/search?q=$encoded&type=album,playlist,track&limit=$safeLimit") { raw ->
            val root = JSONObject(raw)
            val results = mutableListOf<VinylAlbum>()
            val seenIds = HashSet<String>()

            // 1. Catalog Albums
            val albumsArr = root.optJSONObject("albums")?.optJSONArray("items")
            if (albumsArr != null) {
                for (i in 0 until albumsArr.length()) {
                    val a = albumsArr.optJSONObject(i) ?: continue
                    val parsed = parseSavedAlbumObject(a) ?: continue
                    if (seenIds.add(parsed.id)) {
                        results += parsed.copy(catalogCode = "SPOTIFY CATALOG", genre = "Spotify Album")
                    }
                }
            }

            // 2. Individual Songs (opens their parent album starting on that exact song!)
            val tracksArr = root.optJSONObject("tracks")?.optJSONArray("items")
            if (tracksArr != null) {
                for (i in 0 until tracksArr.length()) {
                    val t = tracksArr.optJSONObject(i) ?: continue
                    val trackId = t.optString("id")
                    val trackTitle = t.optString("name")
                    val albumObj = t.optJSONObject("album") ?: continue
                    val albumId = albumObj.optString("id")
                    val albumUri = albumObj.optString("uri")
                    if (trackId.isBlank() || albumId.isBlank() || albumUri.isBlank()) continue
                    val itemKey = "sp-song-$trackId"
                    if (!seenIds.add(itemKey)) continue

                    val artistNames = parseArtists(t.optJSONArray("artists"))
                    val albumName = albumObj.optString("name", trackTitle)
                    val year = albumObj.optString("release_date", "").take(4).ifBlank { "SINGLE" }
                    val coverUrl = albumObj.optJSONArray("images")?.optJSONObject(0)
                        ?.optString("url")?.takeIf { it.isNotBlank() }
                    val trackNum = t.optInt("track_number", 1).coerceAtLeast(1)
                    val palette = WAX_PRESSINGS[abs(albumId.hashCode()) % WAX_PRESSINGS.size]

                    results += VinylAlbum(
                        id = itemKey,
                        uri = albumUri,
                        title = trackTitle,
                        artist = "$artistNames · $albumName",
                        year = year,
                        catalogCode = "SONG · LP",
                        genre = albumName,
                        itemType = VinylItemType.SONG,
                        coverUrl = coverUrl,
                        accentColor = palette.accent,
                        secondaryColor = palette.secondary,
                        vinylColor = palette.wax,
                        vinylSheenColor = palette.sheen,
                        synthStyle = null,
                        tracks = listOf(
                            VinylTrack(
                                id = "$albumId-loading",
                                uri = t.optString("uri"),
                                title = trackTitle,
                                artist = artistNames,
                                trackNumber = trackNum,
                                durationMs = t.optLong("duration_ms", 180_000L).coerceAtLeast(10_000L)
                            )
                        ),
                        isDemo = false,
                        totalTrackCount = albumObj.optInt("total_tracks", 1).coerceAtLeast(1),
                        initialTrackIndex = (trackNum - 1).coerceAtLeast(0),
                        rawSpotifyAlbumId = albumId
                    )
                }
            }

            // 3. Catalog Playlists
            val playlistsArr = root.optJSONObject("playlists")?.optJSONArray("items")
            if (playlistsArr != null) {
                for (i in 0 until playlistsArr.length()) {
                    val p = playlistsArr.optJSONObject(i) ?: continue
                    val id = p.optString("id")
                    val uri = p.optString("uri")
                    if (id.isBlank() || uri.isBlank()) continue
                    val key = "sp-playlist-$id"
                    if (!seenIds.add(key)) continue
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
                        id = key,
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
                        tracks = listOf(VinylTrack("$id-loading", uri, title, owner, 1, 210_000L)),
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
                    val artistName = parseArtists(t.optJSONArray("artists")).ifBlank { artistFallback }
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

    suspend fun getPlaybackQueue(): Result<List<VinylTrack>> = authedGet("/me/player/queue") { raw ->
        val queueArr = JSONObject(raw).optJSONArray("queue") ?: return@authedGet emptyList()
        buildList {
            for (i in 0 until queueArr.length().coerceAtMost(20)) {
                val t = queueArr.optJSONObject(i) ?: continue
                val name = t.optString("name").takeIf { it.isNotBlank() } ?: continue
                add(
                    VinylTrack(
                        id = t.optString("id", "q-$i"),
                        uri = t.optString("uri"),
                        title = name,
                        artist = parseArtists(t.optJSONArray("artists")),
                        trackNumber = i + 1,
                        durationMs = t.optLong("duration_ms", 180_000L).coerceAtLeast(10_000L)
                    )
                )
            }
        }
    }

    suspend fun saveAlbumToLibrary(albumUri: String, albumId: String): Result<Unit> {
        val encodedUri = URLEncoder.encode(albumUri, "UTF-8")
        val primary = authedCommand("PUT", "/me/library?uris=$encodedUri", "")
        if (primary.isSuccess) return primary
        return authedCommand("PUT", "/me/albums?ids=$albumId", "")
    }

    suspend fun removeAlbumFromLibrary(albumUri: String, albumId: String): Result<Unit> {
        val encodedUri = URLEncoder.encode(albumUri, "UTF-8")
        val primary = authedCommand("DELETE", "/me/library?uris=$encodedUri", "")
        if (primary.isSuccess) return primary
        return authedCommand("DELETE", "/me/albums?ids=$albumId", "")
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
                val linkedFromId = item?.optJSONObject("linked_from")?.optString("id")?.takeIf { it.isNotBlank() }
                SpotifyPlaybackSnapshot(
                    isPlaying = json.optBoolean("is_playing", false),
                    progressMs = json.optLong("progress_ms", 0L),
                    durationMs = item?.optLong("duration_ms", 180_000L) ?: 180_000L,
                    trackId = item?.optString("id")?.takeIf { it.isNotBlank() },
                    linkedFromTrackId = linkedFromId,
                    trackUri = item?.optString("uri")?.takeIf { it.isNotBlank() },
                    trackTitle = item?.optString("name")?.takeIf { it.isNotBlank() },
                    artistName = item?.let { parseArtists(it.optJSONArray("artists")) },
                    albumId = album?.optString("id")?.takeIf { it.isNotBlank() },
                    deviceName = device?.optString("name")?.takeIf { it.isNotBlank() },
                    shuffleState = if (json.has("shuffle_state")) json.optBoolean("shuffle_state") else null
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

    suspend fun playTrackUris(
        trackUris: List<String>,
        startIndex: Int = 0,
        positionMs: Long = 0L,
        deviceId: String? = null
    ): Result<Unit> {
        val urisArr = JSONArray()
        trackUris.forEach { if (it.isNotBlank()) urisArr.put(it) }
        val payload = JSONObject().apply {
            put("uris", urisArr)
            put("offset", JSONObject().put("position", startIndex.coerceIn(0, (urisArr.length() - 1).coerceAtLeast(0))))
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
            put("device_ids", JSONArray().put(deviceId))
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

    private fun parseArtists(artistsArr: JSONArray?): String {
        if (artistsArr == null) return "Unknown Artist"
        return buildList {
            for (a in 0 until artistsArr.length()) {
                artistsArr.optJSONObject(a)?.optString("name")?.takeIf { it.isNotBlank() }?.let(::add)
            }
        }.joinToString(", ").ifBlank { "Unknown Artist" }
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
                "DELETE" -> builder.delete(if (jsonBody.isEmpty()) null else requestBody).build()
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
                    "This Spotify Connect device controls volume with its own remote."
                apiMessage.contains("PREMIUM", ignoreCase = true) ->
                    "Spotify Premium is required to control playback."
                else ->
                    "Spotify denied access ($apiMessage). Reconnect in Settings to grant updated permissions."
            }
            404 -> "No active Spotify device found. Tap '+ Wake This Tablet' or open Spotify first."
            429 -> "Spotify rate limit reached—pause briefly before trying again."
            else -> apiMessage.ifBlank { "Spotify API error ($statusCode)" }
        }
    }
}
