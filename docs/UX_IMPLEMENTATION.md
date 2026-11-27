# UI/UX audit implementation

The referenced audit thread `01a21ade-1aa2-73d1-bd3c-ecae45f67ef0` and `UI_UX_AUDIT.md` have been read. Its evidence was source-based and historical screenshots; its old 0.6 delivery note is superseded by the verified 0.6 handoff. Preserve the audit snapshot and distinguish proposed improvements from verified runtime results.

## First increment — daily friction

- Put a stable composer first. Collapse project/task/type/link/template controls, clearly show retained context with one-action Clear, shorten Home lists and hide secondary tools until requested.
- Use consistent inline saved confirmation with Open note, including AI-enabled saves. Keep recent notes directly clickable and stable after organisation.
- Open project notes directly; preserve underlying project/list context.
- Preserve time browser filters/scroll and return to the task or history that opened a manual-time editor. Carry project/date scope from project/Insights links.
- Use separate persistent drafts for templates/duplication so unfinished capture is safe.
- Show model setup instead of an unavailable AI action. Expose actionable processing states compactly.
- Add persistent shell timer controls on primary destinations. Stop commits immediately, with optional review rather than forcing the large review screen.

No database migration, model/runtime replacement or notification rewrite is needed. Keep five destinations while validating these interactions. Use current Compose dependencies and local repository logic.

## Subsequent audit phases

2. Dedicated composer/details navigation, dirty-edit policy, compact evidence-backed AI review/progress, separate Journal date/presentation/filter surfaces.
3. Stable note/activity history, note-level classification decisions, richer task timelines, bounded meaningful Insights and continuation for truncated lists.
4. Complete theme/type/spacing roles, adaptive desktop side navigation/list-detail layouts, settings sections and keyboard/assistive-technology coverage.

Verification must exercise workflow changes on the actual phone and an isolated desktop journal, not claim usability speed/contrast/accessibility targets without measurement. Preserve all existing data/time-source distinctions and the audit's evidence limits. See `UPGRADE_HANDOFF.md` for current results and continuation.

## Parallel verification coordination

The UI session attempted to rebuild the test companion with `./scripts/gradle.sh :app:assembleDebugAndroidTest --console=plain --max-workers=2`. It failed before build tasks because the restricted environment could not initialize Gradle's FileLockContentionHandler: “Could not determine a usable wildcard IP for this machine.” Evidence: `artifacts/build-0.7-ui-test-retry.txt`. ADB also cannot start its listener here (`Operation not permitted`). No Gradle process is left running by the UI session.

The originating upgrade session owns host Gradle, ADB, installation, instrumentation and packaging while these restrictions apply. The corrected six-case DailyFriction suite remains pending a host rebuild/rerun. The bounded polish below was published after its build-idle notice; all follow-on UI changes wait for the integrated verification cycle. No database, core API, version or dependency change was made. Outgoing cross-session status messages were rejected by tool approval; this section also records the coordination state.

## Source stable

**SOURCE STABLE — 0.7 bounded palette and large-text polish.** The UI session has finished editing application and test source for this increment. Host integrated builds, installation and phone tests can proceed. The originating session's import reliability changes are preserved; `UPGRADE_HANDOFF.md` was not edited here.

- `WorklogTheme.kt` defines all light/dark Material color roles, including neutral green surfaces and their foregrounds, replacing the mixed default purple containers. `WorklogUi.kt` uses this shared palette.
- `WorklogNavigation.kt` keeps the existing five destinations. When available width cannot accommodate their scaled labels, it presents the current screen plus a Navigate menu with full destination names. It does not shrink text or split navigation words across lines.
- `UiComponents.kt` stacks section actions when large text or limited width would crowd the title. `HomeScreen.kt` separates save-confirmation text from wrapping Open note/Dismiss actions.
- `WorklogThemeTest.kt` adds two host tests: ordinary text contrast on actual semantic surfaces and essential outline/action contrast against the page. The independent source-color calculation in `artifacts/contrast-0.7-ui-polish.json` checks 32 text pairs per theme: minimum light4.958:1, dark5.975:1; tested outline/action minimum light4.303:1, dark6.489:1. This measures specified colors, not every rendered/custom/disabled color or accessibility conformance.
- The existing six-case `DailyFrictionUiDeviceTest` retains the corrected timer redraw wait. Its large-text case now opens Journal and Settings through Navigate, returns Home, verifies the persistent Pause control, and writes **`ux-07-large-text-polished.png`** into the test context cache. Preserve the older `artifacts/ux-07-large-text.png`; copy this new screenshot to a distinct artifact and inspect it after the run.

Required verification includes integrated ordinary host tests, Android app/test build and lint, the corrected six-case DailyFriction suite, affected existing regressions, synthetic screenshot inspection, and final data/package checks. Actual results are recorded below. The repository parser check passed for 1,015 Kotlin/Gradle Kotlin files, recorded in `artifacts/check-0.7-ui-polish-syntax.txt`; it verifies syntax, not Android compilation.

## Integrated verification results

The coordinating host session completed the integrated build in 47 seconds: **99 ordinary host tests pass** (89 shared and 10 Android), with two opt-in native cases skipped. The shared count includes the two new theme cases and six importer reliability cases owned by the other session. Android app/test assembly and Linux assembly pass; lint has zero errors and 21 warnings. Evidence: `artifacts/build-0.7-integrated.txt`, `artifacts/host-tests-0.7-integrated.json`, and `artifacts/lint-0.7-integrated.json`.

The updated app and matching test companion were installed by the coordinating host session. **All 25 phone regressions pass together in 73.5 seconds**, including the six daily-friction cases and 19 existing cases. Evidence: `artifacts/device-0.7-integrated-regressions.txt`. The earlier six-case first run remains five passes and one redraw-wait failure, retained as `artifacts/device-0.7-daily-friction-first.txt`; the corrected waits are verified by the integrated passing run.

The UI session visually inspected [the synthetic 200% text screenshot](../artifacts/ux-07-large-text-polished.png). Navigation now shows a readable Home/Navigate row, confirmation text and actions no longer compete for one narrow line, section actions stack, and the page/cards/timer use matching green-neutral surfaces. Pause, Stop and Switch work are visible. This screenshot uses an isolated in-memory journal; it is not a capture of the user's actual records and does not establish complete TalkBack, keyboard, picker, or long-history coverage. The older unpolished screenshot is retained separately.

The post-test real-journal audit passes against `artifacts/pre-0.7-phone-db/snapshot.db`: original rows/model choice and both attachment hashes are preserved; schema6 integrity is OK, foreign-key violations0, open sessions0. Evidence: `artifacts/post-0.7-integrated-phone-db/audit.json`. Test notification capability/eligibility/promotion/chronometer status does not establish physical Live Alert appearance.

The coordinating session completed 0.7 packaging: both package hashes and installed APK equivalence pass (`artifacts/installed-0.7-audit.json`); the packaged Linux executable launches with a separate empty schema6 journal (`artifacts/desktop-0.7.0-launch-audit.json`). The Linux smoke check is not a visual inspection. The first daily-friction increment is complete, and the source hold is released. Shared release records remain owned by the coordinating session.

## Next increment in progress

**SOURCE STABLE — Journal scope and filter separation for the coordinated 0.8 build, unverified.** The UI session has completed the bounded source/test edits and is holding them for host verification. This addresses audit findings11–13 and part of16. `JournalScreen.kt` now uses one visible effective query: date presets are separate from List/Calendar presentation, search retains applied context, and the calendar narrows to a date only after an explicit day selection. The previous Day/Week/Inbox modes are replaced by date ranges and review filters; reflection/review actions remain in More.

`JournalFilters.kt` adds a scrollable Apply/Cancel sheet with staged query edits, date presets, typed date bounds, a date-range picker and match preview. Cancel retains the applied query; invalid dates disable Apply. Saved views restore that same effective query; deletion now has a separate confirmation. Search clearing is independent from filter clearing. Shared `WorkTypeChoice`/`WorkItemChoice` labels now correctly show unlabelled/unassigned selections instead of calling them All. Calendar controls announce full dates/counts and grow with font scale; `CalendarGrid` is also used by Insights.

New verification source: two `JournalScopeTest` host cases (date/context invariants and explicit scope labels), and four `JournalScopeUiDeviceTest` phone cases covering search/date/presentation scope, Apply/Cancel and context preservation, saved-view restore/delete cancellation, and large-text sheet/date-dialog/calendar behavior. The last case writes synthetic test-cache screenshots `ux-08-journal-filters-large-text.png` (sheet only) and `ux-08-journal-list-large-text.png`. Run these plus the existing25 UI/capture/session/task/storage regressions and coordinating core suites. Preserve any failures and inspect screenshots before claiming visual acceptance. The parser check passes for1,021 files before the final two picker-label edits (`artifacts/check-journal-scope-syntax.txt`); host compilation/device tests remain unrun here.

No repository/data/DB interface or schema change was made. Version/package metadata remains under the coordinating session's ownership; installed and packaged0.7 remain the verified checkpoint. The UI session cannot run Gradle/ADB here; the host may now compile and verify this stable increment alongside core changes. Compact AI review/dirty editors/adaptive desktop/timelines/Insights UI and remaining accessibility work are assigned to this UI session in [the execution backlog](EXECUTION_BACKLOG.md), and will continue in coordinated increments after this check. Chart UI will consume the stable `TimeInsights.kt` API documented in `TIME_INSIGHTS_CORE.md`, rather than calculate time independently.

## Core dependency for the next AI review increment

**CORE INTERFACE REQUEST — UX-02 review progress.** The compact proposal UI can reuse current candidates/activities, but accurate durable saved/skipped/remaining counts need a core-owned representation. Please provide a stable operation/read model for skipping a candidate without saving an activity, resuming at an unreviewed candidate, and finishing a run with a distinct “no suggestions saved” outcome when all are skipped. Existing per-candidate approval, original model output and note revisions must remain preserved; no automatic approval. Avoid ad hoc UI-only preference storage. If durable progress requires a migration or can be handled safely in existing state, that choice and preservation tests remain with Core. The current Journal increment does not depend on this API; UI will not introduce a new run status unilaterally.

While the final0.8 build is held stable, the UI session prepared the next editor-dismiss helper under `/tmp/worklog-ux-next/EditorDismiss.kt`, outside application compilation. Planned next source window: compact proposal with populated facts and nearby source quotes, sticky Save/Skip/Later actions, optional advanced fields; dirty dismissal only when edits would be lost; suspend UI save callbacks with inline failures so edited values remain visible until successful persistence; return to the originating note/activity. The review counts will consume Core's durable API when provided. No shared UI source has changed during the0.8 build hold.

The agreed interface is now [durable review progress](REVIEW_PROGRESS_CORE.md), with a preserving Room7 increment prepared by Core outside frozen0.8 source. The UI will subscribe to `dao.reviewDecisions()`, read `JournalData.extractionReviewProgress`, look up candidates by stable `candidateIndex`, and use suspend `skipReviewCandidate` / `finishExtractionReview` plus atomic `saveActivity`. Saved-deleted entries remain counted decisions with explicit removed-entry wording. No direct `APPROVED` writes will remain in UI. The compact `ActivityEditor` draft is also prepared under `/tmp/worklog-ux-next/`, including suspend save callbacks, inline failures, source expansions and fixed actions. Core was asked to keep partially reviewed notes discoverable through Needs review (current filtering hides notes once any activity exists); the UI will not patch Core-owned filtering unilaterally.

The0.9 UI patch will also append the agreed optional `sessionOpenRequest: Int = 0` parameter to `WorklogUi`, forward it to content, and select Home when a positive request changes, without requesting capture focus or opening the keyboard. This supports the separately owned native shortcut/widget actions. CAPTURE and ATTACH keep their existing capture behavior. Version/schema/platform files remain with Core and the Android owner.

## Journal increment verification

The frozen0.8 application passed126 ordinary host tests and assembly/lint. The first interrupted phone run contained3 Journal passes and1 substring-assertion failure before a companion-provider crash; the subsequent complete run was34/35 in92.172s, including the same assertion failure. Actual scope text was correct; two test assertions needed `substring = true`. The corrected four Journal tests then pass together in22.752s (`artifacts/device-0.8-journal-fixed.txt`). Together with31 other passing cases from the complete run, this establishes35 distinct phone passes across runs, not one all-green35-case run. Genuine logs remain retained.

The coordinating session verified data/model/attachments preservation, installed/package hash equality and isolated packaged Linux launch, and froze the source archive at `artifacts/source-0.8-checkpoint.tar.gz`. Journal filter/list screenshots were inspected. The200% list screenshot exposed clipping of the old fixed-size text FAB; fixing it is explicitly part of the next increment, not a completed0.8 accessibility claim.

## Review increment in progress

**UI SOURCE EDITS ACTIVE — 0.9 compact review and protected editors.** The source window was granted after0.8 packaging. The UI session is now integrating the prepared review/dismiss components and parent adapters, four new synthetic UI tests, the optional session routing hook, and a readable New note action. Core owns Room7/progress/migration/backup changes and the Android agent owns native entry points/widget/shortcuts. No Gradle/ADB is run by this UI session. A new SOURCE STABLE note will signal readiness for integrated verification; earlier0.7/0.8 stable markers describe frozen checkpoints only.

## Reference-led visual redesign — active source

The user expanded the scope with eleven Pennywise reference images and subsequently clarified icon-only capsule navigation, compact icon actions, custom category colours and shorter Live Alerts. The accepted requirements and reference analysis are retained in [VISUAL_REDESIGN_BRIEF.md](VISUAL_REDESIGN_BRIEF.md).

Implemented in source, pending integrated compilation/device verification: reusable `WorklogDesign` typography/shapes/spacing; neutral black-first Default and optional named accent palettes; Android wallpaper Dynamic fallback; OLED switch; floating capsule dock with accessible icons and large-text full-name fallback; rounded shared surfaces and stroke icons; composer card, compact daily note summary and recent work items; filled project cards; interactive time bars/line/date heatmap and project/item/type distributions built from `timeInsights`; time-source drilldown; custom hex work-type colours; icon template actions with delete confirmation. Save/capture/timer actions retain explicit labels. No data schema changes belong to the visual layer.

The same increment includes durable candidate review, original-source quotations, truthful saved/skipped/remaining counts, finish/resume handling, async inline editor errors, and dirty-edit dismissal protection for note/activity/project/work-item/manual-time/template/reflection/category editors. Focused OnePlus checks for saved OLED startup, AI opt-out, tag/work-type management and Journal defaults have passed; broad navigation/accessibility, visual and release checks remain. Navigation tests use accessible icon names at ordinary density and the full-name menu at 200% fonts.

Historical: compact Live Alert preview text previously refreshed every 30 seconds. The current implementation uses the system chronometer instead and is described in the latest continuation below.

### 0.9 UI source handoff — SOURCE STABLE, focused verification passed

The originating session completed serialized Gradle compilation, Android app/test APK assembly, focused host tests and selected OnePlus device regressions for this increment. No UI-session Gradle/ADB/install was run. A compiler PSI parse checked 103 Kotlin source/test files with zero syntax errors; a separate numeric check of named accent/secondary-text combinations on their darkest elevated surfaces found a minimum sampled ratio of 4.966 (Nord). Full device/release coverage and complete role-based contrast testing remain outstanding.

- Four existing review tests plus two new appearance/custom-colour and source-correct chart interaction tests are in `ReviewUiDeviceTest` (six cases). Static theme tests now cover all ten palette choices, both appearance modes, OLED on/off, neutral Default and fallback. Wallpaper-generated Dynamic schemes require physical runtime evaluation.
- Normal-density navigation tests now select accessible icon descriptions. Large-font menu test paths remain. Work-item create actions select their new icon descriptions. `SharedCaptureUiTest` returns from the source note explicitly before opening Journal.
- New common theme/design/chart files: `WorklogDesign.kt`, `InsightCharts.kt`; platform theme actuals `DynamicTheme.android.kt` and `DynamicTheme.desktop.kt`. No dependency or database changes were introduced by UI. Settings diagnosis string is database v7 and display version0.9; root owns authoritative metadata.
- Validate: desktop/Android compilation, full relevant host tests, lint, six new device cases, existing capture/navigation/project/item/time/session/import/backup regressions, 200% fonts/keyboard, all five tabs in black-first dark and light, chart source drilldown and long ranges, appearance persistence, custom category hex values, safe-area/dock/capture/timer reachability, original-note/model/attachment/history preservation.
- Historical: an isolated OnePlus API36 test observed the old static preview text advance to `0:30`. That implementation is superseded; current chronometer verification and its remaining cancellation-test failure are recorded below.
- Do not claim all34 audit findings or desktop adaptation complete. This increment is a reusable visual foundation and concrete five-tab improvements; further visual refinement depends on screenshots of the built app.

Cross-thread notification of the expanded brief encountered a 300-second tool timeout; the durable handoff and accepted requirements in these docs are authoritative for resuming coordination. No build/installer ownership was assumed during that timeout.

Pre-build review correction: unknown palette IDs now use the same neutral surface scaling as Default, as required by the fallback test. The source handoff includes this correction. The source is stable and focused root verification is complete; full device/release verification remains outstanding.

## 0.9 OnePlus verification update — 2026-11-27

The shared UI build and Android test-APK assembly succeed. The OnePlus has Worklog 0.9.0/code9, Room7 installed. Updated app/test APKs were applied by the update-only installer without uninstalling or clearing app data; direct instrumentation fixtures use isolated in-memory databases. Four focused UI classes pass together: 21 tests in 81.425s (`artifacts/device-0.9-glass-navigation-regressions.txt`), including the Session Review route. No full 0.9 device suite has passed.

The previously user-approved database-only recovery retained the journal through the Room6→7 migration audit. Two attachment payloads are absent because attachment files were not in that restore; do not report them as recovered. Do not run Gradle connected instrumentation until its uninstall behavior is understood.

All eleven additional images in `docs/idea/references/new/` and representative public Pennywise Home/Insights screens were reviewed. Apply their bottom-sheet capture, concise insight/recents, searchable chronological list, grouped settings and restrained category-color-preview patterns only where they fit Worklog's existing offline journal and source-correct time model. This reference review has not itself changed the UI.

## Latest user refinement — follow-up screen pass ACTIVE

The user explicitly requested individual five-tab and Quick Capture/Work Item Detail/Active Timer/Journal Entry Detail redesign and a durable `uiux progress md` document. [UIUX_PROGRESS.md](UIUX_PROGRESS.md) is now the primary resume log with all requirements, current source, exact checks, owners and remaining work. UI source edits are ACTIVE again for the remaining screen/detail pass; do not build against an assumed earlier stable marker.

Isolated (non-Gradle) theme compilation/JUnit passed4 tests after explicit sRGB surface-token correction and role-based fallback assertions. Log: `artifacts/theme-0.9-isolated-tests.txt`. This does not replace the integrated build or device checks.

### Final shared UI SOURCE STABLE — latest five-tab/detail pass

The latest screen/detail source pass is stable and ready for root-owned integrated checks. [UIUX_PROGRESS.md](UIUX_PROGRESS.md) contains the complete resume context, changed surfaces, seven new device cases, screenshot expectations and remaining limits. Isolated common+desktop Compose compilation and six UI instrumentation files' Kotlin type compilation passed; four isolated theme JUnit tests passed. No Gradle/KSP/Android APK build or device execution is implied. Android common+platform source compile-only check is tracked there as well. Root must perform the full serialized build, Room7 migration/data audits, install, phone tests and visual screenshot review before packaging/completion. Compact native Live Alert is still pending with its platform owner.

## Home layout refinement — implemented and OnePlus verified

- On Home, the active `SessionBar` (or idle `CompactSession` start card) now follows Quick capture in the scrollable content. Stopped-session review is shown there too. Other tabs keep their timer pinned above navigation.
- The aggregate extraction status no longer appears in the top app bar. When work exists, a compact Work queue card follows the timer and opens the existing Local organisation view; per-run Retry/Review actions stay in that queue. Counts use concise, grammatical status labels.
- `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, and `:shared:compileKotlinDesktop` passed. Direct instrumentation passed 21 selected Daily Friction, Journal Scope, Review UI and Session Review cases in 81.425s (`artifacts/device-0.9-glass-navigation-regressions.txt`). The Home-specific test asserts capture→timer→queue order, timer detail navigation, no top-bar `Retry 1`, and access to the existing Retry action. The same run covers the translucent navigation dock and blurred active indicator.
- The synthetic screenshot fixture opens the active timer from Projects (where it remains pinned); it avoids duplicate item-title semantics after leaving Home. Home timer opening is verified independently.
- This is focused regression coverage, not the complete device suite or visual approval of screenshots based on the user's live journal. Attachment payloads missing from the previously approved database-only restore remain missing; see `UPGRADE_HANDOFF.md`.

## Colour, project/tag management and timer refinement — 2026-11-27

- Replaced the neutral Default emphasis with restrained teal; Monochrome remains an explicit option. Activity cards receive stable individual accents; tag/project chips and Insights distributions use custom or stable colours. Destructive actions use the error colour.
- Projects can now choose an icon and colour in the project editor. Tags have a dedicated Settings manager for create, recolour, rename and delete. Project/tag styling is stored in existing preferences, so no Room migration was added. Tag rename/delete updates activity metadata but preserves the original note; removing a project also cleans its visual preferences.
- The shared active timer is a centered elapsed-time strip with round pause/resume and red stop controls, without title/switch/options clutter. It stays after Home capture and remains pinned above navigation elsewhere; switch/notification options stay in their detail and Settings locations.
- The large floating New note FAB was replaced with an accessible top-bar icon to stop covering scrollable content. Expandable cards animate size, and Insights bars/heatmaps animate their values and colour.
- Final validation: the 14 RepositoryTest and 4 WorklogThemeTest cases pass; `:app:assembleDebug` and `:app:assembleDebugAndroidTest` pass. Four focused synthetic instrumentation methods passed on the connected OnePlus after update-only installs. Projects, Insights and Active Timer synthetic screenshots were inspected. Full 0.9 device/release suites and physical Live Alert acceptance remain pending; live journal content was not captured.

## Qwen3 and AI review follow-up — 2026-11-27

- Imported and selected the user's `Qwen3-4B-Q6_K.gguf` in Worklog's private model storage. A synthetic blocker/next-step inference passed source-grounding, no-false-completion and no-invented-duration assertions. One cold request took 53,821ms and sampled 5,939,230kB peak process PSS; this is a single sample, not a sustained-performance or broad-quality result. See `AI_QUALITY.md`.
- Review fields without AI-provided values now show a subdued `None` placeholder only while reviewing a candidate. Saving preserves truly blank values; a focused OnePlus ReviewUi test passed and checked the persisted optional fields.
- The focused host run passed 14 RepositoryTest and 4 WorklogThemeTest cases; app and Android-test APK assembly passed. On-device focused instrumentation passed 13 selected cases; its notification-post check was skipped under the then-denied permission state. After the device reported notification/promoted-notification permissions granted, the isolated notification test passed and reported `capable=true`, `eligible=true`, `promoted=true`, and `chronometer=true`.
- App and test APKs were update-installed with `adb install -r`; no uninstall, data clear, or production journal mutation was performed. The notification test uses an in-memory repository and cancels its test notification. Physical Live Alert appearance remains unverified.

## Timer context selection follow-up — 2026-11-27

- The idle Home timer now exposes Project, Work item and Work type selectors in its own card, distinct from the Quick Capture selectors. Its initial context follows Quick Capture until changed in the timer card; starting the timer uses the timer card's selected values.
- Active Timer detail now labels the context action “Change project or work item,” leading to the existing stop-and-switch flow that preserves the ended session in history.
- Both focused OnePlus tests passed after update-only installation: `DailyFrictionUiDeviceTest#homeWorkContextSelectorsAndStartSessionRemainAvailable` and `WorkItemUiDeviceTest#switchTimerClosesOldSessionAndKeepsOnlyOneActiveTask`. Their repositories are in-memory; no production timer or journal data was changed.
- The focused host suite and Android app/test APK assembly passed. The full device/release suite remains outstanding.

## Journal defaults, work types and AI battery follow-up — 2026-11-27

- Journal now opens to Day/today; Day, Week and Calendar are the available period controls. Search no longer switches to an internal List state, and clearing filters returns to today's date.
- Work-type delete is confirmed and allowed only for types not referenced by history, templates or drafts. Referenced types must be archived. Built-in work types and starter tags use persisted one-time seed markers so user deletions do not silently restore defaults.
- A small starter tag set is seeded only when the tag table is empty; existing tags remain untouched.
- Worklog loads persisted theme/palette/OLED preferences before rendering its main content. The OnePlus OLED startup test captured a black main surface with the persisted Tokyo Night palette.
- Automatic note organisation is off unless the user opts in. Settings explains that local inference uses CPU and battery; explicit organisation is still available.
- The OnePlus 11R focused tests passed: Journal scope (5 cases), saved OLED/AI default, deletion of an unused work type, tag CRUD/colour, and the Live Alert compact preview elapsed-time check. `adb install -r` preserved app data; timer notification checks used isolated in-memory repositories and notification ID 1003.

## 2026-11-27 — session-centered capture correction (focused device verification complete)

The user's final workflow clarification supersedes older UI notes above about a timer below Quick Capture, separate task/work-item selectors at the timer, or adding a journal note from a finished session review.

- Home renders work-session setup before capture; capture is absent without an ACTIVE/PAUSED session. Session context is Project + work type (“Working on”) only. Work-item records/features stay intact elsewhere.
- Quick Capture persists selected tag IDs and, on save, creates a `NoteContextRow` linked to the active session. The session's project/work-type context is authoritative even when a stale draft contains different values. Incoming shared drafts remain recoverable until a session starts, then open in that session.
- A non-empty composer cannot be stranded by Stop: the user is prompted to save the note before ending; capture save writes the session relationship and note tags transactionally. Session review summaries remain in `session_reviews`, not detached notes.
- Journal now treats the session as the primary timeline card with measured start/end/duration and expandable linked notes. Linked captures are not repeated as separate standalone note cards; search and tag filtering check linked note content/tags. Ended Session Detail also exposes linked notes.
- Room 8 adds an additive Room 7→8 migration for `note_context.sessionId`, `capture_drafts.tagIds` and `note_tags`, registered on Android and desktop. Existing raw note/session history remains intact.

### Verification

- `:app:assembleDebug` and `:app:assembleDebugAndroidTest` passed. The app and test APKs were installed with update-only `adb install -r`; no app data was cleared.
- Direct OnePlus 11R instrumentation passed all **9 `DailyFrictionUiDeviceTest` cases** and all **3 `SessionReviewUiDeviceTest` cases**, using synthetic in-memory repositories. Logs: `artifacts/device-session-centered-capture.txt` and `artifacts/device-session-review-current.txt`.
- This run covers sessionless capture gating, project/work-type selection, tagged capture, Journal expansion, save-before-stop, interrupted-session recovery, and review history. A missing explicit recovery action in the compact timer was restored for interrupted sessions only.
- The updated main app launched against the retained `worklog.db` and remained alive without app-specific Room/SQLite startup errors. The device does not provide a `sqlite3` shell binary, so its live `PRAGMA user_version` was not independently queried. The Room 7→8 migration is independently exercised by the focused host migration test.
- The full desktop suite completed 142 tests with 3 failures and 2 skips: two existing AI-diagnostic wording expectations and one work-item draft assertion. Focused capture, migration, backup and session-review host selectors pass; these three assertions remain open and are not represented as a clean full-suite result.
- Six new generated UI references are preserved and analyzed in [REFERENCE_PATTERNS.md](../idea/REFERENCE_PATTERNS.md). The recommendations keep Worklog's session-first record model and explicitly exclude the reference's List mode.
- Physical OEM Live Alert appearance and the complete 0.9 device/release suite remain unverified.

## Latest continuation — timer, selections and Live Alert handoff (2026-11-27)

- The final source build passed targeted theme tests plus Android app and test APK assembly. The contrast regression caught and corrected a low-contrast Rose Pine light accent.
- Home now has full-width Project/Working-on choices, a full-width Start session action, a centered colored active timer, a semantic colored Work queue and a useful Work tools card.
- Shared selected chips have a visible fill and border. Quick Capture tags use distinct configured colors, project favorites use a filled white star, and project/tag, work-type and theme choices each offer at least 12 options.
- Active notifications no longer set `shortCriticalText`, embed an elapsed snapshot in active body text, or run a refresh ticker. They use Android's `when` + chronometer. On OnePlus API36, the chronometer checks passed after 32 seconds, but the test failed at its final “notifications disabled removes notification” assertion (`SessionDisplayDeviceTest.kt:129`).
- The session/tag-selection and favorite-project OnePlus tests passed with in-memory repositories. A temporary status screenshot showed a media island and did not visually verify Worklog's Live Alert pill. The final targeted command is not fully green until the cancellation assertion is resolved.
- Existing production data was preserved using update-only installs. Do not clear, uninstall or downgrade the Room 8 app.
