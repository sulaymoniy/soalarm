# Google Play: Accessibility API declaration for "Prevent power-off"

Play Console → App content → **Sensitive app permissions / Accessibility API**. Fill it in for every release whose store build has `PowerGuardService` (the default, `-PstoreProtections=power`). If Google rejects it, rebuild with `-PstoreProtections=none` and upload that: the service is then gone completely.

## Settings in the app (already done)
- Off by default; free (never a Pro feature). Turned on only by the user: Settings → Prevent power-off, or per alarm in the editor.
- Before Android's accessibility page opens, SoAlarm shows a consent dialog (what it does / doesn't do) with **Agree** and **Not now**.
- `isAccessibilityTool="false"`, `canRetrieveWindowContent="false"`; it listens only for window changes, acts only while an alarm rings and the user opted in.
- Easy to turn off: the same Settings switch, or Android Settings → Accessibility → SoAlarm.
- Never blocks emergency calls: while it is on, the ringing screen has an **Emergency call** button (emergency dialer). The lock screen's own emergency call is untouched.
- A forced restart (Power + Volume down) can't be blocked; the alarm rings again after the phone restarts.

## Declaration text (paste in English)

**Which features of your app use the Accessibility API?**
Prevent power-off: an optional alarm feature.

**Describe what the feature does and why it needs the Accessibility API**
SoAlarm is an alarm clock that the user stops by completing a wake-up challenge (for example washing their hand or solving math problems). Users who choose "Prevent power-off" ask SoAlarm to stop them from switching the phone off half-asleep to silence the alarm. Only while an alarm is ringing, and only if the user turned the feature on, SoAlarm's accessibility service notices when the system power menu opens and closes it with the Back action, returning to the alarm screen. It does nothing at any other time. It cannot retrieve window content, does not read or store anything on the screen, and nothing is collected or shared. The feature is off by default, free, and preceded by an in-app disclosure that the user must accept. It can be turned off at any time in SoAlarm's Settings or in Android's accessibility settings, and the alarm screen always offers an Emergency call button. Android has no other API that lets an alarm app keep the user from switching the phone off during an alarm they set themselves.

**Is the app an accessibility tool (isAccessibilityTool)?** No.

**Personal and sensitive data collected through the API:** None.

## Demo video (about 1 minute, upload to YouTube as Unlisted, paste the link)

Record the screen on the phone (Samsung: Quick panel → Screen recorder, with sound).
1. Open SoAlarm → Settings. Show "Prevent power-off" is **Off**.
2. Tap it. Show the consent dialog; read it for 3 seconds; tap **Agree**.
3. Follow the steps to Android Settings → Accessibility → SoAlarm → turn it on. Go back to SoAlarm: it shows On.
4. Set an alarm for 1 minute from now (or use "Test it now"). Wait for it to ring.
5. While it rings, hold the power button: the power menu opens and closes at once, back to the alarm.
6. Show the **Emergency call** button on the ringing screen; tap it to show the emergency dialer opens, then go back (don't call).
7. Finish the challenge: the alarm stops. Hold the power button again: the power menu now works normally.
8. Settings → Prevent power-off → turn it off, to show it's easy to turn off.

## Data safety form
No change: the service collects nothing. Answer stays "no data collected" for this feature.

## Prevent app uninstall (later, not in the first Play release)
Build with `-PstoreProtections=both` only after the app is approved and live. Play's Malware policy says "Don't use device admin features to block uninstallation", so a rejection is possible; if so, go back to `power`.
