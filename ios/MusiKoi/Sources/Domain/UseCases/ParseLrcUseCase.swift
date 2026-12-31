import Foundation

/// Parses synced LRC timestamps (`[mm:ss.xx]`, `[offset:+/-ms]`) with graceful plain-lyrics fallback.
final class ParseLrcUseCase {
    private static let timestampRegex = try! NSRegularExpression(
        pattern: #"\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?\]"#,
        options: []
    )
    private static let offsetRegex = try! NSRegularExpression(
        pattern: #"^\[offset:\s*([+-]?\d+)\s*\]$"#,
        options: [.caseInsensitive]
    )
    private static let metaTagRegex = try! NSRegularExpression(
        pattern: #"^\[(ar|ti|al|au|by|re|ve|length):.*\]$"#,
        options: [.caseInsensitive]
    )

    func parse(syncedLyrics: String?, plainLyrics: String?) -> [LyricLine] {
        if let synced = syncedLyrics, !synced.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            let parsedSynced = parseSyncedLrc(synced)
            if !parsedSynced.isEmpty {
                return parsedSynced
            }
        }
        return parsePlainLyrics(plainLyrics)
    }

    private func parseSyncedLrc(_ raw: String) -> [LyricLine] {
        var offsetMs: Int64 = 0
        var entries: [(timestampMs: Int64, text: String)] = []

        for rawLine in raw.components(separatedBy: .newlines) {
            let line = rawLine.trimmingCharacters(in: .whitespacesAndNewlines)
            if line.isEmpty { continue }

            let fullRange = NSRange(line.startIndex..<line.endIndex, in: line)
            if let offsetMatch = Self.offsetRegex.firstMatch(in: line, options: [], range: fullRange),
               let valueRange = Range(offsetMatch.range(at: 1), in: line),
               let parsedOffset = Int64(line[valueRange]) {
                offsetMs = parsedOffset
                continue
            }

            if Self.metaTagRegex.firstMatch(in: line, options: [], range: fullRange) != nil {
                continue
            }

            let matches = Self.timestampRegex.matches(in: line, options: [], range: fullRange)
            guard let lastMatch = matches.last,
                  let lastEndRange = Range(lastMatch.range, in: line) else {
                continue
            }

            let text = String(line[lastEndRange.upperBound...]).trimmingCharacters(in: .whitespacesAndNewlines)
            if text.isEmpty { continue }

            for match in matches {
                guard let minRange = Range(match.range(at: 1), in: line),
                      let secRange = Range(match.range(at: 2), in: line),
                      let minutes = Int64(line[minRange]),
                      let seconds = Int64(line[secRange]) else {
                    continue
                }

                var millisPart: Int64 = 0
                if match.range(at: 3).location != NSNotFound,
                   let fracRange = Range(match.range(at: 3), in: line) {
                    let rawFrac = String(line[fracRange])
                    switch rawFrac.count {
                    case 1: millisPart = (Int64(rawFrac) ?? 0) * 100
                    case 2: millisPart = (Int64(rawFrac) ?? 0) * 10
                    default: millisPart = Int64(String(rawFrac.prefix(3))) ?? 0
                    }
                }

                let timestampMs = max(0, (minutes * 60_000) + (seconds * 1_000) + millisPart + offsetMs)
                entries.append((timestampMs: timestampMs, text: text))
            }
        }

        let sorted = entries.sorted { $0.timestampMs < $1.timestampMs }
        return sorted.enumerated().map { index, item in
            LyricLine(
                id: "\(index)_\(item.timestampMs)",
                timestampMs: item.timestampMs,
                text: item.text,
                isSynced: true
            )
        }
    }

    private func parsePlainLyrics(_ raw: String?) -> [LyricLine] {
        guard let raw = raw, !raw.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            return []
        }
        return raw.components(separatedBy: .newlines)
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
            .enumerated()
            .map { index, text in
                LyricLine(
                    id: "\(index)_-1",
                    timestampMs: nil,
                    text: text,
                    isSynced: false
                )
            }
    }
}
