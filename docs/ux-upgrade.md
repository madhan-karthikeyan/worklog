# Worklog 0.3 — browsing and capture upgrade

The upgrade preserves the existing Kotlin Multiplatform application, local SQLite database, raw-note revisions, inference runtime and session/Live Alert implementation.

## Priority and screen hierarchy

Critical fixes came first: selected project/type persisted before AI; immediate raw saves; background processing, honest elapsed status, cancel/retry and later review. Android foreground work has a bounded runtime; long/interrupted work remains saved and retryable. No model output approves itself.

The five destinations are Home, Journal, Projects, Insights and Settings. Home has compact capture with optional context, today's explicit/estimated/unknown time, session controls, recent/pinned work, templates and follow-ups. Journal is the history browser with Day/Week/Calendar/List modes and composable filters. Projects opens a workstream's history, labels, outputs, outcomes, follow-ups and evidence. Insights presents deterministic counts/breakdowns and drills into filtered Journal records. Settings groups appearance, labels/templates, model, notifications/privacy, backup and diagnostics.

Projects describe ownership. A managed, optional work type describes the kind of work; additional free-form tags provide context. Defaults include Develop, Debug, Research, Learn, Testing, Code Review, Documentation, Planning, Meeting / Discussion, Analysis, Maintenance, Support, Administration and Other. Types can be renamed, recoloured, reordered, archived and restored without deleting history. A manually chosen type takes precedence over the model's category suggestion.

Existing raw notes without stored context are not silently assigned based on a previous timer selection. Their detail view now allows selecting capture context before organising. This avoids retroactively guessing which project an old note belonged to.

## Data changes and safety

Room version3 adds context, work types, activity metadata, templates, saved views, reflections and attachments. No existing raw text, legacy table, activity payload, date or UUID is replaced. Legacy categories receive managed type associations during one-time initialization. Archived work/types/projects remain recoverable through their filters; project deletion is limited to empty projects.

Unsupported AI fields are left empty with a visible warning. The supported remainder still passes the strict schema/source validator and explicit review. This improves partial-failure handling; it does not establish semantic accuracy or justify unattended approval.

Activity summaries distinguish explicit, estimated and unknown/uncertain duration. Session intervals are a separate metric; pauses and reboot uncertainty remain excluded. Session intervals are split at local midnight boundaries, using monotonic lengths. A clock change is interpreted against the interval's original wall-time anchor, not used to invent additional elapsed time. Activity timestamps are labelled as recorded/added times, not inferred work-start times. Linked sessions do not automatically populate activity duration.

## Local evidence and backup

Evidence links open only when requested. Files selected by the user are copied into private local attachment storage; individual attachments are limited to50 MiB. Android grants a temporary file URI only for the selected attachment when opening it in another app. Worklog never crawls links or uploads evidence. Confidential employer information must be recorded only in accordance with employer policy.

Deleting an attachment, its activity or its raw note removes the unreferenced private file after the database commit. Replacement restore cleans up displaced files; a failed import association also removes its newly copied file. Cleanup checks current references and managed storage boundaries. File cleanup failures explicitly report that records were updated; they do not claim the file was removed. Crash-time orphan scanning and storage-usage management are part of the queued capture-first additions.

There are no JSON export controls or raw Markdown reports in ordinary UI. An optional `.worklog` backup is a versioned ZIP package containing a consistent SQLite snapshot and its attachments. Model weights are excluded. The user chooses the destination via Android's document picker or the Linux file chooser. Backups contain private journal content and are not encrypted by Worklog; protect the chosen location. No automatic upload or backup schedule exists.

The current archive limits are1 GiB total,256 MiB database and2,000 attachments. Restore checks entry names/duplicates, sizes, database and attachment checksums, SQLite integrity/foreign keys, Room schema and note hashes. Validation happens in staging before confirmation. Replacement is one database transaction; failed validation does not clear current records. Stop work sessions and finish/cancel queued AI processing before restoring. Restored ongoing sessions are marked interrupted; unknown gaps are excluded. Model and device notification configuration stay on the receiving device. Separate installations remain independent; backup is not sync or conflict reconciliation.

## Verification and remaining work

See [verification](verification.md) and the active [handoff](UPGRADE_HANDOFF.md) for executed results. The UX is implemented incrementally; the existence of a control is not evidence of a manually verified device flow. Broad AI quality/thermal testing, full accessibility/large-font review, stress testing very large journals and a complete Android/Linux file-picker test matrix remain open. Session-derived activity allocation and manual session-history editing are not offered; existing separation of time remains intact. Secondary reminders, cloud sync and surveillance features were not added.

The next user specification, [next_addition.md](next_addition.md), is queued in the [roadmap](roadmap.md). Its raw-note attachments/Android share capture, WorkItems/manual time, storage usage and Android widgets/shortcuts are later phases, not features claimed by this delivery.

Calendar/list browsing and favourites adapt established patterns from [Toggl's calendar](https://support.toggl.com/en-us/article/tracking-time-in-the-calendar-view-1fftm9r/), [favourites](https://support.toggl.com/en-us/article/favorites-lmebfy/), and [Clockify's categorisation](https://clockify.me/help/track-time-and-expenses/categorizing-time-entries). Android processing follows the official [short-service requirements](https://developer.android.com/about/versions/14/changes/fgs-types-required#short-service); the150-second Worklog timeout leaves room to stop before the platform deadline.
