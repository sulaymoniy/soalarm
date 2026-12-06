# Data safety answers (Google Play form; also useful for Samsung's privacy questions)

"Collected" in Google's sense means the data leaves the phone (to the developer or a service provider such as Firebase). Things processed only on the phone (camera frames, night-sound clips, speech) are **not** collected.

## Overview questions

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | Yes |
| Is all of the user data collected by your app encrypted in transit? | Yes (Firebase uses HTTPS/TLS) |
| Do you provide a way for users to request that their data is deleted? | Yes: in the app (Settings → Account & backup → Delete account) and on the web: https://sulaymoniy.github.io/soalarm/delete-account.html |
| Is data shared with third parties? | No. Firebase (Google) is a service provider acting for SoAlarm, which Google says is not "sharing" |
| Account creation | Optional. Users can sign up with Google or with email and password |
| Delete account URL | https://sulaymoniy.github.io/soalarm/delete-account.html |

## Data types

| Category | Data type | Collected | Shared | Optional? | Processed ephemerally? | Purposes | Notes |
|---|---|---|---|---|---|---|---|
| Personal info | Email address | Yes | No | Optional (only if signed in) | No | Account management, App functionality | Firebase Authentication |
| Personal info | Name | Yes | No | Optional | No | Account management | Only with Google sign-in |
| Personal info | User IDs | Yes | No | Optional | No | Account management, App functionality | Firebase user ID |
| Location | Precise location | Yes | No | Optional | No | App functionality | Only run GPS routes in the backup of a signed-in user, while "Back up run routes" is on (on by default since Dec 5; it can be turned off) |
| Health and fitness | Fitness info | Yes | No | Optional | No | App functionality | Run distance, time, pace, splits, steps in the backup |
| Health and fitness | Health info | Yes | No | Optional | No | App functionality | Sleep session summaries in the backup (not medical) |
| App activity | Other user-generated content | Yes | No | Optional | No | App functionality | Alarms, labels, promises, settings in the backup |
| App activity | Other actions | Yes | No | Optional | No | App functionality | Wake-up history, streaks, achievements in the backup |
| App info and performance | Crash logs | Yes | No | Optional (Settings → Privacy → Send crash reports) | No | Analytics | Firebase Crashlytics, used only to fix crashes |
| App info and performance | Diagnostics | Yes | No | Optional | No | Analytics | Phone model, Android and app version in crash reports |
| Device or other IDs | Device or other IDs | Yes | No | Optional | No | Analytics | Crashlytics installation ID (random, not the advertising ID) |

## Not collected (answer "No" / leave unchecked)

- Photos and videos: camera frames are checked on the phone and thrown away.
- Audio: night-sound clips and the promise challenge stay on the phone.
- Approximate location (only precise, and only for backed-up routes).
- Financial info, contacts, messages, calendar, web browsing, files and docs, installed apps, search history.
- Advertising ID: not used (until ads are turned on; see below).
- Challenge statistics (times, fallback and stop rates per challenge): kept on the phone only, never uploaded or backed up.
- Financial info → Purchase history: not collected. SoAlarm Pro will be bought through Google Play, which handles payment; the app checks the purchase on the phone and sends nothing to the developer. (If purchases are ever verified on a server, update this.)
- The accuracy test screen (only in the APK shared outside the stores) writes a file on the phone that leaves it only if the user shares it.

## Other answers that changed

- Android's own app backup is off (`allowBackup=false`); cloud backup is the only way data leaves the phone.
- In-app review (Google Play's rating card) sends nothing to the developer.

## When ads are turned on (a build made with `-Pads=true`)

The answers above are for builds **without** ads (every build so far). Before uploading the first build with ads, change the form like this (these are what Google AdMob collects; see Google's "Data disclosure" page for the AdMob SDK):

| Category | Data type | Collected | Shared | Optional? | Purposes |
|---|---|---|---|---|---|
| Location | Approximate location | Yes | Yes | No | Advertising or marketing, Fraud prevention (from the IP address) |
| App activity | App interactions | Yes | Yes | No | Advertising or marketing, Analytics |
| App info and performance | Diagnostics | Yes | Yes | No | Advertising or marketing, Analytics, Fraud prevention |
| Device or other IDs | Device or other IDs | Yes | Yes | No | Advertising or marketing, Analytics, Fraud prevention (the advertising ID) |

- Overview: "Is data shared with third parties?" → **Yes** (Google AdMob).
- Play Console → App content → **Ads: "Yes, my app contains ads"**.
- Play Console → App content → **Advertising ID**: "Yes", purposes Advertising or marketing, Analytics (the ads SDK adds the `AD_ID` permission).
- Not for children: keep the target audience 13+, so AdMob may show normal ads.
- Publish the updated privacy policy (docs/privacy.html) before the build goes live.

## Security practices

- Data is encrypted in transit: Yes.
- Users can request deletion: Yes.
- Committed to the Play Families policy: No (not a children's app).
- Independent security review: No.
