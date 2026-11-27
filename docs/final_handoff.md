# Worklog final handoff

Worklog is versioned 1.0.0 / code 15 with Room schema 8. The current source includes the Android application, Linux desktop distribution, local-first journal, optional local AI, projects/work items, explicit timers, attachment/share intake, in-app Insights and the requested settings reset.

The stable release is published at [GitHub Releases](https://github.com/madhan-karthikeyan/worklog/releases/tag/v1.0.0). It includes the signed ARM64 APK, Linux x86-64 archive, checksums, MIT license and third-party notices. The current phone has the opt-in fictional showcase journal for Aug 27–Nov 27, 2026. Settings → Start from scratch was tested on the OnePlus: it cleared recorded work and retained the data-analysis starter labels/templates. Database integrity and foreign keys passed after both reset and reseeding.

The shared host suite passed 164 tests with two optional native-model tests skipped; Android local unit tests passed 10/10. The earlier full 78-case device sweep had UI failures; note-detail navigation selectors still need a focused runtime audit. Do not call the full device suite green. See [UPGRADE_HANDOFF.md](UPGRADE_HANDOFF.md) for exact verification and remaining follow-ups.

The demonstration journal is synthetic. All entries are marked fictional. No model weights or real user records are included in the release package. Keep the private signing key, model, device database, backups and generated artifacts out of Git. The release is complete; future updates must retain the same private Android signing key.
