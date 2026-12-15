# Security

## Reporting a vulnerability
Please **do not** open a public issue. Use GitHub's private reporting instead:
**Security → Report a vulnerability** on this repository. Include the device, Android
version, app version and steps to reproduce. You should get a first reply within 7 days.

## Scope
In scope: anything that lets another app or a website read App Tracker's data, crash it
with a crafted APK or manifest (the binary-XML and DEX parsers read untrusted input), or
mislead the user about what an app can do.

Out of scope: findings about *other* apps that App Tracker reports. Those are the app
working as intended.

## Design notes
- No `INTERNET` permission, no exported components except the launcher activity and a
  receiver for system broadcasts (it ignores any other action).
- The one content provider is a non-exported `FileProvider` limited to `cache/shared/`, which
  only ever holds the last share picture. Another app can read that file only through the
  one-time grant made when the user picks it in the share sheet.
- "I'm OK with this" is tied to the concern, its severity and a hash of its facts (the
  trackers, the apps checked for, the SMS permissions, the installer). An accepted concern
  is shown and scored again as soon as any of those change, so an app update can't hide
  something new behind an old approval.
- The share picture is built without anything specific to the phone: no installed-app
  matches, no grant states, no list of apps that check for the shared one.
- Both parsers treat APK contents as untrusted. A string or class entry that points outside
  its file is skipped and the rest is still read; manifests over 16 MB and DEX files over
  96 MB are not loaded. Anything that could not be read is shown on the app's page
  ("Couldn't read manifest", "Code scan incomplete") instead of being passed over.
- Manifest attributes are read from their typed value, as Android does, so a decoy raw value
  can't hide what an app checks for.
- An installer is treated as an app store only if it is pre-installed or signed with a known
  store key. Its package name alone is not trusted.
- Fuzz tests for both parsers are welcome.
