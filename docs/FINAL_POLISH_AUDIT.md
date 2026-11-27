# Final polish audit — Worklog 0.12.0

Scope: current Android application and shared Linux target. Preserve the user's existing journal, model and files. This is a final pass on the current session-centred product, not implementation of every future roadmap feature.

## Corrections made

- Fixed session-linked notes disappearing from Saved captures only, reassigned-project filters and orphaned-session contexts. A matching capture always remains visible even if its session does not match.
- Session expansion respects search and record filters. Pinned, blocker, evidence and review filters no longer show unrelated session cards.
- Midnight-crossing sessions use the selected date's scope; captures from later days retain their own chronological placement.
- The Unorganised inbox excludes organised notes even with Saved captures only enabled. Session expansion can still show an organised note's original capture.
- Recent project sorting includes raw captures, sessions and manual time, independent of AI approval.
- Correct singular/plural labels, clearer queue wording, wrapping manual-time options and wrapping stopped-session controls.
- Retained soft glass-style controls/cards, floating dock underlap, inner scrolling clearance and original note provenance. No additional animation or blurred text.

## Data protection and model controls

Android Settings provides **Start from scratch → Clear recorded work**, protected by an exact `RESET` confirmation. It removes saved notes/revisions, organised activities, sessions and intervals, manual time, projects and work items, imported journal attachments, reflections, saved views and queued extraction history. It preserves work types, tags, templates, selected local model, appearance and other app preferences. Template links to cleared projects are detached. The operation uses the Worklog repository and remains undoable only through a backup made beforehand; it does not uninstall the app or clear Android permissions.

Existing Backup & restore remains separate, validates the backup and warns before replacing the journal. Backups do not include model weights. Backups and original files saved outside Worklog are not removed by app-data reset.

The reset confirmation is exercised with a fake platform callback against an isolated journal, including cancel, incorrect confirmation, successful dispatch and failure feedback. **The real installed journal is never reset during verification.** Desktop reset is not exposed; desktop backup/restore remains available.

Clear cache removes temporary files, not the saved journal. Room uses Android's database directory; imported evidence and models use private persistent files storage. Unsaved camera temporary files may be lost if cache is cleared before import. Clear storage / Clear data deletes the saved journal, settings and imported files/models. The app explains this distinction.

Local AI Settings shows the full selectable selected-file path and a header/readability availability check. “Loaded on device” describes the imported available file, not permanent inference residency. Native inference loads weights for a run and releases them afterward. Missing/unreadable files show an actionable status. The Settings check never loads model weights or promises extraction quality.

## Verification boundaries

Build/test/device results and packaged checksums are recorded in [final_handoff.md](final_handoff.md). Automated UI tests use isolated databases, fake reset callbacks or precisely identified temporary fixtures. The user's data is compared before and after the update.

Physical OxygenOS pill rendering, model quality across arbitrary notes, sustained thermal/battery behaviour, every screen-reader/palette combination and long-history stress are not certified by this audit. One attachment payload already missing before this update remains a historical limitation; do not reset/restore older snapshots to try to recover it. Widgets, passive tracking, voice/OCR, sync and other future roadmap features are not claimed complete.
