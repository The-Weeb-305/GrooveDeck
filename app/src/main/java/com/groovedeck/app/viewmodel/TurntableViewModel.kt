package com.groovedeck.app.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.groovedeck.app.audio.NeedleDropSfx
import com.groovedeck.app.audio.TurntablePhysics
import com.groovedeck.app.audio.VinylAudioEngine
import com.groovedeck.app.model.AppScreen
import com.groovedeck.app.model.DeckSettings
import com.groovedeck.app.model.DemoCatalog
import com.groovedeck.app.model.DemoSynthStyle
import com.groovedeck.app.model.DeskClockMode
import com.groovedeck.app.model.PlaybackSource
import com.groovedeck.app.model.PlinthSurface
import com.groovedeck.app.model.RepeatMode
import com.groovedeck.app.model.RpmMode
import com.groovedeck.app.model.ShelfFilter
import com.groovedeck.app.model.SleepTimerOption
import com.groovedeck.app.model.SpinSpeedFeel
import com.groovedeck.app.model.SpotifyConnectionState
import com.groovedeck.app.model.ThemeMode
import com.groovedeck.app.model.TurntableUiState
import com.groovedeck.app.model.VinylAlbum
import com.groovedeck.app.model.VinylItemType
import com.groovedeck.app.model.VinylStyle
import com.groovedeck.app.model.VinylTrack
import com.groovedeck.app.spotify.SpotifyApiClient
import com.groovedeck.app.spotify.SpotifyAuthManager
import com.groovedeck.app.ui.theme.AlbumColorExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

class TurntableViewModel(application: Application) : AndroidViewModel(application) {

    private val audioEngine = VinylAudioEngine()
    private val authManager = SpotifyAuthManager(application)
    private val spotifyApi = SpotifyApiClient(authManager)
    private val uiPrefs = application.getSharedPreferences("groovedeck_ui_prefs", Context.MODE_PRIVATE)
    private val inflightColorUrls = ConcurrentHashMap.newKeySet<String>()

    private val _uiState = MutableStateFlow(
        TurntableUiState(
            spotifyClientId = authManager.getClientId(),
            settings = loadDeckSettings()
        )
    )
    val uiState: StateFlow<TurntableUiState> = _uiState.asStateFlow()

    private var spotifyPollJob: Job? = null
    private var toastJob: Job? = null
    private var searchJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastScratchTouchTimeNs: Long = 0L

    init {
        audioEngine.start()
        loadDemoTrackAsync(DemoCatalog.items.first(), 0, resetCursor = true)
        refreshUpNextQueue()
        startPhysicsLoop()

        if (authManager.hasSession() && authManager.getClientId().isNotBlank()) {
            connectExistingSpotifySession()
        }
    }

    private fun loadDeckSettings(): DeckSettings {
        val theme = runCatching {
            ThemeMode.valueOf(uiPrefs.getString("theme_mode", ThemeMode.DARK.name) ?: ThemeMode.DARK.name)
        }.getOrDefault(ThemeMode.DARK)

        val vinyl = runCatching {
            VinylStyle.valueOf(uiPrefs.getString("vinyl_style", VinylStyle.PICTURE_DISC.name) ?: VinylStyle.PICTURE_DISC.name)
        }.getOrDefault(VinylStyle.PICTURE_DISC)

        val plinth = runCatching {
            PlinthSurface.valueOf(
                uiPrefs.getString("plinth_surface", PlinthSurface.MINIMAL_MATTE.name)
                    ?: PlinthSurface.MINIMAL_MATTE.name
            )
        }.getOrDefault(PlinthSurface.MINIMAL_MATTE)

        val clock = runCatching {
            DeskClockMode.valueOf(
                uiPrefs.getString("desk_clock_mode", DeskClockMode.HOURS_12.name)
                    ?: DeskClockMode.HOURS_12.name
            )
        }.getOrDefault(DeskClockMode.HOURS_12)

        val spinFeel = runCatching {
            SpinSpeedFeel.valueOf(
                uiPrefs.getString("spin_speed_feel", SpinSpeedFeel.REALISTIC.name)
                    ?: SpinSpeedFeel.REALISTIC.name
            )
        }.getOrDefault(SpinSpeedFeel.REALISTIC)

        return DeckSettings(
            themeMode = theme,
            vinylStyle = vinyl,
            plinthSurface = plinth,
            hideDemoTracks = uiPrefs.getBoolean("hide_demo_tracks", false),
            keepScreenAwake = uiPrefs.getBoolean("keep_screen_awake", true),
            immersiveFullScreen = uiPrefs.getBoolean("immersive_full_screen", true),
            deskClockMode = clock,
            hapticsEnabled = uiPrefs.getBoolean("haptics_enabled", true),
            needleDropSfxEnabled = uiPrefs.getBoolean("needle_drop_sfx_enabled", true),
            autoPlayOnLoad = uiPrefs.getBoolean("auto_play_on_load", true),
            spinSpeedFeel = spinFeel
        )
    }

    private fun persistDeckSettings(settings: DeckSettings) {
        uiPrefs.edit()
            .putString("theme_mode", settings.themeMode.name)
            .putString("vinyl_style", settings.vinylStyle.name)
            .putString("plinth_surface", settings.plinthSurface.name)
            .putBoolean("hide_demo_tracks", settings.hideDemoTracks)
            .putBoolean("keep_screen_awake", settings.keepScreenAwake)
            .putBoolean("immersive_full_screen", settings.immersiveFullScreen)
            .putString("desk_clock_mode", settings.deskClockMode.name)
            .putBoolean("haptics_enabled", settings.hapticsEnabled)
            .putBoolean("needle_drop_sfx_enabled", settings.needleDropSfxEnabled)
            .putBoolean("auto_play_on_load", settings.autoPlayOnLoad)
            .putString("spin_speed_feel", settings.spinSpeedFeel.name)
            .apply()
    }

    fun updateSettings(transform: (DeckSettings) -> DeckSettings) {
        val nextSettings = transform(_uiState.value.settings)
        persistDeckSettings(nextSettings)
        _uiState.update { state ->
            val nextFilter = if (nextSettings.hideDemoTracks && state.shelfFilter == ShelfFilter.DEMO) {
                ShelfFilter.ALL
            } else {
                state.shelfFilter
            }
            val temp = state.copy(settings = nextSettings, shelfFilter = nextFilter)
            val maxIdx = (temp.visibleShelfItems.size - 1).coerceAtLeast(0)
            temp.copy(
                shelfIndex = temp.shelfIndex.coerceIn(0, maxIdx),
                isSleeveFlipped = if (nextFilter != state.shelfFilter) false else temp.isSleeveFlipped
            )
        }
    }

    fun setThemeMode(mode: ThemeMode) = updateSettings { it.copy(themeMode = mode) }
    fun setVinylStyle(style: VinylStyle) = updateSettings { it.copy(vinylStyle = style) }
    fun setPlinthSurface(surface: PlinthSurface) = updateSettings { it.copy(plinthSurface = surface) }
    fun setHideDemoTracks(hide: Boolean) = updateSettings { it.copy(hideDemoTracks = hide) }
    fun setKeepScreenAwake(enabled: Boolean) = updateSettings { it.copy(keepScreenAwake = enabled) }
    fun setImmersiveFullScreen(enabled: Boolean) = updateSettings { it.copy(immersiveFullScreen = enabled) }
    fun setDeskClockMode(mode: DeskClockMode) = updateSettings { it.copy(deskClockMode = mode) }
    fun setHapticsEnabled(enabled: Boolean) = updateSettings { it.copy(hapticsEnabled = enabled) }
    fun setNeedleDropSfxEnabled(enabled: Boolean) = updateSettings { it.copy(needleDropSfxEnabled = enabled) }
    fun setAutoPlayOnLoad(enabled: Boolean) = updateSettings { it.copy(autoPlayOnLoad = enabled) }
    fun setSpinSpeedFeel(feel: SpinSpeedFeel) = updateSettings { it.copy(spinSpeedFeel = feel) }

    private fun maybePlayNeedleDropSfx() {
        val state = _uiState.value
        if (state.settings.needleDropSfxEnabled) {
            NeedleDropSfx.play(state.volume)
        }
    }

    private fun startPhysicsLoop() {
        viewModelScope.launch {
            var lastTimeNs = System.nanoTime()
            var simTime = 0f

            while (isActive) {
                delay(16L)
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastTimeNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
                lastTimeNs = nowNs
                simTime += dt

                val current = _uiState.value
                val nominalDegPerSec = current.rpmMode.degreesPerSecond * (1f + current.pitchPercent / 100f)
                val visualMultiplier = current.settings.spinSpeedFeel.visualMultiplier

                var nextAngle = current.platterAngleDeg
                var nextVelocity = current.angularVelocityDegPerSec
                var nextPosMs = current.positionMs
                var nextTrackIndex = current.currentTrackIndex
                var nextMotorOn = current.isMotorOn
                var nextTonearmDown = current.isTonearmOnRecord
                var nextScratchRate = current.scratchRate
                var nextSleepOption = current.sleepTimerOption
                var nextSleepRemaining = current.sleepTimerRemainingMs
                var didChangeTrackInLoop = false
                var reachedSleepEndOfAlbum = false

                if (current.isScratching) {
                    val idleSinceTouchSec = (nowNs - lastScratchTouchTimeNs) / 1_000_000_000f
                    if (idleSinceTouchSec > 0.06f) {
                        nextScratchRate *= 0.65f
                        if (abs(nextScratchRate) < 0.02f) nextScratchRate = 0f
                    }
                    nextVelocity = nextScratchRate * nominalDegPerSec
                } else {
                    nextScratchRate = 0f
                    nextVelocity = TurntablePhysics.stepPlatterVelocity(
                        currentDegPerSec = current.angularVelocityDegPerSec,
                        targetDegPerSec = nominalDegPerSec,
                        dtSeconds = dt,
                        isMotorOn = current.isMotorOn
                    )
                    nextAngle = (current.platterAngleDeg + nextVelocity * visualMultiplier * dt) % 360f
                    if (nextAngle < 0f) nextAngle += 360f
                }

                val audioRate = if (current.isScratching) {
                    nextScratchRate
                } else {
                    nextVelocity / RpmMode.RPM_33.degreesPerSecond
                }

                val track = current.selectedAlbum.tracks.getOrNull(nextTrackIndex)
                val trackDuration = track?.durationMs ?: current.durationMs
                if (!current.isScratching && !current.isDraggingTonearm && nextTonearmDown && abs(audioRate) > 0.01f) {
                    nextPosMs += (dt * 1000f * audioRate).toLong()
                    if (nextPosMs >= trackDuration) {
                        val trackCount = current.selectedAlbum.tracks.size.coerceAtLeast(1)
                        val isAtLastTrack = nextTrackIndex >= current.selectedAlbum.tracks.lastIndex
                        when {
                            current.sleepTimerOption == SleepTimerOption.END_OF_ALBUM && isAtLastTrack -> {
                                nextPosMs = trackDuration
                                nextTonearmDown = false
                                nextMotorOn = false
                                nextSleepOption = SleepTimerOption.OFF
                                nextSleepRemaining = 0L
                                reachedSleepEndOfAlbum = true
                                if (current.playbackSource == PlaybackSource.SPOTIFY_CONNECT) {
                                    pauseSpotifyRemote()
                                }
                            }
                            current.repeatMode == RepeatMode.TRACK -> {
                                nextPosMs = 0L
                                if (current.playbackSource == PlaybackSource.DEMO_ENGINE) {
                                    loadDemoTrackAsync(current.selectedAlbum, nextTrackIndex, resetCursor = true)
                                }
                            }
                            current.isShuffled && trackCount > 1 -> {
                                val candidates = (0 until trackCount).filter { it != nextTrackIndex }
                                nextTrackIndex = candidates[Random.nextInt(candidates.size)]
                                nextPosMs = 0L
                                didChangeTrackInLoop = true
                                if (current.playbackSource == PlaybackSource.DEMO_ENGINE) {
                                    loadDemoTrackAsync(current.selectedAlbum, nextTrackIndex, resetCursor = true)
                                }
                            }
                            nextTrackIndex < current.selectedAlbum.tracks.lastIndex -> {
                                nextTrackIndex += 1
                                nextPosMs = 0L
                                didChangeTrackInLoop = true
                                if (current.playbackSource == PlaybackSource.DEMO_ENGINE) {
                                    loadDemoTrackAsync(current.selectedAlbum, nextTrackIndex, resetCursor = true)
                                }
                            }
                            current.repeatMode == RepeatMode.ALBUM -> {
                                nextTrackIndex = 0
                                nextPosMs = 0L
                                didChangeTrackInLoop = true
                                if (current.playbackSource == PlaybackSource.DEMO_ENGINE) {
                                    loadDemoTrackAsync(current.selectedAlbum, 0, resetCursor = true)
                                }
                            }
                            else -> {
                                nextPosMs = trackDuration
                                nextTonearmDown = false
                                nextMotorOn = false
                                if (current.playbackSource == PlaybackSource.SPOTIFY_CONNECT) {
                                    pauseSpotifyRemote()
                                }
                            }
                        }
                    } else if (nextPosMs < 0L) {
                        nextPosMs = 0L
                    }
                }

                val shouldDriveDemoAudio = current.playbackSource == PlaybackSource.DEMO_ENGINE
                audioEngine.setPlaybackParameters(
                    playbackRate = if (shouldDriveDemoAudio) audioRate else 0f,
                    needleDown = shouldDriveDemoAudio && nextTonearmDown && !current.isDraggingTonearm,
                    crackle = current.crackleLevel,
                    volume = current.volume
                )

                val vuL: Float
                val vuR: Float
                if (shouldDriveDemoAudio) {
                    vuL = audioEngine.vuLeft
                    vuR = audioEngine.vuRight
                } else if (nextTonearmDown && nextMotorOn && !current.isScratching) {
                    val pulse = (0.42f + 0.35f * abs(sin(simTime * 5.2f)) + 0.15f * abs(sin(simTime * 11.7f))) * current.volume
                    val pulseR = (0.40f + 0.35f * abs(sin(simTime * 4.8f + 0.6f)) + 0.18f * abs(sin(simTime * 9.3f))) * current.volume
                    vuL = pulse.coerceIn(0f, 0.95f)
                    vuR = pulseR.coerceIn(0f, 0.95f)
                } else {
                    vuL = current.vuLeft * 0.82f
                    vuR = current.vuRight * 0.82f
                }

                val nextGroove = if (current.isDraggingTonearm) {
                    current.grooveProgress
                } else {
                    TurntablePhysics.trackPositionToGrooveProgress(
                        album = current.selectedAlbum,
                        trackIndex = nextTrackIndex,
                        positionMs = nextPosMs
                    )
                }

                val updatedDuration = current.selectedAlbum.tracks.getOrNull(nextTrackIndex)?.durationMs ?: trackDuration

                _uiState.update { state ->
                    state.copy(
                        currentTrackIndex = nextTrackIndex,
                        isMotorOn = nextMotorOn,
                        isTonearmOnRecord = nextTonearmDown,
                        grooveProgress = nextGroove,
                        platterAngleDeg = nextAngle,
                        angularVelocityDegPerSec = nextVelocity,
                        scratchRate = nextScratchRate,
                        positionMs = nextPosMs,
                        durationMs = updatedDuration,
                        vuLeft = vuL,
                        vuRight = vuR,
                        sleepTimerOption = nextSleepOption,
                        sleepTimerRemainingMs = nextSleepRemaining
                    )
                }

                if (didChangeTrackInLoop) {
                    refreshUpNextQueue()
                }
                if (reachedSleepEndOfAlbum) {
                    showToast("Sleep timer: end of record reached.")
                }
            }
        }
    }

    // --- Album Cover Color Extraction ---

    fun requestAlbumColors(album: VinylAlbum) {
        val url = album.coverUrl?.takeIf { it.isNotBlank() } ?: return
        if (_uiState.value.extractedColorsByUrl.containsKey(url)) return

        AlbumColorExtractor.getCached(url)?.let { cached ->
            _uiState.update { state ->
                state.copy(
                    extractedColorsByUrl = state.extractedColorsByUrl + (url to (cached.accentArgb to cached.secondaryArgb))
                )
            }
            return
        }

        if (!inflightColorUrls.add(url)) return
        viewModelScope.launch {
            try {
                val extracted = AlbumColorExtractor.extractFromUrl(getApplication(), url)
                if (extracted != null) {
                    _uiState.update { state ->
                        state.copy(
                            extractedColorsByUrl = state.extractedColorsByUrl +
                                (url to (extracted.accentArgb to extracted.secondaryArgb))
                        )
                    }
                }
            } finally {
                inflightColorUrls.remove(url)
            }
        }
    }

    // --- Shelf Navigation, Sleeve Flip & Random Spin ---

    fun selectShelfFilter(filter: ShelfFilter) {
        _uiState.update {
            it.copy(
                shelfFilter = filter,
                shelfIndex = 0,
                isSleeveFlipped = false
            )
        }
    }

    fun setSearchQuery(query: String) {
        val clean = query.trim()
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                searchQuery = query,
                shelfIndex = 0,
                isSleeveFlipped = false,
                remoteSearchResults = if (clean.length < 2) emptyList() else it.remoteSearchResults,
                isSearchingSpotify = false
            )
        }
        if (clean.length < 2) return
        if (_uiState.value.spotifyState !is SpotifyConnectionState.Connected) return

        searchJob = viewModelScope.launch {
            delay(420L)
            _uiState.update { it.copy(isSearchingSpotify = true) }
            spotifyApi.searchCatalog(clean, limit = 10)
                .onSuccess { results ->
                    _uiState.update { state ->
                        if (state.searchQuery.trim() == clean) {
                            state.copy(
                                remoteSearchResults = results,
                                isSearchingSpotify = false,
                                shelfIndex = 0,
                                isSleeveFlipped = false
                            )
                        } else {
                            state.copy(isSearchingSpotify = false)
                        }
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isSearchingSpotify = false) }
                }
        }
    }

    fun onShelfIndexChanged(index: Int) {
        _uiState.update {
            if (it.shelfIndex == index) {
                it
            } else {
                it.copy(
                    shelfIndex = index,
                    isSleeveFlipped = false
                )
            }
        }
    }

    fun toggleSleeveFlip() {
        val current = _uiState.value
        val flippingToBack = !current.isSleeveFlipped
        _uiState.update { it.copy(isSleeveFlipped = flippingToBack) }
        if (flippingToBack) {
            val centered = _uiState.value.centeredShelfItem
            ensureTracksLoaded(centered)
        }
    }

    fun resetSleeveFlip() {
        if (_uiState.value.isSleeveFlipped) {
            _uiState.update { it.copy(isSleeveFlipped = false) }
        }
    }

    fun triggerRandomSpin() {
        val items = _uiState.value.visibleShelfItems
        if (items.size <= 1) {
            showToast("Add or show more records to spin the roulette")
            return
        }
        _uiState.update {
            it.copy(
                isSleeveFlipped = false,
                randomSpinNonce = it.randomSpinNonce + 1
            )
        }
    }

    private fun needsTrackFetch(album: VinylAlbum): Boolean {
        if (album.isDemo || album.id == "sp-liked-songs") return false
        return album.tracks.size <= 1 && album.tracks.firstOrNull()?.id?.endsWith("-loading") == true
    }

    fun ensureTracksLoaded(album: VinylAlbum) {
        if (album.isDemo || album.id == "sp-liked-songs") return
        val needsFetch = needsTrackFetch(album)
        if (album.itemType == VinylItemType.PLAYLIST && (album.tracks.size <= 1 || needsFetch)) {
            loadSpotifyPlaylistTracks(album)
        } else if ((album.itemType == VinylItemType.ALBUM || album.itemType == VinylItemType.SONG) && needsFetch) {
            loadSpotifyAlbumTracks(album)
        }
    }

    fun openTurntableForAlbum(album: VinylAlbum) {
        requestAlbumColors(album)
        val prevState = _uiState.value
        val targetSource = if (album.isDemo) PlaybackSource.DEMO_ENGINE else PlaybackSource.SPOTIFY_CONNECT
        val isSameAlbum = prevState.selectedAlbum.id == album.id
        val needsFetch = needsTrackFetch(album)

        val resolvedStartIdx = when {
            isSameAlbum -> prevState.currentTrackIndex
            needsFetch -> 0
            else -> album.initialTrackIndex.coerceIn(0, (album.tracks.size - 1).coerceAtLeast(0))
        }
        val startTrack = album.tracks.getOrNull(resolvedStartIdx) ?: album.tracks.firstOrNull()
        val shouldAutoPlay = prevState.settings.autoPlayOnLoad
        val motorOn = if (isSameAlbum && prevState.isActivelyPlaying) true else shouldAutoPlay
        val armDown = if (isSameAlbum && prevState.isActivelyPlaying) true else shouldAutoPlay
        val initialGroove = if (isSameAlbum) {
            prevState.grooveProgress
        } else {
            TurntablePhysics.trackPositionToGrooveProgress(album, resolvedStartIdx, 0L)
        }

        _uiState.update {
            it.copy(
                activeScreen = AppScreen.TURNTABLE,
                isSleeveFlipped = false,
                playbackSource = targetSource,
                selectedAlbum = album,
                currentTrackIndex = resolvedStartIdx,
                positionMs = if (isSameAlbum) it.positionMs else 0L,
                durationMs = if (isSameAlbum) it.durationMs else (startTrack?.durationMs ?: 180_000L),
                grooveProgress = initialGroove,
                isMotorOn = motorOn,
                isTonearmOnRecord = armDown
            )
        }

        if (!isSameAlbum && armDown) {
            maybePlayNeedleDropSfx()
        }

        if (album.isDemo) {
            spotifyPollJob?.cancel()
            if (!isSameAlbum && prevState.playbackSource == PlaybackSource.SPOTIFY_CONNECT && prevState.isActivelyPlaying) {
                pauseSpotifyRemote()
            }
            loadDemoTrackAsync(album, resolvedStartIdx, resetCursor = !isSameAlbum)
            refreshUpNextQueue()
        } else {
            ensureTracksLoaded(album)
            if (motorOn && armDown) {
                val spotifyStartIndex = if (!isSameAlbum && needsFetch) {
                    album.initialTrackIndex
                } else {
                    resolvedStartIdx
                }
                playCurrentSpotifyTrack(trackIndexOverride = spotifyStartIndex)
            } else if (!isSameAlbum && prevState.playbackSource == PlaybackSource.SPOTIFY_CONNECT && prevState.isActivelyPlaying) {
                pauseSpotifyRemote()
            }
            startSpotifyPolling()
            refreshUpNextQueue()
        }
    }

    fun returnToShelf() {
        _uiState.update {
            it.copy(
                activeScreen = AppScreen.SHELF,
                isSleeveFlipped = false
            )
        }
    }

    // --- Save / Remove Spotify Album ---

    fun toggleSaveAlbum(album: VinylAlbum) {
        if (album.isDemo || album.itemType == VinylItemType.PLAYLIST || album.id == "sp-liked-songs") return
        val state = _uiState.value
        if (state.spotifyState !is SpotifyConnectionState.Connected) {
            showToast("Connect Spotify in Settings to save albums.")
            return
        }
        val rawId = (album.rawSpotifyAlbumId ?: album.id.removePrefix("sp-album-")).trim()
        if (rawId.isBlank()) return
        val albumUri = if (album.uri.startsWith("spotify:album:")) album.uri else "spotify:album:$rawId"
        val wasSaved = state.isAlbumSavedInSpotify(album)

        // Optimistic update
        _uiState.update { current ->
            val updatedIds = if (wasSaved) {
                current.savedAlbumIds - rawId - album.id
            } else {
                current.savedAlbumIds + rawId
            }
            val updatedCatalog = if (wasSaved) {
                current.allCatalogItems.filterNot {
                    !it.isDemo && (it.rawSpotifyAlbumId == rawId || it.id == "sp-album-$rawId")
                }
            } else if (album.itemType == VinylItemType.ALBUM &&
                current.allCatalogItems.none { it.id == "sp-album-$rawId" || it.rawSpotifyAlbumId == rawId }
            ) {
                listOf(album.copy(id = "sp-album-$rawId", catalogCode = "SPOTIFY LP", genre = "Saved Album")) +
                    current.allCatalogItems
            } else {
                current.allCatalogItems
            }
            current.copy(
                savedAlbumIds = updatedIds,
                allCatalogItems = updatedCatalog
            )
        }

        viewModelScope.launch {
            val result = if (wasSaved) {
                spotifyApi.removeAlbumFromLibrary(albumUri, rawId)
            } else {
                spotifyApi.saveAlbumToLibrary(albumUri, rawId)
            }
            result.onSuccess {
                showToast(
                    if (wasSaved) "Removed from Spotify Library"
                    else "Saved to Spotify Library ♥"
                )
            }.onFailure { err ->
                // Revert optimistic savedAlbumIds
                _uiState.update { current ->
                    val reverted = if (wasSaved) current.savedAlbumIds + rawId else current.savedAlbumIds - rawId
                    current.copy(savedAlbumIds = reverted)
                }
                showToast(err.message ?: "Could not update Spotify Library")
            }
        }
    }

    // --- Sleep Timer & Up Next Queue ---

    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        when (option) {
            SleepTimerOption.OFF -> {
                _uiState.update {
                    it.copy(sleepTimerOption = SleepTimerOption.OFF, sleepTimerRemainingMs = 0L)
                }
            }
            SleepTimerOption.END_OF_ALBUM -> {
                _uiState.update {
                    it.copy(sleepTimerOption = SleepTimerOption.END_OF_ALBUM, sleepTimerRemainingMs = -1L)
                }
                showToast("Sleep timer: stops at end of record")
            }
            else -> {
                val duration = option.durationMs
                val deadlineMs = SystemClock.elapsedRealtime() + duration
                _uiState.update {
                    it.copy(sleepTimerOption = option, sleepTimerRemainingMs = duration)
                }
                showToast("Sleep timer set for ${option.label}")
                sleepTimerJob = viewModelScope.launch {
                    while (isActive) {
                        delay(1000L)
                        val remaining = (deadlineMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                        if (remaining <= 0L) {
                            stopPlaybackForSleepTimer()
                            break
                        } else {
                            _uiState.update { it.copy(sleepTimerRemainingMs = remaining) }
                        }
                    }
                }
            }
        }
    }

    private fun stopPlaybackForSleepTimer() {
        val wasSpotify = _uiState.value.playbackSource == PlaybackSource.SPOTIFY_CONNECT
        _uiState.update {
            it.copy(
                isMotorOn = false,
                isTonearmOnRecord = false,
                sleepTimerOption = SleepTimerOption.OFF,
                sleepTimerRemainingMs = 0L
            )
        }
        if (wasSpotify) {
            pauseSpotifyRemote()
        }
        showToast("Sleep timer finished — turntable stopped.")
    }

    private fun computeLocalUpNext(state: TurntableUiState): List<VinylTrack> {
        val tracks = state.selectedAlbum.tracks
        if (tracks.isEmpty()) return emptyList()
        val after = if (state.currentTrackIndex + 1 <= tracks.lastIndex) {
            tracks.subList(state.currentTrackIndex + 1, tracks.size)
        } else {
            emptyList()
        }
        val wrapped = if (state.repeatMode == RepeatMode.ALBUM && state.currentTrackIndex > 0) {
            tracks.subList(0, state.currentTrackIndex.coerceAtMost(tracks.size))
        } else {
            emptyList()
        }
        return (after + wrapped)
            .filterNot { it.id.endsWith("-loading") }
            .take(12)
    }

    fun refreshUpNextQueue() {
        val current = _uiState.value
        val localFallback = computeLocalUpNext(current)
        if (current.playbackSource == PlaybackSource.DEMO_ENGINE ||
            current.spotifyState !is SpotifyConnectionState.Connected
        ) {
            _uiState.update { it.copy(upNextQueue = localFallback) }
            return
        }

        if (current.upNextQueue.isEmpty() && localFallback.isNotEmpty()) {
            _uiState.update { it.copy(upNextQueue = localFallback) }
        }
        viewModelScope.launch {
            spotifyApi.getPlaybackQueue()
                .onSuccess { remoteQueue ->
                    _uiState.update { state ->
                        val fallback = computeLocalUpNext(state)
                        state.copy(upNextQueue = remoteQueue.ifEmpty { fallback })
                    }
                }
                .onFailure {
                    _uiState.update { state ->
                        state.copy(upNextQueue = computeLocalUpNext(state))
                    }
                }
        }
    }

    // --- Transport, Seek, Shuffle, Repeat & Volume ---

    fun toggleMotorAndPlay() {
        val state = _uiState.value
        val wasTonearmDown = state.isTonearmOnRecord
        val turningOn = !(state.isMotorOn && state.isTonearmOnRecord)
        _uiState.update {
            it.copy(
                isMotorOn = turningOn,
                isTonearmOnRecord = turningOn || it.isTonearmOnRecord
            )
        }
        if (turningOn && !wasTonearmDown) {
            maybePlayNeedleDropSfx()
        }
        if (state.playbackSource == PlaybackSource.SPOTIFY_CONNECT) {
            if (turningOn) playCurrentSpotifyTrack() else pauseSpotifyRemote()
        }
    }

    fun skipNextTrack() {
        val state = _uiState.value
        val tracks = state.selectedAlbum.tracks
        if (tracks.isEmpty()) return

        val nextIdx = if (state.isShuffled && tracks.size > 1) {
            val pool = tracks.indices.filter { it != state.currentTrackIndex }
            pool[Random.nextInt(pool.size)]
        } else {
            (state.currentTrackIndex + 1) % tracks.size
        }

        val nextTrack = tracks[nextIdx]
        val groove = TurntablePhysics.trackPositionToGrooveProgress(state.selectedAlbum, nextIdx, 0L)
        _uiState.update {
            it.copy(
                currentTrackIndex = nextIdx,
                positionMs = 0L,
                durationMs = nextTrack.durationMs,
                grooveProgress = groove,
                isMotorOn = true,
                isTonearmOnRecord = true
            )
        }

        if (state.playbackSource == PlaybackSource.DEMO_ENGINE) {
            loadDemoTrackAsync(state.selectedAlbum, nextIdx, resetCursor = true)
            refreshUpNextQueue()
        } else {
            viewModelScope.launch {
                spotifyApi.skipNext(resolveDeviceId())
                    .onSuccess { refreshUpNextQueue() }
                    .onFailure {
                        playCurrentSpotifyTrack()
                        refreshUpNextQueue()
                    }
            }
        }
    }

    fun skipPreviousTrack() {
        val state = _uiState.value
        val tracks = state.selectedAlbum.tracks
        if (tracks.isEmpty()) return

        if (state.positionMs > 3500L) {
            seekToPositionMs(0L, commitRemote = true)
            return
        }

        val prevIdx = if (state.currentTrackIndex > 0) state.currentTrackIndex - 1 else tracks.lastIndex
        val prevTrack = tracks[prevIdx]
        val groove = TurntablePhysics.trackPositionToGrooveProgress(state.selectedAlbum, prevIdx, 0L)
        _uiState.update {
            it.copy(
                currentTrackIndex = prevIdx,
                positionMs = 0L,
                durationMs = prevTrack.durationMs,
                grooveProgress = groove,
                isMotorOn = true,
                isTonearmOnRecord = true
            )
        }

        if (state.playbackSource == PlaybackSource.DEMO_ENGINE) {
            loadDemoTrackAsync(state.selectedAlbum, prevIdx, resetCursor = true)
            refreshUpNextQueue()
        } else {
            viewModelScope.launch {
                spotifyApi.skipPrevious(resolveDeviceId())
                    .onSuccess { refreshUpNextQueue() }
                    .onFailure {
                        playCurrentSpotifyTrack()
                        refreshUpNextQueue()
                    }
            }
        }
    }

    fun seekToPositionMs(positionMs: Long, commitRemote: Boolean = true) {
        val state = _uiState.value
        val clamped = positionMs.coerceIn(0L, state.durationMs.coerceAtLeast(1L))
        val groove = TurntablePhysics.trackPositionToGrooveProgress(
            album = state.selectedAlbum,
            trackIndex = state.currentTrackIndex,
            positionMs = clamped
        )
        _uiState.update {
            it.copy(
                positionMs = clamped,
                grooveProgress = groove
            )
        }
        if (state.playbackSource == PlaybackSource.DEMO_ENGINE) {
            val fraction = if (state.durationMs > 0L) clamped.toFloat() / state.durationMs else 0f
            audioEngine.seekToFraction(fraction)
        } else if (commitRemote) {
            viewModelScope.launch {
                spotifyApi.seek(clamped, resolveDeviceId()).onFailure { showToast(it.message ?: "Seek failed") }
            }
        }
    }

    fun toggleShuffle() {
        val next = !_uiState.value.isShuffled
        _uiState.update { it.copy(isShuffled = next) }
        if (_uiState.value.playbackSource == PlaybackSource.SPOTIFY_CONNECT) {
            viewModelScope.launch {
                spotifyApi.setShuffle(next, resolveDeviceId())
                    .onSuccess { refreshUpNextQueue() }
                    .onFailure { showToast(it.message ?: "Shuffle failed") }
            }
        } else {
            refreshUpNextQueue()
        }
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALBUM
            RepeatMode.ALBUM -> RepeatMode.TRACK
            RepeatMode.TRACK -> RepeatMode.OFF
        }
        _uiState.update { it.copy(repeatMode = next) }
        if (_uiState.value.playbackSource == PlaybackSource.SPOTIFY_CONNECT) {
            viewModelScope.launch {
                spotifyApi.setRepeat(next.spotifyApiState, resolveDeviceId())
                    .onSuccess { refreshUpNextQueue() }
                    .onFailure { showToast(it.message ?: "Repeat change failed") }
            }
        } else {
            refreshUpNextQueue()
        }
    }

    fun setVolume(volume: Float, commitRemote: Boolean = true) {
        val clamped = volume.coerceIn(0f, 1f)
        _uiState.update { it.copy(volume = clamped) }
        if (_uiState.value.playbackSource == PlaybackSource.SPOTIFY_CONNECT && commitRemote) {
            val connected = _uiState.value.spotifyState as? SpotifyConnectionState.Connected
            val dev = connected?.devices?.firstOrNull { it.id == resolveDeviceId() }
            if (dev != null && !dev.supportsVolume) {
                showToast("${dev.name} uses its own remote for volume.")
                return
            }
            viewModelScope.launch {
                spotifyApi.setVolume((clamped * 100f).toInt(), resolveDeviceId())
                    .onFailure { showToast(it.message ?: "Volume adjustment not supported on this device") }
            }
        }
    }

    fun selectSpotifyDevice(deviceId: String) {
        val connected = _uiState.value.spotifyState as? SpotifyConnectionState.Connected ?: return
        val targetDevice = connected.devices.firstOrNull { it.id == deviceId } ?: return
        _uiState.update { state ->
            val updatedDevices = connected.devices.map { it.copy(isActive = it.id == deviceId) }
            state.copy(
                selectedDeviceId = deviceId,
                volume = (targetDevice.volumePercent / 100f).coerceIn(0f, 1f),
                spotifyState = connected.copy(
                    devices = updatedDevices,
                    activeDeviceName = targetDevice.name
                )
            )
        }
        viewModelScope.launch {
            spotifyApi.transferPlayback(deviceId, play = _uiState.value.isActivelyPlaying)
                .onSuccess { showToast("Switched Spotify playback to ${targetDevice.name}") }
                .onFailure { showToast(it.message ?: "Could not transfer playback") }
        }
    }

    private var pendingSelectLocalDevice: Boolean = false

    fun wakeSpotifyOnThisDevice(context: Context) {
        pendingSelectLocalDevice = true
        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage("com.spotify.music")?.apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val uriIntent = android.content.Intent(
            android.content.Intent.ACTION_VIEW,
            Uri.parse("spotify:")
        ).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val launched = runCatching {
            when {
                launchIntent != null -> context.startActivity(launchIntent)
                else -> context.startActivity(uriIntent)
            }
            true
        }.getOrDefault(false)

        if (launched) {
            showToast("Play/tap once in Spotify to wake this tablet, then switch back to Scratchify!")
        } else {
            pendingSelectLocalDevice = false
            showToast("Spotify app isn't installed on this tablet. Install Spotify from Google Play first.")
        }
    }

    fun onAppResumed() {
        val state = _uiState.value
        if (state.spotifyState !is SpotifyConnectionState.Connected) return
        viewModelScope.launch {
            refreshDevicesAndMaybeSelectLocal()
            if (pendingSelectLocalDevice) {
                delay(1600L)
                refreshDevicesAndMaybeSelectLocal()
                pendingSelectLocalDevice = false
            }
        }
    }

    private suspend fun refreshDevicesAndMaybeSelectLocal() {
        val connected = _uiState.value.spotifyState as? SpotifyConnectionState.Connected ?: return
        spotifyApi.getDevices().onSuccess { devices ->
            val modelName = android.os.Build.MODEL.orEmpty()
            val localDevice = devices.firstOrNull { dev ->
                dev.name.contains(modelName, ignoreCase = true) ||
                    dev.type.equals("Tablet", ignoreCase = true) ||
                    dev.type.equals("Smartphone", ignoreCase = true)
            }
            val active = if (pendingSelectLocalDevice && localDevice != null) {
                localDevice
            } else {
                devices.firstOrNull { it.isActive } ?: devices.firstOrNull()
            }

            _uiState.update {
                it.copy(
                    selectedDeviceId = active?.id ?: it.selectedDeviceId,
                    volume = active?.let { d -> (d.volumePercent / 100f).coerceIn(0f, 1f) } ?: it.volume,
                    spotifyState = connected.copy(
                        devices = devices,
                        activeDeviceName = active?.name
                    )
                )
            }

            if (pendingSelectLocalDevice && localDevice != null) {
                pendingSelectLocalDevice = false
                spotifyApi.transferPlayback(localDevice.id, play = _uiState.value.isActivelyPlaying)
                    .onSuccess { showToast("Connected to this device: ${localDevice.name}") }
            }
        }
    }

    fun refreshSpotifyDevices() {
        viewModelScope.launch {
            refreshDevicesAndMaybeSelectLocal()
        }
    }

    fun toggleTonearm() {
        val state = _uiState.value
        val dropping = !state.isTonearmOnRecord
        _uiState.update {
            it.copy(
                isTonearmOnRecord = dropping,
                isMotorOn = if (dropping) true else it.isMotorOn
            )
        }
        if (dropping) {
            maybePlayNeedleDropSfx()
        }
        if (state.playbackSource == PlaybackSource.SPOTIFY_CONNECT) {
            if (dropping) playCurrentSpotifyTrack() else pauseSpotifyRemote()
        }
    }

    fun setRpmMode(mode: RpmMode) {
        _uiState.update { it.copy(rpmMode = mode) }
    }

    fun setPitchPercent(percent: Float) {
        _uiState.update { it.copy(pitchPercent = percent.coerceIn(-16f, 16f)) }
    }

    fun resetPitchQuartzLock() {
        _uiState.update { it.copy(pitchPercent = 0f) }
    }

    fun setCrackleLevel(level: Float) {
        _uiState.update { it.copy(crackleLevel = level.coerceIn(0f, 1f)) }
    }

    fun onPlatterTouchStart() {
        lastScratchTouchTimeNs = System.nanoTime()
        _uiState.update { it.copy(isScratching = true, scratchRate = 0f) }
    }

    fun onPlatterRotateDrag(deltaDeg: Float, dtSeconds: Float) {
        lastScratchTouchTimeNs = System.nanoTime()
        val state = _uiState.value
        val nominalDegPerSec = state.rpmMode.degreesPerSecond
        val rate = TurntablePhysics.scratchDeltaToPlaybackRate(deltaDeg, dtSeconds, nominalDegPerSec)

        val scrubDeltaMs = ((deltaDeg / 360f) * 6000f).toLong()
        val newPosMs = (state.positionMs + scrubDeltaMs).coerceIn(0L, state.durationMs)
        val newAngle = ((state.platterAngleDeg + deltaDeg) % 360f + 360f) % 360f

        _uiState.update {
            it.copy(
                isScratching = true,
                platterAngleDeg = newAngle,
                scratchRate = rate,
                positionMs = newPosMs,
                grooveProgress = TurntablePhysics.trackPositionToGrooveProgress(
                    album = it.selectedAlbum,
                    trackIndex = it.currentTrackIndex,
                    positionMs = newPosMs
                )
            )
        }
    }

    fun onPlatterTouchEnd() {
        val state = _uiState.value
        _uiState.update { it.copy(isScratching = false, scratchRate = 0f) }
        if (state.playbackSource == PlaybackSource.SPOTIFY_CONNECT && state.isTonearmOnRecord) {
            viewModelScope.launch {
                spotifyApi.seek(state.positionMs, resolveDeviceId())
                    .onFailure { showToast(it.message ?: "Seek failed") }
            }
        }
    }

    fun onTonearmDragStart() {
        _uiState.update { it.copy(isDraggingTonearm = true) }
    }

    fun onTonearmDragProgress(grooveProgress: Float) {
        val clamped = grooveProgress.coerceIn(0f, 0.995f)
        val state = _uiState.value
        val (trackIdx, trackPos) = TurntablePhysics.grooveProgressToTrackPosition(state.selectedAlbum, clamped)
        val trackDur = state.selectedAlbum.tracks.getOrNull(trackIdx)?.durationMs ?: state.durationMs
        _uiState.update {
            it.copy(
                isDraggingTonearm = true,
                isTonearmOnRecord = true,
                grooveProgress = clamped,
                currentTrackIndex = trackIdx,
                positionMs = trackPos,
                durationMs = trackDur
            )
        }
    }

    fun onTonearmDragEnd(droppedOnRecord: Boolean) {
        val state = _uiState.value
        _uiState.update {
            it.copy(
                isDraggingTonearm = false,
                isTonearmOnRecord = droppedOnRecord,
                isMotorOn = if (droppedOnRecord) true else it.isMotorOn
            )
        }
        if (droppedOnRecord) {
            maybePlayNeedleDropSfx()
            if (state.playbackSource == PlaybackSource.DEMO_ENGINE) {
                loadDemoTrackAsync(state.selectedAlbum, state.currentTrackIndex, resetCursor = false)
                val fraction = if (state.durationMs > 0) state.positionMs.toFloat() / state.durationMs else 0f
                audioEngine.seekToFraction(fraction)
            } else {
                playCurrentSpotifyTrack()
            }
            refreshUpNextQueue()
        } else if (state.playbackSource == PlaybackSource.SPOTIFY_CONNECT) {
            pauseSpotifyRemote()
        }
    }

    fun selectTrack(trackIndex: Int) {
        val state = _uiState.value
        val track = state.selectedAlbum.tracks.getOrNull(trackIndex) ?: return
        val wasTonearmDown = state.isTonearmOnRecord
        val groove = TurntablePhysics.trackPositionToGrooveProgress(state.selectedAlbum, trackIndex, 0L)
        _uiState.update {
            it.copy(
                currentTrackIndex = trackIndex,
                positionMs = 0L,
                durationMs = track.durationMs,
                grooveProgress = groove,
                isMotorOn = true,
                isTonearmOnRecord = true
            )
        }
        if (!wasTonearmDown) {
            maybePlayNeedleDropSfx()
        }
        if (state.playbackSource == PlaybackSource.DEMO_ENGINE) {
            loadDemoTrackAsync(state.selectedAlbum, trackIndex, resetCursor = true)
            refreshUpNextQueue()
        } else {
            playCurrentSpotifyTrack()
            refreshUpNextQueue()
        }
    }

    // --- Spotify Auth & Library ---

    fun openSettings() {
        _uiState.update { it.copy(showSettingsDialog = true) }
        if (_uiState.value.spotifyState is SpotifyConnectionState.Connected) {
            refreshSpotifyDevices()
        }
    }

    fun dismissSettings() {
        _uiState.update { it.copy(showSettingsDialog = false) }
    }

    fun saveSpotifyClientId(clientId: String) {
        authManager.saveClientId(clientId)
        _uiState.update { it.copy(spotifyClientId = clientId.trim()) }
    }

    fun startSpotifyLogin(activityContext: Context) {
        _uiState.update { it.copy(spotifyState = SpotifyConnectionState.Connecting) }
        authManager.launchLogin(activityContext).onFailure { err ->
            _uiState.update {
                it.copy(
                    spotifyState = SpotifyConnectionState.Error(err.message ?: "Unable to launch Spotify login"),
                    showSettingsDialog = true
                )
            }
        }
    }

    fun handleSpotifyCallback(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(spotifyState = SpotifyConnectionState.Connecting) }
            authManager.handleAuthCallback(uri)
                .onSuccess { fetchSpotifySessionAndLibrary(announce = true) }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(spotifyState = SpotifyConnectionState.Error(err.message ?: "Spotify login failed"))
                    }
                    showToast(err.message ?: "Spotify login failed")
                }
        }
    }

    fun refreshSpotifyLibrary() {
        viewModelScope.launch { fetchSpotifySessionAndLibrary(announce = true) }
    }

    fun disconnectSpotify() {
        spotifyPollJob?.cancel()
        authManager.disconnect()
        val demoItems = DemoCatalog.items
        _uiState.update {
            it.copy(
                spotifyState = SpotifyConnectionState.Disconnected,
                playbackSource = PlaybackSource.DEMO_ENGINE,
                selectedDeviceId = null,
                allCatalogItems = demoItems,
                recentAlbums = emptyList(),
                likedSongsAlbum = null,
                savedAlbumIds = emptySet(),
                upNextQueue = emptyList(),
                remoteSearchResults = emptyList(),
                selectedAlbum = demoItems.first(),
                shelfFilter = ShelfFilter.ALL,
                shelfIndex = 0,
                isSleeveFlipped = false,
                currentTrackIndex = 0,
                positionMs = 0L,
                durationMs = demoItems.first().tracks.first().durationMs,
                isMotorOn = false,
                isTonearmOnRecord = false
            )
        }
        loadDemoTrackAsync(demoItems.first(), 0, resetCursor = true)
        refreshUpNextQueue()
        showToast("Disconnected from Spotify.")
    }

    private fun connectExistingSpotifySession() {
        viewModelScope.launch { fetchSpotifySessionAndLibrary(announce = false) }
    }

    private suspend fun fetchSpotifySessionAndLibrary(announce: Boolean) {
        _uiState.update { it.copy(isLoadingSpotifyLibrary = true) }
        val user = spotifyApi.getCurrentUser().getOrElse { err ->
            _uiState.update {
                it.copy(
                    isLoadingSpotifyLibrary = false,
                    spotifyState = SpotifyConnectionState.Error(err.message ?: "Failed to load Spotify profile")
                )
            }
            return
        }

        val devicesDeferred = viewModelScope.async { spotifyApi.getDevices().getOrDefault(emptyList()) }
        val albumsDeferred = viewModelScope.async { spotifyApi.getSavedAlbums().getOrDefault(emptyList()) }
        val playlistsDeferred = viewModelScope.async { spotifyApi.getUserPlaylists().getOrDefault(emptyList()) }
        val recentDeferred = viewModelScope.async { spotifyApi.getRecentlyPlayedAlbums().getOrDefault(emptyList()) }
        val likedDeferred = viewModelScope.async { spotifyApi.getLikedSongsAlbum().getOrNull() }

        val devices = devicesDeferred.await()
        val savedAlbums = albumsDeferred.await()
        val playlists = playlistsDeferred.await()
        val recentAlbums = recentDeferred.await()
        val likedSongs = likedDeferred.await()
        val activeDevice = devices.firstOrNull { it.isActive } ?: devices.firstOrNull()

        val savedIds = savedAlbums.mapNotNull { album ->
            (album.rawSpotifyAlbumId ?: album.id.removePrefix("sp-album-")).takeIf { it.isNotBlank() }
        }.toSet()

        val combinedCatalog = savedAlbums + playlists + DemoCatalog.items

        _uiState.update { state ->
            state.copy(
                spotifyState = SpotifyConnectionState.Connected(
                    user = user,
                    devices = devices,
                    activeDeviceName = activeDevice?.name
                ),
                selectedDeviceId = activeDevice?.id,
                isLoadingSpotifyLibrary = false,
                showSettingsDialog = false,
                allCatalogItems = combinedCatalog,
                recentAlbums = recentAlbums,
                likedSongsAlbum = likedSongs,
                savedAlbumIds = savedIds,
                shelfIndex = 0,
                isSleeveFlipped = false
            )
        }

        if (announce) {
            showToast("Loaded ${savedAlbums.size} albums & ${playlists.size} playlists from Spotify!")
        }
    }

    private fun loadSpotifyPlaylistTracks(playlist: VinylAlbum) {
        val rawId = playlist.id.removePrefix("sp-playlist-")
        if (rawId.isBlank()) return
        viewModelScope.launch {
            spotifyApi.getPlaylistTracks(rawId).onSuccess { loadedTracks ->
                if (loadedTracks.isNotEmpty()) {
                    updateAlbumTracksInState(playlist, loadedTracks)
                }
            }
        }
    }

    private fun loadSpotifyAlbumTracks(album: VinylAlbum) {
        val rawId = (album.rawSpotifyAlbumId ?: album.id.removePrefix("sp-album-")).trim()
        if (rawId.isBlank()) return
        val fallbackArtist = album.artist.substringBefore(" · ").trim()
        viewModelScope.launch {
            spotifyApi.getAlbumTracks(rawId, artistFallback = fallbackArtist).onSuccess { loadedTracks ->
                if (loadedTracks.isNotEmpty()) {
                    updateAlbumTracksInState(album, loadedTracks)
                }
            }
        }
    }

    private fun updateAlbumTracksInState(target: VinylAlbum, loadedTracks: List<VinylTrack>) {
        val wasPlaceholder = needsTrackFetch(target)
        _uiState.update { state ->
            val updated = target.copy(
                tracks = loadedTracks,
                totalTrackCount = loadedTracks.size
            )
            val isSelected = state.selectedAlbum.id == target.id
            val nextTrackIdx = if (isSelected) {
                if (wasPlaceholder && state.currentTrackIndex == 0 && target.initialTrackIndex > 0) {
                    target.initialTrackIndex.coerceIn(0, loadedTracks.lastIndex)
                } else {
                    state.currentTrackIndex.coerceIn(0, loadedTracks.lastIndex)
                }
            } else {
                state.currentTrackIndex
            }
            val nextDuration = if (isSelected) {
                loadedTracks.getOrNull(nextTrackIdx)?.durationMs ?: state.durationMs
            } else {
                state.durationMs
            }
            val nextGroove = if (isSelected && !state.isDraggingTonearm) {
                TurntablePhysics.trackPositionToGrooveProgress(updated, nextTrackIdx, state.positionMs)
            } else {
                state.grooveProgress
            }

            state.copy(
                allCatalogItems = state.allCatalogItems.map { if (it.id == target.id) updated else it },
                remoteSearchResults = state.remoteSearchResults.map { if (it.id == target.id) updated else it },
                recentAlbums = state.recentAlbums.map { if (it.id == target.id) updated else it },
                selectedAlbum = if (isSelected) updated else state.selectedAlbum,
                currentTrackIndex = nextTrackIdx,
                durationMs = nextDuration,
                grooveProgress = nextGroove
            )
        }
        if (_uiState.value.selectedAlbum.id == target.id) {
            refreshUpNextQueue()
        }
    }

    private fun startSpotifyPolling() {
        spotifyPollJob?.cancel()
        spotifyPollJob = viewModelScope.launch {
            while (isActive && _uiState.value.playbackSource == PlaybackSource.SPOTIFY_CONNECT) {
                delay(4500L)
                val state = _uiState.value
                if (state.isScratching || state.isDraggingTonearm) continue
                spotifyApi.getPlaybackState().onSuccess { snap ->
                    if (snap != null) {
                        var trackChanged = false
                        _uiState.update { current ->
                            val matchingTrackIdx = current.selectedAlbum.tracks
                                .indexOfFirst { it.id == snap.trackId }
                                .takeIf { it >= 0 } ?: current.currentTrackIndex
                            trackChanged = matchingTrackIdx != current.currentTrackIndex
                            val updatedConnection = (current.spotifyState as? SpotifyConnectionState.Connected)
                                ?.copy(activeDeviceName = snap.deviceName ?: current.spotifyState.activeDeviceName)
                                ?: current.spotifyState
                            val clearEndLpSleep = current.sleepTimerOption == SleepTimerOption.END_OF_ALBUM &&
                                !snap.isPlaying &&
                                current.isMotorOn &&
                                current.currentTrackIndex >= current.selectedAlbum.tracks.lastIndex
                            current.copy(
                                isMotorOn = snap.isPlaying,
                                isTonearmOnRecord = snap.isPlaying,
                                currentTrackIndex = matchingTrackIdx,
                                positionMs = snap.progressMs,
                                durationMs = snap.durationMs.coerceAtLeast(1L),
                                spotifyState = updatedConnection,
                                sleepTimerOption = if (clearEndLpSleep) SleepTimerOption.OFF else current.sleepTimerOption,
                                sleepTimerRemainingMs = if (clearEndLpSleep) 0L else current.sleepTimerRemainingMs
                            )
                        }
                        if (trackChanged) {
                            refreshUpNextQueue()
                        }
                    }
                }
            }
        }
    }

    private fun resolveDeviceId(): String? {
        val state = _uiState.value
        val connected = state.spotifyState as? SpotifyConnectionState.Connected
        return state.selectedDeviceId
            ?: connected?.devices?.firstOrNull { it.isActive }?.id
            ?: connected?.devices?.firstOrNull()?.id
    }

    private fun playCurrentSpotifyTrack(trackIndexOverride: Int? = null) {
        val state = _uiState.value
        val album = state.selectedAlbum
        val targetIndex = (trackIndexOverride ?: state.currentTrackIndex).coerceAtLeast(0)
        viewModelScope.launch {
            val result = if (album.id == "sp-liked-songs") {
                val uris = album.tracks.map { it.uri }.filter { it.isNotBlank() }
                spotifyApi.playTrackUris(
                    trackUris = uris,
                    startIndex = targetIndex,
                    positionMs = state.positionMs,
                    deviceId = resolveDeviceId()
                )
            } else {
                spotifyApi.playContext(
                    contextUri = album.uri,
                    trackIndex = targetIndex,
                    positionMs = state.positionMs,
                    deviceId = resolveDeviceId()
                )
            }
            result
                .onSuccess { refreshUpNextQueue() }
                .onFailure { err ->
                    showToast(err.message ?: "Could not start Spotify playback")
                }
        }
    }

    private fun pauseSpotifyRemote() {
        viewModelScope.launch {
            spotifyApi.pause(resolveDeviceId()).onFailure { err ->
                showToast(err.message ?: "Could not pause Spotify")
            }
        }
    }

    private fun loadDemoTrackAsync(album: VinylAlbum, trackIndex: Int, resetCursor: Boolean) {
        val track = album.tracks.getOrNull(trackIndex) ?: return
        val style = album.synthStyle ?: DemoSynthStyle.JAZZ_HOP
        viewModelScope.launch(Dispatchers.Default) {
            audioEngine.loadTrack(
                style = style,
                bpm = track.bpm,
                seed = track.synthSeed,
                resetCursor = resetCursor
            )
        }
    }

    private fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(statusToast = message) }
        toastJob = viewModelScope.launch {
            delay(4200L)
            _uiState.update { it.copy(statusToast = null) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        spotifyPollJob?.cancel()
        sleepTimerJob?.cancel()
        audioEngine.stop()
    }
}
