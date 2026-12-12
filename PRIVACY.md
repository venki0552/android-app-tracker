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
- Debug builds only: `last_report.md`, a summary used by `phone-test.sh`.

Backups are disabled (`allowBackup=false` plus `data_extraction_rules.xml`), so this data is
excluded from Google cloud backup and device-to-device transfer. Uninstalling the app deletes it.

## What leaves the phone
Nothing, unless **you** tap Share: that hands a text report to Android's share sheet and you
choose where it goes.

## Notifications
Only for: a new app installed, an app gaining a permission or special access, or an app
changing the list of apps it checks for. You can turn them off at any time.
