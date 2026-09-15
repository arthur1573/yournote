import SwiftUI
import SwiftData

/// Main note list: search, pinned-first ordering, swipe-to-trash, empty state,
/// and a + button to create.
struct NoteListView: View {
    @Environment(\.modelContext) private var context
    @Query(filter: #Predicate<Note> { $0.deletedAt == nil }, sort: \.timestamp, order: .reverse)
    private var allNotes: [Note]

    /// Pinned notes first, then by timestamp (newest first).
    private var notes: [Note] {
        allNotes.sorted { a, b in
            if a.pinned != b.pinned { return a.pinned }
            return a.timestamp > b.timestamp
        }
    }

    @State private var searchText = ""
    @State private var showingSettings = false
    @State private var showingTrash = false
    @State private var path = NavigationPath()

    var body: some View {
        NavigationStack(path: $path) {
            Group {
                if filteredNotes.isEmpty {
                    VStack(spacing: 12) {
                        if searchText.isEmpty {
                            Image(systemName: "square.and.pencil")
                                .font(.system(size: 44))
                                .foregroundStyle(.secondary)
                            Text(Strings.s.noNotesTitle)
                                .font(.title3.weight(.semibold))
                            Text(Strings.s.noNotesHint)
                                .foregroundStyle(.secondary)
                        } else {
                            Text(Strings.s.searchPlaceholder)
                                .foregroundStyle(.secondary)
                        }
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else {
                    List {
                        ForEach(filteredNotes) { note in
                            NavigationLink(value: note) {
                                NoteRow(note: note)
                            }
                            .swipeActions(edge: .trailing) {
                                Button(role: .destructive) {
                                    moveToTrash(note)
                                } label: {
                                    Label(Strings.s.moveToTrash, systemImage: "trash")
                                }
                            }
                            .swipeActions(edge: .leading) {
                                Button {
                                    togglePin(note)
                                } label: {
                                    Label(note.pinned ? Strings.s.unpin : Strings.s.pinned,
                                          systemImage: note.pinned ? "pin.slash" : "pin")
                                }
                                .tint(.orange)
                            }
                        }
                    }
                    .listStyle(.plain)
                }
            }
            .navigationTitle(Strings.s.appName)
            .searchable(text: $searchText, prompt: Strings.s.searchPlaceholder)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    HStack(spacing: 16) {
                        Button { showingTrash = true } label: {
                            Image(systemName: "trash")
                        }
                        Button { showingSettings = true } label: {
                            Image(systemName: "gearshape")
                        }
                    }
                }
            }
            .navigationDestination(for: Note.self) { note in
                NoteEditorView(note: note)
            }
            .navigationDestination(isPresented: $showingSettings) {
                SettingsView()
            }
            .sheet(isPresented: $showingTrash) {
                TrashView()
            }
            .safeAreaInset(edge: .bottom) {
                if searchText.isEmpty {
                    HStack {
                        Spacer()
                        Button {
                            let note = Note()
                            context.insert(note)
                            path.append(note)
                        } label: {
                            Image(systemName: "plus")
                                .font(.system(size: 20, weight: .semibold))
                                .foregroundStyle(.white)
                                .frame(width: 56, height: 56)
                                .background(Circle().fill(Color.accentColor))
                                .shadow(radius: 4, y: 2)
                        }
                        .padding(.trailing, 20)
                        .padding(.bottom, 8)
                    }
                }
            }
        }
        .tint(.accentColor)
    }

    private var filteredNotes: [Note] {
        guard !searchText.isEmpty else { return notes }
        return notes.filter { note in
            note.title.localizedCaseInsensitiveContains(searchText)
                || note.content.localizedCaseInsensitiveContains(searchText)
        }
    }

    private func moveToTrash(_ note: Note) {
        note.deletedAt = Date()
        try? context.save()
    }

    private func togglePin(_ note: Note) {
        note.pinned.toggle()
        try? context.save()
    }
}

struct NoteRow: View {
    let note: Note

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 6) {
                if note.pinned {
                    Image(systemName: "pin.fill")
                        .font(.caption2)
                        .foregroundStyle(.orange)
                }
                Text(note.title.isEmpty ? Strings.s.titlePlaceholder : note.title)
                    .font(.headline)
                    .lineLimit(1)
                    .foregroundStyle(note.title.isEmpty ? .secondary : .primary)
            }
            if !note.content.isEmpty {
                Text(plainSnippet(note.content))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .lineLimit(2)
            }
            Text(note.timestamp.formatted(date: .abbreviated, time: .shortened))
                .font(.caption2)
                .foregroundStyle(.tertiary)
        }
        .padding(.vertical, 2)
    }

    /// Removes image markers so snippets read as plain text.
    private func plainSnippet(_ content: String) -> String {
        content.replacingOccurrences(of: #"\[img:[^\]]+\]"#, with: "[图片]", options: .regularExpression)
    }
}
