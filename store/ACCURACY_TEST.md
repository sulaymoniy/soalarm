# Challenge accuracy test (for tuning, plan task 6.2)

Goal: a **real** wash / push-up / stairs / scan / promise / step-outside passes reliably, and a fake
one rarely does. A missed real attempt is worse than an occasional easy pass.

## 1. Install the test build

The accuracy kit is in the **full** build (the APK for friends), not in store builds.

```
./gradlew :app:assembleFullRelease
adb install -r app/build/outputs/apk/full/release/app-full-arm64-v8a-release.apk
```

It installs over the store build and keeps your alarms. Afterwards put the store build back the same way.

## 2. Where the results are

**Settings → Wake-up challenges → Challenge accuracy.** Every try is recorded there:
- real alarms (`ring`), editor previews (`preview`) and the test screens (`test`);
- the outcome: `passed` (the challenge itself), `fallback` (finished with math instead) or
  `abandoned` (closed, snoozed or stopped without finishing);
- the time it took and what the detectors saw (as `name=max/average`):
  `light` (camera brightness 0–255), `foam` (soap share of the hand), `sharp` (share of sharp
  frames), `rubHz`, `fps`, `washSec`, `pose` (pose-model confidence 0–1), `elbowDeg`, `reps`,
  `steps`, `heightM`, `lux`, `voiceDb`, `gpsAccM`, `distM`, `codeSeen`.

Run the tests from the same screen's section: **Challenge lab** (any challenge) and
**Test wash check** (hand washing). Then tap **Export CSV** and send me the file.

## 3. What to try

Do each case the number of times shown. Write the case in a note (e.g. "dim, sink 2, bar soap") with
the time, so I can match it to the CSV rows. Do the real thing first, then the "cheat" cases.

### Hand washing (Test wash check) — 40 tries
| Case | Tries |
|---|---|
| Normal bathroom light, your usual soap | 5 |
| **Dim light** (only a small lamp or the hallway light) | 5 |
| **Bright light** (all lights on, or daylight from a window) | 5 |
| A different sink (kitchen) | 5 |
| Liquid soap vs bar soap (both) | 5 |
| A different person, **darker or lighter skin** than yours (ask a family member) | 5 |
| Wet hands, **no soap** (should NOT pass) | 5 |
| Waving dry hands in front of the camera (should NOT pass) | 5 |

### Push-ups (Challenge lab → Push-ups) — 25 tries
| Case | Tries |
|---|---|
| Phone on the floor, side view, normal light | 5 |
| Dim room | 5 |
| **Glasses on**, then **glasses off** | 5 + 5 |
| Kneeling half push-ups (decide: should they count?) | 5 |

### Stairs, Scan, Promise, Step outside — 5 tries each
- Stairs: real stairs up and down; then walking on a flat floor (should NOT pass).
- Scan: your registered code in normal and dim light; a different code (should NOT pass).
- Promise: say it in a quiet room, then with a fan or TV on.
- Step outside: once outdoors, once by a window (should NOT pass).

### A cheap phone (if you can borrow one)
Repeat 5 normal hand-washing tries and 5 push-ups on it. The `fps` value shows how fast it is.

### Real mornings
Leave the full build on for a few days: your real alarms are recorded too (`ring`), which shows
how long a normal morning takes.

## 4. Send the results

Export CSV → send the file (Telegram/e-mail to yourself, then to me) with your note of the cases.
Nothing is uploaded by the app; the file only leaves the phone when you share it.
