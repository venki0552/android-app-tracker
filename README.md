# Android App Tracker

<img src="docs/images/icon.png" alt="App Tracker icon" width="96" align="right">

**See which other apps each Android app is checking for, and what it can see about you.**

An open-source, offline Android app that reads every installed app's manifest, permissions and code, then explains in plain language what each one can learn about you: which of your other apps it checks for, which sensitive permissions and special access it holds right now, and which trackers are built into it.

## What this is

Since Android 11, apps aren't supposed to see your full list of installed apps. In practice, many still do, in two ways:

1. **They declare a list.** An app's `AndroidManifest.xml` can contain a `<queries>` block naming specific apps. Android then lets it check whether each one is installed. Some apps list hundreds.
2. **They ask for everything.** The `QUERY_ALL_PACKAGES` permission, or a `<queries>` entry for "every app with a home-screen icon", reveals your whole app list.

Android Settings shows none of this. It shows permissions, but not `<queries>` lists, and not the tracking SDKs inside an app's code. App Tracker reads all three directly from each app's APK and puts it on one screen.

## Why I built this

I wanted to know what's going on in my own phone.

It started with [this YouTube Short](https://youtube.com/shorts/dWCCdl_Nv9Q) by an Indian software engineer. He points out that the manifest of AstroTalk, an astrology app, lists about **700 other apps** it can check for on your phone, including period trackers, pregnancy trackers and loan apps. According to the Short, the company said this was "for security". His point was that engineers and product managers should push back when user privacy is at stake. I had already built [See My Trackers](https://github.com/venki0552/see-my-trackers), a browser extension that shows which companies still track you after you click "Reject" on a cookie banner. The Short made me ask the same question about my phone: what do my apps know about my *other* apps, and what else can they see?

Android doesn't answer that anywhere, so I built an app that does. Running it on my own Galaxy S23 (Android 17):

| Out of my 42 user-installed apps | Count |
|---|---|
| Check for specific other apps (`<queries>` packages) | **36** |
| Can see every installed app | **19** |
| Contain ad or analytics trackers | **25** (105 trackers in total) |
| Can read my SMS, including bank OTPs | **4** |

**Your app list is personal data.** It shows which bank you use, whether you're on a dating app, whether you track a pregnancy, what religion you practice, and whether you take loans. Ad and analytics SDKs collect it for profiling. Fraud SDKs collect it too, for example to look for remote-control and rooting tools.

**Existing tools are built for experts.** Permission Pilot, App Manager and Exodus show raw manifests and SDK lists. App Tracker turns the same facts into a verdict anyone can read ("High risk · 3 high, 10 medium concerns"), adds views across all apps ("who can read my SMS?", "which apps check for WhatsApp?"), and alerts you when something changes.

## Example: TikTok

<p>
<img src="docs/images/tiktok-overview.png" alt="TikTok analysis: verdict and concerns" width="300">
&nbsp;
<img src="docs/images/tiktok-app-checks.png" alt="TikTok analysis: apps it checks for and trackers" width="300">
</p>

What App Tracker found in TikTok 48.1.4 on my phone (Play Store install, Dec 2026):

- **It can see every app with a home-screen icon.** Its manifest queries the launcher intent, which reveals the whole app list without the restricted `QUERY_ALL_PACKAGES` permission.
- **It checks for 96 specific apps**, including Venmo, PayPal and WhatsApp Business, plus 26 kinds of app (intent queries). 11 of those 96 were installed on my phone.
- **It contains 6 trackers** found in its code: AppsFlyer, Facebook Analytics, Facebook Login, Google Firebase Analytics, IAB Open Measurement and Pangle (2 advertising, 2 identification, 3 analytics; some count in more than one).

<sub>These findings come from one app version on one device. Manifests differ by version and region. A `<queries>` entry shows what an app **can** detect, not what it does with the answer, which can't be seen from the APK. TikTok is a trademark of its owner; it appears here only as an analysed app.</sub>

## Features

| Screen | What it answers |
|---|---|
| **Apps** | Every app sorted by risk score, with a one-line summary ("sees all apps · 12 permissions · 6 trackers") |
| **App page** | A verdict, plain-language concerns, the apps it checks for grouped by category (banking, crypto, loans, dating, health, religion, remote access, root tools) with ✓ for ones on your phone, its trackers, special access with a shortcut to the setting, and all permissions |
| **Access** | Who can do what right now, across all apps: SMS, notification access, accessibility, background location, microphone, camera, contacts, photos, all files, usage access and more |
| **Watching** | The reverse view: which apps check whether *you* have WhatsApp, your bank, and so on |
| **Changes** | Log and notifications for new installs, updates, newly granted permissions, special access switched on, and changed `<queries>` lists |
| **Share** | A Markdown report handed to Android's share sheet. Nothing is uploaded |

<p>
<img src="docs/images/apps.png" alt="Apps list" width="220">
<img src="docs/images/access.png" alt="Access tab" width="220">
<img src="docs/images/watching.png" alt="Watching tab" width="220">
<img src="docs/images/onboarding.png" alt="First launch" width="220">
</p>
<sub>Material 3 UI, rendered from the real Compose code with fictional sample apps (<code>app/src/test/snapshots</code>).</sub>

## Install

Download `app-debug.apk` from the [latest release](https://github.com/venki0552/android-app-tracker/releases/latest) and install it with `adb install -r app-debug.apk`, or open the file on your phone and allow installing from that source. It is a debug build, built by CI from the tagged commit, and not signed for Google Play.

Or build from source:

1. Open the project in **Android Studio** and let it sync, then press Run with your phone connected (USB debugging on).
2. Or from a terminal: `./gradlew assembleDebug && adb install -r app/build/outputs/apk/debug/app-debug.apk`

It requires Android 8.0+ (minSdk 26) and targets Android 15 (API 35); it was tested on Android 17 / One UI 9.

> **Google Play:** `QUERY_ALL_PACKAGES` is a restricted permission on Play and needs a declaration and approval. Distribution starts with GitHub Releases and F-Droid.

## Measured on a real phone

Galaxy S23 (SM-S911U1), Android 17, 518 apps installed (42 user apps), measured with `./phone-test.sh`:

| | Result |
|---|---|
| First full scan (518 manifests + code of 42 user apps) | 17.2 s |
| Background rescan (all cached) | 1.7 s, 0 APK reads |
| Rescan when the app is opened | 0.4 s |
| Crashes | 0 |
| Janky frames / 99th-percentile frame time | 6.2 % / 85 ms (mostly during the first scan) |
| Memory (PSS) | 165 MB |

## How it works

| Part | What it does |
|---|---|
| `scan/AxmlParser.kt`, `ManifestReader.kt` | Reads the binary `AndroidManifest.xml` straight from each APK (APKs are world-readable) and extracts `<queries>` packages, intents and providers. Android has no API for this |
| `scan/DexScanner.kt` | Lists every class defined in `classes*.dex` and matches the names against **428 Exodus Privacy tracker signatures**, bundled offline. Class names only; nothing is executed |
| `scan/SpecialAccessReader.kt` | Reads which apps hold accessibility, notification access, device admin, default SMS, keyboard, usage access, overlay, install-apps and all-files access |
| `scan/RiskEngine.kt` | Turns facts into concerns with a severity. Each concern states exactly what the app can do |
| `data/ScanCache.kt` | Caches everything read from an APK, keyed by package and update time, so an unchanged app is never re-read |
| `work/` | Detects new installs: a runtime receiver while the app runs, a WorkManager job every 15 min, and boot/removal broadcasts. All of them end in the same snapshot diff |

**When work happens:** the background job checks permissions and special access for every app, but opens APKs only for new or updated apps, and scans code for at most 5 of them. A full code scan runs only while the app is open. Pre-installed system apps are skipped for code scanning.

## Privacy

No internet permission, no account, no analytics, and backups are disabled. See [PRIVACY.md](PRIVACY.md).

## Limits

- **Obfuscated SDKs:** trackers are matched by class name, like Exodus does, so SDKs with renamed packages are missed.
- **Special-access readings:** some phone makers block reading another app's app-op state. Those show as "not detected" rather than as false alarms.
- **Hidden apps:** apps inside Private Space, a work profile or another user profile aren't visible.
- **Categories:** package categories come from a curated list plus keyword guesses. Contributions are welcome.
- **Default apps:** your default phone and SMS apps are currently scored as high risk for permissions their role requires. This is being fixed.

## Testing

```
./gradlew testDebugUnitTest      # 26 tests: manifest parser, DEX scanner, risk rules, report, 12 screenshot tests
./gradlew recordPaparazziDebug   # re-render UI screenshots
./phone-test.sh                  # real phone over USB: install, walk every screen, save screenshots + timings
```

The parser tests use real binary fixtures built with `aapt2` and `d8`. The DEX test also scans this app's own APK (14,291 classes in 197 ms) to check for false positives.

## Roadmap

- Downgrade permissions that an app's default role requires (dialer, SMS)
- A Watching tab that focuses on third-party apps watching yours
- Broader package categories
- Per-app "watch" toggle, weekly digest, home-screen widget
- F-Droid release

## Prior art

Researched before building: **Permission Pilot** and **App Manager** (GPL-3) show permissions, manifests and trackers for power users; **Exodus Privacy** analyses trackers in Play Store apps; **ClassyShark3xodus** scans trackers offline. App Tracker is an independent implementation that shares no code with them, and focuses on plain-language verdicts, cross-app views and change alerts.

## License

- Code: **GPL-3.0-or-later** ([LICENSE](LICENSE)). Copyright © 2026 Venkata Ambati.
- Tracker data (`app/src/main/assets/exodus_trackers.json`): derived from the Exodus Privacy database, **ODbL v1.0**. See [NOTICE](NOTICE) and [TRACKER_DATA_NOTICE.txt](TRACKER_DATA_NOTICE.txt).
- Contributions: see [CONTRIBUTING.md](CONTRIBUTING.md). Security reports: [SECURITY.md](SECURITY.md).
