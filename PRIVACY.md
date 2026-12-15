# Privacy

Android App Tracker analyses the apps on your phone **on your phone**. It has no internet
permission, so it cannot send anything anywhere even if it wanted to.

## What it reads
- The list of installed apps and, for each, its permissions and their grant state
  (Android `PackageManager`; requires `QUERY_ALL_PACKAGES`).
- Each app's `AndroidManifest.xml` and the class names in its code (`classes*.dex`), read
  from the APK file. No code is executed and nothing is decompiled beyond class names.
- Which apps hold special access: accessibility services, notification listeners, device
  admin, default SMS app, keyboards, and app-op states such as usage access and overlay.

## What it stores
All in the app's private storage, readable only by the app:
- `scan_cache.json`: per-app results of reading APKs, keyed by update time.
- `snapshot.json`, `events.json`: the last scan and the change log (up to 500 events).
- `acknowledged.json`: the concerns you marked "I'm OK with this", per app. Forgotten when
  the app is uninstalled.
- `cache/shared/`: the last picture you made with Share, so the app you picked can read it.
  Making a new one replaces it.
- Debug builds only: `last_report.md`, a summary used by `phone-test.sh`.

Backups are disabled (`allowBackup=false` plus `data_extraction_rules.xml`), so this data is
excluded from Google cloud backup and device-to-device transfer. Uninstalling the app deletes it.

## What leaves the phone
Nothing, unless **you** tap Share, and then only to the app you pick in Android's share sheet:
- **Share on an app's page** makes a picture of what that one app can see. It carries facts
  about the app that are the same for everyone who has it (how many apps it checks for, its
  trackers, the sensitive permissions it asks for). It does not say what else is on your
  phone, which permissions you allowed, or which of your apps look for it.
- **Share report on the home screen** is a text report about your whole phone, including the
  names of your apps. Send that one only to people you trust.

## Notifications
Only for: a new app installed, an app gaining a permission or special access, or an app
changing the list of apps it checks for. You can turn them off at any time.
