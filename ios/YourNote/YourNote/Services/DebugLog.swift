import Foundation

/// Simple file logger (same spirit as the Android debug log). Writes to
/// Documents/logs/yournote.log, always on; the settings screen shows the
/// location and can export the file.
enum DebugLog {
    private static let lock = NSLock()

    static var logURL: URL {
        let dir = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("logs", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir.appendingPathComponent("yournote.log")
    }

    static func log(_ tag: String, _ message: String) {
        let line = "\(Date()) [\(tag)] \(message)\n"
        lock.lock()
        defer { lock.unlock() }
        do {
            if let handle = try? FileHandle(forWritingTo: logURL) {
                handle.seekToEndOfFile()
                handle.write(line.data(using: .utf8)!)
                try? handle.close()
            } else {
                try line.data(using: .utf8)?.write(to: logURL)
            }
        } catch {}
    }

    static func contents() -> String {
        (try? String(contentsOf: logURL, encoding: .utf8)) ?? ""
    }
}
