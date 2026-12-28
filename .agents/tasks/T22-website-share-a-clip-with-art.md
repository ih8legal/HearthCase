---
id: T22
title: "Website: share a clip with art"
agent: grok
status: working
---

# T22: Website: share a clip with art

## What and why

In the app, a sound can be shared as a sound file or as a "Clip with art", a short video that plays in the chat. The website only has the sound file. `ShareService.supportsClip` is there already and says no.

## Before you start

`.agents/WEBSITE.md` on the branch `task/T11-the-app-in-a-browser` says how this goes on without anybody merging in between, and it goes first. Check that T21 has `status: review`, then merge its branch into this one once: `git merge origin/task/T21-website-own-entrances-of-minions-and-her`. That also brings `main` as far as it is needed. `.agents/setup.sh` gets a fresh machine ready, and `source .agents/env.sh` comes after it. Read the lessons in `.agents/PLAN.md`, the "Traps" and "Good to know" in T11's brief, and `app/src/main/kotlin/io/github/ih8legal/hearthsounds/share/`.

## Steps

1. **The picture**: `share/ClipPicture.kt` paints the card's art, its name, the sound's name and its waveform, 720 by 720 pixels, with Android's `Canvas`. Move what is the same for both to `shared`, so that both clips look alike.
2. **The video**: the app makes an MP4 with H.264 and AAC, which every chat can play. In the browser, WebCodecs (`VideoEncoder`, `AudioEncoder`) can make both where the browser has them, and they still have to be put into an MP4 file. If you need a library for that, take a small one whose license allows it, and name it in the README. `MediaRecorder` is the second choice: it needs as long as the sound lasts, and in some browsers it only makes WebM.
3. **Ask the browser** what it can do (`isConfigSupported`, `isTypeSupported`), and only offer the clip if it can make one that chats can play. Otherwise the sheet looks as it does now.
4. **Share or save** as with the sound file: `navigator.share` with a file where it exists, and a download everywhere else.
5. **A test in CI** that makes a clip, checks with `ffprobe` that it has a picture of 720 by 720 pixels and a sound that is as long as the original, and prints one picture of it.

## Traps

- `navigator.share` has to be called soon after a tap. If making the clip takes too long, the browser refuses. Then show a button "Share" once it is ready.
- Very short sounds get a clip of a least length (`SHORTEST_CLIP_MS` in `share/Exporter.kt`).
- Chromium from Playwright may not have H.264 or AAC. Say under "Handoff" what CI could try and what it couldn't.
- The clip only has what the app's has, nothing more.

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
- [ ] "Clip with art" is offered where the browser can make one, and the file plays in common chat apps' formats (MP4, H.264, AAC)
- [ ] The clip looks like the app's
- [ ] Browsers that can't do it don't offer it, and nothing breaks there
- [ ] The job "web" is green and prints `7-share` with the clip in it, and a picture from the clip, on a phone and on a computer. They look like the app's from "on-device"

## Handoff

**Done:** T21's tip `1fd76e6` is merged. The clip's places (720, the shade, the two names, the bars) are in shared, and the phone still paints them with its canvas. The website draws the same places, encodes H.264 in the browser, and puts it in an MP4 with AAC. If the browser has no AAC encoder, it uses FFmpeg's AAC-LC encoder in `aac.wasm.js` (LGPL-2.1, named in the README). "Clip with art" is offered only when H.264 can be made. A tap that is too old to share shows a Share button once the file is ready. CI opens Sea Giant, prints `7-share` and one frame from the clip, and checks the file with ffprobe. A missed click is tried again only while the sheet is closed, and a missing choice is not scrolled into view.
**Next step:** Look at build, web and on-device of this tip. `1ecf743` opened the sheet (`7-share` shows Clip with art) but the download never came: no `CLIP-MADE` within 90s. The picture is handed over in pieces now, and the encoder lets its queue drain. The test hides `navigator.share` so CI gets a download instead of a picker that never closes.
**Tried and failed:** `b3db05c` web failed with `Clip with art was not offered`. `9d505b4` clicked Share on every wait, so the sheet closed. `053ae32` clicked once and then waited on a choice that was not in the page. Deathstalker Rexxar was still coming in after 20s on the computer; the website now catches the entrance clock up to real time.
**Lesson for others:** Playwright's Chromium encodes H.264 and not AAC, so the page carries its own AAC encoder for that case. The letters use the browser's sans-serif at the phone's sizes and baselines, so they are not the same pixels. The places, the shade and the bars are the same numbers. A link does not matter here. A very short sound still makes a clip of at least half a second, and the sound in it is the original length. `scrollIntoViewIfNeeded` on a locator that matches nothing waits the action timeout. Do not call it to see whether a choice exists. `isVisible` does not wait.

## Log

- 2026-12-27 created for grok
- 2026-12-28 the website makes an MP4 clip. AAC comes from the browser, or from FFmpeg's encoder when it has none
- 2026-12-28 the share test no longer waits out the action timeout for a choice that is not there, and a slow entrance frame catches up to the clock
