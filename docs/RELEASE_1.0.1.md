# Worklog 1.0.1 verification

Worklog 1.0.1 is a defaults-and-template patch release. It does not change the Room schema. It adds a one-time migration that updates bundled starter defaults while retaining customizations and record relationships. The exact catalog is documented in [DEFAULTS.md](DEFAULTS.md).

## Verification

The shared desktop suite passed **165 tests** with **2 opt-in native-inference tests skipped**. This includes a clean-install assertion for the exact starter catalog and an upgrade test for renamed work types/templates, retained custom items, retained tags in use, and preserved note links. Android unit tests passed **10/10**; lint and debug/release/instrumentation APK builds completed successfully.

The signed ARM64 APK and Linux x86-64 archive passed SHA-256 checks. APK Signature Scheme v2 verification passed. Manifest inspection confirmed there is no `INTERNET` permission. An isolated Linux launch initialized a clean Room 8 database with 13 work types, integrity `ok` and no foreign-key violations. The release APK installed over the existing OnePlus 11R app with `adb install -r` and the application launched with its existing journal visible. The release build is non-debuggable, so the debug-only database audit helper cannot inspect its private DB; migration integrity is covered by the shared test above. This phone check confirms install/update and launch, not every screen or all Android UI tests.

The APK, desktop archive, checksums, MIT license and third-party notices are published at [GitHub Release v1.0.1](https://github.com/madhan-karthikeyan/worklog/releases/tag/v1.0.1).

The full Android UI suite was not green at the v1.0.0 checkpoint; see [1.0.0 verification](RELEASE_1.0.0.md). The limitations remain applicable unless this document says otherwise.
