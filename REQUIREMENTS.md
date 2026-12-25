# Supernote Pocket — Requirements

**Supernote Pocket** is a personal, local-first Android application (Kotlin + Jetpack Compose) for reading Ratta Supernote `.note` notebooks on your phone, browsing saved folders, viewing embedded Real-Time Recognition text offline, and optionally transcribing or summarizing individual pages or entire notebooks via the Gemini API.

---

## 1. Build & Development Prerequisites

| Requirement | Version / Details |
| :--- | :--- |
| **JDK** | OpenJDK / Temurin **17** (`JAVA_HOME` pointing to JDK 17) |
| **Android SDK** | **Platform 35** (`compileSdk = 35`, `targetSdk = 35`) and **Build-Tools 35.0.0** |
| **Gradle** | **8.13** (provided via `./gradlew` / `.\gradlew.bat` wrapper) |
| **Android Gradle Plugin (AGP)** | `8.13.2` |
| **Kotlin & Compose Compiler** | `2.1.21` |
| **Host Python (for Chaquopy)** | **Python 3.13** (must match Chaquopy target `version = "3.13"`; e.g., `uv python install 3.13`) |
| **Target ABI** | `arm64-v8a` (for x86_64 emulators, add `"x86_64"` to `ndk.abiFilters` in `app/build.gradle.kts`) |

### Local Configuration (`local.properties` — gitignored)
Create `local.properties` in the project root with paths matching your own machine (**never commit this file**):

```properties
sdk.dir=/path/to/Android/Sdk
chaquopy.buildPython=/path/to/python3.13
```

Example on Windows (using forward slashes):
```properties
sdk.dir=C:/Users/<YOU>/AppData/Local/Android/Sdk
chaquopy.buildPython=C:/path/to/python3.13/python.exe
```

---

## 2. Target Device Requirements

- **OS:** Android 10 (API 29) through Android 15 (API 35) — `minSdk = 29`, `targetSdk = 35`
- **CPU Architecture:** `arm64-v8a`
- **Storage Access:** Any Android Storage Access Framework (SAF) provider (Google Drive app for `.note` selection, or local storage for live synced folder trees)
- **Network (Optional):** Required only when invoking **To Markdown**, **Summarize**, or **Refresh from API** in the Gemini Model selector. Offline `.note` reading and **Embedded Text** extraction require zero network access.
- **Gemini API Key (Optional):** Obtainable from Google AI Studio and entered inside the app's **Options → Gemini API Key** dialog (never stored in source code).

---

## 3. Functional Requirements

### 3.1 `.note` Decoding & Viewing
- Decode `.note` files completely on-device using embedded Python `3.13` + `supernotelib==0.7.3` (`app/src/main/python/note_bridge.py`).
- Expose `get_page_count(file_path)` and `render_page(file_path, page_index)` returning PNG bytes (`ImageConverter`) and embedded Real-Time Recognition text (`TextConverter`, defaulting to `""` when unavailable).
- Display rendered pages on a warm e-ink paper viewport (`#F5F5F2`, framed subtly in dark mode) with pinch-to-zoom (`1f..4f`), pan gestures clamped to viewport bounds, and double-tap zoom toggle.
- Cache rendered pages in a bounded **48 MB in-memory `LruCache`** with background next-page prefetching (serialized via coroutine `Mutex`) for instant **Prev** / **Next** navigation and zero extra disk storage.

### 3.2 Navigation & Folder Management (No OAuth)
- Intercept the Android **Back** gesture (`BackHandler`) while viewing a notebook to open a **Smart Navigation Drawer** instead of closing the app (pressing Back again while the drawer is open exits normally).
- Drawer sections:
  1. **Google Drive Folders:** Pin named Drive folder anchor URIs (`DocumentsContract.EXTRA_INITIAL_URI`) for one-tap jumping into target folders, with **Set as Default**, **Rename**, and **Remove** actions.
  2. **Local Synced Folder:** Link any local or third-party-synced directory (e.g., Autosync/FolderSync) via `OpenDocumentTree` for a live, lazy-loaded nested folder tree of subfolders and `.note` files.
  3. **Saved & Recent Notes:** Collapsible groups organized by folder name (up to 30 recent notes) for one-tap reopening with clear error handling if a provider expires URI permissions.

### 3.3 Options & Theming
- **Appearance:** **Light**, **Dark**, and **System** theme selector persisted across restarts with dynamic edge-to-edge system bar icon polarity.
- **Default Google Drive Folder:** Pick an anchor `.note` file (or use the currently open notebook's folder) so the Drive picker opens directly in that folder by default.
- **Gemini Model Selector:** Configurable model ID defaulting to **`gemini-helium`**, curated presets (`gemini-helium`, `gemini-4-neon`, `gemini-4-carbon`, `gemini-3.7-flash`, `gemini-2.5-flash`), live **Refresh from API** discovery (`GET /v1beta/models?pageSize=100`), and manual **Custom Model ID** input.
- **Gemini API Key:** Masked entry dialog to save, update, or clear the key on device.

### 3.4 AI Transcription, Summarization & Export
- **Embedded Text:** Opens immediately in a scrollable bottom sheet with zero API calls when recognition text exists for the active page.
- **To Markdown (`TRANSCRIBE`):** Transcribes handwritten text, lists, checkboxes (`- [ ]`), tables, and diagrams into clean Obsidian Markdown (adding `## Page N` headers for whole-note runs).
- **Summarize (`SUMMARIZE`):** Produces clean Markdown with `## Key Takeaways` and `## Action Items` (`- [ ] Task description` ready for TickTick).
- **Scope Selection:** Multi-page notebooks prompt **Current Page** vs. **Whole Note** (single-page notebooks skip the prompt). Whole-note runs stream raw PNG bytes without holding full Bitmaps in RAM, batch safely at **12 pages / 10 MB raw PNG**, display live progress, merge partial summaries into one cohesive summary, and support cancellation.
- **Thinking-Model Safety:** Filter out `"thought": true` response parts so internal reasoning tokens never pollute final Markdown output.
- **Output Actions:** Scrollable, selectable `ModalBottomSheet` with one-tap **Copy** (Android clipboard) and **Share** (`Intent.ACTION_SEND`, `text/plain`).

---

## 4. Security & Privacy Requirements

- **No Hardcoded Secrets:** Zero API keys, OAuth tokens, or personal paths exist in source control.
- **Encrypted Credential Storage:** User Gemini API keys are stored locally using `MasterKey` (`AES256_GCM`) and `EncryptedSharedPreferences` (`AES256_SIV` keys / `AES256_GCM` values).
- **Backup Disabled:** `android:allowBackup="false"` in `AndroidManifest.xml` prevents cloud/ADB backups of encrypted preference files.
- **Minimal File Footprint:** Selected `.note` files are copied to a single overwritten app-private file (`context.cacheDir/active_supernote.note`); rendered page bitmaps live in memory only and are evicted on notebook switch or process exit.
- **Manual AI Invocation:** No background uploads and zero automatic API calls; only user-tapped **To Markdown** / **Summarize** actions send page PNGs over HTTPS with the `x-goog-api-key` header.
- **Permissions:** Only `android.permission.INTERNET` is declared (no broad storage permissions).

---

## 5. Dependency Matrix

### Android / Kotlin
- `androidx.compose:compose-bom:2025.05.00` (`ui`, `ui-graphics`, `ui-tooling-preview`, `material3`, `material-icons-extended`)
- `androidx.core:core-ktx:1.15.0`
- `androidx.activity:activity-compose:1.10.1`
- `androidx.lifecycle:lifecycle-runtime-ktx:2.8.7`
- `androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7`
- `androidx.security:security-crypto:1.1.0`
- `com.squareup.okhttp3:okhttp:4.12.0`
- `org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1`

### Python / Chaquopy (`com.chaquo.python:17.2.0`, Python `3.13`, `arm64-v8a`)
Configured with `options("--no-deps")` because Chaquopy 17 enforces `--only-binary` on remote PyPI indexes and `supernotelib` declares the unused desktop-only sdist `fusepy>=3.0.1`:
- **Native Chaquopy wheels:** `chaquopy-freetype>=2.9.1`, `chaquopy-libjpeg>=1.5.3`, `chaquopy-libgfortran>=4.9`, `chaquopy-openblas>=0.2.20`, `chaquopy-libcxx>=11000`, `chaquopy-libxml2>=2.9.8`, `chaquopy-libxslt>=1.1.32`
- **Binary cp313 Android wheels:** `pillow==11.0.0`, `numpy==1.26.2`, `lxml==5.3.0`, `charset-normalizer==3.5.3`
- **Pure-Python wheels:** `supernotelib==0.7.3`, `reportlab==4.5.1`, `svglib==2.6.0`, `cssselect2==0.10.1`, `tinycss2==1.5.1`, `webencodings==0.6.1`, `colour==0.1.5`, `potracer==0.0.4`, `pypng==0.20220715.0`, `svgwrite==1.4.3`

---

## 6. Quick Start: Build & Install

### Windows (PowerShell)
```powershell
.\gradlew.bat assembleDebug
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r "app\build\outputs\apk\debug\app-debug.apk"
```

### macOS / Linux
```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## 7. Author, Copyright & License

- **Developer:** Sunny
- **Copyright:** Copyright (c) 2026 Sunny
- **License:** Licensed under the **MIT License** — see [LICENSE](LICENSE) for full terms.

### Third-Party Attributions
- [`supernotelib`](https://github.com/jya-dev/supernote-tool) — Apache License 2.0 (used for on-device `.note` parsing and rendering)
- [`Chaquopy`](https://chaquo.com/chaquopy/) — MIT License (Python runtime for Android)
