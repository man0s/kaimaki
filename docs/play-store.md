# Publishing Kaimaki to Google Play

Everything here is ready. These are the steps only you can do, because they need your
Google account and a one-time **$25** Play Developer registration.

## 1. The app bundle to upload
`app-release.aab` (built and signed by the release workflow). Rebuild any time with:

```sh
cd android && ./gradlew :app:bundleRelease
# -> app/build/outputs/bundle/release/app-release.aab
```

Let Google manage signing (recommended). Our key becomes the **upload key**; Google
re-signs with its own app-signing key. After the first upload, copy Google's
**app-signing SHA-256** from *Play Console › Setup › App signing* and add it to
`man0s.github.io/public/.well-known/assetlinks.json` so verified links keep working
for Play installs too (the file already lists the sideload key).

## 2. Store listing (copy you can paste)
- **App name:** Kaimaki
- **Short description (max 80):** Better espresso, less depresso. Dial in by taste, plus freddo and Greek coffee.
- **Full description:** Adapt the README intro — taste-based advice (one change at a time),
  the sour-and-bitter case, grinder learning, freddo and Greek coffee, 20 languages, works offline, no account.
- **App icon:** 512×512 (from `android/app/src/main/res` adaptive icon, exported at 512).
- **Feature graphic:** 1024×500 (not yet made — tell me and I'll generate one).
- **Phone screenshots:** at least 2. Use the light-theme shots in `docs/screens/android-*.webp` (export as PNG/JPG).
- **Category:** Food & Drink. **Contact email:** e.katefidis@outlook.com
- **Privacy policy URL:** https://man0s.github.io/kaimaki/privacy.html

## 3. Data safety form
- Does the app collect or share user data? **No.**
- Is all data encrypted in transit? N/A (nothing is sent).
- Can users request deletion? N/A (nothing is stored off-device).

## 4. Content rating
Fill the questionnaire honestly: no violence, no ads, no data sharing → rated for everyone.

## 5. Target audience & ads
- Ads: **No.**
- Target age: your choice; the app suits all ages.
