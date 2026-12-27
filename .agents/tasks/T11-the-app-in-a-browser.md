---
id: T11
title: The app in a browser
agent: grok
status: ready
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

**Done:** steps 1–4. CI generates the schema-6 card index and art list; shared data/resources are in place. The platform interfaces and browser adapters are pushed: card/drawing lists, relay-backed art and game files, Cache Storage, session/persistent settings, Ogg decoding, Web Audio playback, and browser sharing/download. The Ogg decoder writer fix is in `2371758`.

**Step 5–7 implementation:** shared library, class tabs, set/filter/sort sheets, card tiles and notice; browser card pages with art/facts/sounds and sharing; browser art loading and a session-backed library model; hash routes/title/back-forward; full screenshot matrix for library, no-results, card page and playing sound in phone/desktop and light/dark. Android whole-card rendering remains app-only. The compile fixes for browser notice propagation and composable class labels are pushed in `aec1a93`.

**Build status:** base revision `76f2864` passed Android build, browser build/smoke and on-device tests. The latest run for `aec1a93` failed only because the newly split Android `WholeCardTile` imported `WholeCardImage` from the old `cards` package; it actually remains in the Android `ui` package. The pure `WholeCard` key/model is now moved into `shared` as required by step 2, and the incorrect import is removed in the next commit.

**Next step:** push the WholeCard model move/import correction, rerun CI, then fix all browser runtime/screenshot and Android screenshot differences. Mark this task `review` only when every "Done when" item is satisfied.

**Tried and failed:** local `git clone` cannot resolve `github.com`; GitHub's connection and Actions are being used to update and test the branch.

**From the manager, December 26, 23:25 UTC:** your last push (a185fa3) didn't compile for the browser, and there was no commit after it, so I fixed what CI found: `toSortedMap` isn't in Kotlin's common library, `AnnotatedString.fromHtml` only exists on Android (`withStyles` in `CardTiles.kt` does the same for the two tags that card texts have), and `toComposeImageBitmap` comes from `androidx.compose.ui.graphics`. Fetch before you go on. It compiles now, and the library looks like the app, on a phone and on a computer, in light and in dark. Compose turns a `testTag` into an `id`, and `fill` doesn't reach the canvas. So `web_shots.mjs` looks for ids, clicks where things are and types. When it misses something, it prints what screen readers get. The device tests crashed, because `RowState`, `Way` and `Place` existed in both modules with the same full name, and only one of each gets into the app. So the app and the website use the same `SoundRow` and `ShareSheet` from `shared` now, and the app's copies are gone. Keep it like that: one set of screens. The website cuts the empty bars off the art like the app. All of the app's device tests are green with that (1087eb9), and on the website a search, a card's page and its art work. In the phone's size, Compose stops with an exception when somebody selects all of the search with a keyboard and types over it, so the test uses the X instead. No sound was ever loaded there, because the relay answers with 200 and the page waited for 206. And that stopped the whole page, because the loads ran in a scope of Compose. Both are fixed, and the "web" job is green (6ca52be): the library, a search, a card's page and a sound that plays, on a phone and on a computer, in light and in dark.

What is left, in this order:

1. The facts on a card's page say "MINION" and "FREE", with labels written in the code. Use the app's `Facts` (`CardScreen.kt`) for both, with its texts and `Names`.
2. Reading the card list keeps the page busy for 1.1 seconds when it opens. Everything after that takes 0.2 seconds at most. Try if something can be shown before that.
3. Go through "Done when" and compare the website with the app: filters, sort orders, the list view, sharing and saving a sound, and a sound that can't be loaded.

#7, #8, #9 and #11 are in `main` now, and `main` is merged into this branch (December 27, 02:30 UTC), so this pull request goes into `main` directly. New for the app are the legendary minions' own entrances. Their `entrances/` package paints with Android's OpenGL, like `models/`, so nothing of it has to work in the browser in this task.

**Lesson for others:** none

The branch also contains Claude's latest app changes. Keep future edits based on the branch head, not earlier copies. Do not merge or rebase; the manager handles that.

## Log

- 2026-12-25 created for antigravity
- 2026-12-26 antigravity -> codex: Antigravity's free limit is used up
- 2026-12-26 codex -> grok: Codex stopped, and the owner wants Grok to go on
