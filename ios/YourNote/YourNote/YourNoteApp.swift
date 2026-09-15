import SwiftUI
import SwiftData

@main
struct YourNoteApp: App {
    let container: ModelContainer

    init() {
        do {
            container = try ModelContainer(for: Note.self)
        } catch {
            fatalError("Failed to create model container: \(error)")
        }
    }

    var body: some Scene {
        WindowGroup {
            NoteListView()
        }
        .modelContainer(container)
    }
}
