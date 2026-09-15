import SwiftUI
import SwiftData
import UniformTypeIdentifiers

/// Trash: soft-deleted notes, restore or delete forever / empty the trash.
struct TrashView: View {
    @Environment(\.modelContext) private var context
    @Environment(\.dismiss) private var dismiss
    @Query(filter: #Predicate<Note> { $0.deletedAt != nil }, sort: [SortDescriptor(\.deletedAt, order: .reverse)])
    private var trashed: [Note]

    var body: some View {
        NavigationStack {
            Group {
                if trashed.isEmpty {
                    Text(Strings.s.noNotesTitle)
                        .foregroundStyle(.secondary)
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else {
                    List {
                        ForEach(trashed) { note in
                            VStack(alignment: .leading, spacing: 4) {
                                Text(note.title.isEmpty ? Strings.s.titlePlaceholder : note.title)
                                    .font(.headline)
                                    .lineLimit(1)
                                Text(note.timestamp.formatted(date: .abbreviated, time: .shortened))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            .swipeActions(edge: .leading) {
                                Button {
                                    restore(note)
                                } label: {
                                    Label(Strings.s.restore, systemImage: "arrow.uturn.backward")
                                }
                                .tint(.green)
                            }
                            .swipeActions(edge: .trailing) {
                                Button(role: .destructive) {
                                    deleteForever(note)
                                } label: {
                                    Label(Strings.s.delete, systemImage: "trash")
                                }
                            }
                        }
                    }
                    .listStyle(.plain)
                }
            }
            .navigationTitle(Strings.s.trash)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button(Strings.s.cancel) { dismiss() }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    if !trashed.isEmpty {
                        Button(Strings.s.emptyTrash, role: .destructive) {
                            for n in trashed { context.delete(n) }
                            try? context.save()
                        }
                    }
                }
            }
        }
    }

    private func restore(_ note: Note) {
        note.deletedAt = nil
        try? context.save()
    }

    private func deleteForever(_ note: Note) {
        context.delete(note)
        try? context.save()
    }
}
