package com.groovedeck.app.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.groovedeck.app.audio.TurntablePhysics
import com.groovedeck.app.audio.VinylAudioEngine
import com.groovedeck.app.model.AppScreen
import com.groovedeck.app.model.DemoCatalog
import com.groovedeck.app.model.DemoSynthStyle
import com.groovedeck.app.model.PlaybackSource
import com.groovedeck.app.model.RepeatMode
import com.groovedeck.app.model.RpmMode
import com.groovedeck.app.model.ShelfFilter
import com.groovedeck.app.model.SpotifyConnectionState
import com.groovedeck.app.model.ThemeMode
import com.groovedeck.app.model.TurntableUiState
import com.groovedeck.app.model.VinylAlbum
import com.groovedeck.app.model.VinylItemType
import com.groovedeck.app.model.VinylStyle
import com.groovedeck.app.spotify.SpotifyApiClient
import com.groovedeck.app.spotify.SpotifyAuthManager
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
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

class TurntableViewModel(application: Application) : AndroidViewModel(application) {

    private val audioEngine = VinylAudioEngine()
    private val authManager = SpotifyAuthManager(application)
    private val spotifyApi = SpotifyApiClient(authManager)
    private val uiPrefs = application.getSharedPreferences("groovedeck_ui_prefs", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        TurntableUiState(
            spotifyClientId = authManager.getClientId(),
            themeMode = if (uiPrefs.getString("theme_mode", "DARK") == "LIGHT") {
                ThemeMode.LIGHT
            } else {
                ThemeMode.DARK
            },
            vinylStyle = if (uiPrefs.getString("vinyl_style", "PICTURE_DISC") == "CLASSIC_VINYL") {
                VinylStyle.CLASSIC_VINYL
            } else {
                VinylStyle.PICTURE_DISC
            }
        )
    )
    val uiState: StateFlow<TurntableUiState> = _uiState.asStateFlow()

    private var spotifyPollJob: Job? = null
    private var toastJob: Job? = null
    private var lastScratchTouchTimeNs: Long = 0L

    init {
        audioEngine.start()
        loadDemoTrackAsync(DemoCatalog.items.first(), 0, resetCursor = true)
        startPhysicsLoop()

        if (authManager.hasSession() && authManager.getClientId().isNotBlank()) {
            connectExistingSpotifySession()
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

                var nextAngle = current.platterAngleDeg
                var nextVelocity = current.angularVelocityDegPerSec
                var nextPosMs = current.positionMs
                var nextTrackIndex = current.currentTrackIndex
                var nextMotorOn = current.isMotorOn
                var nextTonearmDown = current.isTonearmOnRecord
                var nextScratchRate = current.scratchRate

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
                    nextAngle = (current.platterAngleDeg + nextVelocity * dt) % 360f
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
                        when {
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
                                if (current.playbackSource == PlaybackSource.DEMO_ENGINE) {
                                    loadDemoTrackAsync(current.selectedAlbum, nextTrackIndex, resetCursor = true)
                                }
                            }
                            nextTrackIndex < current.selectedAlbum.tracks.lastIndex -> {
                                nextTrackIndex += 1
                                nextPosMs = 0L
                                if (current.playbackSource == PlaybackSource.DEMO_ENGINE) {
                                    loadDemoTrackAsync(current.selectedAlbum, nextTrackIndex, resetCursor = true)
                                }
                            }
                            current.repeatMode == RepeatMode.ALBUM -> {
                                nextTrackIndex = 0
                                nextPosMs = 0L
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
                        vuRight = vuR
                    )
                }
            }
        }
    }

    // --- Shelf Navigation & Appearance ---

    fun selectShelfFilter(filter: ShelfFilter) {
        _uiState.update {
            it.copy(
                shelfFilter = filter,
                shelfIndex = 0,
                showAlbumInfoOverlay = false
            )
        }
    }

    private var searchJob: Job? = null

    fun setSearchQuery(query: String) {
        val clean = query.trim()
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                searchQuery = query,
                shelfIndex = 0,
                showAlbumInfoOverlay = false,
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
                                shelfIndex = 0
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

    fun setThemeMode(mode: ThemeMode) {
        uiPrefs.edit().putString("theme_mode", mode.name).apply()
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setVinylStyle(style: VinylStyle) {
        uiPrefs.edit().putString("vinyl_style", style.name).apply()
        _uiState.update { it.copy(vinylStyle = style) }
    }

    fun onShelfIndexChanged(index: Int) {
        _uiState.update {
            it.copy(
                shelfIndex = index,
                showAlbumInfoOverlay = false
            )
        }
    }

    fun toggleAlbumInfoOverlay() {
        _uiState.update { it.copy(showAlbumInfoOverlay = !it.showAlbumInfoOverlay) }
    }

    fun dismissAlbumInfoOverlay() {
        if (_uiState.value.showAlbumInfoOverlay) {
            _uiState.update { it.copy(showAlbumInfoOverlay = false) }
        }
    }

    fun openTurntableForAlbum(album: VinylAlbum) {
        val targetSource = if (album.isDemo) PlaybackSource.DEMO_ENGINE else PlaybackSource.SPOTIFY_CONNECT
        val isSameAlbum = _uiState.value.selectedAlbum.id == album.id
        val firstTrack = album.tracks.firstOrNull()

        _uiState.update {
            it.copy(
                activeScreen = AppScreen.TURNTABLE,
                showAlbumInfoOverlay = false,
                playbackSource = targetSource,
                selectedAlbum = album,
                currentTrackIndex = if (isSameAlbum) it.currentTrackIndex else 0,
                positionMs = if (isSameAlbum) it.positionMs else 0L,
                durationMs = if (isSameAlbum) it.durationMs else (firstTrack?.durationMs ?: 180_000L),
                grooveProgress = if (isSameAlbum) it.grooveProgress else 0f,
                isMotorOn = true,
                isTonearmOnRecord = true
            )
        }

        if (album.isDemo) {
            spotifyPollJob?.cancel()
            loadDemoTrackAsync(album, if (isSameAlbum) _uiState.value.currentTrackIndex else 0, resetCursor = !isSameAlbum)
        } else {
            val needsTrackFetch = album.tracks.size <= 1 &&
                album.tracks.firstOrNull()?.id?.endsWith("-loading") == true
            if (album.itemType == VinylItemType.PLAYLIST && (album.tracks.size <= 1 || needsTrackFetch)) {
                loadSpotifyPlaylistTracks(album)
            } else if (album.itemType == VinylItemType.ALBUM && needsTrackFetch) {
                loadSpotifyAlbumTracks(album)
            }
            playCurrentSpotifyTrack()
            startSpotifyPolling()
        }
    }

    fun returnToShelf() {
        _uiState.update {
            it.copy(
                activeScreen = AppScreen.SHELF,
                showAlbumInfoOverlay = false
            )
        }
    }

    // --- Transport, Seek, Shuffle, Repeat & Volume ---

    fun toggleMotorAndPlay() {
        val state = _uiState.value
        val turningOn = !(state.isMotorOn && state.isTonearmOnRecord)
        _uiState.update {
            it.copy(
                isMotorOn = turningOn,
                isTonearmOnRecord = turningOn || it.isTonearmOnRecord
            )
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
        } else {
            viewModelScope.launch {
                spotifyApi.skipNext(resolveDeviceId()).onFailure {
                    playCurrentSpotifyTrack()
                }
            }
        }
    }

    fun skipPreviousTrack() {
        val state = _uiState.value
        val tracks = state.selectedAlbum.tracks
        if (tracks.isEmpty()) return

        // Standard player behavior: if > 3 seconds into track, restart current track; otherwise go previous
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
        } else {
            viewModelScope.launch {
                spotifyApi.skipPrevious(resolveDeviceId()).onFailure {
                    playCurrentSpotifyTrack()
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
                spotifyApi.setShuffle(next, resolveDeviceId()).onFailure { showToast(it.message ?: "Shuffle failed") }
            }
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
                    .onFailure { showToast(it.message ?: "Repeat change failed") }
            }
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
            if (state.playbackSource == PlaybackSource.DEMO_ENGINE) {
                loadDemoTrackAsync(state.selectedAlbum, state.currentTrackIndex, resetCursor = false)
                val fraction = if (state.durationMs > 0) state.positionMs.toFloat() / state.durationMs else 0f
                audioEngine.seekToFraction(fraction)
            } else {
                playCurrentSpotifyTrack()
            }
        } else if (state.playbackSource == PlaybackSource.SPOTIFY_CONNECT) {
            pauseSpotifyRemote()
        }
    }

    fun selectTrack(trackIndex: Int) {
        val state = _uiState.value
        val track = state.selectedAlbum.tracks.getOrNull(trackIndex) ?: return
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
        if (state.playbackSource == PlaybackSource.DEMO_ENGINE) {
            loadDemoTrackAsync(state.selectedAlbum, trackIndex, resetCursor = true)
        } else {
            playCurrentSpotifyTrack()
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
                selectedAlbum = demoItems.first(),
                shelfFilter = ShelfFilter.ALL,
                shelfIndex = 0,
                currentTrackIndex = 0,
                positionMs = 0L,
                durationMs = demoItems.first().tracks.first().durationMs,
                isMotorOn = false,
                isTonearmOnRecord = false
            )
        }
        loadDemoTrackAsync(demoItems.first(), 0, resetCursor = true)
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

        val devices = devicesDeferred.await()
        val savedAlbums = albumsDeferred.await()
        val playlists = playlistsDeferred.await()
        val activeDevice = devices.firstOrNull { it.isActive } ?: devices.firstOrNull()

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
                shelfIndex = 0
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
        val rawId = album.id.removePrefix("sp-album-")
        if (rawId.isBlank()) return
        viewModelScope.launch {
            spotifyApi.getAlbumTracks(rawId, artistFallback = album.artist).onSuccess { loadedTracks ->
                if (loadedTracks.isNotEmpty()) {
                    updateAlbumTracksInState(album, loadedTracks)
                }
            }
        }
    }

    private fun updateAlbumTracksInState(target: VinylAlbum, loadedTracks: List<com.groovedeck.app.model.VinylTrack>) {
        _uiState.update { state ->
            val updated = target.copy(
                tracks = loadedTracks,
                totalTrackCount = loadedTracks.size
            )
            state.copy(
                allCatalogItems = state.allCatalogItems.map { if (it.id == target.id) updated else it },
                remoteSearchResults = state.remoteSearchResults.map { if (it.id == target.id) updated else it },
                selectedAlbum = if (state.selectedAlbum.id == target.id) updated else state.selectedAlbum,
                durationMs = if (state.selectedAlbum.id == target.id) {
                    loadedTracks.getOrNull(state.currentTrackIndex)?.durationMs ?: state.durationMs
                } else state.durationMs
            )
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
                        _uiState.update { current ->
                            val matchingTrackIdx = current.selectedAlbum.tracks
                                .indexOfFirst { it.id == snap.trackId }
                                .takeIf { it >= 0 } ?: current.currentTrackIndex
                            val updatedConnection = (current.spotifyState as? SpotifyConnectionState.Connected)
                                ?.copy(activeDeviceName = snap.deviceName ?: current.spotifyState.activeDeviceName)
                                ?: current.spotifyState
                            current.copy(
                                isMotorOn = snap.isPlaying,
                                isTonearmOnRecord = snap.isPlaying,
                                currentTrackIndex = matchingTrackIdx,
                                positionMs = snap.progressMs,
                                durationMs = snap.durationMs.coerceAtLeast(1L),
                                spotifyState = updatedConnection
                            )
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

    private fun playCurrentSpotifyTrack() {
        val state = _uiState.value
        viewModelScope.launch {
            spotifyApi.playContext(
                contextUri = state.selectedAlbum.uri,
                trackIndex = state.currentTrackIndex,
                positionMs = state.positionMs,
                deviceId = resolveDeviceId()
            ).onFailure { err ->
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
        audioEngine.stop()
    }
}
