import Foundation

struct LrcLibTrackResponse: Codable, Equatable {
    let id: Int64
    let trackName: String?
    let artistName: String?
    let albumName: String?
    let duration: Double?
    let instrumental: Bool
    let plainLyrics: String?
    let syncedLyrics: String?

    init(
        id: Int64 = 0,
        trackName: String? = nullString,
        artistName: String? = nil,
        albumName: String? = nil,
        duration: Double? = nil,
        instrumental: Bool = false,
        plainLyrics: String? = nil,
        syncedLyrics: String? = nil
    ) {
        self.id = id
        self.trackName = trackName
        self.artistName = artistName
        self.albumName = albumName
        self.duration = duration
        self.instrumental = instrumental
        self.plainLyrics = plainLyrics
        self.syncedLyrics = syncedLyrics
    }

    private static let nullString: String? = nil

    enum CodingKeys: String, CodingKey {
        case id, trackName, artistName, albumName, duration, instrumental, plainLyrics, syncedLyrics
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = (try? container.decode(Int64.self, forKey: .id)) ?? 0
        trackName = try? container.decodeIfPresent(String.self, forKey: .trackName)
        artistName = try? container.decodeIfPresent(String.self, forKey: .artistName)
        albumName = try? container.decodeIfPresent(String.self, forKey: .albumName)
        duration = try? container.decodeIfPresent(Double.self, forKey: .duration)
        instrumental = (try? container.decode(Bool.self, forKey: .instrumental)) ?? false
        plainLyrics = try? container.decodeIfPresent(String.self, forKey: .plainLyrics)
        syncedLyrics = try? container.decodeIfPresent(String.self, forKey: .syncedLyrics)
    }
}

/// HTTPS-only LRCLIB REST client using URLSession.
final class LrcLibApi {
    private static let baseURL = "https://lrclib.net/api"
    private let session: URLSession

    init(session: URLSession? = nil) {
        if let session = session {
            self.session = session
        } else {
            let config = URLSessionConfiguration.ephemeral
            config.timeoutIntervalForRequest = 10
            config.timeoutIntervalForResource = 15
            config.httpAdditionalHeaders = [
                "User-Agent": "MusiKoi-iOS/1.0.0",
                "Accept": "application/json"
            ]
            self.session = URLSession(configuration: config)
        }
    }

    func getExact(
        trackName: String,
        artistName: String,
        albumName: String? = nil,
        durationSec: Int? = nil
    ) async -> LrcLibTrackResponse? {
        let cleanTrack = InputSanitizer.sanitizeQuery(trackName)
        let cleanArtist = InputSanitizer.sanitizeQuery(artistName)
        guard !cleanTrack.isEmpty && !cleanArtist.isEmpty else { return nil }

        let cleanAlbum = InputSanitizer.sanitizeQuery(albumName)
        var components = URLComponents(string: "\(Self.baseURL)/get")
        var items = [
            URLQueryItem(name: "track_name", value: cleanTrack),
            URLQueryItem(name: "artist_name", value: cleanArtist)
        ]
        if !cleanAlbum.isEmpty {
            items.append(URLQueryItem(name: "album_name", value: cleanAlbum))
        }
        if let durationSec = durationSec, durationSec > 0 {
            items.append(URLQueryItem(name: "duration", value: String(durationSec)))
        }
        components?.queryItems = items
        guard let url = components?.url else { return nil }

        do {
            let (data, response) = try await session.data(from: url)
            guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
                return nil
            }
            return try JSONDecoder().decode(LrcLibTrackResponse.self, from: data)
        } catch {
            return nil
        }
    }

    func search(
        query: String? = nil,
        trackName: String? = nil,
        artistName: String? = nil,
        albumName: String? = nil
    ) async -> [LrcLibTrackResponse] {
        let cleanQuery = InputSanitizer.sanitizeQuery(query)
        let cleanTrack = InputSanitizer.sanitizeQuery(trackName)
        let cleanArtist = InputSanitizer.sanitizeQuery(artistName)
        let cleanAlbum = InputSanitizer.sanitizeQuery(albumName)
        guard !cleanQuery.isEmpty || !cleanTrack.isEmpty else { return [] }

        var components = URLComponents(string: "\(Self.baseURL)/search")
        var items: [URLQueryItem] = []
        if !cleanQuery.isEmpty { items.append(URLQueryItem(name: "q", value: cleanQuery)) }
        if !cleanTrack.isEmpty { items.append(URLQueryItem(name: "track_name", value: cleanTrack)) }
        if !cleanArtist.isEmpty { items.append(URLQueryItem(name: "artist_name", value: cleanArtist)) }
        if !cleanAlbum.isEmpty { items.append(URLQueryItem(name: "album_name", value: cleanAlbum)) }
        components?.queryItems = items
        guard let url = components?.url else { return [] }

        do {
            let (data, response) = try await session.data(from: url)
            guard let http = response as? HTTPURLResponse, (200...299).contains(http.statusCode) else {
                return []
            }
            return try JSONDecoder().decode([LrcLibTrackResponse].self, from: data)
        } catch {
            return []
        }
    }
}
