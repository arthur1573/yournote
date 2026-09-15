import SwiftUI
import SwiftData
import UniformTypeIdentifiers

/// Lightweight persisted user settings (mirrors the Android settings screen):
/// dark mode, font size, debug log location + export.
enum UserSettings {
    static var darkMode: Bool { UserDefaults.standard.bool(forKey: "darkMode") }
    static var fontScale: Double {
        let v = UserDefaults.standard.double(forKey: "fontScale")
        return v == 0 ? 1.0 : v
    }
}

struct SettingsView: View {
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @Query(filter: #Predicate<Note> { $0.deletedAt == nil }) private var notes: [Note]
    @AppStorage("darkMode") private var darkMode = false
    @AppStorage("fontScale") private var fontScale: Double = 1.0
    @State private var showImporter = false
    @State private var toast: String?

    var body: some View {
        NavigationStack {
            Form {
                Section(Strings.s.backup) {
                    Button {
                        exportBackup()
                    } label: {
                        Label(Strings.s.backup, systemImage: "square.and.arrow.up")
                    }
                    Button {
                        showImporter = true
                    } label: {
                        Label(Strings.s.restoreBackup, systemImage: "square.and.arrow.down")
                    }
                }

                Section(Strings.s.language) {
                    // Follows the system language automatically (like Android's
                    // "system" option); no in-app override in this build.
                    Label(Strings.s.language, systemImage: "globe")
                        .foregroundStyle(.secondary)
                }

                Section {
                    Toggle(Strings.s.darkMode, isOn: $darkMode)
                        .tint(.accentColor)
                }

                Section(Strings.s.fontSize) {
                    Stepper(value: $fontScale, in: 0.8...1.6, step: 0.1) {
                        Text("\(Int(fontScale * 100))%")
                    }
                }

                Section(Strings.s.debugMode) {
                    LabeledContent(Strings.s.logSavedTo) {
                        Text(DebugLog.logURL.path)
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                            .lineLimit(2)
                            .multilineTextAlignment(.trailing)
                    }
                    ShareLink(item: DebugLog.logURL) {
                        Label("Export Log", systemImage: "square.and.arrow.up")
                    }
                }
            }
            .navigationTitle(Strings.s.settings)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(Strings.s.done) { dismiss() }
                }
            }
            .fileImporter(
                isPresented: $showImporter,
                allowedContentTypes: [.json],
                allowsMultipleSelection: false
            ) { result in
                if case .success(let urls) = result, let url = urls.first {
                    importBackup(url)
                }
            }
            .overlay(alignment: .bottom) {
                if let toast {
                    Text(toast)
                        .font(.footnote)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 8)
                        .background(.ultraThinMaterial, in: Capsule())
                        .padding(.bottom, 12)
                        .onAppear {
                            DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) {
                                withAnimation { self.toast = nil }
                            }
                        }
                }
            }
        }
        .preferredColorScheme(darkMode ? .dark : nil)
    }

    private func exportBackup() {
        guard let data = try? BackupService.exportData(notes: notes) else {
            showToast(Strings.s.backupFailed)
            return
        }
        let url = FileManager.default.temporaryDirectory
            .appendingPathComponent("yournote-backup.json")
        do {
            try data.write(to: url)
            let activity = UIActivityViewController(activityItems: [url], applicationActivities: nil)
            if let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
               let root = scene.windows.first?.rootViewController {
                root.present(activity, animated: true)
            }
        } catch {
            showToast(Strings.s.backupFailed)
        }
    }

    private func importBackup(_ url: URL) {
        let accessing = url.startAccessingSecurityScopedResource()
        defer { if accessing { url.stopAccessingSecurityScopedResource() } }
        guard let data = try? Data(contentsOf: url),
              let imported = try? BackupService.importNotes(data) else {
            showToast(Strings.s.backupFailed)
            return
        }
        for note in imported {
            context.insert(note)
        }
        try? context.save()
        showToast(Strings.s.backupImported)
    }

    private func showToast(_ msg: String) {
        withAnimation { toast = msg }
    }
}
