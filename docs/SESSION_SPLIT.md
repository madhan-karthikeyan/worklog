# Parallel session ownership — 2026-11-27

The user explicitly requested this split. Both sessions share this workspace; do not restart the application or reset user data.

The split began during the 0.7 increment; that checkpoint is now installed, packaged and verified. Current verification is maintained in `UPGRADE_HANDOFF.md` and `verification.md`. UI source readiness is maintained in `UX_IMPLEMENTATION.md`.

## UI/UX session

Task `01a21ade-1aa2-73d1-bd3c-ecae45f67ef0` owns the audit implementation: Compose UI/navigation/theme, UI instrumentation, `docs/UI_UX_AUDIT.md` and `docs/UX_IMPLEMENTATION.md`. Continue the existing 0.7 changes rather than generating another application. Review `docs/UPGRADE_HANDOFF.md` for privacy and device constraints.

The current UI increment already includes composer-first Home, collapsed details, inline saved/Open note feedback, stable recent raw notes, direct project-note opening, retained time-history scope/scroll/editor origins, independent template/duplicate drafts, persistent shell timer controls and optional post-stop review. Most changes are in `shared/src/commonMain/kotlin/com/worklog/shared/`: HomeScreen, WorklogUi, SessionBar, TimeBrowseScope, TimeEntryUi, DetailScreens, WorkItemUi, ProjectsScreen, InsightsScreen and EntryEditors.

The installed 0.7.0/code7 checkpoint retains Room6. Integrated builds pass 99 ordinary host tests, zero lint errors/21 warnings, Android/test/Linux assembly and all 25 phone regressions. Packages, installed APK equality, final data/model/attachment audit and isolated packaged Linux launch pass. Exact evidence is in `UPGRADE_HANDOFF.md` and `verification.md`.

The first DailyFriction run's genuine five-pass/one-failure result is retained. The test now waits for Resume/Pause redraw and all six cases pass within the integrated 25-case run. `artifacts/ux-07-large-text-polished.png` is a synthetic screenshot inspected after the palette/responsive-navigation fix; the older `ux-07-large-text.png` remains historical. Compact AI review, Journal/filter separation, dedicated navigation/dirty-edit policy, full accessibility and adaptive desktop panes remain unfinished.

The UI session cannot run Gradle or ADB in its restricted environment. The originating session therefore owns all builds, phone/UI instrumentation, installation and 0.7 packaging; the UI session supplies stable-source notes and test expectations. The originating session must compare the final phone journal to `artifacts/pre-0.7-phone-db/snapshot.db` using the private audit helper; never restore that snapshot over newer work. Preserve actual notes, model and sessions. Test with isolated fixture data. Do not claim physical Live Alert appearance from API eligibility alone.

## Upgrade-handoff session

The originating session owns remaining non-UI upgrade work: data/repositories, time aggregation, attachment/storage failure handling, migrations/backups, AI reliability/benchmarks, core tests and `docs/UPGRADE_HANDOFF.md`. It runs Gradle/ADB from the host after the UI session marks source stable. Outgoing UI-session messages may be rejected by its tool approval, so it also records status in `docs/UX_IMPLEMENTATION.md`; the originating session reads that file and thread status. Coordinate before changing interfaces consumed by UI.

## Completion checklist and scoped parallel work

`EXECUTION_BACKLOG.md` maps all34 audit findings and remaining capture-first requirements to owners and verification gates. Root has delegated new isolated time-Insights core/tests, Android capture-failure tests and AI source-integrity validation to scoped agents; their files do not overlap the UI session. Their ready source must be tested before completion. All builds, device access, release metadata and integration remain with root.

## Coordination

Send status and proposed shared-interface edits through Codex thread messaging. Do not concurrently run Gradle, installation, instrumentation or UIAutomator. Keep `docs/UPGRADE_HANDOFF.md` under the originating session's ownership; send it verification results for integration. UI session owns its two UX documents. Coordinate README, roadmap, verification, version and packaging edits before changing them. Record actual commands/results, failed checks and remaining limitations; never imply a feature is finished solely because its screen exists.
