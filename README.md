<div align="center">

<img src="docs/brand/banner.svg" width="400" alt="Kaimaki">

### Better espresso, less depresso.

Life is bitter enough. Your coffee doesn't have to be.

[![Site](https://github.com/man0s/kaimaki/actions/workflows/site.yaml/badge.svg)](https://github.com/man0s/kaimaki/actions/workflows/site.yaml) [![MIT license](https://img.shields.io/badge/license-MIT-0b6e78)](LICENSE)

### [☕ Open Kaimaki](https://man0s.github.io/kaimaki/)

<br>

<img src="docs/screens/pour-light.png" width="24%" alt="An espresso running from a bottomless portafilter into a double-walled glass">
<img src="docs/screens/advice-light.png" width="24%" alt="Advice after a sour shot: let it run longer">
<img src="docs/screens/cappuccino-light.png" width="24%" alt="A freddo cappuccino with ice">
<img src="docs/screens/rising-light.png" width="24%" alt="Greek coffee rising in a copper briki">

<img src="docs/screens/espresso-light.png" width="24%" alt="A double espresso and its recipe">
<img src="docs/screens/freddo-light.png" width="24%" alt="A freddo espresso with its ratio">
<img src="docs/screens/greek-light.png" width="24%" alt="Greek coffee on the stove">
<img src="docs/screens/guide-light.png" width="24%" alt="A cup of coffee you can stir">

</div>

## Hello 👋

18 grams in, 36 out, 28 seconds. Everything looks right, and the espresso is still sour, or bitter, or somehow both.

Numbers cannot tell you why. Your tongue can. Kaimaki asks how the shot tastes and gives you **one thing to change**, never three, so you always know what helped.

The name is the foam on a Greek coffee. A good one means it was made with care.

## What you get

| Feature | What it does for you |
|---|---|
| 👅 **Advice by taste** | Mark the shot on a map from sour to bitter and thin to strong. You get one change, the new number and the reason. |
| 🌀 **Sour and bitter at once** | The case that confuses most people. It usually means uneven flow, so Kaimaki leaves the recipe alone and works on the puck. |
| ⚙️ **Learns your grinder** | After a few shots it knows how many seconds one step is worth on *your* grinder. Quarter steps and several grinders are fine. |
| 🎯 **Dialled in** | Save the shot you settled on and go back to it with one tap. When the beans age and run faster, Kaimaki suggests the next setting. |
| 🔁 **Did it help?** | After a change it asks whether the shot got better. If not, it goes back and tries something else. |
| 📈 **Your progress** | See your shots settle between sour and bitter, bean by bean. |
| 👜 **Coffee left** | Enter the grams in the bag once and see how many shots are left. |
| 📤 **Share a recipe** | A link or QR code that holds the whole recipe, with no server behind it. |
| 🥃 **Three-cup test** | One shot in three cups, with a chime for each swap. Taste for yourself what comes first and what comes last. |
| 🍋 **Sour or bitter?** | A ten-minute exercise with lemon, cocoa and tea, then a blind tasting. |
| 🧊 **Freddo and frappé** | Step by step, with timers for the frother. Taste it, now or later, and get advice for the next freddo without touching your espresso recipe. |
| 🔥 **Greek coffee** | On the stove or in hot sand, for one to four cups, from sketos to glykos. It remembers when the foam rises on *your* stove and warns you before it does. |
| 📖 **A guide to play with** | Stir a cup, clump a puck, turn a bean, stop a shot too late. |
| 🌍 **Twenty languages** | English, Greek, German, Spanish, French, Italian, Dutch, Portuguese, Swedish, Polish, Romanian, Turkish, Ukrainian, Russian, Arabic, Indonesian, Vietnamese, Chinese, Japanese and Korean. Light and dark. Works offline. |

## Install

**On the web** there is nothing to download. Open **[man0s.github.io/kaimaki](https://man0s.github.io/kaimaki/)** and:

- **Android, Windows, Mac, Linux (Chrome or Edge):** *Setup › Install Kaimaki*
- **iPhone and iPad (Safari):** *Share › Add to Home Screen*

Your journal is stored in the browser. *Setup › Save a backup* writes it to a file, together with your grinders and settings.

**The Android app** is native, about 3 MB, and needs Android 8 or newer. It asks for no permission to read anything on your phone and keeps the journal on it. The backup file is the same as on the web, so your shots can move between the two. Until the first release you can build it yourself, see [below](#the-android-app).

## How the advice works

1. **Uneven first.** Sour and bitter together, or spraying, means water found shortcuts. Fix the puck before the recipe.
2. **Then time.** Far outside the usual window for the roast, the grind is the lever.
3. **Then the ratio.** If the time is fine, the grind stays. Sour shots run longer, bitter ones stop earlier.
4. **Then heat,** if your machine lets you set it.

The rules are in [`src/core/diagnose.ts`](src/core/diagnose.ts). They are rules of thumb, not laws: if it tastes good, it is right.

## For developers

```sh
npm install
npm run dev      # http://localhost:5173/kaimaki/
npm run check    # types
npm test         # logic
npm run build
```

| Folder | What is in it |
|---|---|
| `src/core` | The coffee logic. Plain TypeScript without a browser, checked against `vectors/` so that another app can be held to the same answers. |
| `src/gl` | The scenes. Each is one WebGL2 fragment shader, ray-marched, with no 3D library and no image files. |
| `src/i18n` | The words. A language is one file, and the type checker lists anything missing. |
| `src/ui` | Svelte 5 components. |

### The Android app

<img src="docs/screens/android-pour.webp" width="24%" alt="An espresso running in the Android app"> <img src="docs/screens/android-taste.webp" width="24%" alt="The taste map in the Android app"> <img src="docs/screens/android-freddo.webp" width="24%" alt="A freddo espresso in the Android app"> <img src="docs/screens/android-beans.webp" width="24%" alt="Beans and progress in the Android app">

```sh
cd android
./gradlew :app:installDebug             # on a phone or an emulator
./gradlew spotlessApply                 # format
./gradlew :domain:test :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest   # clicks through the app
```

| Module | What is in it |
|---|---|
| `:domain` | The coffee logic in plain Kotlin. It has to give the same answers as the web app for everything in `vectors/`. |
| `:scenes` | A small OpenGL ES 3 engine that draws the shaders from `src/gl`. They are not copied into the module, so both apps always look the same. |
| `:app` | Jetpack Compose. One view model per screen, one immutable state, one repository that owns the journal. |
| `:baselineprofile` | Records what runs at startup, so Android can compile it ahead of time. |

The words come from `src/i18n` too: run `node tools/android-strings.mjs` after changing them.

**Adding a language:** copy `src/i18n/en.ts`, translate it, and add it to `src/lib/i18n.svelte.ts`.

Commit messages follow [Conventional Commits](https://www.conventionalcommits.org): `fix:` raises the patch version, `feat:` the minor one and `feat!:` the major one. Every push to `main` with one of them is tested, built and released by itself, so run `git pull` afterwards to get the new version number. Turn on the check once per clone with `git config core.hooksPath .githooks`.

Issues and pull requests are welcome, most of all from people who disagree with the advice and can say what the shot tasted like.

## License

[MIT](LICENSE)

The machine sound is a [Breville pulling a double espresso](https://commons.wikimedia.org/wiki/File:Espresso_machine.ogg), recorded by hugh for pdsounds.org and in the public domain. The frother is [Milk frother](https://freesound.org/people/MaslovyTygr/sounds/736116/) by MaslovyTygr ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)), cut into a loop and mixed with [ice in a glass](https://freesound.org/people/swordofkings128/sounds/420866/) by swordofkings128 (CC0).

Made with ♥ and too much Freddo Espresso.
