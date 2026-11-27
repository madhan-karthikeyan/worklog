# Session review and recovery — 0.6

Session reviews add context and corrections to measured timers while preserving the original session and interval records. They work offline without AI. Timer time, manual exact duration, estimates and activity durations remain separate.

## Using session review

Stopping a timer from Home opens Session detail. Existing timers can also be opened from Time entries or their work-item history. Stopping through a notification keeps its existing behaviour; review is available later in Time entries.

- Add an optional session summary and save it. Add journal note explicitly copies the current summary into a separate capture draft, retaining project, work item and work type while preserving any unfinished quick note. It does not automatically save a note or invoke AI.
- Correct an earlier end time using a local date and HH:mm[:ss]. Preview shows the included measured duration. Only recorded spans before the cutoff count; paused spans and uncertain gaps remain excluded. The cutoff cannot extend the original session or be in the future.
- Exclude an accidental timer with confirmation. The timer stops contributing to time-entry totals, while its measured intervals and related notes remain. Restore recorded time reverses exclusion/cutoff through another review record.
- Session review history retains prior summaries, cutoffs, exclusions and restorations. Original measured timing is retained even after a correction.

An earlier-end correction can reduce timer time. Additional time must be recorded as a separate manual exact or estimated entry. The app does not infer missing time, detect manual/timer overlap or silently rewrite activity durations.

## Interrupted sessions

A detected boot/clock interruption offers Resume from now, Stop with recorded time, Choose an earlier end, or confirmed Stop & exclude. Resuming begins a new measured interval. Stopping preserves known intervals without filling the unknown gap. Invalid/stale recovery requests leave the session unchanged transactionally.

An ongoing same-boot timer continues across app backgrounding; this is not a measurement of whether the user was actively working. Interruption recovery does not detect every idle period or process death. Users review accidental long timers themselves.

## Data and date handling

Room migration 5→6 adds only `session_reviews` and its unique session/sequence index. Review rows are append-only state revisions, linked to an existing ended session. Original timer rows/intervals are not modified by completed-session edits. The most recent sequence controls included time. Stale concurrent changes are rejected.

All time-entry summaries use the same reviewed-interval calculation. Local midnight splits, paused gaps and boot checkpoints retain their existing semantics. Local end-time parsing rejects invalid, skipped or repeated DST times rather than guessing an offset. Detected clock jumps can make wall-time trimming ambiguous; keep original timing or exclude the timer and add a manual duration in that case.

Local `.worklog` backups include review history, validate relationships/versions and accept supported database schemas 3–6. Model weights remain excluded. No network or notification permission changes are required.

See [verification](verification.md) for executed tests and device status. Richer task timelines, time charts and Android capture shortcuts remain tracked in [roadmap](roadmap.md).
