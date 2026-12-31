import Foundation

struct FallbackLyricsPayload: Equatable {
    let syncedLyrics: String?
    let plainLyrics: String?
    let matchedTitle: String
    let matchedArtist: String
}

protocol FallbackLyricsScraper {
    func fetchLyrics(
        title: String,
        artist: String,
        album: String,
        durationSec: Int
    ) async -> FallbackLyricsPayload?
}

final class NoOpFallbackLyricsScraper: FallbackLyricsScraper {
    func fetchLyrics(
        title: String,
        artist: String,
        album: String,
        durationSec: Int
    ) async -> FallbackLyricsPayload? {
        return nil
    }
}
