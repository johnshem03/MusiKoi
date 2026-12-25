package com.ukoi.musikoi.domain.usecase

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.ukoi.musikoi.core.security.InputSanitizer
import com.ukoi.musikoi.core.security.ParsedTrackQuery
import com.ukoi.musikoi.data.local.LyricsDao
import com.ukoi.musikoi.data.local.LyricsEntity
import com.ukoi.musikoi.data.remote.FallbackLyricsScraper
import com.ukoi.musikoi.data.remote.LrcLibApi
import com.ukoi.musikoi.data.remote.LrcLibTrackResponse
import com.ukoi.musikoi.domain.model.LyricLine
import com.ukoi.musikoi.domain.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class LyricsSource(val label: String) {
    OFFLINE_CACHE("Offline Cache"),
    LOCAL_LRC("Local .lrc"),
    LRCLIB_EXACT("LRCLIB Synced"),
    LRCLIB_FUZZY("LRCLIB Smart Match"),
    FALLBACK("Fallback"),
    MANUAL("Manual Match"),
    INSTRUMENTAL("Instrumental"),
    NONE("No Lyrics")
}

data class LyricsMatchResult(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val isInstrumental: Boolean = false,
    val source: LyricsSource,
    val matchedTitle: String = "",
    val matchedArtist: String = ""
)

@Singleton
class MatchLyricsUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val lyricsDao: LyricsDao,
    private val lrcLibApi: LrcLibApi,
    private val fallbackScraper: FallbackLyricsScraper,
    private val parseLrcUseCase: ParseLrcUseCase
) {

    suspend fun matchLyrics(track: Track): LyricsMatchResult = withContext(Dispatchers.IO) {
        // 0. Fast offline Room cache hit (<10ms)
        val cached = lyricsDao.getCachedLyrics(
            trackId = track.id,
            fileSizeBytes = track.fileSizeBytes,
            durationMs = track.durationMs
        )
        if (cached != null) {
            return@withContext entityToResult(cached)
        }

        // 0b. Local .lrc sidecar file inside Music/ folder
        val localLrcText = findLocalLrcSidecar(track)
        if (!localLrcText.isNullOrBlank()) {
            val lines = parseLrcUseCase.parse(syncedLyrics = localLrcText, plainLyrics = null)
            if (lines.isNotEmpty()) {
                cacheLyrics(
                    track = track,
                    syncedLyrics = localLrcText,
                    plainLyrics = null,
                    matchedTitle = track.title,
                    matchedArtist = track.artist,
                    source = LyricsSource.LOCAL_LRC.name,
                    isInstrumental = false
                )
                return@withContext LyricsMatchResult(
                    lines = lines,
                    isSynced = lines.any { it.isSynced },
                    source = LyricsSource.LOCAL_LRC,
                    matchedTitle = track.title,
                    matchedArtist = track.artist
                )
            }
        }

        val parsed = InputSanitizer.parseTrackMetadata(track)
        fetchAndCacheRemote(track = track, query = parsed, isManualOverride = false)
    }

    suspend fun searchManualOverride(
        track: Track,
        title: String,
        artist: String,
        album: String
    ): LyricsMatchResult = withContext(Dispatchers.IO) {
        val sanitizedTitle = InputSanitizer.sanitizeQuery(title)
        val sanitizedArtist = InputSanitizer.sanitizeQuery(artist)
        val sanitizedAlbum = InputSanitizer.sanitizeQuery(album)
        if (sanitizedTitle.isEmpty()) {
            return@withContext LyricsMatchResult(
                lines = emptyList(),
                isSynced = false,
                source = LyricsSource.NONE
            )
        }

        val manualQuery = ParsedTrackQuery(
            title = sanitizedTitle,
            artist = sanitizedArtist,
            album = sanitizedAlbum,
            durationSec = (track.durationMs / 1000L).toInt().coerceAtLeast(0)
        )
        fetchAndCacheRemote(track = track, query = manualQuery, isManualOverride = true)
    }

    private suspend fun fetchAndCacheRemote(
        track: Track,
        query: ParsedTrackQuery,
        isManualOverride: Boolean
    ): LyricsMatchResult {
        // Stage 1: Exact Match (GET /api/get)
        if (query.title.isNotEmpty() && query.artist.isNotEmpty()) {
            val exact = lrcLibApi.getExact(
                trackName = query.title,
                artistName = query.artist,
                albumName = query.album.ifEmpty { null },
                durationSec = query.durationSec.takeIf { it > 0 }
            )
            if (exact != null && hasUsablePayload(exact)) {
                val source = if (isManualOverride) LyricsSource.MANUAL else LyricsSource.LRCLIB_EXACT
                return persistAndBuildResult(track, exact, source)
            }
        }

        // Stage 2: Fuzzy Duration-Ranked Search (GET /api/search)
        val rankedCandidate = searchAndRankCandidates(query)
        if (rankedCandidate != null) {
            val source = if (isManualOverride) LyricsSource.MANUAL else LyricsSource.LRCLIB_FUZZY
            return persistAndBuildResult(track, rankedCandidate, source)
        }

        // Stage 3: Secondary Fallback Scraper
        val fallback = fallbackScraper.fetchLyrics(
            title = query.title,
            artist = query.artist,
            album = query.album,
            durationSec = query.durationSec
        )
        if (fallback != null && (!fallback.syncedLyrics.isNullOrBlank() || !fallback.plainLyrics.isNullOrBlank())) {
            val lines = parseLrcUseCase.parse(fallback.syncedLyrics, fallback.plainLyrics)
            if (lines.isNotEmpty()) {
                val source = if (isManualOverride) LyricsSource.MANUAL else LyricsSource.FALLBACK
                cacheLyrics(
                    track = track,
                    syncedLyrics = fallback.syncedLyrics,
                    plainLyrics = fallback.plainLyrics,
                    matchedTitle = fallback.matchedTitle.ifEmpty { query.title },
                    matchedArtist = fallback.matchedArtist.ifEmpty { query.artist },
                    source = source.name,
                    isInstrumental = false
                )
                return LyricsMatchResult(
                    lines = lines,
                    isSynced = lines.any { it.isSynced },
                    source = source,
                    matchedTitle = fallback.matchedTitle.ifEmpty { query.title },
                    matchedArtist = fallback.matchedArtist.ifEmpty { query.artist }
                )
            }
        }

        return LyricsMatchResult(
            lines = emptyList(),
            isSynced = false,
            source = LyricsSource.NONE
        )
    }

    private suspend fun searchAndRankCandidates(query: ParsedTrackQuery): LrcLibTrackResponse? {
        val candidates = LinkedHashMap<Long, LrcLibTrackResponse>()

        fun collect(list: List<LrcLibTrackResponse>) {
            for (item in list) {
                if (hasUsablePayload(item)) {
                    candidates.putIfAbsent(item.id, item)
                }
            }
        }

        if (query.title.isNotEmpty() && query.artist.isNotEmpty()) {
            collect(
                lrcLibApi.search(
                    trackName = query.title,
                    artistName = query.artist,
                    albumName = query.album.ifEmpty { null }
                )
            )
        }

        val currentBestScore = candidates.values.maxOfOrNull { scoreCandidate(it, query) } ?: 0.0
        if (candidates.isEmpty() || currentBestScore < 0.70) {
            val combined = listOf(query.title, query.artist)
                .filter { it.isNotEmpty() }
                .joinToString(" ")
            if (combined.isNotEmpty()) {
                collect(lrcLibApi.search(query = combined))
            }
            if (query.title.isNotEmpty()) {
                collect(lrcLibApi.search(trackName = query.title))
            }
        }

        if (candidates.isEmpty()) return null

        val scored = candidates.values
            .map { candidate -> candidate to scoreCandidate(candidate, query) }
            .sortedByDescending { it.second }

        val best = scored.firstOrNull { (resp, _) ->
            !resp.syncedLyrics.isNullOrBlank() || !resp.plainLyrics.isNullOrBlank() || resp.instrumental
        } ?: return null

        return if (best.second >= MIN_ACCEPT_SCORE) best.first else null
    }

    internal fun scoreCandidate(
        candidate: LrcLibTrackResponse,
        query: ParsedTrackQuery
    ): Double {
        val durationScore = computeDurationScore(
            targetSec = query.durationSec,
            candidateSec = candidate.duration
        )

        val titleSim = computeTextSimilarity(
            query.title,
            candidate.trackName.orEmpty()
        )
        val textScore = if (query.artist.isNotEmpty()) {
            val artistSim = computeTextSimilarity(
                query.artist,
                candidate.artistName.orEmpty()
            )
            (titleSim * 0.60) + (artistSim * 0.40)
        } else {
            titleSim
        }

        val lrcBonus = when {
            !candidate.syncedLyrics.isNullOrBlank() -> 0.08
            !candidate.plainLyrics.isNullOrBlank() -> 0.02
            else -> 0.0
        }

        return (durationScore * 0.50) + (textScore * 0.42) + lrcBonus
    }

    private fun computeDurationScore(targetSec: Int, candidateSec: Double?): Double {
        if (targetSec <= 0 || candidateSec == null || candidateSec <= 0.0) return 0.5
        val diff = abs(targetSec.toDouble() - candidateSec)
        return when {
            diff <= 1.5 -> 1.0
            diff <= 3.0 -> 0.92
            diff <= 6.0 -> 0.65
            diff <= 12.0 -> 0.30
            else -> 0.0
        }
    }

    private fun computeTextSimilarity(aRaw: String, bRaw: String): Double {
        val a = InputSanitizer.normalizeForSimilarity(aRaw)
        val b = InputSanitizer.normalizeForSimilarity(bRaw)
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0

        val levenshtein = levenshteinSimilarity(a, b)
        val tokensA = a.split(' ').filter { it.isNotEmpty() }.toSet()
        val tokensB = b.split(' ').filter { it.isNotEmpty() }.toSet()
        val union = tokensA.size + tokensB.size - tokensA.intersect(tokensB).size
        val jaccard = if (union > 0) tokensA.intersect(tokensB).size.toDouble() / union else 0.0

        return (levenshtein * 0.60) + (jaccard * 0.40)
    }

    private fun levenshteinSimilarity(a: String, b: String): Double {
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1.0
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return (1.0 - (prev[b.length].toDouble() / maxLen)).coerceIn(0.0, 1.0)
    }

    private fun hasUsablePayload(response: LrcLibTrackResponse): Boolean {
        return response.instrumental ||
            !response.syncedLyrics.isNullOrBlank() ||
            !response.plainLyrics.isNullOrBlank()
    }

    private suspend fun persistAndBuildResult(
        track: Track,
        response: LrcLibTrackResponse,
        source: LyricsSource
    ): LyricsMatchResult {
        val resolvedSource = if (response.instrumental &&
            response.syncedLyrics.isNullOrBlank() &&
            response.plainLyrics.isNullOrBlank()
        ) {
            LyricsSource.INSTRUMENTAL
        } else {
            source
        }

        val lines = parseLrcUseCase.parse(response.syncedLyrics, response.plainLyrics)
        val title = response.trackName?.trim().orEmpty().ifEmpty { track.title }
        val artist = response.artistName?.trim().orEmpty().ifEmpty { track.artist }

        cacheLyrics(
            track = track,
            syncedLyrics = response.syncedLyrics,
            plainLyrics = response.plainLyrics,
            matchedTitle = title,
            matchedArtist = artist,
            source = resolvedSource.name,
            isInstrumental = response.instrumental
        )

        return LyricsMatchResult(
            lines = lines,
            isSynced = lines.any { it.isSynced },
            isInstrumental = response.instrumental,
            source = resolvedSource,
            matchedTitle = title,
            matchedArtist = artist
        )
    }

    private suspend fun cacheLyrics(
        track: Track,
        syncedLyrics: String?,
        plainLyrics: String?,
        matchedTitle: String,
        matchedArtist: String,
        source: String,
        isInstrumental: Boolean
    ) {
        lyricsDao.upsert(
            LyricsEntity(
                trackId = track.id,
                fileSizeBytes = track.fileSizeBytes,
                durationMs = track.durationMs,
                syncedLyrics = syncedLyrics,
                plainLyrics = plainLyrics,
                matchedTitle = matchedTitle,
                matchedArtist = matchedArtist,
                source = source,
                isInstrumental = isInstrumental,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    private fun entityToResult(entity: LyricsEntity): LyricsMatchResult {
        val lines = parseLrcUseCase.parse(entity.syncedLyrics, entity.plainLyrics)
        val source = if (entity.isInstrumental && lines.isEmpty()) {
            LyricsSource.INSTRUMENTAL
        } else {
            LyricsSource.OFFLINE_CACHE
        }
        return LyricsMatchResult(
            lines = lines,
            isSynced = lines.any { it.isSynced },
            isInstrumental = entity.isInstrumental,
            source = source,
            matchedTitle = entity.matchedTitle,
            matchedArtist = entity.matchedArtist
        )
    }

    private fun findLocalLrcSidecar(track: Track): String? {
        if (!track.relativePath.startsWith("Music/", ignoreCase = true)) return null
        val baseName = track.fileName.substringBeforeLast('.', "")
        if (baseName.isBlank()) return null
        val lrcName = "$baseName.lrc"

        return try {
            val filesUri = MediaStore.Files.getContentUri("external")
            val projection = arrayOf(MediaStore.Files.FileColumns._ID)
            val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND " +
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
            val args = arrayOf(track.relativePath, lrcName)

            context.contentResolver.query(filesUri, projection, selection, args, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID))
                val lrcUri = ContentUris.withAppendedId(filesUri, id)
                context.contentResolver.openInputStream(lrcUri)?.use { input ->
                    val buffer = ByteArray(4096)
                    val out = ByteArrayOutputStream()
                    var total = 0
                    while (total < MAX_LRC_BYTES) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        val toWrite = min(read, MAX_LRC_BYTES - total)
                        out.write(buffer, 0, toWrite)
                        total += toWrite
                    }
                    out.toString(Charsets.UTF_8.name())
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private companion object {
        const val MIN_ACCEPT_SCORE = 0.45
        const val MAX_LRC_BYTES = 256 * 1024
    }
}
