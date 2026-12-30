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
    DEMO_ENGINE("Demo Deck"),
    SPOTIFY_CONNECT("Spotify")
}

enum class DemoSynthStyle {
    JAZZ_HOP,
    SYNTHWAVE,
    LOFI_RAIN,
    AMBIENT_DUB
}

data class VinylTrack(
    val id: String,
    val uri: String,
    val title: String,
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
    val coverUrl: String? = null,
    val accentColor: Long,
    val secondaryColor: Long,
    val vinylColor: Long,
    val vinylSheenColor: Long,
    val synthStyle: DemoSynthStyle? = null,
    val tracks: List<VinylTrack>,
    val isDemo: Boolean = true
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
    val volumePercent: Int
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
    val playbackSource: PlaybackSource = PlaybackSource.DEMO_ENGINE,
    val albums: List<VinylAlbum> = DemoCatalog.albums,
    val selectedAlbum: VinylAlbum = DemoCatalog.albums.first(),
    val currentTrackIndex: Int = 0,
    val isMotorOn: Boolean = false,
    val isTonearmOnRecord: Boolean = false,
    val grooveProgress: Float = 0f,
    val platterAngleDeg: Float = 0f,
    val angularVelocityDegPerSec: Float = 0f,
    val rpmMode: RpmMode = RpmMode.RPM_33,
    val pitchPercent: Float = 0f,
    val crackleLevel: Float = 0.28f,
    val isScratching: Boolean = false,
    val scratchRate: Float = 0f,
    val isDraggingTonearm: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = DemoCatalog.albums.first().tracks.first().durationMs,
    val vuLeft: Float = 0f,
    val vuRight: Float = 0f,
    val spotifyState: SpotifyConnectionState = SpotifyConnectionState.Disconnected,
    val spotifyClientId: String = "",
    val statusToast: String? = null,
    val showSettingsDialog: Boolean = false,
    val isLoadingSpotifyAlbums: Boolean = false
) {
    val currentTrack: VinylTrack?
        get() = selectedAlbum.tracks.getOrNull(currentTrackIndex)

    val effectivePlaybackSpeedRatio: Float
        get() = (rpmMode.rpm / RpmMode.RPM_33.rpm) * (1f + pitchPercent / 100f)

    val isActivelyPlaying: Boolean
        get() = isMotorOn && isTonearmOnRecord
}

object DemoCatalog {
    val albums: List<VinylAlbum> = listOf(
        VinylAlbum(
            id = "demo-midnight-velvet",
            uri = "demo:album:midnight-velvet",
            title = "Midnight Velvet",
            artist = "The Wax Collective",
            year = "1976",
            catalogCode = "GD-001 • 180G",
            genre = "Warm Jazz-Hop",
            accentColor = 0xFFE5A952,
            secondaryColor = 0xFF3A251B,
            vinylColor = 0xFF101012,
            vinylSheenColor = 0xFF353230,
            synthStyle = DemoSynthStyle.JAZZ_HOP,
            tracks = listOf(
                VinylTrack("mv-1", "demo:track:mv-1", "Velvet Needle Drop", 1, 168_000L, 86, 1),
                VinylTrack("mv-2", "demo:track:mv-2", "Rhodes at 2AM", 2, 194_000L, 88, 2),
                VinylTrack("mv-3", "demo:track:mv-3", "Brass & Espresso", 3, 182_000L, 84, 3),
                VinylTrack("mv-4", "demo:track:mv-4", "Last Train to Harlem", 4, 210_000L, 82, 4)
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
            accentColor = 0xFFFF5A5F,
            secondaryColor = 0xFF28122E,
            vinylColor = 0xFF420D14,
            vinylSheenColor = 0xFF8C2131,
            synthStyle = DemoSynthStyle.SYNTHWAVE,
            tracks = listOf(
                VinylTrack("ne-1", "demo:track:ne-1", "Pacific Coast 1984", 1, 184_000L, 108, 11),
                VinylTrack("ne-2", "demo:track:ne-2", "Outrun Telemetry", 2, 202_000L, 112, 12),
                VinylTrack("ne-3", "demo:track:ne-3", "Laser Grid Skyline", 3, 176_000L, 104, 13),
                VinylTrack("ne-4", "demo:track:ne-4", "Cassette Afterglow", 4, 198_000L, 100, 14)
            ),
            isDemo = true
        ),
        VinylAlbum(
            id = "demo-kyoto-rain",
            uri = "demo:album:kyoto-rain",
            title = "Kyoto Rain",
            artist = "Kissa Pressings",
            year = "1998",
            catalogCode = "GD-003 • AMBER",
            genre = "Dusty Lo-Fi",
            accentColor = 0xFFF2B866,
            secondaryColor = 0xFF1F2B28,
            vinylColor = 0xFF3E260C,
            vinylSheenColor = 0xFF8B5A1E,
            synthStyle = DemoSynthStyle.LOFI_RAIN,
            tracks = listOf(
                VinylTrack("kr-1", "demo:track:kr-1", "Shibuya Drizzle", 1, 156_000L, 78, 21),
                VinylTrack("kr-2", "demo:track:kr-2", "Paper Lantern Glow", 2, 174_000L, 80, 22),
                VinylTrack("kr-3", "demo:track:kr-3", "Matcha & Tape Hiss", 3, 162_000L, 76, 23),
                VinylTrack("kr-4", "demo:track:kr-4", "Midnight Convenience", 4, 188_000L, 74, 24)
            ),
            isDemo = true
        ),
        VinylAlbum(
            id = "demo-solaris-dub",
            uri = "demo:album:solaris-dub",
            title = "Solaris Dub",
            artist = "Studio 77",
            year = "1979",
            catalogCode = "GD-004 • COBALT",
            genre = "Warm Analog Dub",
            accentColor = 0xFF5FB4F5,
            secondaryColor = 0xFF132238,
            vinylColor = 0xFF0E213C,
            vinylSheenColor = 0xFF285591,
            synthStyle = DemoSynthStyle.AMBIENT_DUB,
            tracks = listOf(
                VinylTrack("sd-1", "demo:track:sd-1", "Orbital Echoes", 1, 206_000L, 90, 31),
                VinylTrack("sd-2", "demo:track:sd-2", "Spring Reverb Haze", 2, 192_000L, 88, 32),
                VinylTrack("sd-3", "demo:track:sd-3", "Submarine Horizon", 3, 218_000L, 86, 33),
                VinylTrack("sd-4", "demo:track:sd-4", "Lunar Fadeout", 4, 196_000L, 84, 34)
            ),
            isDemo = true
        )
    )
}
