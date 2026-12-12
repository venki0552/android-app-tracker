# Contributing

Thanks for helping. Issues and pull requests are welcome.

## Build and test
Requirements: JDK 17+, Android SDK (API 35). Android Studio sets this up for you.

```
./gradlew testDebugUnitTest      # parser, tracker-scan, risk-rule and screenshot tests
./gradlew recordPaparazziDebug   # re-render UI screenshots after changing the UI
./gradlew lintDebug assembleDebug
```

On a real phone (USB debugging on): `./phone-test.sh` installs the app, walks every screen,
and saves screenshots, timings and logs to `phone-test/` (git-ignored, it contains your app list).

## Easy, high-value contributions
- **App categories:** add package names to `PackageCategories.KNOWN` (banking, dating,
  health, religion, remote access, root tools…). Only add packages you have verified.
- **Plain-language explanations:** improve `RiskEngine.permissionWhy` and the texts in
  `scan/AccessTypes.kt`. Say exactly what an app can do; avoid vague words like "risky".
- **Tracker data:** refresh `app/src/main/assets/exodus_trackers.json` from the Exodus API
  (keep the ODbL notice).

## Rules
- Keep the app offline: no `INTERNET` permission, no analytics, no crash reporters.
- Every new concern must be explainable in one sentence a non-technical person understands.
- Add or update a test for rule changes (`RiskEngineTest`) and parser changes.
- By contributing you agree your contribution is licensed under GPL-3.0-or-later.
