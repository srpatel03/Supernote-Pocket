# Supernote Pocket Changelog

> **Append-only rule:** Never delete, truncate, collapse, or overwrite completed entries. Append every completed task or code change to the bottom of this file with the next sequential ID (`CHG-001`, `CHG-002`, `CHG-003`, ...), timestamp, summary, and modified file paths.

---

### CHG-001 — 2026-12-25T12:42:00-05:00
- **Summary:** Initialized workspace and created the mandatory `.Agent/` history, decision, task ledger, and handoff system prior to adding any Android or Python source files.
- **Files Created/Modified:**
  - `.Agent/rules/history-protocol.md`
  - `.Agent/CHANGELOG.md`
  - `.Agent/TASK_LEDGER.md`
  - `.Agent/DECISIONS.md`
  - `.Agent/HANDOFF.md`

### CHG-002 — 2026-12-25T12:45:00-05:00
- **Summary:** Installed Python 3.13.13 via `uv`, generated Gradle 8.13 wrapper, configured Chaquopy 17.2.0 with `supernotelib` and pinned transitive wheels (`pillow<12`, `numpy<2`, `lxml<6`, `reportlab<5`, `svglib<1.6`), created AndroidManifest/resources/launcher icons, implemented `note_bridge.py`, and implemented the data/security/AI layer (`ApiKeyStore.kt`, `SupernoteRepository.kt`, `GeminiNoteClient.kt`).
- **Files Created/Modified:**
  - `settings.gradle.kts`
  - `build.gradle.kts`
  - `app/build.gradle.kts`
  - `app/proguard-rules.pro`
  - `gradle.properties`
  - `local.properties` (gitignored)
  - `.gitignore`
  - `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`
  - `app/src/main/AndroidManifest.xml`
  - `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`
  - `app/src/main/res/drawable/ic_launcher_background.xml`, `app/src/main/res/drawable/ic_launcher_foreground.xml`
  - `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
  - `app/src/main/python/note_bridge.py`
  - `app/src/main/java/com/sunny/supernotepocket/data/ApiKeyStore.kt`
  - `app/src/main/java/com/sunny/supernotepocket/data/SupernoteRepository.kt`
  - `app/src/main/java/com/sunny/supernotepocket/data/GeminiNoteClient.kt`

### CHG-003 — 2026-12-25T12:52:00-05:00
- **Summary:** Implemented Jetpack Compose Material 3 UI (`Theme.kt`, `NoteViewerViewModel.kt`, `NoteViewerScreen.kt`) and `MainActivity.kt` (edge-to-edge + Chaquopy startup). Updated `app/build.gradle.kts` to migrate `kotlinOptions` to `compilerOptions` and configure Chaquopy `pip` with `options("--no-deps")` and the full verified wheel closure (excluding unused desktop-only sdist `fusepy`). Verified `.\gradlew.bat assembleDebug` succeeds (`BUILD SUCCESSFUL in 2m 26s`) and inspected `app/build/outputs/apk/debug/app-debug.apk` (96.30 MB, `arm64-v8a` only, contains `libpython3.13.so`, `note_bridge.pyc`, `supernotelib==0.7.3`, `PIL`, `numpy`, `lxml`, `reportlab`, and `svglib`).
- **Files Created/Modified:**
  - `app/src/main/java/com/sunny/supernotepocket/ui/theme/Theme.kt`
  - `app/src/main/java/com/sunny/supernotepocket/ui/NoteViewerViewModel.kt`
  - `app/src/main/java/com/sunny/supernotepocket/ui/NoteViewerScreen.kt`
  - `app/src/main/java/com/sunny/supernotepocket/MainActivity.kt`
  - `app/build.gradle.kts`
  - `.Agent/DECISIONS.md`
  - `.Agent/TASK_LEDGER.md`
  - `.Agent/HANDOFF.md`

### CHG-004 — 2026-12-25T13:02:00-05:00
- **Summary:** Added an Options bottom sheet with Light/Dark/System theme switching (`AppPreferencesStore.kt`, dark color scheme in `Theme.kt`, dynamic edge-to-edge `SystemBarStyle` in `MainActivity.kt`) and default Google Drive folder anchoring via `DocumentsContract.EXTRA_INITIAL_URI` (`OpenDocumentWithInitialUri` contract). Replaced deprecated `Icons.Filled.MenuBook`/`TextSnippet` with `AutoMirrored` variants. Replaced the placeholder vector launcher icon with a generated luxury obsidian-emerald & warm-ivory folio/stylus adaptive icon (`mipmap-mdpi` through `mipmap-xxxhdpi` foreground PNGs scaled to 0.62 within the 66/108 safe zone, matched `#1C2623` background, and monochrome Material You themed vector). Verified `.\gradlew.bat assembleDebug` succeeds (`BUILD SUCCESSFUL in 27s`, zero Kotlin warnings) and confirmed all icon and Chaquopy assets inside `app-debug.apk` (96.70 MB).
- **Files Created/Modified/Deleted:**
  - Created: `app/src/main/java/com/sunny/supernotepocket/data/AppPreferencesStore.kt`
  - Modified: `app/src/main/java/com/sunny/supernotepocket/ui/theme/Theme.kt`
  - Modified: `app/src/main/java/com/sunny/supernotepocket/data/SupernoteRepository.kt`
  - Modified: `app/src/main/java/com/sunny/supernotepocket/ui/NoteViewerViewModel.kt`
  - Modified: `app/src/main/java/com/sunny/supernotepocket/ui/NoteViewerScreen.kt`
  - Modified: `app/src/main/java/com/sunny/supernotepocket/MainActivity.kt`
  - Created: `app/src/main/res/mipmap-mdpi/ic_launcher_foreground.png`, `mipmap-hdpi`, `mipmap-xhdpi`, `mipmap-xxhdpi`, `mipmap-xxxhdpi`
  - Created: `app/src/main/res/drawable/ic_launcher_monochrome.xml`
  - Modified: `app/src/main/res/drawable/ic_launcher_background.xml`
  - Modified: `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
  - Deleted: `app/src/main/res/drawable/ic_launcher_foreground.xml`
  - Modified: `.Agent/DECISIONS.md`, `.Agent/TASK_LEDGER.md`, `.Agent/HANDOFF.md`

### CHG-005 — 2026-12-25T13:11:00-05:00
- **Summary:** Implemented the Back-gesture Smart Navigation Drawer (`ModalNavigationDrawer` + `BackHandler` + `TopAppBar` menu button) so swiping/pressing Back while viewing a `.note` opens a navigation drawer instead of exiting the app (pressing Back again exits). Extended `AppPreferencesStore.kt` with JSON-persisted `PinnedDriveFolder`, `RecentNoteEntry` (cap 30), and local synced tree URI/label; added `listLocalTreeChildren` and `resolveTreeDisplayName` plus `SecurityException` handling in `SupernoteRepository.kt`; extended `NoteViewerViewModel.kt` with pinned folder CRUD, auto-seeding of existing default Drive folder, grouped recents, and lazy local folder tree state (preserving subfolder relative paths on refresh); created `NoteNavigationDrawer.kt` with pinned Drive folders, live nested local tree, grouped recent notes, and `FolderNameDialog`. Verified `.\gradlew.bat assembleDebug` succeeds (`BUILD SUCCESSFUL in 28s`, zero Kotlin warnings) and checked `app-debug.apk` (97.16 MB).
- **Files Created/Modified:**
  - Created: `app/src/main/java/com/sunny/supernotepocket/ui/NoteNavigationDrawer.kt`
  - Modified: `app/src/main/java/com/sunny/supernotepocket/data/AppPreferencesStore.kt`
  - Modified: `app/src/main/java/com/sunny/supernotepocket/data/SupernoteRepository.kt`
  - Modified: `app/src/main/java/com/sunny/supernotepocket/ui/NoteViewerViewModel.kt`
  - Modified: `app/src/main/java/com/sunny/supernotepocket/ui/NoteViewerScreen.kt`
  - Modified: `.Agent/DECISIONS.md`, `.Agent/TASK_LEDGER.md`, `.Agent/HANDOFF.md`

### CHG-006 — 2026-12-25T13:13:00-05:00
- **Summary:** Added Current Page vs. Whole Note scope selection for both **To Markdown** and **Summarize**. Added `SupernoteRepository.renderPagePngBytes` to avoid decoding full multi-page Bitmaps into RAM, added `AiScope` and chunked `analyzeWholeNote` (up to 12 pages / 10 MB raw PNG per batch, merging partial summaries via a final synthesis call and joining multi-batch Markdown with `## Page N` headers) with extended OkHttp timeouts (`180s` read / `120s` write) in `GeminiNoteClient.kt`, added live progress status and `cancelAiProcessing()` in `NoteViewerViewModel.kt`, and added `AiScopeDialog` (skipped automatically for 1-page notes) plus a cancellable `LoadingOverlay` in `NoteViewerScreen.kt`. Verified `.\gradlew.bat assembleDebug` succeeds (`BUILD SUCCESSFUL in 30s`, zero Kotlin warnings).
- **Files Created/Modified:**
  - `app/src/main/java/com/sunny/supernotepocket/data/SupernoteRepository.kt`
  - `app/src/main/java/com/sunny/supernotepocket/data/GeminiNoteClient.kt`
  - `app/src/main/java/com/sunny/supernotepocket/ui/NoteViewerViewModel.kt`
  - `app/src/main/java/com/sunny/supernotepocket/ui/NoteViewerScreen.kt`
  - `.Agent/CHANGELOG.md`, `.Agent/TASK_LEDGER.md`, `.Agent/HANDOFF.md`

### CHG-007 — 2026-12-25T13:18:00-05:00
- **Summary:** Added a configurable **Gemini Model** selector in Options defaulting to `gemini-helium`. Added `DEFAULT_GEMINI_MODEL`, `getGeminiModel()`, and `setGeminiModel()` to `AppPreferencesStore.kt`; added `GeminiModelOption`, `PRESET_MODELS` (`gemini-helium`, `gemini-4-neon`, `gemini-4-carbon`, `gemini-3.7-flash`, `gemini-2.5-flash`), dynamic model endpoint construction, `fetchAvailableModels()` (`/v1beta/models?pageSize=100`), and `"thought": true` part filtering in `GeminiNoteClient.kt`; wired model persistence and live refresh in `NoteViewerViewModel.kt`; added the **Gemini Model** row in `OptionsSheetBody` and `GeminiModelSelectorDialog` (with preset/live radio list, **Refresh from API**, and **Custom Model ID** input) in `NoteViewerScreen.kt`. Verified `.\gradlew.bat assembleDebug` succeeds (`BUILD SUCCESSFUL in 28s`, zero Kotlin warnings).
- **Files Created/Modified:**
  - `app/src/main/java/com/sunny/supernotepocket/data/AppPreferencesStore.kt`
  - `app/src/main/java/com/sunny/supernotepocket/data/GeminiNoteClient.kt`
  - `app/src/main/java/com/sunny/supernotepocket/ui/NoteViewerViewModel.kt`
  - `app/src/main/java/com/sunny/supernotepocket/ui/NoteViewerScreen.kt`
  - `.Agent/DECISIONS.md`, `.Agent/CHANGELOG.md`, `.Agent/TASK_LEDGER.md`, `.Agent/HANDOFF.md`

### CHG-008 — 2026-12-25T13:23:00-05:00
- **Summary:** Added a bounded in-memory `LruCache<Int, RenderedPage>` (48 MB) and background next-page prefetching for instant Prev/Next navigation with zero disk footprint. Added a coroutine `Mutex` in `SupernoteRepository.kt` to serialize Chaquopy `note_bridge` calls so background prefetch never races foreground page or whole-note AI rendering. Cache is evicted whenever opening a notebook or in `ViewModel.onCleared()`, and does not manually recycle evicted Bitmaps so Compose never draws a recycled Bitmap. Verified `.\gradlew.bat assembleDebug` succeeds (`BUILD SUCCESSFUL in 25s`, zero Kotlin warnings).
- **Files Created/Modified:**
  - `app/src/main/java/com/sunny/supernotepocket/data/SupernoteRepository.kt`
  - `app/src/main/java/com/sunny/supernotepocket/ui/NoteViewerViewModel.kt`
  - `.Agent/CHANGELOG.md`, `.Agent/TASK_LEDGER.md`, `.Agent/HANDOFF.md`

### CHG-009 — 2026-12-25T13:29:00-05:00
- **Summary:** Created `REQUIREMENTS.md` documenting build prerequisites, target device specs, functional/security/privacy requirements, dependency matrix, and quick-start build/install instructions for GitHub publication. Hardened `.gitignore` to also exclude `*.note`, `.env`, `.env.*`, `google-services.json`, `Thumbs.db`, and `local.properties` at any depth. Verified zero secrets, personal paths, device serials, or email addresses across all 38 trackable files (only benign preference-key string literal `KEY_GEMINI_API_KEY = "gemini_api_key"` matched).
- **Files Created/Modified:**
  - Created: `REQUIREMENTS.md`
  - Modified: `.gitignore`
  - Modified: `.Agent/CHANGELOG.md`, `.Agent/TASK_LEDGER.md`, `.Agent/HANDOFF.md`

### CHG-010 — 2026-12-25T13:33:00-05:00
- **Summary:** Added developer attribution (**Sunny**), `Copyright (c) 2026 Sunny`, MIT License terms, and third-party attributions (`supernotelib`, `Chaquopy`) to `REQUIREMENTS.md`, and created root `LICENSE` (MIT License) for automatic GitHub license detection.
- **Files Created/Modified:**
  - Created: `LICENSE`
  - Modified: `REQUIREMENTS.md`
  - Modified: `.Agent/CHANGELOG.md`, `.Agent/TASK_LEDGER.md`, `.Agent/HANDOFF.md`
