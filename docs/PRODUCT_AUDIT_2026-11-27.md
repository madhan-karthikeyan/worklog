# Worklog product audit — 27 November 2026

## Scope and confidence

This is a source-based audit of the current shared Compose UI, Android entry points, repository logic, AI organisation flow, time aggregation and the existing verification notes. It is not a complete hands-on usability study. The connected OnePlus was used to confirm the current navbar appearance after the visual adjustment; the full capture/share, work-item timing, accessibility and long-history flows were not re-run as part of this audit. Each finding below is identified as code-verified or requiring runtime confirmation.

## Overall assessment

Worklog has a strong privacy and data-integrity base: raw notes persist separately from suggestions, extraction has source-quote validation, time sources are separated, sessions use interval records, and the journal can display unorganised notes. The main weakness is the distance between that architecture and the simplest everyday workflows. In particular, capture is gated on a work session, and work-item timers are not consistently linked to their work item. These should be fixed before adding more features.

## Highest-priority findings

### P0 — Quick capture and share intake are gated on an active session — code verified

`captureReady` requires `captureSession != null`; Home only composes its note editor when a capture session exists; the quick-capture/share-request handler rejects incoming drafts without one. A user who only wants to save a thought must start a timer first. This also undermines Android Sharesheet intake, because a shared draft reaches the same session guard. See [`WorklogUi.kt`](../shared/src/commonMain/kotlin/com/worklog/shared/WorklogUi.kt#L88) and [`HomeScreen.kt`](../shared/src/commonMain/kotlin/com/worklog/shared/HomeScreen.kt#L33).

**Status: fixed and verified.** The Home composer is available without an active session, the share/shortcut request handler opens its draft without a timer, and the repository accepts a session-free capture. A regression test checks raw text persistence with no session or metadata. The OnePlus accessibility tree confirmed Quick capture and Save note are visible next to the independent Start session action. External Android share payload variants still need a separate manual end-to-end pass.

### P0 — Work-item timers and notes can lose their work-item association — code verified

The Work Item screen's timer callback calls `beginSession(project, type)` without the selected item ID. The capture path then explicitly writes `workItemId = null` whenever it captures against a session. As a result, starting a timer from a task may track only project time, and notes made during the session may not appear in that task's history. See [`WorklogUi.kt`](../shared/src/commonMain/kotlin/com/worklog/shared/WorklogUi.kt#L280) and [`CaptureRepository.kt`](../shared/src/commonMain/kotlin/com/worklog/shared/CaptureRepository.kt#L45).

**Status: fixed in repository/UI paths and covered by tests.** Starting a timer from Work Item Detail now passes the selected item ID, task-context capture is prefilled, and a session-linked capture retains its work-item ID. A regression test verifies task, note and session IDs agree. Manual time already accepted the task ID. Full interactive task timer switching still needs a device walkthrough.

### P1 — Home hierarchy makes the timer compete with capture — code verified

The session controls are composed before the capture area, and the capture area disappears when there is no session. On a phone this makes the timer the first and largest interaction even though recording a note is the product's most common action. Home also includes queue status, daily totals, recent work items, recent notes, work tools and pinned content in one long scroll.

**Status: partially fixed.** The composer is now present without a session and precedes session controls while no session runs. An active-session control remains accessible on Home. The long lower Home content has not yet been shortened.

### P1 — AI safety is stronger than its perceived usefulness — code verified; quality needs broader measurement

The compact organiser intentionally asks for literal phrases and validates them against the raw note. This protects against invented claims, but it limits useful paraphrased titles and polished summaries; the result can feel like copied fragments rather than intelligent organisation. The prompt supports managed work types and project context, while project suggestions remain model guesses when no project is explicitly selected. Automatic saving can persist those guesses without a separate confirmation step.

The current AI quality notes report five useful synthetic cases on the phone taking about 81 seconds in total, with only a small test set and no sustained thermal/battery or broad held-out evaluation. This is enough to show the service can complete examples, not enough to establish general accuracy. The Android foreground notification communicates that processing is happening but does not show `n of N`, estimated queue size or the current note.

**Recommendation:** keep strict source validation, but separate fast organisation (title, one work type, optional tags) from optional enrichment (outcomes, blockers, decisions). Show a clear per-note status and batch progress, preserve a retry path, and expose a brief source excerpt for each saved field. Keep project assignment conservative in unattended auto-save. Build a representative, user-reviewed evaluation set and record cold/warm latency, pass rate, wrong-project rate, battery and thermal behaviour on the actual phone. Avoid marketing the model as generally reliable until that gate passes. See [`AI_QUALITY.md`](AI_QUALITY.md).

### P1 — Insights can become a long report-like page — code verified; performance impact unmeasured

The default Insights screen presents time charts, saved-note/approved-activity totals and then a large “Activity analytics” section. Expanding it can render up to 366 day rows plus duration, work-type, project, tag, and calendar breakdowns. The date-range text inputs also require manual ISO-date entry for a custom range. This is accurate but creates a long scroll and makes the main answers harder to find.

**Recommendation:** lead with a small weekly summary and three compact charts (time by day, time by project, time by work type); make detailed activity and tag breakdowns individually expandable. Use date pickers for custom ranges and show the selected range/units on every chart. Keep the existing distinction between timer, manual, estimated and unknown time.

**Status: partially fixed.** The date and recorded-duration daily lists now show a bounded latest-14-day preview with a Journal drill-down for the full date range. The custom range still uses validated ISO text fields, and the rest of Insights still needs a broader hierarchy pass.

### P1 — Active-session ticks can trigger broad UI recomposition — potential issue, not device-profiled

`WorklogUi` updates a shared `tick` every second while a session or extraction is active, and `SessionElapsed` has its own one-second clock. The top-level tick is also used for queue elapsed text. This can cause avoidable work while large Journal/Insights screens are present; the current source does not include a performance trace demonstrating whether Compose skips enough descendants.

**Status: improved.** The app-wide one-second state update was removed; session checkpoints run every 30 seconds, and the AI elapsed label now owns its own clock. Timer rendering continues to use the dedicated `SessionElapsed` composable. A formal recomposition/performance profile remains outstanding.

## Additional UX and platform improvements

- **Navigation clarity:** the bottom dock now shows a short label for the selected destination; accessibility semantics retain each destination name. Desktop-specific navigation remains out of scope per the user's current instruction.
- **Typography and density:** the shared top app bar uses `titleLarge` (26sp in `WorklogDesign`), and several screens repeat large section headings, cards and helper copy. Use a compact app-bar style, consistent 8/16/24dp spacing, fewer nested surfaces and short labels. Verify at large font scales before reducing touch targets.
- **Journal filters:** date preset, “Filters,” “More,” saved views, presentation mode and work-type chips occupy several separate rows. Preserve their capabilities, but visually group date navigation, view mode and filters as three distinct controls; make active filters removable inline.
- **Projects and work-item history:** project cards contain many metrics and project detail is a long sequence of sections. Put the most recent notes and work items near the top; move management, evidence and secondary breakdowns lower. Add explicit “view all” controls wherever previews are capped.
- **Desktop:** shared navigation and vertically stacked phone-oriented screens are used on the wide target. Add width breakpoints, a side rail and optional list/detail panes, then verify keyboard focus and resize behavior on CachyOS.
- **Notifications/Live Alerts:** user settings and platform APIs are present, but OnePlus firmware, channel importance and OS promotion eligibility still control presentation. Keep the standard ongoing notification fallback, surface a concise permission/status explanation, and test after fresh install, denial, restart, pause, stop and dismissal. API presence is not proof of a visible OnePlus pill.
- **Accessibility:** run TalkBack/screen-reader traversal, keyboard-only desktop navigation, 200% text, high contrast and touch-target checks across custom palettes. Automated color-contrast tests do not verify reading order, focus order, truncation or icon comprehension.
- **Long-term data:** exercise search, filters, scrolling and Insights with thousands of notes and years of sessions; measure startup and recomposition. Keep backup/restore and migration checks on a copy of real-shaped data.

## Navbar material adjustment

The dock previously used a static translucent tonal gradient, not a true backdrop sampling blur. Its dock alpha values are now slightly denser (`.91–.94`) to create a subtle frosted appearance and reduce the visibility of scrolling content beneath it. Icons and labels remain sharp. This is intentionally a shared Android/desktop material treatment; it does not claim pixel-level background blur. A genuine backdrop blur would need a platform-specific rendering approach or an additional library and should be adopted only after checking Android/OnePlus performance and desktop parity.

## Recommended implementation order

1. **Correct data capture:** remove the active-session prerequisite for notes and shares; preserve work-item association from timer start through capture and reports.
2. **Make routine use lighter:** put capture first, compact Home, reduce Insights to key answers with drill-down, add date pickers, and add selected navigation labels.
3. **Make AI more legible:** stage extraction, show batch/per-note progress and evidence, preserve conservative handling, benchmark representative notes on-device.
4. **Prove reliability:** migration/backup round-trip on a copy, timer/process/reboot flows, Android share and attachments, large-history performance, accessibility and wide-desktop review.

## Verification status

For this pass, focused `CaptureFirstTest`, `WorkItemTest`, and `WorklogThemeTest` suites passed, along with the signed Android release build. The APK was installed with `adb install -r` (preserving app data), the app was relaunched, and Android reports the Worklog `MainActivity` resumed on the OnePlus 11R (CPH2487). The device accessibility tree confirmed a no-session Home exposes Quick capture, Save note and Start session. The selected navbar color and frosted translucent dock treatment were previously confirmed on this device; this is translucent material rather than a pixel-level backdrop blur. Share payload variants, full task switching, Live Alert rendering and broad AI quality still need end-to-end verification. No desktop-specific fixes were attempted.

## Added follow-up: isolated profiles

**Implemented and device-checked.** Android Settings now starts with Work and Demo profiles, offers switching, custom profile names/icons, add/edit/delete controls and a confirmation before permanent deletion. Work remains mapped to the existing `worklog.db`, preserving the installed journal; other profiles use separate Room files. Newly created profiles inherit the current profile's work types, tags and templates, with project-specific template links cleared. Deleting a profile refuses to delete an active profile or the last remaining profile, and keeps attachment files still referenced by another profile. A running timer blocks profile switching so it cannot continue invisibly in another profile. On the OnePlus, Work showed its existing five notes, Demo showed zero notes, and switching back to Work restored the five notes. Automated profile lifecycle/migration tests and cross-profile synchronization of later edits to shared defaults remain outstanding; for now, default catalogs are copied when a profile is created.
