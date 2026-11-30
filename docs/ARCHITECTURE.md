# Architecture and future work

Dhyan is a single-module Android app using Kotlin, Compose, manual dependency
injection (`DhyanApp.Graph`), SharedPreferences, and SQLiteOpenHelper.

- `core/`: persistence, usage queries, permissions, focus and pomodoro state,
  schedule calculations, study matching, audio, and platform integrations.
- `engine/Guard.kt`: Android-independent allow/block decisions.
- `engine/GuardService.kt`: foreground polling and enforcement lifecycle.
- `engine/BlockOverlay.kt`: the Android overlay shown for a block decision.
- `ui/`: Compose screens, focus home, and schedule alarm activity.
- `app/src/test/`: JVM tests for guard rules, study rules, pomodoro, and time math.

Start new rules in pure Kotlin where practical, test their precedence, then
connect them to the service and UI. Preserve emergency/system access. Database
migrations and permission changes need explicit upgrade/device testing.

## Initial review

The supplied source includes 45 JVM tests. It had no Git metadata, license,
CI, contribution workflow, or configured release signing. The repository setup
adds these development facilities without changing enforcement behavior. Privacy
descriptions now reflect the broader visible-node scans used by video heuristics.

Remaining engineering work includes testing process death and service recovery,
database migration instrumentation, OEM alarm/background behavior, and accessibility
heuristics across browsers. Lint warnings should be triaged incrementally rather
than globally suppressed. These are future improvements, not claims of current
device coverage.

Notification holding stores package, title, body, and time locally. Treat this
database as sensitive. Android backup is disabled and the manifest does not
request INTERNET. Keep these properties explicit when proposing new features.

## Repository preparation validation

Local checks on 1 December 2026 used the existing JDK 24 and Android SDK 36
installation; CI is configured for JDK 17. All 45 JVM tests passed. Debug and
unsigned minified release APKs built successfully. Debug and release lint each
reported 0 errors, 71 warnings, and 11 hints. Device tests in the handover notes
are historical and were not repeated during repository preparation.

The bundled Gradle wrapper JAR matches Gradle's published SHA-256 checksum;
the wrapper distribution download is also pinned by checksum. The staged-file
review found no common credential patterns, APKs, signing keys, source ZIPs,
or machine-specific SDK configuration. This is not a full security audit.

GitHub workflows still need their first hosted run. Signed release publication
requires the maintainer's keystore and repository environment setup; no signing
identity was created or release published during preparation.
