package com.ukoi.musikoi.domain.usecase

import com.ukoi.musikoi.domain.model.LyricLine
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ParseLrcUseCase @Inject constructor() {

    fun parse(syncedLyrics: String?, plainLyrics: String?): List<LyricLine> {
        if (!syncedLyrics.isNullOrBlank()) {
            val parsedSynced = parseSyncedLrc(syncedLyrics)
            if (parsedSynced.isNotEmpty()) {
                return parsedSynced
            }
        }
        return parsePlainLyrics(plainLyrics)
    }

    private fun parseSyncedLrc(raw: String): List<LyricLine> {
        var offsetMs = 0L
        val entries = mutableListOf<LyricLine>()

        raw.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach

            val offsetMatch = OFFSET_REGEX.find(line)
            if (offsetMatch != null) {
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                return@forEach
            }

            if (META_TAG_REGEX.matches(line)) return@forEach

            val matches = TIMESTAMP_REGEX.findAll(line).toList()
            if (matches.isEmpty()) return@forEach

            val lastEnd = matches.last().range.last + 1
            val text = line.substring(lastEnd).trim()
            if (text.isEmpty()) return@forEach

            for (match in matches) {
                val minutes = match.groupValues[1].toLongOrNull() ?: continue
                val seconds = match.groupValues[2].toLongOrNull() ?: continue
                val fractionRaw = match.groupValues[3]
                val millisPart = when (fractionRaw.length) {
                    0 -> 0L
                    1 -> (fractionRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fractionRaw.take(3).toLongOrNull() ?: 0L
                }
                val timestampMs = ((minutes * 60_000L) + (seconds * 1_000L) + millisPart + offsetMs)
                    .coerceAtLeast(0L)
                entries += LyricLine(
                    timestampMs = timestampMs,
                    text = text,
                    isSynced = true
                )
            }
        }

        return entries.sortedBy { it.timestampMs ?: Long.MAX_VALUE }
    }

    private fun parsePlainLyrics(raw: String?): List<LyricLine> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { text ->
                LyricLine(
                    timestampMs = null,
                    text = text,
                    isSynced = false
                )
            }
            .toList()
    }

    private companion object {
        val TIMESTAMP_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
        val OFFSET_REGEX = Regex("^\\[offset:\\s*([+-]?\\d+)\\s*]$", RegexOption.IGNORE_CASE)
        val META_TAG_REGEX = Regex("^\\[(ar|ti|al|au|by|re|ve|length):.*]$", RegexOption.IGNORE_CASE)
    }
}
