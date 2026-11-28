# Worklog 1.0.2 Release Notes

Worklog 1.0.2 introduces isolated Work and Demo profiles, session-free quick capture, task session timer linking, icon-only dock navigation, and expanded automated test coverage.

## What's New in 1.0.2

- **Isolated Multi-Profile System:**
  - Create, edit, switch, and delete custom profiles (Work and Demo by default).
  - Each profile uses its own independent SQLite database (`worklog.db` and `worklog-profile-<id>.db`), keeping projects, notes, sessions, and attachments strictly isolated.
  - Profile switching requires pausing or stopping running timers.
  - Automatically synchronizes shared tags, work types, templates, and tag colors across profiles.

- **Session-Free Quick Capture:**
  - Capture raw notes and thoughts immediately from Home without needing an active timer or session.
  - Notes save locally in milliseconds, independent of LLM organization.

- **Task & Timer Provenance:**
  - Timers started from a Work Item retain task association across task switching and note capture.
  - Task notes appear in cumulative work-item detail history and time reports.

- **Refined Navigation Dock & Layouts:**
  - Clean icon-only floating capsule dock navigation with active tab pill highlight.
  - Improved top spacing and layout breathing room across Home, Journal, Projects, Insights, and Settings.

- **Insights Capping & Performance:**
  - Bounded 14-day preview for daily activity breakdowns with Journal drill-down.
  - Isolated background AI queue timer state to reduce recomposition.

- **Expanded Automated Testing:**
  - 182 passing unit tests covering multi-profile database isolation, catalog sync, active-timer switch guards, attachment preservation, and capture workflows.
