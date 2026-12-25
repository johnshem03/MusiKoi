package com.ukoi.musikoi.core.security

import com.ukoi.musikoi.domain.model.Track
import java.text.Normalizer
import kotlin.math.roundToInt

data class ParsedTrackQuery(
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Int
)

/**
 * Sanitizes filenames, ID3 tags, and manual search queries before network requests
 * or Room queries, and parses messy filenames into clean title/artist signals.
 */
object InputSanitizer {

    private val CONTROL_CHARS_REGEX = Regex("[\\p{Cntrl}\\u0000]")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val EXTENSION_REGEX = Regex("\\.(mp3|flac|m4a|wav|ogg|opus)$", RegexOption.IGNORE_CASE)
    private val LEADING_TRACK_NUM_REGEX = Regex("^\\d{1,3}\\s*[.\\-)]\\s*")
    private val BRACKET_NOISE_REGEX = Regex(
        "(\\[[^\\]]*(official|lyrics?|audio|video|320kbps|flac|hd|hq|remaster|visualizer|mv|explicit|clean)[^\\]]*\\]|" +
            "\\([^\\)]*(official|lyrics?|audio|video|320kbps|flac|hd|hq|remaster|visualizer|mv|explicit|clean)[^\\)]*\\))",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_NOISE_WORDS_REGEX = Regex(
        "\\b(official\\s+music\\s+video|official\\s+video|official\\s+audio|lyric\\s+video|remastered|hd|hq|320kbps)\\b",
        RegexOption.IGNORE_CASE
    )
    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val NON_ALPHANUM_REGEX = Regex("[^a-z0-9\\s]")

    private val UNKNOWN_VALUES = setOf(
        "",
        "<unknown>",
        "unknown",
        "unknown artist",
        "unknown album",
        "untitled",
        "none",
        "n/a"
    )

    fun sanitizeQuery(raw: String?, maxLength: Int = 120): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace(CONTROL_CHARS_REGEX, " ")
            .replace("..", " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
            .take(maxLength)
    }

    fun isUnknownTag(raw: String?): Boolean {
        val cleaned = sanitizeQuery(raw)
        return cleaned.lowercase() in UNKNOWN_VALUES
    }

    fun cleanTitleNoise(raw: String): String {
        var working = sanitizeQuery(raw, maxLength = 200)
        working = EXTENSION_REGEX.replace(working, "")
        working = working.replace('_', ' ')
        working = BRACKET_NOISE_REGEX.replace(working, " ")
        working = TRAILING_NOISE_WORDS_REGEX.replace(working, " ")
        working = LEADING_TRACK_NUM_REGEX.replace(working, "")
        working = working.replace(WHITESPACE_REGEX, " ").trim(' ', '-', '–', '—')
        return sanitizeQuery(working)
    }

    fun parseTrackMetadata(track: Track): ParsedTrackQuery {
        val durationSec = (track.durationMs / 1000.0).roundToInt().coerceAtLeast(0)
        val rawTitle = sanitizeQuery(track.title)
        val rawArtist = sanitizeQuery(track.artist)
        val rawAlbum = if (isUnknownTag(track.album)) "" else sanitizeQuery(track.album)

        val cleanedFileBase = cleanTitleNoise(track.fileName)
        val rawFileBaseNoExt = EXTENSION_REGEX.replace(track.fileName, "").trim()

        val titleMissing = isUnknownTag(rawTitle) ||
            rawTitle.equals(rawFileBaseNoExt, ignoreCase = true) ||
            rawTitle.equals(track.fileName, ignoreCase = true)
        val artistMissing = isUnknownTag(rawArtist)

        var resolvedTitle = if (isUnknownTag(rawTitle)) "" else cleanTitleNoise(rawTitle)
        var resolvedArtist = if (artistMissing) "" else sanitizeQuery(rawArtist)

        if (titleMissing || artistMissing) {
            val split = splitArtistAndTitle(cleanedFileBase)
            if (split != null) {
                if (resolvedArtist.isEmpty()) resolvedArtist = split.first
                if (titleMissing || resolvedTitle.isEmpty()) resolvedTitle = split.second
            } else if (resolvedTitle.isEmpty()) {
                resolvedTitle = cleanedFileBase
            }
        }

        if (resolvedTitle.isEmpty()) {
            resolvedTitle = sanitizeQuery(rawFileBaseNoExt).ifEmpty { "Unknown" }
        }

        return ParsedTrackQuery(
            title = resolvedTitle,
            artist = resolvedArtist,
            album = rawAlbum,
            durationSec = durationSec
        )
    }

    fun normalizeForSimilarity(raw: String): String {
        if (raw.isBlank()) return ""
        val decomposed = Normalizer.normalize(raw, Normalizer.Form.NFD)
        val stripped = DIACRITICS_REGEX.replace(decomposed, "")
        return stripped
            .lowercase()
            .replace(NON_ALPHANUM_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    private fun splitArtistAndTitle(cleanedName: String): Pair<String, String>? {
        val delimiters = listOf(" - ", " – ", " — ")
        for (delimiter in delimiters) {
            val idx = cleanedName.indexOf(delimiter)
            if (idx > 0 && idx + delimiter.length < cleanedName.length) {
                val left = sanitizeQuery(cleanedName.substring(0, idx))
                val right = sanitizeQuery(cleanedName.substring(idx + delimiter.length))
                if (left.isNotEmpty() && right.isNotEmpty()) {
                    return left to right
                }
            }
        }
        return null
    }
}
