# Work items and time entries — 0.5/0.6

Work items are optional pieces of work under a project or on their own. They collect notes, evidence and time across days. Projects remain broad workstreams; work types describe the kind of work. The existing Home, Journal, Projects, Insights and Settings navigation is retained.

## What is implemented

- Open Projects → Work items to create, search or filter items. Each has a title, optional description/project/due date/next step, status, pin and archive controls. Archiving preserves history. Deletion is limited to items without notes, drafts, sessions or manual-time history. A project with work items cannot be deleted.
- Home has an optional work-item capture choice and inline creation. Task detail → Add note creates a separate persistent draft, preserving an unfinished Home note. Saving requires no AI or structured activity approval. Journal filters/search include work items.
- Start a timer from Home or a task. Pause/resume/stop preserve its original project, task and work type. Switch work explicitly stops the current timer and starts another in one database transaction. Invalid or stale switches leave the existing session intact. Concurrent starts cannot create overlapping timers.
- Add time records a positive whole-minute duration for a date up to today. Manual exact duration and user estimates are distinct. Entries may be unassigned or linked to a matching project/task/work type. Changes and removals retain before/after history; removed entries stop contributing to totals. Live entries expose their edit history.
- Home, day Journal, project/task details and Insights show timer, manual exact and estimated totals separately. Time entries can be browsed by date, project and task. Unknown note duration is never filled from timestamps. Activity durations are displayed separately and never added to these time-entry totals.
- All functions work locally without a model. Explicit tasks prevent AI from assigning an unrelated project, including for standalone tasks. AI task suggestions are not enabled.

- Timer review/correction, stop summaries and interrupted-session options are implemented in 0.6; see [session review and recovery](session-review.md). A correction only reduces recorded time; missing time requires a manual entry.

## Data and calculation boundaries

Room migration 4→5 adds `work_items`, `manual_time` and `manual_time_edits`, plus nullable task references on note context, drafts and sessions and a nullable session work type. Existing rows retain their IDs and original columns; there is no destructive fallback. Android and Linux register the same migration. Backups include the new tables and still accept supported older schemas. Schema 6 additionally stores append-only session reviews; their latest cutoff/exclusion applies to timer totals without rewriting original intervals.

An activity inherits a note's task only when its project matches that note's context. Activities do not yet have an independently editable task association. No existing activity is silently moved between projects.

Timer totals sum session intervals once, splitting at local midnight and excluding paused/reboot-unknown gaps. Links between activities and sessions do not add another copy of the time. Monotonic clocks measure active spans; UI ticks display elapsed time without writing every second. Interrupted intervals close at their known checkpoint before resumption. No paused-time overcount was reproduced in the previous version; this is recovery hardening.

Manual time belongs to its explicitly selected ISO work date. Each entry must fit that local day's length. The app cannot determine whether separately entered manual time overlaps a timer; it keeps their sources separate and does not invent a combined authoritative total.

## Remaining work

- Interactive daily/task/project/type time charts and heatmap, with preserved-filter drill-down.
- Richer interleaved task history and bulk organisation.
- A removed-manual-entry history/recovery browser; retained removal history is currently in the database and backup.
- Wider real-device lifecycle, timezone/DST, accessibility and long-history tests. Existing tests cover midnight splitting, source separation, migration, atomic switching, interruption checkpoints and explicit AI context.

See [verification](verification.md) for executed checks and [handoff](UPGRADE_HANDOFF.md) for current work. These remaining items mean the complete capture-first redesign is still unfinished.
