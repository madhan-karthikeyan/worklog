# Worklog 1.0.0 handoff

Updated 2026-11-27. This file supersedes earlier upgrade entries below it. Worklog 1.0.0 targets Android 8+ (ARM64) and Linux x86-64, uses Room schema 8, and has Android version code 15. The signed release packages, repository push, `v1.0.0` tag and GitHub release are complete. The public release URL and assets are listed in `README.md`; verification details are in `docs/RELEASE_1.0.0.md`.

## Current product state

- Home is capture-first. Notes persist locally before AI; project/type/tag details are optional. Work session controls remain visible, while capture tags now stay collapsed until “More options” is opened.
- The Journal supports note and activity history, date browsing, search, project/work-type/tag filters, session context and original-note provenance. Projects and work items provide scoped history.
- Work types and tags are different: one optional work type plus one optional capture tag. Starter work types and tags suit data-analysis work while retaining general options such as Debug, Research, Develop, meeting and bug.
- Starter templates include general research, debugging, development, code review, meeting, learning and wrap-up templates, plus data-cleaning, SQL investigation, analysis memo and dashboard update. Versioned initialization adds missing defaults to upgraded databases without replacing user edits.
- Work sessions, manual exact time and user estimates remain separate; unknown time is not inferred. Insights provides source-separated summaries and interactive chart drill-down.
- Local GGUF organisation is optional, can run in a visible background queue and cannot gate capture. Notes, attachments, projects, labels, templates, settings and model files remain local.
- Settings → Start from scratch requires typing `RESET`; it clears recorded notes, activities, time, sessions, work items, projects, journal attachments, reflections and saved views. It preserves tags, work types, templates, the model preference and app settings. The operation was exercised on the connected OnePlus and its retained defaults checked.
- Android share intake, image/document attachments, local backup/restore, optional session notifications and Android Live Updates support are present. OxygenOS presentation remains device/firmware-controlled.

## Latest verification

- Full shared desktop suite: 164 tests, zero failures, two opt-in native inference skips.
- Android local unit suite: 10 passed, 0 failed. Shared suite: 164 passed, 0 failed, 2 optional native-inference tests skipped. Debug/release APKs, Android instrumentation APK and lint built successfully. The final signed release packaging task completed successfully after the Home simplification patch.
- The release APK passed `apksigner verify` using Android APK Signature Scheme v2. Manifest inspection confirmed no `INTERNET` permission. SHA-256 checks passed for the APK, Linux archive, MIT license and notices.
- The packaged Linux x86-64 application launched with a fresh isolated data directory; Room schema 8 initialized with 16 default work types, SQLite integrity `ok`, no foreign-key violations and no user records. This is a launch/database smoke check, not a visual desktop usability review.
- The Android 78-test sweep had 7 UI failures. Several assertions were stale around Home navigation/visibility and share-note opening; targeted follow-up runs still found note-detail navigation assertions that need a focused audit. Do not describe the entire device suite as passing.
- The reset-specific device flow passed after asserting record deletion and comparing defaults before/after. A second production reset on the OnePlus produced an empty journal while retaining 16 tags, 16 work types and 11 templates. The opt-in seeder then recreated the requested fictional Aug 27–Nov 27 history.
- Current synthetic device data: 6 projects, 18 work items, 170 raw notes, 118 structured activities, 85 ended sessions plus one active session, 19 manual time rows, 4 attachments, 14 reflections and 3 saved views. SQLite integrity and foreign-key checks pass. Every seeded note is marked fictional; no tag starts with `demo-`.
- No claim is made that the model is loaded on this device, that every note-organising result is accurate, that the OnePlus displays every notification as a Live Alert, or that every desktop layout has been manually audited.

## Release checklist

1. Published release: [Worklog 1.0.0 on GitHub](https://github.com/madhan-karthikeyan/worklog/releases/tag/v1.0.0). It contains the signed ARM64 APK, Linux x86-64 archive, SHA256SUMS, MIT license and third-party notices.
2. Keep the private signing key and credentials backed up securely. Future Android updates must use the same signing key. Never commit credentials, model weights, databases, screenshots, backups or generated artifacts.
3. Known limitation: the full earlier Android UI sweep reported failures around some note-detail navigation and UI expectations. The focused reset flow passed, but the entire device suite is not claimed green; see `docs/RELEASE_1.0.0.md`.

Use `docs/next_addition.md` as the product-scope checklist. Remaining optional follow-ups include an Android home widget, launcher shortcuts, notification quick capture and voice/OCR; these are not included in 1.0.0. Preserve the Room 8 database, do not uninstall/downgrade the connected phone, and use only the explicit test-only demo seeder after a verified reset.
