# Supernote Pocket Handoff

- **Last Updated:** 2026-12-25
- **Latest Change ID:** `CHG-009`
- **Build Status:** `BUILD SUCCESSFUL` (`.\gradlew.bat assembleDebug` in 25s, exit code 0, zero Kotlin warnings)
- **Debug APK:** `app/build/outputs/apk/debug/app-debug.apk` (97.24 MB, `arm64-v8a` only, gitignored)
- **Target Device:** Samsung Galaxy S26 Ultra (`arm64-v8a`, Android 15 / SDK 35)
- **GitHub Readiness:** Privacy audit passed (0 secrets, 0 personal paths outside gitignored `local.properties`, 0 `.note` files, 0 emails/serials across all 38 trackable files). `REQUIREMENTS.md` created and `.gitignore` hardened.

## Architecture Overview
- **UI & Navigation:** Kotlin + Jetpack Compose (Material 3, edge-to-edge with dynamic `SystemBarStyle`). Includes `ModalNavigationDrawer` (`NoteNavigationDrawer.kt`) opened via the `TopAppBar` menu icon or Back gesture while viewing a notebook (`BackHandler`). Supports **Light / Dark / System** themes, pinch-to-zoom (`1f..4f`) / pan / double-tap reset, two-row bottom control bar, scrollable output `ModalBottomSheet` (Copy & Share), masked API key `AlertDialog`, **Gemini Model Selector** dialog, and **Options** `ModalBottomSheet`.
- **Smart Folder Navigation (No OAuth, `ADR-005`):** Pinned Google Drive folder anchors (`EXTRA_INITIAL_URI`), live lazy-loaded local synced folder tree (`OpenDocumentTree`), and collapsible recent notes grouped by folder (capped at 30).
- **Performance & Caching (`CHG-008`):** 48 MB in-memory `LruCache<Int, RenderedPage>` with background next-page prefetch and coroutine `Mutex` serializing all Chaquopy `note_bridge` calls.
- **AI Processing (`GeminiNoteClient.kt`, `ADR-006`):** Defaults to **`gemini-helium`** with selector in **Options**, live `/v1beta/models` refresh, custom model ID input, `"thought": true` filtering, and **Current Page** vs. **Whole Note** chunked batching (12 pages / 10 MB raw PNG).
- **Launcher Icon:** Adaptive icon with generated matte warm-ivory layered folio, obsidian-emerald ink flourish, and obsidian/champagne-gold stylus (`mipmap-mdpi`..`xxxhdpi`, `#1C2623` background, `ic_launcher_monochrome.xml`).
- **Notebook Decoding:** Chaquopy `17.2.0` + Python `3.13` + `supernotelib==0.7.3` via `app/src/main/python/note_bridge.py` (`options("--no-deps")` full verified wheel closure, see `ADR-001` amendment).
- **Security:** `ApiKeyStore.kt` stores the Gemini API key in `EncryptedSharedPreferences` (`AES256_SIV` / `AES256_GCM`) with `android:allowBackup="false"`.

## Summary of Latest Changes (`CHG-009`)
- Created `REQUIREMENTS.md` covering build prerequisites, device requirements, functional/security/privacy specs, dependency matrix, and quick-start build/install steps.
- Hardened `.gitignore` (`*.note`, `.env`, `.env.*`, `google-services.json`, `Thumbs.db`, and unanchored `local.properties`).
- Completed privacy scan across all 38 trackable files with zero private leaks found.

## Immediate Next Steps
1. Initialize Git and push to GitHub (double-check `git status` before first commit so `local.properties` and `app/build/` stay excluded).
2. Reinstall latest APK if not yet installed:
   ```powershell
   & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r "app\build\outputs\apk\debug\app-debug.apk"
   ```
