import Foundation

struct ParsedTrackQuery: Equatable {
    let title: String
    let artist: String
    let album: String
    let durationSec: Int
}

/// Sanitizes filenames, metadata tags, and search strings before network or SQLite operations,
/// and extracts clean title/artist signals from messy filenames.
enum InputSanitizer {
    private static let extensionRegex = try! NSRegularExpression(
        pattern: #"\.(mp3|flac|m4a|wav|ogg|opus|aac|alac|aiff)$"#,
        options: [.caseInsensitive]
    )
    private static let leadingTrackNumRegex = try! NSRegularExpression(
        pattern: #"^\d{1,3}\s*[.\-)]\s*"#,
        options: []
    )
    private static let bracketNoiseRegex = try! NSRegularExpression(
        pattern: #"(\[[^\]]*(official|lyrics?|audio|video|320kbps|flac|hd|hq|remaster|visualizer|mv|explicit|clean)[^\]]*\]|\([^\)]*(official|lyrics?|audio|video|320kbps|flac|hd|hq|remaster|visualizer|mv|explicit|clean)[^\)]*\))"#,
        options: [.caseInsensitive]
    )
    private static let trailingNoiseWordsRegex = try! NSRegularExpression(
        pattern: #"\b(official\s+music\s+video|official\s+video|official\s+audio|lyric\s+video|remastered|hd|hq|320kbps)\b"#,
        options: [.caseInsensitive]
    )
    private static let whitespaceRegex = try! NSRegularExpression(pattern: #"\s+"#, options: [])
    private static let nonAlphanumRegex = try! NSRegularExpression(pattern: #"[^a-z0-9\s]"#, options: [])

    private static let unknownValues: Set<String> = [
        "",
        "<unknown>",
        "unknown",
        "unknown artist",
        "unknown album",
        "untitled",
        "none",
        "n/a"
    ]

    static func sanitizeQuery(_ raw: String?, maxLength: Int = 120) -> String {
        guard let raw = raw, !raw.isEmpty else { return "" }
        let scalars = raw.unicodeScalars.map { scalar -> String in
            CharacterSet.controlCharacters.contains(scalar) ? " " : String(scalar)
        }.joined()
        var working = scalars.replacingOccurrences(of: "..", with: " ")
        working = replaceMatches(in: working, regex: whitespaceRegex, with: " ")
        working = working.trimmingCharacters(in: .whitespacesAndNewlines)
        if working.count > maxLength {
            return String(working.prefix(maxLength))
        }
        return working
    }

    static func isUnknownTag(_ raw: String?) -> Bool {
        let cleaned = sanitizeQuery(raw)
        return unknownValues.contains(cleaned.lowercased())
    }

    static func cleanTitleNoise(_ raw: String) -> String {
        var working = sanitizeQuery(raw, maxLength: 200)
        working = replaceMatches(in: working, regex: extensionRegex, with: "")
        working = working.replacingOccurrences(of: "_", with: " ")
        working = replaceMatches(in: working, regex: bracketNoiseRegex, with: " ")
        working = replaceMatches(in: working, regex: trailingNoiseWordsRegex, with: " ")
        working = replaceMatches(in: working, regex: leadingTrackNumRegex, with: "")
        working = replaceMatches(in: working, regex: whitespaceRegex, with: " ")
        let trimSet = CharacterSet(charactersIn: " -–—")
        working = working.trimmingCharacters(in: trimSet)
        return sanitizeQuery(working)
    }

    static func parseTrackMetadata(track: Track) -> ParsedTrackQuery {
        let durationSec = max(0, Int((Double(track.durationMs) / 1000.0).rounded()))
        let rawTitle = sanitizeQuery(track.title)
        let rawArtist = sanitizeQuery(track.artist)
        let rawAlbum = isUnknownTag(track.album) ? "" : sanitizeQuery(track.album)

        let cleanedFileBase = cleanTitleNoise(track.fileName)
        let rawFileBaseNoExt = replaceMatches(in: track.fileName, regex: extensionRegex, with: "")
            .trimmingCharacters(in: .whitespacesAndNewlines)

        let titleMissing = isUnknownTag(rawTitle)
            || rawTitle.caseInsensitiveCompare(rawFileBaseNoExt) == .orderedSame
            || rawTitle.caseInsensitiveCompare(track.fileName) == .orderedSame
        let artistMissing = isUnknownTag(rawArtist)

        var resolvedTitle = isUnknownTag(rawTitle) ? "" : cleanTitleNoise(rawTitle)
        var resolvedArtist = artistMissing ? "" : sanitizeQuery(rawArtist)

        if titleMissing || artistMissing {
            if let split = splitArtistAndTitle(cleanedFileBase) {
                if resolvedArtist.isEmpty { resolvedArtist = split.artist }
                if titleMissing || resolvedTitle.isEmpty { resolvedTitle = split.title }
            } else if resolvedTitle.isEmpty {
                resolvedTitle = cleanedFileBase
            }
        }

        if resolvedTitle.isEmpty {
            let fallback = sanitizeQuery(rawFileBaseNoExt)
            resolvedTitle = fallback.isEmpty ? "Unknown" : fallback
        }

        return ParsedTrackQuery(
            title: resolvedTitle,
            artist: resolvedArtist,
            album: rawAlbum,
            durationSec: durationSec
        )
    }

    static func normalizeForSimilarity(_ raw: String) -> String {
        guard !raw.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return "" }
        let folded = raw
            .folding(options: [.diacriticInsensitive, .caseInsensitive], locale: Locale(identifier: "en_US_POSIX"))
            .lowercased()
        let cleaned = replaceMatches(in: folded, regex: nonAlphanumRegex, with: " ")
        return replaceMatches(in: cleaned, regex: whitespaceRegex, with: " ")
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private static func splitArtistAndTitle(_ cleanedName: String) -> (artist: String, title: String)? {
        let delimiters = [" - ", " – ", " — "]
        for delimiter in delimiters {
            if let range = cleanedName.range(of: delimiter), range.lowerBound > cleanedName.startIndex, range.upperBound < cleanedName.endIndex {
                let left = sanitizeQuery(String(cleanedName[..<range.lowerBound]))
                let right = sanitizeQuery(String(cleanedName[range.upperBound...]))
                if !left.isEmpty && !right.isEmpty {
                    return (left, right)
                }
            }
        }
        return nil
    }

    private static func replaceMatches(in input: String, regex: NSRegularExpression, with template: String) -> String {
        let range = NSRange(input.startIndex..<input.endIndex, in: input)
        return regex.stringByReplacingMatches(in: input, options: [], range: range, withTemplate: template)
    }
}
