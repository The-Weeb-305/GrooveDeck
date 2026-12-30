package com.groovedeck.app.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.groovedeck.app.audio.TurntablePhysics
import com.groovedeck.app.audio.VinylAudioEngine
import com.groovedeck.app.model.DemoCatalog
import com.groovedeck.app.model.DemoSynthStyle
import com.groovedeck.app.model.PlaybackSource
import com.groovedeck.app.model.RpmMode
import com.groovedeck.app.model.SpotifyConnectionState
import com.groovedeck.app.model.TurntableUiState
import com.groovedeck.app.model.VinylAlbum
import com.groovedeck.app.spotify.SpotifyApiClient
import com.groovedeck.app.spotify.SpotifyAuthManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

class TurntableViewModel(application: Application) : AndroidViewModel(application) {

    private val audioEngine = VinylAudioEngine()
    private val authManager = SpotifyAuthManager(application)
    private val spotifyApi = SpotifyApiClient(authManager)

    private val _uiState = MutableStateFlow(
        TurntableUiState(
            spotifyClientId = authManager.getClientId()
        )
    )
    val uiState: StateFlow<TurntableUiState> = _uiState.asStateFlow()

    private var cachedSpotifyAlbums: List<VinylAlbum> = emptyList()
    private var spotifyPollJob: Job? = null
    private var toastJob: Job? = null
    private var lastScratchTouchTimeNs: Long = 0L

    init {
        audioEngine.start()
        loadDemoTrackAsync(DemoCatalog.albums.first(), 0, resetCursor = true)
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
                    // Decay scratch rate quickly to 0 when holding finger still on the vinyl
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

                // Compute audio playback rate relative to 33.3 RPM nominal speed
                val audioRate = if (current.isScratching) {
                    nextScratchRate
                } else {
                    nextVelocity / RpmMode.RPM_33.degreesPerSecond
                }

                // Advance track timestamp when needle is on the record and platter is turning
                val track = current.selectedAlbum.tracks.getOrNull(nextTrackIndex)
                val trackDuration = track?.durationMs ?: current.durationMs
                if (!current.isScratching && !current.isDraggingTonearm && nextTonearmDown && abs(audioRate) > 0.01f) {
                    nextPosMs += (dt * 1000f * audioRate).toLong()
                    if (nextPosMs >= trackDuration) {
                        if (nextTrackIndex < current.selectedAlbum.tracks.lastIndex) {
                            nextTrackIndex += 1
                            nextPosMs = 0L
                            if (current.playbackSource == PlaybackSource.DEMO_ENGINE) {
                                loadDemoTrackAsync(current.selectedAlbum, nextTrackIndex, resetCursor = true)
                            }
                        } else {
                            // Reached inner run-out groove: auto-return tonearm like an automatic hi-fi deck
                            nextPosMs = trackDuration
                            nextTonearmDown = false
                            nextMotorOn = false
                            if (current.playbackSource == PlaybackSource.SPOTIFY_CONNECT) {
                                pauseSpotifyRemote()
                            }
                        }
                    } else if (nextPosMs < 0L) {
                        nextPosMs = 0L
                    }
                }

                // Drive Demo Audio Engine
                val shouldDriveDemoAudio = current.playbackSource == PlaybackSource.DEMO_ENGINE
                audioEngine.setPlaybackParameters(
                    playbackRate = if (shouldDriveDemoAudio) audioRate else 0f,
                    needleDown = shouldDriveDemoAudio && nextTonearmDown && !current.isDraggingTonearm,
                    crackle = current.crackleLevel
                )

                val vuL: Float
                val vuR: Float
                if (shouldDriveDemoAudio) {
                    vuL = audioEngine.vuLeft
                    vuR = audioEngine.vuRight
                } else if (nextTonearmDown && nextMotorOn && !current.isScratching) {
                    // Warm responsive stereo VU visualization for Spotify Connect remote playback
                    val pulse = 0.45f + 0.35f * abs(sin(simTime * 5.2f)) + 0.15f * abs(sin(simTime * 11.7f))
                    val pulseR = 0.42f + 0.35f * abs(sin(simTime * 4.8f + 0.6f)) + 0.18f * abs(sin(simTime * 9.3f))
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
            if (turningOn) {
                playCurrentSpotifyTrack()
            } else {
                pauseSpotifyRemote()
            }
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
            if (dropping) {
                playCurrentSpotifyTrack()
            } else {
                pauseSpotifyRemote()
            }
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
        _uiState.update {
            it.copy(
                isScratching = true,
                scratchRate = 0f
            )
        }
    }

    fun onPlatterRotateDrag(deltaDeg: Float, dtSeconds: Float) {
        lastScratchTouchTimeNs = System.nanoTime()
        val state = _uiState.value
        val nominalDegPerSec = state.rpmMode.degreesPerSecond
        val rate = TurntablePhysics.scratchDeltaToPlaybackRate(deltaDeg, dtSeconds, nominalDegPerSec)

        // 1 full 360-degree turn scrubs 6 seconds across the active track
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
        _uiState.update {
            it.copy(
                isScratching = false,
                scratchRate = 0f
            )
        }
        if (state.playbackSource == PlaybackSource.SPOTIFY_CONNECT && state.isTonearmOnRecord) {
            viewModelScope.launch {
                spotifyApi.seek(state.positionMs).onFailure { showToast(it.message ?: "Seek failed") }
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

    fun selectAlbum(album: VinylAlbum, autoPlay: Boolean = true) {
        val firstTrack = album.tracks.firstOrNull()
        _uiState.update {
            it.copy(
                selectedAlbum = album,
                currentTrackIndex = 0,
                positionMs = 0L,
                durationMs = firstTrack?.durationMs ?: 180_000L,
                grooveProgress = 0f,
                isMotorOn = autoPlay,
                isTonearmOnRecord = autoPlay
            )
        }
        if (album.isDemo) {
            loadDemoTrackAsync(album, 0, resetCursor = true)
        } else if (autoPlay) {
            playCurrentSpotifyTrack()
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

    fun switchPlaybackSource(source: PlaybackSource) {
        if (source == _uiState.value.playbackSource) return
        if (source == PlaybackSource.DEMO_ENGINE) {
            spotifyPollJob?.cancel()
            val demoAlbums = DemoCatalog.albums
            _uiState.update {
                it.copy(
                    playbackSource = PlaybackSource.DEMO_ENGINE,
                    albums = demoAlbums,
                    selectedAlbum = demoAlbums.first(),
                    currentTrackIndex = 0,
                    positionMs = 0L,
                    durationMs = demoAlbums.first().tracks.first().durationMs,
                    grooveProgress = 0f,
                    isMotorOn = false,
                    isTonearmOnRecord = false
                )
            }
            loadDemoTrackAsync(demoAlbums.first(), 0, resetCursor = true)
        } else {
            val isConnected = _uiState.value.spotifyState is SpotifyConnectionState.Connected
            if (!isConnected) {
                _uiState.update { it.copy(showSettingsDialog = true) }
                showToast("Connect Spotify in Settings to spin your saved albums.")
                return
            }
            val albums = cachedSpotifyAlbums.ifEmpty { DemoCatalog.albums }
            val first = albums.first()
            _uiState.update {
                it.copy(
                    playbackSource = PlaybackSource.SPOTIFY_CONNECT,
                    albums = albums,
                    selectedAlbum = first,
                    currentTrackIndex = 0,
                    positionMs = 0L,
                    durationMs = first.tracks.firstOrNull()?.durationMs ?: 180_000L,
                    grooveProgress = 0f,
                    isMotorOn = false,
                    isTonearmOnRecord = false
                )
            }
            startSpotifyPolling()
        }
    }

    fun openSettings() {
        _uiState.update { it.copy(showSettingsDialog = true) }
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
                .onSuccess {
                    fetchSpotifySessionAndCrate(switchToSpotify = true)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            spotifyState = SpotifyConnectionState.Error(err.message ?: "Spotify login failed")
                        )
                    }
                    showToast(err.message ?: "Spotify login failed")
                }
        }
    }

    fun refreshSpotifyLibrary() {
        viewModelScope.launch {
            fetchSpotifySessionAndCrate(switchToSpotify = _uiState.value.playbackSource == PlaybackSource.SPOTIFY_CONNECT)
        }
    }

    fun disconnectSpotify() {
        spotifyPollJob?.cancel()
        authManager.disconnect()
        cachedSpotifyAlbums = emptyList()
        val demoAlbums = DemoCatalog.albums
        _uiState.update {
            it.copy(
                spotifyState = SpotifyConnectionState.Disconnected,
                playbackSource = PlaybackSource.DEMO_ENGINE,
                albums = demoAlbums,
                selectedAlbum = demoAlbums.first(),
                currentTrackIndex = 0,
                positionMs = 0L,
                durationMs = demoAlbums.first().tracks.first().durationMs,
                isMotorOn = false,
                isTonearmOnRecord = false
            )
        }
        loadDemoTrackAsync(demoAlbums.first(), 0, resetCursor = true)
        showToast("Disconnected from Spotify.")
    }

    private fun connectExistingSpotifySession() {
        viewModelScope.launch {
            fetchSpotifySessionAndCrate(switchToSpotify = false)
        }
    }

    private suspend fun fetchSpotifySessionAndCrate(switchToSpotify: Boolean) {
        _uiState.update { it.copy(isLoadingSpotifyAlbums = true) }
        val userResult = spotifyApi.getCurrentUser()
        val user = userResult.getOrElse { err ->
            _uiState.update {
                it.copy(
                    isLoadingSpotifyAlbums = false,
                    spotifyState = SpotifyConnectionState.Error(err.message ?: "Failed to load Spotify profile")
                )
            }
            return
        }

        val devices = spotifyApi.getDevices().getOrDefault(emptyList())
        val activeDevice = devices.firstOrNull { it.isActive }?.name ?: devices.firstOrNull()?.name
        val savedAlbums = spotifyApi.getSavedAlbums().getOrElse { err ->
            showToast(err.message ?: "Could not load saved albums")
            emptyList()
        }
        cachedSpotifyAlbums = savedAlbums

        _uiState.update { state ->
            val connectedState = SpotifyConnectionState.Connected(
                user = user,
                devices = devices,
                activeDeviceName = activeDevice
            )
            if (switchToSpotify && savedAlbums.isNotEmpty()) {
                val first = savedAlbums.first()
                state.copy(
                    spotifyState = connectedState,
                    isLoadingSpotifyAlbums = false,
                    showSettingsDialog = false,
                    playbackSource = PlaybackSource.SPOTIFY_CONNECT,
                    albums = savedAlbums,
                    selectedAlbum = first,
                    currentTrackIndex = 0,
                    positionMs = 0L,
                    durationMs = first.tracks.firstOrNull()?.durationMs ?: 180_000L,
                    grooveProgress = 0f,
                    isMotorOn = false,
                    isTonearmOnRecord = false
                )
            } else {
                state.copy(
                    spotifyState = connectedState,
                    isLoadingSpotifyAlbums = false,
                    showSettingsDialog = false
                )
            }
        }

        if (switchToSpotify) {
            if (savedAlbums.isEmpty()) {
                showToast("Connected as ${user.displayName}, but no saved albums found in your Spotify Library.")
            } else {
                showToast("Loaded ${savedAlbums.size} vinyl LPs from ${user.displayName}'s Spotify Library!")
                startSpotifyPolling()
            }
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
                                ?.copy(activeDeviceName = snap.deviceName ?: (current.spotifyState.activeDeviceName))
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

    private fun playCurrentSpotifyTrack() {
        val state = _uiState.value
        val activeDeviceId = (state.spotifyState as? SpotifyConnectionState.Connected)
            ?.devices?.firstOrNull { it.isActive }?.id
            ?: (state.spotifyState as? SpotifyConnectionState.Connected)?.devices?.firstOrNull()?.id

        viewModelScope.launch {
            spotifyApi.playAlbum(
                albumUri = state.selectedAlbum.uri,
                trackIndex = state.currentTrackIndex,
                positionMs = state.positionMs,
                deviceId = activeDeviceId
            ).onFailure { err ->
                showToast(err.message ?: "Could not start Spotify playback")
            }
        }
    }

    private fun pauseSpotifyRemote() {
        viewModelScope.launch {
            spotifyApi.pause().onFailure { err ->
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
