import XCTest
@testable import MusiKoi

final class MusiKoiCoreTests: XCTestCase {
    func testInputSanitizerParsesMessyFilename() {
        let track = Track(
            id: "t1",
            url: URL(fileURLWithPath: "/tmp/01. Daft Punk - Instant Crush [Official Video] (320kbps).mp3"),
            title: "<unknown>",
            artist: "<unknown>",
            album: "Unknown Album",
            durationMs: 337_000,
            folderName: "Electronic",
            relativePath: "Music/Electronic/01. Daft Punk - Instant Crush [Official Video] (320kbps).mp3",
            fileName: "01. Daft Punk - Instant Crush [Official Video] (320kbps).mp3",
            fileSizeBytes: 1024,
            bookmarkId: nil
        )

        let parsed = InputSanitizer.parseTrackMetadata(track: track)
        XCTAssertEqual(parsed.artist, "Daft Punk")
        XCTAssertEqual(parsed.title, "Instant Crush")
        XCTAssertEqual(parsed.album, "")
        XCTAssertEqual(parsed.durationSec, 337)
    }

    func testInputSanitizerNormalizesDiacriticsAndPunctuation() {
        let normalized = InputSanitizer.normalizeForSimilarity("Café — Déjà Vu!")
        XCTAssertEqual(normalized, "cafe deja vu")
    }

    func testParseLrcHandlesOffsetMultiTimestampsAndPlainFallback() {
        let parser = ParseLrcUseCase()
        let lrc = """
        [ar:Artist]
        [ti:Track]
        [offset:500]
        [00:10.50][00:40.00] Chorus line
        [00:05.00] First line
        """

        let synced = parser.parse(syncedLyrics: lrc, plainLyrics: nil)
        XCTAssertEqual(synced.count, 3)
        XCTAssertEqual(synced[0].timestampMs, 5_500)
        XCTAssertEqual(synced[0].text, "First line")
        XCTAssertEqual(synced[1].timestampMs, 11_000)
        XCTAssertEqual(synced[2].timestampMs, 40_500)
        XCTAssertTrue(synced.allSatisfy { $0.isSynced })

        let plain = parser.parse(syncedLyrics: nil, plainLyrics: "Line A\n\nLine B\n")
        XCTAssertEqual(plain.count, 2)
        XCTAssertFalse(plain[0].isSynced)
        XCTAssertNil(plain[0].timestampMs)
    }

    func testMatchLyricsDurationAndSyncedScoring() {
        let db = LyricsDatabase(inMemory: true)
        let matcher = MatchLyricsUseCase(lyricsDatabase: db, lrcLibApi: LrcLibApi())
        let query = ParsedTrackQuery(title: "Midnight City", artist: "M83", album: "", durationSec: 243)

        let studioSynced = LrcLibTrackResponse(
            id: 1,
            trackName: "Midnight City",
            artistName: "M83",
            duration: 243.5,
            syncedLyrics: "[00:01.00] Waiting in a car"
        )
        let remixPlain = LrcLibTrackResponse(
            id: 2,
            trackName: "Midnight City",
            artistName: "M83",
            duration: 310.0,
            plainLyrics: "Waiting in a car"
        )

        XCTAssertGreaterThan(
            matcher.scoreCandidate(studioSynced, query: query),
            matcher.scoreCandidate(remixPlain, query: query)
        )
    }

    func testLyricsDatabaseUpsertAndLookup() async {
        let db = LyricsDatabase(inMemory: true)
        let entity = LyricsEntity(
            trackId: "abc123",
            fileSizeBytes: 2048,
            durationMs: 180_000,
            syncedLyrics: "[00:02.00] Hello",
            plainLyrics: "Hello",
            matchedTitle: "Song",
            matchedArtist: "Artist",
            source: LyricsSource.lrclibExact.rawValue,
            isInstrumental: false,
            updatedAtMs: 1_000
        )

        await db.upsert(entity)
        let fetched = await db.getCachedLyrics(trackId: "abc123", fileSizeBytes: 2048, durationMs: 180_000)
        XCTAssertEqual(fetched, entity)

        let wrongSize = await db.getCachedLyrics(trackId: "abc123", fileSizeBytes: 9999, durationMs: 180_000)
        XCTAssertNil(wrongSize)
    }

    func testBassEnergyBusDelayAndStaleDecay() {
        let bus = BassEnergyBus()
        let t0: UInt64 = 1_000_000_000

        bus.publish(energy: 0.8, punch: 0.5, stereoTilt: -0.2, nowNanos: t0)

        let ready = bus.sampleCurrent(nowNanos: t0 + 120_000_000)
        XCTAssertEqual(ready.energy, 0.8, accuracy: 0.001)
        XCTAssertEqual(ready.punch, 0.5, accuracy: 0.001)
        XCTAssertEqual(ready.stereoTilt, -0.2, accuracy: 0.001)

        let fading = bus.sampleCurrent(nowNanos: t0 + 255_000_000)
        XCTAssertLessThan(fading.energy, 0.8)
        XCTAssertGreaterThan(fading.energy, 0.0)

        let expired = bus.sampleCurrent(nowNanos: t0 + 400_000_000)
        XCTAssertEqual(expired, .zero)
    }
}
