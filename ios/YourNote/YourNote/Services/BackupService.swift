import Foundation

/// JSON backup / restore, same note fields as the Android build so a backup
/// file can be shared between platforms.
enum BackupService {

    struct BackupFile: Codable {
        let app: String
        let version: Int
        let exportedAt: Int64
        let notes: [BackupNote]
    }

    struct BackupNote: Codable {
        let uuid: String
        let title: String
        let content: String
        let timestamp: Int64
        let createdAt: Int64
        let updatedAt: Int64
        let deletedAt: Int64?
        let pinned: Bool
    }

    static func exportData(notes: [Note]) throws -> Data {
        let items = notes.map { n in
            BackupNote(
                uuid: n.uuid,
                title: n.title,
                content: n.content,
                timestamp: Int64(n.timestamp.timeIntervalSince1970 * 1000),
                createdAt: Int64(n.createdAt.timeIntervalSince1970 * 1000),
                updatedAt: Int64(n.updatedAt.timeIntervalSince1970 * 1000),
                deletedAt: n.deletedAt.map { Int64($0.timeIntervalSince1970 * 1000) },
                pinned: n.pinned
            )
        }
        let file = BackupFile(app: "yournote", version: 1, exportedAt: Int64(Date().timeIntervalSince1970 * 1000), notes: items)
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        return try encoder.encode(file)
    }

    /// Returns notes parsed from backup data (timestamps as Date).
    static func importNotes(_ data: Data) throws -> [Note] {
        let file = try JSONDecoder().decode(BackupFile.self, from: data)
        return file.notes.map { b in
            let note = Note(title: b.title, content: b.content)
            note.uuid = b.uuid
            note.timestamp = Date(timeIntervalSince1970: Double(b.timestamp) / 1000)
            note.createdAt = Date(timeIntervalSince1970: Double(b.createdAt) / 1000)
            note.updatedAt = Date(timeIntervalSince1970: Double(b.updatedAt) / 1000)
            note.deletedAt = b.deletedAt.map { Date(timeIntervalSince1970: Double($0) / 1000) }
            note.pinned = b.pinned
            return note
        }
    }
}
