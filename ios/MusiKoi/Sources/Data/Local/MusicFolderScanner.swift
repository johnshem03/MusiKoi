import AVFoundation
import Foundation

struct LibraryScanResult {
    let tracks: [Track]
    let folders: [String]
}

/// Scans `Documents/` (exposed as `On My iPhone -> MusiKoi` in the Files app)
/// and any linked security-scoped folders picked by the user.
final class MusicFolderScanner {
    static let supportedExtensions: Set<String> = [
        "mp3", "flac", "m4a", "wav", "ogg", "opus", "aac", "alac", "aiff"
    ]

    private let preferencesStore: PreferencesStore

    init(preferencesStore: PreferencesStore) {
        self.preferencesStore = preferencesStore
    }

    func ensureAppMusicDirectory() -> URL {
        let docsURL = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let musicURL = docsURL.appendingPathComponent("Music", isDirectory: true)
        if !FileManager.default.fileExists(atPath: musicURL.path) {
            try? FileManager.default.createDirectory(at: musicURL, withIntermediateDirectories: true)
        }
        return docsURL
    }

    func scanLibrary() async -> LibraryScanResult {
        let docsURL = ensureAppMusicDirectory()
        var discovered: [Track] = []
        var seenPaths = Set<String>()

        // 1. Scan app Documents directory ("On My iPhone -> MusiKoi")
        let docsTracks = await scanRootDirectory(
            rootURL: docsURL,
            rootLabel: "Music",
            bookmarkId: nil
        )
        for track in docsTracks {
            let key = track.url.standardizedFileURL.path
            if seenPaths.insert(key).inserted {
                discovered.append(track)
            }
        }

        // 2. Scan user-linked security-scoped folders
        for bookmark in preferencesStore.loadFolderBookmarks() {
            guard let folderURL = preferencesStore.resolveBookmark(id: bookmark.id) else {
                continue
            }
            let accessed = folderURL.startAccessingSecurityScopedResource()
            defer {
                if accessed { folderURL.stopAccessingSecurityScopedResource() }
            }

            let externalTracks = await scanRootDirectory(
                rootURL: folderURL,
                rootLabel: bookmark.displayName,
                bookmarkId: bookmark.id
            )
            for track in externalTracks {
                let key = track.url.standardizedFileURL.path
                if seenPaths.insert(key).inserted {
                    discovered.append(track)
                }
            }
        }

        let sortedTracks = discovered.sorted { lhs, rhs in
            let folderOrder = lhs.folderName.localizedStandardCompare(rhs.folderName)
            if folderOrder != .orderedSame { return folderOrder == .orderedAscending }
            return lhs.title.localizedStandardCompare(rhs.title) == .orderedAscending
        }

        let uniqueFolders = Array(Set(sortedTracks.map { $0.folderName }))
            .sorted { $0.localizedStandardCompare($1) == .orderedAscending }

        return LibraryScanResult(
            tracks: sortedTracks,
            folders: ["All"] + uniqueFolders
        )
    }

    private func scanRootDirectory(
        rootURL: URL,
        rootLabel: String,
        bookmarkId: String?
    ) async -> [Track] {
        let fm = FileManager.default
        let resourceKeys: [URLResourceKey] = [.isRegularFileKey, .fileSizeKey, .nameKey]
        guard let enumerator = fm.enumerator(
            at: rootURL,
            includingPropertiesForKeys: resourceKeys,
            options: [.skipsHiddenFiles, .skipsPackageDescendants]
        ) else {
            return []
        }

        var candidateURLs: [(url: URL, size: Int64)] = []
        while let fileURL = enumerator.nextObject() as? URL {
            let ext = fileURL.pathExtension.lowercased()
            guard Self.supportedExtensions.contains(ext) else { continue }
            guard let values = try? fileURL.resourceValues(forKeys: Set(resourceKeys)),
                  values.isRegularFile == true else {
                continue
            }
            candidateURLs.append((url: fileURL, size: Int64(values.fileSize ?? 0)))
        }

        let rootPath = rootURL.standardizedFileURL.path
        var tracks: [Track] = []
        tracks.reserveCapacity(candidateURLs.count)

        for item in candidateURLs {
            let fileURL = item.url
            let fileName = fileURL.lastPathComponent
            let fullPath = fileURL.standardizedFileURL.path
            var relative = fullPath
            if fullPath.hasPrefix(rootPath) {
                relative = String(fullPath.dropFirst(rootPath.count))
                    .trimmingCharacters(in: CharacterSet(charactersIn: "/"))
            }

            let folderName = resolveFolderName(relativePath: relative, rootLabel: rootLabel)
            let metadata = await readAudioMetadata(from: fileURL, fallbackFileName: fileName)
            let trackId = stableTrackId(relativePath: "\(bookmarkId ?? "local"):\(relative)")

            tracks.append(
                Track(
                    id: trackId,
                    url: fileURL,
                    title: metadata.title,
                    artist: metadata.artist,
                    album: metadata.album,
                    durationMs: metadata.durationMs,
                    folderName: folderName,
                    relativePath: relative,
                    fileName: fileName,
                    fileSizeBytes: item.size,
                    bookmarkId: bookmarkId
                )
            )
        }

        return tracks
    }

    private func resolveFolderName(relativePath: String, rootLabel: String) -> String {
        let components = relativePath.split(separator: "/").map(String.init)
        guard components.count > 1 else {
            return rootLabel
        }
        let dirComponents = Array(components.dropLast())
        if let first = dirComponents.first, first.caseInsensitiveCompare("Music") == .orderedSame {
            if dirComponents.count > 1 {
                return dirComponents[1]
            }
            return "Music"
        }
        return dirComponents.first ?? rootLabel
    }

    private func readAudioMetadata(
        from url: URL,
        fallbackFileName: String
    ) async -> (title: String, artist: String, album: String, durationMs: Int64) {
        let asset = AVURLAsset(url: url)

        var durationMs: Int64 = 0
        if let duration = try? await asset.load(.duration), duration.isNumeric && duration.seconds.isFinite && duration.seconds > 0 {
            durationMs = Int64((duration.seconds * 1000.0).rounded())
        }

        var rawTitle = ""
        var rawArtist = ""
        var rawAlbum = ""

        if let commonItems = try? await asset.load(.commonMetadata) {
            for item in commonItems {
                guard let key = item.commonKey else { continue }
                guard let value = try? await item.load(.stringValue) else { continue }
                let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
                if trimmed.isEmpty { continue }

                switch key {
                case .commonKeyTitle where rawTitle.isEmpty:
                    rawTitle = trimmed
                case .commonKeyArtist where rawArtist.isEmpty:
                    rawArtist = trimmed
                case .commonKeyAlbumName where rawAlbum.isEmpty:
                    rawAlbum = trimmed
                default:
                    break
                }
            }
        }

        let cleanedFileTitle = InputSanitizer.cleanTitleNoise(fallbackFileName)
        let title = InputSanitizer.isUnknownTag(rawTitle) ? (cleanedFileTitle.isEmpty ? fallbackFileName : cleanedFileTitle) : rawTitle
        let artist = InputSanitizer.isUnknownTag(rawArtist) ? "Unknown Artist" : rawArtist
        let album = InputSanitizer.isUnknownTag(rawAlbum) ? "" : rawAlbum

        return (title: title, artist: artist, album: album, durationMs: durationMs)
    }

    private func stableTrackId(relativePath: String) -> String {
        // Deterministic FNV-1a 64-bit hash so Room/SQLite lyrics cache stays valid across launches.
        var hash: UInt64 = 0xcbf29ce484222325
        for byte in relativePath.utf8 {
            hash ^= UInt64(byte)
            hash = hash &* 0x100000001b3
        }
        return String(format: "%016llx", hash)
    }
}
