# Worklog 1.0.1 handoff

Updated 2026-11-27. Worklog 1.0.1 targets Android 8+ (ARM64) and Linux x86-64, uses Room schema 8, and has Android version code 16. It supersedes the v1.0.0 handoff below. The source branch, signed patch packages, `v1.0.1` tag and GitHub release are published. See `docs/DEFAULTS.md` for the minimal defaults and `docs/RELEASE_1.0.1.md` for verification.

## Current product state

- Home is capture-first. Notes persist locally before AI; project/type/tag details are optional. Work session controls remain visible, while capture tags now stay collapsed until “More options” is opened.
- The Journal supports note and activity history, date browsing, search, project/work-type/tag filters, session context and original-note provenance. Projects and work items provide scoped history.
- Work types and tags are different: one optional work type plus one optional capture tag. The starter catalog is the compact data-analysis/general list in `docs/DEFAULTS.md`.
- Ten starter templates use short prompts. Upgrades refresh built-in template outlines while preserving customized and user-created templates. Obsolete work types are archived rather than deleted; tags still used by saved records remain available.
- Work sessions, manual exact time and user estimates remain separate; unknown time is not inferred. Insights provides source-separated summaries and interactive chart drill-down.
- Local GGUF organisation is optional, can run in a visible background queue and cannot gate capture. Notes, attachments, projects, labels, templates, settings and model files remain local.
- Settings → Start from scratch requires typing `RESET`; it clears recorded notes, activities, time, sessions, work items, projects, journal attachments, reflections and saved views. It preserves tags, work types, templates, the model preference and app settings. The operation was exercised on the connected OnePlus and its retained defaults checked.
- Android share intake, image/document attachments, local backup/restore, optional session notifications and Android Live Updates support are present. OxygenOS presentation remains device/firmware-controlled.

## Latest verification

- v1.0.1 shared suite: 165 passed, 0 failed, two opt-in native-inference tests skipped. Android local unit suite: 10 passed. Lint and debug/release/instrumentation APK builds passed. Signed release packaging completed.
- The APK passed Android APK Signature Scheme v2 verification and SHA-256 checks; its manifest has no `INTERNET` permission. The Linux package initialized a clean Room 8 database with 13 starter work types, valid SQLite integrity and no foreign-key violations.
- OnePlus 11R: `adb install -r` updated the existing installation successfully; Worklog launched with journal content visible. Automated shared migration tests verify work-type references, used tags, custom templates and history preservation. The release is non-debuggable, so a private database audit is unavailable after installation.
- Earlier demo seed, before the upgrade: 6 projects, 18 work items, 170 fictional notes, 118 activities, 85 ended sessions plus one active, 19 manual time rows, 4 attachments, 14 reflections and 3 saved views. The initial database integrity and foreign-key checks passed. The Worklog home still displayed today's existing notes after the upgrade.
- The earlier Android UI sweep had unresolved failures around note-detail navigation and other UI assertions. Do not describe the full device suite as passing. See `docs/RELEASE_1.0.0.md` for that sweep's historical evidence.
- No claim is made that the model is loaded, every AI suggestion is accurate, OxygenOS always shows a Live Alert pill, or the Linux UI has received a complete visual audit.

## Release status

1. Published release: [Worklog 1.0.1 on GitHub](https://github.com/madhan-karthikeyan/worklog/releases/tag/v1.0.1). It contains the signed ARM64 APK, Linux x86-64 archive, SHA256SUMS, MIT license and third-party notices.
2. Keep the private signing key and credentials backed up securely. Future Android updates must use the same signing key. Never commit credentials, model weights, databases, screenshots, backups or generated artifacts.
3. Known limitation: the earlier full Android UI sweep reported failures around some note-detail navigation and UI expectations. The full device suite is not claimed green; see `docs/RELEASE_1.0.0.md` for the original sweep evidence.

Use `docs/next_addition.md` as the product-scope checklist. Remaining optional follow-ups include an Android home widget, notification quick capture and voice/OCR; these are not included in 1.0.1. Preserve Room 8 and use only the explicit test-only demo seeder after a verified reset.
