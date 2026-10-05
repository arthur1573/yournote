# 30-Day Improvement Plan for yournote

## Goal

Improve the project in four focused areas over 30 days:
1. Fix the Android keyboard / editor visibility bug
2. Add local semantic search and better retrieval
3. Add useful offline AI features (title generation, summary, task extraction)
4. Improve CI, contributor workflow, and release quality

These priorities are grounded in the repo’s current state: the project already has a strong local-first foundation, and the biggest remaining wins are usability, trust, and semantic intelligence.

---

## Sprint 1 (Days 1–7): IME / editor stability

### Objective
Fix the active Android 15 keyboard bug described in Issue #2 and verify it on real devices.

### Why it matters
This is the most important day-to-day usability issue. A note app is unusable if the user types and cannot see the cursor or text behind the keyboard.

### Tasks
- Reproduce on Android 15 device (iQOO Z9 or similar)
- Capture logs via existing DebugLog system
- Validate that WindowInsets.ime / imePadding is applied correctly
- Implement precise cursor-line scroll logic for long notes
- Add scroll safety around long text blocks to avoid layout loops
- Add regression checks for keyboard open/close behavior

### Files likely involved
- src/main/java/com/yournote/app/MainActivity.kt
- Note entry editor composable used by MainActivity (search for NoteEntryScreen)
- DebugLog and SettingsManager for logging and toggles

### Acceptance criteria
- Typing in a long note does not hide the cursor behind the keyboard
- Behavior works on Android 15 and at least one older Android version
- Manual reproduction is documented with steps and results

---

## Sprint 2 (Days 8–15): Local semantic search

### Objective
Add local semantic retrieval so notes can be found by meaning, not only keywords.

### Why it matters
The app already has backlinks, tags, and search, but true knowledge work needs better local discovery.

### Tasks
- Add a local embeddings table in Room
- Build/update note vectors on save or background worker
- Implement cosine-similarity lookup for related notes
- Add UI for “related notes” with confidence and short context
- Add tests for retrieval quality on a small corpus

### Files likely involved
- src/main/java/com/yournote/app/AppDatabase.kt
- src/main/java/com/yournote/app/NotesViewModel.kt
- src/main/java/com/yournote/app/LocalAnswerEngine.kt or related AI helpers
- UI files around the editor and note list

### Acceptance criteria
- Search returns relevant results even when terms differ
- Related note results are sorted by relevance
- Local-only architecture remains intact

---

## Sprint 3 (Days 16–23): Offline AI workflows

### Objective
Deliver high-value AI actions that genuinely help note-taking, without requiring cloud services.

### Why it matters
The repo already has local AI infrastructure; the next step is a better workflow layer.

### Features to add
- Generate title from note content
- Summarize entire note or selection
- Extract tasks from note content
- Accept/reject preview flow instead of direct write-through

### Tasks
- Expose new prompts in LocalLlm / LocalAnswerEngine
- Wire actions into editor menu
- Add model fallback behavior and error messaging
- Add unit tests for prompt wrappers and parsing

### Files likely involved
- src/main/java/com/yournote/app/LocalLlm.kt
- src/main/java/com/yournote/app/LocalAnswerEngine.kt
- editor UI files
- NotesViewModel if actions are triggered from there

### Acceptance criteria
- AI title generation works on a standard note
- Summary generation returns a short coherent summary
- Extracted tasks can be appended to the note safely
- User can reject or revise output

---

## Sprint 4 (Days 24–30): CI, docs, release polish

### Objective
Make the project reliable, documented, and easier for contributors to build/test.

### Tasks
- Add unit test job to CI
- Add debug build smoke job
- Add optional instrumentation job for Android device tests
- Improve README for local build/test instructions
- Add CONTRIBUTING.md
- Add issue and PR templates
- Document the editor bug fix and local AI workflow

### Files likely involved
- .github/workflows/*.yml
- README.md
- docker/README.md
- new CONTRIBUTING.md
- .github/ISSUE_TEMPLATE.md and .github/PULL_REQUEST_TEMPLATE.md

### Acceptance criteria
- CI runs and passes for PRs
- New contributors can build and test locally
- Documentation clearly explains the app workflow and local AI usage

---

## Weekly execution plan

### Week 1: Stability and keyboard bug
- Day 1: Reproduce on device and document bug
- Day 2–3: Implement safe IME scroll logic
- Day 4: Add logging for scroll and cursor debug
- Day 5: Run manual QA
- Day 6: Fix regressions
- Day 7: Merge or stage PR

### Week 2: Semantic search
- Day 8: Design DB + embeddings schema
- Day 9–10: Build embedding pipeline
- Day 11–12: Add search ranking and UI
- Day 13: Test quality on a small corpus
- Day 14–15: Refine and merge

### Week 3: AI workflow
- Day 16: Define prompts and wrappers
- Day 17–18: Implement title generation and summary
- Day 19–20: Implement task extraction
- Day 21: Add preview/accept flow
- Day 22–23: QA and merge

### Week 4: CI and release polish
- Day 24: Add unit test workflow
- Day 25: Build/SDK smoke checks
- Day 26: Write contributor docs
- Day 27: Add PR template and issue templates
- Day 28–29: Release candidate sanity testing
- Day 30: Final release notes and documentation pass

---

## Risk register

### Risk 1: Android OEM behavior differs across devices
Mitigation:
- Keep debug logs on by default
- Use device QA matrix with Android 12/13/15
- Log keyboard insets and cursor Y coordinates

### Risk 2: Local AI is slow or memory-heavy
Mitigation:
- Prefer small models and model fallbacks
- Keep prompts short and incremental
- Offer clear “downloading model” UX

### Risk 3: Search quality is inconsistent
Mitigation:
- Start with a lightweight local embedding or TF-IDF fallback
- Use small test corpus with defined expected order

### Risk 4: CI is flaky or too slow
Mitigation:
- Keep PR jobs focused: build + unit tests first
- Make emulator jobs optional or scheduled

---

## Deliverables by the end of 30 days

- Android keyboard bug fixed and verified
- Local semantic search prototype working
- Offline AI title/summarize/task extraction available in the editor
- CI and contributor docs in place
- Release test checklist documented

---

## Recommended PR sequence

1. [editor] fix long-note keyboard visibility and cursor scroll bug
2. [search] add local semantic related-notes retrieval
3. [ai] add title generation and summarization actions
4. [ai] add task extraction workflow
5. [infra] improve CI and contributor workflow

This order keeps risk low and ensures the core writing experience is stable before improving intelligence features.

---

## Immediate next step

Start with the IME fix, because it is the most user-visible and highest-risk bug in the current repo. Once it is stable, move into semantic search and then AI workflows.

If you want, I can turn this plan into:
- a GitHub issue list,
- a Kanban board checklist,
- or a specific implementation ticket for the editor fix.

---

## Local zip command

If you want to create a zip file locally from this plan:

```bash
zip -r 30-day-improvement-plan.zip 30-day-improvement-plan.md
```

This creates a ZIP archive containing the plan document.






























































































































