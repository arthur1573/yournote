import Foundation
import UIKit

/// Stores note images inside the app sandbox (Documents/images), with the
/// same naming scheme as the Android build: `img_<millis>_<random>.jpg`.
/// Note content references them with `[img:fileName]`.
enum ImageStore {

    static func imagesDir() -> URL {
        let dir = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("images", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir
    }

    /// Compresses a picked image to JPEG (85%, longest side 2048) and returns
    /// the stored file name, or nil on failure.
    static func saveImage(_ source: URL) -> String? {
        guard let data = try? Data(contentsOf: source),
              let image = UIImage(data: data) else { return nil }
        let maxDim: CGFloat = 2048
        var size = image.size
        if max(size.width, size.height) > maxDim {
            let scale = maxDim / max(size.width, size.height)
            size = CGSize(width: size.width * scale, height: size.height * scale)
        }
        let renderer = UIGraphicsImageRenderer(size: size)
        let resized = renderer.image { _ in
            image.draw(in: CGRect(origin: .zero, size: size))
        }
        guard let jpeg = resized.jpegData(compressionQuality: 0.85) else { return nil }
        let name = "img_\(Int(Date().timeIntervalSince1970 * 1000))_\(Int.random(in: 1000...9999)).jpg"
        let url = imagesDir().appendingPathComponent(name)
        do {
            try jpeg.write(to: url)
            return name
        } catch {
            return nil
        }
    }

    static func imageURL(_ name: String) -> URL {
        imagesDir().appendingPathComponent(name)
    }

    /// Extracts `[img:name]` markers from note content.
    static func imageNames(from content: String) -> [String] {
        let regex = try! NSRegularExpression(pattern: "\\[img:([^\\]]+)\\]")
        let ns = content as NSString
        return regex.matches(in: content, range: NSRange(location: 0, length: ns.length))
            .compactMap { m in
                ns.substring(with: m.range(at: 1))
            }
    }
}
