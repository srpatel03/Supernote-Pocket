# Supernote Pocket Task Ledger

## Active Backlog
- [ ] Future: Persist last opened SAF URI across process restarts with `takePersistableUriPermission`
- [ ] Future: Add page thumbnail scrubber / jump-to-page dialog for large notebooks
- [ ] Future: Render Markdown output with rich formatted headings, checkboxes, and tables in the bottom sheet
- [ ] Future: Add Share/Export full notebook to multi-page PDF via `PdfConverter`

## Completed Archive
- [x] Initialize `.Agent/` history & handoff system (`.Agent/rules/history-protocol.md`, `CHANGELOG.md`, `TASK_LEDGER.md`, `DECISIONS.md`, `HANDOFF.md`) — 2026-12-25 (`CHG-001`)
- [x] Install Python 3.13 build toolchain (`uv python install 3.13`) and generate Gradle 8.13 wrapper — 2026-12-25 (`CHG-002`)
- [x] Configure Gradle project files (`settings.gradle.kts`, root `build.gradle.kts`, `app/build.gradle.kts`, `gradle.properties`, `local.properties`, `.gitignore`) — 2026-12-25 (`CHG-002`)
- [x] Add AndroidManifest.xml, app resources, launcher icons, and ProGuard rules — 2026-12-25 (`CHG-002`)
- [x] Implement Python `.note` rendering bridge (`app/src/main/python/note_bridge.py`) — 2026-12-25 (`CHG-002`)
- [x] Implement data & security layer (`ApiKeyStore.kt`, `SupernoteRepository.kt`, `GeminiNoteClient.kt`) — 2026-12-25 (`CHG-002`)
- [x] Implement Jetpack Compose theme, ViewModel, `NoteViewerScreen.kt`, and `MainActivity.kt` — 2026-12-25 (`CHG-003`)
- [x] Run `.\gradlew.bat assembleDebug` and verify APK bundles Python 3.13, `supernotelib`, and `note_bridge.py` — 2026-12-25 (`CHG-003`)
- [x] Add Options menu with Light/Dark/System theme switching and default Google Drive folder anchor (`EXTRA_INITIAL_URI`) — 2026-12-25 (`CHG-004`)
- [x] Generate luxury obsidian-emerald & warm-ivory adaptive launcher icon (`mipmap-mdpi`..`xxxhdpi` + monochrome themed icon) — 2026-12-25 (`CHG-004`)
- [x] Switch deprecated `Icons.Filled.MenuBook` / `TextSnippet` to `Icons.AutoMirrored.Filled.*` — 2026-12-25 (`CHG-004`)
- [x] Implement Back-gesture Smart Navigation Drawer (pinned Google Drive folders, grouped recent notes, live local `OpenDocumentTree` folder browsing) — 2026-12-25 (`CHG-005`)
- [x] Add Current Page vs. Whole Note scope option (with chunked batching, progress status, and cancel button) for To Markdown and Summarize — 2026-12-25 (`CHG-006`)
- [x] Add Gemini Model selector in Options defaulting to `gemini-helium` with live API refresh, custom model ID input, and thinking-part filtering — 2026-12-25 (`CHG-007`)
- [x] Add bounded in-memory LRU page cache (48 MB) with background next-page prefetch and `bridgeMutex` serialization for instant back/forward navigation — 2026-12-25 (`CHG-008`)
- [x] Create `REQUIREMENTS.md` and harden `.gitignore` for GitHub publication — 2026-12-25 (`CHG-009`)
- [x] Add developer attribution (Sunny), MIT copyright section in `REQUIREMENTS.md`, and root `LICENSE` file — 2026-12-25 (`CHG-010`)
