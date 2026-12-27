---
id: T18
title: "Website: whole cards, normal and golden"
agent: grok
status: working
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

- [ ] The Android app does everything that it did before: "build" and "on-device" are green, and their screenshots look the same
- [ ] Whole cards of all types look like in the app: minions, spells, weapons, heroes, locations, cards with several classes, and legendary ones with their dragon
- [ ] Golden cards move on their page and in full screen
- [ ] The library scrolls without stopping while cards are being painted. Say under "Handoff" how that was measured
- [ ] The painters for cards exist once, in `shared`, above the layer `Gl`
- [ ] The job "web" is green and prints the screenshots from step 7, on a phone and on a computer. They look like the app's from "on-device"

## Handoff

**Done:** T12 is merged, including the card page, golden art, the full-screen address, and the fix that keeps the id `moving art` on a picture inside a clickable. T12's CI for that fix is still running, so its status is not `review` yet. Step 1: Compose Multiplatform 1.13.0 does have `androidx.compose.ui.platform.webgl.rememberWebGLRenderTarget` (`ui-wasm-js-1.13.0.klib`, source `WebGLRenderTarget.web.kt` at tag v1.13.0). It returns null when the browser has no WebGL 2. It takes the page's own canvas (`LocalComposeWindow.htmlCanvas`) and `webGl2ContextOrNull`, so the context is WebGL 2, the same one Skia uses, not a second context. `render { }` draws into its framebuffer and restores Compose's GL state; `markGLStateStale()` is for when something else changed that state. `painter` is what an `Image` shows. CI's browser is Chromium with SwiftShader, which has WebGL 2, so the call should not return null there. That has not been drawn in a job yet. Step 2: `expect object Gl` now has the calls the card painter makes, and the diamond and entrance calls too, so the shape is there. Android forwards them to `GLES30`. Bytes are a `ByteArray` on both sides, because the website has no `java.nio.ByteBuffer`; Android copies into a direct buffer. `CardPainter` calls `Gl` for all of that. Bitmap upload stays `GLUtils.texImage2D`, which premultiplies. `WebGl.context` is still unset, so the website does not draw yet. Diamond and entrance files still call `GLES30` until T19 and T21. Chose an `expect object` rather than a value that has to be passed around, so the call names stay `Gl.glX`. `CardPainter` itself is in `shared` now and only talks to `Gl`. It takes `ByteArray` and returns `Painted` (the first row is the top). The phone copies those bytes into a bitmap the same way it did, and still uploads its own pictures with `GLUtils.texImage2D`. `GlContext` is a `GlSession`. `checkGl`, `glProgram` and `glName` sit next to `Gl`. `:shared:compileKotlinWasmJs`, `:shared:compileAndroidMain` and `:app:compileDebugKotlin` succeeded after the move. The website still has no context, so it does not paint a card yet. `LetterPainter` and `PartStore` are in `shared` on the phone's side only, moved and not rewritten. `directBuffer` went with the letters. The website can write a line with `BrowserLetterPainter`: a Skia typeface from the font bytes, the same rounding and the same bold and slant as the phone. It is not on a card yet.
**Next step:** run `CardPainter` on the page's WebGL context from `rememberWebGLRenderTarget`, and feed it frames from `BrowserDrawingLists` plus letters from `BrowserLetterPainter`. `Bitmap.readPixels` is internal in this Skia, so letters are read with `getColor`, which gives colors without the alpha mixed in. Premultiply them before `glTexImage2D`, the way `GLUtils` does for the phone. `FrameLists` stays in the app until `DrawingLists` is not tied to the phone's files.
**Tried and failed:** The first wasm file named `WebGL2RenderingContext`. `:shared:compileKotlinWasmJs` failed with unresolved reference on that type. Rewriting it as `org.khronos.webgl.WebGLRenderingContext` compiled. The full surface then failed because `uniform*fv` does not take `Array<Float>` (it wants `Float32Array`) and because the wasm parameter names did not match the expect. `Float32Array` also has no `operator set` for one index, so `out[i] = value` does not compile. Filling it through a `@JsFun` does. After that, `:shared:compileKotlinWasmJs`, `:shared:compileAndroidMain` and `:app:compileDebugKotlin` succeeded. `CardPainter.mesh(LoadedMesh)` could not move with the painter: `LoadedMesh` is still in the app, and it uses `android.util.Half`. The same slicing stays next to `CardPictures`. Moving `FrameLists` into `commonMain` failed: `DrawingList` and `DrawingLists` are still in the app. It was moved back. `Typeface.makeFromData` is not on `Typeface` here; `FontMgr.default.makeFromData` is. `Image.readPixels` into a `ByteArray` is not a public call.
**Lesson for others:** Kotlin/wasm's `org.khronos.webgl` has `WebGLRenderingContext`, not `WebGL2RenderingContext`. Compose gets a WebGL 2 context with `canvas.getContext('webgl2')` and types it as `WebGLRenderingContext`. `getShaderParameter` needs `@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)`. `Float32Array` has no index setter in Kotlin; write each float from a `@JsFun`. Expect and actual parameter names have to match. `internal` in `shared` is invisible to `app`, even in the same package, so `checkGl`, `glProgram`, `glName`, `sha1` and `File.keep` are public.

## Log

- 2026-12-27 created for grok
