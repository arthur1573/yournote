import SwiftUI
import SwiftData

/// Read-only preview: renders markdown markers, inline images and tappable
/// [[backlinks]]. Backlinks navigate to the note with the matching title.
struct PreviewView: View {
    @Environment(\.modelContext) private var context
    let content: String
    let title: String

    @Query private var notes: [Note]
    @State private var target: Note?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                if !title.isEmpty {
                    Text(title)
                        .font(.title2.weight(.bold))
                }
                renderBody
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
        }
        .navigationDestination(item: $target) { note in
            NoteEditorView(note: note)
        }
    }

    @ViewBuilder
    private var renderBody: some View {
        let fontSize = 16 * UserSettings.fontScale
        let attributed = MarkdownRenderer.render(content, baseFontSize: fontSize)
        Text(attributed)
            .font(.system(size: fontSize))
            .environment(\.openURL, OpenURLAction { url in
                if url.scheme == "yournote", url.host == "backlink" {
                    let name = url.pathComponents.dropFirst().joined(separator: "/")
                        .removingPercentEncoding ?? ""
                    openBacklink(name)
                    return .handled
                }
                return .systemAction
            })

        ForEach(Array(imageNames.enumerated()), id: \.offset) { _, name in
            if let uiImage = UIImage(contentsOfFile: ImageStore.imageURL(name).path) {
                Image(uiImage: uiImage)
                    .resizable()
                    .scaledToFit()
                    .frame(maxWidth: .infinity)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
            }
        }
    }

    private var imageNames: [String] {
        ImageStore.imageNames(from: content)
    }

    private func openBacklink(_ name: String) {
        DebugLog.log("backlink", "tap \(name)")
        if let match = notes.first(where: {
            $0.deletedAt == nil && $0.title == name
        }) {
            target = match
        } else {
            // Report via haptic + nothing else: no fake note creation.
            UINotificationFeedbackGenerator().notificationOccurred(.warning)
        }
    }
}
