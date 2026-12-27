---
id: T11
title: The app in a browser
agent: grok
status: in-progress
---

# T11: The app in a browser

## What and why

The owner wrote: "I'd like for our app to work like the old hearthsfx site did on the web, keep our UI design but optimize for a web browser whether on screen or on mobile. And have our work in this app now and in the future be kept in sync automatically."

So there is one set of screens for both. What the app and the website share moves into the module `shared`, and only what talks to the phone or to the browser exists twice. CI builds both on every push, so nobody can change one and forget the other. New cards come from the same lists as before.

This task brings what the app has with "Art only" to the browser: the library, the card pages with their art, and the sounds. Not in this task: whole, golden, signature and diamond cards and the card slam (T12), a layout made for large screens (T13), and publishing the website (T14).

## What is there already

Everything below works and was tried in CI. An empty page with the app's colors opens in a browser.

| Where | What |
|---|---|
| `shared/` | The code for both. `commonMain` is for both, `androidMain` and `wasmJsMain` for what differs. `ui/Theme.kt` was moved there as an example. |
| `web/` | The website's `Main.kt` and `index.html` |
| `relay/relay.js` | Hands game files and art through to the website. Its top says which addresses it knows. `node --test relay/relay.test.mjs` tests it. |
| `relay/serve.mjs` | The website with its relay on your machine: `node relay/serve.mjs web/build/dist/wasmJs/productionExecutable` |
| `tools/ci/web.sh` | What the "web" job in CI runs: it builds the website, opens it in a browser, and prints screenshots into the log |
| `.agents/setup.sh` | Installs Java 21 and the Android SDK on a fresh machine. After it, `source .agents/env.sh`. |

`./gradlew :web:wasmJsBrowserDistribution :app:assembleDebug` builds both, in about five minutes the first time.

## Steps

Commit and push after each one. The Android app has to build after every step.

1. **Card list.** Done by CI. The job "build" makes the newest list, and `web.sh` puts it next to the page as `lists/index.json` and `lists/art/`. The page only has to load it from there. You don't need a list on your machine, and none belongs in the repo. Looking for a newer one at `PUBLISHED`, like `CardRepository` does, is a part of step 4.
2. **Move what needs no Android** to `shared/src/commonMain`, in the same packages. These have no Android or Java imports: `art/ArtList`, `ArtTrim`, `Look`, `LookShader`, `cards/CardFace`, `Lettering`, `WholeCard`, `data/CardIndex`, `Loads`, `Names`, `landing/Landing`, `models/ModelClock`, `ModelList`, `ModelProgram`, `share/FileNames`, `ui/ArtView`. These need a few lines of Java replaced: `art/TextureFormat`, `audio/GameSound`, `Pcm`, `cards/FrameList`, `data/GameFiles`, `Library`, `Lz4`.
3. **Texts and icons** become Compose resources in `shared/src/commonMain/composeResources`, so there is one `strings.xml`. The app's name is a placeholder and should stay in one place, although Android's manifest needs it too.
4. **Put the phone behind small interfaces**, and give each a half for Android and one for the browser:

   | What | Android, as it is now | Browser |
   |---|---|---|
   | Fetching (`GameServers`, `CardRepository`, `DrawingLists`, art) | OkHttp | `fetch`. Game files and art go through the relay, lists don't have to. |
   | Keeping files (`PartStore`, `SoundStore`, the saved list) | Files in the app's folder | The Cache API, so they are still there next time |
   | Settings (`LibraryViewModel`) | SharedPreferences | `localStorage` |
   | Decoding sounds (`PcmDecoder`) | MediaCodec | `decodeAudioData`. It needs a whole Ogg file, so put the packets from `GameSound` into Ogg pages. |
   | Playing (`SoundPlayer`) | MediaPlayer | Web Audio |
   | Sharing (`Sharing`) | Android's share sheet, and saving to the phone | `navigator.share` with a file where it exists, and a download everywhere |

5. **Move the screens** that "Art only" needs, and open them in `Main.kt`. They reach the app through `LocalContext` today. Use a composition local for that instead. What draws whole cards and moving art (`MovingArt`, `WholeCardImage`, `DiamondCard`, `Arrival` and everything below them) stays in `app` for now, and the shared screens get it through an interface that the website doesn't have yet. Until T12, the website doesn't ask "Art only" or "All the details" and doesn't show settings that do nothing.
6. **Behave like a website.** Each card has an address that can be sent to someone, such as `#card/EX1_298`. The browser's back button works. Everything can be reached and played with the keyboard. The page's title says which card is open.
7. **Screenshots.** Let `tools/ci/web_shots.mjs` show the library, a card's page, a search without results and a card's page while a sound plays, each on a phone and on a computer, once in light and once in dark.

## Traps

- Blizzard's servers and HearthstoneJSON's art server don't let web pages read their files (no `Access-Control-Allow-Origin`, and OPTIONS answers 403). That was checked on December 26, 2026. This is what the relay is for. `raw.githubusercontent.com` allows it.
- Compose Multiplatform 1.13.0 has the same Compose, Material 3, Navigation and Lifecycle as the app. Don't change versions without need.
- Compose resources only know `%1$s` and `%1$d` in texts. Ours also have `%1$,d`, and apostrophes written as `\'`. Compare every text on the website with the app.
- Browsers only play sound after a tap, and `decodeAudioData` can read Ogg Vorbis in Safari only since version 18.4. Show the app's usual error with "Try again" if it can't.
- A page has one thread. Sorting and searching 7,000 cards must not make it stutter, so measure it.
- `decodeFromStream`, `String.format`, `java.*` and `Dispatchers.IO` don't exist in `commonMain`. The published list is packed with gzip, and `DecompressionStream` can unpack it.
- What is `internal` in `shared` can't be seen from `app` or from its tests.

## Rules for this task

- Claude works on the app at the same time, mostly in `ui/Arrival.kt`, `ui/CardScreen.kt`, `landing/`, `audio/` and new files. Move files with `git mv`, in commits that change nothing else but what the move needs. Then git can put both together. Don't tidy up on the way.
- Don't merge or rebase. The manager does that.
- Don't change `.github/workflows`. If the job needs something else, change `tools/ci/web.sh` or write it under "Handoff".
- Nothing of Blizzard's goes into the repo: no art, sounds or logos, also not in tests.
- Don't publish the website anywhere.

## Done when

- [ ] The Android app does everything it did before: the jobs "build" and "on-device" are green, and their screenshots look the same
- [ ] The website has the library (sets, classes, search, filters, sort orders, grid and list), the card pages with art and facts, and the sounds, which play, pause and can be shared or saved
- [ ] It looks like the app in the same size, in light and in dark
- [ ] The notice about Blizzard is there. It says that the files come through our relay, which keeps none of them.
- [ ] The job "web" is green and prints the screenshots from step 7
- [ ] The texts, colors and sort orders exist only once

## Handoff

Written by the manager on December 27, 2026, for whoever goes on with this.

**Done:** steps 1 to 7 are there and work: one set of screens in `shared`, the browser's halves of the interfaces in `shared/src/wasmJsMain`, addresses, titles and the back button, and the screenshots. Before the last merge, all jobs in CI were green (run 52042602251). `main` is in this branch up to #12, so this pull request goes into `main` directly.

The fact rows now come from `Facts` in `shared` (`ui/Facts.kt`). The app still passes its `details` flag. The website is art only, so it passes `details = false`: "Minion" and "Free" instead of `MINION` and `FREE`, with the app's labels. Flavor sits under the name, as in the app. Mana, attack and the rules text are not on the website's card page; those belong to "All the details" (T12).

The website draws its loading screen, then reads the card list. The list comes back as one string (`browserFetchText`), not one byte at a time, and the same for the copy kept in the Cache API. On the last green web log (run 52042602251) the open was two long tasks, about 740 ms then 580 ms. The first was that copy plus reading the JSON. The second is sorting every card once, which also builds the search names. Later searches stay under 0.2 s because those names are kept.

Compared with the app, filters, sort orders and the list view are the same screens in `shared`. A sound that cannot be loaded still says "Couldn't load. Tap to try again." and the row plays it again. Sharing a sound uses the browser's share sheet when it can take a file, and downloads otherwise. Saving downloads the wav. The website used to say "Save to phone" and, if the list failed, "Install the app again." It now says "Save sound file" and `load_failed_web`. Keyboard: the library controls, cards, sounds and the back button are buttons, so Tab reaches them. The web job already checks that Tab lands on one.

**Next step:** read jobs "build", "web" and "on-device" on the commit that waits before searching. If they are green and the web screenshots still match the app, check "Done when" and set `status: review`.

The earlier push is on [pull request #10](https://github.com/ih8legal/HearthCase/pull/10). The repository is now `ih8legal/HearthCase`. Run 52171462624: "build" succeeded, "web" failed, "on-device" was still running. The web failure was one viewport: the computer in light mode typed "War Golem" and the field showed "War Goeml", so the card was not found. The page has one thread, and filtering every card on each letter blocked it. The website now waits 300 ms after the last letter before it filters. The 404 for `index-7.json.gz` is the published list being schema 8 while this page still has schema 7. Refresh ignores that, and the page keeps the list it was built with.

1. Done. `Facts` is in `shared` and both card pages use it.
2. Done, as far as this machine can check. The loading screen is drawn before the list is read, and the list is no longer copied byte by byte. CI's "web" log still has to show whether the long task at open got shorter.
3. Done in code. The differences found were the save label and the failure text. CI has not run on these commits.

**Good to know:**

- What the app and the website both show exists once, in `shared`. When `RowState`, `Way` and `Place` existed in both modules with the same full name, only one of each got into the app, and it crashed.
- Android has things that the browser doesn't: `toSortedMap` isn't in Kotlin's common library, and `AnnotatedString.fromHtml` only exists on Android (`withStyles` in `CardTiles.kt` does the same for the two tags that card texts have).
- Compose turns a `testTag` into an `id`, and `fill` doesn't reach the canvas. So `web_shots.mjs` looks for ids, clicks where things are, and types. When it misses something, it prints what screen readers get.
- In the phone's size, Compose stops with an exception when somebody selects all of the search with a keyboard and types over it. The test uses the X instead.
- The relay answers with 200 where Blizzard's server says 206.
- Loads must not run in a scope of Compose, or one that fails stops the whole page.
- New in the app are the legendary minions' own entrances (`entrances/`, `ui/OwnEntrance.kt`, `ui/Burning.kt`). They paint with Android's OpenGL, like `models/`, so nothing of them has to work in the browser in this task.
- CI prints the screenshots into the log of the job "web", as base64 JPEGs between SHOT-BEGIN and SHOT-END lines.

**Lesson for others:** none

## Log

- 2026-12-25 created for antigravity
- 2026-12-26 antigravity -> codex: Antigravity's free limit is used up
- 2026-12-26 codex -> grok: Codex stopped, and the owner wants Grok to go on
