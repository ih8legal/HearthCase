---
id: T23
title: "Website: compare it with the app and get it ready to publish"
agent: grok
status: ready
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

## Done when

- [ ] The Android app does everything that it did before: "build" and "on-device" are green, and their screenshots look the same
- [ ] The table is there, and everything in the app is on the website or has a reason
- [ ] CI fails when somebody adds a screen or a setting to only one of them. Show that once with a commit that you take back again
- [ ] The numbers from steps 4 and 5 are under "Handoff", with how many visitors a day they allow
- [ ] It works in current versions of Chrome, Firefox and Safari's engine, or says why it doesn't
- [ ] What T14 needs is written down
- [ ] The job "web" is green and prints the pairs from step 2, on a phone and on a computer. They look like the app's from "on-device"

## Handoff

**Done:** nothing yet
**Next step:** when T13 has `status: review`, merge its branch and start with step 1
**Tried and failed:** nothing
**Lesson for others:** none

## Log

- 2026-12-27 created for grok
