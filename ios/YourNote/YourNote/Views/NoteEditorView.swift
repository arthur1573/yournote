import SwiftUI
import SwiftData
import PhotosUI

/// Editor: title + plain-text body (markers are stored literally, identical
/// to Android), auto-save, image insertion, preview mode that renders
/// markdown/backlinks/images, and Markdown export.
struct NoteEditorView: View {
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    let note: Note

    @State private var title = ""
    @State private var content = ""
    @State private var showingPreview = false
    @State private var showingConfirmDelete = false
    @State private var pickerItem: PhotosPickerItem?
    @State private var pickerActive = false
    @State private var toast: String?
    @State private var saveTask: Task<Void, Never>?

    var body: some View {
        VStack(spacing: 0) {
            if showingPreview {
                PreviewView(content: content, title: title)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                TextField(Strings.s.titlePlaceholder, text: $title)
                    .font(.title2.weight(.bold))
                    .padding(.horizontal)
                    .padding(.top, 12)
                    .padding(.bottom, 8)

                Divider()

                TextEditor(text: $content)
                    .font(.system(size: 16 * UserSettings.fontScale))
                    .padding(.horizontal, 4)
                    .scrollContentBackground(.hidden)
            }
        }
        .background(Color(uiColor: .systemBackground))
        .navigationTitle("")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarLeading) {
                Button {
                    showingPreview.toggle()
                } label: {
                    Label(showingPreview ? Strings.s.edit : Strings.s.preview,
                          systemImage: showingPreview ? "pencil" : "eye")
                }
            }
            ToolbarItem(placement: .topBarTrailing) {
                Menu {
                    Button {
                        togglePin()
                    } label: {
                        Label(note.pinned ? Strings.s.unpin : Strings.s.pinned,
                              systemImage: note.pinned ? "pin.slash" : "pin")
                    }
                    Button {
                        exportMarkdown()
                    } label: {
                        Label(Strings.s.exportMarkdown, systemImage: "square.and.arrow.up")
                    }
                    Button(role: .destructive) {
                        showingConfirmDelete = true
                    } label: {
                        Label(Strings.s.moveToTrash, systemImage: "trash")
                    }
                } label: {
                    Image(systemName: "ellipsis.circle")
                }
            }
        }
        .confirmationDialog(Strings.s.moveToTrash, isPresented: $showingConfirmDelete, titleVisibility: .visible) {
            Button(Strings.s.moveToTrash, role: .destructive) {
                note.deletedAt = Date()
                try? context.save()
                dismiss()
            }
        }
        .photosPicker(isPresented: $pickerActive, selection: $pickerItem, matching: .images)
        .onChange(of: pickerItem) { _, item in
            guard let item else { return }
            Task {
                if let data = try? await item.loadTransferable(type: Data.self),
                   let url = writeTemp(data) {
                    if let name = ImageStore.saveImage(url) {
                        if !content.isEmpty && !content.hasSuffix("\n") {
                            content += "\n\n"
                        }
                        content += "[img:\(name)]"
                    }
                    try? FileManager.default.removeItem(at: url)
                }
            }
            pickerItem = nil
        }
        .onChange(of: title) { _, _ in scheduleSave() }
        .onChange(of: content) { _, _ in scheduleSave() }
        .onAppear {
            title = note.title
            content = note.content
        }
        .overlay(alignment: .bottom) {
            if let toast {
                Text(toast)
                    .font(.footnote)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                    .background(.ultraThinMaterial, in: Capsule())
                    .padding(.bottom, 12)
                    .transition(.opacity)
                    .onAppear {
                        DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) {
                            withAnimation { self.toast = nil }
                        }
                    }
            }
        }
        .safeAreaInset(edge: .bottom) {
            if !showingPreview {
                toolbarBar
            }
        }
    }

    // Photo insertion lives on a toolbar button; PhotosPicker needs an active
    // presentation trigger.
    private var toolbarBar: some View {
        HStack(spacing: 24) {
            Button {
                pickerActive = true
            } label: {
                Label(Strings.s.insertImage, systemImage: "photo")
                    .font(.subheadline)
            }
            Spacer()
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(.bar)
    }

    private func writeTemp(_ data: Data) -> URL? {
        let url = FileManager.default.temporaryDirectory
            .appendingPathComponent("picker-\(UUID().uuidString).jpg")
        do {
            try data.write(to: url)
            return url
        } catch {
            return nil
        }
    }

    private func scheduleSave() {
        saveTask?.cancel()
        saveTask = Task {
            try? await Task.sleep(nanoseconds: 600_000_000)
            guard !Task.isCancelled else { return }
            note.title = title
            note.content = content
            note.updatedAt = Date()
            try? context.save()
            DebugLog.log("save", "auto-saved title=\(title) len=\(content.count)")
        }
    }

    private func togglePin() {
        note.pinned.toggle()
        try? context.save()
    }

    private func exportMarkdown() {
        var md = ""
        if !title.isEmpty { md += "# \(title)\n\n" }
        md += content
        if !md.hasSuffix("\n") { md += "\n" }
        let name = "yournote_\(title.isEmpty ? "note" : safeName(title)).md"
        let url = FileManager.default.temporaryDirectory.appendingPathComponent(name)
        do {
            try md.data(using: .utf8)?.write(to: url)
            let activity = UIActivityViewController(activityItems: [url], applicationActivities: nil)
            if let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
               let root = scene.windows.first?.rootViewController {
                root.present(activity, animated: true)
            }
        } catch {
            showToast(Strings.s.backupFailed)
        }
    }

    private func safeName(_ s: String) -> String {
        s.replacingOccurrences(of: #"[\/:*?"<>|]"#, with: "_", options: .regularExpression)
    }

    private func showToast(_ msg: String) {
        withAnimation { toast = msg }
    }
}
