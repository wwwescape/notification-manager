<p align="center">
  <img src="assets/logo.svg" alt="Notification Manager logo" width="120" />
</p>

<h1 align="center">Notification Manager</h1>

<p align="center">
  Mute any app's notifications on your terms — right now, for a while, until the day you're
  back, or on a weekly schedule — without touching each app's own settings. Nothing is lost:
  what was held is kept in one private list. Built with Material 3 Expressive to feel at home
  alongside Google's own Pixel apps. No backend, no analytics, no internet access.
</p>

<p align="center">
  <a href="https://github.com/wwwescape/notification-manager/releases"><img src="https://img.shields.io/github/v/release/wwwescape/notification-manager.svg?style=flat-square" alt="GitHub release" /></a>
  <a href="https://github.com/wwwescape/notification-manager/commits/master"><img src="https://img.shields.io/github/last-commit/wwwescape/notification-manager.svg?style=flat-square" alt="GitHub last commit" /></a>
  <a href="https://github.com/wwwescape/notification-manager"><img src="https://img.shields.io/github/languages/code-size/wwwescape/notification-manager.svg?color=red&style=flat-square" alt="GitHub code size" /></a>
</p>

## Features

- **Rules, not per-app settings** — group the apps to keep quiet (Teams, Outlook, Slack…) into a
  rule and switch it on or off in one tap. A "Work apps" starter picks up the well-known work
  apps installed on the device.
- **On demand or scheduled** — an on-demand rule mutes while it's on: for an hour, four hours,
  until tomorrow morning, until a date you pick, or until you switch it off. A scheduled rule
  mutes during recurring windows ("weekdays 18:00–09:00", "weekends all day") and can also
  switch itself off on a set date.
- **Nothing lost** — held notifications go to a private on-device log, grouped by day and
  filterable by app; tap one to open its app. When a block ends, one quiet notification says how
  many were held and from which apps.
- **Quick Settings tile and home-screen widget** — both show and switch your quick rule (chosen
  in Settings). The widget follows your wallpaper colors on Android 12+.
- **Work profile aware** — apps installed only in the work profile are listed and tagged, and
  their notifications are muted like any other (unless the organisation's device policy blocks
  notification listeners).
- **Exact where it matters** — every notification is checked against the clock the moment it
  arrives, so muting starts and stops on the minute. Only the summary and the tile/widget
  refresh depend on alarms.
- **Leaves the rest alone** — calls, ongoing notifications (music, navigation, uploads) and
  anything that can't be dismissed are never hidden, and the muted apps' own settings are never
  changed.
- **Honest about its limits** — Android starts a notification's sound before any listener sees
  it, so a held notification may still make a brief sound. The in-app Q&A explains this and
  what to do about it.
- **Material 3 Expressive design** — light, dark, and system themes, dynamic color (Material
  You), 16+ curated color themes, adjustable contrast, and Pure Black / Absolute Black modes; a
  breathing bell with ripples while anything is muting.

## Installation

Download the APK from the [latest release](https://github.com/wwwescape/notification-manager/releases/latest)
and install it. Grant **Notification access** when asked — that's how the app sees and hides
notifications. On Android 13+, if the switch is greyed out (Android restricts this permission
for apps installed from outside Play), open **App info → ⋮ → Allow restricted settings** first.
**Notifications** (for the end-of-block summary) and **Alarms & reminders** (for on-the-minute
summaries) are optional.

Requires Android 8.0 (API 26) or newer.

## Privacy

Notification Manager collects nothing and has no internet permission. It reads notifications
only to hide the ones your rules cover and to keep its log, which stays on the device and is
excluded from backups. Turn off **Settings → Save notification text** to log only which app sent
what and when. See the in-app Privacy statement (**Settings → About**).

## Development

### Prerequisites

- [Android Studio](https://developer.android.com/studio) (Narwhal or newer)
- JDK 17+ (bundled with Android Studio)
- An Android device or emulator running Android 8.0 (API 26) or newer

### Build & run

```bash
git clone https://github.com/wwwescape/notification-manager.git
cd notification-manager
./gradlew installDebug
```

Or open the project in Android Studio and run the `app` configuration.

### Test

```bash
./gradlew lint testDebugUnitTest
```

The schedule logic (`Schedule`: windows across midnight, whole days, end times, next
transition) and the hold filter (`NotificationFilter`) are covered by JVM unit tests.

### Release a new version

Bump `versionCode` and `versionName` in `app/build.gradle.kts`, commit, then:

```bash
git tag v0.1.0
git push origin v0.1.0
```

The tag push builds a signed release APK and AAB and attaches them to a new GitHub Release (see
`.github/workflows/release.yml`). It needs the `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS`, and `KEY_PASSWORD` repository secrets, which are kept locally in the gitignored
`keystore.properties`.

### Icons

The mark is Material Symbols "notifications_paused" — a bell with a "z": notifications held, not
lost. Regenerate the launcher, themed, status-bar and widget icons, `assets/logo.svg` and the
Play Store PNGs with `python scripts/generate_icons.py` (needs `pip install resvg-py`).

### Project layout

```
app/       Kotlin, Jetpack Compose (Material 3), single module
  data/rules/    Rule model, Schedule (pure timing logic, unit tested), RulesRepository (rules.json)
  data/log/      HeldLog — the private held-notification log (held.json, never backed up)
  data/engine/   BlockEngine (transitions, sweep, summary), alarms, receiver, quick rule
  data/settings/ Settings (DataStore)
  service/       MuteListenerService (the NotificationListenerService) and NotificationFilter
  widget/        Quick Settings tile and home-screen widget
  ui/            Compose screens (home, rule editor, app picker, log, settings), theme
  util/          App labels/icons across profiles, settings shortcuts, rule wording
scripts/   generate_icons.py — builds every icon from the Material Symbols glyphs
design/    Play Store icon assets
assets/    README assets
```

## License

GPL-3.0 — see [LICENSE](LICENSE).

## Support

If you find Notification Manager useful, consider buying me a coffee:

[<img src="https://cdn.buymeacoffee.com/buttons/v2/default-yellow.png" alt="Buy Me A Coffee" height="40" />](https://buymeacoffee.com/wwwescape)
