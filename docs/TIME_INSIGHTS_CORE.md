# Time Insights core

2026-11-27. Non-UI support for the remaining time charts. No database, repository, migration, dependency, notification or UI changes.

`JournalData.timeInsights(TimeInsightScope(from, to, project?, workItem?, workType?), nowMono, currentBoot)` returns:

- Independent timer milliseconds, manual-exact seconds and user-estimated seconds (`WorkTimeTotals`). These are not a combined productivity/time-worked score.
- Sparse chronological daily measurements and stable-ID project/task/work-type breakdowns. An absent date means no recorded time; it does not mean no work happened. The presentation layer can show empty calendar dates with that wording.
- Exact session/manual-time identifiers and the corresponding narrowed scope for each drill-down. Opening a timer from a day must retain the date scope because the same session may span several dates. These identifiers reference time records, not journal notes.
- Distinct unassigned, archived and missing-identity buckets. Null bucket IDs mean unassigned; a missing non-null ID remains its own bucket and is never reassigned. Existing `UNASSIGNED` / `UNLABELLED` filter values are supported.

The calculation reuses `reviewedIntervals` and `sessionTimeInRange`, including latest review/cutoff/exclusion, monotonic measured spans, current-boot growth and interrupted checkpoint rules. Only intersecting spans are split at actual local calendar midnights, including 23/25-hour DST days. It does not rescan all records for every day in a long requested range. Manual time uses its saved work date and excludes soft-deleted rows. Activity durations, session/activity links and session summary totals are deliberately not added, preventing a second copy of the same timer duration. Unknown note durations remain outside this time-only API; use the separate note/activity counts and unknown-duration summary beside charts.

Nine pure tests were added in `TimeInsightsTest`: independent sources/no activity double counting; millisecond midnight/range boundaries; spring and autumn DST; pause/review/exclusion/restore; open/paused/interrupted/old-boot intervals; archived/missing/unassigned identities; composable filters and drill-down consistency; sparse long/invalid ranges; stable ordering. Source code is complete; test execution is assigned to the originating session, which owns Gradle/ADB during the UI split. Do not treat this note as a passing test result until the retained build output confirms it.

```sh
./scripts/gradle.sh :shared:desktopTest --tests com.worklog.shared.TimeInsightsTest --console=plain --max-workers=2
```

UI integration remains with the UI/UX session. It should label each source, use sparse days appropriately, and open the returned time IDs/scopes. This core addition does not itself implement charts, a heatmap, a task timeline or new navigation.
