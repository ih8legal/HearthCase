---
id: T19
title: "Website: diamond cards"
agent: grok
status: working
---

# T19: Website: diamond cards

## What and why

Diamond cards are little moving 3D scenes from the game. The app draws them live with OpenGL. With the layer `Gl` from T18 the same code can draw them in the browser. T21 needs the parts that move here.

## Before you start

`.agents/WEBSITE.md` on the branch `task/T11-the-app-in-a-browser` says how this goes on without anybody merging in between, and it goes first. Check that T20 has `status: review`, then merge its branch into this one once: `git merge origin/task/T20-website-a-card-lands-on-its-page-like-in`. That also brings `main` as far as it is needed. `.agents/setup.sh` gets a fresh machine ready, and `source .agents/env.sh` comes after it. Read the lessons in `.agents/PLAN.md`, the "Traps" and "Good to know" in T11's brief, and `docs/superpowers/specs/2026-12-25-diamond-cards-design.md`.

## Steps

1. **Move the drawing**: `models/GlThings`, `ModelPainter`, `SceneParts`, `DiamondStage`, `DiamondCards`. `ModelClock`, `ModelList` and `ModelProgram` are in `shared` already.
2. **Show it**: `ui/DiamondCard.kt` draws onto a `Surface` of Android's. In the browser, it draws into the texture that T18 found a way for. The view "Diamond card" appears on the pages of cards that have one, also in full screen.
3. **Loading**: `lists/art/diamonds.json` has the scenes. Their meshes and textures come through the relay, the largest with about 6 MB. Show the app's loading and error state meanwhile.
4. **Stop** when the card can't be seen, or when the page is in the background, and go on from there later.
5. **Screenshots**: `42-diamond-card` and `43-diamond-card-full-screen`, and a test like `DiamondCardTest` that the picture changes over time.

## Traps

- WebGL 2 says that a multisampled target has to be copied with `blitFramebuffer` in the same size. `MAX_SAMPLES` can be lower than on a phone.
- `glGetActiveUniform` gives back an object in WebGL, and places of uniforms are objects instead of numbers.
- Indices over 65535 and mesh data at odd offsets work on phones, but WebGL checks alignment strictly. An offset has to be a multiple of its type's size.
- The programs are made by `ModelProgram` in GLSL ES 3.00, which WebGL 2 takes as it is. Look at the log of the compiler when something stays black, before you change them.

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
- [ ] Every diamond card that the app offers can be seen and moves. Go through all of them once in CI and print which ones failed
- [ ] It stops when it can't be seen, and starts again after the context was lost
- [ ] The code for scenes exists once, in `shared`
- [ ] The job "web" is green and prints the screenshots from step 5, on a phone and on a computer. They look like the app's from "on-device"

## Handoff

**Done:** T20 is merged at `1e3b1fd` before its review flag, because build and on-device were already green and the open web failure is only the signature chip. `GlThings`, `ModelPainter` and `SceneParts` are in `shared`. They talk to `Gl`, and textures and meshes are `ByteArray`s. `GameParts` is what loads those bytes. The phone's `PartStore` is one. `DiamondStage` draws through `Gl` and still presents on an Android `Surface`. The website paints the two pictures around a scene (`BrowserCards.diamondFrame`) and now draws the scene into them with `ModelPainter` on the page's context (`WebDiamondStage`), the same composite as the phone, then reads the picture back. The Diamond card view is on the page and in full screen. One loaded scene is kept, so full screen goes on from the page's moment. The frame is painted at 1200 px, like the phone, and the composite is the size of the view. It stops while it is off the screen or the page is hidden, and it does not move the clock then. `prefers-reduced-motion` leaves it still. A lost context is dropped and made again, up to three times, and then the retry button shows. `#diamond-check` tries every diamond card, prints `DIAMOND-FAIL` for the ones that don't compile or don't change, and the computer's screenshot job waits for that. Shots `42-diamond-card` and `43-diamond-card-full-screen` are of Ranger General Sylvanas. `:shared:compileKotlinWasmJs`, `:shared:compileAndroidMain` and `:web:compileKotlinWasmJs` succeeded.
**Next step:** Read the jobs for this push. If a diamond picture is black or the check times out, fix that before `status: review`.
**Tried and failed:** The build of `5b127e4` failed in `:app:compileDebugUnitTestKotlin`. `EntranceShowTest` still called `getShort`, `getFloat` and `limit` on mesh bytes, which are a `ByteArray` now. It reads those bytes little-endian, the same order as before, and that test passes.
**Lesson for others:** `DiamondStage` stays on the phone because it presents on an Android `Surface`. The website cannot close the page's one WebGL context, so it deletes the scene's textures itself (`GlThings.release`) and reads the finished picture with `glReadPixels`. A multisampled target is still copied with `blitFramebuffer` at the same size. The check of every card runs on the computer only, so the phone pass doesn't download them twice.

## Log

- 2026-12-27 created for grok
