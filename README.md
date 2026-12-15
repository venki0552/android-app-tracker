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

Screenshots from my own phone (Galaxy S23, Android 17). This is what App Tracker shows for TikTok 48.1.4, installed from the Play Store, in December 2026. The first two pictures are from version 0.3.0: the short page, and the picture its Share button makes. The lists are from version 0.2.1; they now sit behind **Show full details** and look the same.

<p>
<img src="docs/images/tiktok-overview.png" alt="TikTok's page: verdict, the In short summary and the three concerns" width="260">
<img src="docs/images/tiktok-share.png" alt="The share picture for TikTok: can see every app, checks for 96 specific apps, 7 trackers, asks for 12 sensitive permissions" width="260">
</p>
<p>
<img src="docs/images/tiktok-app-checks.png" alt="Apps TikTok checks for: banking and payments, social and messaging, games, and the start of the other apps" width="260">
<img src="docs/images/tiktok-app-checks-2.png" alt="Apps TikTok checks for, continued: browsers, messaging and music apps" width="260">
<img src="docs/images/tiktok-app-checks-3.png" alt="Apps TikTok checks for, end of the list: WebView builds, phone-maker security apps and Spotify" width="260">
</p>
<p>
<img src="docs/images/tiktok-app-types.png" alt="The 26 kinds of app TikTok looks for" width="260">
<img src="docs/images/tiktok-trackers.png" alt="Trackers found in TikTok's code" width="260">
</p>

What it found:

- **It can see every app with a home-screen icon.** Its manifest queries the launcher intent, which reveals the whole app list without the restricted `QUERY_ALL_PACKAGES` permission.
- **It checks for 96 specific apps by name.** 11 of them were installed on my phone, so TikTok can know that.
  - Banking and payments (2): Venmo and PayPal.
  - Social and messaging (14): WhatsApp, WhatsApp Business, Telegram, Snapchat, X, Reddit, Messenger, Instagram, Facebook, Discord, Pinterest and YouTube, plus two TikTok builds.
  - Other (79): browsers (Chrome, Firefox, Samsung Browser), music apps (Spotify, Apple Music, Amazon Music, Deezer, SoundCloud, YouTube Music), more messengers (LINE, KakaoTalk, Viber, Zalo, VK), carrier and pre-install apps, and phone-maker security centres (ColorOS, MIUI, Meizu).
- **It looks for 26 kinds of app** (intent queries), such as anything that can open a link, share a file, take a photo or dial a number.
- **It contains 7 trackers from the Exodus Privacy list:** AppsFlyer, Facebook Analytics, Facebook Login, Facebook Share, Google Firebase Analytics, IAB Open Measurement and Pangle. Six fall into an advertising, identification or analytics category; Facebook Share has no category and is counted as "other".

Many of these entries are ordinary integrations, such as sharing a video to another app or signing in with it. The point is that Android Settings never shows you this list.

<details>
<summary><b>All 96 apps TikTok checks for, as text</b> (✓ = installed on my phone)</summary>

**Banking & payments (2)**  
`com.venmo`, `com.paypal.android.p2pmobile`

**Social & messaging (14)**  
`org.telegram.messenger` ✓, `com.zhiliaoapp.musically` ✓, `com.google.android.youtube` ✓, `com.whatsapp`, `com.snapchat.android`, `com.twitter.android`, `com.reddit.frontpage`, `com.facebook.orca`, `com.instagram.android`, `com.facebook.katana`, `com.ss.android.ugc.trill`, `com.discord`, `com.pinterest`, `com.whatsapp.w4b`

**Games (1)**  
`com.coloros.gamespace`

**Other (79)**  
`com.google.ar.core` ✓, `com.sec.android.app.sbrowser` ✓, `com.android.chrome` ✓, `com.google.android.apps.youtube.music` ✓, `com.android.vending` ✓, `com.samsung.android.mapsagent` ✓, `com.google.android.webview` ✓, `com.google.android.apps.maps` ✓, `com.zhiliao.musically.livewallpaper`, `com.sprint.w.installer`, `org.mozilla.firefox`, `com.dti.tracfone`, `com.moonvideo.android.resso`, `com.twitter.android.beta`, `projekt.substratum`, `com.vkontakte.android`, `com.facebook.mlite`, `com.LogiaGroup.LogiaDeck`, `com.nhn.android.band`, `com.kakao.story`, `com.nhn.android.blog`, `com.zing.zalo`, `com.dti.cricket`, `jp.naver.line.android`, `com.imgur.mobile`, `com.viber.voip`, `com.facebook.lite`, `com.kakao.talk`, `com.nhn.android.navercafe`, `com.ironsrc.aura.tmo`, `com.chrome.beta`, `com.chrome.dev`, `com.ironsrc.aura.appmanager.tmo`, `com.zhiliaoapp.musically.go`, `com.ss.android.lark`, `com.tiktok.android.music`, `com.ss.android.ugc.now`, `com.ss.android.ugc.spark`, `com.ticketmaster.mobile.android.na`, `com.apple.android.music`, `com.amazon.mp3`, `com.iloen.melon`, `deezer.android.app`, `com.soundcloud.android`, `com.anghami`, `com.sprint.ce.updater`, `com.ss.android.ttmd.video`, `com.tokopedia.tkpd`, `com.ttshopapp.shop`, `com.nc.tiktok.usmain`, `com.tiktok.lite.go`, `com.tmobile.dm.cm`, `com.tiktok.manager`, `com.google.android.webview.beta`, `com.google.android.webview.dev`, `com.google.android.webview.canary`, `com.google.android.webview.debug`, `com.android.webview`, `com.coloros.ocs.opencapabilityservice`, `com.oplus.ocs`, `com.coloros.karaoke`, `com.bairenkeji.icaller`, `com.coloros.safecenter`, `com.yulong.android.security`, `com.meizu.safe.security.SHOW_APPSEC`, `com.miui.securitycenter`, `com.sonymobile.cta`, `com.bd.nproject`, `com.google.android.engage.verifyapp`, `com.google.android.gms.policy_cast_dynamite`, `com.oplus.cosa`, `com.kakao.talk.alpha`, `com.kakao.talk.sandbox`, `com.kakao.onetalk`, `com.google.android.aicore`, `com.spotify.music`, `com.spotify.music.debug`, `com.spotify.music.canary`, `com.spotify.music.partners`

**App types it looks for (26 intent queries)**  
`VIEW · scheme: * · host: *`, `MAIN`, `com.vkontakte.android.action.SDK_AUTH`, `SENDTO · scheme: *`, `DIAL · scheme: tel`, `android.support.customtabs.action.CustomTabsService`, `SEND · type: */*`, `SEND_MULTIPLE · type: */*`, `INSERT · type: vnd.android.cursor.item/event`, `PICK · type: */*`, `SEND · type: text/plain`, `SEND · type: image/*`, `SEND · type: video/*`, `android.settings.CHANNEL_NOTIFICATION_SETTINGS`, `android.settings.APP_NOTIFICATION_SETTINGS`, `android.media.action.IMAGE_CAPTURE`, `VIEW · scheme: http`, `VIEW · scheme: https`, `VIEW · cat: BROWSABLE · scheme: https`, `GET_CONTENT`, `OPEN_DOCUMENT`, `com.android.vending.billing.InAppBillingService.BIND`, `com.google.android.apps.play.billingtestcompanion.BillingOverrideService.BIND`, `com.appsflyer.referrer.INSTALL_PROVIDER`, `com.google.android.play.core.install.BIND_INSTALL_SERVICE`, `com.spotify.sso.action.START_AUTH_FLOW · type: text/plain`

</details>

<sub>These findings come from one app version on one device. Manifests differ by version and region. A `<queries>` entry shows what an app **can** detect, not what it does with the answer, which can't be seen from the APK. TikTok is a trademark of its owner; it appears here only as an analysed app.</sub>

## Features

| Screen | What it answers |
|---|---|
| **Apps** | Every app sorted by risk score, with a one-line summary ("sees all apps · 12 permissions · 6 trackers") |
| **App page** | The short version first: a verdict, an "In short" card with one line each for the apps it can see, the apps it checks for, its trackers, its sensitive permissions and special access, then the top concerns. **Show full details** opens everything behind those numbers: the apps it checks for grouped by category (banking, crypto, loans, dating, health, religion, remote access, root tools) with ✓ for ones on your phone, its trackers, special access with a shortcut to the setting, and all permissions |
| **I'm OK with this** | Mark a concern you already know about and accept (your camera app using the camera). It stops counting towards that app's risk score and moves to "Marked OK by you", with Undo. It comes back by itself if the facts behind it change (different trackers, a different list of apps it checks for) or it becomes more serious |
| **Share an app** | A picture of what one app can see, made for posting. It only has facts about the app, nothing about your phone |
| **Access** | Who can do what right now, across all apps: SMS, notification access, accessibility, background location, microphone, camera, contacts, photos, all files, usage access and more |
| **Watching** | The reverse view: which apps check whether *you* have WhatsApp, your bank, and so on |
| **Changes** | Log and notifications for new installs, updates, newly granted permissions, special access switched on, and changed `<queries>` lists |
| **Share report** | A Markdown report of the whole phone, handed to Android's share sheet. Nothing is uploaded |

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

It requires Android 8.0+ (minSdk 26) and targets Android 16 (API 36); it was tested on Android 17 / One UI 9.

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
- **App stores:** an installer counts as an app store only if it is pre-installed or signed with a key App Tracker knows (F-Droid). A package name alone can be faked. Apps installed through Aurora Store are therefore shown as not coming from a store.
- **Unreadable code:** if part of an app's code can't be read (a DEX file over 96 MB, or one with broken entries), the app's page says "Code scan incomplete" and lists the trackers found in the rest.
- **Hidden apps:** apps inside Private Space, a work profile or another user profile aren't visible.
- **Categories:** package categories come from a curated list plus keyword guesses. Contributions are welcome.
- **Default apps:** access that Android itself gives to your default phone app and default SMS app (calls, call history, SMS, contacts, microphone, camera, and storage for the SMS app) is listed as info, not as a risk. Anything else they hold, such as location, is scored as usual, and a phone app that did not come with the phone still gets one "Default phone app" concern.

## Testing

```
./gradlew testDebugUnitTest      # 71 tests: manifest parser, DEX scanner, risk rules, app summary, accepted concerns, report, crafted-APK hardening, 16 screenshot tests
./gradlew recordPaparazziDebug   # re-render UI screenshots
./phone-test.sh                  # real phone over USB: install, walk every screen, save screenshots + timings
```

The parser tests use real binary fixtures built with `aapt2` and `d8`. The DEX test also scans this app's own APK (14,291 classes in 197 ms) to check for false positives.

## Roadmap

- A Watching tab that focuses on third-party apps watching yours
- Broader package categories
- Per-app "watch" toggle, weekly digest, home-screen widget
- F-Droid release
- Google Play release: the listing material and the steps are in [store/play/](store/play/). It depends on Google approving the app-list permission

## Prior art

Researched before building: **Permission Pilot** and **App Manager** (GPL-3) show permissions, manifests and trackers for power users; **Exodus Privacy** analyses trackers in Play Store apps; **ClassyShark3xodus** scans trackers offline. App Tracker is an independent implementation that shares no code with them, and focuses on plain-language verdicts, cross-app views and change alerts.

## License

- Code: **GPL-3.0-or-later** ([LICENSE](LICENSE)). Copyright © 2026 Venkata Ambati.
- Tracker data (`app/src/main/assets/exodus_trackers.json`): derived from the Exodus Privacy database, **ODbL v1.0**. See [NOTICE](NOTICE) and [TRACKER_DATA_NOTICE.txt](TRACKER_DATA_NOTICE.txt).
- Contributions: see [CONTRIBUTING.md](CONTRIBUTING.md). Security reports: [SECURITY.md](SECURITY.md).
