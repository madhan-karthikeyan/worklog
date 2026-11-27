> Latest verified checkpoint:0.8/code8 Room6,126host tests and35distinct phone regressions across runs; actual-model boundary9/10 with a known omitted-duration case. Active0.9 review/widget/shortcut source is unverified. See UPGRADE_HANDOFF.md and EXECUTION_BACKLOG.md for current owners/evidence.

# Revised milestones and acceptance gates

Current verified checkpoint: **0.7.0 / Room 6**, installed on the OnePlus11R. Android/Linux packages and 99 ordinary host tests pass. All25 phone regressions pass in one run, including six new daily-friction workflows and the previous 19 cases. Final preservation audit, package/installed hashes and isolated Linux launch pass. Broader UX audit remains ongoing in the separate UI session. The last separate real-model background workflow remains0.6; no new broad AI-quality result is claimed. Exact evidence and active ownership belong in [verification](verification.md), [UX implementation](UX_IMPLEMENTATION.md) and the [handoff](UPGRADE_HANDOFF.md).

## Implemented foundation

- Save-first raw notes, persistent drafts and source provenance, project/type selection, background AI/review with manual context authoritative. Raw notes are useful without approved activities.
- Share intake, note-level private attachments, Photo Picker/SAF/delegated camera callbacks, image/PDF previews, local backup/restore and safe abandoned-import cleanup. Actual picker launch/cancel/recreation works; physical selection/photography and wider I/O failures remain acceptance gaps.
- Home/Journal/Projects/Insights/Settings, Day/Week/Calendar/List history, managed work types/tags, search/filters, project history, pins/templates/saved views/reflections/follow-ups and no JSON report export.
- Live dashboard counter and explicit notification restoration. Current firmware reports promoted running chronometer; the earlier proof of concept visually showed the OnePlus pill. Privacy and standard paused/unsupported fallback remain.
- Optional [work items and manual time](work-items.md): task CRUD/status/pin/archive, separate task capture drafts, task-linked sessions, atomic switching, manual exact/estimated entries/edit history, source-separated cumulative totals and compatible backups. Additive schema 5 migration is installed. Schema 6 adds [session review and recovery](session-review.md): optional summary, earlier-end cutoff, confirmed exclusion/restoration, append-only history and safe interrupted-session choices.

The compact source-quoted AI pipeline passes a narrow five-case 0.4 phone gate and the unchanged real-background workflow passes on 0.6. This does not establish broad accuracy or thermal performance. AI task suggestions and automatic approval are not enabled.

## Remaining work in priority order

| Order | Work | Acceptance gate |
|---|---|---|
| Verified 0.7 | First daily-friction UX increment, persistent timer controls, coherent themes and attachment import reliability; existing work items/time/session review retained | 99 host tests and25 phone regressions pass; package/installed hashes and final preservation audit valid. Separate real-model result remains 0.6. |
| Reliability | Full capture picker/camera/lifecycle/storage-failure coverage; broader session/recovery lifecycle checks | No lost draft/file/history; no fabricated reboot gap or paused time. |
| Work-memory browsing | Richer interleaved work-item/evidence history, bulk organisation, inline project creation and recent work | Existing notes/projects/labels/templates continue working offline; manual choices win. |
| Time Insights | Daily/task/project/work-type time charts, labelled heatmap, date/type/project filters and record drill-down | Deterministic timer/manual exact/estimate metrics, unknown duration preserved, no duplicate activity/session totals. |
| Android convenience | Widget, app shortcuts, direct notification text capture; optional voice/OCR later | Entry points open the intended action, save immediately, preserve native Live Alerts/privacy. |
| Cross-cutting | Held-out AI corpus, cold/warm latency and thermal/battery measurements; accessibility, long histories, DST/reboot and offline stress | Publish measured results and failure limits, retain local/manual fallback. |

The user's [next_addition.md](next_addition.md) is preserved and remains the source specification. Stages are already authorised; no new architecture approval is needed. Do not change the stack or rewrite working screens. Android and Linux have independent local databases; Windows packaging, sync, cloud accounts and Notion are not delivered.

The original reviewed milestones below are retained as historical acceptance targets. In particular, their Markdown/JSON report-export UI was superseded by in-app Insights and `.worklog` local backup. An original gate is not a claim that its whole scope has passed.

## Development order

| Stage | Deliverable | Gate before progressing |
|---|---|---|
| **Review** | Architecture, schema, local AI strategy, session/Live Alert design, packaging and this plan | User reviews the revised plan before implementation begins. |
| **M0a — platform spike** | Small shared KMP/Compose screen and SQLite save/reopen on CachyOS and Android; Linux executable bundle and installable arm64 APK | Both artifacts launch on their targets; identify compatible pinned stable versions and package size. If KMP tooling is unsuitable, compare a similarly small Flutter spike before selecting the stack. Preserve existing source/data. |
| **M0b — notification feasibility** | Isolated Android session notification proof of concept on the actual CPH2487 firmware, with native actions and persisted session state | Record ordinary notification behavior, 36.0 API compatibility, promotion allowance, actual pill result, privacy and fallback. Outcome can be standard-only; no promise of a pill before evidence. |
| **M1 — data and raw capture** | Revised schema/migration, raw revisions, durable natural-language capture, pending processing/manual fallback | Note survives kill/reopen offline; failed/missing inference cannot prevent save; migration preserves every legacy record/association and exact raw text. |
| **M2 — local inference spike** | JNI runtime on desktop and Android; small candidate models, constrained JSON and benchmark corpus | Actual phone quality/memory/latency/thermal results; model licensing verified; CPU fallback works; no remote processing. Model choice remains open until this passes. |
| **M3 — review and organisation** | Multi-activity review, ambiguity clarification, approval, projects, journal, date/project/category/tag search | Invalid/stale JSON cannot commit; reprocessing/duplicate approval cannot duplicate history; source revision and reviewed edits are traceable. |
| **M4 — complete sessions** | Shared state machine, pause/resume/end, boot-aware time, native receiver actions and optional activity links/allocations | Same-boot recovery, reboot uncertainty, stale/duplicate actions and idle review pass on actual devices. Notification dismissal changes no session state. |
| **M5 — alert integration** | Use the proven notification path in the app, with optional Live Alerts, privacy and preferences | Re-run firmware-specific checks; no API crashes, hidden background inference or misleading promotion. Fallback remains first-class. |
| **M6 — reports and export** | Deterministic daily/weekly reports with provenance, Markdown and versioned JSON export | Exact totals match independent SQL fixtures; approximate/unknown times remain distinct; every claim traces to approved records; export failures preserve DB data. |
| **M7 — package and harden** | Signed Android APK and complete Linux executable bundle; repeatable release/test instructions | Fresh-install, upgrade/migration, offline, lifecycle and failure tests pass. A desktop installer/Windows `.exe` is tested separately if requested. |

M0b is intentionally early because unsupported OEM promotion should not be discovered after the complete app is built. It does not turn notifications into the main workflow. Full session implementation remains after capture/AI/review.

Do not attach delivery dates until M0 tooling and M2 inference measurements resolve the major unknowns. Summarize each milestone's changed files, actual build/test output, remaining failures and decision before expanding scope.

## Local model evaluation

Use at least 50 consented/synthetic notes covering the user's four examples, multiple activities, missing dates/time, approximate durations, negation, planned work, hypotheses, decisions, ambiguous project names, references, long text and instruction-like content. Annotate expected fields and source evidence by hand. Do not use confidential workplace notes for an unreviewed benchmark.

Record model and GGUF hashes, upstream/conversion licenses, runtime commit, template/schema versions, quantization, context/output limits, threads/backend, cold-load latency, first-token latency, completed-extraction p50/p95, peak process RAM/VRAM, failure rate, phone temperature and battery conditions. Compare repeated runs as well as cold runs; do not infer CUDA support while `nvidia-smi` fails.

Proposed targets for review, not measured claims:

- Raw-save acknowledgement p95 within 500 ms for ordinary notes, independently of model loading.
- At least 95% first-attempt schema-valid candidates and 90% field fidelity on the annotated corpus; all candidates still require review.
- No unsupported duration, completion or impact claim accepted by the validation/review test cases. Treat any such accepted case as a release blocker, not an average-score trade-off.
- Warm extraction p95 within 30 seconds for the declared short-note benchmark, with cancel/progress UI. Publish the actual note/output limits; test multi-activity/long notes separately.
- No out-of-memory crash or unacceptable sustained thermal/battery behavior. Record actual working-set headroom on the phone; do not treat advertised RAM/VRAM as a safe model allocation.

If a candidate misses quality, change the prompt/schema/model and repeat the corpus. If a larger model misses memory/latency, keep raw/manual fallback and revisit the runtime/limits. Do not silently substitute remote inference or describe AI organisation as finished.

## Technical risks

| Risk | Current evidence | Response |
|---|---|---|
| Cross-platform build/version compatibility | KMP Android/Linux builds and CachyOS launch passed | M0a, pin a stable compatible set, no wholesale rewrite beforehand. |
| CachyOS packaging and system libraries | Vendor Linux baselines document Ubuntu rather than CachyOS | Test a self-contained app bundle locally and a clean supported Linux environment; include runtime/native dependencies. |
| OnePlus promotion and work-session eligibility | Actual SDK 36.0 firmware showed the pill through AndroidX after system opt-in | M0b with AndroidX compatibility, true runtime gates and standard fallback. |
| Native inference build or mobile acceleration | CPU extraction validated on Linux and OnePlus; broader quality/thermal and acceleration measurements pending | Separate arm64/x86-64 builds, CPU baseline, backend-specific tests. |
| Laptop GPU unavailable | Observed NVIDIA driver/library mismatch | Keep CPU baseline; diagnose driver consistency separately before CUDA measurements. No review-stage system updates. |
| Small-model fabrication/ambiguous projects | General model capability is not extraction accuracy on these notes | Grounded schema, annotated semantic tests and mandatory approval. |
| Migration/provenance loss | Existing combined WorkEntry schema differs from proposed raw/activity split | Explicit migration, stable legacy mapping, whitespace/hash/count/relationship checks and recovery snapshot. |
| Process death/reboot and duplicate actions | UI lifetime is not session lifetime | Durable intervals, boot-aware clocks, transactional revision checks and interrupted-state review. |
| User assumes desktop/phone share records | Shared binaries do not share local files | Document independent DBs; no implicit sync, silent transfer or conflict resolution. |

## Revised product acceptance criteria

1. The Linux app and Android APK launch on their real targets without a network connection. Artifacts, versions and test environments are recorded.
2. A raw note can be saved with no project, category, duration or model configured. Exact text survives process death and reopening.
3. Capture acknowledgement is independent of inference success. Missing model, cancellation, invalid JSON, memory pressure and disk/write failure have explicit recoverable states.
4. Local extraction runs on the phone and desktop using supported per-platform binaries. No note leaves the device, and no background model loop exists.
5. A single note can produce multiple reviewed activities, with source revision, model/run metadata and user-edited fields retained. No candidate can approve itself or write directly to the DB.
6. Schema validation rejects unknown/malformed relationships and unsupported numerical claims. Stale candidates cannot overwrite revised notes; repeated approval/reprocessing does not duplicate approved history.
7. Completed/planned work, observations/hypotheses and unknown values remain distinguishable. Ambiguous projects require review or remain unassigned.
8. Project create/edit/archive/reactivate works without deleting history. Unassigned activities and raw-only notes remain useful and searchable.
9. Journal ordering and date/project/category/tag filters return fixture-verified results. Detail screens show the original source, including the revision used for approval.
10. Explicit raw-note edits preserve provenance through revisions; deletion communicates linked-record scope. Application crashes do not leave partial approvals or orphaned relationships.
11. Sessions start only by user action; pause excludes paused spans; stop freezes the total. Active elapsed time survives same-boot process recreation without per-second database writes.
12. Reboot, wall-clock changes, notification dismissal and force-stop produce the documented recovery behavior. Unknown gaps never become fabricated work time.
13. Session actions operate on committed DB state and are idempotent. Session-to-activity links do not automatically assign time, and report totals do not count the same interval twice.
14. The exact phone's Live Alert result is documented as observed, standard-only or inconclusive. Denied permissions/unsupported promotion use a clear fallback and never break capture or sessions.
15. Notifications can be globally disabled; Live Alerts and project disclosure are opt-in. Default lock-screen content is generic. Secondary reminders respect quiet hours, working hours and system restrictions.
16. Daily/weekly reports include only approved, current records and trace every claim to its source. Exact, approximate and missing duration data are reported distinctly; authoritative totals are deterministic.
17. Markdown/JSON export records the selected destination, schema version, IDs/provenance and duration qualifiers. Cancellation, partial-write and disk-full tests leave stored records safe.
18. Migration and upgrade preserve IDs/legacy mapping, existing associations, supplied fields and exact raw text. No destructive migration, implicit model download or sample history is introduced.
19. Unit/DAO/integration and real-device lifecycle checks cover the above paths. A screen's existence, schema-valid model output or resource-only compilation is insufficient evidence of completion.

## Review decisions

Review the conditional KMP recommendation, Linux-first desktop target, independent per-device databases, local model-pack import and standard-notification fallback before implementation. Windows packaging remains an optional separate target. The user approved this review and implementation proceeded; unverified acceptance gates remain open.
