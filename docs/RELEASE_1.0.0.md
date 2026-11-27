# Worklog 1.0.0 release verification

Release version: **1.0.0**, Android version code **15**, Room **8**. Android package ABI: ARM64. Desktop package: Linux x86-64.

## Included

- Immediate offline note capture; optional local GGUF organisation with durable background processing and auto-save preferences.
- Projects, persistent work items, original-note history, tags, one primary work type, local attachments and Android Sharesheet intake.
- Explicit session timers, pause/resume, manual exact time and estimated time with separate provenance.
- Day/week/calendar Journal, project history, interactive source-separated Insights, templates and local backup/restore.
- Optional Android ongoing notifications / Live Updates. OxygenOS Live Alert presentation depends on device firmware and notification settings.
- Destructive **Clear recorded work** Settings action with exact `RESET` confirmation. It preserves work types, tags, templates, model files and app preferences.

Starter categories suit general work and data analysis. Generic tags include `bug`, `meeting`, `research`, and `testing`; domain tags include `sql`, `python`, `data-quality`, `dashboard`, `etl`, and `visualization`. General and analyst-specific templates are seeded idempotently on new and upgraded databases. The showcase seeder creates no `demo-` tags.

## Build and test evidence

Latest source build completed successfully with `:shared:desktopTest`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`, and `:app:assembleDebugAndroidTest`.

- Shared desktop tests: **164 passed, 0 failed, 2 optional native-inference tests skipped**.
- Android local unit tests: **10 passed, 0 failed**.
- Android lint: completed without errors.
- OnePlus 11R Settings reset: passed; it deleted records and retained the pre-reset work types, tags, templates and app settings in an isolated UI fixture.
- OnePlus 11R production reset: passed; empty record tables, database integrity `ok`, zero foreign-key violations; retained 16 work types, 16 tags and 11 templates.
- OnePlus 11R demo seed: passed; Aug 27–Nov 27, 2026, 6 projects, 18 work items, 170 fictional notes, 118 structured activities, 85 ended sessions plus one active session, 19 manual time rows, 4 local attachments, 14 reflections and 3 saved views. SQLite integrity and foreign keys pass. Every note is marked fictional; no tag starts with `demo-`.

The earlier 78-case Android UI sweep had failures in note-detail navigation/share selectors and other UI expectations. A focused saved-note opening test and reset test now pass, but the full Android sweep must not be described as green until its remaining cases are rerun and resolved. Android UI checks use synthetic fixtures except the separately identified, explicitly authorized demonstration seed/reset. OnePlus notification tests do not guarantee that every OxygenOS build surfaces a Live Alert pill.

## Artifacts and privacy

The signed APK, Linux tarball, `SHA256SUMS`, MIT `LICENSE`, and third-party notices are published at [GitHub Release v1.0.0](https://github.com/madhan-karthikeyan/worklog/releases/tag/v1.0.0). The APK verifies using APK Signature Scheme v2; manifest inspection found no `INTERNET` permission. An isolated launch of the Linux archive initialized an empty Room 8 database with 16 default work types, SQLite integrity `ok`, and no foreign-key violations. This is a package startup/data smoke test, not a visual desktop usability review. The GGUF model is separate and is not included. The showcase journal lives only on the development phone and is explicitly fictional; it is not part of Git or release assets. Release signing credentials, databases, backups, screenshots, model weights and build outputs are excluded from the repository.

Use `sha256sum -c SHA256SUMS` after downloading both packages. Android development APKs signed with the old prototype certificate cannot update over the stable release; preserve a backup before changing signing identity. Future stable updates must keep the release signing key private and use the same certificate.
