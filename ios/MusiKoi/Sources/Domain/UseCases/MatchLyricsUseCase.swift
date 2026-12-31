import Foundation

final class MatchLyricsUseCase {
    private static let minAcceptScore: Double = 0.45
    private static let maxLrcBytes: Int = 256 * 1024

    private let lyricsDatabase: LyricsDatabase
    private let lrcLibApi: LrcLibApi
    private let fallbackScraper: FallbackLyricsScraper
    private let parseLrcUseCase: ParseLrcUseCase

    init(
        lyricsDatabase: LyricsDatabase,
        lrcLibApi: LrcLibApi,
        fallbackScraper: FallbackLyricsScraper = NoOpFallbackLyricsScraper(),
        parseLrcUseCase: ParseLrcUseCase = ParseLrcUseCase()
    ) {
        self.lyricsDatabase = lyricsDatabase
        self.lrcLibApi = lrcLibApi
        self.fallbackScraper = fallbackScraper
        self.parseLrcUseCase = parseLrcUseCase
    }

    func matchLyrics(track: Track) async -> LyricsMatchResult {
        // Stage 0: Fast offline SQLite cache hit
        if let cached = await lyricsDatabase.getCachedLyrics(
            trackId: track.id,
            fileSizeBytes: track.fileSizeBytes,
            durationMs: track.durationMs
        ) {
            return entityToResult(cached)
        }

        // Stage 0b: Local .lrc sidecar file beside audio file
        if let localLrc = findLocalLrcSidecar(for: track), !localLrc.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            let lines = parseLrcUseCase.parse(syncedLyrics: localLrc, plainLyrics: nil)
            if !lines.isEmpty {
                await cacheLyrics(
                    track: track,
                    syncedLyrics: localLrc,
                    plainLyrics: nil,
                    matchedTitle: track.title,
                    matchedArtist: track.artist,
                    source: LyricsSource.localLrc.rawValue,
                    isInstrumental: false
                )
                return LyricsMatchResult(
                    lines: lines,
                    isSynced: lines.contains { $0.isSynced },
                    source: .localLrc,
                    matchedTitle: track.title,
                    matchedArtist: track.artist
                )
            }
        }

        let parsed = InputSanitizer.parseTrackMetadata(track: track)
        return await fetchAndCacheRemote(track: track, query: parsed, isManualOverride: false)
    }

    func searchManualOverride(
        track: Track,
        title: String,
        artist: String,
        album: String
    ) async -> LyricsMatchResult {
        let cleanTitle = InputSanitizer.sanitizeQuery(title)
        let cleanArtist = InputSanitizer.sanitizeQuery(artist)
        let cleanAlbum = InputSanitizer.sanitizeQuery(album)
        guard !cleanTitle.isEmpty else {
            return LyricsMatchResult(lines: [], isSynced: false, source: .none)
        }

        let manualQuery = ParsedTrackQuery(
            title: cleanTitle,
            artist: cleanArtist,
            album: cleanAlbum,
            durationSec: max(0, Int(track.durationMs / 1000))
        )
        return await fetchAndCacheRemote(track: track, query: manualQuery, isManualOverride: true)
    }

    private func fetchAndCacheRemote(
        track: Track,
        query: ParsedTrackQuery,
        isManualOverride: Bool
    ) async -> LyricsMatchResult {
        // Stage 1: Exact match (GET /api/get)
        if !query.title.isEmpty && !query.artist.isEmpty {
            if let exact = await lrcLibApi.getExact(
                trackName: query.title,
                artistName: query.artist,
                albumName: query.album.isEmpty ? nil : query.album,
                durationSec: query.durationSec > 0 ? query.durationSec : nil
            ), hasUsablePayload(exact) {
                let source: LyricsSource = isManualOverride ? .manual : .lrclibExact
                return await persistAndBuildResult(track: track, response: exact, source: source)
            }
        }

        // Stage 2: Fuzzy duration-ranked search (GET /api/search)
        if let ranked = await searchAndRankCandidates(query: query) {
            let source: LyricsSource = isManualOverride ? .manual : .lrclibFuzzy
            return await persistAndBuildResult(track: track, response: ranked, source: source)
        }

        // Stage 3: Optional fallback scraper
        if let fallback = await fallbackScraper.fetchLyrics(
            title: query.title,
            artist: query.artist,
            album: query.album,
            durationSec: query.durationSec
        ) {
            let hasText = !(fallback.syncedLyrics ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                || !(fallback.plainLyrics ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            if hasText {
                let lines = parseLrcUseCase.parse(syncedLyrics: fallback.syncedLyrics, plainLyrics: fallback.plainLyrics)
                if !lines.isEmpty {
                    let source: LyricsSource = isManualOverride ? .manual : .fallback
                    let matchedTitle = fallback.matchedTitle.isEmpty ? query.title : fallback.matchedTitle
                    let matchedArtist = fallback.matchedArtist.isEmpty ? query.artist : fallback.matchedArtist
                    await cacheLyrics(
                        track: track,
                        syncedLyrics: fallback.syncedLyrics,
                        plainLyrics: fallback.plainLyrics,
                        matchedTitle: matchedTitle,
                        matchedArtist: matchedArtist,
                        source: source.rawValue,
                        isInstrumental: false
                    )
                    return LyricsMatchResult(
                        lines: lines,
                        isSynced: lines.contains { $0.isSynced },
                        source: source,
                        matchedTitle: matchedTitle,
                        matchedArtist: matchedArtist
                    )
                }
            }
        }

        return LyricsMatchResult(lines: [], isSynced: false, source: .none)
    }

    private func searchAndRankCandidates(query: ParsedTrackQuery) async -> LrcLibTrackResponse? {
        var candidates: [Int64: LrcLibTrackResponse] = [:]

        func collect(_ list: [LrcLibTrackResponse]) {
            for item in list where hasUsablePayload(item) {
                if candidates[item.id] == nil {
                    candidates[item.id] = item
                }
            }
        }

        if !query.title.isEmpty && !query.artist.isEmpty {
            let list = await lrcLibApi.search(
                trackName: query.title,
                artistName: query.artist,
                albumName: query.album.isEmpty ? nil : query.album
            )
            collect(list)
        }

        let currentBestScore = candidates.values.map { scoreCandidate($0, query: query) }.max() ?? 0.0
        if candidates.isEmpty || currentBestScore < 0.70 {
            let combined = [query.title, query.artist].filter { !$0.isEmpty }.joined(separator: " ")
            if !combined.isEmpty {
                collect(await lrcLibApi.search(query: combined))
            }
            if !query.title.isEmpty {
                collect(await lrcLibApi.search(trackName: query.title))
            }
        }

        guard !candidates.isEmpty else { return nil }

        let scored = candidates.values
            .map { (response: $0, score: scoreCandidate($0, query: query)) }
            .sorted { $0.score > $1.score }

        guard let best = scored.first(where: { item in
            let r = item.response
            return !(r.syncedLyrics ?? "").isEmpty || !(r.plainLyrics ?? "").isEmpty || r.instrumental
        }) else {
            return nil
        }

        return best.score >= Self.minAcceptScore ? best.response : nil
    }

    func scoreCandidate(_ candidate: LrcLibTrackResponse, query: ParsedTrackQuery) -> Double {
        let durationScore = computeDurationScore(targetSec: query.durationSec, candidateSec: candidate.duration)
        let titleSim = computeTextSimilarity(query.title, candidate.trackName ?? "")
        let textScore: Double
        if !query.artist.isEmpty {
            let artistSim = computeTextSimilarity(query.artist, candidate.artistName ?? "")
            textScore = (titleSim * 0.60) + (artistSim * 0.40)
        } else {
            textScore = titleSim
        }

        let lrcBonus: Double
        if !(candidate.syncedLyrics ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            lrcBonus = 0.08
        } else if !(candidate.plainLyrics ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            lrcBonus = 0.02
        } else {
            lrcBonus = 0.0
        }

        return (durationScore * 0.50) + (textScore * 0.42) + lrcBonus
    }

    private func computeDurationScore(targetSec: Int, candidateSec: Double?) -> Double {
        guard targetSec > 0, let candidateSec = candidateSec, candidateSec > 0 else { return 0.5 }
        let diff = abs(Double(targetSec) - candidateSec)
        if diff <= 1.5 { return 1.0 }
        if diff <= 3.0 { return 0.92 }
        if diff <= 6.0 { return 0.65 }
        if diff <= 12.0 { return 0.30 }
        return 0.0
    }

    private func computeTextSimilarity(_ aRaw: String, _ bRaw: String) -> Double {
        let a = InputSanitizer.normalizeForSimilarity(aRaw)
        let b = InputSanitizer.normalizeForSimilarity(bRaw)
        if a.isEmpty || b.isEmpty { return 0.0 }
        if a == b { return 1.0 }

        let levenshtein = levenshteinSimilarity(a, b)
        let tokensA = Set(a.split(separator: " ").map(String.init))
        let tokensB = Set(b.split(separator: " ").map(String.init))
        let unionCount = tokensA.union(tokensB).count
        let jaccard = unionCount > 0 ? Double(tokensA.intersection(tokensB).count) / Double(unionCount) : 0.0

        return (levenshtein * 0.60) + (jaccard * 0.40)
    }

    private func levenshteinSimilarity(_ a: String, _ b: String) -> Double {
        let charsA = Array(a)
        let charsB = Array(b)
        let maxLen = max(charsA.count, charsB.count)
        guard maxLen > 0 else { return 1.0 }

        var prev = Array(0...charsB.count)
        var curr = Array(repeating: 0, count: charsB.count + 1)

        for i in 1...charsA.count {
            curr[0] = i
            for j in 1...charsB.count {
                let cost = charsA[i - 1] == charsB[j - 1] ? 0 : 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            swap(&prev, &curr)
        }

        return min(1.0, max(0.0, 1.0 - (Double(prev[charsB.count]) / Double(maxLen))))
    }

    private func hasUsablePayload(_ response: LrcLibTrackResponse) -> Bool {
        if response.instrumental { return true }
        if !(response.syncedLyrics ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { return true }
        if !(response.plainLyrics ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { return true }
        return false
    }

    private func persistAndBuildResult(
        track: Track,
        response: LrcLibTrackResponse,
        source: LyricsSource
    ) async -> LyricsMatchResult {
        let hasSynced = !(response.syncedLyrics ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        let hasPlain = !(response.plainLyrics ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        let resolvedSource: LyricsSource = (response.instrumental && !hasSynced && !hasPlain) ? .instrumental : source

        let lines = parseLrcUseCase.parse(syncedLyrics: response.syncedLyrics, plainLyrics: response.plainLyrics)
        let titleRaw = (response.trackName ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        let artistRaw = (response.artistName ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        let matchedTitle = titleRaw.isEmpty ? track.title : titleRaw
        let matchedArtist = artistRaw.isEmpty ? track.artist : artistRaw

        await cacheLyrics(
            track: track,
            syncedLyrics: response.syncedLyrics,
            plainLyrics: response.plainLyrics,
            matchedTitle: matchedTitle,
            matchedArtist: matchedArtist,
            source: resolvedSource.rawValue,
            isInstrumental: response.instrumental
        )

        return LyricsMatchResult(
            lines: lines,
            isSynced: lines.contains { $0.isSynced },
            isInstrumental: response.instrumental,
            source: resolvedSource,
            matchedTitle: matchedTitle,
            matchedArtist: matchedArtist
        )
    }

    private func cacheLyrics(
        track: Track,
        syncedLyrics: String?,
        plainLyrics: String?,
        matchedTitle: String,
        matchedArtist: String,
        source: String,
        isInstrumental: Bool
    ) async {
        let entity = LyricsEntity(
            trackId: track.id,
            fileSizeBytes: track.fileSizeBytes,
            durationMs: track.durationMs,
            syncedLyrics: syncedLyrics,
            plainLyrics: plainLyrics,
            matchedTitle: matchedTitle,
            matchedArtist: matchedArtist,
            source: source,
            isInstrumental: isInstrumental,
            updatedAtMs: Int64(Date().timeIntervalSince1970 * 1000)
        )
        await lyricsDatabase.upsert(entity)
    }

    private func entityToResult(_ entity: LyricsEntity) -> LyricsMatchResult {
        let lines = parseLrcUseCase.parse(syncedLyrics: entity.syncedLyrics, plainLyrics: entity.plainLyrics)
        let source: LyricsSource = (entity.isInstrumental && lines.isEmpty) ? .instrumental : .offlineCache
        return LyricsMatchResult(
            lines: lines,
            isSynced: lines.contains { $0.isSynced },
            isInstrumental: entity.isInstrumental,
            source: source,
            matchedTitle: entity.matchedTitle,
            matchedArtist: entity.matchedArtist
        )
    }

    private func findLocalLrcSidecar(for track: Track) -> String? {
        let lrcURL = track.url.deletingPathExtension().appendingPathExtension("lrc")
        guard FileManager.default.fileExists(atPath: lrcURL.path) else { return nil }
        guard let handle = try? FileHandle(forReadingFrom: lrcURL) else { return nil }
        defer { try? handle.close() }
        guard let data = try? handle.read(upToCount: Self.maxLrcBytes) else { return nil }
        return String(data: data, encoding: .utf8)
    }
}
