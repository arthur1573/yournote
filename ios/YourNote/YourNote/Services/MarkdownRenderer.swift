import Foundation
import SwiftUI

/// Lightweight markdown renderer for preview: **bold**, *italic*,
/// ~~strikethrough~~ and `[[note name]]` backlinks. Stored note text keeps the
/// literal markers, identical to the Android build.
enum MarkdownRenderer {

    /// Renders a note body into an AttributedString with bold/italic/strike
    /// spans and clickable backlinks (`[[name]]` is turned into a link with a
    /// "yournote://backlink/<name>" URL; the view handles navigation).
    static func render(_ text: String, baseFontSize: CGFloat) -> AttributedString {
        var out = AttributedString()
        var rest = Substring(text)

        while !rest.isEmpty {
            if let range = rest.range(of: #"\[\[([^\[\]\n]+)\]\]"#, options: .regularExpression) {
                out += renderPlain(String(rest[..<range.lowerBound]), baseFontSize: baseFontSize)
                let name = String(rest[range]).replacingOccurrences(of: "[[", with: "")
                    .replacingOccurrences(of: "]]", with: "")
                var link = AttributedString(String(rest[range]))
                link.link = URL(string: "yournote://backlink/\(name.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? name)")
                link.foregroundColor = .blue
                link.underlineStyle = .single
                out += link
                rest = rest[range.upperBound...]
            } else {
                out += renderPlain(String(rest), baseFontSize: baseFontSize)
                break
            }
        }
        return out
    }

    private static func renderPlain(_ s: String, baseFontSize: CGFloat) -> AttributedString {
        var out = AttributedString()
        var rest = Substring(s)

        // Strikethrough first (outermost), then bold, then italic.
        while let range = rest.range(of: #"~~(.+?)~~"#, options: .regularExpression) {
            out += boldItalic(String(rest[..<range.lowerBound]), baseFontSize: baseFontSize)
            var seg = AttributedString(String(rest[range]).dropFirst(2).dropLast(2))
            seg.strikethroughStyle = .single
            out += seg
            rest = rest[range.upperBound...]
        }
        out += boldItalic(String(rest), baseFontSize: baseFontSize)
        return out
    }

    private static func boldItalic(_ s: String, baseFontSize: CGFloat) -> AttributedString {
        var out = AttributedString()
        var rest = Substring(s)
        while let range = rest.range(of: #"\*\*\*(.+?)\*\*\*"#, options: .regularExpression) {
            out += italicPass(String(rest[..<range.lowerBound]), baseFontSize: baseFontSize)
            var seg = AttributedString(String(rest[range]).dropFirst(3).dropLast(3))
            seg[AttributeScopes.SwiftUIAttributes.FontAttribute.self] = .system(size: baseFontSize, weight: .bold)
            seg[AttributeScopes.SwiftUIAttributes.ItalicAttribute.self] = true
            out += seg
            rest = rest[range.upperBound...]
        }
        out += italicPass(String(rest), baseFontSize: baseFontSize)
        return out
    }

    private static func italicPass(_ s: String, baseFontSize: CGFloat) -> AttributedString {
        var out = AttributedString()
        var rest = Substring(s)
        while let range = rest.range(of: #"\*\*(.+?)\*\*"#, options: .regularExpression) {
            out += underlinePass(String(rest[..<range.lowerBound]), baseFontSize: baseFontSize)
            var seg = AttributedString(String(rest[range]).dropFirst(2).dropLast(2))
            seg[AttributeScopes.SwiftUIAttributes.FontAttribute.self] = .system(size: baseFontSize, weight: .bold)
            out += seg
            rest = rest[range.upperBound...]
        }
        out += underlinePass(String(rest), baseFontSize: baseFontSize)
        return out
    }

    private static func underlinePass(_ s: String, baseFontSize: CGFloat) -> AttributedString {
        var out = AttributedString()
        var rest = Substring(s)
        while let range = rest.range(of: #"\*(.+?)\*"#, options: .regularExpression) {
            out += AttributedString(String(rest[..<range.lowerBound]))
            var seg = AttributedString(String(rest[range]).dropFirst().dropLast())
            seg[AttributeScopes.SwiftUIAttributes.ItalicAttribute.self] = true
            out += seg
            rest = rest[range.upperBound...]
        }
        out += AttributedString(String(rest))
        return out
    }
}
