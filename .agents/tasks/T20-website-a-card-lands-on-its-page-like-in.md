---
id: T20
title: "Website: a card lands on its page like in the app"
agent: grok
status: working
---

# T20: Website: a card lands on its page like in the app

## What and why

When someone opens a card in the app, it leaves its place in the library, turns into its token in the air, slams down on a board from the game with dust, cracks and a thud, and turns back into the card. Its entrance can be heard, or the greeting of a hero that has no card. Spells and other cards just go there. The owner cares a lot about how this looks, and it should be the same on the website.

Minions and heroes with an entrance of their own come in T21. Until then they land like all others.

## Before you start

`.agents/WEBSITE.md` on the branch `task/T11-the-app-in-a-browser` says how this goes on without anybody merging in between, and it goes first. Check that T18 has `status: review`, then merge its branch into this one once: `git merge origin/task/T18-website-whole-cards-normal-and-golden`. That also brings `main` as far as it is needed. `.agents/setup.sh` gets a fresh machine ready, and `source .agents/env.sh` comes after it. Read the lessons in `.agents/PLAN.md`, the "Traps" and "Good to know" in T11's brief, and `docs/superpowers/specs/2026-12-25-card-landing-design.md` and `docs/superpowers/specs/2026-12-26-entrances-design.md`.

## Steps

1. **Move the pure parts**: `landing/Ashes`, `Ground`, and the rest of `landing/`. `Landing` is in `shared` already.
2. **Move the pictures**: `landing/LandingPictures.kt`, `ui/Board.kt`, `ui/Token.kt`, `ui/Arrival.kt`. Their shadows use Android's `BlurMaskFilter`. Skia has a mask filter that blurs, too.
3. **Connect it**: `AppRoot.kt` in `app` and `Main.kt` in `web` both decide what happens when a card is opened. Bring that together as far as possible, so that both follow the same rules.
4. **Sounds**: `audio/Thuds.kt` plays the thud together with other sounds, a bit higher or lower each time. Web Audio can do both. The entrance, "Cast" for spells, and "Greetings" for heroes without a card start like in `ui/CardScreen.kt` (`playEntrance`).
5. **The switches** "Slam it down on its page" and "Play its entrance" in the settings, which T12 left out.
6. **Screenshots**: strips with several moments, like the app's tests make them: `46-opening-a-card`, `47-heavy-landing`, `48-light-landing`, `50-spell`, `57-location`, and the page after that.

## Traps

- Browsers only play sound after a tap, a click or a key. Opening a card in the library is one. A link to a card isn't, so nothing flies or sounds there. The app does the same when it is opened again.
- The card waits for its sound and for its token for at most 1.2 seconds, and then lands without them. Keep these numbers.
- Nothing flies when the browser asks for less motion (`prefers-reduced-motion`). In the app, this depends on Android's animation setting.
- The browser's back button can be pressed while a card is in the air. Try that, and a second card right after it.
- `BoardLook` says where a card and its token have their art. Don't change its numbers, they come from the game's files.
- The app's tests for this set the animation speed while the app is open. In a browser, let the test step through time, or its strips will miss the moments that matter on a slow machine.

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
- [ ] Minions and locations turn into their token, slam with dust, cracks and a thud for what they cost, stay for a second, and turn back into the card without a seam
- [ ] Spells, weapons and heroes without a card go to their page like in the app
- [ ] Entrance, "Cast" and "Greetings" can be heard at the right moment, and the switches in the settings work
- [ ] A click or tap skips the rest, and the back button works at any moment
- [ ] The job "web" is green and prints the strips from step 6, on a phone and on a computer. They look like the app's from "on-device"

## Handoff

**Done:** T18 is merged, including the reviewed whole cards (`d70c0b0`). `Ashes`, `Ground` and `LandingPixels` are in `shared`. The phone still turns those colors into a bitmap in `LandingPictures`. `Board` is in `shared` and is given the ground picture. Where a card and its token sit, fade and scale is in `TokenPlace`. `Arrival` is in `shared` too, so the flight, the dust and the cracks are the same code. The shadow is `cardShadow` and `BoardLook.tokenShadow`: `BlurMaskFilter` on the phone, Skia `MaskFilter.makeBlur` on the website, with the same pixel radius passed through as the sigma. The phone still paints `WholeCardImage` and `Token`, and still loads dust through `LandingPictures`. A card with its own entrance still burns away on the phone: `App` sets `makeOwnEntrance`. The website leaves that empty, so those cards land like every other minion until T21. How long it may wait is taken when the arrival starts (`entrancePatience`), which is `OwnEntrance.patience`, so a test can still raise that. Turning back takes `0.6` seconds, the same as `OwnEntrance.CHANGES`. `:shared:compileKotlinWasmJs`, `:app:compileDebugKotlin` and `:web:compileKotlinWasmJs` succeeded.
**Next step:** Show the board, the dust and the cracks on the website, and play the thud with the entrance when a card is opened from the library. Screenshot strips after that.
**Tried and failed:** nothing
**Lesson for others:** `OwnEntrance` stays in the app, so shared code cannot construct it. The phone installs `makeOwnEntrance` when `App` is created. A private property of `Arrival` is not visible to `Arrival.burnAway`, which is an extension in the same file.

## Log

- 2026-12-27 created for grok
