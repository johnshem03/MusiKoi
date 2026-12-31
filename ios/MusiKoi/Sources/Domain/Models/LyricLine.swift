import Foundation

struct LyricLine: Identifiable, Equatable {
    let id: String
    let timestampMs: Int64?
    let text: String
    let isSynced: Bool
}
