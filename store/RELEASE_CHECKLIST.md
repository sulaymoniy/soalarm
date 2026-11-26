# SoAlarm 1.0.0: what you must do yourself

## 1. Protect the signing key (do this first)

- [ ] Back up **C:\Users\User\keys\soalarm-upload.jks** and **keystore.properties** (repo root) to two places that aren't this PC, e.g. an encrypted USB stick and a password manager or private cloud folder. Without them you can never update the Galaxy Store app.
- [ ] Put the keystore password (it's in keystore.properties) in your password manager too.
- [ ] Never commit either file (both are already in .gitignore).

## 2. Firebase

- [ ] Firebase console → Project settings → your Android app → **Add fingerprint**: release SHA-1 `FA:32:38:C5:73:05:2B:98:3F:3C:BC:B0:BD:E0:68:91:82:0C:93:D5` (and the SHA-256 `94:6E:CA:7E:FC:5A:2E:FA:FC:B8:D1:5E:76:E4:CE:CC:FD:76:CD:1E:BE:CB:ED:7E:37:1A:8A:A0:CF:1A:60:EF`). Without it, Google sign-in fails in the release build.
- [ ] Later, for Google Play: after the first upload, copy the **App signing key** SHA-1 from Play Console → Test and release → App integrity, and add it to Firebase as well.
- [ ] Download the updated google-services.json only if Firebase asks you to (adding a fingerprint usually doesn't change it).

## 3. Test the store build on your phone

The release APK is signed with the new key, and your phone has the debug build (debug key). Android won't install one over the other, so installing it means **uninstalling the current app, which deletes your alarms and history** (sign in and tap Back up now first, then restore after). Turn off "Prevent app uninstall" first, or Android won't let you uninstall.

- [ ] Settings → Account & backup → **Back up now** on the debug app.
- [ ] Settings → turn off Prevent app uninstall. Uninstall SoAlarm.
- [ ] Install: `adb install app\build\outputs\apk\store\release\app-store-release.apk`
- [ ] Test: an alarm rings over the lock screen and the hand-washing challenge stops it; sign in with Google; restore and Back up now; a short GPS run; the notification shows; a restart before unlocking still rings.
- [ ] Check that Settings has no Prevent power-off / Prevent uninstall, no Challenge lab, no Developer section, and the water challenge isn't in the picker.

## 4. Host the privacy pages (free)

Your repo is **private**, and free GitHub Pages only works on public repos. Use a small public repo just for the pages:

1. On GitHub, create a **public** repo named exactly `sulaymoniy.github.io`.
2. Create a folder `soalarm` in it and upload `docs/index.html`, `docs/privacy.html` and `docs/delete-account.html` into that folder (Add file → Upload files).
3. Repo → Settings → Pages → Source: "Deploy from a branch", branch `main`, folder `/ (root)` → Save.
4. After a minute, check https://sulaymoniy.github.io/soalarm/privacy.html and https://sulaymoniy.github.io/soalarm/delete-account.html.
5. When the policy changes, regenerate the pages and upload them again.

- [ ] Replace **SUPPORT_EMAIL** in PRIVACY_POLICY.md, docs/privacy.html, docs/delete-account.html and store/listing-en.md with a real support address (a new Gmail just for SoAlarm is fine). Stores show it publicly.

## 5. Samsung Galaxy Store (first)

- [ ] Create a Samsung Seller Portal account (seller.samsungapps.com) and finish the commercial/individual seller details.
- [ ] Add new app → Android → upload **app-store-release.apk**.
- [ ] Fill in the listing from store/listing-en.md (+ ru, uz), screenshots from store/screenshots.md, the 512 × 512 icon, category Lifestyle.
- [ ] Age rating: answers in store/content-rating.md. Privacy policy URL: the GitHub Pages link.
- [ ] Mention in the review notes: "Alarm clock app. To test: create an alarm 2 minutes ahead with the Math challenge, lock the phone, solve the problems to stop it." (Reviewers can't wash hands at their desk.)

## 6. Google Play (later)

- [ ] Create a Play developer account (one-time $25), verify your identity.
- [ ] New personal accounts must run a **closed test with at least 12 testers for 14 days** before production. Plan for it.
- [ ] Create the app, upload **app-store-release.aab** (Play App Signing: let Google manage the app signing key; your .jks stays the upload key).
- [ ] App content: privacy policy URL, ads = No, data safety (store/data-safety.md), content rating (store/content-rating.md), target audience 18+.
- [ ] Declarations: Exact alarm (alarm clock), Full-screen intent (alarm), Foreground services (store/permissions.md, record the short videos), Health apps declaration if asked (general wellness, not medical).
- [ ] If Play rejects REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, remove it for the Play build (see store/permissions.md).
- [ ] Every new upload: raise `versionCode` in app/build.gradle.kts.

## 7. The full APK for friends

- [ ] Build with `./gradlew assembleFullRelease` and share `app/build/outputs/apk/full/release/app-full-release.apk`. It's signed with the same key, so friends can update it, but it can't be installed next to the store version (same package name).
