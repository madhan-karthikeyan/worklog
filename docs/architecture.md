> Implementation approved on 2026-11-26. This document retains the reviewed design. See [README](../README.md) and [verification](verification.md) for the implemented boundaries and actual test evidence.

## Current implementation update (verified0.8; active0.9)

The reviewed proposal below is historical context. Installed0.8 uses Room6; active unverified0.9 adds Room7 durable per-candidate saved/skipped decisions, preserving migration and backup compatibility (see REVIEW_PROGRESS_CORE.md).  The app now uses KMP/Compose/Room schema 6. Raw capture is a valid journal record immediately; persistent drafts and source metadata support Android external sharing and private note attachments. AI runs after save and never owns persistence or authoritative time. Optional work items, task-linked capture/sessions, atomic switching and manual exact/estimated time are implemented. The additive 4→5 migration and source-separated totals are described in [work items and time](work-items.md). Room 5→6 adds append-only session review states for summaries, end cutoffs and exclusion/restoration, preserving original measured spans. All timer totals apply the latest review; interrupted recovery never fills unknown gaps. See [session review](session-review.md). Interactive time charts and richer task history remain open.

The 0.7 increment keeps these data boundaries and schema unchanged while simplifying Home/navigation, retaining UI origins/filters, providing persistent shell timer controls and completing matching theme roles. Shared JVM attachment imports own input streams through allocation failures and clean interrupted copies, including cancellation before result delivery; bounded copy/hash loops check cancellation between chunks.

The production local organiser uses a compact quoted-facts contract (`CompactOrganisation.kt`), converted by application code into existing schema1 source-linked suggestions. It handles managed/custom work-type suggestions, literal tags, known candidate projects, actual/planned work, outputs, outcomes, decisions, blockers, next steps, quoted date/time and evidence. No model-generated source IDs/timestamps/numeric totals/duplicate grounding fields. Unsupported quotations are removed with review warnings; classifications remain unconfirmed model suggestions. Raw revisions/manual context are preserved; approval remains transactional. No new database migration was required for this inference-contract change. Legacy structured-suggestion decoding remains compatible.

[Verification](verification.md), [AI quality](AI_QUALITY.md), and [handoff](UPGRADE_HANDOFF.md) record measured results and open work. Do not treat passing schemas as evidence of semantic accuracy.


# Worklog: revised architecture for review

Status: proposed, 2026-11-26. Read with the [session/notification design](live-alerts.md) and [implementation gates](roadmap.md). Nothing in this plan authorizes starting the full rebuild before the user's review.

## 1. Product scope and existing work

The primary interaction is a natural-language note, saved locally before any interpretation. Local AI-assisted organisation, reviewed activities, sessions, daily/weekly reports, and Markdown/JSON exports are core requirements. Manual organisation is a fallback and correction mechanism.

Keep the original distinction between activity, output, outcome and evidenced impact. Planned work is not completed work; a hypothesis is not an observed result; elapsed session time is not necessarily time worked. Unknowns must remain unknown.

The existing `app/` contains 26 Kotlin source files implementing Android capture, Room CRUD, projects and journal screens. It has no local inference, session engine, reports, export or desktop entry point. Its build/runtime are still unverified. Reuse its validation rules, archive protections, UI components, repository concepts and tests where suitable; do not discard it or describe unimplemented features as working.

## 2. Technology decision

The following comparison is an engineering assessment for this repository, not a benchmark result.

| Candidate | Desktop + Android packaging | Local data/inference | Notification integration | Friction and verdict |
|---|---|---|---|---|
| **Kotlin Multiplatform + Compose Multiplatform** | Android APK; JVM desktop app packaged with a runtime | Shared Room/SQLite; JNI binding for separately compiled llama.cpp binaries | Direct Kotlin use of official Android APIs; notification actions can reuse the same repository without starting the UI | Best reuse of this source. Gradle/KSP/native build compatibility and desktop packaging require a spike. Recommended conditionally. |
| **Flutter / Dart** | Official Android and desktop targets; release bundles differ by OS | Drift/SQLite; native inference through FFI | Kotlin plugin/platform channels required for current promotion APIs and process-death actions | Strong alternative with one UI codebase, but rewrites the current UI/domain. Native actions and Dart database ownership/invalidation need a dedicated design. |
| **Python / Kivy** | python-for-android/Buildozer for APK; separate desktop bundling such as PyInstaller | SQLite straightforward on desktop; inference extensions need Android-native builds/recipes | PyJNIus or a Java/Kotlin bridge; embedded Python lifecycle must be handled | Python does not remove Android SDK/NDK/JNI work. More packaging/native-extension uncertainty for these requirements; not recommended initially. |
| **Continue Android-only Kotlin** | APK only; requires a separate desktop implementation | Best reuse of current Android code | Direct integration | Does not meet the desktop requirement on its own. Retain as the prototype, not the product architecture. |

Compose's supported platform matrix includes Android and JVM desktop; its documented Linux baseline is Ubuntu, so CachyOS still needs direct testing. [Compose compatibility](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html). Flutter supports shared desktop/mobile development and native bridges. [Flutter platform support](https://docs.flutter.dev/reference/supported-platforms), [native integration](https://docs.flutter.dev/resources/faq). Kivy documents its Android packaging and PyJNIus bridge. [Kivy Android](https://kivy.org/doc/stable/guide/android.html), [packaging](https://kivy.org/doc/stable/guide/packaging-android.html).

Choose KMP because both initial targets can run Kotlin/JVM-based application logic, the current UI is already Compose, and native notification receivers can call the same transactional session repository. This avoids a second session database or a Dart/Python engine just to pause a session after process recreation. It retains Kotlin as an implementation language without restricting the product to native Android.

Keep versions pinned. M0 must establish a compatible stable Kotlin/Compose Multiplatform/AGP/KSP/Room set. Do not copy alpha dependency versions from documentation or upgrade Room major versions without a migration reason. The current build configuration remains untouched during review.

## 3. Component boundaries

Proposed structure, created only after the relevant review gate:

```text
app/                   Android application, receivers, notification adapter, file picker
shared/
  commonMain/          models, validation, use cases, Room schema/DAOs, shared Compose UI
  androidMain/         DB creation, Android clock/files/inference adapters
  jvmMain/             desktop DB creation, clock/files/inference adapters
desktopApp/            desktop entry point and packaging
native/                one narrow llama.cpp JNI adapter, built separately per ABI
docs/                  architecture, compatibility observations, acceptance evidence
```

Three Gradle modules are sufficient initially. `native/` is a source/build area for the C/C++ adapter, not another application service. No server, dependency-injection framework or internal HTTP endpoint is required.

```mermaid
flowchart TD
    UI[Shared capture, review, journal and reports UI] --> UC[Application use cases]
    UC --> REPO[Repositories and transactional validation]
    REPO --> DB[(Local SQLite database)]
    UC --> EX[Replaceable WorkEntryExtractor]
    EX --> RT[Local inference runtime]
    RT --> CAND[Untrusted candidate JSON]
    CAND --> VAL[Schema and provenance validation]
    VAL --> REVIEW[User review and approval]
    REVIEW --> UC
    ACTION[Android notification actions] --> UC
    REPO --> SNAP[Committed session snapshot]
    SNAP --> NOTIFY[Android notification adapter]
```

The extractor receives an immutable note revision, capture context and candidate project IDs. It has no DAO, database path or write capability. An application-level coordinator persists extraction status and candidates. Approval is a separate transactional command. Notifications render committed session snapshots and never own authoritative timing state.

Use coroutines/Flow and a small manual dependency container. Abstract only concrete platform differences: database location, boot-aware clock, inference loading, native notifications and file selection. Replace `java.time` in common code with a compatible shared date/time library or platform adapters; moving Android imports into `commonMain` will not work unchanged. Room documents Android and JVM database builders and bundled SQLite support. [Room KMP](https://developer.android.com/kotlin/multiplatform/room).

## 4. Proposed relational model

All IDs are UUID strings, timestamps are UTC epoch milliseconds, local calendar dates are ISO `YYYY-MM-DD`, and capture timezone is retained. The table below is a design, not an applied migration.

| Entity | Main fields and relationships |
|---|---|
| `Project` | `id`, required name, description?, ACTIVE/ARCHIVED, created/updated times. |
| `RawNote` | `id`, current revision number, captured timestamp/timezone, created/updated times; processing status is visible separately from activity approval. |
| `RawNoteRevision` | `id`, `rawNoteId`, revision number, exact text, content hash, edited timestamp. Unique `(rawNoteId, revision)`; original revision retained unless explicitly deleted. |
| `ExtractionRun` | `id`, source revision FK/hash, model/runtime/template/schema versions, PENDING/RUNNING/REVIEW_READY/FAILED/CANCELLED/STALE, candidate JSON?, safe error code, start/end times. |
| `Activity` | `id`, required source revision FK, optional extraction-run FK, optional project FK; work date and date basis, title?, category?, performed work?, output?, outcome?, outcome kind, impact/evidence?, decisions?, blockers?, next steps?, work status, duration seconds?, duration qualifier/basis, provenance JSON, approval/review state and timestamps. |
| `Tag` | `id`, display name and normalized unique name. |
| `ActivityTag` | Composite activity/tag key and FKs. |
| `WorkSession` | `id`, optional project FK, ACTIVE/PAUSED/ENDED/INTERRUPTED, start/end wall times, active-total snapshot, revision, recovery-needed flag. One selected project per session is sufficient initially. |
| `SessionInterval` | `id`, session FK, boot identity, monotonic/wall start, monotonic/wall end?, last observed monotonic checkpoint. Only active spans accrue elapsed time; pauses have no active interval. |
| `SessionActivity` | Session/activity junction; allocation seconds? and explicit user confirmation when session time is assigned to an activity. Linking alone allocates no time. |
| `UserPreference` | Typed/versioned local settings: model selection, notification/global disable, Live Alert/project-visibility choices, quiet/working hours and report defaults. Never store credentials here. |

An activity's provenance JSON maps suggested fields to exact source quotations/spans and interpretation flags. Validate it with the application schema; it is not an arbitrary extension bag. Record reviewed edits as user-supplied values rather than pretending the model extracted them. Outcome kind distinguishes observation/report, hypothesis and unknown; work status distinguishes planned, in-progress, completed and unknown.

### Integrity and lifecycle rules

- Raw save commits before inference is queued. Extraction is optional for saving but essential to the intended product experience when a model is configured.
- One raw note may yield zero, one or several approved activities. Reprocessing creates a new candidate, not duplicate approved activities. Approval uses a unique run/candidate key and a transaction.
- Model fields never overwrite raw revisions. An explicit raw-note edit creates a revision; previous activities retain their original provenance, become stale/need review, and are excluded from new reports until reconfirmed or superseded.
- Explicit raw-note deletion confirms the scope of linked activities/candidates before removing them. Project deletion is restricted while referenced; archive/reactivate preserves all history.
- Project IDs must exist. Ambiguous AI matches stay unassigned until reviewed; never create projects silently. Archived projects remain viewable but cannot receive new automatic suggestions.
- Optional duration must be positive when present. Store exact and explicitly approximate durations distinctly; an AI-derived numeric conversion is not authoritative.
- Commit session transitions atomically with a revision check. At most one ACTIVE/PAUSED session per device, enforced in a transaction and an appropriate SQLite uniqueness constraint. An interrupted session must be resolved before starting another.
- DB operations run off the main thread; serialize conflicting writes, enable FK enforcement, and use explicit migrations. Index work date, project association, note revisions and tag junctions. Begin with parameterized literal `LIKE` queries; FTS can follow measured need.

### Migration from existing WorkEntry records

Keep a consistent backup/snapshot before migration using SQLite backup facilities or a closed database, not an uncoordinated copy of a WAL database. Test migration on fixtures with associations, nulls, archived projects and exact whitespace/newlines.

Map every existing entry to a raw-note revision and a legacy manually entered activity, preserving its entry identity/legacy mapping, timestamps, existing project IDs, original text and supplied structured fields. Do not generate missing summaries, outputs, impacts or durations during migration. Preserve unknown completion status. Existing manually saved values are marked as legacy user-entered, not AI-derived. No destructive fallback, automatic model processing or loss of old records is allowed.

## 5. Natural-language capture and approval

1. User writes a note and taps Save. Persist exact text and capture context in one local transaction; immediately show **Saved locally** and make the note searchable.
2. If an approved model is configured and the user allows processing, the coordinator queues a run tied to that immutable revision. Otherwise show **Not processed** with **Process later** and **Organise manually**.
3. Run inference on a bounded worker, with cancellation and length/memory limits. Treat the note as data, including text that looks like instructions. The runtime has no tools, file access through the prompt, network or database authority.
4. Parse constrained JSON, then validate types, allowed keys, lengths, enums, existing project IDs, source quotations, date/duration mentions and unsupported claims. Grammar-constrained generation helps syntax; it cannot establish truth. [llama.cpp grammars](https://github.com/ggml-org/llama.cpp/blob/master/grammars/README.md).
5. Review source and proposed activities side by side. Highlight inferred classification, uncertainty, completion status, dates/times and project alternatives. The user can edit, reject, split, merge or approve. Saving a raw note never waits for this decision.
6. Persist approved activities/relationships in a transaction. Reject approval if the note revision changed. Keep model identity and reviewed provenance; supersede old interpretations explicitly.

The extraction contract contains `schemaVersion`, `sourceRevisionId`, and `activities[]`; activity candidates contain nullable descriptive fields, project candidate IDs, literal date/duration mentions, work/outcome status, suggested tags and source grounding. It does not grant authority to declare approval or calculate report totals.

The exact draft contract is [extraction.schema.json](extraction.schema.json), with a [blocked-work example](extraction-example.json). JSON Schema checks structure; application checks must additionally verify the source revision/hash, project allowlist, unique candidate indexes, matching quotations and conditional grounding for populated claims. This contract is documentation for review, not an implemented extractor.

The example's source is: "Couldn't complete the dashboard because the source dataset was unavailable." It deliberately proposes no completion, duration, project or outcome. Its revision UUID is illustrative and is not inserted into a database. A returned empty `activities` array is valid and leaves the raw note in the Unorganised journal bucket. An UNCERTAIN duration mention stays unnormalized until clarification.

### Deterministic normalization

- Capture time is application-generated. A default work date means "recorded for this local date", not a model-inferred event timestamp. Resolve an explicit relative date against the saved capture timezone/date, then review it; ambiguous dates stay unknown.
- "Around two hours" is an explicit approximate duration. Application logic converts the quoted quantity/unit and preserves the approximation. A note with no time mention has no extracted duration. Reject unsupported time guesses.
- Classification and project suggestions remain proposals. A model confidence score is not a calibrated probability and cannot bypass review.
- A quotation match alone cannot distinguish "completed" from "couldn't complete". Semantic ambiguity/negation must remain visible in review and in the benchmark corpus.

Failed parsing, resource exhaustion, cancellation and missing/corrupt models leave raw notes intact and editable. A run abandoned by process death becomes retryable on next launch; it cannot silently commit activities. Do not keep inference running continuously or start it from reminder notifications.

## 6. Local inference strategy

Start with **llama.cpp**, pinned to a tested upstream revision, behind `WorkEntryExtractor` and a small `LocalModelRuntime`. Use separate JNI/native builds for desktop x86-64 and Android arm64. A desktop `.so` or executable cannot run on Android; GGUF weight reuse is contingent on the selected runtime supporting the model/template on both targets. Upstream documents Android NDK builds and CPU/GPU build options. [Android runtime guide](https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md), [build backends](https://github.com/ggml-org/llama.cpp/blob/master/docs/build.md).

Evaluate Qwen3-0.6B in non-thinking mode with a tested 4-bit GGUF conversion first, and Qwen2.5-1.5B-Instruct if extraction quality is insufficient. These are candidates, not selected shipping models. Their upstream cards declare Apache-2.0; verify the actual conversion, tokenizer, runtime and redistribution notices too. [Qwen3 model card](https://huggingface.co/Qwen/Qwen3-0.6B), [Qwen2.5 model card](https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct).

Use an initial 2K–4K context budget and bounded output for short notes; measure truncation and multi-activity cases. Long notes must be split visibly or queued for review, never silently truncated. Model weights, KV cache, scratch buffers and UI/OS memory all count; file size is not peak RAM or VRAM usage.

CPU inference is the baseline on both devices. Test optional desktop CUDA after resolving the observed NVIDIA driver/library mismatch. Android GPU/NPU acceleration is an experiment, not an assumed benefit of Snapdragon branding. Benchmark sustained phone temperature, battery use and repeated notes, not just a single warm invocation.

LiteRT-LM is the alternate Android adapter if llama.cpp fails the phone gate; its supported model formats/backends and desktop parity must be evaluated separately. Do not assume GGUF compatibility. [LiteRT-LM upstream](https://github.com/google-ai-edge/LiteRT-LM).

Models are separate, versioned local packs with SHA-256, architecture, quantization, template, license and minimum runtime metadata. Initially import them through Android's file picker or a desktop file dialog into private storage. Keep the APK independent of model weights. No model download, cloud fallback or continuous server is needed for the reviewed baseline. A future in-app download would require explicit consent and a separately reviewed network-permission change.

## 7. Screens, reports and export

Use adaptive Compose layouts: a phone's single-column capture and desktop's optional source/review split pane share logic. Preserve accessible text sizes, keyboard navigation, labels, loading/error states and system back behavior.

| Screen | Primary interaction |
|---|---|
| Home | Quick capture, explicit session Start/Resume/End, recent raw notes and approved activities; pending review count. |
| Capture | One required natural-language text field; save immediately, optional contextual project/session only. |
| Review | Original revision alongside zero/multiple candidates, uncertainty and project clarification; approve/edit/reject. |
| Journal/detail | Raw notes remain discoverable even without extraction; approved activity views distinguish provenance. Search/filter by date, project, category and tags. |
| Projects | Create/edit/archive/reactivate and inspect associated records. |
| Sessions | Current state, pauses, linked records and recovery/idle review; no background tracking inferred from app usage. |
| Reports | Daily/weekly date scope, approved sources, preview and Markdown/JSON export. |
| Settings | Model import/status, notification/global disable, Live Alert privacy, working/quiet hours and export information. |

`ReportBuilder` queries approved, non-stale records for a defined local date range and snapshot. Produce activities, outputs, outcomes/evidence, decisions, blockers, next steps and source links. Show missing-duration counts; separate explicitly approximate time from exact confirmed totals. Session elapsed time is a separate metric. Never add it to activity durations or silently allocate it across linked activities. Flag overlapping/duplicated allocations for user review.

Every report section and claim carries source activity/revision IDs. An optional local prose pass receives only that approved snapshot; deterministic content/totals remain authoritative and a readable non-AI report always works. If a prose claim cannot be traced to supplied sources, omit it or require correction.

Export a Markdown report and a versioned JSON record/report snapshot preserving IDs, provenance and duration qualifiers. Use a local save dialog on desktop and Android's Storage Access Framework. Show the chosen filename/location, handle cancellation, disk-full and partial writes, and exclude model binaries/preferences not needed for portability. Exports may contain sensitive text, so no automatic shared-folder destination. Exports are not an automatic sync or a guaranteed restore/import feature.

## 8. Packaging and device boundaries

| Deliverable | Proposed build path after M0 | Distribution |
|---|---|---|
| CachyOS/Linux x86-64 | Compose desktop Gradle `run` during development; `createDistributable` for release app image | Archive the complete executable/runtime/native-library/assets directory. The launcher is a Linux executable; copying it alone is insufficient. |
| Android arm64-v8a | Android Gradle `assembleDebug` for the phone spike; signed release APK for regular use | Install the APK through ADB or Android's installer. Keep application ID/data migration and signing continuity where appropriate. |
| Optional Windows x86-64 | Build/package/test on Windows with `packageExe`/`packageMsi` | Separate installer/runtime/JNI DLL bundle. No claim that a Windows executable installs on Android. |

These are planned tasks, not commands already added for a desktop project. Compose packaging bundles a Java runtime; native installer formats normally require their corresponding host OS. CachyOS is the first desktop target, and Ubuntu portability needs a clean-machine test. [Desktop distributions](https://kotlinlang.org/docs/multiplatform/compose-native-distribution.html).

Use user-data locations rather than the installation folder: Android private app storage; Linux `$XDG_DATA_HOME/worklog` (or the standard fallback); Windows LocalAppData if that target is built. Each device owns its own SQLite database. Shared code does not synchronize PC/phone records. Keep migrations identical across those independent databases and document that cross-device record transfer/conflict resolution is outside this scope.

## 9. Privacy and deferred scope

All note interpretation and report generation are local. No analytics, raw-note logs, third-party tracking, remote prompts, network service, automatic collection or secret storage is introduced. Existing Android backup exclusions remain until a deliberate backup design exists. Audit native-runtime diagnostics so prompts and generated work text do not leak to logs.

Keep model files and exported records outside source control. No administrator credentials are needed for the review documents, device property checks, or normal application runtime.

Defer Notion, voice, cloud sync/accounts, team collaboration, automated email/calendar/Git collection and notification-driven background LLM work. Secondary reminders follow the session/Live Alert gates; they do not replace capture or become the product's main interface.


## Implemented MVP details

The selected KMP/Compose stack passed the Linux packaging and Android build spike. Android launches the shared application; original prototype classes remain for migration/regression coverage. Database version 2 retains the original tables and imports each legacy entry exactly once into raw revisions and approved legacy activities.

Activity descriptive fields use a serializable `ActivityData` JSON value inside the activity row, with explicit relational source/project/extraction IDs, indexed dates, and duration columns. Tags and session links are relational. The current shared journal filters its observed local snapshot in memory; the repository/database boundary can gain SQL search/FTS without changing capture or extraction. Capture timestamps are epoch milliseconds and displayed in the device's local timezone; a separate historical timezone snapshot is not yet stored.

Only exact source quotations (with deterministic original-casing normalization) support suggested facts. A verbatim title may receive deterministic source grounding. Explicit supported duration/date mentions are parsed in application code, then reviewed. Planned durations cannot become recorded time. Repeated approval of a source candidate is rejected. Raw-note revision changes mark existing activities stale and exclude them from reports until a new record is reviewed.

Session intervals record boot identity, monotonic and wall anchors, closure/checkpoint values, and interruption state. Linux uses `/proc/uptime` and boot ID; Android uses elapsed realtime and the public boot counter. Foreground checkpoints preserve known elapsed time, while unknown reboot gaps stay excluded. Links never allocate elapsed session time automatically.

Full-journal JSON export preserves original revisions and associations. It is a portable export, not an implemented restore/reconciliation system. Windows native bindings, hardware acceleration, a broad model-quality/thermal corpus, and unattended AI organisation are not validated by this MVP.


## Version3 UX extension

The additive schema and implemented screen hierarchy are documented in [UX upgrade](ux-upgrade.md). Managed work types and note-level context are separate from legacy category payloads; explicit capture selections precede inference. Durable extraction runs are processed by a platform-owned worker rather than a composable coroutine. Android uses a user-started bounded foreground service, while sessions retain their existing independent notification/clock path. In-app Insights replaces the export-oriented report UI. Local `.worklog` backup uses a consistent SQLite snapshot and checksummed attachment package; restore validates before confirmed transactional replacement.
