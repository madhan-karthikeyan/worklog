# Worklog

**Capture real work. Keep the context. Find it later.**

Worklog is a private, offline-first work journal for Android and Linux. Save a thought immediately, connect it to a project or work item when useful, track time explicitly, and browse your history inside the app. Local AI is optional: a missing model or failed extraction never prevents saving a note.

## Download

Get the **[v1.0.1 release](https://github.com/madhan-karthikeyan/worklog/releases/tag/v1.0.1)**:

| Package | Platform | How to run |
| --- | --- | --- |
| `Worklog-1.0.1-android-arm64.apk` | Android 8.0+ / ARM64 | Download, allow installation from your chosen browser/file manager, and install. |
| `Worklog-1.0.1-linux-x64.tar.gz` | Linux x86-64 | Extract and run `Worklog/bin/Worklog`. A Java runtime is included. |
| `SHA256SUMS` | Both | Verify downloads with `sha256sum -c SHA256SUMS` in the download directory. |

Windows, macOS and iOS packages are not included. Android notification promotion requires compatible Android/OxygenOS firmware and system opt-in; a front-camera Live Alert is not guaranteed on every phone.

## Everyday workflow

1. **Capture:** write a note or share text, links and selected files into Worklog. Metadata is optional. Notes are saved locally before AI runs.
2. **Organise:** choose a project, work item, work type or tags manually, or ask an imported local GGUF model for suggestions. Explicit selections take precedence. Background batch organisation and automatic saving of validated suggestions are optional.
3. **Track:** start, pause, resume, switch or stop a work session. Add manual exact or estimated time if you forgot the timer. Timer controls remain available across screens.
4. **Retrieve:** browse the Journal by day, week or calendar; search and filter by project, work type, tags and review state. Open original notes and structured records together.
5. **Understand:** view in-app Insights with date ranges, coloured charts, project/work-type breakdowns and record drill-downs. No JSON report-export workflow.

## Features

- Immediate raw-note persistence, recoverable drafts and note revisions.
- Projects with icons, favourites and safe archiving; optional work items with cumulative history.
- Editable work types such as Develop, Debug, Research and Learn, plus additional tags.
- Local images/documents, attachment previews, evidence links and Android share intake.
- Live timer, pause/resume, interruption recovery and optional Android ongoing notifications/Live Updates.
- Separate timer-tracked, manual exact, estimated and unknown duration. Pauses are excluded; session and activity totals are not blindly added together.
- Templates, saved views, pinned records, reflections and lightweight follow-ups.
- System/light/dark appearance with restrained translucent surfaces and a floating navigation dock.
- Versioned local `.worklog` backup/restore including attachments; model files are excluded.
- Settings shows the selected model path and whether its file is available. Weights load only during inference.
- Android **Start from scratch** with a destructive warning and exact `RESET` confirmation.

The compact starter work types, tags, template outlines, and project icons are listed in [Default configuration](docs/DEFAULTS.md). Templates are optional prompts; they do not require project or time metadata.

## Privacy and data protection

No account, analytics, advertising, remote inference, mandatory sync or Android network permission. App data and imported files stay on your device. File imports use user-selected content rather than broad storage access. Notification work details are hidden on the lock screen by default.

**Local storage is not a backup.** Create a backup before uninstalling, replacing a development build or clearing data. Android **Clear cache** removes temporary files. Worklog's **Clear recorded work** action removes recorded notes, activities, sessions, projects, work items and imported journal attachments while keeping work types, tags, templates, model files and preferences. It does not clear Android permissions or close the app. Android **Clear storage** or uninstalling still removes all app data, including model files. External originals and backups are retained.

The demonstration journal prepared on the development phone is explicitly fictional. Normal installs start empty: demo records and model weights are not bundled in these downloads. Use Settings → Start from scratch after demonstrating the seeded phone.

Record confidential workplace information only in accordance with your employer's policies.

## Optional local AI

Import a compatible GGUF file in Settings → Local AI. Worklog uses a small llama.cpp JNI adapter; it does not download or bundle a model. Use a suitably licensed small instruction model and benchmark it on your device. CPU inference can be slow and consumes memory/battery; organisation can continue in the background with visible status and cancellation.

The model suggests organisation; application code validates evidence and owns persistence, timestamps, relationships and duration calculations. Unknown facts stay unknown and display `None detected` where appropriate. Unsupported or ambiguous suggestions may remain unorganised. Automatic saving is not a guarantee of factual accuracy: check important records. See [AI quality and limits](docs/AI_QUALITY.md).

## Build from source

The existing compatible toolchain is pinned in Gradle; avoid unrelated version upgrades. Build requirements include a JDK 21+, Android SDK platform 37/build tools, NDK `30.0.16248370`, CMake, Ninja, Git, and Linux packaging dependencies for desktop builds. The wrapper selects `.tooling/jdk`, then Android Studio's JBR if available; set `JAVA_HOME` and `ANDROID_HOME` when needed.

```bash
# Fetch the pinned llama.cpp revision and build native runtimes.
./scripts/build-native.sh --android

# Host tests, lint and Android/Linux builds.
./scripts/gradle.sh :shared:desktopTest :app:testDebugUnitTest :app:lintDebug \
  :app:assembleDebug :app:assembleDebugAndroidTest :desktopApp:createDistributable --max-workers=2

# Run the desktop application during development.
./scripts/gradle.sh :desktopApp:run
```

Android debug APK: `app/build/outputs/apk/debug/app-debug.apk`.
Desktop distributable: `desktopApp/build/compose/binaries/main/app/Worklog/`.

For signed release builds, provide `WORKLOG_KEYSTORE`, `WORKLOG_STORE_PASSWORD`, `WORKLOG_KEY_ALIAS` and `WORKLOG_KEY_PASSWORD`, then run `./scripts/package.sh`. Keep the signing key private and backed up: future Android updates must use the same certificate. Early development APKs used a different certificate; back up, uninstall and restore when moving from those builds to the stable release. The project owner can keep a local release key under `artifacts/private-signing/`; it is excluded from Git and release uploads.

Device instrumentation tests are separate from ordinary host tests. Use a disposable test installation or preserve your journal first; never run a runner that uninstalls the application against your only copy of real data. The explicit demo seeder is test-only and refuses a non-empty journal.

## Project layout

```text
shared/       Shared Compose screens, repositories, Room schema/migrations and host tests
app/          Android platform integration, services, notifications, share/file intake and device tests
desktopApp/   Linux launcher, file integration and packaging
native/       JNI bridge and pinned llama.cpp build configuration
scripts/      Build, packaging and verification helpers
docs/         Architecture, verification, limitations and handoff
```

Data flow is UI → repository → Room/SQLite, observed through coroutines/Flow. Platform services provide local inference, notifications and file operations. Raw captures and structured records retain provenance.

## Verification and limitations

See the [release verification](docs/RELEASE_1.0.1.md), [final handoff](docs/final_handoff.md) and [polish audit](docs/FINAL_POLISH_AUDIT.md) for exact checks and their limits. Testing on a OnePlus 11R does not establish support across all Android firmware. Desktop launch checks do not constitute a complete desktop usability audit. OCR, voice transcription, cloud sync and team/billing features are outside this release.

Third-party components retain their own licences: [notices](docs/THIRD_PARTY_NOTICES.md). Model weights must be obtained separately under their upstream licence.

## License

Worklog's original source code is released under the [MIT License](LICENSE). Bundled third-party components and libraries remain under their respective licenses; see [third-party notices](docs/THIRD_PARTY_NOTICES.md). Model weights are not included and are governed by their own licenses.
