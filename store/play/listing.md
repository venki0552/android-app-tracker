# Google Play listing text

Copy each block into Play Console → Grow users → Store presence → Main store listing.
Limits: app name 30 characters, short description 80, full description 4,000.

## App name

```
App Tracker: Privacy Check
```

Do not use "Android App Tracker" here. Google's brand rules do not allow "Android" as part
of an app's name. The app already calls itself "App Tracker" on the phone.

## Short description

```
See which apps look for your other apps, what they access, and their trackers
```

## Full description

```
Your phone's settings show which permissions an app has. They do not show which of your other apps it looks for, or which tracking code is built into it. App Tracker shows both, for every app on your phone.

WHAT YOU SEE FOR EACH APP
• Whether it can see every app you have, and the exact list of apps it checks for, grouped by kind: banking, payments, loans, crypto, dating, health and more
• The trackers built into its code, matched against the open Exodus Privacy tracker list
• The sensitive permissions you allowed: SMS, call history, location, camera, microphone, contacts, photos
• Special access that is switched on: accessibility, notification access, device admin, drawing over other apps
• A short "In short" summary first, with every detail one tap away

ACROSS YOUR WHOLE PHONE
• Apps sorted by a simple risk score, with a plain-language reason for each point
• Access: who can read your SMS, your notifications or your location right now
• Watching: which apps check whether you have a particular app installed
• Changes: an alert when a new app is installed, or an app gains a permission or special access

MAKE IT YOURS
• Mark what you already know and accept with "I'm OK with this". It stops counting, and comes back by itself if the app changes
• Share a picture of what one app can see. It only has facts about the app, nothing about you or your phone

PRIVATE BY DESIGN
• No internet permission. The app cannot send anything anywhere
• No account, no ads, no analytics
• Everything is read and checked on your phone
• Free and open source (GPL-3.0). Read the code: github.com/venki0552/android-app-tracker

WHY IT NEEDS TO SEE YOUR APPS
App Tracker's whole job is to check every installed app, so it asks Android for the full app list. That list never leaves your phone.

GOOD TO KNOW
A list of apps that another app checks for shows what it is able to detect, not what it does with the answer. Many entries are ordinary, such as sharing to another app or signing in with it. App Tracker shows you the facts so you can decide.

Tracker data: Exodus Privacy (ODbL).
```

## Release notes (what's new)

```
First release on Google Play.
• A shorter app page: the summary first, full details one tap away
• "I'm OK with this" for things you already know and accept
• Share a picture of what an app can see
```

## Graphics (all in this folder)

| Play Console field | File | Size |
|---|---|---|
| App icon | `../icon_512.png` | 512 × 512 |
| Feature graphic | `feature-graphic.png` | 1024 × 500 |
| Phone screenshots | `screenshots/1_apps.png` … `6_onboarding.png` | 1080 × 1920 each |

The screenshots are rendered from the real screens with fictional sample apps, so they
show no real person's phone. To refresh them after a UI change, see the comment at the top
of `app/src/test/java/dev/ambati/apptracker/ui/StoreScreenshots.kt`.

## Other listing fields

- **Category:** Tools
- **Privacy policy URL:** `https://github.com/venki0552/android-app-tracker/blob/main/PRIVACY.md`
- **Website:** `https://github.com/venki0552/android-app-tracker`
- **Contact email:** yours to choose. It is shown publicly on the listing.
