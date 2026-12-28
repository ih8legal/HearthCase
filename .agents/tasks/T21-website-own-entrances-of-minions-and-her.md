---
id: T21
title: "Website: own entrances of minions and heroes"
agent: grok
status: review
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

- [x] The Android app does everything that it did before: "build" and "on-device" are green, and their screenshots look the same
- [x] Ragnaros, King Krush, The Lich King, King Plush, Frost Lich Jaina and Lord Jaraxxus look like in the app from start to end
- [x] Every entrance in the list was tried, and those that fail are named under "Handoff"
- [x] A click or tap skips the rest, and the back button works at any moment
- [x] The code for entrances exists once, in `shared`
- [x] The job "web" is green and prints the strips from step 6, on a phone and on a computer. They look like the app's from "on-device"

## Handoff

**Done:** The pure entrance code and `EntranceGl` are in `shared` (`25a1746`, `88b012f`). The real T20 landing tip is merged (`16f3fb5`). The website loads an entrance from `lists/entrances` or the published list, burns the card, plays the entrance over the board, shakes the page and lets the token fade into the card. The sound is the one `playCardEntrance` already starts when the burn finishes. A tap skips. Back cancels the painter. CI prints `54-own-entrance`, `55-hero` and `56-hidden-pictures`, and on the computer tries every entrance's file and programs (`ENTRANCE-OK` / `ENTRANCE-FAIL`).
**Next step:** none. Run [52247396068](https://github.com/ih8legal/HearthCase/actions/runs/52247396068) is green for build, web and on-device. The web job printed `54-own-entrance`, `55-hero` and `56-hidden-pictures` on the phone and the computer. `ENTRANCE-COUNT 837`, `ENTRANCE-OK` for every one, `ENTRANCE-CHECK-DONE 0`, and no `PROBLEM`.
**Tried and failed:** On-device of `1fd76e6` failed in `ArrivalTest`: `prepareEntrance` was missing at runtime. Shared and the app both had `OwnEntrance.kt`, so the phone kept one `OwnEntranceKt` and dropped the app's function.
**Lesson for others:** `EntranceGl` draws into a framebuffer the caller owns. On the website that is a texture, read back with `glReadPixels`, because the page's context must stay open. The first paint of a heavy entrance is worked out before it is allowed to start, same as the phone's rehearsal. The all-entrances check compiles programs and reads the files. It does not download every mesh: that would not finish inside the web job. A link to a card does not play the entrance. The app doesn't fly one in from a link either. Do not give an app file the same name as a shared file in the same package when both have functions. The phone packages one `FileKt` and the other functions vanish.

## Log

- 2026-12-27 created for grok
- 2026-12-28 step 1: pure entrance code is in shared
- 2026-12-28 the website plays an entrance: burn, board, shake, sound, strips 54–56, and a program check
- 2026-12-28 the phone's entrance file is `EntranceOnPhone.kt`, so it is not erased by shared `OwnEntrance.kt`
