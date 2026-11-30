# Dhyan

A local-only screen-time guard and study focus app for Android. Dhyan gives
distracting apps a daily budget, runs focus sessions that hold, and draws a
full-screen block instead of sending a notification you can swipe away.

The 1.1 update adds the study layer: website and YouTube rules, pomodoro,
notification holding, an optional focus home, split-screen blocking, original
focus soundscapes, themes and richer schedules. Everything still runs on the
phone, with no account, backend, billing or subscription.

Dhyan is an independent project and is not affiliated with other screen-time
apps. Only the Dhyan source and assets are included in this repository.

- **Package:** `app.dhyan`
- **Version:** see `version.properties` (source snapshot: 1.1)
- **Min / target SDK:** 26 / 36
- **Stack:** Kotlin, Jetpack Compose (single `:app` module), hand-written
  `SQLiteOpenHelper`, no Room/KSP/Hilt, no analytics, **no `INTERNET`
  permission at all**
- **License:** MIT; see [LICENSE](LICENSE)

## What is new in 1.1

- **Study tab** — block or allow domains, allow specific YouTube channels,
  invert the rules with productive mode, hold notifications, and close
  Shorts/Reels during focus.
- **Real pomodoro** — configurable focus block, short break, long break and
  rounds, with automatic breaks and a prepared next round.
- **Stronger focus protection** — per-session allowed apps, block every app,
  optional focus home, notification holding and split-screen/popup blocking.
- **Focus soundscapes** — brown noise, rain and a deep drone, synthesised on
  the device. Nothing is downloaded or looped from another app.
- **Four themes** — Midnight, Forest, Ember and Ocean. The block overlay uses
  the same palette as the app.
- **Richer schedules** — lock-in, hold notifications, focus home and a
  full-screen start alarm, in addition to name, days, time and duration.
- **Study goal and exam label** — a daily goal on Today and a "Preparing for…"
  line, both local.
- **Database v2** — in-place migration from the 1.0 database; existing limits
  and session history survive the update.

## What works

### Today

Screen time, time lost to distracting apps, focused time, all-time sessions,
streak, daily study-goal progress, per-app breakdown and daily limits. The
screen refreshes while a session is running.

### Focus

- **Timer** — 15, 25, 45, 60 or 90 minutes.
- **Stopwatch** — open-ended; cannot be locked in.
- **Pomodoro** — focus block 15/25/45/60, short break 3/5/10, long break
  10/15/20/30, and 2–6 rounds. Breaks start automatically; the next focus block
  waits for you to resume. The final long break ends the session.
- **Lock me in** — no pause and no early end during focus blocks. Breaks remain
  manageable, and a stopwatch cannot be locked.
- **Session label and tag colour** — a short name for the session, kept in
  history.
- **Allowed apps** — choose apps that stay available for that session.
- **Block every app** — everything except system essentials and the allowed
  list.
- **Focus home** — optional replacement home screen that shows only allowed
  apps (plus dialer and clock) while a session runs.
- **Hold notifications** — collect distracting notifications and show one
  digest after the session.
- **Focus sound** — brown noise, rain or deep drone, with a volume slider.
- **Schedules** — start a named session on chosen weekdays at a chosen time,
  with optional lock, notification holding, focus home and a start alarm.

### Study

- **Website rules** — block a domain during focus, mark it allowed for
  productive mode, or make a block strict. Matching includes subdomains.
- **YouTube study mode** — only listed channels play during focus. The home
  feed is blocked, and an unlisted channel gets the block screen. If Dhyan
  cannot read a channel label it leaves the screen alone rather than interrupt
  a legitimate lecture.
- **Productive mode** — the inverse rule: only listed sites and channels are
  allowed. Everything else is blocked and strict.
- **Hold notifications** — calls, alarms, navigation and ongoing/system
  notifications always pass; distracting ones are held locally and listed in
  the Study tab.
- **Close Shorts and Reels** — optional accessibility heuristic for YouTube,
  Instagram, TikTok, Facebook, X and Reddit, only during focus.
- **Held-notification inbox** — review or clear what was collected.

### Limits

A daily budget per app, editable any time, with a +5-minute snooze from the
block screen. Strict mode removes the snooze for one hour or until the end of
the day. The app picker lists installed launchable apps.

### Settings

Guard switch, focus home default, split-screen/popup blocking, uninstall
protection, every permission row with a Fix action, theme picker, daily study
goal and exam label, and an About card.

## How enforcement works

```
GuardService (foreground, ~1 s tick)
   ├─ UsageRepo.foregroundNow()  → package in front
   ├─ Guard.evaluate(...)        → pure decision: allow / block(reason)
   ├─ BlockOverlay.show(...)     → TYPE_APPLICATION_OVERLAY window (main thread)
   └─ FocusController.tick()     → auto-complete countdowns / pomodoro phases
```

`Guard` is intentionally free of Android dependencies so the precedence rules
are unit-tested on the JVM:

1. own app, launcher, system UI, settings and dialer → allow.
2. active focus phase (not paused, not a break)
   - study packages (browser, YouTube) are allowed at package level; their
     content rules decide what may play;
   - allowed apps → allow;
   - lock-in, block-every-app, or a known distracting app → block;
   - otherwise → allow.
3. no focus phase → enforce daily budgets.
4. strict budget active → override snooze/pause and block at the limit.
5. snoozed or paused budget → allow.

"Leave this app" sends the user home; "+5 min" snoozes that app and suppresses
re-blocks for the snooze window. Turning the guard off or revoking usage access
tears down any visible overlay on the next tick, so a stale block screen cannot
trap the phone.

The accessibility layer is separate and opt-in. During focus it inspects browser
address-bar nodes, visible text and content descriptions in supported video/social
apps, and window geometry for split-screen detection. Video detection scans more
than channel labels. Notification holding separately reads and stores notification
titles and bodies locally. Avoid sharing that database or unsanitized diagnostic logs.

## Permissions

| Permission | Needed for | If denied |
|---|---|---|
| Usage access | Measuring foreground time | Nothing can be measured; Today is empty and no app can be blocked |
| Draw over apps | Full-screen block screen | Blocks arrive as a notification instead, and can be ignored |
| Notifications | Ongoing guard, session and digest alerts | Guard still runs; you lose status/alerts |
| Battery unrestricted | OEMs that kill background services | Service may die after a while; reopen the app to restart it |
| Exact alarms | Schedules firing on time | Falls back to inexact alarms; may be late |
| Accessibility | Website/channel rules, Shorts/Reels and split-screen detection | Those features stay off; app blocking still works |
| Notification access | Holding distracting notifications during focus | Notifications are not held; everything else works |
| Device admin | Extra confirmation step before uninstall | Uninstall protection stays off |
| Default home | Focus home screen | Focus home stays off; the normal launcher is unaffected |

Dhyan asks for these in context and explains each one. It does not use
lock-task mode, hidden device policies, deceptive anti-tamper screens or
Play-policy evasion.

## Honest limits

- **Uninstall protection is a speed bump, not prevention.** Dhyan registers a
  device admin with no policies, which makes Android show a deactivation step
  before uninstall. Anyone with the phone's settings can still deactivate it.
- **Focus home is not a kiosk.** Recents, system settings and emergency
  surfaces remain available. The guard overlay still covers blocked apps.
- **Study detection is conservative.** Website rules need a readable address
  bar; channel rules need a visible handle or channel name. If Dhyan cannot
  read one, it under-blocks rather than interrupt a legitimate lecture.
- **Split-screen/popup detection is heuristic.** It looks for two application
  windows above 18% of the screen, or a floating window between 2% and 35%.
  It only acts during focus.
- **Shorts/Reels detection is experimental.** It requires several player
  affordances and no progress timestamp. It can occasionally miss a short or
  close a normal video; it only runs during focus.
- **Usage is sampled, not real-time.** A limit can be overshot by up to the
  cache window (about 20 seconds).
- **Aggressive OEMs can still kill the guard.** Battery whitelisting helps;
  vendor autostart permission may also be needed.
- **Development APKs are debug-signed.** Public builds need a stable release
  signing key; see [Releasing](docs/RELEASING.md).

## Development

Requirements: JDK 17, Android SDK platform 36 and build-tools 36.0.0.
Open this directory in Android Studio, or configure `ANDROID_HOME` to your SDK.
A local `local.properties` with `sdk.dir` is also supported and is ignored by Git.
Use the checked-in Gradle wrapper; no global Gradle install is needed.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug :app:assembleRelease
```

On Windows PowerShell:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug :app:assembleRelease
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`. An unsigned
release build is available without signing credentials; see the release guide
for signing. GitHub Actions runs tests, lint, and builds on pull requests.
The 45 existing JVM tests cover guard, study, pomodoro, schedule and formatting rules.

- [Contributing](CONTRIBUTING.md): propose and develop future features.
- [Architecture](docs/ARCHITECTURE.md): code boundaries and follow-up work.
- [Releasing](docs/RELEASING.md): first GitHub upload, signing, tags and draft releases.
- [Changelog](CHANGELOG.md), [security reporting](SECURITY.md), and [license](LICENSE).

## Install and first run

1. Build the debug APK above or download a signed APK from this repository's Releases page, then copy it to the phone and install it (allow "install unknown
   apps" for the file manager/browser you use).
2. Open **Dhyan**.
3. Onboarding asks for **Usage access** (required) and **Draw over other apps**
   (needed for the full-screen block).
4. Allow **notifications** when Android asks.
5. Pick the apps that waste your time. Each gets a 30-minute daily limit.
6. In **Settings → Permissions**, tap **Fix** on anything still off. For the
   study layer, also grant **Accessibility**; for notification holding, grant
   **Notification access**; for the focus home, set Dhyan as the default home.
7. For reliable background survival, allow **Battery unrestricted**. On
   Xiaomi/Redmi/POCO also enable **Autostart**; on Samsung set battery usage to
   **Unrestricted**.

`INSTALL.md` next to the APK has the step-by-step handover notes and the
on-phone checklist.

## Project map

```
app/src/main/java/app/dhyan/
  DhyanApp.kt                 application + Graph (manual DI)
  MainActivity.kt             Compose host, notification permission
  core/
    Time.kt                   duration/clock formatting, day boundaries
    Prefs.kt                  SharedPreferences
    Db.kt                     SQLite v2 schema, migration and queries
    AppsRepo.kt               installed apps, labels, icons
    UsageRepo.kt              UsageStats queries
    FocusController.kt        session + pomodoro state machine
    Pomodoro.kt               pure phase sequencing
    StudyRules.kt             domain/channel matching rules
    Theme.kt                  ARGB palettes shared by UI and overlay
    FocusSound.kt             sound choices
    FocusSoundPlayer.kt       procedural audio engine
    Chime.kt                  synthesised schedule chime
    Schedules.kt              AlarmManager scheduling
    Perms.kt                  permission checks + settings intents
    Notify.kt                 channels and notifications
    InAppBlockService.kt      website/channel/Shorts/split detector
    DhyanNotificationListener.kt  notification holding + digest
    receiver/BootReceiver.kt
    receiver/DhyanAdminReceiver.kt
  engine/
    Guard.kt                  pure allow/block rules + home resolution
    GuardService.kt           polling loop, overlay lifecycle, focus clock
    BlockOverlay.kt           system overlay UI
    ScheduleReceiver.kt
  ui/
    Theme.kt, Common.kt
    AppRoot.kt                bottom navigation
    Today.kt, Focus.kt, Study.kt, Limits.kt, Settings.kt, Onboarding.kt
    FocusHomeActivity.kt      optional replacement home
    AlarmActivity.kt          full-screen schedule alarm
app/src/test/java/app/dhyan/
  engine/GuardTest.kt         23 rule tests
  core/StudyRulesTest.kt      10 matching tests
  core/PomodoroTest.kt        5 phase tests
  core/SchedulesTest.kt       schedule maths + formatting
```

## Verification status

Historical verification reported in the supplied snapshot (27 November 2026), not rerun device checks for this repository setup:

- `assembleDebug`: **passing**.
- 45 JVM unit tests: **passing**.
- Android lint: **0 errors** (79 warnings, 11 hints).
- Upgrade over a 1.0 install with real data: database migrated to v2, all five
  tabs render, theme switching and persistence work.
- Emulator smoke test on Android 16 (API 36): timer, pomodoro, limit and focus
  overlays, allowed apps, focus sound, website blocking (Chrome on
  `instagram.com`), YouTube study mode (feed and no-channel states), split
  screen blocking, held-notification digest, and a scheduled session with the
  start alarm.
- The overlay was checked to disappear when returning to the launcher, and not
  to reappear from a background browser/YouTube event.
- Step-by-step results and the remaining on-device checklist: `INSTALL.md`.
  Screenshots of this build are in `screenshots/`.

Real OEM service survival, accessibility-tree differences across phone
brands, and the Shorts/Reels heuristic still need confirmation on the actual
phone.

## Known limitations

- No cloud sync, accounts, billing, groups, coins, AI coach or subscription.
  Those were explicitly out of scope.
- Data is local and un-backed-up (`allowBackup=false`). Uninstalling removes it.
- Scheduled sessions start the foreground service from an alarm. Android 12+
  may refuse that background start if the guard process is not already alive;
  the session and notification are still created, and enforcement begins when
  the app is next opened.
- Focus sound holds a partial wake lock and audio focus while a focus block
  runs; it stops on pause and during breaks.
- A debug APK is larger than a release build and is not Play-signed.

## Repository contents

Source and the Gradle wrapper live at the repository root. `screenshots/`
contains the supplied 1.1 screenshots. Generated APKs, local configuration,
and the original handover bundle are excluded from Git. Release APKs belong
in GitHub Releases, not source commits.
