---
id: T21
title: "Website: own entrances of minions and heroes"
agent: grok
status: working
---

# T21: Website: own entrances of minions and heroes

## What and why

About 800 minion cards and all 36 cards that replace the hero come into play in their own way. In the app, their page opens on the board, the entrance from the game plays there, and the token turns into the card. This is what the owner likes best about the app, so take the time to compare it closely.

## Before you start

`.agents/WEBSITE.md` on the branch `task/T11-the-app-in-a-browser` says how this goes on without anybody merging in between, and it goes first. Check that T19 has `status: review`, then merge its branch into this one once: `git merge origin/task/T19-website-diamond-cards`. That also brings `main` as far as it is needed. `.agents/setup.sh` gets a fresh machine ready, and `source .agents/env.sh` comes after it. Read the lessons in `.agents/PLAN.md`, the "Traps" and "Good to know" in T11's brief, and `docs/superpowers/specs/2026-12-26-entrances-design.md`.

## Steps

1. **Move the pure parts**: `entrances/Camera`, `Entrance`, `EntranceShow`, `FaceMaker`, `ParticleCloud`, `ParticleSystem`, `Shapes`, `Trails`, `Turns`, `UnityMeshes`, with their tests. They have hardly anything of Java.
2. **Move the drawing**: `entrances/HiddenPicture`, `EntranceStage`, on the layer `Gl`.
3. **The files**: the folder `assets/entrances` from the card list has a file for each entrance. `tools/ci/web.sh` has to copy it to `lists/`. `entrances/Entrances.kt` loads one when it is needed, from there or from the published list.
4. **Show it**: `ui/OwnEntrance.kt` and `ui/Burning.kt`. The card burns away, the entrance plays over the board, the page shakes, and the token fades into the card.
5. **Its sound** starts together with it, like in the app.
6. **Strips**: `54-own-entrance` (King Plush), `55-hero` (Lord Jaraxxus, where Gul'dan lies there first), `56-hidden-pictures` (Ragnaros).
7. **All of them once**: go through every entrance in CI without a picture on the screen, or through a part of them in each run, and print which ones can't be made or have errors of WebGL.

## Traps

- If an entrance isn't ready after 8 seconds, the card just stays on its page. Keep that.
- Particles are worked out on the processor for every picture. Kotlin/Wasm is slower at that than a phone's app, so measure the heaviest ones. When a picture takes too long, `OwnEntrance.goOn` lets at most 0.1 seconds pass, so nothing is left out and it only gets slower.
- Loading may not stop the page. What is already on the screen has to go on moving.
- `EntranceStage` paints what is transparent with premultiplied alpha over the board. Compare the edges of smoke and glow with the app.
- The camera looks from very close, so a minion that comes from above may be cut off for a moment. That is the same in the app.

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
- [ ] Ragnaros, King Krush, The Lich King, King Plush, Frost Lich Jaina and Lord Jaraxxus look like in the app from start to end
- [ ] Every entrance in the list was tried, and those that fail are named under "Handoff"
- [ ] A click or tap skips the rest, and the back button works at any moment
- [ ] The code for entrances exists once, in `shared`
- [ ] The job "web" is green and prints the strips from step 6, on a phone and on a computer. They look like the app's from "on-device"

## Handoff

**Done:** T19 `03c7bc1` is merged (`21af4a0`). Step 1: `Camera`, `Entrance`, `EntranceShow`, `FaceMaker`, `ParticleCloud`, `ParticleSystem`, `Shapes`, `Trails`, `Turns` and `UnityMeshes` are in `shared`, package unchanged. `HiddenPicture` and `Lens` moved with them so `Entrance` can still be serialized. `UnityMeshes` writes little-endian bytes itself, because `ByteArray` is what `Gl` takes and the website has no `ByteBuffer`. `ParticleCloud`, `smoothNoise`, `FaceMaker`, `Beginnings`, `Spot` and `turnOf` are public so the app's tests can still see them. `:shared:compileKotlinWasmJs`, `:shared:compileAndroidMain` and the three unit tests (`EntranceShowTest`, `ParticlesTest`, `CameraTest`) pass. Those tests stay in `app/src/test` for now: they use JUnit and `shared` has no `commonTest`.
**Next step:** Move `HiddenCanvas` and `EntranceStage` onto `Gl`. The website still does not have T20's landing (`d0e373d`..`f6fe738` are not in this branch, even though T19's handoff says `1e3b1fd` was merged). That landing has to come in before an entrance can play on a page.
**Tried and failed:** The first merge used a stale `origin/task/T19` and was thrown away before it was pushed. The real tip `03c7bc1` is what is merged.
**Lesson for others:** `git fetch origin <branch>` can leave `origin/<branch>` on an old commit. Merge the SHA from `git ls-remote`.

## Log

- 2026-12-27 created for grok
- 2026-12-28 step 1: pure entrance code is in shared
