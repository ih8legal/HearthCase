---
id: T12
title: "Website: settings, card facts, and golden and signature art"
agent: grok
status: working
---

# T12: Website: settings, card facts, and golden and signature art

## What and why

The owner wants the website to do everything that the app does. T11 brought what the app shows with "Art only". This task brings the choice between "Art only" and "All the details", and of the details what needs no 3D graphics: the facts, moving golden and signature art, the picture in full screen, and the settings.

The website may not offer anything yet that comes with a later task: whole cards (T18), diamond cards (T19), and what happens when a card is opened (T20).

## Before you start

`.agents/WEBSITE.md` on the branch `task/T11-the-app-in-a-browser` says how this goes on without anybody merging in between, and it goes first. Check that T11 has `status: review`, then merge its branch into this one once: `git merge origin/task/T11-the-app-in-a-browser`. That also brings `main` as far as it is needed. `.agents/setup.sh` gets a fresh machine ready, and `source .agents/env.sh` comes after it. Read the lessons in `.agents/PLAN.md`, the "Traps" and "Good to know" in T11's brief, and `docs/superpowers/specs/2026-12-25-details-and-golden-art-design.md`.

## Steps

1. **The name.** The app is called HearthCase now. `Main.kt` in `web`, `BrowserSharing` and the names of the built files may still say Hearthsounds. The name should come from the one text `app_name`. The package `io.github.ih8legal.hearthsounds` stays.
2. **First choice and settings.** Move `ui/WelcomeScreen.kt` and `ui/SettingsScreen.kt` to `shared`. The website asks at the first visit, keeps the answer in `localStorage`, and has the settings at `#settings`. Somebody who opens a link to a card first gets that card, not the question. Leave out switches that do nothing yet. The version and the date of the card list are at the bottom, like in the app.
3. **One card page.** `ui/CardScreen.kt` in `app` and `ui/CardPage.kt` in `shared` are two pages for the same thing. Make one in `shared`, with the app's row of views, swiping between them, mana, attack and health, the text of the card and all facts. What the browser can't draw yet comes in through an interface, and its view isn't offered.
4. **Golden and signature art.** `art/Look.kt` and `art/LookShader.kt` are in `shared` already. `art/LookPainter.kt` runs the program with Android's `RuntimeShader`. In the browser Skia has `RuntimeEffect.makeForShader` for nearly the same language. `art/ArtStore.kt`, `data/DrawingLists.kt` and `ui/MovingArt.kt` load what it needs. The list for each set is in `lists/art/`, and the textures come through the relay.
5. **The picture in full screen**, `ui/ArtScreen.kt`, with its own address, so that the back button closes it.
6. **Screenshots** in `web_shots.mjs`, with the names that the app uses: `24-first-start`, `25-settings`, `27-details-list`, `31-normal-art`, `32-signature-art`, `9-art`, `33-hero-card`, `38-hero-skin`.

## Traps

- Android gives a `RuntimeShader` textures with premultiplied alpha, and so does Skia. `LoadedLook` has raw pixels, so compare one golden picture with the app closely, at the edges too.
- Unpacking a texture (DXT, Lz4) takes a while, and a page has one thread. Do it in small parts with a pause in between, or in a Web Worker, so that scrolling doesn't stop.
- Moving art stops while it can't be seen, and when the browser asks for less motion (`prefers-reduced-motion`). The app does the first of these too.

## Rules for this task

- One set of screens. Move code from `app` to `shared/src/commonMain` with `git mv` and keep its package. Never write a second copy for the website. Only what talks to the phone or to the browser exists twice, behind an interface or `expect`/`actual`.
- The Android app has to look and work as before. Move first, in a commit that changes nothing else but what the move needs, and change things after that. Don't tidy up on the way.
- Move unit tests along with their code to `shared/src/commonTest` if they don't need Android.
- Only merge the branch from above, and later fixes to it. Never rebase or force-push, and don't merge this branch into anything.
- Don't change `.github/workflows` or `.agents/PLAN.md`. The job "web" stops after 30 minutes, so keep `tools/ci/web.sh` well below that.
- Nothing of Blizzard's goes into the repo: no art, sounds, fonts or logos, also not in tests. Don't take anything from Firestone or the Hearthstone Wiki, and don't decompile the game's code.
- Don't publish the website anywhere, and don't set up anything at Cloudflare.
- Commit and push after each step that works. CI needs up to 45 minutes when something in `tools/*.py` changed, and about 20 when not.

## Done when

- [ ] The Android app does everything that it did before: "build" and "on-device" are green, and their screenshots look the same
- [ ] The website asks once, remembers the answer, and has the app's settings page
- [ ] A card's page has the same views, numbers, text and facts as in the app, apart from whole and diamond cards
- [ ] Golden and signature art moves like in the app, also in full screen
- [ ] There is only one card page, one settings page and one full screen page in the code
- [ ] The job "web" is green and prints the screenshots from step 6, on a phone and on a computer. They look like the app's from "on-device"

## Handoff

**Done:** T11 is merged. The page title and a saved sound's fallback name come from `app_name`, and the built script is `hearthcase.js`. `WelcomeScreen` and `SettingsScreen` are in `shared`. The website asks once, keeps the answer in `localStorage` under `details`, and opens settings at `#settings`. A `#card/` link skips the question. The opening switches are hidden until a later task can do them. The details example on the website is the art tile, because whole cards are T18. The web test answers "Art only" before it looks at the library. There is one card page, `CardPage` in `shared`. The app's `CardScreen` only adds the landing and the pictures it can draw. The website drops every view with `isWhole`, so whole, hero and diamond cards stay off. Numbers, card text and facts show when the visitor chose all the details. Golden and signature art move on the website: `BrowserArtStore` reads `lists/art/` and the textures through the relay, and `BrowserLookPainter` runs the app's `LookShader` with Skia's `RuntimeEffect`. `canDrawLooks` is true there, so those views are offered. Textures are fetched one after another. DXT rows yield every eight rows, and each download yields before it is unpacked, so the one thread can still draw. Motion stops while the picture is off the screen and when `prefers-reduced-motion` is set. The full-screen picture is `FullScreenArt` in `shared` (the app's `ArtScreen` draws into it). On the website its address is `#art/ID/VIEW`, and the back button returns to `#card/ID`. `web_shots.mjs` prints `24-first-start`, `25-settings`, `27-details-list`, `31-normal-art`, `32-signature-art`, `9-art`, `33-hero-card` and `38-hero-skin` for the phone and the computer, in the light theme, with the viewport name in front. The moving picture keeps its own semantics merge, so the website gives it the id `moving art` even though it sits inside the clickable picture.
**Next step:** look at the CI run for this commit. If build, web and on-device are green, set `status: review`. If web fails on a shot, fix that and push once more.
**Tried and failed:** `import kotlin.js.JsFun` does not resolve. The other wasm files use `@JsFun` with only the file opt-in, and that compiles. The texture unit test did not run: offline Gradle has no `aapt2:9.5.3-16666295`. `:web:compileKotlinWasmJs` and `:app:compileDebugKotlin` succeeded. The web job for `a83a3dc` (run 52180678878) failed only on "Signature art did not start moving" for both light themes. The screenshot `32-signature-art` already showed Dark Deacon's signature picture and the selected chip, with no spinner. Textures had come back HTTP 200 about 45s earlier. `document.getElementById("moving art")` never saw the picture, because a `testTag` on the `Image` is merged into the clickable parent and the website only turns a tag into an id when the node stays in the merged tree.
**Lesson for others:** On the website a `testTag` inside a clickable is merged away, so it never becomes an element id. Give that node `semantics(mergeDescendants = true)` if a screenshot has to find it. `@JsFun` is not a class you can import. A wasm file opts in with `@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)` and writes `@JsFun` with no import.

## Log

- 2026-12-27 created for grok
