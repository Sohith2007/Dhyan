# Dhyan 1.1 — install and handover notes

Dhyan 1.1, debug build, 27 November 2026.

| | |
|---|---|
| APK | `Dhyan-debug.apk` (16.5 MB / 17,287,099 bytes) |
| Package | `app.dhyan` |
| Version | 1.1 (versionCode 2) |
| Min Android | 8.0 (API 26) |
| Tested on | Android 16 / API 36 emulator |
| SHA-256 | `F77585A4DD3AE85A02677786D4885FEE9A131E8F804EFEC153F0BBE4C2057800` |

This APK is debug-signed for sideloading. It is not a Play Store release. It
has no `INTERNET` permission: usage data, limits, study rules, held
notifications and sessions stay in the app's private storage.

## Install

1. Copy `Dhyan-debug.apk` to the phone (USB cable, Drive, Telegram, etc.).
2. Tap the file. If asked, allow "install unknown apps" for the app you opened
   it from.
3. If Play Protect shows a warning about an unknown developer, choose
   **Install anyway**.
4. Open **Dhyan**.

With adb instead:

```powershell
adb install -r Dhyan-debug.apk
```

`-r` upgrades in place and keeps existing data. Upgrading from 1.0 migrates the
database to v2; limits and session history are kept.

## First run

1. **Let's begin**.
2. **Usage access** → tap the row, allow it, come back. The row should say
   **Done**.
3. **Draw over apps** → same. Without this, blocks become notifications only.
4. **Next**, allow notifications when Android asks.
5. Tick the apps that waste your time (one is pre-ticked). Each starts with a
   30-minute daily limit.
6. **Start protecting**.

Then open **Settings → Permissions** and fix what is still off:

- **Battery unrestricted** — strongly recommended. This is what keeps the
  guard alive on Xiaomi/HyperOS, Oppo/ColorOS, vivo and Samsung.
- **Exact alarms** — needed for schedules to start on time. See below.
- **Accessibility** — required for website rules, YouTube study mode,
  Shorts/Reels detection and split-screen blocking. Off by default.
- **Notification access** — required only if you want Dhyan to hold
  distracting notifications during focus.
- **Device admin** — optional uninstall deterrent. See the honest limit below.
- **Default home** — optional; only if you want Dhyan's focus home screen.

On Xiaomi/Redmi/POCO also enable **Autostart** for Dhyan in the system app
settings. On Samsung, set the battery usage to **Unrestricted**.

## Using the study features

### Website rules

Open **Study → Add a website**. Enter a domain such as `instagram.com`, not a
search phrase. Choose:

- **Block** — the site is blocked during focus. A normal block offers
  +5 minutes; the switch **Strict** removes that snooze.
- **Allow** — the site is allowed in productive mode.

Rules match subdomains (`m.instagram.com` matches `instagram.com`). Dhyan reads
the browser address bar; if it cannot see one, it leaves the page alone.
Supported browsers include Chrome, Brave, Firefox, Edge, Samsung Internet,
DuckDuckGo, Opera and Vivaldi.

### YouTube study mode

Open **Study → Add a study channel** and paste a handle like `@khanacademy`,
plus the channel name as YouTube displays it (for example `Khan Academy`). A
video is allowed when that handle or name is visible on screen. The home feed
is blocked during focus, and an unlisted channel gets the block screen. If no
channels are configured, YouTube shows "Add a study channel first".

### Productive mode

**Study → Productive mode** inverts the rules: only listed sites and channels
are allowed, and everything else is blocked and strict. Blocked rules still win
over allowed rules.

### Holding notifications

Turn on **Hold notifications** in Study or in the Focus session options. Grant
notification access when asked. During focus, distracting notifications are
removed from the shade and stored locally. Calls, alarms, navigation, reminders,
events and ongoing/system notifications pass through. When the session ends,
Dhyan posts one digest; the full list is in **Study → Held notifications**.

### Focus sound and themes

Focus sound is chosen in the **Focus** tab: Off, Brown noise, Rain or Deep
drone, with a volume slider. It is synthesised on the phone, stops when you
pause or take a break, and never downloads anything.

Themes are in **Settings → Appearance**: Midnight, Forest, Ember and Ocean. The
block overlay uses the same palette.

### Schedules

In **Focus → Add a schedule**, set a name, start time, weekdays, duration
(25/45/60/90 minutes) and optionally:

- **Lock me in** — no pause or early end during focus blocks.
- **Hold notifications** — hold distracting notifications for that session.
- **Focus home** — use Dhyan's home screen while it runs.
- **Alarm at start** — full-screen reminder and a short synthesised chime.

### Uninstall protection

Turning this on opens Android's device-admin confirmation. Dhyan requests no
device policies; the admin registration only adds a deactivation step before
uninstall. **This is a deterrent, not prevention** — anyone with access to
Android settings can deactivate it and uninstall the app.

### Focus home

Set Dhyan as the default home app, then enable **Focus home** in Settings or in
a session. During focus it shows only allowed apps, the dialer and the clock.
Outside a session it is a minimal home screen with a button back to the system
launcher. It is deliberately **not a kiosk**: Recents, system settings and
emergency surfaces remain available.

## Exact alarms

Android 14+ does not grant this automatically. In Dhyan: **Settings → Exact
alarms → Fix**, then enable **Alarms & reminders** for Dhyan and go back. The
row should read **On**.

Without it, scheduled sessions still work but the system may delay the alarm
(doze, app standby). Dhyan falls back to an inexact alarm instead of failing.
The Focus screen shows a warning when a schedule exists and exact alarms are
not allowed.

## Historical snapshot verification (Android 16)

- Gradle build: **passing**; lint: **0 errors** (79 warnings, 11 hints).
- 45 JVM tests: **passing** (23 guard rules, 10 study rules, 5 pomodoro,
  5 schedule calculations, 2 formatting).
- Upgrade over a 1.0 install with real data: database migrated to v2, all five
  tabs render, theme switching persists.
- Today screen: screen time, distracting time, focused time, session count,
  streak, daily study goal, per-app breakdown with limits.
- Focus: timer and stopwatch modes, pause/resume, end session, pomodoro phases
  and rounds, allowed-apps picker, block-every-app, focus sound, session saved
  to history and reflected in Today.
- Locked sessions: no pause and no early end during focus blocks. Stopwatch
  mode explains it cannot be locked.
- Limit block overlay: app icon, reason, **Leave this app**, **+5 more minutes**
  with a live countdown; strict limits remove the snooze.
- Website blocking: Chrome on `instagram.com` showed the Ember block overlay
  with "That site is blocked", the domain, "Strict mode is on" and **Go back**.
- YouTube study mode: the home feed showed "Study mode"; the no-channel state
  showed "Add a study channel first"; **Go home** dismissed the overlay and it
  did not reappear from a background event.
- Split screen: Photos + Chrome showed "Split screen is off during focus" with
  **Go home** and **End session**; **Go home** hid it and kept the session
  running.
- Notification holding: a notification posted during focus was stored in
  `held_notification`; ending the session posted a "1 notification held" digest.
- Schedule: a 45-minute "Study session" fired at the configured time, started
  the session and posted the alarm notification.
- Schedule creation, weekday mask, duration, lock option, exact-alarm firing
  and next-occurrence arming; warning shown when exact alarms are denied.
- Reboot: boot receiver restarts the guard, restores the running session and
  resumes blocking after unlock.
- Settings permission rows update after returning from system settings;
  **Exact alarms → Fix** opens the correct system screen and reads **On** after
  granting.

Screenshots of the final build are in `screenshots/`.

## What only you can confirm on your phone

1. Install and finish onboarding on the real device.
2. Start a **Stopwatch** session, open a ticked app (e.g. YouTube). The block
   screen should cover it. **Leave this app** should return home, and **+5 more
   minutes** should let you back in for five minutes.
3. Set a 1-minute limit in **Limits**, use that app past the limit, and confirm
   the block appears. Then try **+5 more minutes**, and a strict limit.
4. Start a **locked** timer. Confirm there is no pause and no early end during
   focus, and that Home/Recents do not bypass the block.
5. Start a pomodoro. Confirm the focus block ends, the short break starts, and
   the next round waits for you. Let the final long break end the session.
6. Add `instagram.com` under **Study**, grant accessibility, start focus and
   open it in Chrome. Confirm the block. Then add `wikipedia.org` as allowed,
   turn on productive mode, and confirm only allowed sites open.
7. Add `@khanacademy` (and `Khan Academy`) under **Study**, start focus, open
   YouTube. The home feed should block; the channel should play.
8. Turn on **Hold notifications**, grant notification access, start focus and
   send yourself a message. It should be held; ending the session should show
   one digest. Calls and alarms should still arrive.
9. Enable **Block split screen and popups**, start focus and open two apps in
   split screen. The overlay should ask you to close the second window.
10. Create a schedule two or three minutes ahead with **Alarm at start**. Lock
    the screen, wait, and confirm the session starts (after granting exact
    alarms).
11. Reboot the phone. After unlocking, the guard should return within about a
    minute and any running session should still be enforced.
12. Optional: enable **Uninstall protection**, try to uninstall Dhyan, and
    confirm Android asks you to deactivate device admin first. Then deactivate
    it and confirm uninstall proceeds — that is the honest limit.

## Troubleshooting

| Symptom | Check |
|---|---|
| Nothing is measured, Today stays empty | Usage access is **On** |
| Blocks arrive as a notification, not a screen | Draw over apps is **On** |
| Guard stops after a while | Battery unrestricted; vendor autostart; reopen Dhyan |
| Schedule starts late | Exact alarms **On**; battery unrestricted |
| Ticked app is not blocked outside focus | Guard switch is **On** in Settings, and the app still has budget left |
| Website rules do nothing | Accessibility is **On**, website blocking is on, and a focus phase is running |
| YouTube home still opens | YouTube study mode is on, accessibility is on, and a focus phase is running |
| Channel is blocked while playing | The handle or exact channel name is not visible; add the name shown under the video |
| Notifications are not held | Notification access is **On**, hold notifications is on, and the session is not paused/on a break |
| Split-screen overlay does not appear | Accessibility is **On**, split blocking is on, and a focus phase is running |
| Focus sound is silent | Volume is up, the session is not paused, and another app has not taken audio focus |
| Focus home does not appear | Dhyan is the default home app and focus home is enabled |
| Cannot uninstall | Deactivate Dhyan under Settings → Security → Device admin apps, then uninstall |

Uninstalling Dhyan deletes its database and all history. There is no cloud
backup and `allowBackup` is off.

## Rebuilding from source

Build from the repository root using the instructions in [README.md](README.md).
Run `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`
on Windows, or `./gradlew` with the same tasks on macOS/Linux.

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`.
The snapshot filename and checksum above refer only to the original handover
APK, which is not committed. For future releases, use the APK and checksum
attached to the corresponding GitHub Release.

Switching from a debug build to a release signed with a different key requires
uninstalling the old build and loses its local data. Same-key updates with a
higher version code can be installed in place. See [Releasing](docs/RELEASING.md).
