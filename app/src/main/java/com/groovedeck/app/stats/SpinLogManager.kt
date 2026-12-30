package com.groovedeck.app.stats

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class TopRecordStat(
    val albumId: String,
    val title: String,
    val artist: String,
    val spinCount: Int,
    val listenMs: Long
)

data class SpinLogSummary(
    val totalSpins: Int = 0,
    val totalListenMs: Long = 0L,
    val topRecords: List<TopRecordStat> = emptyList()
)

/**
 * Pure JVM formatting and ranking helpers for the Minimal Spin Log.
 */
object SpinLogLogic {

    fun formatListeningTime(totalMs: Long): String {
        val safeMs = totalMs.coerceAtLeast(0L)
        val totalSec = safeMs / 1_000L
        if (totalSec == 0L) return "0m"
        if (totalSec < 60L) return "${totalSec}s"
        val totalMin = totalSec / 60L
        if (totalMin < 60L) return "${totalMin}m"
        val hours = totalMin / 60L
        val remMin = totalMin % 60L
        return if (remMin == 0L) "${hours}h" else "${hours}h ${remMin}m"
    }

    fun rankTopRecords(entries: Collection<TopRecordStat>, limit: Int = 3): List<TopRecordStat> {
        return entries
            .filter { it.spinCount > 0 || it.listenMs >= 5_000L }
            .sortedWith(
                compareByDescending<TopRecordStat> { it.spinCount }
                    .thenByDescending { it.listenMs }
                    .thenBy { it.title }
            )
            .take(limit.coerceAtLeast(1))
    }
}

/**
 * Lightweight SharedPreferences-backed tracker for total LPs spun, listening duration,
 * and most-spun records displayed in Scratchify Settings.
 */
class SpinLogManager(context: Context) {

    private val prefs = context.getSharedPreferences("groovedeck_spin_log", Context.MODE_PRIVATE)
    private val recordsById = LinkedHashMap<String, TopRecordStat>()
    private var totalSpins: Int = 0
    private var totalListenMs: Long = 0L

    init {
        loadFromPrefs()
    }

    @Synchronized
    private fun loadFromPrefs() {
        totalSpins = prefs.getInt("total_spins", 0).coerceAtLeast(0)
        totalListenMs = prefs.getLong("total_listen_ms", 0L).coerceAtLeast(0L)
        recordsById.clear()

        val raw = prefs.getString("records_json", null) ?: return
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                if (id.isBlank()) continue
                recordsById[id] = TopRecordStat(
                    albumId = id,
                    title = obj.optString("title", "Untitled LP"),
                    artist = obj.optString("artist", ""),
                    spinCount = obj.optInt("spins", 0).coerceAtLeast(0),
                    listenMs = obj.optLong("ms", 0L).coerceAtLeast(0L)
                )
            }
        }
    }

    @Synchronized
    private fun persistToPrefs() {
        val trimmed = recordsById.values
            .sortedWith(
                compareByDescending<TopRecordStat> { it.spinCount }
                    .thenByDescending { it.listenMs }
            )
            .take(60)
        val arr = JSONArray()
        for (entry in trimmed) {
            arr.put(
                JSONObject().apply {
                    put("id", entry.albumId)
                    put("title", entry.title)
                    put("artist", entry.artist)
                    put("spins", entry.spinCount)
                    put("ms", entry.listenMs)
                }
            )
        }
        prefs.edit()
            .putInt("total_spins", totalSpins)
            .putLong("total_listen_ms", totalListenMs)
            .putString("records_json", arr.toString())
            .apply()
    }

    @Synchronized
    fun getSummary(): SpinLogSummary {
        return SpinLogSummary(
            totalSpins = totalSpins,
            totalListenMs = totalListenMs,
            topRecords = SpinLogLogic.rankTopRecords(recordsById.values, limit = 3)
        )
    }

    @Synchronized
    fun recordAlbumSpin(albumId: String, title: String, artist: String): SpinLogSummary {
        if (albumId.isBlank()) return getSummary()
        totalSpins += 1
        val existing = recordsById[albumId]
        recordsById[albumId] = if (existing != null) {
            existing.copy(
                title = title.ifBlank { existing.title },
                artist = artist.ifBlank { existing.artist },
                spinCount = existing.spinCount + 1
            )
        } else {
            TopRecordStat(
                albumId = albumId,
                title = title,
                artist = artist,
                spinCount = 1,
                listenMs = 0L
            )
        }
        persistToPrefs()
        return getSummary()
    }

    @Synchronized
    fun addListeningDurationMs(
        albumId: String,
        title: String,
        artist: String,
        deltaMs: Long,
        persistNow: Boolean = false
    ): SpinLogSummary {
        if (deltaMs <= 0L) return getSummary()
        totalListenMs += deltaMs
        if (albumId.isNotBlank()) {
            val existing = recordsById[albumId]
            recordsById[albumId] = if (existing != null) {
                existing.copy(
                    title = title.ifBlank { existing.title },
                    artist = artist.ifBlank { existing.artist },
                    listenMs = existing.listenMs + deltaMs
                )
            } else {
                TopRecordStat(
                    albumId = albumId,
                    title = title,
                    artist = artist,
                    spinCount = 1.also { if (totalSpins == 0) totalSpins = 1 },
                    listenMs = deltaMs
                )
            }
        }
        if (persistNow) {
            persistToPrefs()
        }
        return getSummary()
    }

    @Synchronized
    fun flush() {
        persistToPrefs()
    }

    @Synchronized
    fun resetAll(): SpinLogSummary {
        totalSpins = 0
        totalListenMs = 0L
        recordsById.clear()
        prefs.edit().clear().apply()
        return getSummary()
    }
}
