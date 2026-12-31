import Foundation

struct UserPreferences: Equatable {
    var isShuffleEnabled: Bool = false
    var repeatMode: RepeatMode = .off
    var selectedFolder: String = "All"
    var isCrossfadeEnabled: Bool = false
    var crossfadeDurationSec: Int = 4
    var isAutomixEnabled: Bool = false
    var lastTrackId: String = ""
    var lastTrackFolder: String = "All"
    var lastPositionMs: Int64 = 0
}

struct FolderBookmark: Codable, Identifiable, Equatable {
    let id: String
    let displayName: String
    let bookmarkData: Data
}

/// Persists user preferences, resume-where-you-left-off session state,
/// and security-scoped external folder bookmarks in UserDefaults.
final class PreferencesStore {
    private let defaults: UserDefaults

    private enum Keys {
        static let shuffleEnabled = "musikoi.shuffle_enabled"
        static let repeatMode = "musikoi.repeat_mode"
        static let selectedFolder = "musikoi.selected_folder"
        static let crossfadeEnabled = "musikoi.crossfade_enabled"
        static let crossfadeDurationSec = "musikoi.crossfade_duration_sec"
        static let automixEnabled = "musikoi.automix_enabled"
        static let lastTrackId = "musikoi.last_track_id"
        static let lastTrackFolder = "musikoi.last_track_folder"
        static let lastPositionMs = "musikoi.last_position_ms"
        static let folderBookmarks = "musikoi.folder_bookmarks"
    }

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    func load() -> UserPreferences {
        let repeatRaw = defaults.string(forKey: Keys.repeatMode) ?? RepeatMode.off.rawValue
        let repeatMode = RepeatMode(rawValue: repeatRaw) ?? .off
        let rawDuration = defaults.object(forKey: Keys.crossfadeDurationSec) as? Int ?? 4
        let clampedDuration = min(12, max(1, rawDuration))
        let lastPos = Int64(defaults.object(forKey: Keys.lastPositionMs) as? Int64 ?? Int64(defaults.integer(forKey: Keys.lastPositionMs)))

        return UserPreferences(
            isShuffleEnabled: defaults.bool(forKey: Keys.shuffleEnabled),
            repeatMode: repeatMode,
            selectedFolder: defaults.string(forKey: Keys.selectedFolder) ?? "All",
            isCrossfadeEnabled: defaults.bool(forKey: Keys.crossfadeEnabled),
            crossfadeDurationSec: clampedDuration,
            isAutomixEnabled: defaults.bool(forKey: Keys.automixEnabled),
            lastTrackId: defaults.string(forKey: Keys.lastTrackId) ?? "",
            lastTrackFolder: defaults.string(forKey: Keys.lastTrackFolder) ?? "All",
            lastPositionMs: max(0, lastPos)
        )
    }

    func setShuffleEnabled(_ enabled: Bool) {
        defaults.set(enabled, forKey: Keys.shuffleEnabled)
    }

    func setRepeatMode(_ mode: RepeatMode) {
        defaults.set(mode.rawValue, forKey: Keys.repeatMode)
    }

    func setSelectedFolder(_ folder: String) {
        defaults.set(folder, forKey: Keys.selectedFolder)
    }

    func setCrossfadeEnabled(_ enabled: Bool) {
        defaults.set(enabled, forKey: Keys.crossfadeEnabled)
    }

    func setCrossfadeDurationSec(_ seconds: Int) {
        defaults.set(min(12, max(1, seconds)), forKey: Keys.crossfadeDurationSec)
    }

    func setAutomixEnabled(_ enabled: Bool) {
        defaults.set(enabled, forKey: Keys.automixEnabled)
    }

    func saveLastPlayed(trackId: String, folder: String, positionMs: Int64) {
        defaults.set(trackId, forKey: Keys.lastTrackId)
        defaults.set(folder, forKey: Keys.lastTrackFolder)
        defaults.set(max(0, positionMs), forKey: Keys.lastPositionMs)
    }

    func saveLastPosition(_ positionMs: Int64) {
        defaults.set(max(0, positionMs), forKey: Keys.lastPositionMs)
    }

    func loadFolderBookmarks() -> [FolderBookmark] {
        guard let data = defaults.data(forKey: Keys.folderBookmarks) else { return [] }
        return (try? JSONDecoder().decode([FolderBookmark].self, from: data)) ?? []
    }

    @discardableResult
    func addFolderBookmark(url: URL) -> FolderBookmark? {
        let accessed = url.startAccessingSecurityScopedResource()
        defer {
            if accessed { url.stopAccessingSecurityScopedResource() }
        }

        guard let bookmarkData = try? url.bookmarkData(
            options: [],
            includingResourceValuesForKeys: nil,
            relativeTo: nil
        ) else {
            return nil
        }

        var bookmarks = loadFolderBookmarks()
        let displayName = url.lastPathComponent.isEmpty ? "Linked Folder" : url.lastPathComponent

        // Avoid duplicate bookmark pointing at the same resolved URL path
        let targetPath = url.standardizedFileURL.path
        if let existing = bookmarks.first(where: { bm in
            var stale = false
            if let resolved = try? URL(resolvingBookmarkData: bm.bookmarkData, options: [], relativeTo: nil, bookmarkDataIsStale: &stale) {
                return resolved.standardizedFileURL.path == targetPath
            }
            return false
        }) {
            return existing
        }

        let newBookmark = FolderBookmark(
            id: UUID().uuidString,
            displayName: displayName,
            bookmarkData: bookmarkData
        )
        bookmarks.append(newBookmark)
        saveFolderBookmarks(bookmarks)
        return newBookmark
    }

    func resolveBookmark(id: String) -> URL? {
        guard let bm = loadFolderBookmarks().first(where: { $0.id == id }) else { return nil }
        var isStale = false
        guard let url = try? URL(
            resolvingBookmarkData: bm.bookmarkData,
            options: [],
            relativeTo: nil,
            bookmarkDataIsStale: &isStale
        ) else {
            return nil
        }
        if isStale, let refreshed = try? url.bookmarkData(options: [], includingResourceValuesForKeys: nil, relativeTo: nil) {
            var all = loadFolderBookmarks()
            if let idx = all.firstIndex(where: { $0.id == id }) {
                all[idx] = FolderBookmark(id: bm.id, displayName: bm.displayName, bookmarkData: refreshed)
                saveFolderBookmarks(all)
            }
        }
        return url
    }

    func removeFolderBookmark(id: String) {
        let filtered = loadFolderBookmarks().filter { $0.id != id }
        saveFolderBookmarks(filtered)
    }

    private func saveFolderBookmarks(_ bookmarks: [FolderBookmark]) {
        if let encoded = try? JSONEncoder().encode(bookmarks) {
            defaults.set(encoded, forKey: Keys.folderBookmarks)
        }
    }
}
