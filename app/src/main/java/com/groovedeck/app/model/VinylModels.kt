package com.groovedeck.app.model

enum class RpmMode(
    val rpm: Float,
    val degreesPerSecond: Float,
    val label: String
) {
    RPM_33(33.33f, 200f, "33⅓"),
    RPM_45(45.0f, 270f, "45")
}

enum class PlaybackSource(val label: String) {
    DEMO_ENGINE("Demo"),
    SPOTIFY_CONNECT("Spotify")
}

enum class VinylItemType(val label: String) {
    ALBUM("Album"),
    PLAYLIST("Playlist"),
    SONG("Song")
}

enum class ShelfFilter(val label: String) {
    ALL("All"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
    RECENT("Recent"),
    LIKED("Liked"),
    DEMO("Demo")
}

enum class AppScreen {
    SHELF,
    TURNTABLE
}

enum class DemoSynthStyle {
    JAZZ_HOP,
    SYNTHWAVE,
    LOFI_RAIN,
    AMBIENT_DUB
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light")
}

enum class VinylStyle(val label: String) {
    PICTURE_DISC("Picture Disc"),
    CLASSIC_VINYL("Classic Vinyl")
}

enum class PlinthSurface(val label: String) {
    MINIMAL_MATTE("Matte"),
    DARK_WALNUT("Walnut"),
    BRUSHED_SILVER("Brushed")
}

enum class DeskClockMode(val label: String) {
    OFF("Off"),
    HOURS_12("12h"),
    HOURS_24("24h")
}

enum class SpinSpeedFeel(val label: String, val visualMultiplier: Float) {
    REALISTIC("Realistic", 1.0f),
    SLOW_DRIFT("Slow Drift", 0.36f)
}

enum class DeckHandedness(val label: String) {
    TURNTABLE_LEFT("Deck Left"),
    TURNTABLE_RIGHT("Deck Right")
}

enum class SleepTimerOption(val label: String, val durationMs: Long) {
    OFF("Off", 0L),
    MIN_15("15m", 15 * 60_000L),
    MIN_30("30m", 30 * 60_000L),
    MIN_60("60m", 60 * 60_000L),
    END_OF_ALBUM("End LP", -1L)
}

enum class RepeatMode(val label: String, val spotifyApiState: String) {
    OFF("Off", "off"),
    ALBUM("Album", "context"),
    TRACK("Track", "track")
}

data class DeckSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val vinylStyle: VinylStyle = VinylStyle.PICTURE_DISC,
    val plinthSurface: PlinthSurface = PlinthSurface.MINIMAL_MATTE,
    val deckHandedness: DeckHandedness = DeckHandedness.TURNTABLE_LEFT,
    val hideDemoTracks: Boolean = false,
    val keepScreenAwake: Boolean = true,
    val immersiveFullScreen: Boolean = true,
    val deskClockMode: DeskClockMode = DeskClockMode.HOURS_12,
    val hapticsEnabled: Boolean = true,
    val needleDropSfxEnabled: Boolean = true,
    val autoPlayOnLoad: Boolean = true,
    val spinSpeedFeel: SpinSpeedFeel = SpinSpeedFeel.REALISTIC,
    val autoLockVinylOnPlay: Boolean = false,
    val nightDeskDimmer: Boolean = false
)

sealed interface LyricsUiState {
    data object Idle : LyricsUiState
    data object Loading : LyricsUiState
    data class Loaded(val lyrics: com.groovedeck.app.lyrics.SongLyrics) : LyricsUiState
    data class Unavailable(val isInstrumental: Boolean = false) : LyricsUiState
}

data class VinylTrack(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String = "",
    val trackNumber: Int,
    val durationMs: Long,
    val bpm: Int = 92,
    val synthSeed: Int = 0
)

data class VinylAlbum(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val year: String,
    val catalogCode: String,
    val genre: String,
    val itemType: VinylItemType = VinylItemType.ALBUM,
    val coverUrl: String? = null,
    val accentColor: Long,
    val secondaryColor: Long,
    val vinylColor: Long,
    val vinylSheenColor: Long,
    val synthStyle: DemoSynthStyle? = null,
    val tracks: List<VinylTrack>,
    val isDemo: Boolean = true,
    val totalTrackCount: Int = tracks.size,
    val initialTrackIndex: Int = 0,
    val rawSpotifyAlbumId: String? = null
) {
    val totalDurationMs: Long
        get() = tracks.sumOf { it.durationMs }.coerceAtLeast(1L)
}

data class SpotifyUser(
    val id: String,
    val displayName: String,
    val product: String
)

data class SpotifyDevice(
    val id: String,
    val name: String,
    val type: String,
    val isActive: Boolean,
    val volumePercent: Int,
    val supportsVolume: Boolean = true
)

sealed interface SpotifyConnectionState {
    data object Disconnected : SpotifyConnectionState
    data object Connecting : SpotifyConnectionState
    data class Connected(
        val user: SpotifyUser,
        val devices: List<SpotifyDevice>,
        val activeDeviceName: String?
    ) : SpotifyConnectionState
    data class Error(val message: String) : SpotifyConnectionState
}

data class TurntableUiState(
    val activeScreen: AppScreen = AppScreen.SHELF,
    val shelfFilter: ShelfFilter = ShelfFilter.ALL,
    val searchQuery: String = "",
    val settings: DeckSettings = DeckSettings(),
    val shelfIndex: Int = 0,
    val isSleeveFlipped: Boolean = false,
    val playbackSource: PlaybackSource = PlaybackSource.DEMO_ENGINE,
    val allCatalogItems: List<VinylAlbum> = DemoCatalog.items,
    val recentAlbums: List<VinylAlbum> = emptyList(),
    val likedSongsAlbum: VinylAlbum? = null,
    val savedAlbumIds: Set<String> = emptySet(),
    val upNextQueue: List<VinylTrack> = emptyList(),
    val selectedAlbum: VinylAlbum = DemoCatalog.items.first(),
    val currentTrackIndex: Int = 0,
    val liveSpotifyTrackOverride: VinylTrack? = null,
    val hasActiveDeckSession: Boolean = false,
    val isMotorOn: Boolean = false,
    val isTonearmOnRecord: Boolean = false,
    val isVinylLocked: Boolean = false,
    val showLyricsOnSleeve: Boolean = false,
    val lyricsState: LyricsUiState = LyricsUiState.Idle,
    val grooveProgress: Float = 0f,
    val platterAngleDeg: Float = 0f,
    val angularVelocityDegPerSec: Float = 0f,
    val rpmMode: RpmMode = RpmMode.RPM_33,
    val pitchPercent: Float = 0f,
    val crackleLevel: Float = 0.24f,
    val volume: Float = 0.82f,
    val isShuffled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepTimerRemainingMs: Long = 0L,
    val selectedDeviceId: String? = null,
    val isScratching: Boolean = false,
    val scratchRate: Float = 0f,
    val isDraggingTonearm: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = DemoCatalog.items.first().tracks.first().durationMs,
    val vuLeft: Float = 0f,
    val vuRight: Float = 0f,
    val spotifyState: SpotifyConnectionState = SpotifyConnectionState.Disconnected,
    val spotifyClientId: String = "",
    val statusToast: String? = null,
    val showSettingsDialog: Boolean = false,
    val isLoadingSpotifyLibrary: Boolean = false,
    val isSearchingSpotify: Boolean = false,
    val remoteSearchResults: List<VinylAlbum> = emptyList(),
    val extractedColorsByUrl: Map<String, Pair<Long, Long>> = emptyMap(),
    val spinLog: com.groovedeck.app.stats.SpinLogSummary = com.groovedeck.app.stats.SpinLogSummary(),
    val randomSpinNonce: Int = 0
) {
    val themeMode: ThemeMode get() = settings.themeMode
    val vinylStyle: VinylStyle get() = settings.vinylStyle
    val hasAvailableLyrics: Boolean get() = lyricsState is LyricsUiState.Loaded

    val availableFilters: List<ShelfFilter>
        get() = buildList {
            add(ShelfFilter.ALL)
            add(ShelfFilter.ALBUMS)
            add(ShelfFilter.PLAYLISTS)
            if (spotifyState is SpotifyConnectionState.Connected) {
                add(ShelfFilter.RECENT)
                add(ShelfFilter.LIKED)
            }
            if (!settings.hideDemoTracks) {
                add(ShelfFilter.DEMO)
            }
        }

    val visibleShelfItems: List<VinylAlbum>
        get() {
            val baseCatalog = if (settings.hideDemoTracks && spotifyState is SpotifyConnectionState.Connected) {
                allCatalogItems.filter { !it.isDemo }
            } else if (settings.hideDemoTracks) {
                emptyList()
            } else {
                allCatalogItems
            }

            val byFilter = when (shelfFilter) {
                ShelfFilter.ALL -> baseCatalog
                ShelfFilter.ALBUMS -> baseCatalog.filter { it.itemType == VinylItemType.ALBUM }
                ShelfFilter.PLAYLISTS -> baseCatalog.filter { it.itemType == VinylItemType.PLAYLIST }
                ShelfFilter.RECENT -> recentAlbums
                ShelfFilter.LIKED -> listOfNotNull(likedSongsAlbum)
                ShelfFilter.DEMO -> if (settings.hideDemoTracks) emptyList() else allCatalogItems.filter { it.isDemo }
            }

            val q = searchQuery.trim()
            if (q.isBlank()) {
                return byFilter
            }

            val localMatches = byFilter.filter { album ->
                album.title.contains(q, ignoreCase = true) ||
                    album.artist.contains(q, ignoreCase = true) ||
                    album.genre.contains(q, ignoreCase = true) ||
                    album.tracks.any { it.title.contains(q, ignoreCase = true) }
            }
            if (shelfFilter == ShelfFilter.DEMO || remoteSearchResults.isEmpty()) {
                return localMatches
            }
            val remoteFiltered = when (shelfFilter) {
                ShelfFilter.ALL, ShelfFilter.RECENT, ShelfFilter.LIKED -> remoteSearchResults
                ShelfFilter.ALBUMS -> remoteSearchResults.filter {
                    it.itemType == VinylItemType.ALBUM || it.itemType == VinylItemType.SONG
                }
                ShelfFilter.PLAYLISTS -> remoteSearchResults.filter { it.itemType == VinylItemType.PLAYLIST }
                ShelfFilter.DEMO -> emptyList()
            }
            val seenIds = localMatches.mapTo(HashSet()) { it.id }
            return localMatches + remoteFiltered.filter { it.id !in seenIds }
        }

    val centeredShelfItem: VinylAlbum
        get() = visibleShelfItems.getOrElse(shelfIndex.coerceIn(0, (visibleShelfItems.size - 1).coerceAtLeast(0))) {
            selectedAlbum
        }

    val currentTrack: VinylTrack?
        get() = liveSpotifyTrackOverride ?: selectedAlbum.tracks.getOrNull(currentTrackIndex)

    val nextTrackPreview: VinylTrack?
        get() = upNextQueue.firstOrNull()
            ?: if (!isShuffled) {
                selectedAlbum.tracks.getOrNull(currentTrackIndex + 1)
                    ?: if (repeatMode == RepeatMode.ALBUM) selectedAlbum.tracks.firstOrNull() else null
            } else null

    val isActivelyPlaying: Boolean
        get() = isMotorOn && isTonearmOnRecord

    fun resolveAccentArgb(album: VinylAlbum): Long {
        val url = album.coverUrl
        if (!url.isNullOrBlank()) {
            extractedColorsByUrl[url]?.first?.let { return it }
        }
        return album.accentColor
    }

    fun resolveSecondaryArgb(album: VinylAlbum): Long {
        val url = album.coverUrl
        if (!url.isNullOrBlank()) {
            extractedColorsByUrl[url]?.second?.let { return it }
        }
        return album.secondaryColor
    }

    fun isAlbumSavedInSpotify(album: VinylAlbum): Boolean {
        val rawId = album.rawSpotifyAlbumId ?: album.id.removePrefix("sp-album-")
        return rawId in savedAlbumIds || album.id in savedAlbumIds
    }
}

object DemoCatalog {
    val items: List<VinylAlbum> = listOf(
        VinylAlbum(
            id = "demo-midnight-velvet",
            uri = "demo:album:midnight-velvet",
            title = "Midnight Velvet",
            artist = "The Wax Collective",
            year = "1976",
            catalogCode = "GD-001 • 180G LP",
            genre = "Warm Jazz-Hop",
            itemType = VinylItemType.ALBUM,
            accentColor = 0xFFE5A952,
            secondaryColor = 0xFF3E2418,
            vinylColor = 0xFF101012,
            vinylSheenColor = 0xFF3A3531,
            synthStyle = DemoSynthStyle.JAZZ_HOP,
            tracks = listOf(
                VinylTrack("mv-1", "demo:track:mv-1", "Velvet Needle Drop", "The Wax Collective", 1, 168_000L, 86, 1),
                VinylTrack("mv-2", "demo:track:mv-2", "Rhodes at 2AM", "The Wax Collective", 2, 194_000L, 88, 2),
                VinylTrack("mv-3", "demo:track:mv-3", "Brass & Espresso", "The Wax Collective", 3, 182_000L, 84, 3),
                VinylTrack("mv-4", "demo:track:mv-4", "Last Train to Harlem", "The Wax Collective", 4, 210_000L, 82, 4)
            ),
            isDemo = true
        ),
        VinylAlbum(
            id = "demo-neon-expressway",
            uri = "demo:album:neon-expressway",
            title = "Neon Expressway",
            artist = "Chrome Horizon",
            year = "1984",
            catalogCode = "GD-002 • RUBY WAX",
            genre = "Analog Synthwave",
            itemType = VinylItemType.ALBUM,
            accentColor = 0xFFFF5263,
            secondaryColor = 0xFF2A1038,
            vinylColor = 0xFF420D14,
            vinylSheenColor = 0xFF8C2131,
            synthStyle = DemoSynthStyle.SYNTHWAVE,
            tracks = listOf(
                VinylTrack("ne-1", "demo:track:ne-1", "Pacific Coast 1984", "Chrome Horizon", 1, 184_000L, 108, 11),
                VinylTrack("ne-2", "demo:track:ne-2", "Outrun Telemetry", "Chrome Horizon", 2, 202_000L, 112, 12),
                VinylTrack("ne-3", "demo:track:ne-3", "Laser Grid Skyline", "Chrome Horizon", 3, 176_000L, 104, 13),
                VinylTrack("ne-4", "demo:track:ne-4", "Cassette Afterglow", "Chrome Horizon", 4, 198_000L, 100, 14)
            ),
            isDemo = true
        ),
        VinylAlbum(
            id = "demo-kyoto-rain",
            uri = "demo:album:kyoto-rain",
            title = "Kyoto Rain",
            artist = "Kissa Pressings",
            year = "1998",
            catalogCode = "GD-003 • AMBER LP",
            genre = "Dusty Lo-Fi",
            itemType = VinylItemType.ALBUM,
            accentColor = 0xFF5BD4B0,
            secondaryColor = 0xFF142E2B,
            vinylColor = 0xFF3E260C,
            vinylSheenColor = 0xFF8B5A1E,
            synthStyle = DemoSynthStyle.LOFI_RAIN,
            tracks = listOf(
                VinylTrack("kr-1", "demo:track:kr-1", "Shibuya Drizzle", "Kissa Pressings", 1, 156_000L, 78, 21),
                VinylTrack("kr-2", "demo:track:kr-2", "Paper Lantern Glow", "Kissa Pressings", 2, 174_000L, 80, 22),
                VinylTrack("kr-3", "demo:track:kr-3", "Matcha & Tape Hiss", "Kissa Pressings", 3, 162_000L, 76, 23),
                VinylTrack("kr-4", "demo:track:kr-4", "Midnight Convenience", "Kissa Pressings", 4, 188_000L, 74, 24)
            ),
            isDemo = true
        ),
        VinylAlbum(
            id = "demo-solaris-dub",
            uri = "demo:album:solaris-dub",
            title = "Solaris Dub",
            artist = "Studio 77",
            year = "1979",
            catalogCode = "GD-004 • COBALT LP",
            genre = "Warm Analog Dub",
            itemType = VinylItemType.ALBUM,
            accentColor = 0xFF5FB4F5,
            secondaryColor = 0xFF112340,
            vinylColor = 0xFF0E213C,
            vinylSheenColor = 0xFF285591,
            synthStyle = DemoSynthStyle.AMBIENT_DUB,
            tracks = listOf(
                VinylTrack("sd-1", "demo:track:sd-1", "Orbital Echoes", "Studio 77", 1, 206_000L, 90, 31),
                VinylTrack("sd-2", "demo:track:sd-2", "Spring Reverb Haze", "Studio 77", 2, 192_000L, 88, 32),
                VinylTrack("sd-3", "demo:track:sd-3", "Submarine Horizon", "Studio 77", 3, 218_000L, 86, 33),
                VinylTrack("sd-4", "demo:track:sd-4", "Lunar Fadeout", "Studio 77", 4, 196_000L, 84, 34)
            ),
            isDemo = true
        ),
        VinylAlbum(
            id = "demo-late-night-crate",
            uri = "demo:playlist:late-night-crate",
            title = "Late Night Crate",
            artist = "Curated Mixtape",
            year = "MIX",
            catalogCode = "PL-01 • CURATED",
            genre = "Lo-Fi & Jazz Playlist",
            itemType = VinylItemType.PLAYLIST,
            accentColor = 0xFFB084F7,
            secondaryColor = 0xFF25173D,
            vinylColor = 0xFF1B122B,
            vinylSheenColor = 0xFF4F3280,
            synthStyle = DemoSynthStyle.JAZZ_HOP,
            tracks = listOf(
                VinylTrack("ln-1", "demo:track:ln-1", "After Hours Groove", "Wax Ensemble", 1, 178_000L, 85, 41),
                VinylTrack("ln-2", "demo:track:ln-2", "Rain on Skylight", "Kissa Pressings", 2, 165_000L, 79, 42),
                VinylTrack("ln-3", "demo:track:ln-3", "Velvet Echoes", "Studio 77", 3, 190_000L, 87, 43),
                VinylTrack("ln-4", "demo:track:ln-4", "3AM Vinyl Static", "Night Press", 4, 204_000L, 81, 44)
            ),
            isDemo = true
        ),
        VinylAlbum(
            id = "demo-sunset-drive",
            uri = "demo:playlist:sunset-drive",
            title = "Sunset Drive",
            artist = "Curated Mixtape",
            year = "MIX",
            catalogCode = "PL-02 • CURATED",
            genre = "Synth & Dub Playlist",
            itemType = VinylItemType.PLAYLIST,
            accentColor = 0xFFFF8F4C,
            secondaryColor = 0xFF3A1A14,
            vinylColor = 0xFF2D1610,
            vinylSheenColor = 0xFF7B3B25,
            synthStyle = DemoSynthStyle.SYNTHWAVE,
            tracks = listOf(
                VinylTrack("su-1", "demo:track:su-1", "Golden Hour Highway", "Chrome Horizon", 1, 186_000L, 106, 51),
                VinylTrack("su-2", "demo:track:su-2", "Amber Horizon", "Coastal Synth", 2, 196_000L, 102, 52),
                VinylTrack("su-3", "demo:track:su-3", "Palm Reflections", "Studio 77", 3, 172_000L, 96, 53),
                VinylTrack("su-4", "demo:track:su-4", "Midnight Pier", "Chrome Horizon", 4, 208_000L, 98, 54)
            ),
            isDemo = true
        ),
        VinylAlbum(
            id = "demo-obsidian-sessions",
            uri = "demo:album:obsidian-sessions",
            title = "Obsidian Sessions",
            artist = "Analog Quartet",
            year = "1981",
            catalogCode = "GD-005 • MONO LP",
            genre = "Deep Jazz & Rhodes",
            itemType = VinylItemType.ALBUM,
            accentColor = 0xFFE8D5B5,
            secondaryColor = 0xFF24211E,
            vinylColor = 0xFF141312,
            vinylSheenColor = 0xFF47433D,
            synthStyle = DemoSynthStyle.LOFI_RAIN,
            tracks = listOf(
                VinylTrack("ob-1", "demo:track:ob-1", "Monochrome Blues", "Analog Quartet", 1, 180_000L, 80, 61),
                VinylTrack("ob-2", "demo:track:ob-2", "Smoke & Brass", "Analog Quartet", 2, 195_000L, 83, 62),
                VinylTrack("ob-3", "demo:track:ob-3", "Ivory Keys", "Analog Quartet", 3, 170_000L, 77, 63)
            ),
            isDemo = true
        )
    )

    val albums: List<VinylAlbum> get() = items
}
