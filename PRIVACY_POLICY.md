# SoAlarm Privacy Policy

_Last updated: November 26, 2026_

SoAlarm is an alarm clock with wake-up challenges, runs and sleep tools. It works fully on your phone, without an account. An account is **optional** and only used to back up your progress. We don't show ads, we don't sell data, and there are no analytics.

## Stored only on your phone

Unless you sign in and turn on backup (see below), everything stays on your phone:

- Alarms, wake-up history, streaks, levels and achievements, promises, challenges and settings.
- Runs: distance, time, pace, splits and the GPS route.
- Sleep sessions and **night-sound clips** (short recordings of loud sounds during the night, at most 10 seconds each). Night-sound clips **never leave your phone**, not even in a backup.

## Camera, microphone and location

- **Camera:** used only during a wake-up challenge (hand washing, water glass, push-ups, scanning a code) or when you open a test screen yourself. Frames are checked **on the phone** (Google MediaPipe and ML Kit, on-device) and thrown away right away. They are never uploaded or saved. The only exception is **Save frame** in the wash test screen: when *you* tap it, that picture is saved to your phone's Pictures/SoAlarm folder.
- **Microphone:** night sounds are recorded on the phone only (see above). The "Say your promise" challenge uses Android's speech recognizer and asks for on-device recognition. On some phones, the phone's own speech service may process the audio under its own privacy policy.
- **Location:** used only while you record a run, to measure it. Map pictures come from OpenStreetMap's servers, which see your IP address and the map area being shown.

## Optional account (Firebase Authentication)

If you choose to sign in (with Google, or with an email and password), Google Firebase Authentication stores:

- your user ID, email address, and for Google sign-in your name and profile photo link,
- when you signed up and last signed in.

**Why:** so your backup belongs to you and you can restore it on a new phone.

## Cloud backup (Cloud Firestore)

When you're signed in, SoAlarm backs up in the background (a couple of minutes after a change, once a day, or when you tap **Back up now**):

- alarms and settings, streak and wake-up history, promises and challenges, your soap collection, sleep session summaries, shoes,
- runs (distance, time, pace, splits), and their **GPS routes only if you turn on "Back up run routes"** (off by default).

**Not backed up:** night-sound clips, camera pictures, recordings.

**Where:** Google Cloud Firestore (Firebase), under your account. Security rules allow only you, signed in, to read or write your data. Google encrypts it in transit and at rest.

**Restore:** after signing in on a new phone, SoAlarm offers to restore your data. It is merged with what's already on the phone, and the newer version of each item wins.

## Crash reports (Firebase Crashlytics)

When SoAlarm crashes, it sends a crash report: what went wrong in the code, the phone model, Android and app version, and a random installation ID. It contains no content you created and no location. It's used only to fix bugs, and Firebase keeps it for about 90 days.

Crash reports are on by default. You can turn them off in **Settings → Privacy → Send crash reports**.

## Wake-up buddy

If you set up a wake-up buddy, SoAlarm only prepares a message in the messaging app you choose. Nothing is sent unless you tap Send there.

## Your data, your choice

- **Export:** Settings → Account & backup → **Export my data** (or Export to file) saves everything to one file.
- **Delete account:** Settings → Account & backup → **Delete account** immediately deletes your account and everything backed up in it. Data on your phone stays unless you tick "Also erase all data on this phone".
- **Without an account:** uninstalling SoAlarm, or Settings → Apps → SoAlarm → Storage → Clear data, removes everything the app saved on the phone.

## Children

SoAlarm is not directed at children under 13, and we don't knowingly collect their personal information.

## Changes

If this policy changes, the new version will be published here with a new date.

## Contact

Questions? Open an issue at https://github.com/sulaymoniy/soalarm/issues.
