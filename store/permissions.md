# Permissions audit: store flavor

Taken from the merged manifest of the **store** release build (your own manifest plus what libraries add). The store build has **one opt-in accessibility service** (Prevent power-off, needs the Play declaration in `store/play-accessibility-declaration.md`), **no** device admin (unless built with `-PstoreProtections=both`) and no background location.

## Runtime permissions (the user sees a pop-up)

| Permission | Why SoAlarm needs it | When it's asked |
|---|---|---|
| `POST_NOTIFICATIONS` | Show the ringing alarm, snooze and run/sleep notifications | On the first-run permissions page, or from a card that explains why |
| `CAMERA` | Hand-washing, push-ups and code-scan challenges. Frames are checked on the phone (MediaPipe for hands and pose, ML Kit for codes) and thrown away | Only when an alarm uses a camera challenge: when you pick it (also on the first-run permissions page), after saving a Quick alarm, or from the "Camera: used only while an alarm rings…" card |
| `RECORD_AUDIO` | "Say your promise" challenge and the optional night-sounds diary (clips stay on the phone) | When you pick the promise challenge (also on the first-run permissions page), or switch on Night sounds in Settings |
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | Measure a run, and the "Step outside" challenge | When you start a GPS run, or pick the Step outside challenge. Never in the background |
| `READ_MEDIA_AUDIO` (Android 13+), `READ_EXTERNAL_STORAGE` (Android 12 and older) | List the music on the phone so it can be chosen as an alarm sound. Files are played where they are, never uploaded | Only when the user opens the "Device" section of the sound picker, below a line that explains why |
| `ACTIVITY_RECOGNITION` | Step counting: stairs challenge, treadmill runs, sleep movement | When you pick the stairs challenge (also on the first-run permissions page), start a treadmill run, or start sleep tracking |

## Special access (the user turns it on in system Settings)

| Permission | Why | Notes |
|---|---|---|
| `USE_EXACT_ALARM` (Android 13+), `SCHEDULE_EXACT_ALARM` (Android 12 only) | Ring at the exact minute | Google Play allows USE_EXACT_ALARM only for alarm clock and calendar apps: SoAlarm's core function is an alarm clock. Declare it in Play Console → App content → Exact alarm |
| `USE_FULL_SCREEN_INTENT` | Open the alarm screen over the lock screen | Play allows it for alarm and calling apps. Declare "Alarm" in Play Console → App content → Full-screen intent |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Ask to be left out of battery optimisation so alarms and the wake-up check are never delayed | **Review risk on Google Play:** Play only allows this when Doze breaks the app's core function. Alarms use `setAlarmClock`, which Doze already exempts. Galaxy Store accepts it. If Google rejects it, remove this line for the Play upload; the alarm still rings |

## Normal permissions (no pop-up)

| Permission | Why |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Optional sign-in, cloud backup, crash reports, OpenStreetMap map tiles. Never on the alarm path |
| `RECEIVE_BOOT_COMPLETED` | Put alarms back after a restart, ring an alarm missed while the phone was off |
| `WAKE_LOCK` | Keep the CPU awake while the alarm rings, during a run, for smart wake |
| `VIBRATE` | Vibrating alarm and haptics |
| `FOREGROUND_SERVICE` + typed ones below | Required to run the services below |
| `com.google.android.providers.gsf.permission.READ_GSERVICES` | Added by Google Play services libraries (ML Kit, Firebase); not dangerous, nothing for the user to see |
| `com.sulaymoniy.soalarm.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Added by AndroidX for private broadcast receivers; only SoAlarm holds it |

**Removed:** `USE_BIOMETRIC` and `USE_FINGERPRINT` (added by the sign-in libraries; SoAlarm has no biometric login).

**Not in the store build (checked Dec 6 on the merged manifest):** `com.android.vending.BILLING` (removed until Play Billing is connected; the Galaxy build must never have it), `com.google.android.gms.permission.AD_ID` (only in builds made with `-Pads=true`), the device admin (Prevent uninstall: full build, or `-PstoreProtections=both`). The accessibility service `PowerGuardService` IS in the store build since Dec 7 (`-PstoreProtections=none` removes it). `android:allowBackup` is `false`.

## Foreground services (Google Play asks for a declaration and a short video for each type)

| Service | Types | Why | What the video should show |
|---|---|---|---|
| `AlarmService` | `systemExempted` (Android 14+), `mediaPlayback` (Android 10–13) | Plays the alarm sound until the challenge is done; alarm clock apps are allowed `systemExempted` | An alarm ringing over the lock screen with its notification, then stopped by a challenge |
| `RunService` | `location`, `health` | Records a run the user started: GPS for outdoor runs, the step counter for treadmill runs | Start a run, lock the phone, the run notification keeps counting, stop the run |
| `SleepService` | `health`, `microphone` | A sleep session the user started: movement while charging, and the optional night-sounds diary | Start a sleep session from Good night, the ongoing notification, stop it in the morning |
