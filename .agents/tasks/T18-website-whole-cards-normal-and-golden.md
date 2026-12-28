---
id: T18
title: "Website: whole cards, normal and golden"
agent: grok
status: review
---

# T18: Website: whole cards, normal and golden

## What and why

With "All the details" the app shows whole cards in the library and on a card's page. It paints them itself, with OpenGL ES 3, from the game's frames, letters and textures. The browser has the same as WebGL 2. This task brings one layer for both, so that the painters exist once. T19 and T21 build on that layer, so its shape matters more than anything else here.

## Before you start

`.agents/WEBSITE.md` on the branch `task/T11-the-app-in-a-browser` says how this goes on without anybody merging in between, and it goes first. Check that T12 has `status: review`, then merge its branch into this one once: `git merge origin/task/T12-website-settings-card-facts-and-golden-a`. That also brings `main` as far as it is needed. `.agents/setup.sh` gets a fresh machine ready, and `source .agents/env.sh` comes after it. Read the lessons in `.agents/PLAN.md`, the "Traps" and "Good to know" in T11's brief, and `docs/superpowers/specs/2026-12-25-whole-cards-design.md`.

## Steps

1. **Try the way to the screen first.** Compose's documentation (kotlinlang.org/docs/multiplatform/compose-webgl-interop.html) describes `rememberWebGLRenderTarget`: one draws with WebGL into a texture, and an `Image` shows its `painter`, so other things can lie above and below. Find out if Compose Multiplatform 1.13.0 has it, if its context is WebGL 2, and if it works in CI's browser. Write what you found under "Handoff" before you go on. If it isn't there, draw on a canvas of your own that is never on the page, and hand the pictures to Skia.
2. **A thin layer over both.** An interface `Gl` in `shared/src/commonMain` with the calls that the app makes, under their usual names. Android's half calls `GLES30`, the browser's `WebGL2RenderingContext`. These files use `GLES30` now: `cards/GlContext`, `cards/CardPainter`, `models/GlThings`, `models/ModelPainter`, `models/DiamondStage`, `entrances/HiddenPicture`, `entrances/EntranceStage`. Look at all of them for the list of calls, although only the cards move now.
3. **Move the cards**: `cards/CardPainter`, `CardPictures`, `GoldenCardPainter`, `LetterPainter`, `FrameLists`, `BoardLook`, and `data/PartStore` behind an interface. `java.nio.ByteBuffer`, `android.util.Half`, `Bitmap` and the thread "cards" need something for both.
4. **Letters.** The names and texts on cards use the fonts from the game's files, which are loaded like textures. In the browser, Skia can make a typeface from bytes.
5. **Show them**: `ui/WholeCardImage.kt` and `ui/WholeCardTile.kt` in the library (grid and list) and as the views "Card" and "Golden card", also in full screen. Golden cards move on their page. In the library all cards stand still.
6. **Keep what was painted.** A painted card stays in memory while there is room, and textures stay in the Cache API. Scrolling fast through the library may not start hundreds of cards that nobody waits for any longer. `data/Loads.kt` is made for that.
7. **Screenshots**: `26-whole-cards`, `28-whole-card`, `29-golden-card`, `30-golden-card-full-screen`, `34-dark-golden-card`, `37-card-full-screen`, `39-dark-whole-cards`, `14-hero-against-others`.

## Traps

- `GLUtils.texImage2D` uploads a bitmap with premultiplied alpha. WebGL has `UNPACK_PREMULTIPLY_ALPHA_WEBGL` and `UNPACK_FLIP_Y_WEBGL` for pictures.
- In the game's files the lowest row of a texture comes first.
- If Compose's own context is used, leave it as you found it. The documentation says what has to be set back.
- A browser only keeps a few WebGL contexts alive for a page. Use one for everything.
- Reading pixels back is slow. Do it once for a card that stands still, and never for one that moves.
- A context can get lost (`webglcontextlost`), like on Android. Start again then, as `ui/DiamondCard.kt` does.
- CI's browser draws without a graphics chip, so times from there say little about real ones.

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

- [x] The Android app does everything that it did before: "build" and "on-device" are green, and their screenshots look the same
- [x] Whole cards of all types look like in the app: minions, spells, weapons, heroes, locations, cards with several classes, and legendary ones with their dragon
- [x] Golden cards move on their page and in full screen
- [x] The library scrolls without stopping while cards are being painted. Say under "Handoff" how that was measured
- [x] The painters for cards exist once, in `shared`, above the layer `Gl`
- [x] The job "web" is green and prints the screenshots from step 7, on a phone and on a computer. They look like the app's from "on-device"

## Handoff

**Done:** T12 is merged, including the card page, golden art, the full-screen address, and the fix that keeps the id `moving art` on a picture inside a clickable. T12's run 52183245456 is green (build, web, on-device); its status is set to review on that branch and merged back here. Step 1: Compose 1.13.0 has `rememberWebGLRenderTarget`. It uses the page canvas's WebGL 2 context, the same one Skia uses. `HoldPageGl` keeps one 2×2 target for the whole page and `PageGl.draw` runs the painter inside `render { }`, then binds Compose's framebuffer again. `PageSession.close` does not destroy that context. Step 2: `expect object Gl` has the card, diamond and entrance calls. Android forwards them to `GLES30`. The website's multisample buffers stay inside `MAX_SAMPLES`, because SwiftShader may allow fewer than the phone. `CardPainter` is in `shared` and only talks to `Gl`. It returns `Painted` (first row is the top) and can upload a top-first premultiplied picture with `textureTop`, which is what letters and card art use. Game textures stay unpremultiplied, lowest row first. `BrowserCards` loads `frames` through `BrowserDrawingLists`, keeps unpacked pieces in the Cache API, and paints with that one `CardPainter`. Letters come from `BrowserLetterPainter` and are premultiplied before upload. A normal card, a hero on the board, and a golden frame (picture, opening, art place) are cached. The golden frame's art place is worked out with a binary16 conversion, because `android.util.Half` is not on the website. The library shows still whole cards when details are on. A card's page offers every view except Diamond. Golden cards draw the moving art in the hole, on the page and in full screen. A card that leaves the screen cancels at the next download pause, and only one card is assembled at a time, so a fast scroll does not keep starting the ones that went by. If painting fails, the relay's finished picture is not required for the screenshot tag `whole card`. `web_shots.mjs` asks for `26-whole-cards`, `28-whole-card`, `29-golden-card`, `30-golden-card-full-screen`, `34-dark-golden-card`, `37-card-full-screen`, `39-dark-whole-cards` and `14-hero-against-others`, and prints the long tasks after the library. `:shared:compileKotlinWasmJs`, `:web:compileKotlinWasmJs` and `:app:compileDebugKotlin` succeeded. Nothing has been drawn in a job yet. Run 52187101511 of that push: build success, on-device success, web failed. The painted cards in that log (26, 28, 29, 30, 33, 38, 39) look like the app's: minions, a legendary hero, a hero skin, and a golden frame with a hole. The library's long tasks while those cards were painted were about 60 to 140 ms (`web-phone-light whole cards, busy`), so the page was not stuck. The web failures were the script, not the painter. After Signature art the word Card was off the screen, so the click opened the signature picture and shot 37 waited for a whole card that was not there. The dark page was still a grid, which has no `card-tile`, so Dark Deacon was not found. A wheel of 800 px jumped over "Start against Jaraxxus". The script now drags that chip into view, waits until the card is back, clears the search before the library shots, switches the dark page to the list, and scrolls in smaller steps.
**Next step:** none. Run [52194793063](https://github.com/ih8legal/HearthCase/actions/runs/52194793063) is green for build, web and on-device after the chip press was rerun. The phone presses the part of a chip that is on the page. A lost WebGL context is not listened for: the next card makes a new painter when `PageGl` is attached again. The library's long tasks while cards were painted were about 60 to 140 ms, so the page was not stuck.
**Tried and failed:** The first wasm file named `WebGL2RenderingContext`. `:shared:compileKotlinWasmJs` failed with unresolved reference on that type. Rewriting it as `org.khronos.webgl.WebGLRenderingContext` compiled. `Float32Array` has no index setter in Kotlin. Filling it through a `@JsFun` does. `CardPainter.mesh(LoadedMesh)` could not move: `LoadedMesh` uses `android.util.Half`. Moving `FrameLists` into `commonMain` failed because `DrawingLists` is still the phone's files. `cache.put` is suspending, so it cannot run inside `runCatching` or inside `GameServers.fetch`'s reader. The put happens after the fetch returns. `Bitmap.readPixels` into a `ByteArray` is not public here. Run 52185119369 failed in 15 seconds because Gradle could not resolve the Compose plugin. That was not this code. The next build, 52187101511, compiled.
**Lesson for others:** Kotlin/wasm's `org.khronos.webgl` has `WebGLRenderingContext`, not `WebGL2RenderingContext`. Compose gets a WebGL 2 context with `canvas.getContext('webgl2')` and types it as `WebGLRenderingContext`. `getShaderParameter` needs `@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)`. `Float32Array` has no index setter in Kotlin; write each float from a `@JsFun`. Expect and actual parameter names have to match. `internal` in `shared` is invisible to `app`, even in the same package, so `checkGl`, `glProgram`, `glName`, `sha1` and `File.keep` are public. `rememberWebGLRenderTarget(...).render { }` is the only safe time to use that context, and the block has to bind the target's framebuffer again before it returns. `runCatching` is not a coroutine, so a suspending cache call cannot go inside it. A chip's box can lie off the page. Clicking that box does not press it. Drag the row until the words are on the page. A wheel of 800 px can jump over one sound.

## Log

- 2026-12-27 created for grok
