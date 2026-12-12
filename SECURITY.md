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
- Both parsers treat APK contents as untrusted: malformed input stops the parse for that
  app (errors are caught and shown as "couldn't read"), and DEX files over 96 MB are skipped.
  Hardening with explicit bounds checks and fuzz tests is welcome.
