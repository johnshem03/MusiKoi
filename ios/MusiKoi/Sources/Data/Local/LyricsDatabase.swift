import Foundation
import SQLite3

private let SQLITE_TRANSIENT = unsafeBitCast(-1, to: sqlite3_destructor_type.self)

struct LyricsEntity: Equatable {
    let trackId: String
    let fileSizeBytes: Int64
    let durationMs: Int64
    let syncedLyrics: String?
    let plainLyrics: String?
    let matchedTitle: String
    let matchedArtist: String
    let source: String
    let isInstrumental: Bool
    let updatedAtMs: Int64
}

/// Offline SQLite lyrics cache keyed by `(track_id, file_size_bytes, duration_ms)`.
/// Uses parameterized queries exclusively.
actor LyricsDatabase {
    private var db: OpaquePointer?

    init(inMemory: Bool = false) {
        let path: String
        if inMemory {
            path = ":memory:"
        } else {
            let appSupport = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
                ?? FileManager.default.temporaryDirectory
            let folder = appSupport.appendingPathComponent("MusiKoi", isDirectory: true)
            try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
            path = folder.appendingPathComponent("musikoi_lyrics.sqlite").path
        }

        if sqlite3_open(path, &db) == SQLITE_OK {
            createSchemaIfNeeded()
        } else {
            if db != nil {
                sqlite3_close(db)
                db = nil
            }
        }
    }

    deinit {
        if let db = db {
            sqlite3_close(db)
        }
    }

    func getCachedLyrics(trackId: String, fileSizeBytes: Int64, durationMs: Int64) -> LyricsEntity? {
        guard let db = db else { return nil }
        let sql = """
        SELECT track_id, file_size_bytes, duration_ms, synced_lyrics, plain_lyrics,
               matched_title, matched_artist, source, is_instrumental, updated_at_ms
        FROM lyrics_cache
        WHERE track_id = ? AND file_size_bytes = ? AND duration_ms = ?
        LIMIT 1;
        """

        var stmt: OpaquePointer?
        guard sqlite3_prepare_v2(db, sql, -1, &stmt, nil) == SQLITE_OK, let stmt = stmt else {
            return nil
        }
        defer { sqlite3_finalize(stmt) }

        sqlite3_bind_text(stmt, 1, trackId, -1, SQLITE_TRANSIENT)
        sqlite3_bind_int64(stmt, 2, fileSizeBytes)
        sqlite3_bind_int64(stmt, 3, durationMs)

        guard sqlite3_step(stmt) == SQLITE_ROW else { return nil }

        return LyricsEntity(
            trackId: columnString(stmt, 0) ?? trackId,
            fileSizeBytes: sqlite3_column_int64(stmt, 1),
            durationMs: sqlite3_column_int64(stmt, 2),
            syncedLyrics: columnString(stmt, 3),
            plainLyrics: columnString(stmt, 4),
            matchedTitle: columnString(stmt, 5) ?? "",
            matchedArtist: columnString(stmt, 6) ?? "",
            source: columnString(stmt, 7) ?? "",
            isInstrumental: sqlite3_column_int(stmt, 8) != 0,
            updatedAtMs: sqlite3_column_int64(stmt, 9)
        )
    }

    func upsert(_ entity: LyricsEntity) {
        guard let db = db else { return }
        let sql = """
        INSERT INTO lyrics_cache (
            track_id, file_size_bytes, duration_ms, synced_lyrics, plain_lyrics,
            matched_title, matched_artist, source, is_instrumental, updated_at_ms
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT(track_id) DO UPDATE SET
            file_size_bytes = excluded.file_size_bytes,
            duration_ms = excluded.duration_ms,
            synced_lyrics = excluded.synced_lyrics,
            plain_lyrics = excluded.plain_lyrics,
            matched_title = excluded.matched_title,
            matched_artist = excluded.matched_artist,
            source = excluded.source,
            is_instrumental = excluded.is_instrumental,
            updated_at_ms = excluded.updated_at_ms;
        """

        var stmt: OpaquePointer?
        guard sqlite3_prepare_v2(db, sql, -1, &stmt, nil) == SQLITE_OK, let stmt = stmt else {
            return
        }
        defer { sqlite3_finalize(stmt) }

        sqlite3_bind_text(stmt, 1, entity.trackId, -1, SQLITE_TRANSIENT)
        sqlite3_bind_int64(stmt, 2, entity.fileSizeBytes)
        sqlite3_bind_int64(stmt, 3, entity.durationMs)
        bindOptionalText(stmt, index: 4, value: entity.syncedLyrics)
        bindOptionalText(stmt, index: 5, value: entity.plainLyrics)
        sqlite3_bind_text(stmt, 6, entity.matchedTitle, -1, SQLITE_TRANSIENT)
        sqlite3_bind_text(stmt, 7, entity.matchedArtist, -1, SQLITE_TRANSIENT)
        sqlite3_bind_text(stmt, 8, entity.source, -1, SQLITE_TRANSIENT)
        sqlite3_bind_int(stmt, 9, entity.isInstrumental ? 1 : 0)
        sqlite3_bind_int64(stmt, 10, entity.updatedAtMs)

        sqlite3_step(stmt)
    }

    private func createSchemaIfNeeded() {
        guard let db = db else { return }
        let sql = """
        CREATE TABLE IF NOT EXISTS lyrics_cache (
            track_id TEXT PRIMARY KEY NOT NULL,
            file_size_bytes INTEGER NOT NULL,
            duration_ms INTEGER NOT NULL,
            synced_lyrics TEXT,
            plain_lyrics TEXT,
            matched_title TEXT NOT NULL,
            matched_artist TEXT NOT NULL,
            source TEXT NOT NULL,
            is_instrumental INTEGER NOT NULL,
            updated_at_ms INTEGER NOT NULL
        );
        """
        sqlite3_exec(db, sql, nil, nil, nil)
    }

    private func bindOptionalText(_ stmt: OpaquePointer, index: Int32, value: String?) {
        if let value = value {
            sqlite3_bind_text(stmt, index, value, -1, SQLITE_TRANSIENT)
        } else {
            sqlite3_bind_null(stmt, index)
        }
    }

    private func columnString(_ stmt: OpaquePointer, _ index: Int32) -> String? {
        guard let cString = sqlite3_column_text(stmt, index) else { return nil }
        return String(cString: cString)
    }
}
