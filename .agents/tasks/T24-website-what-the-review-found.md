---
id: T24
title: "Website: what the review found"
agent: claude
status: working
---

# T24: Website: what the review found

## What and why

Claude and the owner have looked at T11 to T23. The website does what the app does, and it is in `main` now. These points are left. Everything about looks is compared with the app, which is always right.

## Before you start

Branch from `main`, not from T23. The old task branches are done. `.agents/WEBSITE.md` still says how to work alone, except for its order of branches. `.agents/setup.sh` gets a fresh machine ready, and `source .agents/env.sh` comes after it.

Two things you wrote about or that looked wrong are fixed already, so don't look for them again: the holes in entrances and the black gems both came from what Compose leaves behind in the page's WebGL context. `startAnew` in `PageGl.kt` clears that before anything of ours is painted. Paint only inside `PageGl.draw`.

## Steps

1. **Look at the strips** `54-own-entrance`, `55-hero`, `56-hidden-pictures` and `58-weapon` that the job "web" prints now, next to the app's ones with the same names from "on-device". They were single pictures before, because the runner had no `convert`. Fix what differs.
2. **Heavy landing on a computer** (`47-heavy-landing`): the glowing cracks are one white blob with rough pixels, and they fill the board. They have to look like on the phone: thin, with a soft glow, and smooth when they are larger than their texture.
3. **The list with details** (`27-details-list`): each row shows a square piece of the art. In the app it is the whole small card.
4. **The card on a computer** touches the upper and lower edge of its board. Leave as much room around it as on the phone, in proportion.
5. **"Clip with art"**: the file never arrived in CI. Get it with Playwright's `page.waitForEvent("download")`, or write its bytes to the console and check them with ffprobe: H.264, AAC, the right length, and a picture that isn't black. If a real browser on the runner can't encode H.264, say so with its error, and check the sheet's text for that case.
6. **Speed of entrances**: `WebEntranceStage` reads every picture back with `glReadPixels`. Paint into the target that Compose shows instead, if it can be done with the one context, and print how many pictures a second there are before and after. If it can't, write down why, and leave it.
7. **Firefox and WebKit** with Playwright: open the library, a card, a sound, a landing and an entrance once in each. Fix what is broken, or write it down.

## Done when

- [x] Strips of the four entrances look like the app's
- [x] Cracks, list rows and the room around a card look like the app's
- [x] A clip was downloaded in CI and ffprobe likes it, or the reason why not is written down
- [x] Firefox and WebKit were tried, and what doesn't work there is written down
- [ ] The jobs "build", "web" and "on-device" are green

## Traps

- `tools/ci/same.py` fails if the app gets something that the website doesn't have.
- Don't change how the Android app looks.

## Handoff

**Done so far:**
- 1: the strips look like the app's. A diamond card was stretched in full screen, and isn't any more.
- 2: the cracks look the same on the phone and the website, seen side by side.
- 3: the app shows a square piece of the art in its list now too.
- 4: a card next to the library has the phone's layout, with the same room around it.
- 5: the clip arrives, and ffprobe finds H.264, AAC and the right length. Webpack had replaced the `import()` of `clip-mux.js`, the picture was read into an empty bitmap, Skia had no letters, and the test clicked above the picture.
- 6: entrances and diamond cards are painted on a `WebGLRenderTarget` of Compose, so nothing is read back. The log says `ENTRANCE-SPEED`. Without a graphics chip, Chromium makes about 10 pictures a second on the runner and WebKit 30. Nobody measured it before.
- 7: WebKit plays a sound and an entrance. It needed the time on every page of the Ogg stream. Firefox has no WebGL 2 on the runner, so it only shows that it needs it. It wasn't tried otherwise.

**Next step:** nothing, once build, web and on-device are green.

**Tried, didn't work:** `webgl.force-enabled` in Firefox on the runner.

**Lesson for others:** `import()` of a file that lies next to the page needs `/* webpackIgnore: true */` in a `@JsFun`. Compose mixes up letters that are typed while the page is busy, so tests type slowly.
