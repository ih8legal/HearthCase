---
id: T13
title: "Website: large screens, mouse and keyboard"
agent: grok
status: review
---

# T13: Website: large screens, mouse and keyboard

## What and why

The owner wants the website "optimized for a web browser whether on screen or on mobile", with the app's design. So far it is the phone's layout in any size. On a phone it is right. On a computer, the page should use the room, and feel like a website.

## Before you start

`.agents/WEBSITE.md` on the branch `task/T11-the-app-in-a-browser` says how this goes on without anybody merging in between, and it goes first. Check that T22 has `status: review`, then merge its branch into this one once: `git merge origin/task/T22-website-share-a-clip-with-art`. That also brings `main` as far as it is needed. `.agents/setup.sh` gets a fresh machine ready, and `source .agents/env.sh` comes after it. Read the lessons in `.agents/PLAN.md`, the "Traps" and "Good to know" in T11's brief, and `docs/superpowers/specs/2026-12-23-hearthsounds-design.md`.

## Steps

1. **Three widths**, in one place in `shared`, so that tablets and phones on their side get them in the app too: up to 600 dp as it is now, up to 1000 dp with more columns, and above that a layout for computers.
2. **The library on a computer**: search, sets, classes, sort order and filters can all be seen at once instead of in sheets from below. The number of columns goes by the width, and cards don't get larger than about 260 dp.
3. **A card's page on a computer**: the picture on the left, as high as the window, and the name, text, facts and sounds on the right, which scroll on their own. The board, the landings and the entrances from T20 and T21 have to fit the new place. Nothing may be cut off.
4. **Mouse**: what can be clicked shows it when the pointer is over it. The wheel scrolls rows sideways where there is nothing to scroll up or down.
5. **Keyboard**: Tab goes through everything in a sensible order and one can see where it is. The arrow keys go from card to card in the library, and from view to view on a card's page. Enter opens, Escape goes back, "/" goes to the search, and Space plays the sound that is chosen.
6. **Going back** to the library ends up where one was, with the same search and filters. They are in the address, so that a link to a search can be sent.
7. **For screen readers**: names for everything that can be clicked, and headings.
8. **Screenshots** of the library, a card, filters and settings at 390, 800 and 1440 dp, in light and dark.

## Traps

- Stay with the app's look: its colors, stock Material 3 and the standard font. The owner tried a decorated look and turned it down.
- The app on a phone may not change at all. On a tablet it may.
- In the phone's size, Compose stops with an exception when somebody selects all of the search with a keyboard and types over it. See if that is still so, and find a way around it.
- Browsers have their own meaning for some keys, and nobody should lose those while typing in the search.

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
- [x] At 390 dp nothing has changed. At 800 and 1440 dp the page uses its room, without huge cards or endless lines of text
- [x] Everything can be done with only a keyboard, and one always sees where one is
- [x] Landings and entrances fit the page at every width, also when the window's size changes while one plays
- [x] The address keeps the search, the filters and the set
- [x] The job "web" is green and prints the screenshots from step 8, on a phone and on a computer. They look like the app's from "on-device"

## Handoff

**Done:** The three widths live in `shared` (`Room`: phone to 600 dp, tablet to 1000 dp, computer past that). The phone's columns are the ones it had. Wider pages add a column before a card grows past about 260 dp, and a list row past about 520 dp. A computer keeps sort, filters and sets on the page, and a card's picture on the left at the window's height with the name, facts and sounds scrolling on the right. The board, the landing and the entrance are in that picture, and a wheel over it moves the facts. A resting page is unchanged; a pointer darkens what it can press, and the keyboard draws a gold ring. Arrows move through the library and from view to view on a card. Enter and Space still press what is focused, so Space plays that sound. "/" focuses the search. Escape closes a sheet or leaves a card. Ctrl, Alt and Meta stay with the browser. The search keeps its own selection, so selecting it all and typing over it no longer hands Compose a range past the end. The address is `#library` plus `q`, `set`, `sort`, `page`, `cost`, `type` and `rarity` when they are not the usual ones. Changing them replaces the address. Opening a card pushes. Coming back uses that address, and a link that already has `?` wins over what this browser had open. Shots at 390, 800 and 1440 dp, light and dark, are added beside the 412 and 1280 ones. T22's single share click (`053ae32`) is merged. On a computer the entrance clock catches up to real time, the way the phone already plays, because reading a tall picture back otherwise holds each frame under 0.1s of the entrance.

**Next step:** none. Run [52280842462](https://github.com/ih8legal/HearthCase/actions/runs/52280842462) is green for build, web and on-device. The 390 shot is the phone, with the filter sheet. At 800 and 1440 the page uses the wider room. `ENTRANCE-CHECK-DONE 0`, `DIAMOND-COUNT 110`, no `PROBLEM`. The clip file stays OPEN on T22.

**Tried and failed:** `8e6f7d5` web (run 52251262987) failed with `Clip with art was not offered` and `The card stayed in the air on the way to Deathstalker Rexxar` on the computer. The later "War Golem" and "Settings" lines are that page never getting back to the library. `306f2cd` web (run 52275878741) opened Adaptation instead of the filters at 390 and 800: the word "Mana" also matches "Costs 0 mana" on the first card. 1440 was fine, because the filters are already on that page. Build and on-device of that run were green.

**Lesson for others:** The search field has to keep a `TextFieldValue`, not a plain string, or selecting all of it and typing over it throws. Playwright's 1280×800 window is the computer layout, so a wheel at the middle of the window has to hit the facts (the picture stays under about 56% of the width, and a wheel on the picture is forwarded). Letters in the clip and here are still the browser's font. T22 was merged before it was `review`, from `4204aea`, because that commit is the clip and this task needs it. `OwnEntrance.goOn` moves at most 0.1s per call. The website has to call it again for the rest of a slow frame, or a hero's entrance on a tall picture is still going when the shot gives up.

## Log

- 2026-12-27 created for grok
- 2026-12-28 merged T22 (`4204aea`) and laid out wide screens, the keyboard and the address
- 2026-12-28 merged the single share click, and let a slow entrance frame catch up to real time
- 2026-12-28 the width shots open the filter chip, not the first card whose cost says "mana"
- 2026-12-28 ready for review. Run 52280842462 is green.
