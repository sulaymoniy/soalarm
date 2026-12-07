# SoAlarm plan: December 2026 → Google Play launch (early February 2027)

Work through the phases **in order**. After each task: build, test on the phone (adb) when it touches behaviour, commit ("<phase>.<task>: …"), tick its box here, and reply to the owner in at most 6 lines. Stop at every **⏸ OWNER** step and wait.

## Rules for every task
- The alarm must **always ring and never be silent**; no setting, Pro lock, crash or missing file may stop it. Nobody is ever trapped (fallback challenges stay).
- Nothing that keeps an alarm reliable is ever a Pro feature.
- **Protections (decided 2026-12-07, owner's call after seeing Alarmy on Play):** the store build has **Prevent power-off** (opt-in, free, consent dialog, Emergency call button on the ring screen, Play declaration in `store/play-accessibility-declaration.md`). **Prevent uninstall** stays out of the first Play release and comes in an update after approval (`-PstoreProtections=both`). One switch: `-PstoreProtections=none|power|both`. Known risk: Play's Accessibility policy ("work around platform security controls") and Malware policy ("Don't use device admin features to block uninstallation"); the app is published from another person's established account, so strikes land on it. The water challenge stays hidden in store.
- Only ship assets we own or that have a clear free licence (record them in `assets/sounds/LICENSES.md` / credits). No copied art, sounds or other apps' content.
- Every user-visible text goes in strings.xml with **en, ru, uz**.
- Keep changes small and focused; don't refactor unrelated code. Raise `versionCode` for every build the owner will distribute.

---

## Phase 1: Ring flow (now)
- [x] **1.1 "Roger that" grace timer** (replaces "sound keeps playing during a challenge")
  - "Roger that!" **silences** sound + vibration and starts the challenge with a **30 s inactivity timer** (thin countdown bar at the top: "Keep going, or the alarm rings again").
  - Real activity resets it to 30 s. Each challenge defines its signal (exhaustive `when`): Math = keypad tap · Wash = hand in frame / rubbing progress · Push-ups = person in pose / a rep · Stairs = a step · Scan = code-like pattern or phone moving · Promise = light rising or speech · Step outside = distance/steps increasing.
  - Timer hits 0 → sound + vibration back at **full volume**, ringing screen with "Roger that!" again (idle count +1).
  - Grace rounds **n = max(1, the alarm's snooze count)**. After n timeouts, "Roger that!" no longer silences: the sound keeps playing at ~35 % of the set volume (can't be lowered), returns to full after 30 s without activity, and **stops only when all challenges are done**. Show "No more breaks. The alarm plays until you finish."
  - Snooze works as before. State survives the ring screen reopening / process death (RingState). Preview behaves the same but logs nothing.
  - Unit tests for the state machine (reset on activity, ring again on timeout, quiet continuous after n, stop on completion, n = 1 when snooze is off).
- [x] **1.2 "Why SoAlarm" in Settings**: a row directly below the account/profile card (Bubo icon, "The story behind the app") opening the existing story pager.

## Phase 2: Technical optimisation
Measure before/after and report a table.
- [x] **2.1 Size**: find what fills the ~98 MB store APK; ABI splits for the APK, AAB for Play; load big camera/ML models only when a camera challenge is first used; remove unused libraries and resources. Goal: Play download under ~40 MB.
- [x] **2.2 Speed**: cold start, and alarm trigger → ringing screen visible (nothing heavy before it shows); baseline profile covers the alarm list and the ringing screen.
- [x] **2.3 Smoothness**: bubbles, steam, charts, time setter: fix the worst dropped frames on a low-end setting.
- [x] **2.4 Battery**: no sensors, GPS or wake locks held when idle; estimate overnight drain with sleep tracking.
  - _Idle check passed (no wake locks, sensors or GPS). Sleep tracking on battery (Nov 30, 18 min, Galaxy A53): SoAlarm's own share ≈ 0.45 mAh/h with the screen off, ≤ 4.7 mAh/h counting Play services' sleep-API wake locks → **about 4–38 mAh (0.1–0.8 %) per 8-hour night**. Not measured: the night-sounds diary (microphone all night, Pro), off on this phone._

## Phase 3: Free / Pro (locks only, purchases later)
- [x] **3.1 Entitlements**: one `ProStatus` source of truth, cached in device-protected storage. Sources: a `betaAllPro` build flag (**true** for now, so every beta tester has Pro), later Google Play Billing.
- [x] **3.2 What's Pro** (only enforced when not Pro):
  - Push-ups and Stairs challenges ("PRO" badge in the picker)
  - More than 1 challenge per alarm (slots 2–5 locked)
  - Wake-up check · Smart wake
  - Sound packs Fun and Loud (Default, Calm, the user's own songs and phone sounds stay free)
  - All wallpaper realms and all soaps (a starter set stays free)
  - Streak freeze (1 per month) · Night sounds diary · Premium share-card designs
    - _Note: streak freeze and premium share-card designs don't exist yet; they'll be Pro when built._
  - **Free forever, never locked: everything in Reports and in Running**, cloud backup, unlimited alarms, the other challenges, the steam streak.
  - Safety: an alarm using a Pro feature when the user isn't Pro still rings, with the first allowed challenge (fallback Math); the editor shows a short note.
- [x] **3.3 Paywall screen** in the app's style (navy/peach, Bubo): what Pro adds, plan placeholders (Monthly / Yearly / Lifetime), "Start 7-day free trial", "Restore purchases", privacy link. Buttons show "Coming soon" until Billing is connected. A "SoAlarm Pro" row in Settings under the profile card.
- [x] **3.4 Billing scaffold**: Play Billing Library behind an interface; product IDs `soalarm_pro_monthly`, `soalarm_pro_yearly`, `soalarm_pro_lifetime`; acknowledge + restore. Not called yet. Write down what the owner must set up in Play Console.

## ⏸ OWNER: beta update
- [ ] Raise versionCode, build the store APK → the owner uploads it to Firebase App Distribution and distributes to the **Beta testers** group.
  _Nov 28: versionCode 12 built; the owner chose not to upload it. Phase 4 waits for a beta._

## Phase 4: Feedback round (≈ a week of real mornings)
_Dec 5: no beta testers yet, so this is **owner self-testing**: the owner reports bugs as they come up, and they are fixed first (one commit each)._
- [ ] **4.1** The owner brings tester feedback and Crashlytics crashes → fix bugs first (one commit each).
- [ ] **4.2** One UI pass based on the most common confusion (the owner will list it). Check ru/uz and the largest font size on every changed screen.
- [ ] ⏸ OWNER: next beta build to the Beta testers group.

## Phase 5: Ads groundwork (test ads only, live after launch)
- [x] **5.1** AdMob SDK via the version catalog, **test ad unit IDs only**, behind a remote/build switch that is **off** in store builds until the owner turns it on.
- [x] **5.2** Placement: banner or native ads only (no pop-ups/interstitials), only on calm screens (alarm list bottom, reports, run history). **Never** on the ringing screen, challenges, lock screen, onboarding or the paywall. Pro users never see ads.
- [x] **5.3** Google UMP consent flow; update PRIVACY_POLICY.md, docs/privacy.html and store/data-safety.md for ads.
- [x] **5.4** Write `store/ADMOB_SETUP.md` for the owner: creating the AdMob account, real ad unit IDs, and **Blocking controls** (block sensitive categories such as alcohol, gambling & betting, dating, sexual content; how to block specific advertisers), and the payout/tax setup.

## Phase 6: Challenges and UI that people trust every morning
Goal: no 1★ "it didn't work" reviews; a normal morning takes ~1–3 minutes; everything is clear half asleep.

### Challenges
- [x] **6.1 Accuracy test kit**: in the full/debug flavor, a "Challenge accuracy" screen that records, per attempt, the challenge, outcome (passed / fallback / abandoned), time taken and key detector values (light level, blur, foam share, pose confidence…), saved on the phone and exportable as CSV. Write `store/ACCURACY_TEST.md`: what the owner should try (dim light, bright light, different sinks/soaps, skin tones, a cheap phone, glasses on/off for push-ups, etc.) and how many attempts per case.
- [ ] **6.2 Tune for fairness**: using the owner's CSV results, adjust thresholds so a real attempt passes reliably. A missed real wash/push-up is worse than an occasional easy pass. Record before/after pass rates in the commit message.
- [x] **6.3 On-device challenge stats** (all builds, never uploaded): per challenge type, average completion time, fallback rate, abandon rate. Shown to the user in Report → Wake up as "Your challenges" (fastest, slowest), and used by 6.4/6.5.
- [x] **6.4 Time budget**: if a challenge's typical time is over ~3 minutes for this user, show a gentle suggestion in the editor ("This usually takes you 4 min. Try an easier level?"). Default levels should land at 1–3 minutes.
- [x] **6.5 Adaptive difficulty** (opt-in per alarm, off by default): if the user finishes math / push-ups / stairs quickly 5 mornings in a row, suggest the next level; if they often need the fallback, suggest an easier one. Never change it silently.
- [x] **6.6 Random rotation** (per alarm option "Surprise me"): pick one challenge each morning from the user's chosen set, so mornings don't get automatic. Pro rules still apply (free = 1 challenge from free types).
- [x] **6.7 Always-visible progress**: every challenge shows clear live progress (ring / counter / "2 of 3") and a one-line "what to do now" hint; if the detector sees nothing for ~10 s, show a helpful tip ("Move your hand into the frame", "Turn on the light").
- [x] **6.8 Easy swap and fallback**: on the challenge screen, a small "Can't do this now?" that is always reachable (the existing fallback rules decide when it unlocks), and in the editor a quick way to swap a challenge for another. Explain once in onboarding that nobody gets stuck.

### UI
- [x] **6.9 Fast first run**: from install to the first alarm saved in under 60 seconds; ask only the permissions the chosen challenge needs, at the moment they're needed. Measure it on the phone and report the time.
  - _Dec 1, fresh install on the emulator (the phone was disconnected, and a fresh install there would wipe its data): 14 taps from launch to the saved 7:00 alarm (story 4, welcome, account, pick, 2 permission dialogs, next, done); every screen responds at once. At a reading pace (~3–4 s a screen) that is about 40–45 s, under 60 s. Exact alarms and full-screen were already granted._
- [x] **6.10 "Test it now"**: after the first alarm is saved (and from the alarm menu), offer a 1-minute real test (lock screen, sound, challenge) so the user trusts it before tomorrow. Logs nothing, keeps the streak untouched.
- [x] **6.11 Ringing screen for half-asleep eyes**: maximum contrast, huge "Roger that!", nothing that can be misread or mis-tapped; check on a small phone and with the largest font.
- [x] **6.12 Night-friendly**: between the user's bedtime and wake time, the app opens dim (darker palette, no bright flashes) when setting alarms in bed.
- [x] **6.13 Consistency pass**: one set of cards, buttons, colours, icons and spacing on every screen; list and fix screens that look older or different.
- [x] **6.14 Accessibility + languages**: big touch targets (≥ 48 dp), TalkBack labels on every control, largest font size without overlap, and every screen checked in Uzbek and Russian (long words).
- [x] **6.15 Wake-up moment**: after the last challenge, a short rewarding moment (steam streak + one short line), never a wall of stats; then straight to the home screen.
  - _Not yet seen on the phone: it only shows after the first real alarm of a day._
- [x] **6.16 Bookshelf browsing (ShelfCarousel)** — our own design in the app's navy/peach style; take only the interaction idea: items shown as narrow spines standing on a shelf; the selected one swings out in 3D to show its front while neighbours slide aside.
  - Reusable ShelfCarousel: spines ~56–72 dp wide on a subtle shelf ledge; horizontal drag/fling with snapping; tap a spine to select it; the selected item animates width (spine → cover, ~260 dp) and rotationY (~80° → 0°, graphicsLayer with a large cameraDistance) with a slight lift and shadow; the previous one swings back; spring ~350 ms, interruptible; only visible items composed; draw-phase animation. Each item supplies spine content (colour, icon, vertical title) and cover content (any composable). TalkBack: each item is a named button; cover actions reachable. "Remove animations" → current grid/list.
  - Use it in the challenge picker (cover = the ChallengeDemo animation, one-line tip, PRO badge, "Choose"; keep a "Show as grid" toggle) and the soap collection (cover = the soap large, its name, how/when earned; locked soaps stay frosted).
- [x] **6.17 Albums on a shelf: wallpapers and sound packs** (reuse ShelfCarousel from 6.16)
  - Wallpapers: each realm (Space, Nature, Simple colour, Success, Legends, …) is an album standing on the shelf: the spine shows the realm name + a thin strip of its colours; when it swings out, the cover shows a large preview of the current wallpaper with small thumbnails underneath; swipe on the cover (or tap thumbnails) to browse that realm's wallpapers; "Use this" sets it; "From gallery" stays as a last album with a + on its spine. PRO realms/wallpapers show the PRO badge and open the paywall when chosen.
  - Sound packs: each section (Default, Calm, Fun, Loud, My sounds, Device) is a record-sleeve-style album: the spine shows the pack name and an icon; the cover lists the pack's sounds with ▶ preview (a small turning-disc animation while playing) and a radio to select; "Add sound" stays available on the My sounds album. PRO packs (Fun, Loud) show the PRO badge.
  - Keep the selection exactly in sync with the current wallpaper/sound of the alarm being edited; Back/Select behave as now. A "Show as list" toggle keeps the old view.
  - Check smoothness on a low-end setting (wallpaper thumbnails cached at small size; no full-size images while scrolling).

## Phase 7: Launch readiness
- [ ] **7.1** Full regression test on my phone (adb), store build: every alarm path (normal, Quick, Test it now, Preview, Surprise me, snooze, grace timer rounds, wake-up check, reboot before unlock, Direct Boot), every challenge incl. fallbacks, sign-in/backup/restore, run (GPS + treadmill), sleep, reports, Pro locks with betaAllPro on AND temporarily off, ads switch off in store, all three languages, largest font. Fix every bug found (one commit each); list anything that needs my decision.
- [ ] **7.2** Crash sweep: adb logcat crash buffer + Crashlytics; fix root causes.
- [x] **7.3** Update PRIVACY_POLICY.md, docs/*.html, store/data-safety.md and store/permissions.md for everything added since they were written (challenge stats, accuracy kit, ads groundwork, Pro, Test it now, etc.); tell me which docs pages I must re-upload to GitHub Pages.
- [x] **7.4** In-app review prompt (Google Play In-App Review API): only after a good moment (e.g. a 3- and 7-day streak), never after a failed/abandoned challenge or a crash, at most once per ~60 days. Behind a switch, inactive outside Google Play builds.
- [x] **7.5** Store listing ASO: rewrite store/listing-en.md, -ru.md, -uz.md with a 30-char title, an 80-char short description and a full description that naturally use what people search (alarm clock, wake up, loud alarm, mission alarm, heavy sleeper, morning routine; and the ru/uz equivalents). Mention "the alarm you stop by washing your hand". No claims about competitors, no medical claims.
- [x] **7.6** Update store/screenshots.md for the new screens worth showing (bookshelf picker, Test it now, wake-up moment).
- [x] **7.7** Beta build: raise versionCode, build the store APK (universal) and AAB, and tell me the file paths.

## January: Google Play (owner)
- [ ] ⏸ OWNER: Play Console account ($25) + identity verification.
- [ ] Release build (AAB), closed testing track, 12+ testers opted in for **14 days**.
- [ ] Fix what testers find; apply for production; Google review.
- [ ] After approval: connect Play Billing (Pro), turn `betaAllPro` off for store builds, then plan 1.1 (ads on; Prevent uninstall with `-PstoreProtections=both`, see the rules at the top).

## Pro additions (Dec 7, our own design)
- [x] **P.1** Squats challenge (Pro), camera pose count with a no-camera fallback, like Push-ups.
- [x] **P.2** Extra loud (Pro): extra gain on top of the set volume; it can only make the alarm louder, never quieter or silent.
- [x] **P.3** Speak the time and/or the alarm label while ringing (Pro), in the app language.

## Polish round (Dec 7)
- [x] **R.1** BUG: the "?" on challenge screens covered the title. It now has its own row above the challenge and a fixed-size glyph (safe at the largest font).
- [x] **R.2** BUG: push-ups/squats counted from head-only + shaking. Now: whole body (head→ankles) seen first ("Show your whole body"), shaky frames dropped, a rep needs a real bend AND the body travelling (BodyRepCounter, 9 tests).
- [x] **R.3** UI: challenge, sound and wallpaper pickers are now chips (follow the scroll, tap to jump) + sections + big tiles with a check; sounds a list with ▶. Shelf/album modes, their toggles and strings deleted (the soap shelf keeps ShelfCarousel).
- [x] **R.4** Wallpapers: Motivation, Space, Simple, Illustration, Animal, Landscape (+ My photos), 8+ each; NASA, Wikimedia CC0/public domain photos and Cleveland Museum CC0 artworks (CREDITS.md); Success/Legends removed, old choices move to a default (DB v11); WebP + thumbs, app +6.4 MB.
- [x] **R.5** Sounds: Default, Loud, Classic, Nature, Cheerful, Calm, Motivation, Fun (+ My sounds), 8 each (15 old kept, 49 new, all synthesized); Bubo motif (sol-do-mi-re, short-short-short-long) in 35+ of them; Loud mastered to -12.5 dB; Fun and Loud stay Pro; only the sounds alarms use are pre-made on the phone.

## Escape fix (Dec 8)
- [x] **E.1** Leaving the ring screen mid-alarm (Home, Recents, shade, another app, lock): full volume again after 0.7 s, even in a "Roger that" break (every real alarm). Opt-in "Keep the alarm on screen" (Display over other apps, asked with an explanation in Settings) brings the screen back about once a second and closes the shade. Never during calls or after the emergency button; previews and "Test it now" keep their exit; stops when the alarm is finished. No accessibility.
- [ ] **E.2** Owner tests on the phone: Home, Recents, shade, Settings, lock/unlock, with Prevent uninstall on (test build = -PstoreProtections=both). Play default stays `power` until the owner says yes.
