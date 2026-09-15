import Foundation
import SwiftData

/// A note. Field layout mirrors the Android build (uuid/title/content/
/// timestamp/createdAt/updatedAt/deletedAt/pinned), so backup files and
/// [[backlinks]] behave identically across platforms.
@Model
final class Note {
    var uuid: String
    var title: String
    var content: String
    var timestamp: Date
    var createdAt: Date
    var updatedAt: Date
    var deletedAt: Date?
    var pinned: Bool

    init(
        title: String = "",
        content: String = "",
        timestamp: Date = Date(),
        pinned: Bool = false
    ) {
        self.uuid = UUID().uuidString
        self.title = title
        self.content = content
        self.timestamp = timestamp
        self.createdAt = Date()
        self.updatedAt = Date()
        self.deletedAt = nil
        self.pinned = pinned
    }
}
