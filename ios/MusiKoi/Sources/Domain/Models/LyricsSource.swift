import Foundation

enum LyricsSource: String, Codable {
    case offlineCache = "OFFLINE_CACHE"
    case localLrc = "LOCAL_LRC"
    case lrclibExact = "LRCLIB_EXACT"
    case lrclibFuzzy = "LRCLIB_FUZZY"
    case fallback = "FALLBACK"
    case manual = "MANUAL"
    case instrumental = "INSTRUMENTAL"
    case none = "NONE"

    var label: String {
        switch self {
        case .offlineCache: return "Offline Cache"
        case .localLrc: return "Local .lrc"
        case .lrclibExact: return "LRCLIB Synced"
        case .lrclibFuzzy: return "LRCLIB Smart Match"
        case .fallback: return "Fallback"
        case .manual: return "Manual Match"
        case .instrumental: return "Instrumental"
        case .none: return "No Lyrics"
        }
    }
}

struct LyricsMatchResult: Equatable {
    let lines: [LyricLine]
    let isSynced: Bool
    let isInstrumental: Bool
    let source: LyricsSource
    let matchedTitle: String
    let matchedArtist: String

    init(
        lines: [LyricLine],
        isSynced: Bool,
        isInstrumental: Bool = false,
        source: LyricsSource,
        matchedTitle: String = "",
        matchedArtist: String = ""
    ) {
        self.lines = lines
        self.isSynced = isSynced
        self.isInstrumental = isInstrumental
        self.source = source
        self.matchedTitle = matchedTitle
        self.matchedArtist = matchedArtist
    }
}
