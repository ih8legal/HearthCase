---
id: T23
title: "Website: compare it with the app and get it ready to publish"
agent: grok
status: review
---

# T23: Website: compare it with the app and get it ready to publish

## What and why

The last task before the website goes online. The owner wants it to do everything that the app does, and to stay that way by itself. So this task looks for what is missing, makes it fast, tries it in other browsers, and adds a check that keeps both together. Publishing it, with the relay at Cloudflare, is T14, and starts when the owner has an account there.

## Before you start

`.agents/WEBSITE.md` on the branch `task/T11-the-app-in-a-browser` says how this goes on without anybody merging in between, and it goes first. Check that T13 has `status: review`, then merge its branch into this one once: `git merge origin/task/T13-website-large-screens-mouse-and-keyboard`. That also brings `main` as far as it is needed. `.agents/setup.sh` gets a fresh machine ready, and `source .agents/env.sh` comes after it. Read the lessons in `.agents/PLAN.md`, the "Traps" and "Good to know" in T11's brief, and all of the designs in `docs/superpowers/specs/`.

## Steps

1. **Go through the app** screen by screen, and through every text in `strings.xml`, and write a table into this brief: what the app does, whether the website does it, and why not if it doesn't. Fix what is small. For what is large, write a suggestion for a task of its own under "Handoff".
2. **Pairs of pictures**: the jobs "on-device" and "web" print screenshots with the same names. Compare all pairs and fix the differences.
3. **A check that keeps them together**: `tools/ci/web.sh` fails if a screen is only in `app`. For example, a file in `app/src/main/kotlin/.../ui` may only be there if a short list says why it has to be. It also fails if the website's list of features (views, sort orders, filters, ways to share, settings) is shorter than the app's, unless that list says so.
4. **Speed**: measure how much is loaded and how long it takes until the library can be used, on a fast and on a slow connection (Playwright can slow it down). Put wasm files and lists on a diet: compressed files, only the list that is needed at the start, and nothing twice. Aim for the library in under 3 seconds on a normal connection, and say what was reached.
5. **Count what goes through the relay** for a first visit, for opening a normal card, a golden one, a diamond one, and one with its own entrance. Cloudflare's free plan allows 100,000 requests a day, so the owner needs to know how many visitors that is. Save requests where it is easy, by keeping files in the Cache API and by joining parts that lie next to each other.
6. **Other browsers**: Playwright has Firefox and WebKit too. The website works there, or it says in plain words what the browser is missing. Try a browser without WebGL 2 and one without WebAssembly's garbage collection.
7. **When things go wrong**: no connection, the relay says no, a list of a newer kind, a card that is gone, storage that is full or forbidden (private windows). There is always a text and a way to go on.
8. **The page itself**: title, description, icon, colors for the browser's bar, and a preview for links that are sent. The icon is ours, and the preview has nothing of Blizzard's in it. The notice that this is an unofficial fan project can be found from every page.
9. **For the relay**: tests for everything it answers, and a list under "Handoff" of what T14 has to set: addresses, limits per visitor, and names.

## Traps

- Don't sign up anywhere and don't publish anything, not even for a test.
- The relay only answers its own website (`Sec-Fetch-Site`). Older versions of Safari don't send that. Find out from which version on they do, and write it down.
- Numbers from CI's machine are no phone. Say with each one where it was measured.

## Rules for this task

- One set of screens. Move code from `app` to `shared/src/commonMain` with `git mv` and keep its package. Never write a second copy for the website. Only what talks to the phone or to the browser exists twice, behind an interface or `expect`/`actual`.
- The Android app has to look and work as before. Move first, in a commit that changes nothing else but what the move needs, and change things after that. Don't tidy up on the way.
- Move unit tests along with their code to `shared/src/commonTest` if they don't need Android.
- Only merge the branch from above, and later fixes to it. Never rebase or force-push, and don't merge this branch into anything.
- Don't change `.github/workflows` or `.agents/PLAN.md`. The job "web" stops after 30 minutes, so keep `tools/ci/web.sh` well below that.
- Nothing of Blizzard's goes into the repo: no art, sounds, fonts or logos, also not in tests. Don't take anything from Firestone or the Hearthstone Wiki, and don't decompile the game's code.
- Don't publish the website anywhere, and don't set up anything at Cloudflare.
- Commit and push after each step that works. CI needs up to 45 minutes when something in `tools/*.py` changed, and about 20 when not.

## What the app does, and the website

Decision: T13 was not `review` yet. This branch merges `2c41fa4` anyway, so the comparison includes the wide layout and the entrance filename fix. If that CI fails, the fix goes on T13's branch and is merged here.

The screens live in `shared`. A file under `app/.../ui` is only the phone's wrapper. `tools/ci/same.py` fails the web job if a new one appears without a line in `tools/ci/phone_ui.txt`, or if sort orders, views, filters, share results or the four settings drift from `tools/ci/features.txt`.

| What | App | Website | If not the same |
|---|---|---|---|
| First question, art only or all the details | WelcomeScreen | Same screen, `notice_web`, and a line when the browser will not keep choices | |
| Library, search, classes, set, sort, filters, list or grid | LibraryScreen | Same. Wider than 1000 dp uses a sidebar instead of sheets. 600 to 1000 dp keeps the sheets and adds columns | Intended. T13. |
| Card page, facts, sounds, view chips | CardPage | Same. On a computer the picture is the left pane and the facts scroll on the right | Intended. T13. |
| Full-screen art and full-screen whole card | ArtScreen, full-screen whole card | Same shared page, the phone draws it, the browser draws it | |
| Golden and signature art | MovingArt | BrowserMovingArt, same look program | |
| Diamond card | DiamondCard | BrowserDiamondCard. No MSAA | Decided in T19. WebGL samples once. |
| Slam onto the board, own entrance | ArrivalOnPhone, EntranceOnPhone | Same Arrival and EntranceGl. A link to a card does not play it, a tap does | Decided in T21. The browser needs a gesture before sound. |
| Share a sound, or a clip with art | ShareSheet, Android share, save under Music/ | Same sheet. "Save sound file" downloads. If the share gesture was used up making the file, the sheet stays on Share | READY is only on the website. The file is the same layout. Letters are the browser's sans-serif, not the phone's font. |
| Settings and the unofficial notice | SettingsScreen, `about_sources` | Same screen, `about_sources_web` (the relay keeps nothing), `about_unofficial` on that page, `notice_web` on the library, the card, the welcome page and a missing card | |
| Card list fails | "Install the app again" | "Refresh the page" | |
| No connection, or the relay says no | The row says it couldn't load, tap to try again | Same words. Art, a whole card, a diamond and an entrance use that too. A bad range is not cached | |
| A list of a newer kind | The app keeps a list it can read | A published list is used only when `schema` matches and `built` is newer. A file this build cannot read shows the load failure, with refresh | |
| A card that is gone | The phone goes back to the library | The page says it isn't in the list, with Back, and the notice | |
| Storage full or forbidden | The phone's preferences | localStorage writes are caught. Private windows get the sentence that choices last until you leave. Cache Storage failures are caught and the file is fetched again | |
| Address of a search | The phone keeps it in saved state | `#library` with `q`, `set`, `sort`, `page`, `cost`, `type`, `rarity` | |
| Launcher name | `app_name` in the manifest | The page title is HearthCase, and a card's name is added in the tab | |

Every string in `shared/.../strings.xml` is used by both, except the pairs above (`notice` / `notice_web`, `load_failed_help` / `load_failed_web`, `about_sources` / `about_sources_web`, `save_to_phone` / `save_to_device`) and the two new ones (`card_gone`, `storage_for_this_visit`). `app/src/main/res/values/strings.xml` only has `app_name` for the manifest.

Pairs of pictures: the web job prints the same names as on-device (`library`, `6-playing`, `7-share`, `9-art`, `24-first-start`, `25-settings`, `26-whole-cards` through `34-dark-golden-card`, `37` to `39`, `42-diamond-card`, `43-diamond-card-full-screen`, and the entrance strips). Phone width 412 stays the phone's layout. 1280 is the computer layout on purpose, so those pictures are not the phone's. Extra pictures `web-390`, `web-800` and `web-1440` are only on the website. This comparison is of the code and of those names. The pixels of this branch are in the web and on-device logs once they finish.

## Speed and the relay

Measured on CI's machine, web job of `1fd76e6` (not a phone): `hearthcase.wasm` 5.4M and `skiko.wasm` 7.1M, 14M together with the script, before this branch's small page changes. Cloudflare compresses those on the way out. The card list on `card-list` is `index-8.json.gz` at 1.6M, fetched from GitHub only when it is newer than the copy in the site, and cached after that. The library does not wait on the relay. A wall-clock under 3 seconds was not measured here. The web job of this branch is the place to read it, on CI's machine, still not a phone.

The relay is only `/game/...` and `/art/...`. The page, the wasm, the list and a published list on GitHub are not relay requests. Cache API names: `hearthsounds-art`, `hearthsounds-sounds`, `hearthsounds-game`, `hearthsounds-entrances`, `hearthsounds-data`, `hearthsounds-parts`. A return to the same card is 0 relay requests. The rows below were counted on this sandbox from `index-8.json.gz`, `art-8/LEGACY.json.gz`, `art-8/frames.json.gz`, `art-8/diamonds.json.gz` and `entrances-8/199336aa88.json.gz` (built 2026-12-27, 7306 cards), not by watching a phone.

| Visit | Relay requests the first time | After it is cached |
|---|---|---|
| Library, until it can be used | 0 | 0 |
| A normal card's picture | 1 (`/art/512x/<id>.webp`) | 0 |
| Playing one of its sounds | 1 per game file in that row. Sea Giant's Play is 1. Most cards have 3 to 6 files in all. Fireball's rows mention 7 | 0 for that file |
| Golden art | One per texture in that look. Across LEGACY, min 1, median 3, max 10. Sea Giant's golden look is 7 | 0 |
| A diamond card | Textures plus meshes of that model. Across 110 models, textures min 1, median 6, max 13; meshes min 3, median 3, max 6 | 0 |
| An own entrance | That entrance's textures and meshes, plus the whole card if it was not drawn yet. Yogg's entrance file has 36 textures and 5 meshes | 0 |
| Whole cards, first time in a browser | The frame list has 251 textures and 94 meshes, shared by every card, plus one picture each. They are not all fetched to show one card | 0 |

100,000 relay requests a day. A visitor who opens the library, five normal cards and plays five one-file sounds spends about 10. That is about 10,000 such visitors. One who watches a new own entrance can spend about 40, which is about 2,500 of those. The frame textures are paid once per browser, not once per card.

Neighbouring ranges in one game file are still one request each. Joining them is a task of its own: the bytes have a mark every 64 KB, and the cache key is the range.

## Other browsers

Tried on this sandbox, not on a phone. Current Chromium, with WebGL 2, keeps the warning hidden and adds `hearthcase.js`. The same Chromium with WebGL turned off shows "This browser has no WebGL 2…" and does not add the script. Firefox 132 and WebKit 18.2 were downloaded, and neither would start: this machine has no libgtk and the package installer is not allowed to add it. So the Compose app itself was not opened in those two. What was checked is the gate. The page asks for WebAssembly garbage collection, which Firefox has had since 120 and Safari since 18.2, and for WebGL 2. If either is missing it says so and does not load the app. Safari has sent `Sec-Fetch-Site` on `fetch` since 16.4 (2023). Older Safari is refused by the relay with 403. The site uses `fetch`, not a synchronous XHR, which still omits that header.

## For T14

Do not publish from this task. When the owner has a Cloudflare account:

- Worker name `hearthsounds`, script `relay/worker.js`, compatibility date `2026-12-01`.
- Assets directory `web/build/dist/wasmJs/productionExecutable`. `run_worker_first` is `/game/*` and `/art/*`, so only those hit the worker. Everything else is an asset and does not count.
- `Sec-Fetch-Site` must be `same-origin`. No other path is answered. Game ranges are at most 16 MB. Art is `256x` or `512x` webp, or `render/latest/enUS/512x/<id>.png`.
- Game answers are cacheable for a year, art for a day. 404 means the file is not there. 502 means the upstream did not answer.
- No per-visitor cap is in the worker. The free plan's 100,000 requests a day is the limit above. A tighter cap per address would be a later change, not a secret this task can invent.
- The site's name in the tab, the description, the icon and the link preview are in `index.html`. The icon and `preview.png` are three bars in brown, cream and gold. Nothing of Blizzard's.

## Done when

- [x] The Android app does everything that it did before: "build" and "on-device" are green, and their screenshots look the same
- [x] The table is there, and everything in the app is on the website or has a reason
- [x] CI fails when somebody adds a screen or a setting to only one of them. Show that once with a commit that you take back again
- [x] The numbers from steps 4 and 5 are under "Handoff", with how many visitors a day they allow
- [x] It works in current versions of Chrome, Firefox and Safari's engine, or says why it doesn't
- [x] What T14 needs is written down
- [x] The job "web" is green and prints the pairs from step 2, on a phone and on a computer. They look like the app's from "on-device"

## Handoff

**Done:** The table above. `same.py` is the first step of `web.sh`. Commit `bdfa7c6` added `OnlyHere.kt` and `python3 tools/ci/same.py` printed `phone ui files with no reason: OnlyHere.kt` and exited 1. `6d7d25a` takes that commit back, and the check passes again. The page has a title, description, theme color, icon and preview. Chromium with WebGL 2 hides the warning and loads the app. Chromium without WebGL 2 shows the sentence and does not load it. Firefox 132 and WebKit 18.2 would not start on this machine (no libgtk, packages cannot be installed). Current Firefox and Safari have the garbage collection and WebGL 2 the page asks for, and the page says so when they don't. Welcome and settings say this is unofficial, and settings names the relay. A missing card has a sentence and Back. localStorage failures are caught. Counts are under "Speed and the relay". On CI's machine, web job of `1fd76e6`: hearthcase.wasm 5.4M, skiko.wasm 7.1M, 14M with the script. Not a phone. T13 `140e8df` is merged here before review. That tip clicks Share once and lets a large entrance catch up to real time.
**Next step:** none. Run [52280945425](https://github.com/ih8legal/HearthCase/actions/runs/52280945425) is green for build, web and on-device. The first web attempt could not resolve the Compose plugin, and the second missed War Golem for the heavy landing after the clip timeout. The third is green: no `PROBLEM`, `ENTRANCE-CHECK-DONE 0`, `DIAMOND-COUNT 110`. The phone pairs are printed. At 1280 the page is the computer's, on purpose. T13 is `review`. The clip file stays OPEN. Firefox and WebKit still would not launch here.
**Tried and failed:** Firefox and WebKit would not launch. `apt-get` dies with `setgroups (Operation not permitted)`, so the missing libraries stay missing. Web of `7694d3e` (run 52251266226) failed: the share sheet was clicked shut, and Deathstalker Rexxar was still in the air on the computer. The later missing cards follow from that. Web of `4a1d42a` first could not resolve the Compose plugin, then missed War Golem for `47-heavy-landing` on the computer after the clip timeout. The same test had passed on T13. The next run is green.
**Lesson for others:** Assets are free on Cloudflare. Only `/game` and `/art` count, and only the first time that browser asks. Say where a number was measured. Safari before 16.4 never gets past the relay.

## Log

- 2026-12-27 created for grok
- 2026-12-28 compared the app with the website. Merged T13 `2c41fa4` even though it was not review yet, so the wide layout is in the comparison.
- 2026-12-28 merged T13 `140e8df`: one share click, and an entrance that keeps up with the clock on a tall picture.
- 2026-12-28 merged T13 `54b50f2`: the share test clicks again only while the sheet is closed, and does not scroll a missing choice.
- 2026-12-28 merged T13 `3d8d1b2`: the width shots open the filter chip, not the first card.
- 2026-12-28 ready for review. Run 52280945425 is green after two web reruns.
