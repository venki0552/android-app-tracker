# Publishing App Tracker on Google Play

Everything that could be prepared ahead is in this folder and in `play-upload/` (which is
not in git). This page is the order to do things in, with the answers to give in each form.

## What is ready

| Item | Where |
|---|---|
| Signed release bundle to upload | `play-upload/app-tracker-<version>.aab` |
| Listing text (name, descriptions, release notes) | [listing.md](listing.md) |
| App icon, feature graphic, six phone screenshots | `../icon_512.png`, `feature-graphic.png`, `screenshots/` |
| Privacy policy page | `https://github.com/venki0552/android-app-tracker/blob/main/PRIVACY.md` |
| Answers for the permission, data safety and rating forms | below |
| Short screen video of the app, in case a form asks for one | `play-upload/permission-demo.mp4` |
| Message to send to testers | below |

The build already targets Android 16 (API 36), which Google requires for new apps, and its
one native library is 16 KB page-size compatible.

## Before you start: the signing key

The bundle is signed with an **upload key** made for this app:

- Key file: `~/keystores/android-app-tracker-upload.jks` (alias `upload`)
- Password: in `keystore.properties` in the project folder (not in git)

Back up both, for example in a password manager. Every later update must be signed with
this key. If it is ever lost, Google can reset an upload key on request, as long as
Play App Signing is on (step 3).

## Steps

### 1. Create the app
Play Console → **Create app**. Name `App Tracker: Privacy Check`, default language English,
type **App**, **Free**. Accept the declarations.

### 2. Fill in "App content" (Policy → App content)

| Form | Answer |
|---|---|
| Privacy policy | The URL above |
| App access | All functionality is available without special access (there is no login) |
| Ads | No, the app does not contain ads |
| Content rating | Category **Utility, productivity, communication or other**. Answer **No** to every question (no violence, sexual content, bad language, drugs, gambling, user-to-user communication, location sharing or purchases) |
| Target audience | **18 and over** only |
| News app | No |
| Data safety | See below |
| Government app, financial features, health | No / none |
| Advertising ID | No, the app does not use an advertising ID |

**Data safety**

- Does your app collect or share any of the required user data types? **No**
- Why that is accurate: the app has no internet permission, so nothing it reads can leave
  the phone. The list of installed apps is processed only on the device. The Share buttons
  hand a picture or a text report to an app the user picks, which Google's form does not
  count as collection or sharing by the developer.

### 3. Upload the bundle to a closed test
Testing → **Closed testing** → create a track → **Create new release**.

- When asked about **Play App Signing**, accept it (Google keeps the final signing key;
  the key above is only used to upload).
- Upload `play-upload/app-tracker-<version>.aab`.
- Paste the release notes from [listing.md](listing.md).

### 4. Declare the "see all apps" permission
Play Console will stop the release with a notice about `QUERY_ALL_PACKAGES` and open the
**Permissions Declaration Form** (also under App content → Sensitive app permissions).
This is the step Google reviews by hand, and it can take up to several weeks.

- **Core purpose / permitted use:** choose the option closest to **device security /
  antivirus / security app**.
- **Why the app needs it** (paste):

```
App Tracker is an on-device privacy and security audit tool. Its only function is to
examine every app installed on the device and show the user, for each one: which other
apps it checks for (its manifest <queries> entries), which sensitive permissions and
special access it holds (accessibility, notification access, device admin, overlay, SMS),
and which known tracker SDKs are in its code. It also alerts the user when a newly
installed or updated app gains such access.

This needs the complete list of installed packages. An app missing from the list would go
unaudited without the user knowing, and the user cannot say in advance which apps to
check: finding the ones that deserve attention is the purpose of the tool. A targeted
<queries> declaration cannot do this, because the set of apps to audit is unknown until
they are installed.

The app list never leaves the device. The app does not request the INTERNET permission
and has no account, ads or analytics. It is open source:
https://github.com/venki0552/android-app-tracker
```

- **Video:** if the form asks for one, upload `play-upload/permission-demo.mp4` to YouTube
  as **Unlisted** and paste the link. It shows the app listing every installed app and
  opening one.

Google may refuse this permission. If it does, the reply says why; the usual next step is
to answer with the text above and the video. Without this permission the app cannot work,
so there is no reduced version to fall back to.

### 5. Store listing
Grow users → Store presence → **Main store listing**. Paste the texts from
[listing.md](listing.md) and upload the icon, the feature graphic and the six screenshots.
Add your contact email (it is shown publicly). Category: **Tools**.

### 6. Add testers and send the release for review
In the closed testing track → **Testers**, add the Google account emails of at least
**12 people** (an email list or a Google Group), then **Send for review**.

After Google approves the test release, copy the **opt-in link** from the Testers tab and
send it. For a new personal developer account, 12 testers must be opted in for **14 days
in a row** before you can apply for production. Add a few more than 12 in case someone
leaves.

Message for testers (fill in the link):

```
Hi! I built a small Android app that shows what your apps can see about you: which
of your other apps they look for, the trackers inside them and the access they have.
Nothing leaves your phone (it has no internet permission).

Google needs 12 people to test it for 14 days before I can publish it. Could you help?

1. Open this link on your Android phone, signed in to the Google account you gave me:
   <opt-in link>
2. Tap "Become a tester", then install the app from Google Play.
3. Open it once or twice, and please keep it installed for 14 days.

Tell me anything that looks wrong or confusing. Thank you!
```

### 7. After 14 days: apply for production
Dashboard → **Apply for production**. Google asks how the test went (how you found
testers, what feedback you got, what you changed). Then create a production release with
the same bundle or a newer one.

## Updating later

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`. Google Play refuses a
   bundle whose `versionCode` it has already seen.
2. `./gradlew bundleRelease` (with `keystore.properties` in place). The bundle is written
   to `app/build/outputs/bundle/release/app-release.aab`.
3. Upload it as a new release.

A copy installed from Google Play is signed by Google's key, and the APKs on GitHub are
signed with a different one, so a phone cannot update from one to the other without
uninstalling first.
