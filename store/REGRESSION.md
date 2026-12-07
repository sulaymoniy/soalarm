# Regression test (plan 7.1)

Store build (Pro for all, no ads), Galaxy A53 (Android 16), by adb. ✅ works · 🔧 bug found and fixed (commit) · ⚠️ needs the owner · ⏭ not testable here.

## First run, account and backup (Dec 5)

| Check | Result |
|---|---|
| Fresh install (the app's data was cleared) → story → welcome | ✅ |
| Sign in with Google (account picker, no password) | ✅ "Signed in as …" |
| Restore offer after sign-in (backup from Dec 1: 1 alarm, 2 runs, 10 wake-ups) → Restore | ✅ alarm restored |
| Permissions page: notifications, battery (exact alarms and full-screen already ✓) | ✅ |
| First alarm: "Type time" | 🔧 typing 0715 gave 07:00: after the hour auto-advanced, the minute field kept its old text and refused new digits; multi-digit input was dropped. Replaced Material's TimeInput with our own fields (the field you move to is selected and replaced). |
| "Test it now?" offer after the first alarm | ✅ |
| First alarm scheduled at the exact minute (dumpsys alarm) | ✅ |

## Normal alarm and the ring flow (Dec 5, 18:27 daily alarm, math)

| Check | Result |
|---|---|
| Rings at the set minute over the lock screen | ✅ 18:27:00 |
| "Roger that!" → challenge; no activity for 30 s → rings again, back to the ring screen | ✅ |
| After 3 timeouts (snooze 3): "No more breaks. The alarm plays until you finish." | ✅ |
| Idle tip after 10 s | 🔧 the tip took its own line and pushed the whole keypad down; the first digit made it vanish and the keypad jumped back, so the next taps hit the wrong keys (it happened to me 3 times). The grace strip now has a fixed height and the tip replaces its message. |
| App killed mid-ring (another session reinstalled it at 18:33) | ✅ RingGuard rang again ~3 s later, safe mode (math), same step |
| Ring screen relaunched → math restarts at problem 1 with new sums | ⚠️ progress inside a challenge is lost when the ring screen is rebuilt after the app is killed; the step is kept. Acceptable for a rare crash/update? |
| Solving the last sum stops the alarm; daily alarm rescheduled for tomorrow 18:27 | ✅ |
| Wake-up appears in Report | 🔧 only after the next app start (the queue was flushed only when the alarm list opened). Now flushed right after the alarm, when the phone is unlocked. |
| Report → "Your challenges" | ✅ Math 6 min 58 s · 🔧 it was titled "Day by day" under its own title |
| `am force-stop` (my mistake) → reopening the app reschedules every alarm | ✅ |

## Quick alarm and snooze (Dec 5, 18:45)

| Check | Result |
|---|---|
| + → Quick alarm → custom 2 min → Start; rings over the lock screen | ✅ 18:48:00 |
| Time shown in the dialog | 🔧 showed 18:47, rang 18:48: the dialog didn't use the alarm's round-to-the-nearest-minute. Both now use `QuickAlarm.ringTime`. |
| Label on the ring screen | 🔧 "Quick alarm · 2 min" was hard-coded English; now from strings (ru/uz) |
| After Start, the camera permission is asked (wash is the default challenge) | ✅ asked at the right moment |
| Snooze → ring stops, snooze alarm exactly 5 min later | ✅ 18:53:45 |

## Fixes checked, wake-up check, "Test it now" and the challenges (Dec 6)

| Check | Result |
|---|---|
| Install over the existing app (`adb install -r`, same key) keeps the data | ✅ |
| Type time: typing 1-7-4-6 → 17:46 | ✅ (fix 717659b) |
| Idle tip: tip inside the strip, the keypad doesn't move | ✅ (fix cee2d96) |
| Wake-up moment after a real alarm: Bubo, "2 day streak", Continue/Share after 1.5 s, closes by itself | ✅ |
| Report shows the morning at once | ✅ when the alarm ends unlocked · 🔧 when it ends on the locked phone it waited for an app restart; MainActivity now flushes on resume (d0bb115) |
| Wake-up check 3 min: "Still awake?" 60 s countdown → no answer → rings again (no snooze), solved → no second log or celebration | ✅ |
| "Test it now" in the store build: rings over the lock screen 61 s later | ✅ |
| Store build has no Water challenge | ✅ |
| 5 challenges chained (math, stairs, promise, push-ups, step outside): "1 of 5" … "5 of 5" | ✅ |
| "Can't do it right now?" countdown | 🔧 restarted at 3:00 after every "Roger that" break, so it only unlocked after the last break. Now runs from when the step was first shown (62c6be9); checked: 1:27 left after a break. |
| Stairs, promise: way out → "Solve math instead" (hard) → next step | ✅ |
| One wrong-looking answer (640 for 80 × 8 was rejected once) | ⚠️ could not reproduce; probably a missed tap of mine |

## Silent checks: reports, languages, font, Pro locks, ads, backup (Dec 7)

| Check | Result |
|---|---|
| Update over the existing app (AGP 9.5.3 build, same key): alarms and data kept | ✅ |
| Report: Wake up (Dec 6, 17:48, no snooze), Sleep (empty state), Run (records), Habit (Night Owl, 4 mornings) | ✅ |
| Language changed in Android's own app-language settings while the app runs | 🔧 bottom tabs stayed English (texts built once per process). The app now restarts itself like the in-app picker does, never while ringing/tracking (20f68d9) |
| Largest font (2.0) on the alarm list | 🔧 bubble cut "Каждый день" to "Каждый" and pushed the ⋮ menu out; text inside bubbles now caps at 1.3x (b19ce35) |
| ru/uz at the largest font: alarm list, Settings, alarm editor | ✅ wraps, no overlap |
| Free plan (`-PbetaAllPro=false`): slots 2–5 and Wake-up check show PRO; Stairs and Push-ups PRO in the picker; PRO slot opens the paywall ("Coming soon") | ✅ |
| Free plan, existing 5-challenge alarm: editor note "this alarm still rings, with its first free challenge" | ✅ |
| Store APK has no ads code (no `com/google/android/gms/ads` in the dex, no AdMob ID) | ✅ |
| Back up now → "Last backup: just now" | ✅ |
| Wash hands detail page says "One hand is enough" twice (subtitle and hint line) | ⚠️ cosmetic, left as is |

## Ringing checks: free plan, Preview, Surprise me (Dec 7)

| Check | Result |
|---|---|
| Free plan, 5-challenge alarm, "Test it now": rings over the lock screen 3 s after the minute; only Math (no "1 of 5"); 3 sums → "Good morning!", sound stops | ✅ |
| Pro build back (`betaAllPro` true) installed over it, same key | ✅ |
| Preview: rings at once; Snooze → "Preview: snooze isn't used"; Roger that → "1 of 5"; Exit preview stops the sound | ✅ |
| Surprise me (on a copy of the 17:46 alarm), "Test it now": one challenge picked (Say your promise), no "1 of 5" | ✅ |
| Picked challenge needs the microphone, which is off on this phone → "Permission for Say your promise is off. Solve math instead." (hard math), then the alarm stops | ✅ safe fallback |
| Quick alarm 2 min, Wash hands: rings 13:57:00; back camera opens (`media.camera` client = SoAlarm) | ✅ |
| Wash with no hand in view (phone face-up): idle tip "Hold your hand up to the camera, with the light on."; after 3 min "Can't wash right now? Solve math instead" → 5 harder problems → alarm stops | ✅ fallback; real washing still to do by the owner |
| Wash screen: the "?" help button overlaps the first letters of "Wash your hand…" | ⚠️ cosmetic |
| Scan code, Step outside, reboot before unlock / Direct Boot, run (GPS + treadmill), sleep | ⏭ need the owner's hands; not done |
