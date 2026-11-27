# Worklog UI and UX audit

## Dock and shared surfaces correction — 0.11.2

The0.11.1 shadow/scrim change did not remove the reserved bottom content band reported during scrolling. The layout now allows content beneath the dock and puts measured bottom clearance inside scroll containers instead. A phone regression verifies both underlap and last-row reachability. Settings and shared actions use softer tonal materials throughout; sessions, queue, note/activity/work-item/time cards now share restrained glass edges. This supersedes the prior “overview only” material scope. Inputs remain opaque and text/charts are never blurred. Exact results: [final_handoff.md](final_handoff.md).

## Quick polish follow-up — 0.11.1, 27 November 2026

A focused source and phone-visual follow-up; the original audit below remains historical.

| Area | Finding and action |
| --- | --- |
| Navigation | Hardcoded charcoal selection and elevation could create a boxed appearance. Removed the dock shadow, made the scaffold background consistent, disabled Android's navigation contrast scrim, retained transparent outer spacing and used a rounded frosted material with theme-derived selection colours. |
| Settings | White blocks overemphasised ordinary navigation. Labels/templates links return to theme surfaces with subtle borders and chevrons; Theme/Colour palette use soft tonal controls. |
| Home and Insights | Use the same restrained frosted material on the daily overview and recorded-time summary. Capture fields, lists, evidence and long-form text remain solid. |
| Controls | Shared actions have at least48dp height and explicit disabled foreground/background colours. Existing requested white work-item/time controls remain. Work-type up/down reorder actions are unfilled arrow icons with accessible names. |
| Journal/projects | Retain bordered session notes, type chips, project icon spacing and favourite-star treatment; avoid adding glass layers to every row. |
| Accessibility | Selection uses semantic Tab state and accessible destination names; large-font navigation menu retained. No moving shimmer, continuous animation, text blur or new visual-only meaning. Broader screen-reader/contrast testing across every custom palette remains separate work. |
| Remaining polish | Dense Insights breakdowns and multiple Journal filters could be progressively disclosed further; some editor chip rows need a dedicated large-text layout pass. No workflow restructuring in this visual update. |

The frosted look uses static translucent tonal gradients and fine edge highlights, not a live backdrop-blur dependency. This keeps content sharp and shared Android/desktop rendering straightforward. Exact build and phone evidence is recorded in [final_handoff.md](final_handoff.md); a source audit alone does not establish runtime correctness.


Current redesign resume log: [UIUX_PROGRESS.md](UIUX_PROGRESS.md).

Latest accepted visual direction: [reference analysis and redesign brief](VISUAL_REDESIGN_BRIEF.md). Implementation and verification are tracked separately in [UX_IMPLEMENTATION.md](UX_IMPLEMENTATION.md).

Date: 27 November 2026  
Scope: Android and Linux application, current shared UI source, saved visual evidence, and daily workflows  
Deliverable: audit and proposed redesign; application behavior has not been changed

Implementation progress is tracked separately in [UX implementation](UX_IMPLEMENTATION.md). This document preserves the original audit baseline; its version descriptions and source locations refer to that snapshot. Use the implementation log and [active handoff](UPGRADE_HANDOFF.md) for the current delivered state.

Worklog has useful capabilities, but its interface makes users handle too many of them at once. Capturing a sentence shares a screen with activity approval counts, several kinds of time, project and task selection, templates, session controls, and multiple work lists. The hierarchy gives optional features more prominence than their everyday value warrants.

The highest priority is to make saving and finding work feel effortless. Establish a stable note-centered experience, keep time tracking easy to reach, and reveal detailed organization when requested. Visual polish should reinforce that simpler workflow.

> Implementation note: this report is retained as an audit snapshot. The 0.6 release subsequently completed verification and installation; its “unfinished 0.6” references below are historical. Current delivery status is in [UPGRADE_HANDOFF.md](UPGRADE_HANDOFF.md), and staged audit fixes are tracked in [UX_IMPLEMENTATION.md](UX_IMPLEMENTATION.md).

## Executive assessment

| Area | Assessment | Main change needed |
| --- | --- | --- |
| Daily capture | Too much surrounding interface | Put the composer first and collapse optional context |
| Navigation | Features are split between tabs and large dialogs | Give each activity a predictable home and preserve return context |
| Journal and retrieval | Powerful controls with competing modes and hidden rules | Start with a chronological journal, visible search scope, and a separate filter surface |
| AI review | A detailed activity editor doubles as the review experience | Use a compact suggestion review with supporting evidence on demand |
| Time tracking | Controls and totals are distributed across screens | Show an active timer throughout the app and use one consistent time history |
| Visual hierarchy | Repeated cards, outlines, chips, and helper text flatten emphasis | Define a smaller component vocabulary and a clear action hierarchy |
| Desktop experience | Shared layout largely retains the phone structure | Add navigation at the side and use list and detail panes |
| Accessibility | Some helpful Material defaults; important gaps need verification | Improve labels, responsive layouts, focus behavior, and large-text support |

These are qualitative expert judgments, not a measured usability score. No task completion rate, satisfaction score, or speed improvement has been established.

### The first five changes

1. Simplify Home around the note composer and a short recent journal. Move the summary below capture and group optional actions.
2. Keep a running or paused timer visible across destinations, with accessible pause, resume, stop, and open-detail actions.
3. Replace the long default AI form with a short review showing the proposed entry, context, and relevant source evidence.
4. Make Journal search, date selection, and filtering coherent; show exactly which scope is active.
5. Fix direct opening and return behavior before adding new screens: project notes should open directly, and time links should retain their filters.

## Evidence and limits

The primary evidence is the shared Compose UI reached by both application entry points. The older Android-only screens under `app/.../feature` are not the current launcher UI and should not drive this redesign.

The [handoff](UPGRADE_HANDOFF.md) identifies **0.5 as the last verified installed delivery** and **0.6 as unfinished source**. This audit includes the 0.6 session-review source but does not describe it as delivered or device-verified. The saved [desktop 0.4 screenshot](../artifacts/desktop-0.4-smoke.png) supports observations about the earlier visual hierarchy. The [older phone screenshot](../artifacts/phone-ready.png) is historical evidence only; its layout and Reports label must not be treated as current.

Live interaction was unavailable: ADB could not start its listener under the session restrictions, and desktop control was not exposed. Findings below distinguish source-confirmed behavior from layout risks that require device checks. No user journal records, sessions, models, or settings were modified.

The evaluation uses visibility of status, familiar language, consistency, error prevention, and efficient interaction as review lenses. These follow established [usability heuristics](https://www.nngroup.com/articles/ten-usability-heuristics/). Deferring secondary controls until requested follows [progressive disclosure](https://www.nngroup.com/articles/progressive-disclosure/). The proposed screen hierarchy and priorities are specific judgments about Worklog.

## Product purpose and daily use

The existing product documentation establishes a journal where capture comes first. The default interaction should therefore be: write something, save it, continue working. A user should receive value before creating projects, configuring a model, running a timer, or approving structured activities.

| Daily intention | Current friction | Proposed experience |
| --- | --- | --- |
| Record a quick update | Summary and numerous optional controls surround capture | Open, write, save; optional details remain available |
| Capture during another task | New note returns to Home and the active draft | Open a dedicated composer that preserves existing drafts and the originating screen |
| Find yesterday's work | Date modes, search, filters, and note/activity rules interact | Search the journal or select yesterday; show the active scope above results |
| Continue a piece of work | Tasks are reached through Projects or context menus; timer controls live on Home | Open the task directly and start or resume with clear context |
| Stop working | Current source opens a large review after Stop | Stop immediately, show recorded time, and offer an optional short summary |
| Review AI suggestions | Review opens a detailed activity form | Review a compact suggestion, change only what is needed, then save or skip |
| Understand the week | Several counts and time sources compete with lengthy breakdowns | Answer notes captured, work by project, and time by source in one overview |
| Correct a mistake | Different editors have different dismissal and return behavior | Preserve edits or offer discard; return to the exact originating list |

## Detailed findings

Severity describes the likely effect on daily use: **High** means substantial recurring friction or misleading feedback; **Medium** means avoidable effort, ambiguity, or discoverability trouble; **Low** means secondary polish. Effort is relative: **S** is a localized UI change, **M** spans related views and state, and **L** changes a shared interaction pattern. These are planning estimates, not delivery dates.

### Home and capture

**01 — High — M — Home has too many competing jobs.**  
Evidence: [HomeScreen.kt](../shared/src/commonMain/kotlin/com/worklog/shared/HomeScreen.kt), `HomeScreen`, line 27. The summary precedes capture; attachment, link, template, project, task, and type controls follow it, followed by sessions, time actions, pins, recent work, follow-ups, and recent projects. Each additional feature increases the amount to scan. Put capture first, keep at most a short recent list below it, and place optional metadata in an expandable section. Empty optional sections should occupy no space.

**02 — Medium — S — Starting to type changes the surrounding layout.**  
Evidence: `HomeScreen`, line 27. Focus replaces the summary card with a label and increases the field's minimum line count. This creates a potential position jump just as the user starts interacting; its actual extent needs a phone check. Keep the composer in a stable position. Use a dedicated editing surface when more room is needed.

**03 — Medium — M — Remembered capture context is easy to misapply.**  
Evidence: [CaptureRepository.kt](../shared/src/commonMain/kotlin/com/worklog/shared/CaptureRepository.kt), `captureDraft`, line 46. Saving retains project, type, and task in the next quick draft. Home explains the selected project, but the relationship to a separate running session is not equally explicit. Retain useful defaults, display them clearly as “Saving to …,” and provide a one-action clear. Distinguish note context from timer context when they differ.

**04 — Medium — S — Template use and duplication interrupt an existing draft.**  
Evidence: [WorklogUi.kt](../shared/src/commonMain/kotlin/com/worklog/shared/WorklogUi.kt), `useTemplate`, line 86, and the duplicate action, line 169. Users must save or clear their quick draft first. Task capture already uses separate drafts, demonstrating a better pattern. Create a new draft for template use or duplication and preserve the unfinished one. Offer insertion into the existing draft only as an explicit alternative.

**05 — High — M — Save feedback needs to be immediate and unobstructive.**  
Evidence: `WorklogUi`, line 111. The successful automatic-organization path has no explicit “Note saved” snackbar; the no-model path uses one. The [handoff](UPGRADE_HANDOFF.md) also records a 0.5 test where the save snackbar covered the Recent work row, requiring the test to wait. Use consistent inline confirmation with an “Open note” action, and keep recent content and timer controls accessible while confirmation is visible. Draft persistence and a saved journal note should have distinct labels.

### Navigation and editing

**06 — High — M — The navigation hierarchy does not reflect daily frequency.**  
Evidence: `WorklogUi`, line 94, and [ProjectsScreen.kt](../shared/src/commonMain/kotlin/com/worklog/shared/ProjectsScreen.kt), line 16. Settings has a permanent bottom destination while tasks and time history are reached through secondary buttons and dialogs. This makes feature location harder to predict. Start with Today, Journal, Projects, and Insights; move Settings to a consistently labeled toolbar action. Give standalone tasks an explicit route inside Projects, rather than requiring users to discover a dropdown. Validate this hierarchy before changing tab names everywhere.

**07 — High — L — Large dialogs carry entire workflows.**  
Evidence: [DetailScreens.kt](../shared/src/commonMain/kotlin/com/worklog/shared/DetailScreens.kt), `DetailWindow`, line 14; task browser, time history, saved notes, and session details reuse it. A 94%-height dialog with a Close link behaves much like a page but lacks a consistent page hierarchy. Use proper detail screens on compact windows and detail panes on wide windows. Reserve dialogs for short decisions, and sheets for short choices.

**08 — High — M — Closing editors does not offer a consistent way to preserve changes.**  
Evidence: `ActivityEditor` in [EntryEditors.kt](../shared/src/commonMain/kotlin/com/worklog/shared/EntryEditors.kt) and `WorkItemEditor` in [WorkItemUi.kt](../shared/src/commonMain/kotlin/com/worklog/shared/WorkItemUi.kt) keep edits in local state and dismiss through generic callbacks. There is no shared dirty-state policy. An accidental Back or outside dismissal can abandon edits. Persist editor drafts or ask “Discard changes?” only when changed values would be lost. The quick-capture draft mechanism should remain automatic.

**09 — High — M — Related actions lose their originating screen or filter.**  
Evidence: `WorklogUi`, line 76, clears the selected task when adding time; line 141 returns to TimeHistory after cancel/save. `TimeHistory`, line 39, starts with no project/task and “This week,” even when opened from a project or filtered Insights. Carry origin, filters, date range, and scroll position through the editor. Cancel should return to the task or list that launched it. The source's session-return flag addresses one path but does not solve the broader pattern.

**10 — High — S — Project note cards do not open their note.**  
Evidence: `ProjectsScreen`, its `Activity history` section, routes a `NoteCard` click to `journal(filter)` and ignores the selected note ID. The user must locate the same note again. Add a direct note callback. A card must open the object shown on it, with Back returning to that project position.

### Journal and search

**11 — High — M — Journal mixes different types of navigation in one chip row.**  
Evidence: [JournalScreen.kt](../shared/src/commonMain/kotlin/com/worklog/shared/JournalScreen.kt), line 25. Day, Week, Calendar, List, Inbox, and Filters share a horizontal strip. Day and Week describe ranges, Calendar and List describe presentation, and Inbox describes review state. Use a chronological default list with a date control and a separate filter action. Offer Calendar as an alternate view; put review state among filters or a labeled review entry point.

**12 — High — M — Expanding filters squeezes the results area.**  
Evidence: `JournalScreen`, line 42. Multiple filter rows are inserted into the fixed outer Column above the weighted LazyColumn. On a short window, with the keyboard, or with large text, controls can consume most of the available height. Move filters into a scrollable sheet on phones and a panel on desktop. Keep Apply, Clear, active-filter count, and result count visible.

**13 — High — M — The displayed filter can differ from the effective query.**  
Evidence: `JournalScreen`, line 58. Day, Week, and Calendar overwrite stored date filters; Inbox overwrites review status. Search switches to List but retains other filters. A restored saved view can therefore appear inconsistent after a mode change. Maintain one effective query and derive its visible summary from the same state. Show “All dates” or the selected range beside search, and make clearing search separate from clearing all filters.

**14 — Medium — M — Notes change representation after organization.**  
Evidence: [JournalLogic.kt](../shared/src/commonMain/kotlin/com/worklog/shared/JournalLogic.kt), `filteredNotes`, selects unorganized notes unless `capturesOnly` is enabled. Home replaces a note with its first approved activity, at `HomeScreen`, line 64. Organization can therefore change the title, card, destination, and number of visible records. Use a stable journal entry for the saved note, with its structured activities available underneath. Preserve a separate activity view for detailed reporting. If one note yields several activities, display their count explicitly.

**15 — Medium — M — Pinning and tags have hidden restrictions.**  
Evidence: `JournalLogic.filteredNotes` excludes raw notes when pin, tag, follow-up, or blocker filters are active; `ActivityDetail` provides pinning for activities. Users may reasonably expect to pin a useful saved note before organizing it. Either add note-level pins and tags with deliberate persistence changes, or clearly label these as activity filters. Avoid presenting raw captures as less valuable or unfinished work.

**16 — Medium — S — Dates and filter maintenance require unnecessary precision.**  
Evidence: `JournalScreen`, line 45, uses typed ISO date ranges; saved-view chips immediately delete through a small × button at line 40. Add a range picker, common date presets, clear active-filter labels, and a saved-view management menu with undo or confirmation for deletion. Retain typed date input as an accessible alternative, using the user's locale for display.

### AI organization and review

**17 — High — L — AI review opens too much form detail by default.**  
Evidence: `ActivityEditor`, [EntryEditors.kt](../shared/src/commonMain/kotlin/com/worklog/shared/EntryEditors.kt), initializes `details` to true for candidates and existing activities. Users see the original note, warnings, quotations, title, context, date, duration, accuracy, and numerous outcome/impact/evidence fields. Present a short proposal with the main work description, project/type, and any time explicitly supported by the note. Expand additional fields only when populated or requested. Keep source evidence available beside the proposed value.

**18 — Medium — M — Review language suggests more approval than occurred.**  
Evidence: `WorklogUi.finishReview`, line 87, sets the run to `APPROVED` when review reaches its end, including after skipping suggestions. NoteDialog then displays “Suggestions reviewed.” The note-level status also becomes “Organised” as soon as any current activity exists. Show separate counts for saved, skipped, and remaining suggestions. If all are skipped, say “No suggestions saved.” Preserve explicit individual approval; this is a status-communication problem, not evidence of automatic activity approval.

**19 — Medium — M — Global processing feedback hides some actionable states.**  
Evidence: `WorklogUi`, line 98. The banner appears for running, queued, or ready work; failed/interrupted work alone does not make it appear. Running work also takes precedence over a ready-review count. Use a compact review indicator that exposes ready and retryable counts together. Keep per-note states visible, with filtering for failures. Processing should never imply that the note is unsaved.

**20 — Medium — S — An unavailable model is discovered after pressing the AI action.**  
Evidence: `NoteDialog` always offers “Organise with local model” when not processing, while [Repository.kt](../shared/src/commonMain/kotlin/com/worklog/shared/Repository.kt), line 94, rejects enqueueing without a configured model. Replace the unavailable action with “Set up optional AI,” and keep manual organization accessible. Model setup should explain the supported file, local storage needs, and readiness without requiring users to understand GGUF terminology first. Do not make model setup part of mandatory onboarding.

### Tasks and time

**21 — High — M — A running timer is not visible throughout the app.**  
Evidence: `CompactSession` is composed inside Home; the global shell only has AI status. While browsing Journal, Projects, or Settings, the user loses in-app pause/stop access. Add a compact persistent timer strip above navigation on phones and in the desktop shell. Notifications remain a useful companion, with settings available separately.

**22 — High — M — Time sources are explained repeatedly instead of organized clearly.**  
Evidence: `HomeScreen`, `WorkTimeSummary`, and [InsightsScreen.kt](../shared/src/commonMain/kotlin/com/worklog/shared/InsightsScreen.kt) expose timer, manual exact, user estimate, explicit activity duration, estimated activity duration, and unknown-time counts. The source distinctions are valuable, but repeating them in prominent prose increases reading effort. Use consistent source labels and a short explanation on demand. Show timer/manual/estimate rows separately; place durations mentioned in notes in a distinct section. Do not create a combined total unless overlap and meaning are explicitly resolved.

**23 — Medium — M — Manual time requires too much context entry before duration.**  
Evidence: [TimeEntryUi.kt](../shared/src/commonMain/kotlin/com/worklog/shared/TimeEntryUi.kt), `ManualTimeEditor`, line 15. Project, task, and type precede typed date and whole minutes. Open with date and duration, inherit the launching context, and support readable duration entry such as “1h 30m” plus common presets. Show “Exact” and “Estimate” as clear alternatives. Explain an invalid or future date next to the field rather than only disabling Save.

**24 — Medium — M — Routine stopping and exceptional correction share one surface.**  
Evidence: `CompactSession`, line 90, opens SessionDetail after Stop in the unfinished 0.6 source; [SessionReviewUi.kt](../shared/src/commonMain/kotlin/com/worklog/shared/SessionReviewUi.kt), line 24, includes summary, correction, exclusion, restoration, and history. Provide a brief stopped confirmation and optional summary first. Move correction and exclusion under a clear “Adjust time” action. Keep interrupted-session recovery explicit and preserve the existing measured intervals and review history.

**25 — Medium — M — Task history is fragmented and sometimes silently truncated.**  
Evidence: `WorkItemDetail`, line 96, caps notes and sessions at 50 and highlights at 12 without an adjacent continuation control for every section. Notes, files, outputs, sessions, and manual entries form separate blocks. Use a date-ordered task timeline with type filters and visible pagination or “View all.” The task browser's 200-item limit and TimeHistory's 100-item limits are disclosed, but should also offer continuation rather than requiring users to narrow dates to reach older entries.

### Projects and insights

**26 — Medium — M — Project summaries are too dense for choosing a project.**  
Evidence: `ProjectsScreen`, line 25. A project card includes description, activity count, status, activity duration, task count, several time-source totals, latest date, pending notes, and Pin. Show name, one short description or recent update, and one useful secondary line. Put detailed totals in project detail. Relevance and recent notes should influence “Recent” sorting; it currently derives mainly from activities or the project update timestamp.

**27 — Medium — M — Project detail is a long sequence of summaries before history.**  
Evidence: `ProjectsScreen` composes overview, work/time, search, types, outputs, follow-ups, evidence, and then activity history. Move recent notes and tasks close to the top. Use a small number of labeled sections such as Overview, Journal, Tasks, and Time, with secondary evidence and management actions. Archive and deletion belong in management rather than competing with Continue work.

**28 — High — M — Insights does not answer a small set of questions clearly.**  
Evidence: `InsightsScreen` starts with seven range chips, then time summaries, notes and activities, daily capture rows, daily activity rows, duration rows, types, projects, tags, calendar, and blockers. Activity-by-day can render up to 366 rows inside one item. Start with a weekly overview and a small set of labeled charts or summaries; expand detailed breakdowns on demand. Prefer a bounded chart and drill-down to hundreds of rows. This is a layout and composition risk; long-history performance has not been measured here.

**29 — Medium — M — Some insight labels and scope can mislead.**  
Evidence: `BreakdownRow` displays counts even when surrounding discussion concerns time; its bar resembles progress. The calendar shows only the month containing the range end. “Projects with activity” counts approved records, while unorganized notes can exist in other projects. Label units on every visualization, display the shown month, and distinguish projects with notes from projects with approved activities. Do not imply completeness or productivity from counts alone. Carry every chart's scope into its drill-down and time history.

### Visual design and accessibility

**30 — Medium — M — Surface and action styling flatten the hierarchy.**  
Evidence: `QuietCard`, `ActivityCard`, `NoteCard`, and the saved desktop image use repeated rounded panels, outlined controls, small pills, and helper text. The dark source theme overrides only some color roles, and the saved image shows green page tones alongside purple-gray panels. Define complete semantic light/dark palettes, consistent spacing, and fewer surface levels. Keep one primary action per working area; use lighter treatment for secondary actions and overflow menus for management.

**31 — High — L — The desktop layout does not use available space effectively.**  
Evidence: `WorklogUi`, line 93, always uses a centered top bar, bottom navigation, and a single main content region. DetailWindow has a maximum width, but the main shell has no window-size layout branch or reading-width limit. The older desktop screenshot illustrates the stretched phone structure. Use side navigation, a bounded reading column, and list/detail panes where useful. Preserve selection and editing state during resizing. Reuse domain logic; verify adaptive component availability against the pinned Compose Multiplatform version before adding dependencies.

**32 — High — M — Accessibility and keyboard behavior need a focused pass.**  
Evidence: saved-view removal uses a 32dp visual button; date arrows and type-reorder buttons use glyphs without explicit action labels; several fixed Rows assume enough horizontal room; attachment zoom instructions assume touch gestures. Actual touch bounds, screen-reader output, clipping, and keyboard traversal require runtime checks. Add descriptive semantics, wrap or stack controls, verify effective target sizes, provide visible focus and keyboard zoom, and support 200% text. A null description on a navigation icon is acceptable when the surrounding navigation item already supplies its text label; do not announce it twice.

### Settings and operational feedback

**33 — Medium — M — Settings asks users to read implementation details.**  
Evidence: [SettingsScreen.kt](../shared/src/commonMain/kotlin/com/worklog/shared/SettingsScreen.kt) is one long collection of appearance, journal, AI, notification, privacy, backup, storage, and diagnostics cards. Android Home also repeats notification status and OnePlus presentation details. Use concise settings rows that open focused sections. Show ordinary notification status in plain language, and keep detailed platform diagnostics in a separate troubleshooting area. Preserve backup visibility and the distinction between local storage and a backup.

**34 — Medium — M — Feedback and destructive actions are inconsistent.**  
Evidence: `WorklogUi.perform`, line 72, routes many unrelated failures into one generic alert; templates and saved views delete immediately, while other objects use confirmation. Some forms close before an asynchronous save has succeeded. Keep field errors next to their fields, retain edit values on save failure, and make retry specific to the operation. Provide undo for reversible template/view deletion. For permanent deletion of a note and linked activities, retain a clear consequence summary and explicit confirmation. Restore must continue to explain that it replaces the current journal.

## Proposed navigation and screen structure

### Primary destinations

| Destination | Purpose | Default content | Secondary access |
| --- | --- | --- | --- |
| Today | Capture and resume current work | Composer, recent entries, active timer | Drafts, optional context, review indicator |
| Journal | Find and read work history | Chronological entries with search | Date range, filters, Calendar, reflections |
| Projects | Continue grouped or standalone work | Recent/pinned projects and a labeled Tasks route | Standalone tasks, archived work, project management |
| Insights | Understand a chosen period | Weekly overview with explicit units and sources | Project/type breakdowns and detailed time history |

Use a labeled Settings action consistently in the toolbar or side navigation. Avoid a new general “More” destination that simply becomes another collection of hidden features. If user testing shows standalone tasks are the dominant daily behavior, reconsider their navigation prominence; do not assume the journal must become a full task manager.

“New note” opens the same composer from any destination and returns to its origin after saving or dismissing. Existing unfinished drafts remain available. The active timer occupies a consistent shell location; it does not move the list when seconds change.

### Suggested compact Today layout

```text
Today                                      Settings
Friday, 27 November                        Drafts 2

What did you work on?
┌─────────────────────────────────────────────────┐
│ Write a quick note…                             │
│                                                 │
└─────────────────────────────────────────────────┘
Attach       Details                     Save note
Saving to Mobile app · Debug              Clear

Recent entries                           Journal →
  Fixed retry handling                    14:20
  Investigated startup delay              11:10
  Read the new API documentation          09:30

Review suggestions 3 →

Mobile app · Retry handling         00:24:18
Pause                                      Stop
Today          Journal          Projects   Insights
```

This is a proposed structure, not a rendered or tested screen. “Saving to” appears only when context is selected. The timer strip appears only for an active or paused timer. Without a timer, offer a compact Start timer action. The exact placement must be checked with the keyboard open and large text; saving must remain reachable.

### Other screen changes

| Screen | Proposed hierarchy |
| --- | --- |
| Journal | Search → effective date/scope → active filters → chronological entries |
| Note detail | Note text and attachments → concise organization status → related activities → metadata/history on demand |
| Suggestion review | Proposal and relevant warnings → editable context → source evidence → Save suggestion, Skip, Later |
| Project detail | Project identity → recent notes/tasks → clearly labeled Journal, Tasks, Time sections → management menu |
| Task detail | Title/status → Add note and Start timer → recent timeline → full history and evidence filters |
| Time history | Date/scope → separate source totals → chronological entries with source badges → corrections in detail |
| Insights | Period → notes/work overview → time by source → bounded project/type charts → detail links |
| Settings | Appearance, Journal, Optional AI, Notifications, Backup and storage, About |

For AI review on desktop, show proposal and original note in adjacent panes. On phones, provide an accessible source expansion near the field it supports. Approval must remain deliberate even when the interface becomes shorter.

## Visual design specification

The proposed direction is a calm professional journal: readable text, restrained teal emphasis, neutral surfaces, and clear editing controls. Retain the familiar accent if desired; changing brand colors alone will not resolve the navigation and workflow issues.

| Element | Proposed rule |
| --- | --- |
| Typography | Start with 16sp reading text, 14sp secondary text, and 20–24sp screen titles; use relative scaling and verify large fonts |
| Spacing | Use a small shared scale such as 4, 8, 12, 16, 24, and 32dp; 16dp phone page padding and more space on wide windows |
| Reading width | Bound note text to roughly 60–80 characters per line where practical; use additional width for useful panes |
| Surfaces | Base page, editing surface, and raised/selected surface; avoid putting every label or section in a card |
| Shapes | Establish a small radius scale; use shape to distinguish fields, entries, and temporary surfaces |
| Actions | One filled primary action per area; tonal/outlined secondary action; text or overflow treatment for occasional management |
| Entry rows | Stable title or excerpt, readable date/time, limited context, one clear state indicator; expand details after opening |
| Badges | Reserve pills for useful context and status; avoid turning every tag into a prominent button-shaped object |
| Dates | Display localized dates such as “Today” and “27 Nov”; preserve full dates in detail and accessible descriptions |
| Durations | Use consistent human-readable units; timer seconds belong to the live timer rather than every summary |
| Icons | Use a consistent icon family; give unfamiliar standalone actions a text label or tooltip |
| Motion | Use brief, purposeful transitions and respect reduced-motion preferences where supported; avoid focus-triggered layout jumps |

Define all relevant color roles for both themes, including containers, outlines, text, selected state, success, warning, and error. Validate actual foreground/background pairs rather than judging colors in isolation.

### Accessibility acceptance criteria

Android recommends an effective interaction target of at least **48dp**; Compose may expand touch targets beyond the drawn control, so a 32dp visual element alone does not prove a failure. Inspect actual bounds and spacing, particularly nested chip actions. See [Compose accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults).

Use WCAG contrast criteria as a design benchmark for this native app: at least **4.5:1 for ordinary text**, **3:1 for qualifying large text**, and **3:1 for essential non-text control/state information against adjacent colors**. Inactive controls have different treatment under these criteria. This audit does not certify conformance. See [text contrast](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html) and [non-text contrast](https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html).

- At 200% text size, core actions remain visible or reachable by scrolling; no essential action depends on a clipped horizontal row.
- TalkBack announces each entry's identity and state, each date control's full action, and each reorder action's purpose.
- Focus moves into a newly opened editor and returns to its launching item. Save errors move or announce focus appropriately.
- Tab, Shift+Tab, Enter, and Escape provide predictable desktop operation; editing text never triggers an unrelated shortcut.
- Add desktop shortcuts for new note, search, and save where they do not conflict with text input; expose them in menus/tooltips.
- Make timer state understandable through text and controls as well as color. Avoid announcing the elapsed counter every second.
- Offer zoom in, zoom out, and reset for attachments alongside pointer/touch gestures.
- Test narrow portrait, landscape, split-screen, and resized desktop windows. Side navigation and multiple panes should follow available window space, consistent with [Android adaptive navigation guidance](https://developer.android.com/develop/adaptive-apps/guides/build-adaptive-navigation).

## Language and state design

Use everyday language while preserving the underlying distinctions in data.

| Current wording | Proposed wording or treatment |
| --- | --- |
| Quick capture | New note, or the composer prompt alone |
| Work item | Task, after confirming that this term fits the user's intended use |
| Capture context | Project and type |
| Organise with local model | Suggest details with AI |
| Approve & save | Save suggestion in AI review; Save entry for manual organization |
| Explicit duration | Time stated in note, when describing activity duration |
| Manual exact | Manually added time · exact |
| User-estimated | Estimated time |
| Continue work | Start timer when that is the action it actually performs |
| No reliable suggestions | Note saved · AI could not suggest details |
| Could not complete this action | Name the action, explain the recoverable condition, and offer its next step |

Do not rename different data sources to one ambiguous “Time” value. Similarly, a task, a timer summary, and a journal note should not become the same record just to simplify labels.

| State | What the user should understand | Available next action |
| --- | --- | --- |
| Draft | Text is retained, but is not yet a journal entry | Save note or continue later |
| Saved | The note is safely in the journal | Open, edit, or optionally organize |
| AI queued/running | The note is already saved; suggestions are pending | Continue working or stop processing |
| Suggestions ready | Suggestions have not been applied | Review now or later |
| Partially reviewed | Some suggestions were saved or skipped | Continue the remaining review |
| No suggestions saved | Review or processing produced no accepted details | Keep the note or organize manually |
| AI failed/interrupted | The saved note remains usable | Retry or organize manually |
| Timer paused | No additional active time is accumulating | Resume, stop, or inspect |
| Timer interrupted | A gap cannot be verified | Resume from now or finish with recorded time |
| Entry revision changed | Structured details may need another review | Inspect the current note and related activities |

First use should have one short invitation to write a note, a brief local-storage explanation, and optional setup afterward. Do not require project creation, AI setup, notifications, or a timer. Empty search results should explain the current scope and offer Clear filters; an empty day should offer a note without judging how much the user worked.

## Implementation priorities

### Phase 1 Daily friction fixes

Address findings **01, 02, 04, 05, 09, 10, 12, 16, 19, 20, and 34** with localized changes where possible. Introduce capture-first ordering, grouped optional controls, direct project-note opening, scoped time-history entry, safer editor dismissal, clear model readiness, and consistent confirmation.

Acceptance: saving a simple note requires no metadata selection; project-note cards open directly; time links retain their scope; the most recent note remains clickable during save confirmation; failing a save leaves edited values available. Check the same paths with the keyboard open.

### Phase 2 Navigation and review structure

Address findings **06, 07, 08, 11, 13, 17, 18, 21, and 24**. Build a coherent navigation/return model, persistent timer access, a dedicated composer, a short review surface, and a separate filter sheet. Agree on the few new interaction patterns before converting every detail screen.

Acceptance: users can start, pause, resume, switch, and stop while browsing; Back returns to the launching screen; reviewing one suggestion does not require scrolling through empty advanced fields; skipped suggestions never appear to have been saved. Keep interrupted recovery explicit.

### Phase 3 Journal consistency and useful summaries

Address findings **03, 14, 15, 22, 23, 25, 26, 27, 28, and 29**. Establish stable journal identity, coherent note/activity relationships, compact project cards, complete task timelines, and a bounded Insights overview. Note-level tags/pins may require additive persistence changes; evaluate them separately from purely visual changes.

Acceptance: organizing a note does not make its source hard to find; multiple activities remain discoverable; every history cap has continuation; all charts name their units and open the corresponding scope; time totals remain separated and traceable.

### Phase 4 Visual system and platform completion

Address findings **30, 31, 32, and 33**, while applying basic accessibility requirements throughout earlier phases. Implement complete theme roles, shared spacing/type/action rules, adaptive desktop layout, settings structure, and keyboard/assistive-technology support.

Acceptance: consistent component behavior in both themes; measured contrast and effective touch bounds; complete core tasks with TalkBack and keyboard; readable narrow/large-text screens; desktop resizing preserves drafts and selection.

These phases describe order and scope, not fixed calendar estimates. Each phase should deliver an independently usable improvement and receive workflow verification before expansion.

## Validation plan

### Task based usability sessions

Use a small initial group of approximately five representative users, including frequent note capture, timer use, and desktop use; then repeat after fixes. Include at least one dedicated accessibility session. Use synthetic work data, record results locally with consent, and avoid adding telemetry to the product.

| Task | Proposed target | What to observe |
| --- | --- | --- |
| Save a short supplied note | No setup and no forced metadata; at most open, focus, and save | Hesitation, mistaken required fields, clear save confirmation |
| Find a supplied note from yesterday | Within 20 seconds | Search scope, date selection, wrong result openings |
| Attach a document to a new note | Complete without coaching | Discovery, import state, failed/canceled picker recovery |
| Create a task and add a note | Preserve an unrelated unfinished draft | Context clarity and return behavior |
| Pause/resume a timer from Journal | One visible timer action for each | Discoverability and correct timer identity |
| Stop a timer without writing a summary | Immediate stop; summary optional | Whether completion feels blocked by review |
| Save one correct AI suggestion | Within 20 seconds for a short supplied case | Evidence comprehension, unnecessary field editing |
| Skip every suggestion | Clear outcome that none were saved | Misunderstanding of reviewed versus approved |
| Correct manual time and cancel an edit | Accurate total and original context restored | Error messages, data preservation, navigation |
| Read the weekly overview | Correctly explain separate time sources | Confusion about overlap, estimates, and activity counts |

The time thresholds are proposed usability targets, not current measurements. Compare before and after using the same tasks and synthetic dataset. Record completion without help, time, wrong turns, errors, and a simple ease rating. Use small-sample results to identify problems rather than claim statistical certainty.

### Functional and visual verification

Test meaningful behavior around draft preservation, direct opening, return scope, dirty editor dismissal, review progress, active timer state, and separate time totals. Use screenshots for representative layout states rather than tests that merely restate component implementation.

Cover an empty journal, a busy day, long text/project/task names, many tags, multiple suggestions, no model, processing failure, attachment import failure, paused/interrupted sessions, and large histories. Test light/dark/system themes, 200% text, phone landscape, keyboard-open capture, and at least one narrow and one wide desktop layout.

The existing handoff's unfinished 0.6 verification remains a separate release prerequisite. This audit does not replace migration, backup, timer, notification, or device regression checks.

## Foundations to preserve

The redesign should retain durable drafts, exact original wording and revision history, local attachments, explicit approval of AI suggestions, useful manual workflows without a model, and independent timer/manual/estimated/activity time. Preserve paused and uncertain gap handling, session correction history, local backup and replacement-restore semantics, and private notification defaults.

Most of the first usability improvements can be made in presentation and navigation. A simplified interface does not require removing historical detail, flattening time sources, resetting the database, or rebuilding the application in another stack.

## Source map

| Source | Relevant responsibility |
| --- | --- |
| [WorklogUi.kt](../shared/src/commonMain/kotlin/com/worklog/shared/WorklogUi.kt) | Shared shell, navigation state, feedback, draft entry, modal transitions, processing queue |
| [HomeScreen.kt](../shared/src/commonMain/kotlin/com/worklog/shared/HomeScreen.kt) | Capture hierarchy, summary, sessions, recent work, follow-ups |
| [CaptureRepository.kt](../shared/src/commonMain/kotlin/com/worklog/shared/CaptureRepository.kt) | Draft defaults, durable capture, retained context |
| [JournalScreen.kt](../shared/src/commonMain/kotlin/com/worklog/shared/JournalScreen.kt) | Modes, filters, saved views, date controls, result layout |
| [JournalLogic.kt](../shared/src/commonMain/kotlin/com/worklog/shared/JournalLogic.kt) | Note/activity inclusion rules, review state, search and time aggregation |
| [EntryEditors.kt](../shared/src/commonMain/kotlin/com/worklog/shared/EntryEditors.kt) | Saved-note dialog, activity editing and suggestion review |
| [DetailScreens.kt](../shared/src/commonMain/kotlin/com/worklog/shared/DetailScreens.kt) | Generic detail window, activity detail, reflection and template editors |
| [WorkItemUi.kt](../shared/src/commonMain/kotlin/com/worklog/shared/WorkItemUi.kt) | Task choice, browser, editor, detail and work-time summaries |
| [TimeEntryUi.kt](../shared/src/commonMain/kotlin/com/worklog/shared/TimeEntryUi.kt) | Manual time, time history, timer switching |
| [SessionReviewUi.kt](../shared/src/commonMain/kotlin/com/worklog/shared/SessionReviewUi.kt) | Unfinished 0.6 session review and recovery UI |
| [ProjectsScreen.kt](../shared/src/commonMain/kotlin/com/worklog/shared/ProjectsScreen.kt) | Project list, summary/detail hierarchy, note-opening behavior |
| [InsightsScreen.kt](../shared/src/commonMain/kotlin/com/worklog/shared/InsightsScreen.kt) | Report ranges, totals, daily and categorical breakdowns |
| [SettingsScreen.kt](../shared/src/commonMain/kotlin/com/worklog/shared/SettingsScreen.kt) | Theme, model, notifications, backup, storage, diagnostics |
| [UiComponents.kt](../shared/src/commonMain/kotlin/com/worklog/shared/UiComponents.kt) | Entry cards, context pickers, badges, breakdown rows and icons |
| [CaptureUi.kt](../shared/src/commonMain/kotlin/com/worklog/shared/CaptureUi.kt) | Attachment picker, tiles, preview, zoom and file actions |
| [MainActivity.kt](../app/src/main/java/com/worklog/app/MainActivity.kt) | Current Android entry point into shared UI |
| [Desktop Main.kt](../desktopApp/src/main/kotlin/com/worklog/desktop/Main.kt) | Linux entry point and platform file dialogs |
| [Upgrade handoff](UPGRADE_HANDOFF.md) | Delivered/source version distinction and retained interaction-test evidence |

The source locations refer to the working tree inspected on the audit date; later implementation changes may move them.
