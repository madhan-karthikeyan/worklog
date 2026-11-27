# Worklog execution backlog

Updated 2026-11-27. The user authorizes continued coordinated implementation and parallel work. This is the completion checklist for `next_addition.md`, `UI_UX_AUDIT.md` and `UPGRADE_HANDOFF.md`; those source documents remain preserved. A task is complete only with appropriate test evidence. Proposed or unverified source is not a completed feature.

## Ownership and coordination

- **UI**: Codex task `01a21ade-1aa2-73d1-bd3c-ecae45f67ef0`, Compose/navigation/theme/UI tests and the two UX documents. It records source active/stable in `UX_IMPLEMENTATION.md`; its restricted environment cannot run Gradle/ADB and may reject outgoing messages. Root reads its thread and status file and sends follow-ups directly.
- **Core**: originating session, data/repositories/inference/storage/time logic, Android platform entry points, integrated builds/device checks/releases and this checklist/upgrade handoff.
- **Time core agent**: scoped `TimeInsights.kt`, `TimeInsightsTest.kt` and `TIME_INSIGHTS_CORE.md`; source-separated chart aggregation and drill-down identities. No UI/DB changes.
- **Capture test agent**: scoped Android `CaptureFailureDeviceTest` and test-only provider/manifest, deterministic isolated failure/recovery checks. No personal files or actual journal mutations.
- Root serializes Gradle, APK installs, instrumentation and UIAutomator. Other agents publish ready notes before integration. Shared interfaces, schema/version changes and release documents require coordination between sessions, not another user architecture approval.

## Verified foundation

- [x] Save-first raw capture, immutable revisions, persistent drafts and source provenance; raw notes appear in Journal/search/counts without AI approval.
- [x] Optional local AI queue/cancel/retry/review and manual organization; explicit project/task/type choices take precedence. Broad semantic accuracy remains open below.
- [x] Projects, optional work items, work types/tags, basic Journal modes/filters, project history, templates/pins/saved views/reflections/follow-ups and in-app Insights. Further convenience/clarity work remains below.
- [x] Android text/link/file Share intake, Photo Picker/SAF/delegated camera callbacks, private attachment copies, bounded image/first-page PDF preview and external file opening. Physical photography/full provider matrix remains open.
- [x] Timer start/pause/resume/stop/switch, manual exact/estimated time, source-separated totals, append-only session correction/exclusion/restore/recovery, migration and compatible backup.
- [x] System notifications/optional promotion with private lock-screen defaults and fallback; current physical pill appearance is not newly verified.
- [x] Versioned local database-and-attachment backup/restore, validation/confirmation and bounded abandoned-import cleanup; no user-facing JSON report export.
- [x] 0.7 composer-first Home, clear selected context, distinct template/duplicate drafts, inline saved/Open note, direct project-note opening, retained time-history scope/origin and persistent shell timer controls with optional post-stop review.
- [x] 0.7 matching light/dark colors and readable large-text navigation; full accessibility/desktop redesign remains open.
- [x] 0.7 importer allocation/read/size/cancellation cleanup, six new deterministic failure tests.
- [x] 0.7 integrated build: 99 ordinary host tests, 25 phone regressions, final data/model/attachment preservation audit, APK/package checksums and isolated packaged Linux launch. Exact evidence/limits: `verification.md`.

## Remaining execution tasks

| ID | Task and completion condition | Owner | Status |
|---|---|---|---|
| UX-01 | Separate Journal dates, presentation and filters; one visible effective query, scrollable Apply/Cancel sheet, date picker and deliberate saved-view deletion; device tests | UI | Verified0.8: four targeted phone tests and scoped screenshots |
| UX-02 | Compact AI proposal with supporting quotations, optional advanced fields and accurate saved/skipped/remaining review counts | UI + review-core agent | Active0.9 UI; Room7 core stable,11tests pending |
| UX-03 | Consistent detail/composer navigation and dirty-edit protection; preserve origin/filters/scroll; retain field values after failed saves | UI | Queued |
| UX-04 | Stable note representation after organization, activity count/drill-down; explicit activity-only filter wording or deliberate note-level classification/pinning migration | UI + Core | Queued |
| UX-05 | Clear task/time routes and project hierarchy, compact project list, recent notes/tasks before secondary summaries | UI | Queued |
| UX-06 | Interleaved task/project notes, evidence, sessions and manual time; continuation for every truncated list and bounded long-history rendering | UI; Core query support | Queued |
| UX-07 | Manual time opens with date/duration, inherited context, readable durations/presets, inline validation; concise source labels without combined misleading totals | UI + Core validation | Queued |
| UX-08 | Routine stop/summary separate from exceptional Adjust time/recovery; preserve original spans and audit history | UI | Partial: optional post-stop review delivered |
| UX-09 | Grouped focused settings, plain-language model/notification readiness, secondary diagnostics; preserve visible backup/privacy controls | UI | Queued |
| UX-10 | Consistent feedback, inline errors, retained failed edits, safe undo/confirmation for templates/saved views/deletion | UI + Core as needed | Partial |
| UX-11 | Desktop side navigation, bounded reading column and useful list/detail panes; preserve state while resizing | UI | Queued |
| UX-12 | Large text, focus/keyboard traversal, screen-reader semantics, named controls, effective touch targets and keyboard attachment zoom; isolated runtime checks | UI; Core/host verification | Partial: selected 200% workflows/colors verified |
| TIME-01 | Sparse daily/task/project/type time data with stable drill-down IDs; timer/manual exact/estimate separate, reviews/pauses/midnight/DST respected, totals consistent | Time core agent | Core source verified: nine host tests pass; chart UI queued |
| TIME-02 | Daily time chart, task/project/type breakdowns, activity trend and labelled calendar heatmap; bounded rendering, correct units and insufficient-data states | UI using TIME-01 | Queued |
| TIME-03 | Today/yesterday/week/month/custom periods plus project/type filters; every chart opens matching Journal/task/project/time records | UI + Core | Partial: basic range/filter/drill-down foundation exists |
| CAP-01 | Isolated Android provider failure, corrupt preview, oversize/partial batch and cancellation checks; valid files/raw draft retained and failures actionable | Capture test agent | Verified: six phone cases pass; standalone provider harness corrected |
| CAP-02 | Broader rotation/Back/process-recreation/import recovery; stale/deleted target, revoked URI and unavailable storage without data loss | Core + UI lifecycle tests | Queued |
| CAP-03 | Actual OEM selection/physical photography with appropriate subject; camera/picker cancel/reopen and offline copies | Core; user-directed subject only | Pending device flow; no personal-file inspection |
| CAP-04 | Global direct capture entry points, inline project/task creation, recent context suggestions without forced reassignment and distinct note/timer contexts | UI + Core platform | Partial |
| CAP-05 | Bulk organization for selected raw notes, assign project/type safely without AI or rewriting wording | Core transaction + UI selection | Queued |
| EVID-01 | Evidence grouped on projects/tasks, multiple local attachments/captions/source URLs, safe missing/corrupt preview/open errors | UI + Core | Partial: local import/view/captions exist |
| EVID-02 | Attachment pin/favourite and optional metadata refinements only where useful; full image zoom and document fallback accessibility | UI + Core if persistence needed | Queued |
| DATA-01 | Backup/restore failure/cancellation/large-package coverage, orphan cleanup integrity, long-history performance and recovery; never destructive fallback | Core | Partial: validated round-trip and cleanup already verified |
| DATA-02 | Every schema change has preserving migration/backup tests and phone baseline comparison; keep desktop/Android records independent | Core | Ongoing release gate |
| AI-01 | Broader synthetic held-out corpus including ambiguous projects/multiple activities/uncertainty/plans/duration and adversarial notes; publish actual failures | Core | Queued; historical five-case gate is limited |
| AI-04 | Preserve contextual negation/planning/uncertainty and supported time occurrence; reject denied or ambiguous duration; host regression plus actual-model boundary audit | AI integrity agent + Core | 16 host cases pass; actual-model9/10, approximate-time fix active0.9 |
| AI-02 | Cold/warm latency, memory, thermal/battery observations and useful model/runtime comparison on actual hardware; no unsupported speed/quality claims | Core | Queued |
| AI-03 | Optional task suggestion, explicit manual overrides, bounded retry/error states and optional batch organization without blocking capture | Core + UI review | Partial: queue/failure/manual override foundation exists |
| AND-01 | Android app shortcuts for capture/start timer/active session; route to action, no duplicate timers or lost draft | Core platform + UI routing | Source stable0.9; five native cases pending |
| AND-02 | Compact home-screen widget for quick note/start-resume timer/optional attach, private display and reliable explicit controls | Core platform + UI design | Source stable0.9; actual launcher checks pending |
| AND-03 | Direct text capture from active-session notification, save immediately without opening app, safe context and failure/retry, no extra sensitive lock-screen content | Core platform | Next increment in scratch |
| AND-04 | Preserve native Live Alert/fallback through every increment; isolated notification tests and honest firmware-specific visual limits | Core | Ongoing release gate |
| REVIEW-01 | Convenient daily wrap-up/weekly review from stored notes/time/blockers, optional reflection/missing context, verified facts only | UI + Core | Partial: reflection/review foundation exists |
| RELEASE-01 | Integrated host/device checks, offline/model-disabled use, source/package/installed equality, preserving audit, Android APK/Linux bundle and documentation | Core | Ongoing;0.8 packages/data/126host/35distinctphone verified; AI9/10 |
| RELEASE-02 | Wider offline/reboot/DST/long-history/device and desktop-resize/keyboard matrix, clean Linux environment; Windows packaging only in a suitable Windows environment | Core + UI | Partial; Windows unverified |

## Audit coverage map

All 34 audit findings have an owner and follow-up. This map does not claim every finding is resolved.

| Audit findings | Execution tasks / current result |
|---|---|
| 01–05 | 0.7 daily-friction increment verified; remaining distinct note/timer context and draft UX in CAP-04/UX-03 |
| 06–08 | UX-03, UX-05, UX-11 |
| 09–10 | 0.7 direct note/origin fixes verified; general navigation in UX-03 |
| 11–13,16 | UX-01 verified0.8; accessibility continuation UX-12 |
| 14–15 | UX-04 |
| 17–18 | UX-02 |
| 19–20 | Compact processing/model-setup controls delivered; further wording/review in UX-02/UX-09 |
| 21 | Persistent timer controls verified in 0.7 |
| 22–24 | UX-07/UX-08; optional stop review delivered |
| 25–27 | UX-05/UX-06 |
| 28–29 | TIME-01/02/03 |
| 30 | Full palette and responsive actions delivered; further hierarchy in UX-05/09/11 |
| 31–32 | UX-11/UX-12 |
| 33–34 | UX-09/UX-10 |

## Deliberately later or excluded

Explicit voice capture, optional local OCR and advanced extracted-document search remain later additions, after capture/time/history reliability. Android keyboard speech input already remains available through the system keyboard. No continuous recording, model background loop, passive surveillance, cloud accounts, Notion, billing, payroll, social gamification or full task-management system. Do not mark these later/excluded items as implemented.

Physical device actions needing a user-selected subject, Windows packaging without Windows, and broad battery/thermal claims cannot be checked off using source inspection or synthetic host tests. Record actual evidence or leave the item open. All other queued stages above are already authorized; progress without asking for another generic plan approval.
