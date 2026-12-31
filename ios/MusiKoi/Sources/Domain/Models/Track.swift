import Foundation

struct Track: Identifiable, Hashable, Codable {
    let id: String
    let url: URL
    let title: String
    let artist: String
    let album: String
    let durationMs: Int64
    let folderName: String
    let relativePath: String
    let fileName: String
    let fileSizeBytes: Int64
    let bookmarkId: String?

    var formattedDuration: String {
        formatDurationMs(durationMs)
    }
}

func formatDurationMs(_ ms: Int64) -> String {
    let totalSeconds = max(0, ms / 1000)
    let minutes = totalSeconds / 60
    let seconds = totalSeconds % 60
    return String(format: "%02d:%02d", minutes, seconds)
}
