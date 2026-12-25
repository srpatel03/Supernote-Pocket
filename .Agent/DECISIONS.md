# Supernote Pocket Architectural Decisions

> Record library, API, and architectural choices as sequential `ADR-XXX` entries. Never delete old decisions; mark superseded ones `[SUPERSEDED by ADR-YYY]`.

---

## ADR-001: Chaquopy 17.2.0 + Python 3.13 + `supernotelib` for On-Device `.note` Decoding
- **Status:** Accepted (2026-12-25)
- **Context:** Supernote `.note` files use a proprietary binary format with layered bitmap strokes and optional Real-Time Recognition text metadata. No mature native Kotlin decoder exists.
- **Decision:** Embed Python 3.13 on `arm64-v8a` via Chaquopy `17.2.0` (`com.chaquo.python`) and install `supernotelib` (`0.7.3`). Pin transitive dependencies explicitly in Chaquopy's `pip` block (`pillow<12`, `numpy<2`, `lxml<6`, `reportlab<5`, `svglib<1.6`) so Chaquopy resolves prebuilt `cp313-android_24_arm64_v8a` wheels (`pillow 11.0.0`, `numpy 1.26.2`, `lxml 5.3.0`) instead of newer PyPI releases (`reportlab 5.2+` / `svglib 1.6+`) that require unavailable `pillow>=13` or `lxml>=6` Android wheels.
- **Amendment (2026-12-25, `CHG-003`):** Chaquopy `17.2.0` enforces `--only-binary` for remote PyPI indexes, and every `supernotelib` release (`0.4.0`–`0.7.3`) lists `fusepy>=3.0.1` (sdist-only, used solely by the unused desktop CLI `supernote_fuse.py`). Configured `options("--no-deps")` inside `chaquopy.defaultConfig.pip` with the full verified wheel closure (`chaquopy-freetype`, `chaquopy-libjpeg`, `chaquopy-libgfortran`, `chaquopy-openblas`, `chaquopy-libcxx`, `chaquopy-libxml2`, `chaquopy-libxslt`, `pillow==11.0.0`, `numpy==1.26.2`, `lxml==5.3.0`, `charset-normalizer==3.5.3`, `reportlab==4.5.1`, `webencodings==0.6.1`, `tinycss2==1.5.1`, `cssselect2==0.10.1`, `svglib==2.6.0`, `colour==0.1.5`, `potracer==0.0.4`, `pypng==0.20220715.0`, `svgwrite==1.4.3`, `supernotelib==0.7.3`), omitting `fusepy`.
- **Consequences:** Enables 100% local, offline `.note` page rendering (`ImageConverter`) and embedded OCR text extraction (`TextConverter`) with no external backend server. APK size increases due to bundled Python runtime and libraries, mitigated by filtering strictly to `arm64-v8a`.

## ADR-002: Android Storage Access Framework (`OpenDocument`) for Google Drive Access
- **Status:** Accepted (2026-12-25)
- **Context:** The user stores `.note` files in Google Drive and wants zero OAuth client registration, token refresh, or Drive REST API boilerplate.
- **Decision:** Use `ActivityResultContracts.OpenDocument()` launching `arrayOf("*/*")` and validate the `.note` extension after resolving `OpenableColumns.DISPLAY_NAME`. Copy the selected stream via `ContentResolver` into a single overwritten app-private file (`context.cacheDir/active_supernote.note`), never writing sensitive notes to public storage.
- **Consequences:** Works seamlessly with the Google Drive Android app's document provider as well as local files. No broad storage permissions or Google Cloud OAuth setup are required.

## ADR-003: `EncryptedSharedPreferences` for Gemini API Key Storage & Manual Per-Page AI Invocation
- **Status:** Accepted (2026-12-25)
- **Context:** Handwriting transcription and summarization use the Gemini API directly from the device, including potentially sensitive personal or work notes.
- **Decision:** Store the user's Gemini API key exclusively on device using `androidx.security:security-crypto:1.1.0` (`MasterKey` with `AES256_GCM` and `EncryptedSharedPreferences` with `AES256_SIV` keys / `AES256_GCM` values). Never hardcode API keys, disable Android backup (`android:allowBackup="false"`), and call `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent` directly over HTTPS via OkHttp with the `x-goog-api-key` header. AI calls are triggered manually per active page via explicit user buttons (`To Markdown`, `Summarize`) with zero folder or filename blocklists.
- **Consequences:** Full user control over which individual page images leave the device, zero server middleman, and encrypted at-rest credential storage.

## ADR-004: Persisted Theme Mode & SAF `EXTRA_INITIAL_URI` Document-Anchor for Default Google Drive Folder
- **Status:** Accepted (2026-12-25)
- **Context:** Users requested (1) switching between Light and Dark mode (plus System default) in an Options menu, and (2) setting a default Google Drive folder for opening `.note` files. However, Google Drive's Android `DocumentsProvider` does not support `ACTION_OPEN_DOCUMENT_TREE` directory grants.
- **Decision:** Persist `ThemeMode` (`LIGHT`, `DARK`, `SYSTEM`) and an optional default folder anchor URI/label in `AppPreferencesStore` (`SharedPreferences`, `MODE_PRIVATE`). For the default Google Drive folder, use a custom `OpenDocumentWithInitialUri` contract passing a previously selected Google Drive document URI via `DocumentsContract.EXTRA_INITIAL_URI` into `Intent.ACTION_OPEN_DOCUMENT` (with `FLAG_GRANT_READ_URI_PERMISSION | FLAG_GRANT_PERSISTABLE_URI_PERMISSION` and best-effort `takePersistableUriPermission`). Android's system document picker opens directly to the parent folder of that anchor document when browsing.
- **Consequences:** Works natively with Google Drive without OAuth or Google Drive REST API dependencies, gracefully falls back to Drive's default landing view if a saved URI expires, and updates edge-to-edge system bar icon polarity dynamically when toggling Light/Dark mode.

## ADR-005: Back-Gesture Smart Navigation Drawer (No-OAuth Hybrid SAF Navigation)
- **Status:** Accepted (2026-12-25)
- **Context:** Swiping/pressing Back while reading a `.note` closed the app immediately. The user asked for Back to open a navigation bar showing their saved folder structure to pick another note, without adding Google Cloud OAuth setup (since Google Drive's Android `DocumentsProvider` does not support `ACTION_OPEN_DOCUMENT_TREE`).
- **Decision:** Intercept Back via `BackHandler` whenever a notebook is open (and no drawer/sheet/dialog is active) to open a Material 3 `ModalNavigationDrawer` (`NoteNavigationDrawer.kt`); pressing Back again while the drawer is open exits normally. Inside the drawer, combine three zero-OAuth navigation mechanisms persisted in `AppPreferencesStore`:
  1. **Pinned Google Drive Folders** (`PinnedDriveFolder`): user-named anchor URIs (`EXTRA_INITIAL_URI`) that jump directly into each target Drive folder, with `Set as Default`, `Rename`, and `Remove` actions. Automatically seeds any existing `CHG-004` default Drive folder on first launch.
  2. **Local Synced Folder Tree** (`ActivityResultContracts.OpenDocumentTree`): live lazy-loaded nested folder tree for any locally synced directory (e.g., Autosync/FolderSync), showing expandable subfolders and `.note` files for 1-tap opening.
  3. **Saved & Recent Notes** (`RecentNoteEntry`, capped at 30): collapsible groups organized by folder name for 1-tap reopening, with graceful `SecurityException` messaging if a provider expires permission.
- **Consequences:** Eliminates accidental Back exits while reading, provides rich folder organization without OAuth boilerplate, and supports true live nested folder browsing whenever a local synced folder is linked.

## ADR-006: Configurable Gemini Model Selector Defaulting to `gemini-helium`
- **Status:** Accepted (2026-12-25)
- **Context:** The original app hardcoded `gemini-2.5-flash`. Newer Gemini generations (`gemini-helium`, `gemini-4-neon`, `gemini-4-carbon`, `gemini-3.7-flash`) are available, and users want to switch models easily from Settings without rebuilding the app.
- **Decision:** Default to `gemini-helium` in `AppPreferencesStore` (`DEFAULT_GEMINI_MODEL`), expose curated `PRESET_MODELS` in `GeminiNoteClient`, add live `/v1beta/models?pageSize=100` discovery (`Refresh from API`) plus custom model ID entry in `GeminiModelSelectorDialog`, and filter out `"thought": true` response parts in `extractGeneratedText` so internal reasoning tokens from thinking models never appear in Markdown transcriptions or summaries.
- **Consequences:** Future-proofs the app against new Gemini model releases while keeping `gemini-helium` as the fast, high-efficiency default.
