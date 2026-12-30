package com.groovedeck.app.lyrics

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class SongLyrics(
    val trackKey: String,
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val isInstrumental: Boolean = false
)

/**
 * Pure JVM parser and timestamp indexer for LRC time-synced and plain lyrics.
 */
object LrcParser {

    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val METADATA_TAG_REGEX = Regex("""^\[(ar|ti|al|au|length|by|offset|re|ve):.*]$""", RegexOption.IGNORE_CASE)

    fun parseSyncedLrc(rawLrc: String, trackKey: String = ""): SongLyrics? {
        if (rawLrc.isBlank()) return null
        val parsed = mutableListOf<LyricLine>()

        for (rawLine in rawLrc.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || METADATA_TAG_REGEX.matches(trimmed)) continue

            val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) continue

            val lyricText = trimmed.replace(TIMESTAMP_REGEX, "").trim()
            for (match in matches) {
                val minutes = match.groupValues[1].toLongOrNull() ?: continue
                val seconds = match.groupValues[2].toLongOrNull() ?: continue
                val fracRaw = match.groupValues.getOrNull(3).orEmpty()
                val millis = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val totalMs = minutes * 60_000L + seconds * 1_000L + millis
                parsed += LyricLine(timeMs = totalMs, text = lyricText)
            }
        }

        val cleaned = parsed
            .sortedBy { it.timeMs }
            .filterIndexed { idx, line ->
                // Keep meaningful lines; allow instrumental break markers sparingly
                line.text.isNotBlank() || (idx > 0 && parsed[idx - 1].text.isNotBlank())
            }
            .map { if (it.text.isBlank()) it.copy(text = "♪") else it }

        if (cleaned.none { it.text != "♪" }) return null
        return SongLyrics(
            trackKey = trackKey,
            lines = cleaned,
            isSynced = true,
            isInstrumental = false
        )
    }

    fun parsePlainLyrics(rawPlain: String, trackKey: String = ""): SongLyrics? {
        val lines = rawPlain
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { LyricLine(timeMs = -1L, text = it) }
            .toList()
        if (lines.isEmpty()) return null
        return SongLyrics(
            trackKey = trackKey,
            lines = lines,
            isSynced = false,
            isInstrumental = false
        )
    }

    /**
     * Returns the index of the active synced lyric line at [positionMs], or -1 before the first timestamp.
     */
    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var active = -1
        for (i in lines.indices) {
            val t = lines[i].timeMs
            if (t < 0L) continue
            if (positionMs + 120L >= t) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}
