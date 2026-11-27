# Worklog UI/UX redesign progress

## Latest continuation — 0.11.2/code13

Verified:162ordinary host passes, two opt-in skips, lint0errors/26warnings; eight distinct targeted OnePlus cases pass across runs, including new dock-underlap/last-row regression. Final0.11.2 installed, packaged hash matches, original data/model preserved.

Corrected persistent dock band by extending screen content behind the bottom bar and moving measured clearance inside scroll containers. Shared actions are soft tonal controls, including Journal Dates/More/Show notes and every Settings action. Sessions, queue, note/activity/project/work-item/time cards share frosted borders. Reorder arrows remain unfilled. Room8 and existing data/model unchanged; exact verification is tracked in [final_handoff.md](final_handoff.md). Older entries below are historical.


## Latest polish — 0.11.1 (2026-11-27)

Verified:162ordinary host passes, two opt-in skips, lint0errors/26warnings; five distinct targeted phone checks pass across runs.0.11.1 installed, matching packaged hash; original data/model preserved.

Settings links/appearance selectors are theme-tonal instead of white. Glass-like material is limited to dock and overview summaries; solid text/form surfaces remain. Removed external dock shadow and Android navigation contrast scrim, retained semantic destinations and large-font menu. Reorder arrows have no filled background. See [final_handoff.md](final_handoff.md) and the [quick audit](UI_UX_AUDIT.md).


## Latest single-owner UI and organisation polish — 0.11 (2026-11-27)

Incremental update with Room8 unchanged: white rounded/bordered action controls throughout shared screens, 16 project icons, icon/title spacing and white-filled favourite stars, clearer project metadata, Journal work-type chips/bordered notes, coloured charts and source-separated interactive pie breakdowns. Local organisation adds Retry all tasks and Save all automatically; explicit manual organisation/retries save validated results without per-note review. Raw notes/manual metadata stay protected. Full host/app/test/lint build passes58s:162ordinary host passes, two opt-in skips, lint0errors/26warnings. Seven targeted OnePlus checks pass across final runs; update installed and APK hashes match. Existing records/model preserved, with the previously documented missing attachment unchanged. See [final_handoff.md](final_handoff.md) for exact checks, preservation evidence and limitations. Older entries below are historical.


## Latest single-owner bug fixes —0.10 (2026-11-27)

The user ended parallel work and requested exclusive tags/no default Research, a compact work-type/timer-only Live Alert preview, batch background AI organisation with automatic saving and None detected for unknown fields, and accent/border Home browse actions. Implemented without a schema/model change. Final build passes50s with157ordinary host tests and two opt-in skips; lint0errors/26warnings.6targeted phone cases pass57.281s and the real-model background auto-save case passes72.434s. Final APK/test installed update-only; installed/package hashes match. Original history/model/draft wording preserved; a quick-draft tag selection changed and one new ended session was retained. One pre-existing attachment payload is still missing, with no additional loss. See [final_handoff.md](final_handoff.md) for current evidence and constraints; older entries below are historical.


Last updated: 2026-11-27. Current work: reference-led redesign in the shared Compose application, version0.9 source. **Android assembly succeeds; the session-centered OnePlus run passed 9 Daily Friction and 3 Session Review tests, in addition to earlier focused UI checks. Room 8 source was update-installed without clearing app data and the app launched against its retained database. The complete device suite and broad release checks remain outstanding.** This is the primary resume document for the visual redesign.

## Goal and non-negotiable requirements

Use the Pennywise JPEG references under `docs/idea/references/` and `docs/idea/references/new/` for visual quality: pure-black background, compact charcoal rounded cards, strong white typography, restrained semantic accents, pill controls, floating capsule navigation and polished analytical graphics. Adapt to professional work journaling; do not copy finance functionality, branding or characters. Prioritise daily convenience, information density, capture and timers over extra features. Keep the native Kotlin/Compose framework, offline-first architecture, database/history and actual user data/model/attachments. Never reset or uninstall to improve a test screenshot.

Latest requested scope: redesign Home, Journal, Projects, Insights and Settings individually; also Quick Capture, Work Item Detail, Active Timer and Journal Entry Detail. Home starts with session setup; Quick Capture appears only during a session. Journal needs search, Day/Week/Calendar navigation, explicit date/filter state, tag filtering and session cards with expandable linked notes; there is no List mode. Projects needs search, active/archive filters, attractive cards and detailed history. Insights needs range filters, prominent source-correct time, labelled chart scales, project/work-type distributions, trends and heatmap. Settings needs clear local AI, notifications, appearance, attachments/storage and backup groupings.

Additional accepted requirements: ten palettes (Default/Dynamic/Catppuccin/Green Apple/Lavender/Midnight/Dusk/Nord/Tokyo Night/Monochrome), System/Light/Dark, OLED black, custom categories/work types with colours, compact create/edit/delete icons with accessible names and red destructive states/confirmation, shorter native Live Alert. Latest dock clarification is icon-only like references, superseding the earlier visible-label request. Keep five destinations and full accessible names; retain large-font full-name menu where needed.

## References inspected and resulting direction

The original eleven images and the eleven images in `docs/idea/references/new/` were visually inspected. The new set adds a bottom-sheet quick-entry pattern, a concise home insights/recents hierarchy, a search-and-filter transaction list, grouped settings shortcuts, and category color selection with a preview. The Insights examples emphasize a range-aware hero total, comparison, category bars and a weekday-aligned heatmap. Transfer those structures to Worklog capture, Journal, Settings and source-correct time Insights; do not import money/budget semantics, the Pennywise mascot or its assets. The public Pennywise README and representative Home/Insights screenshots were also inspected. Use typography/spacing/grouping to communicate hierarchy; avoid recolouring a dense utility layout without improving its structure.

Six additional generated screens shared by the user are saved under `docs/idea/references/generated-layouts-2026-11/`. Their transferable patterns, including a proposed first-class Journal tag filter and session-aware filtering behavior, are documented in [REFERENCE_PATTERNS.md](../idea/REFERENCE_PATTERNS.md).

Detailed accepted brief: [VISUAL_REDESIGN_BRIEF.md](VISUAL_REDESIGN_BRIEF.md). Full baseline audit: [UI_UX_AUDIT.md](UI_UX_AUDIT.md). Increment history: [UX_IMPLEMENTATION.md](UX_IMPLEMENTATION.md). Root integration/release truth: [UPGRADE_HANDOFF.md](UPGRADE_HANDOFF.md).

## Implementation already in source

| Area | Concrete changes | State |
| --- | --- | --- |
| Design system | `WorklogDesign.kt`: sans-serif hierarchy, shared spacing/radii/shapes, compact strong metrics. `WorklogTheme.kt`: black-first surfaces, restrained teal Default, named accents and explicit Monochrome; role-based surfaces retain contrast. | Source implemented; four focused theme tests pass. |
| Appearance | Existing preferences store palette/mode/OLED. Android dynamic colour actual with API31 guard; desktop falls back to default. No schema/dependency changes. | Android build and app launch pass; full visual acceptance remains pending. |
| Navigation | Floating capsule, round-stroke icons, animated selected pill, accessible destination descriptions/selected roles, >=48dp targets, navigation safe-area padding; large-font Navigate menu retained. Dock icons use 2.0dp strokes and 22dp size, centered in their targets. Translucent glass surfaces, a soft blurred selected-tab glow, and a subtle rim/shadow add depth while keeping icons crisp. | Synthetic OnePlus-rendered screenshot inspected; physical-app visual acceptance remains pending. |
| Home / capture | Session setup and full-width Project/Working-on selectors; selected project/work-type accents; Quick Capture is gated to an active/paused session; colored tag chips link to that session. Home queue statuses are ordered and color-coded; Work tools replaces the empty More tools toggle. | Implemented; focused OnePlus session, queue and favorite-project tests pass. |
| Journal | Date navigation and search/filter state lead into session-grouped history; expanding a session reveals linked notes/tags without duplicating them. Tag filtering must preserve the session as the single result. | Core session expansion/filtering is implemented; the generated reference brief recommends a more visible, first-class tag picker. |
| Projects | Search/status/sort preserved; filled charcoal cards replace heavy outlines; note/task/time history and direct note links retained. | Overview/detail source pass implemented; visual review pending. |
| Insights | `InsightCharts.kt` consumes authoritative `timeInsights` only; source selector (Timer/Manual exact/Estimates), prominent total, bars/line/date heatmap, selectable dates, project/item/type distributions, source-record drilldown. Legacy activity analytics remain available. | Source implemented; explicit chart scale/axis labels and broader visual validation remain follow-up items. |
| Settings/categories | Grouped surfaces, mode/palette/OLED controls, custom work-type creation/editing with 12 preset colors and hex colours, preview, guarded dismissal. Projects/tags have 12 accent colors; theme list has 12 choices. | Implemented; theme contrast and palette-count checks pass. |
| Selection/favorites | Shared filled-and-bordered selected FilterChips across Journal, Insights, Projects and time controls; tag chips use each tag's own accent. Favorited projects use a filled white star on a colored selected background. | Implemented; selected tag and favorite action are covered by focused device checks. |
| Review and editing | Compact proposal fields, visible source quotes, advanced disclosures, pinned Save/Skip/Later, durable candidate indices/decisions, resume/finish and truthful progress; original note unchanged. Async inline save errors retain edits. Dirty dismissal protects note/activity/project/work-item/manual-time/template/reflection/category editors. | Source/build verified. Home Stop→Session Review→Time entries passed in the current focused OnePlus run. |

## Earlier focused OnePlus verification (2026-11-27; Room 7 baseline, superseded below)

- At this checkpoint the app was **0.9.0/code9, Room 7**. The previously approved database-only recovery preserved the audited journal rows through migration; two attachment payloads remain missing. See `UPGRADE_HANDOFF.md` for the exact recovery boundary.
- `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, and `:shared:compileKotlinDesktop` pass. The update-only installer refreshed app/test APKs without uninstalling or clearing app data; device fixtures use in-memory repositories.
- Direct instrumentation passed **21 focused tests in 81.425s** across `DailyFrictionUiDeviceTest`, `JournalScopeUiDeviceTest`, `ReviewUiDeviceTest`, and `SessionReviewUiDeviceTest`; latest log: `artifacts/device-0.9-glass-navigation-regressions.txt`. This includes the formerly unstable Session Review route.
- The navigation dock uses a translucent surface and a small blurred glow behind the selected destination; icons remain sharp. The large-font navigation fallback has a matching icon glow. A synthetic Home screenshot was visually inspected after the change; no live-journal screenshot was captured.
- The Home regression verifies the timer sits below Quick capture, the queue status sits below the timer, the old `Retry 1` app-bar action is absent, the timer opens from Home, and the queue opens Local organisation with its per-run Retry action. It uses synthetic failed extraction data and an in-memory DB.
- The visual screenshot fixture opens Active Timer from Projects, where the timer remains pinned; Home timer opening is covered separately. This avoids targeting a duplicate work-item title after navigating out of a Home dialog.
- Do not use Gradle `connectedDebugAndroidTest` on this device until its uninstall behavior is understood. The selected 21 cases are not the complete 0.9 device suite.
- Synthetic screenshots and Home queue fixtures use isolated test data. No live-journal screenshot was captured or accepted.
- The new reference set and Pennywise public product screens were reviewed. Their transferable ideas include stronger Journal filtering, grouped Settings shortcuts and restrained category-color previews; the related selection and color treatments are now implemented.
- Follow-up focused instrumentation passed 13 selected cases on the connected OnePlus; the notification-post case was skipped under the then-denied permission state. Android now reports notification and promoted-notification permissions granted, and the isolated notification test subsequently passed with `capable=true`, `eligible=true`, `promoted=true`, and `chronometer=true`. Physical Live Alert appearance remains unverified. A separately rerun ReviewUi case passes the optional-details/save flow and confirms unspecified AI fields remain empty in persisted activity data. Candidate-only blank fields now show subdued `None` placeholders; the word is not written to the data.
- The Qwen3-4B model import/one-sample evidence and its substantial cold latency/PSS are recorded in `AI_QUALITY.md`; these measurements do not establish broad quality or sustained performance.
- The idle timer's context can now be chosen independently from Quick Capture; the selected project, work item and type are passed to `startSession`. The active timer detail names its context-change action explicitly. Focused OnePlus regressions passed for both start-time selection and switching an active timer across projects/work items.

## Latest continuation — timer, selections and Live Alert handoff (2026-11-27)

- The idle session setup uses stacked, full-width project/work-type selectors and a full-width Start session action. The active elapsed readout is centered in a project/work-type-accented panel.
- Quick Capture tag chips have per-tag colors and a visible selected fill/border. Shared selected chips now have consistent filled/bordered treatment across Journal, Insights, Projects, and time controls. Favorited projects show a filled white star on an accent background.
- Project/tag color options increased to 12; work-type presets increased to 12; theme palette choices increased to 12 (including Rose Pine and Ocean). A contrast regression caught Rose Pine's initial light accent below 4.5:1; its light accent was darkened, and the palette contrast test then passed.
- Home Work queue now uses ordered semantic status chips and a full-width action. The previously empty “More tools” toggle was replaced by a Work tools card with Time entries, Add time, Templates and Follow-ups actions, plus pinned content when present.
- Live Alert no longer sets a frozen `shortCriticalText` or runs a 30-second app ticker. Active notification content omits a snapshot elapsed value; `setWhen(...)` and `setUsesChronometer(true)` provide the system-owned timer. Paused notifications retain the elapsed total as ordinary text.
- Final Gradle build passed: `:shared:desktopTest --tests com.worklog.shared.WorklogThemeTest`, `:app:assembleDebug` and `:app:assembleDebugAndroidTest`. Android app/test APKs were update-installed with `adb install -r`.
- On the OnePlus 11R/API 36, the session setup/tag selection and favorite-project tests passed. The notification test confirmed `shortCriticalText == null`, chronometer enabled and its `when` anchor unchanged after 32 seconds; it then failed at the final “notifications disabled means no active notification” assertion (`SessionDisplayDeviceTest.kt:129`). Investigate that cleanup/cancellation assertion before claiming the complete notification test green.
- A temporary status-bar screenshot showed an existing media Live Alert at the island; it did not establish Worklog's OEM pill rendering. The actual Worklog pill remains visually unverified. All device fixtures used an in-memory repository; no production timer or journal data was changed.
- Full device/release validation remains outstanding. The earlier full desktop run still has 3 failures and 2 skips (two stale AI diagnostic wording assertions and one work-item draft assertion).
| Secondary actions | Reusable accessible icon action; icon create controls, template edit/delete icons, red confirmed template deletion. | Source implemented; other detail actions being aligned. |
| Native Live Alert | Active notifications rely on Android's `when` + chronometer for a system-updated elapsed timer; no static `shortCriticalText`, elapsed body snapshot, or periodic refresh ticker. Context, privacy and timer actions remain in the notification. | Implemented and API36 OnePlus configuration checks pass; one final cancellation assertion fails, and the Worklog pill itself was not visually confirmed. |

## Checks actually performed in this session

- Compiler PSI syntax parse: 103 Kotlin source/test files, zero syntax errors. This is not type checking or an app build.
- Earlier isolated Kotlin compilation of theme + desktop dynamic fallback + theme tests passed **4 tests** (`artifacts/theme-0.9-isolated-tests.txt`); its neutral-default assertion was superseded by the teal Default refinement below. Current Gradle verification covers text/control contrast across palettes, OLED black, teal Default, Monochrome and fallback. Dynamic wallpaper colours still require Android runtime evaluation.
- Initial isolated run: 3 pass/1 assertion failure because `ColorScheme` equality is referential; changed fallback assertion to compare relevant colour roles. Inspection also caught perceptual interpolation producing excessively dark cards; changed surface blending to explicit sRGB intensities, then all four tests passed. Do not conceal this initial failure.
- Source-based numeric sample before runtime role checks found minimum4.966 for sampled Nord accent/secondary-text combinations. The actual role-based JUnit checks are stronger evidence.
- Gradle assembly, update-only APK installation, and direct OnePlus instrumentation were run for the focused UI set. Earlier verified0.7/0.8 results must not be presented as verification of this redesign.

## Current working boundary and ownership

**SOURCE STABLE — latest individual screen/detail pass is ready for integrated verification.** This supersedes earlier ACTIVE notes for the bounded shared UI pass. Further edits should respond to compiler, device or screenshot findings and coordinate with root. Root/originating task `01a216ac-1848-7da1-ad32-a6f104770a3e` owns serialized Gradle/ADB/device/install/package work, core/schema/migrations and shared release documents. UI task owns Compose/navigation/theme/UI tests and these UX docs. Native owner owns MainActivity/widget/notifications/shortcuts. Core durable review API is Room7; never install0.8/Room6 over a migrated phone.

Cross-thread messages about the expanded reference brief timed out after300s. Accepted scope, source changes and readiness are persisted in these docs so coordination can resume without guessing. Do not run concurrent installers/builds/instrumentation.

## Remaining work in order

1. Review the built five tabs/details against the references on Android. The source pass now includes grouped settings, daily timeline and explicit Day/Week shortcuts; refine proportions from actual screenshots and record findings.
2. SOURCE STABLE is recorded here and in `UX_IMPLEMENTATION.md`; notify root when cross-thread tools recover. Root compiles desktop/Android, runs host tests/lint and assembles matching main/test APKs. Fix genuine failures; record them.
3. Run the remaining capture/navigation/project/work-item/time/import/share/storage/backup regressions. Verify 200% fonts, density/scroll, keyboard, long text and category names, light/dark/OLED, all dock destinations, safe areas, all five tabs and requested details. Inspect synthetic screenshots against references; the complete device suite remains outstanding.
4. Coordinate compact Live Alert implementation/actual phone check with native owner. An API promoted-ongoing flag alone is not appearance evidence.
5. Check schema6→7 preservation, notes/revisions/activities/time/model/attachments/history and installed/package equivalence through root's existing private audit workflow. No user data in screenshots or logs without need.
6. Update this document with exact commands/results/artifact links and outstanding limitations. Do not mark all34 audit findings, Android visual quality or adaptive desktop complete based only on source.

### Follow-up screen pass — implemented source, unverified

- Home now groups its five most recent notes by date, including a clear Today's timeline heading. Composer, daily summary and recent-item controls remain compact; active controls remain pinned in the shell.
- This earlier pass briefly exposed Day, Week, Calendar and List. List was subsequently removed; the current Journal offers Day, Week and Calendar only. Search/project/type filters remain intact.
- Settings gained reusable circular-icon headings and full-row links with subtitles/separators. Category presets wrap at large fonts instead of fixed three-column rows.
- Project/work-item browsers use filled cards and rounded searches. Project overview actions use accessible icons; history is grouped chronologically by date instead of separating all notes from all activities.
- Work Item Detail now has a focused context/status/next-step card, grouped time history and clear capture/time actions. Journal Activity Detail presents a separate duration metric/context card; Original Note detail has a readable source card and accessible edit icon. Existing evidence, revisions, outcome/blocker/follow-up/archive/duplicate operations are preserved.
- Active Timer has a dedicated detail view with visible elapsed/context/state, Pause/Resume and Stop, and Switch work. Its rounded timer bar sits directly below Quick capture on Home and remains pinned above navigation on other tabs. Stopped-session review remains directly below the Home timer; recovery/review flows still own interrupted/ended timers.
- A compact Home Work queue card follows the timer only when queued/running/reviewable/failed work exists. It summarizes counts, removes Retry status from the app bar, and opens the existing Local organisation surface with per-run Retry/Review actions.
- Attachments use filled rounded tiles with clipped thumbnails. Chart bars animate briefly; Heatmap is calendar-aligned Monday–Sunday with 48dp date targets, exact date/value semantics and contrast-based label colours. Activity analytics remain available under an explicit disclosure to keep primary Insights focused on source-correct time.

These are source changes, not a completed Android visual review. An isolated common+desktop Compose compilation check is running into `/tmp` with logs under `artifacts`; it does not run Gradle, write project build outputs, generate Room7 code, install APKs, or substitute for the root-owned integrated checks.


### Latest verification and handoff

- Full current shared/common + desktop source passed isolated Kotlin compilation with Compose and serialization compiler plugins: `artifacts/ui-0.9-isolated-compile.txt` (exit0). Generated constructor/pre-existing compiled database implementation were on the classpath; **Room7 KSP generation and runtime integrity are not validated by this check**.
- Six UI-owned Android instrumentation files, including all seven new ReviewUi cases, passed isolated Kotlin/Compose type compilation against cached Android dependencies and Android37.0 SDK: `artifacts/ui-0.9-isolated-test-compile.txt` (exit0). This is compile-only, no instrumentation execution or assertions run.
- `blackFirstScreensAndDetailsCaptureSyntheticVisualEvidence` is a new fixture screenshot/navigation case. It checks dock/timer reachability, Day/Week query state and preservation; writes nine `ux-09-*.png` screenshots (five dark tabs, light Settings, original-note detail, active timer and work-item detail) into the test app's cache **when root actually runs it**. The platform stub omits some device/file-specific Settings rows; inspect the real installed app as well. Do not claim screenshots already exist.
- Initial isolated common compiler attempt used an overly broad cache classpath, triggering serialization runtime version detection errors. Narrowed the harness runtime classpath; compilation passed without changing dependencies. Initial test-compile attempt pointed to `android-37` while this workspace SDK uses `android-37.0`; corrected the harness path and compilation passed. Initial failure logs are retained beside final logs.
- Harness scripts are preserved under ignored `artifacts/check-ui-*.py`; they write output only under `/tmp`, use pinned cached compiler/dependencies and do not run Gradle, KSP, DEX, ADB, installers or user data operations. Integrated build/lint/device checks still belong to root.
- Historical: the Live Alert previously used a 30-second static-text refresh. The current implementation instead uses the system chronometer without a refresh ticker; see “Latest continuation” below. Shared source handoff is not a global release-complete claim.

### User follow-up — defaults and battery behavior

- Journal now initializes to Day/today and contains no List presentation mode. Date navigation remains Day, Week and Calendar; clearing filters resets to today.
- Work-type deletion is limited to unused types; referenced types must be archived to preserve historical context. Starter tags are inserted once and are not recreated after the user edits or deletes them.
- Startup preferences are fetched before rendering the main screen so saved dark/OLED/palette choices apply immediately.
- Automatic AI organisation is opt-in and off by default. AI uses CPU and battery while processing; manual organisation remains available when the user chooses.
- Focused OnePlus 11R verification passed the Journal scope suite (5), OLED/AI default test, work-type delete test, tag management test and compact timer preview test. All tests use synthetic/in-memory repositories.

## Latest refinement — colour, projects, tags and timer (2026-11-27)

- The Default palette now uses a restrained teal accent while keeping the black-first surfaces; Monochrome remains available. Destructive confirmations/removals use the error colour, and activity cards, tags, project chips and Insights distributions now carry semantic or stable per-item colour.
- Project editor now offers a colour swatch/custom hex and six icon choices. Project colours/icons are stored in the existing preferences table, included by existing backup preferences, and cleaned up when an empty project is deleted; Room remains at v7.
- Settings has a dedicated tag manager to create, recolour, rename and delete tags. Names are unique and normalized. Rename/delete updates structured activity tag data while retaining the original note; delete confirmation explains this. Tag colours use the existing preferences table.
- The timer is now one centered, compact elapsed-time control with circular pause/resume and red stop icons only. Its Home placement remains below Quick capture; other tabs retain it above navigation for access. Switching work and notification options remain in their dedicated detail/Settings locations.
- Replaced the large floating New note button with an accessible icon action in the top app bar, avoiding overlap with scrolling Insights/project content. Quiet cards animate size changes; chart bars and both heatmaps animate values/colour.

### Verification for this refinement

- `./scripts/gradle.sh :shared:desktopTest --tests com.worklog.shared.RepositoryTest --tests com.worklog.shared.WorklogThemeTest :app:assembleDebug :app:assembleDebugAndroidTest --console=plain --max-workers=2` passed. The focused result files report **14 RepositoryTest** and **4 WorklogThemeTest** cases passing; Android app and test APKs assembled.
- On the connected OnePlus 11R, update-only APK installs preserved app data. Four focused synthetic instrumentation methods passed: timer controls across destinations, Home capture→timer→queue placement and horizontal centering, project icon/colour plus tag create/colour/delete, and primary-screen screenshot/navigation capture.
- Synthetic Projects, Insights and Active Timer screenshots from the test cache were visually inspected. The timer is centered and readable, pause/stop are distinct and rounded, project/graph accents are visible, and the New note action no longer obscures chart content. These fixtures did not capture live journal data.
- The complete 0.9 device suite, broader release checks and physical Live Alert appearance remain outstanding. The earlier 21-test result is still focused coverage, not the full suite.

## Workflow correction — session-centered capture, Room 8 source (focused device verification complete, 2026-11-27)

This is the newest UX contract and supersedes earlier layout notes above that put the timer after Quick Capture, show work-item selectors in timer context, or expose a standalone “Add journal note” action on ended Session Detail.

- Home starts with Work session setup. Quick Capture is visible only while an ACTIVE or PAUSED session exists. Timer context is Project + Working on (work type); work items remain in storage/history but are omitted from timer and capture selection.
- Text/files/links saved in Quick Capture link to the current session, inherit its project/work-type context and support note tags. Incoming shares remain locally saved while the user starts a session, then the composer opens the incoming draft.
- If stopping would strand a non-empty capture, the user must save it before the timer ends. The session-linked note is committed first; a mismatch or in-progress file import cannot be silently discarded or attached to a later session.
- Journal's session card is the primary history record: start/end/duration first, then expandable linked notes and tags. Linked notes are not duplicated as separate capture rows; search/tag filtering inspects linked note content.
- Ended Session Detail shows its linked notes. A session review summary stays in review history and does not create an unlinked journal note.
- Additive Room 7→8 migration in source adds note-to-session linkage, draft tag IDs and note-tag rows. The update-installed app opens against the retained phone database; see the verification notes below. No physical Live Alert visual claim is made.

### Latest verification

- `:app:assembleDebug` and `:app:assembleDebugAndroidTest` passed. Update-only app/test APK installation preserved app data.
- On the OnePlus 11R, all 9 `DailyFrictionUiDeviceTest` and all 3 `SessionReviewUiDeviceTest` cases passed with in-memory repositories. Logs: `artifacts/device-session-centered-capture.txt` and `artifacts/device-session-review-current.txt`.
- The app launched against the retained database without a startup crash. The device lacks a `sqlite3` shell binary, so the live schema version was not independently queried; Room 7→8 migration is covered by host tests.
- The full desktop suite is not green: 142 tests completed, with 3 failures and 2 skips. Two failures assert older AI diagnostic wording; one work-item test expects a cleared draft to retain task context. Focused session/capture/migration/backup selectors pass.
- The complete device/release suite, live-journal visual review and physical Live Alert appearance remain outstanding.
