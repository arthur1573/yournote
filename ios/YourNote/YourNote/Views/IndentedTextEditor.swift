import SwiftUI
import UIKit

/// UITextView-backed editor that renders per-paragraph indentation at the
/// display layer (mirrors Android's render-level TextIndent): the stored
/// text keeps its original line breaks and auto-wraps; soft-wrapped
/// continuation lines stay aligned with their paragraph via
/// NSParagraphStyle (firstLineHeadIndent + headIndent).
///
/// [indents] is a ';'-separated list of leading-space counts per paragraph
/// (blank-line separated), same format as the Android build.
/// [indentRefreshToken] increments whenever only the indentation changes,
/// so the view can re-style the same text without touching the caret.
struct IndentedTextEditor: UIViewRepresentable {
    @Binding var text: String
    var indents: String
    var indentRefreshToken: Int
    var fontSize: CGFloat
    var onSelection: (NSRange) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIView(context: Context) -> UITextView {
        let tv = UITextView()
        tv.delegate = context.coordinator
        tv.backgroundColor = .clear
        tv.font = .systemFont(ofSize: fontSize)
        tv.textContainerInset = UIEdgeInsets(top: 8, left: 4, bottom: 8, right: 4)
        tv.autocorrectionType = .default
        return tv
    }

    func updateUIView(_ uiView: UITextView, context: Context) {
        let expected = styledText(text, indents, fontSize)
        let shouldRestyle = uiView.text != text
            || context.coordinator.lastToken != indentRefreshToken
            || context.coordinator.lastFontSize != fontSize
        if shouldRestyle {
            uiView.attributedText = expected
            context.coordinator.lastToken = indentRefreshToken
            context.coordinator.lastFontSize = fontSize
            // Re-applying attributedText resets the selection; put it back.
            let sel = context.coordinator.lastSelection
            if sel.location + sel.length <= (uiView.text as NSString).length {
                uiView.selectedRange = sel
            }
        }
    }

    /// Same characters as [plain], plus per-paragraph NSParagraphStyle so
    /// the first line and every wrapped continuation line are indented.
    private func styledText(_ plain: String, _ indents: String, _ fontSize: CGFloat) -> NSAttributedString {
        let attr = NSMutableAttributedString(string: plain)
        let levels = indents.split(separator: ";").compactMap { Int($0.trimmingCharacters(in: .whitespaces)) }
        guard !levels.isEmpty else { return attr }
        let ranges = paragraphRanges(plain)
        for (i, r) in ranges.enumerated() {
            let n = levels.count > i ? max(0, levels[i]) : 0
            guard n > 0, r.location + r.length <= (plain as NSString).length else { continue }
            let style = NSMutableParagraphStyle()
            style.firstLineHeadIndent = CGFloat(n) * fontSize // 4 = 4 characters wide
            style.headIndent = CGFloat(n) * fontSize          // wrapped lines align
            attr.addAttribute(.paragraphStyle, value: style, range: r)
        }
        return attr
    }

    class Coordinator: NSObject, UITextViewDelegate {
        var parent: IndentedTextEditor
        var lastToken: Int = -1
        var lastFontSize: CGFloat = 0
        var lastSelection = NSRange(location: 0, length: 0)
        init(_ p: IndentedTextEditor) { parent = p }

        func textViewDidChange(_ tv: UITextView) {
            parent.text = tv.text
        }
        func textViewDidChangeSelection(_ tv: UITextView) {
            lastSelection = tv.selectedRange
            parent.onSelection(tv.selectedRange)
        }
        func textView(_ tv: UITextView, shouldChangeTextIn range: NSRange, replacementText text: String) -> Bool {
            // Tab key inserts 4 spaces (Python style), like Android.
            if text == "\t" {
                let insert = String(repeating: " ", count: 4)
                parent.text = (tv.text as NSString).replacingCharacters(in: range, with: insert)
                let pos = range.location + insert.count
                tv.selectedRange = NSRange(location: pos, length: 0)
                return false
            }
            return true
        }
    }
}

/// Paragraph ranges: blank-line separated runs of non-blank lines
/// (same rule as Android's paragraphRanges). UTF-16 offsets for NSRange.
func paragraphRanges(_ text: String) -> [NSRange] {
    let ns = text as NSString
    guard ns.length > 0 else { return [] }
    let lines = text.components(separatedBy: "\n")
    var ranges: [NSRange] = []
    var offset = 0
    var paraStart: Int? = nil
    for line in lines {
        let isBlank = line.trimmingCharacters(in: .whitespaces).isEmpty
        if isBlank {
            if let s = paraStart {
                ranges.append(NSRange(location: s, length: offset - s))
                paraStart = nil
            }
        } else if paraStart == nil {
            paraStart = offset
        }
        offset += (line as NSString).length + 1
    }
    if let s = paraStart {
        ranges.append(NSRange(location: s, length: ns.length - s))
    }
    return ranges
}

/// The paragraph (blank-line separated block) that contains [offset],
/// or nil when the caret sits on a blank line.
func paragraphRange(containing offset: Int, in text: String) -> NSRange? {
    paragraphRanges(text).first { $0.location <= offset && offset <= $0.location + $0.length }
}
