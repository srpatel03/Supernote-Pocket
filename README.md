# Supernote Pocket

A local-first Android app (Kotlin + Jetpack Compose) for reading Ratta Supernote `.note` notebooks on your phone and optionally turning handwritten pages—or entire notebooks—into clean Obsidian Markdown or TickTick-ready action items with Gemini.

---

## Key Features

- **100% On-Device `.note` Decoding:** Renders `.note` pages and extracts embedded Real-Time Recognition text offline using embedded Python 3.13 + `supernotelib` via Chaquopy—no backend server required.
- **Smooth E-Ink Reading Experience:** Warm paper viewport (`#F5F5F2`, subtly framed in dark mode), pinch-to-zoom (`1x–4x`), clamped pan gestures, double-tap zoom reset, **Light / Dark / System** themes, and a bounded **48 MB in-memory LRU page cache** with background next-page prefetching for instant flipping.
- **Back-Gesture Smart Navigation Drawer (No OAuth Required):** Pressing or swiping **Back** while reading opens a navigation drawer (press Back again to exit) with:
  - **Pinned Google Drive Folders:** Named anchor shortcuts (`EXTRA_INITIAL_URI`) to jump straight into target Drive folders (`Set as Default`, `Rename`, `Remove`).
  - **Local Synced Folder Tree:** Link any local or third-party-synced directory (e.g., Autosync/FolderSync) for live, nested `.note` browsing.
  - **Saved & Recent Notes:** Collapsible groups organized by folder name for one-tap reopening.
- **Configurable Gemini AI (`gemini-helium` Default):** Switch models directly in **Options → Gemini Model** using built-in presets, live **Refresh from API** discovery (`/v1beta/models`), or a **Custom Model ID**. Automatically filters out internal reasoning parts (`"thought": true`).
  - **To Markdown:** Transcribes handwritten text, lists, `- [ ]` checkboxes, tables, and diagrams into clean Obsidian Markdown (adds `## Page N` headers for whole-note runs).
  - **Summarize:** Returns concise `## Key Takeaways` and deduplicated TickTick-ready `- [ ]` `## Action Items`.
  - **Current Page or Whole Note:** Multi-page notes prompt for scope; whole-note runs batch automatically (up to 12 pages / 10 MB raw PNG) with live progress and a cancel button.
  - **Instant Export:** Scrollable, selectable bottom sheet with one-tap **Copy** and **Share** (`text/plain`).
- **Privacy-First by Design:** API keys are stored only on-device in `EncryptedSharedPreferences` (`AES256_SIV` keys / `AES256_GCM` values) backed by `MasterKey` (`AES256_GCM`), `android:allowBackup="false"`, notes are copied to a single overwritten app-private cache file, and AI requests happen strictly on manual tap.

---

## Requirements & Setup

See **[REQUIREMENTS.md](REQUIREMENTS.md)** for full build prerequisites, device requirements, security design, and the complete Android + Chaquopy dependency matrix.

### Prerequisites
- JDK **17**
- Android SDK **35** (Platform + Build-Tools `35.0.0`)
- **Python 3.13** on the build host (for Chaquopy)
- Gradle **8.13** (included via `./gradlew` / `.\gradlew.bat`)

### Local Configuration (`local.properties`)
Create a gitignored `local.properties` file in the project root:

```properties
sdk.dir=/path/to/Android/Sdk
chaquopy.buildPython=/path/to/python3.13
```

### Build & Install

**Windows (PowerShell):**
```powershell
.\gradlew.bat assembleDebug
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r "app\build\outputs\apk\debug\app-debug.apk"
```

**macOS / Linux:**
```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

After launching, open **Options** (gear icon) to choose your theme, pin or set a default Google Drive folder, pick your Gemini model, and enter your Gemini API key (optional—offline reading and embedded text work without one).

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **UI & Navigation** | Kotlin, Jetpack Compose (Material 3), Edge-to-Edge, `ModalNavigationDrawer` |
| **`.note` Decoding** | Chaquopy `17.2.0`, Python `3.13`, `supernotelib==0.7.3` |
| **File Access** | Android Storage Access Framework (`OpenDocument`, `OpenDocumentTree`) |
| **Networking** | OkHttp `4.12.0` (direct HTTPS calls to Gemini REST API) |
| **Security** | AndroidX Security Crypto (`EncryptedSharedPreferences` + `MasterKey`) |
| **Target** | Android 10–15 (`minSdk 29`, `targetSdk 35`), `arm64-v8a` |

---

## Author

- **Sunny** — Senior Data Analyst
- *Development note: Built with AI assistance using Google Antigravity.*

---

## Third-Party Attributions

- [`supernotelib`](https://github.com/jya-dev/supernote-tool) — Apache License 2.0 (on-device `.note` parsing and rendering)
- [`Chaquopy`](https://chaquo.com/chaquopy/) — MIT License (embedded Python runtime for Android)

---

## License

Copyright (c) 2026 Sunny. Licensed under the **MIT License** — see [LICENSE](LICENSE) for full terms.
