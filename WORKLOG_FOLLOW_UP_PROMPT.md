# Worklog — follow-up prompt for the existing Antigravity conversation

Use this as a continuation of the existing Worklog project. Inspect the repository and read `README.md`, `docs/architecture.md`, `docs/live-alerts.md`, `docs/roadmap.md`, and `docs/verification.md`. Preserve useful implementation and data; do not restart from an empty project.

## Required product revision

Worklog is a local-first professional work journal. Make natural-language capture and local AI-assisted organisation core requirements. Save exact raw text before inference; validate candidate JSON; let the user review/edit/approve one or more activities. Preserve provenance and uncertainty. Never invent durations, completion, outcomes or impact. Raw/manual capture must work without a model.

Provide a desktop executable bundle for the development PC, which runs CachyOS, and a separate Android APK. Shared code does not imply shared device data; automatic PC/phone synchronization is outside scope. Compare Kotlin Multiplatform/Compose, Flutter and Python/Kivy before choosing. The repository's proposed recommendation is KMP/Compose with Room/SQLite and a replaceable llama.cpp adapter, subject to a small desktop/Android packaging experiment.

Add explicit work sessions with DB-authoritative state and boot-aware elapsed time. Do not equate timer time with confirmed activity time. Investigate official Android Live Updates and OnePlus Live Alerts; use an ordinary ongoing-notification fallback when unsupported. No overlays, accessibility tricks or fake navigation/progress categories.

The connected phone was read-only verified on 2026-11-26 as OnePlus CPH2487, Android 16, API 36/full SDK 36.0, build `CPH2487_16.0.5.1302(EX01)`. Pill compatibility has not been tested. Current API documentation lists the platform promotion-builder setter at 36.1; investigate the official AndroidX compatibility route and guard actual API availability. Do not promise that Android 16 or OxygenOS branding guarantees a pill.

Evaluate small quantized local models on both the phone and the user's RTX 3050/4 GB laptop. CPU is the baseline: the current `nvidia-smi` check reports a driver/library mismatch. No inference speed, GPU/NPU compatibility or model memory fit has been measured. Keep models configurable and separately imported with verified licenses/hashes.

Include projects, raw-note revisions, approved activities, tags, extraction provenance, sessions, session/activity links and local preferences in the revised relational design. Generate daily/weekly reports from approved records with deterministic totals and traceable claims. Export Markdown and versioned JSON to user-chosen local destinations.

Defer Notion, voice, cloud services, automatic activity collection and team features. Secondary reminders must be optional, respect quiet hours and never trigger unattended model inference.

## Review-stage deliverables

Update the integrated documents and present:

1. Stack recommendation with alternatives and platform-specific code boundaries.
2. Architecture, schema/relationships and preservation/migration of existing records.
3. Raw-save → extraction → validation → review → approval flow and failure recovery.
4. Local model/runtime candidates, per-device build requirements and benchmark gates.
5. Work-session lifecycle, reliable timing, privacy and firmware-specific Live Alert experiment.
6. Separate Linux desktop, optional Windows executable and Android APK packaging plans.
7. Risks, small proof-of-concept milestones and testable acceptance criteria.

**Do not implement the full application or change its stack until I have reviewed the revised plan.** The existing source is a prototype, not evidence that the revised requirements or the original Android runtime acceptance tests already pass.
