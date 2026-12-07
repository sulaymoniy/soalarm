# SoAlarm Privacy Policy

_Last updated: December 7, 2026_

SoAlarm is an alarm clock with wake-up challenges, runs and sleep tools. It works fully on your phone, without an account. An account is **optional** and is only used to back up your progress. SoAlarm sells no data and has no usage analytics (only crash reports, which you can turn off). The free version may show a small ad on a few screens (see Ads below); SoAlarm Pro has no ads.

## In short

| What | Where it goes |
|---|---|
| Account email (and, with Google sign-in, your name and profile photo link) | Firebase Authentication, only if you sign in |
| Cloud backup of alarms, settings, history and runs | Cloud Firestore, only if you sign in |
| Crash reports | Firebase Crashlytics (you can turn this off) |
| Camera frames | Checked on the phone and thrown away. Never saved, never uploaded |
| Night-sound audio clips | Stay on your phone. Never uploaded, not even in a backup |
| GPS routes of your runs | Backed up with your account while "Back up run routes" is on (on by default; you can turn it off) |
| Advertising ID, IP address, device and ad-interaction info | Google AdMob, only in the free version when it shows ads |
| Challenge statistics (how long each challenge takes you) | Stay on your phone. Never uploaded, not even in a backup |
| SoAlarm Pro purchase | Handled by Google Play; SoAlarm only learns whether you have Pro |

## Stored only on your phone

Unless you sign in (see below), everything stays on your phone:

- Alarms, wake-up history, streaks, levels and achievements, promises, challenges and settings.
- Runs: distance, time, pace, splits and the GPS route.
- Sleep sessions and **night-sound clips** (short recordings of loud sounds during the night, at most 10 seconds each). Night-sound clips **never leave your phone**. A sleep session shorter than 20 minutes is not saved.
- **Challenge statistics:** for each challenge, how long it usually takes you and how often you needed the fallback or stopped. They power "Your challenges" in Report and the gentle suggestions in the alarm editor. They are kept only on the phone: **never uploaded and never backed up.**
- Previews and **"Test it now"** rings are not saved anywhere and don't count for your streak.

Android's own app backup is turned off for SoAlarm: your data moves to a new phone only through SoAlarm's optional cloud backup below.

## Camera, microphone and location

SoAlarm asks for these only when you turn on a feature that needs them, and tells you why first.

- **Camera:** used only while a wake-up challenge runs (hand washing, push-ups, scanning a code). Frames are checked **on the phone** with Google MediaPipe (hands and body pose) and ML Kit (codes), both on-device, and thrown away right away. They are never saved or uploaded.
- **Microphone:** used for the optional night-sounds diary (recorded and kept on the phone only) and for the "Say your promise" challenge, which uses Android's speech recognizer and asks for on-device recognition. On some phones, the phone's own speech service may process the audio under its own privacy policy.
- **Location:** used only while you record a run or do the "Step outside" challenge, to measure distance. Map pictures come from OpenStreetMap's servers, which see your IP address and the map area being shown.
- **Physical activity:** step counting for the stairs challenge, treadmill runs and sleep tracking. Counted on the phone.

## Optional account (Firebase Authentication)

If you choose to sign in (with Google, or with an email and password), Google Firebase Authentication stores:

- your user ID and email address, and for Google sign-in your name and profile photo link,
- when you signed up and last signed in.

**Why:** so your backup belongs to you and you can restore it on a new phone.

## Cloud backup (Cloud Firestore)

When you're signed in, SoAlarm backs up in the background (a few minutes after a change, once a day, or when you tap **Back up now**):

- alarms and settings, streak and wake-up history, promises and challenges, your soap collection, sleep session summaries, shoes,
- runs (distance, time, pace, splits), and their **GPS routes while "Back up run routes" is on** (on by default; turn it off in Settings → Account to keep routes on your phone only).

**Never backed up:** night-sound clips, camera frames, recordings.

**Where:** Google Cloud Firestore (Firebase), under your account. Security rules let only you, signed in, read or write your data. Google encrypts it in transit and at rest.

**Restore:** after signing in on a new phone, SoAlarm offers to restore your data. It is merged with what's already on the phone; the newer version of each item wins.

## Crash reports (Firebase Crashlytics)

When SoAlarm crashes, it sends a crash report: where in the code it went wrong, the phone model, Android and app version, and a random installation ID. It contains nothing you created and no location. It's used only to fix bugs, and Firebase keeps it for about 90 days.

Crash reports are on by default. Turn them off in **Settings → Privacy → Send crash reports**.

## Ads (Google AdMob, free version only)

When the free version shows ads, they come from **Google AdMob**. There is one small banner at the end of the alarm list, the report and the run history, and nowhere else: never while an alarm rings, during a challenge, on the lock screen or in the first-time setup. There are no pop-up or full-screen ads. **SoAlarm Pro has no ads.**

To show and measure ads and to prevent fraud, AdMob collects your phone's **advertising ID**, your **IP address** (which gives a rough location), basic device information (model, Android version, language) and how you interact with the ads. SoAlarm itself sends AdMob nothing you created: no alarms, runs, sleep, camera, microphone or location data. See [how Google uses data from apps that use its services](https://policies.google.com/technologies/partner-sites).

- **In the EEA, the UK and Switzerland**, SoAlarm asks for your consent with Google's consent form before any ad loads. You can change your choice at any time in **Settings → Privacy → Ad privacy choices**.
- **Everywhere:** you can reset or delete your advertising ID in Android Settings → Google → Ads (or Settings → Privacy → Ads), and opt out of personalised ads there.

## SoAlarm Pro (purchases)

SoAlarm Pro is an optional upgrade (more challenges, sounds and looks; never anything that makes alarms more reliable). When it is sold, it is bought **through Google Play**: Google handles the payment and your payment details, and SoAlarm only receives whether you own Pro, which it keeps on the phone. During the beta everyone has Pro for free.

## Ratings

If you installed SoAlarm from Google Play, it may now and then show Google Play's own rating card after a good streak of mornings (never after a failed alarm, at most about once every two months). Your rating and review go to Google Play under its terms; SoAlarm doesn't see them.

## Wake-up buddy

If you set up a wake-up buddy, SoAlarm only prepares a message in the messaging app you choose. Nothing is sent unless you tap Send there.

## Deleting your data

- **Account and backup:** in the app, **Settings → Account & backup → Delete account**. This immediately deletes your account and everything backed up in it. Data on your phone stays unless you tick "Also erase all data on this phone". Without the app, see [how to delete your account](https://sulaymoniy.github.io/soalarm/delete-account.html).
- **Only the backup:** sign out, or delete the account as above.
- **Data on the phone:** uninstall SoAlarm, or go to Android Settings → Apps → SoAlarm → Storage → Clear data.
- **Crash reports:** turn them off in Settings → Privacy. Reports already sent are deleted automatically after about 90 days.
- **Ads:** reset or delete your advertising ID in Android settings (see Ads above); Google handles AdMob data under its own policy.

## Opt-in protections

These are off until you turn them on, and neither sends anything anywhere:

- **Prevent power-off** (every version, including Google Play) uses Android's accessibility service only to close the power menu while an alarm is ringing, so you can't switch the phone off instead of waking up. SoAlarm asks for your consent before you turn it on. It does not read, store or share screen content, it does nothing when no alarm rings, and you can turn it off at any time in SoAlarm's Settings or Android's accessibility settings. While it is on, the ringing screen has an "Emergency call" button.
- **Prevent app uninstall** (only in the APK shared directly by the developer, for now) makes SoAlarm a device administrator, which only blocks uninstalling it. You can turn it off in Settings at any time (but not while an alarm rings).
- **Challenge accuracy** (a testing screen): records each challenge try (time taken, the outcome, and readings such as light level or how sure the pose detector was) in a file on the phone. It leaves the phone only if you export and share it yourself.

## Children

SoAlarm is not directed at children under 13, and does not knowingly collect their personal information.

## Changes

If this policy changes, the new version is published here with a new date.

## Contact

Questions or deletion requests: email **soalarmofficial@gmail.com** (the same address shown on SoAlarm's store page).
