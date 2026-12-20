# Google Play release

Nothing is published without your explicit approval for that release.

## Decide or create first

| Item | Owner | Notes |
|---|---|---|
| Final app name | Marit, chosen 2026-12-20 | Open: check for conflicts in Play and trademark registers |
| Application ID | Chosen, you can still change it | `app.marit.worldtime`, set in `app/build.gradle.kts`. No public Play listing used it on 2026-12-20. The project does not own the domain `marit.app`, so change the ID before the first upload if you want one that matches a domain you own. It is permanent after that |
| Play developer account and verification | You | A personal account needs 12 testers for 14 days |
| Signing key | You | Use Play App Signing. Keep the upload key and passwords outside the repository, with a backup |
| Privacy policy page | https://0vrc.github.io/marit-privacy/, public since 2026-12-20. Source: [privacy-policy.md](privacy-policy.md) | On launch day, replace the preview line with the date. Nobody with legal knowledge has checked it. Google also wants the policy linked or shown inside the app, which is not built yet |
| Support email | vanraveb@gmail.com | Shown on the listing |

## Build

1. Set `versionCode` and `versionName`. Raise `versionCode` for every upload.
2. Read signing details from a local file that Git ignores.
3. Build with `.\gradlew.bat bundleRelease`.
4. Check native library alignment and the download size per device type.
5. Install from the bundle on a real phone and run the manual scenarios.

## Play Console

- Target API: 37 planned. 36 is the fallback and is accepted today.
- Precise location declaration, as live tracking.
- Foreground service declaration and video, only if tracking ships.
- Data safety form, content rating, target audience, and an ads declaration of "no ads".
- Listing: name, short and full descriptions, icon, feature graphic, and phone and tablet screenshots from the real app.
- The description states that the app is not for navigation and that speed and course are estimates.

## Rollout

1. Internal testing, with you and a few devices.
2. Closed testing, for at least 14 days with at least 12 opted-in testers if the rule applies.
3. Apply for production access.
4. Staged rollout, starting small. Watch crashes and reviews in Play Console before widening it.

A published version cannot be withdrawn from phones that installed it. The fix for a bad release is a halt and a new version.
