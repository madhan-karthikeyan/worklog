# Worklog 1.0.0 — Stable

Worklog 1.0.0 is a local-first professional work journal for Android (ARM64) and Linux (x86-64).

## Downloads

- `Worklog-1.0.0-android-arm64.apk` — Android 8 or later, ARM64.
- `Worklog-1.0.0-linux-x64.tar.gz` — self-contained Linux x86-64 desktop distribution.
- `SHA256SUMS` — verify downloads with `sha256sum -c SHA256SUMS`.
- `LICENSE` — Worklog source is MIT-licensed. Third-party components retain their own licenses; see `THIRD_PARTY_NOTICES.md`.

## Highlights

- Capture notes immediately and browse them without depending on local AI.
- Organise work with projects, work items, one primary work type and optional tags.
- Track sessions with pause/resume, manual time, duration provenance, recovery and project/task associations.
- Browse the journal by date, search/filter records and view interactive in-app insights.
- Attach local images/documents, receive Android Sharesheet content, and create local backups.
- Optionally run a user-imported local GGUF model for note organisation.
- Reset recorded work while retaining work-type, tag and template defaults.

## Privacy and platform notes

No model weights are bundled. Notes, attachments and model inference stay local; the APK does not request Android network access. Android Live Updates and OnePlus Live Alerts depend on OS/device support and notification settings. OxygenOS does not guarantee the pill presentation on every compatible-looking device.

## Verification

Shared tests passed 164/164 (two opt-in native-inference tests skipped); Android local unit tests passed 10/10. APK signature and checksums were verified. The Linux archive passed an isolated startup/database smoke test. The earlier full Android UI-device sweep had unresolved UI assertion failures, so the full device suite is not claimed green. See `docs/RELEASE_1.0.0.md` for detailed evidence and limitations.
