# Contributing to Dhyan

Bug reports, documentation, tests, and focused feature changes are welcome.
Discuss substantial features in an issue before implementing them. Keep Dhyan
local-first, with transparent permissions and accessible system escape routes.

1. Fork the repository and create a branch from `main`, such as `feat/session-history`.
2. Follow the build instructions in [README.md](README.md).
3. Keep changes focused. Add regression tests for changed engine rules or state transitions.
4. Run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`
   (use `.\gradlew.bat` in PowerShell).
5. Add an entry under Unreleased in [CHANGELOG.md](CHANGELOG.md).
6. Open a pull request with the reason, behavior changes, and validation results.

Follow existing Kotlin/Compose conventions. Put rules that can run without
Android in testable core or engine classes; keep UI and platform services separate.
Database changes need a schema version increment and a migration that preserves
existing data. Never commit a database containing personal data.

UI, accessibility, alarms, background services, and permission changes also need
device checks. State which Android version and device you tested; JVM tests alone
cannot validate those features. Use the checklist in [INSTALL.md](INSTALL.md).

Do not change release versions in ordinary feature PRs. Maintainers update
`version.properties` when preparing a release. Contributions are distributed
under this repository's MIT license; contribute only work you may share under it.

Be respectful and constructive. Do not post personal information, harassment,
or sensitive logs. Maintainers may remove harmful content or close disruptive threads.
