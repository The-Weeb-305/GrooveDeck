package com.groovedeck.app.media

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.groovedeck.app.MainActivity
import com.groovedeck.app.model.VinylAlbum
import com.groovedeck.app.model.VinylTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Integrates Scratchify with Android's native MediaSession, Lock-Screen / Quick-Settings
 * media player card, and Bluetooth headphone / hardware keyboard media buttons.
 */
class DeckMediaSessionController(
    context: Context,
    private val scope: CoroutineScope,
    private val onTogglePlayPause: () -> Unit,
    private val onPlayRequested: () -> Unit,
    private val onPauseRequested: () -> Unit,
    private val onSkipNext: () -> Unit,
    private val onSkipPrevious: () -> Unit,
    private val onSeekToMs: (Long) -> Unit
) {
    companion object {
        private const val CHANNEL_ID = "scratchify_deck_playback"
        private const val NOTIFICATION_ID = 3021
        private const val ACTION_PREV = "com.groovedeck.app.MEDIA_PREV"
        private const val ACTION_PLAY_PAUSE = "com.groovedeck.app.MEDIA_PLAY_PAUSE"
        private const val ACTION_NEXT = "com.groovedeck.app.MEDIA_NEXT"
    }

    private val appContext = context.applicationContext
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val artCache = ConcurrentHashMap<String, Bitmap>()
    private val inflightArt = ConcurrentHashMap.newKeySet<String>()

    private var lastSyncedTrackKey: String = ""
    private var lastSyncedIsPlaying: Boolean? = null
    private var lastSyncedDurationMs: Long = -1L
    private var lastSyncedPositionMs: Long = -1L
    private var lastSyncWallMs: Long = 0L
    private var isReceiverRegistered = false

    private val mediaActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PREV -> onSkipPrevious()
                ACTION_PLAY_PAUSE -> onTogglePlayPause()
                ACTION_NEXT -> onSkipNext()
            }
        }
    }

    private val mediaSession: MediaSession = MediaSession(appContext, "ScratchifyTurntable").apply {
        setCallback(object : MediaSession.Callback() {
            override fun onPlay() = onPlayRequested()
            override fun onPause() = onPauseRequested()
            override fun onStop() = onPauseRequested()
            override fun onSkipToNext() = onSkipNext()
            override fun onSkipToPrevious() = onSkipPrevious()
            override fun onSeekTo(pos: Long) = onSeekToMs(pos)
        })
        isActive = true
    }

    init {
        ensureNotificationChannel()
        registerActionReceiver()
    }

    private fun ensureNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Scratchify Turntable Playback",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Lock-screen and Bluetooth playback controls for Scratchify"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun registerActionReceiver() {
        if (isReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_PREV)
            addAction(ACTION_PLAY_PAUSE)
            addAction(ACTION_NEXT)
        }
        ContextCompat.registerReceiver(
            appContext,
            mediaActionReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        isReceiverRegistered = true
    }

    fun syncState(
        hasActiveSession: Boolean,
        album: VinylAlbum,
        track: VinylTrack?,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        accentArgb: Long
    ) {
        if (!hasActiveSession) {
            if (lastSyncedIsPlaying != null) {
                lastSyncedIsPlaying = null
                notificationManager.cancel(NOTIFICATION_ID)
            }
            return
        }

        val title = track?.title ?: album.title
        val artist = track?.artist?.takeIf { it.isNotBlank() } ?: album.artist
        val trackKey = "${album.id}|$title|$artist|${album.coverUrl.orEmpty()}"
        val nowWall = SystemClock.elapsedRealtime()

        val expectedPos = if (lastSyncedIsPlaying == true) {
            lastSyncedPositionMs + (nowWall - lastSyncWallMs)
        } else {
            lastSyncedPositionMs
        }
        val positionJumped = abs(positionMs - expectedPos) > 2_400L
        val trackOrStateChanged = trackKey != lastSyncedTrackKey ||
            isPlaying != lastSyncedIsPlaying ||
            durationMs != lastSyncedDurationMs

        if (!trackOrStateChanged && !positionJumped) return

        lastSyncedTrackKey = trackKey
        lastSyncedIsPlaying = isPlaying
        lastSyncedDurationMs = durationMs
        lastSyncedPositionMs = positionMs
        lastSyncWallMs = nowWall

        val artKey = album.coverUrl?.takeIf { it.isNotBlank() } ?: "demo:${album.id}:$accentArgb"
        val artBitmap = artCache[artKey] ?: run {
            if (!album.coverUrl.isNullOrBlank()) {
                fetchCoverBitmapAsync(album.coverUrl, album, track, isPlaying, positionMs, durationMs, accentArgb)
                createVinylArtFallbackBitmap(accentArgb, album.secondaryColor)
            } else {
                createVinylArtFallbackBitmap(accentArgb, album.secondaryColor).also {
                    artCache[artKey] = it
                }
            }
        }

        publishSessionAndNotification(
            album = album,
            title = title,
            artist = artist,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            artBitmap = artBitmap
        )
    }

    private fun fetchCoverBitmapAsync(
        coverUrl: String,
        album: VinylAlbum,
        track: VinylTrack?,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        accentArgb: Long
    ) {
        if (!inflightArt.add(coverUrl)) return
        scope.launch(Dispatchers.IO) {
            try {
                val loader = ImageLoader(appContext)
                val req = ImageRequest.Builder(appContext)
                    .data(coverUrl)
                    .size(256)
                    .allowHardware(false)
                    .build()
                val res = loader.execute(req) as? SuccessResult
                val bmp = (res?.drawable as? BitmapDrawable)?.bitmap
                if (bmp != null) {
                    artCache[coverUrl] = bmp
                    // Force refresh metadata with real cover art if still on this album
                    lastSyncedTrackKey = ""
                    syncState(
                        hasActiveSession = true,
                        album = album,
                        track = track,
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        accentArgb = accentArgb
                    )
                }
            } catch (_: Exception) {
            } finally {
                inflightArt.remove(coverUrl)
            }
        }
    }

    private fun publishSessionAndNotification(
        album: VinylAlbum,
        title: String,
        artist: String,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        artBitmap: Bitmap
    ) {
        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, album.title)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, durationMs.coerceAtLeast(1L))
            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artBitmap)
            .putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, artBitmap)
            .build()
        mediaSession.setMetadata(metadata)

        val actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or
            PlaybackState.ACTION_SKIP_TO_PREVIOUS or
            PlaybackState.ACTION_SEEK_TO

        val pbState = PlaybackState.Builder()
            .setActions(actions)
            .setState(
                if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                positionMs.coerceAtLeast(0L),
                if (isPlaying) 1.0f else 0.0f,
                SystemClock.elapsedRealtime()
            )
            .build()
        mediaSession.setPlaybackState(pbState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val openAppIntent = PendingIntent.getActivity(
            appContext,
            0,
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevAction = Notification.Action.Builder(
            android.R.drawable.ic_media_previous,
            "Previous",
            broadcastPendingIntent(ACTION_PREV, 101)
        ).build()

        val playPauseAction = Notification.Action.Builder(
            if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            if (isPlaying) "Pause" else "Play",
            broadcastPendingIntent(ACTION_PLAY_PAUSE, 102)
        ).build()

        val nextAction = Notification.Action.Builder(
            android.R.drawable.ic_media_next,
            "Next",
            broadcastPendingIntent(ACTION_NEXT, 103)
        ).build()

        val notification = Notification.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle(title)
            .setContentText("$artist  ·  ${album.title}")
            .setLargeIcon(artBitmap)
            .setContentIntent(openAppIntent)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()

        runCatching {
            notificationManager.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun broadcastPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(action).setPackage(appContext.packageName)
        return PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createVinylArtFallbackBitmap(accentArgb: Long, secondaryArgb: Long): Bitmap {
        val size = 192
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        paint.color = secondaryArgb.toInt()
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)

        val c = size / 2f
        paint.color = 0xFF121215.toInt()
        canvas.drawCircle(c, c, size * 0.44f, paint)

        paint.color = accentArgb.toInt()
        canvas.drawCircle(c, c, size * 0.17f, paint)

        paint.color = 0xFF09090B.toInt()
        canvas.drawCircle(c, c, size * 0.045f, paint)
        return bmp
    }

    fun release() {
        runCatching {
            if (isReceiverRegistered) {
                appContext.unregisterReceiver(mediaActionReceiver)
                isReceiverRegistered = false
            }
        }
        runCatching {
            notificationManager.cancel(NOTIFICATION_ID)
            mediaSession.isActive = false
            mediaSession.release()
        }
    }
}
