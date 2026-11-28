# SoAlarm ads: what to set up in AdMob

The app side is ready but switched off. Ads exist only in builds made with `-Pads=true`; every
other build (all store builds so far) has no ads SDK at all. Even in a build with ads:

- one small banner at the end of the **alarm list**, the **report** and the **run history**, nowhere else
  (never while an alarm rings, in a challenge, on the lock screen, in onboarding or on the paywall);
- no pop-ups, no full-screen ads;
- **Pro users never see ads**, and the consent form comes before any ad where the law needs it.

Until you have real IDs, builds with ads use **Google's test IDs** (they show "Test Ad" and pay nothing).

## 1. Create the AdMob account

- [ ] Go to https://admob.google.com and sign in with the Google account that owns the Play
  Console account (keeps payments and linking simple).
- [ ] Country, time zone and **billing currency**: these can't be changed later.
- [ ] Accept the AdMob terms. AdMob reviews the account; that can take a few days.

## 2. Add the app and the banner ad unit

Do this **after** SoAlarm is published on Google Play (even in closed testing), so AdMob can link it
to the store listing. Until it's linked, AdMob serves only limited ads.

- [ ] Apps → Add app → Android → "Yes, it's listed" → find SoAlarm (`com.sulaymoniy.soalarm`).
- [ ] Copy the **App ID**: `ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY` (with a `~`).
- [ ] Ad units → Add ad unit → **Banner** → name it "Calm screens banner".
- [ ] Copy the **ad unit ID**: `ca-app-pub-XXXXXXXXXXXXXXXX/ZZZZZZZZZZ` (with a `/`).
- [ ] Settings → Test devices → add your phone (the advertising ID from Android Settings → Google → Ads)
  so your own taps never count. **Never tap your own live ads.** AdMob can close the account for it.

## 3. Consent message (EEA, UK, Switzerland)

The app already shows Google's consent form (UMP) before ads. You only write the message:

- [ ] Privacy & messaging → **European regulations** → Create message → choose SoAlarm, languages
  English and Russian (and Uzbek if the list offers it; otherwise English is shown), link the privacy policy
  `https://sulaymoniy.github.io/soalarm/privacy.html` → Publish.
- [ ] Optional: Privacy & messaging → **US states regulations** message, the same way.

Without a published message, the form doesn't show for real IDs and users there get no ads.

## 4. Blocking controls (what ads may NOT show)

AdMob → **Blocking controls** → All apps (or just SoAlarm):

- [ ] **Sensitive categories** → block: Alcohol, Gambling & betting, Dating, Sexual & reproductive health,
  Get rich quick, Cosmetic procedures & body modification, Drugs & supplements, Weight loss,
  References to sex & sexuality, Religion, Politics. (Each category has a Block switch; blocking
  lowers earnings a little.)
- [ ] **General categories**: optional, e.g. block "Gaming" if you don't want game ads.
- [ ] **Advertiser URLs**: paste a domain (e.g. `example-casino.com`) to block one advertiser everywhere.
- [ ] **Ad review center**: shows ads that ran in SoAlarm; tap Block on any single ad you don't want.
- [ ] Content → **Maximum ad content rating**: **G** (general audiences) or **PG**.

## 5. Payments and tax

- [ ] Payments → Payment info: name and address exactly as on your bank account.
- [ ] Check that payments are supported for **Uzbekistan**, and how (Payments → "Add payment method":
  wire transfer / EFT). If your country can't receive AdMob payments, don't turn ads on.
- [ ] **Tax info**: AdMob asks for US tax info (form W-8BEN for an individual outside the US). Without it,
  Google may withhold up to 30% from earnings from US users.
- [ ] Payouts happen monthly once the balance passes the threshold (about US$100), after you verify
  the address with a PIN letter that AdMob posts to you (after about US$10 earned).

## 6. app-ads.txt (recommended)

AdMob checks `https://<your developer website>/app-ads.txt` to prove the ads in SoAlarm are yours.
It must be at the **root** of the website listed in Play Console:

- [ ] Play Console → Store settings → Website: e.g. `https://sulaymoniy.github.io` (the root, not `/soalarm`).
- [ ] Put `app-ads.txt` (AdMob → Apps → app-ads.txt shows the exact line) in a GitHub repo named
  `sulaymoniy.github.io`, so it's served at `https://sulaymoniy.github.io/app-ads.txt`.

## 7. What the code and store need at that point (ask Claude)

- [ ] Build with ads and the real IDs, for example:
  `./gradlew :app:bundleStoreRelease -Pads=true -PadMobAppId=ca-app-pub-...~... -PadUnitBanner=ca-app-pub-.../...`
  (or put the three properties in `gradle.properties` on your computer, not in git).
- [ ] Raise `versionCode`.
- [ ] Play Console → App content → **Ads: Yes**, and **Advertising ID: Yes** (see `store/data-safety.md`,
  section "When ads are turned on"), and update the Data safety form.
- [ ] Publish the updated privacy page (`docs/privacy.html`) **before** the build goes live.
- [ ] Remove "No ads." from the store descriptions (`store/listing-*.md`, line 51) and say
  "Free with a small ad on a few screens; SoAlarm Pro has no ads."
- [ ] Galaxy Store: AdMob works there too; update Samsung's privacy answers the same way.
