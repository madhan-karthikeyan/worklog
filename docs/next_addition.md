# Implementation status (2026-11-27; post-release phone fixes)

This specification is tracked against the existing Worklog 1.0.0 codebase; it is not a request to restart or replace the stack. Save-first local capture, background local organisation, Android share intake, local attachments, projects/work items, timer/manual time provenance, work-type and tag filters, in-app Insights, local backup/restore, and OnePlus notification fallback are implemented. Current build/device evidence and known gaps are in [UPGRADE_HANDOFF.md](UPGRADE_HANDOFF.md).

Data-analyst defaults now include generic tags (`bug`, `meeting`, `research`, `testing`) and domain tags (`sql`, `python`, `data-quality`, `dashboard`, `etl`, `visualization`), plus both general templates and data-cleaning/SQL/analysis/dashboard templates. The seed-and-reset demonstration does not create `demo-` tags.

The current untagged phone build also removes the session requirement for note capture, keeps task association through task timers and note capture, isolates queue elapsed updates, caps Insights daily previews, and adds Work/Demo profiles backed by separate local databases. Profile switching carries tags, work types and templates between databases; active timers block switching. The existing Work database remains in place. See `PRODUCT_AUDIT_2026-11-27.md` and `UPGRADE_HANDOFF.md` for test and device-verification details. These changes have not been published as a GitHub release.

The home-screen widget, launcher shortcuts, direct notification text capture and optional voice/OCR remain follow-up work. Profile lifecycle needs automated tests for add/edit/delete and cross-profile migration; profile switching and note isolation were manually verified on the OnePlus. AI progress notifications, external share variants and Live Alert rendering need focused device checks. The note-detail navigation checks and full Android UI sweep remain to be resolved/documented before claiming complete device verification.

---

# Worklog — Practical Product Redesign and Capture-First Architecture

> **Use this as the next follow-up prompt in the existing Antigravity conversation/project.** The current Android app is already implemented and has Home, Journal, Projects, Insights, Settings, local GGUF model support, work sessions, and OnePlus Live Alert settings. Inspect and evolve the existing codebase. Do not restart the app, change frameworks, or discard working functionality.

## Product direction

Redesign Worklog as a **capture-first personal work-memory system**.

The core promise:

> Capture anything in seconds. Worklog saves it immediately, organises it quietly, and makes it easy to find, understand, and measure later.

It should feel easier than Notion for everyday work logging. I should not have to create a dated page, select a database, fill properties, choose folders, or organise files before saving a thought.

This is a personal professional journal for years of use. It is not an employee-monitoring system, a social productivity app, a billing platform, or a full project-management suite.

Before coding, inspect the current implementation and report which requirements already exist, which are incomplete, and which require schema migrations. Then implement the plan in stages, preserving existing user data.

---

# 1. Fundamental design decision: save first, organise second

The local LLM must **never be a prerequisite for saving a note**.

The current screenshots show notes with "Retry available" and Insights reporting zero approved activities despite notes existing. The app is making successful AI organisation feel like the condition for a note to become useful. Fix this at the product and data-model level.

## Required capture pipeline

1. User writes or shares content into Worklog.
2. Worklog immediately saves the original capture and its timestamp locally.
3. The note immediately appears in the Journal and search.
4. If automatic organisation is enabled and the local model is available, the app queues extraction.
5. The model proposes structured metadata.
6. Application code validates the proposal.
7. The user can accept or edit the suggestions. Obvious, high-confidence suggestions may be applied according to user preference, but never overwrite explicit user choices.
8. The note remains usable even if inference fails, the model is disabled, or the phone is offline.

The raw note is already a valid journal record. It must not wait for approval to count as a note, appear in the day timeline, or be searchable.

Use clear processing states such as:

- Saved
- Waiting to organise
- Organised
- Needs review
- Could not organise

Do not leave notes in a vague permanent "Retry available" state. Provide an understandable reason and an explicit retry action. Avoid endless automatic retries.

## What the local model may suggest

- Short title.
- Concise summary.
- Work type.
- Optional tags.
- Candidate project.
- Candidate work item.
- Deliverable/output.
- Outcome or result.
- Decision.
- Blocker.
- Next step.

## What the local model must not control

- Whether the note is saved.
- Note IDs or timestamps.
- Attachment file storage.
- Database relationships without validation.
- Exact duration or time calculations.
- Whether a task is complete.
- Whether a result is factually verified.
- Silent reassignment of an explicitly selected project, task, label, or tag.

Never infer a duration from the time between notes. Never turn a vague statement into a quantified achievement.

Use the local model as an assistant, not as the database or source of truth. If a small model is uncertain, leave a field blank or ask the user later.

---

# 2. The fastest capture experience: capture from anywhere

This is the highest-priority convenience feature. The most common interaction should take seconds and require no navigation through several screens.

## A. Universal quick capture

Provide a quick-capture entry point from Home and a global action available from the other screens.

The capture composer should contain:

- A large but compact text field.
- An optional attachment action.
- Optional project chip.
- Optional work-item chip.
- Optional work-type chip.
- A save action.

Only the text/content is required. All other metadata is optional.

After save:
- Persist locally immediately.
- Clear the composer only after persistence succeeds.
- Show a concise confirmation.
- Provide an undo action where practical.
- Do not keep the user waiting for model inference.

Make the capture composer expand when focused, not permanently occupy most of the Home screen.

## B. Android Share to Worklog

Implement Worklog as an Android Sharesheet target.

I should be able to share content from:
- Chrome or another browser.
- PDF readers.
- Gallery and Photos.
- Files / file managers.
- Email or messaging apps, when the source app permits sharing.
- Other applications that share text, links, images, or files.

Examples:
- Share a web page to Worklog: preserve the URL, page title if available, selected text if supplied, and source metadata.
- Share a PDF: attach the document and optionally include the shared title/text.
- Share an image: attach the image and let me add a short explanation.
- Share plain text: open a prefilled capture composer.

The share target should not require a project or label before saving. Use an Android-native share intent / Sharesheet integration rather than a clipboard polling workaround.

## C. Home-screen widget and app shortcuts

Provide a compact Android widget with:
- Quick note.
- Start/resume timer.
- Optionally attach/capture a photo.

Also provide app shortcuts for:
- Quick capture.
- Start timer.
- Open active session.

The widget and shortcuts should launch directly into the relevant action, not merely open the Home screen.

## D. Notification quick capture

Retain the existing Worklog notification/Live Alert implementation. Where supported, allow a direct text-capture action from the notification. Save the supplied text immediately and organise it later.

## E. Voice capture

Treat voice as a useful later addition, not a blocker for this redesign.

The first version may use Android keyboard speech input. Later, add an explicit voice-note action with local transcription if a reliable on-device implementation is available. Do not continuously record or listen in the background.

---

# 3. Attach images, screenshots, and documents to notes

This is a core feature, not an optional afterthought.

A work note should support zero or more attachments. Examples:

- Photo of a whiteboard or notebook.
- Screenshot of a bug, terminal output, or dashboard.
- PDF specification or research paper.
- Spreadsheet or CSV.
- Text/Markdown file.
- Document or presentation.
- Reference URL or GitHub issue/commit/PR link.

## Capture UI

Add a clear attachment button to the quick-capture composer. Tapping it should offer appropriate actions:

- Take photo.
- Choose image(s).
- Choose document/file(s).
- Paste/add a link.
- Later: scan a document or attach a voice note.

Show selected attachments as compact previews/chips before saving. Allow removing an attachment before saving and adding a caption afterwards.

## In-app attachment experience

- Images: thumbnail, full-screen viewer, zoom, and optional caption.
- PDFs: in-app preview where practical; otherwise a safe open-with action.
- Other documents: show filename, type, size, and open/share action using a suitable installed app.
- Links: show the URL/domain and optional title; open externally.
- Allow multiple attachments on a note.
- Allow attachments to be associated with a project or work item when useful.
- Show attachment thumbnails in the Journal entry and activity detail view.

## Storage and privacy

Use Android's system Photo Picker for images/media and Storage Access Framework for documents. Request access only to user-selected content; do not request broad storage access without a strong reason.

For reliable offline access, import/copy selected files into Worklog-managed persistent storage by default. Store metadata and paths/IDs in the database, not the binary contents in SQLite.

Maintain:
- Original filename.
- MIME type.
- File size.
- Date added.
- Local storage identifier.
- Optional caption.
- Hash/checksum for integrity where practical.
- Thumbnail/cache path where appropriate.

Do not silently modify original attachments. Generate separate thumbnails/previews.

Warn about unusually large files and storage usage. Do not silently discard an attachment when an import fails; report the failure and let the user retry.

Provide a user-controlled local backup/restore process that includes attachments as well as database records. Validate a backup before restore and warn before replacing current data.

Do not upload attachments to cloud storage. Do not automatically OCR or inspect confidential documents. Any future local OCR/search indexing must be optional and transparent.

---

# 4. Use a simple but expressive work model

The app currently has Projects, notes, labels, and sessions, but it needs a clear structure for tracking time against specific work.

Use these distinct concepts:

## A. Project

A broad workstream or responsibility.

Examples:
- Job Prep
- Data Platform
- Internal Research
- Product Development

A note or work item may be unassigned. Do not force every record into a project.

## B. Work item (task)

An optional, specific unit of work that may span multiple sessions and notes.

Examples:
- Learn Pandas groupby and window operations.
- Investigate API pagination bug.
- Build energy-data ingestion pipeline.
- Prepare weekly research report.

A work item may belong to a project, but it can also be standalone.

Keep task management lightweight:
- Not started.
- In progress.
- Blocked.
- Done.

Allow a brief description, optional due date, and optional next step. Do not add complex dependencies, subtasks, kanban workflows, priorities, estimates, or team features unless there is a demonstrated need.

The most important purpose of a work item is to accumulate notes, evidence, and time across multiple days.

## C. Journal note / work log entry

An individual captured record of something that happened, was learned, decided, investigated, or completed.

It should preserve:
- Original raw content.
- Created timestamp.
- Optional structured title and summary.
- Optional project and work item.
- Optional work type and tags.
- Optional outputs, outcomes, decisions, blockers, and next steps.
- Optional attachments and source URL.
- AI extraction status and edit history.

A note can exist without a project, work item, work type, or duration.

## D. Time entry / work session

A measured or manually entered period of time spent on a project or work item.

Keep this separate from notes. Multiple time entries may be associated with one work item. A note may also be associated with one or more sessions.

This separation is essential for accurate graphs.

---

# 5. Practical time tracking: reliable time per task

I want to know how much time I spent on each task, project, and type of work during a day, week, month, or custom period.

Build a time-tracking flow that works with real interruptions and task switching.

## A. Timer workflow

- Start a session from Home, a project, or a work-item detail screen.
- Select a project and optional work item.
- Allow a session to start without either.
- Show the active timer in Home and the OnePlus Live Alert/ongoing notification.
- Allow pause, resume, stop, and switch task.
- Allow a short optional session note at stop time.
- Prevent multiple simultaneous active timers unless a later design explicitly supports them.
- Persist state so app backgrounding or process recreation does not lose the session.
- Calculate duration from reliable timestamps; do not depend on frequent UI timer ticks.

When switching work items, close or pause the current session explicitly before starting the next one. Never silently change the project of an already-running session.

## B. Forgot to start the timer

Provide a quick manual time-entry flow:

- Select project or work item.
- Enter duration, or start/end time.
- Optionally add a note.
- Mark it as manually entered.

This is important because real people forget timers. Do not make the journal useless because a timer was not started.

## C. Time provenance

Every duration must have a source:

- Timer-tracked.
- Manually entered exact duration.
- User-estimated duration.
- Unknown.

Do not infer duration from note timestamps, session elapsed time, or AI interpretation.

Paused time must not count as active time. Prevent accidental double counting when a note is linked to a session. If a session supplies an activity's duration, record the relationship and count it once.

Reports must distinguish tracked time from manually entered or estimated time. Unknown duration must remain unknown, not zero.

## D. Session recovery

On app launch, check for an interrupted/active session. Show a clear recovery action:
- Resume.
- Stop at current time.
- Edit end time.
- Discard with confirmation.

Do not silently fabricate a long session if the device was off or the app was killed.

---

# 6. Work types and tags

Keep work type separate from project and task.

## Primary work type

One optional primary work type per journal entry:

- Develop
- Debug
- Research
- Learn
- Testing
- Code Review
- Meeting / Discussion
- Planning
- Documentation / Writing
- Analysis
- Maintenance
- Support
- Administration
- Other

Allow custom work types, ordering, icons, and restrained colours.

## Additional tags

Allow multiple user-defined tags such as:
- Python
- SQL
- Backend
- Performance
- Experiment
- Customer issue
- Learning
- Blocked

The local model may suggest labels and tags. Suggestions must be editable, and explicit manual selections always win. Keep labels optional.

Use work types and tags to power filters and insights.

---

# 7. Redesigned main screens

Keep the existing bottom navigation where practical, but refine each screen around real work behaviour.

## A. Home — today and capture

Suggested order:

1. Compact date and daily summary.
2. Active timer card, if running.
3. Quick-capture composer.
4. Recent work / recently used work items.
5. Today's timeline.
6. Optional unresolved blockers / next steps.

Daily summary should distinguish:
- Number of notes.
- Number of organised work entries.
- Tracked duration.
- Manually entered/estimated duration.
- Unknown duration count.

Do not show "0 approved activities" as the only measure of a day when raw notes already exist.

Quick capture should remain the most prominent action. The user should not have to open Projects before recording a note.

## B. Journal — searchable work memory

Provide:
- Day view.
- Week view.
- Calendar.
- All entries / timeline.
- Unorganised inbox.

Group entries by date and time. Show a compact card with:
- Title or first line.
- Project and work item, if assigned.
- Work type and tags.
- Time.
- Attachment preview/icon.
- Organising state.

Tapping opens the full detail screen with raw note, structured content, attachments, time entries, and edit history.

Add fast filters:
- Project.
- Work item.
- Work type.
- Tag.
- Date range.
- Has attachments.
- Unorganised / needs review.
- Has blocker.
- Pinned.

Search should include raw text, titles, summaries, project/task names, tags, filenames, and source URLs. Extracted document text/OCR search can be a later optional feature.

## C. Projects

Each project should show:
- Description and status.
- Total notes and work items.
- Time tracked in the selected period.
- Recently active date.
- Work-type breakdown.
- Recent timeline.
- Attachments/evidence.
- Open blockers and next steps.

Opening a project should make it easy to browse all its work items and notes chronologically.

## D. Work item detail

This screen is essential for cumulative task history.

Show:
- Task title and status.
- Project.
- Total timer-tracked duration.
- Manual/estimated duration separately.
- Start/end dates.
- Timeline of linked notes and sessions.
- Work-type and tag breakdown.
- Attachments/evidence.
- Outcomes, blockers, decisions, and next steps.
- Start/resume timer action.
- Add note action.
- Add manual time action.

The time total must be calculated from valid associated time entries, with no double counting.

## E. Insights — real graphs, not a formatted text report

Build charts with date-range controls:
- Today.
- Yesterday.
- Last 7 days.
- This week.
- Last 30 days.
- This month.
- Custom range.

Provide project and work-type filters.

Required visualisations:

1. **Daily time chart:** tracked time by day.
2. **Task breakdown:** time spent on each work item in the selected period.
3. **Project breakdown:** time by project.
4. **Work-type breakdown:** time spent developing, debugging, researching, learning, testing, etc.
5. **Activity trend:** number of notes/activities by day.
6. **Calendar heatmap:** days with recorded work, with intensity based on actual tracked time or activity count and a clear legend.

Allow switching between bar, stacked bar, or other suitable chart types where useful. Avoid 3D charts and decorative charts without a question they answer.

Every chart must be tappable:
- Tap a day to open that day's Journal.
- Tap a project to open its project detail.
- Tap a task to open its work-item detail.
- Tap a work type to filter the Journal.

Show metrics with labels that distinguish timer-tracked, manual exact, and estimated time. Never add unknown time to totals or display unknown duration as zero work.

Reports are browsed inside Worklog. Do not bring back a JSON export button. Do not display raw Markdown as the report UI.

---

# 8. Attachments as evidence, not just files

A note may contain evidence that will be useful months or years later.

Support:
- Images and screenshots.
- PDFs and documents.
- Spreadsheets and CSVs.
- Links to articles, repositories, issues, pull requests, and tickets.

Each attachment can have:
- Caption.
- Type.
- Source.
- Date added.
- Related project/work item.
- Optional pin/favourite.

A project or work-item detail screen should have an Evidence section. The Journal should show attachment previews so I can recognise a record without opening it.

Do not build a complicated document-management system. The goal is to keep useful context connected to the work entry.

---

# 9. Daily and weekly review

Add optional review tools that help maintain accurate work history.

## Daily wrap-up

A compact end-of-day view can show:
- Notes captured today.
- Items not yet organised.
- Work items with recorded time.
- Open blockers and next steps.
- A short optional reflection:
  - Main accomplishment.
  - What I learned.
  - What remains blocked.
  - What to continue tomorrow.

Do not force a review every day.

## Weekly review

Show:
- Work by project.
- Work by work type.
- Task time breakdown.
- Major outputs and outcomes.
- Unresolved blockers.
- Items with no next step.
- A place to add missing context.

The local model may draft a narrative from stored records, but the user must be able to verify and edit it. Do not invent achievements or fill missing dates/durations.

---

# 10. Practical details that reduce friction

Implement these convenience features:

- **Continue recent work:** restart a previous work item as a new session without altering old history.
- **Recent project/task suggestions:** use recent selections as suggestions, not forced defaults.
- **Pinned work items:** fast access to ongoing tasks.
- **Templates:** optional lightweight templates for debugging, research, learning, meetings, development updates, and daily wrap-up.
- **Undo:** after saving, deleting, or changing a label/project when safe.
- **Duplicate as new note:** reuse a structure without overwriting the original.
- **Bulk organisation:** select multiple unorganised notes and assign a project or work type together.
- **Saved filters:** pin common views such as "Current project", "Unorganised", or "This week's debugging".
- **Attachment from share sheet:** preserve source URL/title where available.
- **Fast project/task creation:** create a missing item inline without abandoning the capture.
- **Draft recovery:** restore unsaved text after accidental navigation or process recreation where feasible.

Do not add streaks, productivity scores, employee surveillance, automatic screenshots, GPS tracking, or social leaderboards.

---

# 11. Local AI execution strategy

Keep local inference optional and modular.

Suggested processing behaviour:
- Save note first.
- If automatic organisation is enabled and the model is loaded, queue extraction.
- Prefer processing while Worklog is in the foreground initially.
- Persist queued work so it can resume later.
- Do not repeatedly load/unload the model for every keystroke.
- Do not run the model continuously in the background.
- Do not block timer controls or note browsing during inference.
- Give the user a manual "Organise now" action.
- Permit batch organisation of multiple notes.
- Keep the raw capture even when the model fails.

Use schema validation and conservative extraction. If model output is malformed, retry once at most and then leave the note unorganised with a clear error. Do not silently create partial database relationships.

The current Qwen GGUF model may be used as a starting point, but benchmark actual extraction quality, latency, memory, and battery use on the OnePlus 11R. Do not assume that a larger model will necessarily be more practical on mobile.

---

# 12. Privacy, storage, and backup

- No account required.
- No network permission unless a future explicitly requested feature requires it.
- No remote inference.
- Attachments remain local.
- Do not expose note contents on lock-screen notifications by default.
- Do not upload or sync personal work records.
- Provide local backup and restore including the database and attachments.
- Include model files only by explicit user choice; avoid duplicating multi-gigabyte model files in every backup.
- Validate backup archives and warn before destructive restore.
- Show storage usage for attachments and model files.
- Provide deletion controls for notes, attachments, projects, and work items with safe confirmation and cleanup of orphaned files.

Be clear that Android app data and imported attachments can be lost if the app is uninstalled without a backup. Do not imply that local-only storage is automatically a backup.

---

# 13. Suggested updated data model

Inspect the existing schema and reuse existing tables/fields where possible. The conceptual model should support:

- **Project**: broad workstream.
- **WorkItem**: optional persistent task belonging to a project.
- **CaptureNote**: original raw text/shared content, timestamp, source metadata, processing state, revisions.
- **ActivityRecord**: optional structured work entry derived from a note, with title, summary, work type, tags, outcomes, decisions, blockers, next steps.
- **TimeEntry / WorkSession**: start, end, paused segments, duration source, project/work-item links, notes.
- **Attachment**: local path/ID, filename, MIME type, size, hash, caption, thumbnail, linked note/project/work item.
- **WorkType**: managed primary classification.
- **Tag**: user-defined additional classification.
- Join tables for many-to-many tags and record/attachment relationships where needed.
- **Template**: reusable optional capture structure.
- **DailyReflection**: optional day-level reflection.
- **SavedView**: optional saved filter configuration.

Preserve provenance between a raw note and any structured record produced from it. Do not delete the raw note after AI extraction. Support one note producing more than one activity only when the user accepts a proposed split.

Add migrations and tests. Do not reset an existing database.

---

# 14. Implementation phases

## Phase 1 — Make capture dependable and fast

1. Save raw notes immediately, independent of AI.
2. Make unorganised notes fully visible and searchable.
3. Fix confusing retry/approval states.
4. Implement attachment selection for photos and documents.
5. Implement in-app image/PDF/file detail and previews.
6. Implement Android Share to Worklog for text, URLs, images, and files.
7. Improve quick-capture UI and draft recovery.

## Phase 2 — Make time tracking genuinely useful

1. Introduce the optional WorkItem/task model.
2. Attach sessions to project/work item.
3. Add start/pause/resume/stop/switch task flows.
4. Add manual retroactive time entry.
5. Preserve duration provenance and prevent double counting.
6. Add session recovery after process/device interruption.
7. Show cumulative time in work-item and project detail.

## Phase 3 — Make work history easy to browse

1. Improve Journal day/week/calendar/list views.
2. Add work-type and tag management.
3. Add project and work-item timelines.
4. Add attachment/evidence sections.
5. Add recent work, pinned items, and saved filters.
6. Add templates and bulk organisation.

## Phase 4 — Make insights answer real questions

1. Daily time chart.
2. Task/time breakdown.
3. Project/time breakdown.
4. Work-type breakdown.
5. Activity trend and heatmap.
6. Custom date range and filters.
7. Chart-to-Journal drill-down.
8. Daily wrap-up and weekly review.

## Phase 5 — Android convenience

1. Home-screen widget.
2. App shortcuts.
3. Notification quick capture.
4. Refine OnePlus Live Alert integration with timer controls.
5. Optional voice capture.

Keep the existing desktop target and Android APK target working. Do not let desktop parity delay Android-specific capture improvements.

---

# 15. Acceptance criteria

The redesign is complete when:

- I can save a note in one action without project, task, label, duration, or AI approval.
- A failed or unavailable local model never loses a note or hides it from the Journal.
- I can share text, a web link, an image, and a PDF from another Android app directly to Worklog.
- I can take/select an image or select a document and attach it to a note.
- Attachments remain accessible offline after being imported.
- I can see images and open PDFs/files from the note detail view.
- I can create an optional work item under a project.
- I can start, pause, resume, stop, and switch a timer against a work item.
- I can manually add time when I forgot to run the timer.
- I can see cumulative tracked time for a task and project.
- I can view task, project, and work-type graphs for day, week, month, and custom periods.
- I can tap graph elements to open the underlying Journal records.
- Timer time, manual duration, estimated duration, and unknown duration are clearly distinguished.
- No time is inferred by the LLM.
- No session or duration is double-counted.
- The app remains useful offline and when the local model is disabled.
- Existing notes, projects, sessions, and attachments are preserved through migrations.
- Existing OnePlus Live Alerts continue to function.

Add automated tests for database migration, attachment import/failure, share-intent parsing, AI failure handling, time-entry arithmetic, pause/resume, date range boundaries, chart aggregation, and double-count prevention. Manually test the full Android flows on the actual OnePlus 11R.

---

# 16. Review and execution instructions

First inspect the existing code and identify what is already implemented. Then present:

1. A concise proposed screen/navigation structure.
2. The updated capture flow from external share to saved note.
3. The attachment storage and preview approach.
4. The Project → WorkItem → Note/Activity → TimeEntry relationships.
5. How time totals will be calculated without double counting.
6. The graph list and drill-down behaviour.
7. Required schema migrations and risks.
8. A staged implementation plan.

After that, implement Phase 1 first and test it before proceeding. Do not rebuild unrelated working screens or change the technology stack. Keep the UI visually consistent with the current Worklog dark theme while improving spacing, density, and interaction design.

The test for every feature is simple:

**Does it make recording real work faster, preserving useful context easier, or understanding my work history more accurate?**

If not, do not add it.
