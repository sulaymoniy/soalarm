# SoAlarm Pro: what to set up for Google Play Billing

The app side is ready but switched off: `app/src/main/java/com/sulaymoniy/soalarm/pro/Billing.kt`
(`PlayBilling`, behind the `Billing` interface) handles prices, purchase, acknowledge and restore.
Nothing calls it yet, and beta builds give everyone Pro (`BETA_ALL_PRO`).

## 1. Before anything: can you get paid?

- [ ] Check that Google Play **merchant accounts** are supported for developers in **Uzbekistan**
  (Play Console Help → "Supported locations for developer and merchant registration"). If not,
  you can't sell on Google Play from an Uzbek account; then Pro stays free or you sell another way.
- [ ] Play Console → Setup → Payments profile: create the merchant account, add bank details and tax info.

## 2. Create the products (Play Console → Monetize with Play → Products)

The IDs must be exactly these (they're in the code as `ProProducts`):

| Product | Type | Setup |
|---|---|---|
| `soalarm_pro_monthly` | Subscription | One base plan, auto-renewing, every 1 month. Offer: **7-day free trial** for new subscribers. |
| `soalarm_pro_yearly` | Subscription | One base plan, auto-renewing, every 1 year. Offer: **7-day free trial**. |
| `soalarm_pro_lifetime` | One-time product (in-app) | Non-consumable. |

- [ ] Set prices per country (Play converts from one base price; check UZS looks round).
- [ ] Activate each product and base plan.
- [ ] Settings → License testing: add your Gmail and the testers' so they can buy for free in tests.

## 3. What the code must change at that point (ask Claude)

- [ ] Connect the paywall buttons to `PlayBilling` (`start()` for prices, `buy()`, `restore()`),
  and call `restore()` once at app start so a renewal, expiry or refund reaches `ProStatus`.
- [ ] Build flavors for the two stores: a Google Play build **with** billing (delete the
  `com.android.vending.BILLING` removal in `app/src/store/AndroidManifest.xml` for it), and a
  Galaxy Store build **without** Google billing. The Galaxy Store requires Samsung In-App Purchase
  for anything sold there; until that is added, Pro in the Galaxy build stays free (`BETA_ALL_PRO`).
- [ ] Turn `BETA_ALL_PRO` off for the Google Play build (`-PbetaAllPro=false`, or change the default).
- [ ] Optional but recommended later: verify purchases on a server (Google Play Developer API +
  Real-time developer notifications). For now the app trusts Play's client result.

## 4. Store listing and policy

- [ ] Play Console → App content: nothing extra for subscriptions, but the store listing should
  say which features are Pro (the paywall lists them).
- [ ] The paywall must show the price, period and that it renews automatically before the
  purchase button (Play shows it in its own sheet too). The privacy link is already there.
