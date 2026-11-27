# Work sessions and OnePlus Live Alerts

Status: implemented and tested on the connected OnePlus, 2026-11-26. An explicit database session produced a system-promoted notification and a visible front-camera pill. Native Pause and End actions updated the database and the final proof-of-concept test passed. No foreground service, overlay, accessibility service, or fake progress/navigation style is used.

## Verified device facts

Read-only ADB checks on the connected phone returned:

| Property | Observed value |
|---|---|
| Manufacturer / model | OnePlus / CPH2487 |
| SoC identifier | SM8475 |
| Android release / major SDK | 16 / 36 |
| Full SDK property | 36.0 |
| Display build | CPH2487_16.0.5.1302(EX01) |
| OPlus ROM property | V16.0.0 |
| Reported MemTotal | Approximately 14.9 GiB; not available inference memory |

The user identifies this as the OnePlus 11R with Snapdragon 8+ Gen 1. Third-party pill support is **verified on this firmware** with the documented user settings. Other firmware/device combinations remain unverified. Do not include the phone serial in shared reports.

The laptop's RTX 3050/4 GB VRAM is user-reported. `nvidia-smi` currently reports a driver/library mismatch, so CUDA availability and usable VRAM have not been established. No driver/package changes were made.

## Actual OnePlus proof of concept

The first run had notification permission but no promotion allowance: `capable=false`, `characteristics=true`, `promoted=false`. The standard ongoing-notification path worked. After enabling **Show Live Updates on Live Alerts** in Worklog's system notification settings, the device returned `capable=true`, `characteristics=true`, `promoted=true`, and the camera-area pill appeared. The setting intent is `android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS` with `Settings.EXTRA_APP_PACKAGE`; on this firmware it opens `com.oplus.notificationmanager/.AppNotificationSettingsActivity`.

The matching-APK test posted a generic session, sent its actual immutable PendingIntent Pause/End actions, checked the persisted states, and removed the test session and notifications. A development-only test/app version mismatch was corrected before the final passing run. The proof uses no real work notes. Screenshots and instrumented output are in ignored `artifacts/`.

The current adapter uses AndroidX Core 1.18.0, a monochrome notification icon, a system chronometer, and no short text override so supported system chips can show elapsed time. The OEM controls exact layout and animation. Project labels are optional and disabled by default; private visibility and a generic public version protect note/project content in locked contexts. Paused sessions request no promotion; ended sessions dismiss their notification.

## Platform feasibility and limits

Android Live Updates promote suitable ongoing notifications onto system surfaces. Eligibility includes an ongoing, user-initiated, time-sensitive activity; OEM criteria and user preferences also matter. A work stopwatch is not automatically eligible simply because it was started explicitly. A capture shortcut alone does not qualify. These are reasons for a device experiment, not reasons to imitate navigation/delivery or force a misleading notification style. [Android Live Updates guidance](https://developer.android.com/develop/ui/views/notifications/live-update).

OnePlus's [OxygenOS 16 page](https://www.oneplus.in/oxygenos16) is a product overview, not a verified developer contract for this CPH2487 firmware. No device-specific guarantee was established from the reviewed official material. The system controls pill placement, width, expansion, animation and which actions appear. Worklog must accept an ordinary ongoing notification if promotion is unavailable or inappropriate.

### The Android 36.0 / 36.1 distinction

The current platform reference lists `Notification.Builder.setRequestPromotedOngoing` as added in **36.1**, whereas this phone reports **36.0**. The installed SDK's `data/api-versions.xml` agrees. Do not guard that direct method with only `SDK_INT >= 36`. [Platform builder reference](https://developer.android.com/reference/android/app/Notification.Builder#setRequestPromotedOngoing(boolean)).

AndroidX `NotificationCompat.Builder.setRequestPromotedOngoing` is documented from Core **1.17.0**. Evaluate that official compatibility route using a pinned compatible stable Core version; it does not guarantee OEM promotion. Guard platform methods by their actual availability and record unsupported checks instead of calling missing APIs or using reflection/private interfaces. [AndroidX builder](https://developer.android.com/reference/androidx/core/app/NotificationCompat.Builder#setRequestPromotedOngoing(boolean)).

On API 36, `NotificationManager.canPostPromotedNotifications()` checks app-level allowance. It is not proof that a specific notification will be promoted or rendered as a OnePlus pill. The reference names `Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS`; guides may use different settings-action names as APIs evolve. Resolve the appropriate supported intent before offering it and fall back to app notification settings if unavailable. [NotificationManager reference](https://developer.android.com/reference/android/app/NotificationManager#canPostPromotedNotifications()).

## Proposed notification adapter

- Request runtime `POST_NOTIFICATIONS` on Android 13+ at the point the user enables session alerts. Session tracking remains usable if denied.
- Declare the non-runtime `POST_PROMOTED_NOTIFICATIONS` permission for supported promotion. User promotion settings are separate from the normal notification permission dialog.
- Use an ongoing Standard/BigText notification with a title and a low-but-not-minimum importance channel. No custom RemoteViews, colorized promotion, group-summary promotion, overlay or accessibility service. [Live Update requirements](https://developer.android.com/develop/ui/views/notifications/live-update).
- Prefer a system chronometer for active elapsed display. Set its presentation base from the current database-derived elapsed snapshot; pause switches to a fixed elapsed label. System UI may render that timer in a chip. [Chronometer behavior](https://developer.android.com/reference/android/app/Notification.Builder#setUsesChronometer(boolean)).
- Post only on user/session transitions and reconciliation, rather than rebuilding every second. The notification is a rendering of data, never a second timer authority.
- Use one stable notification identity per session, immutable explicit PendingIntents and session/revision identifiers. Pause/resume/end actions call the shared transaction layer through a short native receiver; opening/capture use activity PendingIntents. Inference never runs in a notification receiver.
- Do not set `FLAG_PROMOTED_ONGOING` directly. Observe the system-assigned flag on Worklog's own active notification where supported, and separately record whether the pill actually appears. Technical characteristics, promotion permission, promoted flag and visible OEM UI are distinct observations.

Default notification text is generic: **Worklog · Session active · elapsed**. Do not place project names or note text in the compact chip by default. Use private visibility and a generic public version for locked contexts. Project labels are opt-in; if firmware privacy behavior cannot keep them private, omit them globally. Test the lock screen before enabling richer content. [Visibility/public-version APIs](https://developer.android.com/reference/android/app/Notification.Builder#setPublicVersion(android.app.Notification)).

The expanded notification may offer content-tap Open Worklog plus Quick capture, Pause/Resume and End actions. A device may show fewer actions; the in-app session screen must always offer all controls. Pause should remove promotion and retain a standard paused notification if useful. End dismisses promotion and offers an ordinary summary/review route. Completed sessions never remain promoted as though work were ongoing.

## Session source of truth

Start only on an explicit user command. The database holds session state and active intervals; a displayed notification or an open app does not imply a work session.

| State | Allowed commands | Time behavior |
|---|---|---|
| No current session | Start, optional project | Create ACTIVE session and first active interval transactionally. |
| ACTIVE | Pause, End, Capture, Hide alert | Count the current active interval; hiding the alert changes no session data. |
| PAUSED | Resume, End, Capture | Active total stays fixed. Resume creates another active interval. |
| INTERRUPTED | Review/reconcile, End, explicitly resume | Unknown spans stay excluded until reviewed; never infer time over reboot. |
| ENDED | Review, link records | Frozen history; no timer or promotion. |

Store UTC wall times for display/provenance, plus a boot identity and monotonic start/end for each interval. On Android, `elapsedRealtime()` includes device sleep and is monotonic within a boot. [SystemClock](https://developer.android.com/reference/android/os/SystemClock#elapsedRealtime()). On Linux, use a tested boot-aware monotonic adapter, such as `CLOCK_BOOTTIME` plus the system boot ID. Do not assume a persisted JVM `nanoTime` value can be compared across arbitrary processes or boots. A future Windows adapter needs equivalent tests.

Within the same boot:

```text
displayedActiveMs = sum(closed active intervals)
                  + max(0, nowMonotonic - openInterval.startMonotonic)
```

This calculation needs no continuously executing application timer. UI ticks and the OS chronometer are display-only. A paused session has no open active interval. Persist transitions, not every-second counter increments.

Use optimistic revision/state checks so duplicate or stale action taps cannot close an interval twice, create two resumes or end another session. Notification rendering follows the commit. If posting fails, keep the real session and expose notification status in-app; never roll back recorded work because system UI rejected a pill.

### Recovery behavior

- **Background/process recreation, same boot:** reopen the same DB, compare boot identity and derive elapsed time. Native actions work without launching the Compose UI or inference engine.
- **Reboot:** old monotonic times cannot continue. Mark an open session INTERRUPTED, preserve closed intervals and any durably observed checkpoint, and ask the user to resolve the remaining unknown interval. Do not calculate work time from the wall-clock gap.
- **Paused during reboot:** preserve the known paused total; require an explicit resume. Do not silently resume on boot.
- **Wall-clock/timezone changes:** monotonic elapsed stays unchanged. Reconcile notification presentation bases and local labels without rewriting historical durations.
- **Dismissal/demotion:** do not stop the session or spam the notification back. Track session-level suppression where available; offer an explicit Show session alert action in-app.
- **Force-stop/OEM restriction:** no promise of background action delivery or automatic notification restoration while the app is force-stopped. Recover the database state on the next explicit launch. System ongoing flags do not make a process immortal.
- **Application launch without a session:** show no ongoing session alert. Global notification disable must leave capture and sessions usable.

Elapsed active-session time may include unattended/idle time. End-session review can deduct idle periods or allocate confirmed time to activities. Simply linking a note allocates nothing. Reports do not add session totals to activity totals.

## Background execution choice

Baseline: normal ongoing notifications, native action receivers and a persisted session state machine, with no always-running foreground service or wake lock. A stopwatch display alone does not justify keeping a CPU busy. Android's promotion checklist does not require a foreground service.

An optional boot receiver can mark/reconcile interrupted sessions after the user has enabled restoration; it must not start working or inference. Any later foreground service would need an actual supported long-running task/type and separate review. Do not mislabel a timer as health, location or data sync to evade restrictions. Consult the official [foreground-service overview](https://developer.android.com/develop/background-work/services/fgs) if that requirement emerges.

## Proof of concept after plan review

Build a small diagnostic APK, isolated from real journal data, using a real SQLite session row and a generic project label. First validate ordinary notification actions, then request promotion through supported APIs. Do not start the full session/AI product to conduct this experiment.

Record the exact firmware, major/full SDK, Core version, notification/channel settings, promotion allowance, characteristic checks, system promotion flag and observed presentation. Keep results in this document with screenshots containing only the diagnostic session, not unrelated notifications.

| Test | Evidence / pass condition |
|---|---|
| Start explicitly | DB ACTIVE row; no alert before Start; ordinary notification visible when permission is granted. |
| Request promotion on this 36.0 firmware | Compatibility code does not crash; allowed/unsupported APIs recorded; pill presence or absence documented independently of returned flags. |
| Background + screen lock | Elapsed display matches the DB-derived snapshot; no project/note leakage; no per-second background work. |
| Pause/resume/end from notification | Each action changes DB state once; pause freezes active time; end removes promotion. |
| Kill application process, same boot | The next action/reopen uses persisted state; elapsed remains consistent. |
| Deny notifications/promotion or disable channel | Tracking/capture still work; no repeated permission prompts; standard notification or in-app-only fallback is explicit. |
| Dismiss/demote alert | Session remains valid and the notification is not repeatedly forced back. |
| Reboot / clock change | Unknown reboot gap is excluded; synthetic clock tests preserve elapsed time. |
| Older Android environment | Unsupported APIs never execute; standard notification works. |

Decision outcomes: **pill observed**, **standard notification only**, or **blocked/inconclusive**. If promotion is rejected or the work-session use case does not meet eligibility, ship the standard fallback and retain the limitation. Do not claim success based on a screenshot mockup, SDK level, OEM marketing or a shell-posted notification unrelated to the APK.

## Secondary notification preferences

After session reliability, consider opt-in periodic nudges, end-of-day review and weekly report-ready notices. Store frequency, working hours, quiet hours, timezone and global disable locally. Respect system notification settings and avoid exact-alarm/background exemptions unless a concrete approved feature needs them.

Project ambiguity belongs primarily in the pending-review UI; a generic opt-in notice can link there. Reminders never invoke a background LLM. Report-ready notifications follow a requested report completion. No sensitive project/note content appears on the lock screen by default.
