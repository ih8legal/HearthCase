---
id: T20
title: "Website: a card lands on its page like in the app"
agent: grok
status: review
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

- [x] The Android app does everything that it did before: "build" and "on-device" are green, and their screenshots look the same
- [x] Minions and locations turn into their token, slam with dust, cracks and a thud for what they cost, stay for a second, and turn back into the card without a seam
- [x] Spells, weapons and heroes without a card go to their page like in the app
- [x] Entrance, "Cast" and "Greetings" can be heard at the right moment, and the switches in the settings work
- [x] A click or tap skips the rest, and the back button works at any moment
- [x] The job "web" is green and prints the strips from step 6, on a phone and on a computer. They look like the app's from "on-device"

## Handoff

**Done:** T18 is merged (`d70c0b0`). The flight, the dust and the cracks are in `shared`, and the shadow is `BlurMaskFilter` on the phone and Skia on the website. A library click on the website builds an `Arrival` and flies the card over its page. The board, dust and cracks are colored with `LandingPixels` from the same frame list. The thud uses Web Audio on the page's one context, with its own source, pitch from 0.9 to 1.1, and the light landing quieter. Entrance, Cast and Greetings go through `playCardEntrance`, the same function as the phone. The settings switches are saved as `slams` and `entrances` and default to on. `prefers-reduced-motion` skips the flight. Opening a card by its address does not fly or play a sound, because that is not a click. Cards with their own entrance still burn away only on the phone; the website lands them like every other minion until T21. The screenshot job waits until `card settled` before the older pictures, and films `46-opening-a-card`, `47-heavy-landing`, `48-light-landing`, `50-spell` and `57-location`. This push follows a quick back by comparing the address with the page that is shown, scrolls the card page when signature art hides its chips, and the screenshot job uses the wheel instead of a drag. Run 52221435398 on `1e3b1fd`: build, web and on-device are green. The on-device job failed once on `OwnEntranceTest.withoutAnimationsTheCardIsJustThere` and passed when it was run again.
**Next step:** none. T19 already has this commit.
**Tried and failed:** `b7d38ea` (run 52213378049): build and on-device green, web's only problem was "The card was not shown again on web-computer-light". `d563a87` (run 52217172012): build and on-device green. Putting the settled tag on the list and calling `scrollIntoViewIfNeeded` made web worse. The Card chip was not in the tree, and each missing chip waited half a minute. On the phone the strips then failed because a quick browser back can return the address to the library while the page still shows the card.
**Lesson for others:** The phone installs `makeOwnEntrance` when `App` is created, because `OwnEntrance` cannot live in `shared`. A private property of `Arrival` is not visible to `Arrival.burnAway`. The website replaces the library at once, so the card flies from where the tile was over the page, not over a fading library. The strips follow the wall clock. ImageMagick's `convert` stitches them when it is there. Follow the address by comparing it with the page that is shown. A chip that is not in the tree must not be waited on for the default timeout. The on-device test that nothing moves with animations off can fail once and pass the next time.

## Log

- 2026-12-27 created for grok
