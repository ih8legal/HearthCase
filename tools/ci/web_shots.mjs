/** Full browser screenshot and interaction matrix. Used by web.sh in CI. */
import { execFileSync } from "node:child_process";
import { mkdtempSync, readFileSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { createRequire } from "node:module";

const { chromium, firefox, webkit } = createRequire(process.env.PLAYWRIGHT + "/")("playwright");
const address = process.argv[2];

function print(name, picture) {
  console.log(`SHOT-BEGIN ${name}`);
  console.log(picture.toString("base64").replace(/.{2000}/g, "$&\n"));
  console.log("SHOT-END");
}

/** A card with several sounds. */
const CARD = "War Golem";

/** Compose turns a `testTag` into an id on the website, also when there are several of them. */
const tagged = (page, tag) => page.locator(`[id="${tag}"]`);

/** Clicks where something is, like a person does. The page's canvas doesn't notice a click on what only screen readers get. */
async function press(page, what) {
  const box = await what.first().boundingBox({ timeout: 10_000 }).catch(() => null);
  if (!box) return false;
  await page.mouse.click(box.x + box.width / 2, box.y + box.height / 2);
  await page.waitForTimeout(500);
  return true;
}

/** The button moves while a card opens next to the library, so the first click can miss it. */
async function clearSearch(page) {
  const button = page.getByRole("button", { name: "Clear search" });
  // The library may still be on its way back.
  await button.first().waitFor({ timeout: 10_000 }).catch(() => null);
  for (let i = 0; i < 4 && (await button.count()) > 0; i++) {
    await press(page, button);
    await page.waitForTimeout(500);
  }
}

async function write(page, text) {
  // Compose mixes letters up that come while it is busy. This is as fast as people type.
  await page.keyboard.type(text, { delay: 80 });
  await page.waitForTimeout(1500);
}

async function isAtCard(page, wanted) {
  return page
    .waitForFunction((there) => location.hash.startsWith("#card/") === there, wanted, { timeout: 10_000 })
    .then(() => true)
    .catch(() => false);
}

/** What screen readers get, to see in the log why something wasn't found. */
async function outline(page) {
  return page.evaluate(() => {
    const found = [];
    const walk = (root) => {
      for (const e of root.querySelectorAll("*")) {
        if (e.shadowRoot) walk(e.shadowRoot);
        const about = [...e.attributes].filter((a) => a.name !== "style").map((a) => `${a.name}="${a.value.slice(0, 40)}"`);
        const text = e.children.length ? "" : e.textContent.slice(0, 40);
        if (about.length || text) found.push(`  ${e.tagName.toLowerCase()} ${about.join(" ")} ${text}`);
      }
    };
    walk(document.body);
    return found.slice(0, 80).join("\n");
  });
}

const browser = await chromium.launch({ args: ["--use-angle=swiftshader", "--enable-unsafe-swiftshader"] });
let problems = 0;

function fail(why) {
  problems++;
  console.log(`PROBLEM: ${why}`);
}

const hasWebGl = (page) => page.evaluate(() => !!document.createElement("canvas").getContext("webgl2"));

async function openPage(context, name) {
  const page = await context.newPage();
  page.on("pageerror", (e) => { problems++; console.log(`ERROR on ${name}: ${e}`); });
  page.on("console", (m) => {
  const text = m.text();
  if (text.startsWith("DIAMOND-FAIL") || text.startsWith("ENTRANCE-FAIL") || text.startsWith("CLIP-FAIL") || text.startsWith("SOUND-FAIL")) problems++;
  if (["error", "warning"].includes(m.type()) || text.startsWith("Whole card") || text.startsWith("Golden frame") || text.startsWith("Diamond") || text.startsWith("DIAMOND-") || text.startsWith("ENTRANCE-") || text.startsWith("CLIP-") || text.startsWith("SOUND-")) {
    console.log(`${name} says: ${text}`);
  }
});
  const start = Date.now();
  page.on("response", (r) => {
    const path = new URL(r.url()).pathname;
    if (r.status() >= 400 || path.startsWith("/game/")) console.log(`${name}, ${Date.now() - start} ms: ${r.status()} for ${path}`);
  });
  // The page has only one thread. What keeps it busy also keeps it from doing what somebody taps.
  await page.addInitScript(() => {
    window.busy = [];
    new PerformanceObserver((list) => {
      for (const one of list.getEntries()) window.busy.push(`${Math.round(one.duration)} ms at ${Math.round(one.startTime)}`);
    }).observe({ type: "longtask", buffered: true });
  });
  await page.goto(address);
  const drawn = await page.waitForFunction(
    () => {
      const inside = (root) => [...root.querySelectorAll("*")].some((e) =>
        e.matches("canvas") || (e.shadowRoot && inside(e.shadowRoot)),
      );
      return inside(document);
    },
    null,
    { timeout: 60_000 },
  ).catch(() => null);
  // Without WebGL 2 the page only says that it needs that.
  if (!drawn && (await hasWebGl(page))) {
    problems++;
    console.log(`Nothing was drawn on ${name}: ${await page.content()}`);
  }
  await page.waitForTimeout(2500);
  return page;
}

async function pressNamed(page, label) {
  // On a computer, a card is next to the library and gets closed.
  if (label === "Back" && (await tagged(page, "open card").count()) > 0) label = "Close";
  if (await press(page, page.getByRole("button", { name: label }))) return true;
  if (await press(page, page.getByRole("radio", { name: label }))) return true;
  return press(page, page.getByText(label));
}

/** The button moves while a card next to the library closes, so the first click can miss it. */
async function openSettings(page) {
  for (let i = 0; i < 3; i++) {
    await pressNamed(page, "Settings");
    if (await page.getByText("All the details").first().waitFor({ timeout: 3_000 }).then(() => true, () => false)) return true;
  }
  return false;
}

/** A chip can be partly off the page. Its words still count when enough of them can be pressed. */
async function chipBox(page, label) {
  const box = await page.getByText(label, { exact: true }).first().boundingBox({ timeout: 1_000 }).catch(() => null);
  const view = page.viewportSize();
  if (!box || !view) return null;
  const left = Math.max(box.x, 4);
  const right = Math.min(box.x + box.width, view.width - 4);
  const top = Math.max(box.y, 4);
  const bottom = Math.min(box.y + box.height, view.height - 4);
  if (right - left < 20 || bottom - top < 12) return null;
  return { x: (left + right) / 2, y: (top + bottom) / 2 };
}

async function pressChip(page, label) {
  const node = page.getByText(label, { exact: true });
  if ((await node.count()) === 0) return false;
  const at = await chipBox(page, label);
  if (!at) return false;
  await page.mouse.click(at.x, at.y);
  await page.waitForTimeout(500);
  return true;
}

/** Moves the card's page up. Signature art can be exactly as tall as a computer, so the chips start just below it. */
async function scrollCard(page) {
  const view = page.viewportSize();
  // Same place and gesture as the scroll that reaches the sounds. A drag would also be a click on the picture.
  await page.mouse.move(overCard(page), view.height / 2);
  await page.mouse.wheel(0, 700);
  await page.waitForTimeout(300);
}

async function backToWholeCard(page) {
  for (let i = 0; i < 8; i++) {
    if ((await tagged(page, "whole card").count()) > 0) return true;
    if (await pressChip(page, "Card")) {
      await page.waitForTimeout(400);
      continue;
    }
    // Golden card is still on the signature page, and choosing it scrolls Card back.
    if (await pressChip(page, "Golden card")) {
      await page.waitForTimeout(700);
      continue;
    }
    await scrollCard(page);
  }
  return (await tagged(page, "whole card").count()) > 0;
}

/** Clears the search and opens one card. The phone's page throws if the field is selected and then typed over. */
async function openNamedCard(page, label) {
  const search = page.getByRole("textbox");
  const tile = tagged(page, "card-tile").filter({ hasText: label });
  const opened = async () => {
    if (!(await press(page, search))) return false;
    await clearSearch(page);
    await press(page, search);
    await write(page, label);
    return (await press(page, tile)) && (await isAtCard(page, true));
  };
  if (!(await opened())) {
    // Where the browser thinks that something is follows a moment later, so a click can miss a card that is just moving.
    console.log(`${label} did not open the first time, with ${await tile.count()} of it there`);
    if (!(await opened())) return false;
  }
  // A card may still be in the air. The pictures after this one want it on its page.
  if (!(await waitSettled(page))) fail(`The card stayed in the air on the way to ${label}`);
  return true;
}

async function waitForTag(page, tag, ms = 180_000) {
  return tagged(page, tag)
    .first()
    .waitFor({ state: "attached", timeout: ms })
    .then(() => true)
    .catch(() => false);
}

/** The flight is over and the card has turned back, or it never left. */
async function waitSettled(page) {
  const start = Date.now();
  while (Date.now() - start < 45_000) {
    const flying = await tagged(page, "flying card").count();
    const settled = await tagged(page, "card settled").count();
    if (flying === 0 && settled > 0) return true;
    await page.waitForTimeout(80);
  }
  return false;
}

/** Clicks a card and does not wait, so the pictures can catch it in the air. */
async function clickCard(page, label) {
  const search = page.getByRole("textbox");
  if (!(await press(page, search))) return false;
  await clearSearch(page);
  await press(page, search);
  await write(page, label);
  const tile = tagged(page, "card-tile").filter({ hasText: label });
  const box = await tile.first().boundingBox({ timeout: 10_000 }).catch(() => null);
  if (!box) return false;
  await page.mouse.click(box.x + box.width / 2, box.y + Math.min(box.height / 2, 36));
  return true;
}

/** Several moments next to each other, like the app's film of a landing. */
function stripOf(frames) {
  const dir = mkdtempSync(join(tmpdir(), "land-"));
  const paths = frames.map((frame, i) => {
    const path = join(dir, `${i}.jpg`);
    writeFileSync(path, frame);
    return path;
  });
  const out = join(dir, "strip.jpg");
  try {
    execFileSync("convert", [...paths, "+append", "-quality", "60", out], { stdio: "ignore" });
    return readFileSync(out);
  } catch {
    return frames[Math.min(2, frames.length - 1)];
  }
}

const HEAVY = [160, 304, 528, 704, 1104, 1696, 2200];
const GLIDE = [120, 300, 600, 900, 1300];

async function pageThenStrip(page, name, label, shot, moments) {
  if (!(await openNamedCard(page, label))) {
    fail(`${label} was not found for ${shot} on ${name}`);
    return;
  }
  print(`${name}-${shot}-page`, await page.screenshot({ type: "jpeg", quality: 60 }));
  await pressNamed(page, "Back");
  await page.waitForTimeout(400);
  if (!(await clickCard(page, label))) {
    fail(`${label} could not be opened again for ${shot} on ${name}`);
    return;
  }
  const start = Date.now();
  const frames = [];
  for (const moment of moments) {
    const left = moment - (Date.now() - start);
    if (left > 30) await page.waitForTimeout(left);
    frames.push(await page.screenshot({ type: "jpeg", quality: 55 }));
  }
  print(`${name}-${shot}`, stripOf(frames));
  if (!(await waitSettled(page))) fail(`${label} did not settle after ${shot} on ${name}`);
  await pressNamed(page, "Back");
  await page.waitForTimeout(300);
}

/** A card is on the right of a computer's window, and everywhere on a phone. */
const overCard = (page) => page.viewportSize().width * (page.viewportSize().width > 1000 ? 0.85 : 0.5);

async function scrollToText(page, label) {
  for (let i = 0; i < 48; i++) {
    const found = page.getByText(label);
    if ((await found.count()) > 0) {
      await found.first().scrollIntoViewIfNeeded().catch(() => null);
      return true;
    }
    await page.mouse.move(overCard(page), page.viewportSize().height * 0.72);
    await page.mouse.wheel(0, 260);
    await page.waitForTimeout(180);
  }
  return false;
}

/** The pictures the app names the same way. Phone and computer, in the light theme. */
async function detailsShots(page, name) {
  if (await isAtCard(page, true)) await page.goBack().catch(() => null);
  await page.waitForTimeout(600);
  if (!(await openSettings(page))) {
    fail(`The settings did not open on ${name}`);
    return;
  }
  if (!(await pressNamed(page, "All the details"))) fail(`Could not choose all the details on ${name}`);
  await page.waitForTimeout(500);
  print(`${name}-25-settings`, await page.screenshot({ type: "jpeg", quality: 60 }));
  if (await scrollToText(page, "Play its entrance")) {
    print(`${name}-46-opening-a-card`, await page.screenshot({ type: "jpeg", quality: 60 }));
  } else {
    fail(`The entrance switch was not on the settings page on ${name}`);
  }
  await pressNamed(page, "Back");
  await page.waitForTimeout(400);
  await clearSearch(page);
  if (!(await waitForTag(page, "whole card"))) fail(`No whole card was painted on ${name}`);
  await page.waitForTimeout(800);
  print(`${name}-26-whole-cards`, await page.screenshot({ type: "jpeg", quality: 60 }));
  console.log(`${name} whole cards, busy: ${(await page.evaluate(() => window.busy)).slice(-8).join(", ")}`);
  await pressNamed(page, "Switch to list view");
  await page.waitForTimeout(300);
  const search = page.getByRole("textbox");
  if (await press(page, search)) {
    await clearSearch(page);
    await press(page, search);
    await write(page, "Dark Deacon");
    print(`${name}-27-details-list`, await page.screenshot({ type: "jpeg", quality: 60 }));
  }
  if (await openNamedCard(page, "Dark Deacon")) {
    if (!(await waitForTag(page, "whole card"))) fail(`Dark Deacon's card was not painted on ${name}`);
    print(`${name}-28-whole-card`, await page.screenshot({ type: "jpeg", quality: 60 }));
    if (await pressNamed(page, "Golden card")) {
      if (!(await waitForTag(page, "moving art"))) fail(`Golden card did not start moving on ${name}`);
      await page.waitForTimeout(600);
      print(`${name}-29-golden-card`, await page.screenshot({ type: "jpeg", quality: 60 }));
      if (await press(page, tagged(page, "picture"))) {
        await page.waitForFunction(() => location.hash.startsWith("#art/"), null, { timeout: 10_000 }).catch(() => null);
        if (!(await waitForTag(page, "moving art"))) fail(`The golden card did not keep moving in full screen on ${name}`);
        print(`${name}-30-golden-card-full-screen`, await page.screenshot({ type: "jpeg", quality: 60 }));
        await pressNamed(page, "Close");
      } else {
        fail(`The golden card could not be opened on ${name}`);
      }
    } else {
      fail(`Golden card was not offered on ${name}`);
    }
    if (!(await pressNamed(page, "Art"))) fail(`Art was not offered on ${name}`);
    await page.waitForTimeout(800);
    print(`${name}-31-normal-art`, await page.screenshot({ type: "jpeg", quality: 60 }));
    if (await pressNamed(page, "Signature art")) {
      await page.waitForTimeout(1500); // Golden art comes by on the way there, and that moves as well.
      await tagged(page, "moving art").first().waitFor({ state: "attached", timeout: 90_000 }).catch(() => null);
      await page.waitForTimeout(600);
      if ((await tagged(page, "moving art").count()) === 0) fail(`Signature art did not start moving on ${name}`);
      print(`${name}-32-signature-art`, await page.screenshot({ type: "jpeg", quality: 60 }));
    } else {
      fail(`Signature art was not offered on ${name}`);
    }
    if (await backToWholeCard(page)) {
      if (await press(page, tagged(page, "picture"))) {
        await page.waitForFunction(() => location.hash.startsWith("#art/"), null, { timeout: 10_000 }).catch(() => null);
        if (!(await waitForTag(page, "whole card"))) fail(`The card was not painted in full screen on ${name}`);
        print(`${name}-37-card-full-screen`, await page.screenshot({ type: "jpeg", quality: 60 }));
        await pressNamed(page, "Close");
      } else {
        fail(`The card could not be opened on ${name}`);
      }
    } else {
      const there = (await page.getByText("Card", { exact: true }).count()) > 0;
      fail(`The card was not shown again on ${name} (Card chip ${there ? "was off the page" : "was not there"})`);
    }
    await pressNamed(page, "Back");
  } else {
    fail(`Dark Deacon was not found on ${name}`);
  }
  if (await openNamedCard(page, "Ritual of Excess")) {
    if (!(await pressNamed(page, "Art"))) fail(`Art was not offered for Ritual of Excess on ${name}`);
    if (await press(page, tagged(page, "picture"))) {
      await page.waitForFunction(() => location.hash.startsWith("#art/"), null, { timeout: 10_000 }).catch(() => null);
      await page.waitForTimeout(800);
      print(`${name}-9-art`, await page.screenshot({ type: "jpeg", quality: 60 }));
      await pressNamed(page, "Close");
    } else {
      fail(`The picture could not be opened on ${name}`);
    }
    await pressNamed(page, "Back");
  } else {
    fail(`Ritual of Excess was not found on ${name}`);
  }
  if (await openNamedCard(page, "Deathstalker Rexxar")) {
    if (!(await waitForTag(page, "whole card"))) fail(`Deathstalker Rexxar's card was not painted on ${name}`);
    print(`${name}-33-hero-card`, await page.screenshot({ type: "jpeg", quality: 60 }));
    await pressNamed(page, "Back");
  } else {
    fail(`Deathstalker Rexxar was not found on ${name}`);
  }
  if (await openNamedCard(page, "Magni Bronzebeard")) {
    if (!(await waitForTag(page, "whole card"))) fail(`Magni Bronzebeard's card was not painted on ${name}`);
    print(`${name}-38-hero-skin`, await page.screenshot({ type: "jpeg", quality: 60 }));
    await pressNamed(page, "Back");
  } else {
    fail(`Magni Bronzebeard was not found on ${name}`);
  }
  if (await openNamedCard(page, "Illidan Stormrage")) {
    if (!(await scrollToText(page, "Start against Jaraxxus"))) fail(`Illidan's line about another hero was not found on ${name}`);
    await page.waitForTimeout(400);
    print(`${name}-14-hero-against-others`, await page.screenshot({ type: "jpeg", quality: 60 }));
    await pressNamed(page, "Back");
  } else {
    fail(`Illidan Stormrage was not found on ${name}`);
  }
  await shareShot(page, name);
  // Back while a card is in the air, then the strips. The library click is what lets a sound play.
  if (await clickCard(page, "War Golem")) {
    await page.waitForTimeout(180);
    await page.goBack().catch(() => null);
    if (!(await isAtCard(page, false))) fail(`Back during the flight did not leave the card on ${name}`);
    // The address can come back before the page follows. Wait until the library is the thing on screen.
    const library = await page
      .getByRole("textbox")
      .waitFor({ state: "visible", timeout: 8_000 })
      .then(() => true)
      .catch(() => false);
    if (!library) fail(`The library was not shown after backing out of a flight on ${name}`);
    await page.waitForTimeout(300);
  } else {
    fail(`War Golem could not be opened to try the back button on ${name}`);
  }
  await pageThenStrip(page, name, "War Golem", "47-heavy-landing", HEAVY);
  await pageThenStrip(page, name, "Leper Gnome", "48-light-landing", HEAVY);
  await pageThenStrip(page, name, "Fireball", "50-spell", GLIDE);
  await pageThenStrip(page, name, "Forge of Origination", "57-location", HEAVY);
  await pageThenStrip(page, name, "Fiery War Axe", "58-weapon", HEAVY);
  await linesShot(page, name);
  await entranceStrip(page, name, "King Plush", "54-own-entrance");
  await entranceStrip(page, name, "Lord Jaraxxus", "55-hero");
  await entranceStrip(page, name, "Ragnaros", "56-hidden-pictures");
  await entranceStrip(page, name, "Blade of The Black Empire", "60-weapon-entrance");
  await diamondShots(page, name);
  if (name === "web-computer-light") {
    await besideCheck(page, name);
    await diamondCheck(page, name);
    await entranceCheck(page, name);
  }
}

/** The words belong to the whole choice, with its picture. */
async function pressClip(page) {
  const box = await page.getByText("Clip with art").first().boundingBox({ timeout: 5_000 }).catch(() => null);
  if (!box) return false;
  await page.mouse.click(box.x + box.width / 2, box.y + Math.min(70, box.height / 2));
  await page.waitForTimeout(500);
  return true;
}

/** What heroes say can be searched as well. */
async function linesShot(page, name) {
  if (await isAtCard(page, true)) await page.goBack().catch(() => null);
  await page.waitForTimeout(400);
  await clearSearch(page);
  await press(page, page.getByRole("textbox"));
  await write(page, "dragon");
  const lines = page.getByText(/^[\d,]+ lines$/);
  await lines.first().waitFor({ timeout: 30_000 }).catch(() => null);
  if (!(await press(page, lines)) || !(await waitForTag(page, "line-row", 10_000))) {
    fail(`No lines with a dragon were found on ${name}`);
    return;
  }
  await page.waitForTimeout(1500);
  print(`${name}-62-lines`, await page.screenshot({ type: "jpeg", quality: 60 }));
  await clearSearch(page);
}

/** The share sheet, then one picture from the clip it made. */
async function shareShot(page, name) {
  if (await isAtCard(page, true)) await page.goBack().catch(() => null);
  await page.waitForTimeout(400);
  if (!(await openNamedCard(page, "Sea Giant"))) {
    fail(`Sea Giant was not found for the clip on ${name}`);
    return;
  }
  const share = page.getByRole("button", { name: "Share Play" });
  const there = await share.first().waitFor({ state: "visible", timeout: 30_000 }).then(() => true).catch(() => false);
  if (!there) {
    fail(`Share was not offered for Sea Giant on ${name}`);
    await pressNamed(page, "Back");
    return;
  }
  // The sound enables the button, and on a tall card the button starts below the picture.
  // Click only while the sheet is closed. A second click lands on the sheet and closes it.
  // Do not scroll a choice that is not there yet: that waits the full action timeout.
  await share.first().scrollIntoViewIfNeeded().catch(() => null);
  const clip = page.getByText("Clip with art");
  const soundFile = page.getByText("Sound file");
  for (let i = 0; i < 20 && !(await share.first().isEnabled().catch(() => false)); i++) await page.waitForTimeout(400);
  // The page may still be on its way to the button, and then a click misses it.
  for (let i = 0; i < 2 && !(await soundFile.first().isVisible().catch(() => false)); i++) {
    await page.waitForTimeout(800);
    const box = await share.first().boundingBox().catch(() => null);
    if (!box) break;
    // The name can sit on a wide row. The icon is the small control at its end.
    const x = box.width > 72 ? box.x + box.width - 22 : box.x + box.width / 2;
    await page.mouse.click(x, box.y + box.height / 2);
    await soundFile.first().waitFor({ state: "visible", timeout: 10_000 }).catch(() => null);
  }
  const offered = await clip.first().waitFor({ state: "visible", timeout: 3_000 }).then(() => true).catch(() => false);
  const said = await page.getByText(/seconds/).first().textContent().catch(() => "");
  await page.waitForTimeout(300);
  print(`${name}-7-share`, await page.screenshot({ type: "jpeg", quality: 60 }));
  if (!offered) {
    fail(`Clip with art was not offered on ${name}`);
    await page.keyboard.press("Escape").catch(() => null);
    await pressNamed(page, "Back");
    return;
  }
  const download = page.waitForEvent("download", { timeout: 90_000 });
  // This Chromium may accept a share and then never close the picker, so no file arrives.
  await page.evaluate(() => {
    const hide = (name) => {
      try {
        Object.defineProperty(Navigator.prototype, name, { configurable: true, value: undefined });
      } catch (e) {}
    };
    hide("share");
    hide("canShare");
  }).catch(() => null);
  if (!(await pressClip(page))) {
    fail(`Clip with art could not be pressed on ${name}`);
    await page.keyboard.press("Escape").catch(() => null);
    await pressNamed(page, "Back");
    return;
  }
  let file;
  try {
    const got = await download;
    const dir = mkdtempSync(join(tmpdir(), "clip-"));
    file = join(dir, "clip.mp4");
    await got.saveAs(file);
  } catch (error) {
    fail(`The clip never arrived on ${name}: ${error}`);
    await page.keyboard.press("Escape").catch(() => null);
    await page.waitForTimeout(400);
    if (await isAtCard(page, true)) await pressNamed(page, "Back");
    await page.getByRole("textbox").waitFor({ state: "visible", timeout: 8_000 }).catch(() => null);
    return;
  }
  let probe;
  try {
    probe = execFileSync("ffprobe", ["-v", "error", "-show_entries", "stream=codec_name,width,height,duration,codec_type", "-of", "json", file], { encoding: "utf8" });
  } catch (error) {
    fail(`ffprobe could not read the clip on ${name}: ${error.stderr || error.message}`);
    return;
  }
  console.log(`CLIP ${name} ${probe.replace(/\s+/g, " ")}`);
  const info = JSON.parse(probe);
  const video = (info.streams || []).find((stream) => stream.codec_type === "video");
  const audio = (info.streams || []).find((stream) => stream.codec_type === "audio");
  if (!video || video.codec_name !== "h264" || Number(video.width) !== 720 || Number(video.height) !== 720) {
    fail(`The clip's picture is not 720 by 720 H.264 on ${name}`);
  }
  if (!audio || audio.codec_name !== "aac") fail(`The clip's sound is not AAC on ${name}`);
  const heard = Number(audio && audio.duration);
  const wanted = Number((String(said).match(/([\d.]+)\s*seconds/) || [])[1]);
  if (!Number.isFinite(heard) || (Number.isFinite(wanted) && Math.abs(heard - wanted) > 0.35)) {
    fail(`The clip's sound is ${heard}s and the sheet said "${said}" on ${name}`);
  }
  const png = join(tmpdir(), `clip-${name}.png`);
  execFileSync("ffmpeg", ["-loglevel", "error", "-y", "-i", file, "-frames:v", "1", png]);
  print(`${name}-7-clip`, readFileSync(png));
  await page.keyboard.press("Escape").catch(() => null);
  await page.waitForTimeout(300);
  await pressNamed(page, "Back");
}

/** On a computer, the library stays next to a card, can be scrolled, and the next card takes the place of the first. */
async function besideCheck(page, name) {
  if (!(await openNamedCard(page, "Leper Gnome"))) return fail(`Leper Gnome was not found to be next to the library on ${name}`);
  const opened = await page.evaluate(() => location.hash);
  await clearSearch(page);
  await press(page, page.getByRole("textbox"));
  await write(page, "dragon");
  await page.waitForTimeout(800);
  if ((await page.evaluate(() => location.hash)) !== opened) fail(`A search changed the card next to it on ${name}`);
  print(`${name}-80-card-beside`, await page.screenshot({ type: "jpeg", quality: 60 }));
  const first = await page.evaluate(() => [location.hash, history.length]);
  const other = tagged(page, "card-tile").nth(1);
  if (!(await press(page, other))) return fail(`No other card could be picked next to an open one on ${name}`);
  await page.waitForTimeout(400);
  const second = await page.evaluate(() => [location.hash, history.length]);
  if (second[0] === first[0] || !second[0].startsWith("#card/")) fail(`Another card did not open on ${name}: ${second[0]}`);
  if (second[1] !== first[1]) fail(`Another card left the first one in the history on ${name}`);
  if (!(await waitSettled(page))) fail(`The second card did not settle on ${name}`);
  const before = await page.screenshot({ clip: { x: 100, y: 300, width: 500, height: 400 } });
  await page.mouse.move(400, 600);
  await page.mouse.wheel(0, 500);
  await page.waitForTimeout(500);
  if (before.equals(await page.screenshot({ clip: { x: 100, y: 300, width: 500, height: 400 } }))) {
    fail(`The library could not be scrolled next to a card on ${name}`);
  }
  if (!(await isAtCard(page, true))) fail(`Scrolling the library closed the card on ${name}`);
  print(`${name}-81-next-card-beside`, await page.screenshot({ type: "jpeg", quality: 60 }));
  await page.keyboard.press("Escape");
  if (!(await isAtCard(page, false))) fail(`Escape did not close the card on ${name}`);
  await page.waitForTimeout(500);
  print(`${name}-82-closed-again`, await page.screenshot({ type: "jpeg", quality: 60 }));
}

/** Whole cards on a dark page. The app's night screenshots use the same name. */
async function darkWholeShots(page, name) {
  if (await isAtCard(page, true)) await page.goBack().catch(() => null);
  await page.waitForTimeout(400);
  if (!(await openSettings(page))) {
    fail(`The settings did not open on ${name}`);
    return;
  }
  if (!(await pressNamed(page, "All the details"))) fail(`Could not choose all the details on ${name}`);
  await pressNamed(page, "Back");
  await clearSearch(page);
  if (!(await waitForTag(page, "whole card"))) fail(`No whole card was painted in the dark on ${name}`);
  print(`${name}-39-dark-whole-cards`, await page.screenshot({ type: "jpeg", quality: 60 }));
  await pressNamed(page, "Switch to list view");
  if (await openNamedCard(page, "Dark Deacon")) {
    if (!(await pressNamed(page, "Golden card"))) {
      fail(`Golden card was not offered in the dark on ${name}`);
      return;
    }
    if (!(await waitForTag(page, "moving art"))) fail(`The dark golden card did not start moving on ${name}`);
    print(`${name}-34-dark-golden-card`, await page.screenshot({ type: "jpeg", quality: 60 }));
  } else {
    fail(`Dark Deacon was not found in the dark on ${name}`);
  }
}

/** A diamond card moves between the two pictures of its frame. The computer then tries every one of them. */
async function diamondShots(page, name) {
  if (await isAtCard(page, true)) await page.goBack().catch(() => null);
  await page.waitForTimeout(400);
  if (!(await openNamedCard(page, "Ranger General Sylvanas"))) {
    fail(`Ranger General Sylvanas was not found on ${name}`);
    return;
  }
  if (!(await pressChip(page, "Diamond card"))) {
    await page.mouse.move(overCard(page), page.viewportSize().height * 0.7);
    await page.mouse.wheel(0, 320);
    await page.waitForTimeout(300);
    if (!(await pressChip(page, "Diamond card"))) {
      fail(`Diamond card was not offered on ${name}`);
      return;
    }
  }
  if (!(await waitForTag(page, "moving art", 180_000))) {
    fail(`The diamond card did not start on ${name}:\n${await outline(page)}`);
    return;
  }
  await page.waitForTimeout(500);
  print(`${name}-42-diamond-card`, await page.screenshot({ type: "jpeg", quality: 60 }));
  const first = await page.screenshot({ type: "jpeg", quality: 60 });
  await page.waitForTimeout(800);
  if (first.equals(await page.screenshot({ type: "jpeg", quality: 60 }))) fail(`The diamond card stood still on ${name}`);
  if (await press(page, tagged(page, "picture"))) {
    await page.waitForFunction(() => location.hash.startsWith("#art/"), null, { timeout: 10_000 }).catch(() => null);
    if (!(await waitForTag(page, "moving art", 60_000))) fail(`The diamond card did not keep moving in full screen on ${name}`);
    await page.waitForTimeout(400);
    print(`${name}-43-diamond-card-full-screen`, await page.screenshot({ type: "jpeg", quality: 60 }));
    const full = await page.screenshot({ type: "jpeg", quality: 60 });
    await page.waitForTimeout(800);
    if (full.equals(await page.screenshot({ type: "jpeg", quality: 60 }))) fail(`The diamond card stood still in full screen on ${name}`);
    await pressNamed(page, "Close");
  } else {
    fail(`The diamond card could not be opened on ${name}`);
  }
  await pressNamed(page, "Back");
}

/** Every diamond card, once. The page prints DIAMOND-FAIL for the ones that don't move. */
async function diamondCheck(page, name) {
  await page.evaluate(() => { location.hash = "#diamond-check"; });
  const done = await page
    .waitForFunction(() => document.documentElement.dataset.diamondCheck === "done", null, { timeout: 12 * 60_000 })
    .then(() => true)
    .catch(() => false);
  if (!done) fail(`Checking every diamond card did not finish on ${name}`);
}

/** Several moments of an entrance, from when it starts playing. */
async function entranceStrip(page, name, label, shot) {
  if (await isAtCard(page, true)) await page.goBack().catch(() => null);
  await page.waitForTimeout(400);
  if (!(await clickCard(page, label))) {
    fail(`${label} could not be opened for ${shot} on ${name}`);
    return;
  }
  const starts = () =>
    page
      .waitForFunction(() => document.documentElement.dataset.entrance === "playing", null, { timeout: 40_000 })
      .then(() => true)
      .catch(() => false);
  let started = await starts();
  if (!started) {
    // The first time, everything has to be loaded. If that takes too long, the card just stays. The next time it is there.
    console.log(`${label} was not loaded in time on ${name}`);
    await pressNamed(page, "Back");
    started = (await clickCard(page, label)) && (await starts());
  }
  if (!started) {
    fail(`${label} did not start its entrance on ${name}`);
    await pressNamed(page, "Back");
    return;
  }
  const moments = [200, 800, 1600, 2600, 3800, 5200];
  const start = Date.now();
  const frames = [];
  for (const moment of moments) {
    const left = moment - (Date.now() - start);
    if (left > 30) await page.waitForTimeout(left);
    frames.push(await page.screenshot({ type: "jpeg", quality: 55 }));
  }
  print(`${name}-${shot}`, stripOf(frames));
  if (!(await waitSettled(page))) fail(`${label} did not settle after ${shot} on ${name}`);
  await pressNamed(page, "Back");
  await page.waitForTimeout(300);
}

/** Every entrance's programs, once. The page prints ENTRANCE-FAIL for the ones that can't be made. */
async function entranceCheck(page, name) {
  await page.evaluate(() => { location.hash = "#entrance-check"; });
  const done = await page
    .waitForFunction(() => document.documentElement.dataset.entranceCheck === "done", null, { timeout: 12 * 60_000 })
    .then(() => true)
    .catch(() => false);
  if (!done) fail(`Checking every entrance did not finish on ${name}`);
}

const matrix = {
  "web-phone-light": { viewport: { width: 412, height: 915 }, isMobile: true, hasTouch: true, colorScheme: "light" },
  "web-phone-dark": { viewport: { width: 412, height: 915 }, isMobile: true, hasTouch: true, colorScheme: "dark" },
  "web-computer-light": { viewport: { width: 1280, height: 800 }, colorScheme: "light" },
  "web-computer-dark": { viewport: { width: 1280, height: 800 }, colorScheme: "dark" },
};

for (const [name, options] of Object.entries(matrix)) {
  const context = await browser.newContext(options);
  const page = await openPage(context, name);
  const artOnly = page.getByRole("button", { name: "Art only" });
  if ((await artOnly.count()) > 0) {
    print(`${name}-24-first-start`, await page.screenshot({ type: "jpeg", quality: 60 }));
    await press(page, artOnly);
  } else {
    fail(`The first question was not shown on ${name}`);
  }
  if (!(await page.title()).includes("HearthCase")) {
    problems++;
    console.log(`Unexpected page title on ${name}: ${await page.title()}`);
  }
  print(`${name}-library`, await page.screenshot({ type: "jpeg", quality: 60 }));

  await page.keyboard.press("Tab");
  const focus = await page.evaluate(() => document.activeElement && document.activeElement !== document.body);
  if (!focus) fail(`Keyboard focus did not move to an interactive control on ${name}.`);

  const search = page.getByRole("textbox");
  if (!(await press(page, search))) {
    fail(`The card search field was not found on ${name}:\n${await outline(page)}`);
    await context.close();
    continue;
  }
  await write(page, "zz-no-card-will-have-this-name-zz");
  const nothing = await page.screenshot({ type: "jpeg", quality: 60 });
  print(`${name}-no-results`, nothing);

  await clearSearch(page);
  await press(page, search);
  await write(page, CARD);
  if (nothing.equals(await page.screenshot({ type: "jpeg", quality: 60 }))) fail(`Typing in the search field changed nothing on ${name}.`);
  const tile = tagged(page, "card-tile").filter({ hasText: CARD });
  if (!(await press(page, tile))) {
    fail(`${CARD} was not found on ${name}:\n${await outline(page)}`);
    await context.close();
    continue;
  }
  if (!(await isAtCard(page, true))) fail(`A tap on ${CARD} did not open its page on ${name}.`);
  await page.waitForTimeout(4000);
  const quiet = await page.screenshot({ type: "jpeg", quality: 60 });
  print(`${name}-card-page`, quiet);

  // The sounds are below the art. On a computer, the card is on the right.
  await page.mouse.move(options.viewport.width * (options.isMobile ? 0.5 : 0.85), options.viewport.height / 2);
  await page.mouse.wheel(0, 500);
  await page.waitForTimeout(1000);
  const row = tagged(page, "sound-row");
  // It says how long a sound is once that is loaded.
  const loaded = await row.filter({ hasText: /[0-9]/ }).first().waitFor({ state: "attached", timeout: 30_000 }).then(() => true).catch(() => false);
  if (!loaded) fail(`No sound was loaded on ${name}:\n${await outline(page)}`);
  console.log(`${name} was busy for ${(await page.evaluate(() => window.busy)).join(", ")}`);
  // While a sound plays, its waveform fills up. So the page looks different from one moment to the next.
  if (await press(page, row)) {
    await page.waitForTimeout(700);
    const first = await page.screenshot({ type: "jpeg", quality: 60 });
    print(`${name}-sound-playing`, first);
    await page.waitForTimeout(500);
    if (first.equals(await page.screenshot({ type: "jpeg", quality: 60 }))) fail(`Nothing moves while a sound should play on ${name}.`);
  } else {
    fail(`No sound was found on the page of ${CARD} on ${name}:\n${await outline(page)}`);
  }

  await page.goBack().catch(() => null);
  if (!(await isAtCard(page, false))) fail(`The browser's back button did not leave the card on ${name}.`);
  await page.goForward().catch(() => null);
  if (!(await isAtCard(page, true))) fail(`The browser's forward button did not open the card again on ${name}.`);
  if (name.endsWith("-light")) await detailsShots(page, name);
  else await darkWholeShots(page, name);
  await context.close();
}

/** Library, filters, a card and settings at the widths the brief asks for. The 412 and 1280 shots stay as they are. */
const widths = { 390: 844, 800: 900, 1440: 900 };
for (const [width, height] of Object.entries(widths)) {
  for (const scheme of ["light", "dark"]) {
    const name = `web-${width}-${scheme}`;
    const context = await browser.newContext({
      viewport: { width: Number(width), height },
      isMobile: Number(width) <= 600,
      hasTouch: Number(width) <= 600,
      colorScheme: scheme,
    });
    const page = await openPage(context, name);
    const artOnly = page.getByRole("button", { name: "Art only" });
    if ((await artOnly.count()) > 0) await press(page, artOnly);
    else fail(`The first question was not shown on ${name}`);
    await page.waitForTimeout(500);
    print(`${name}-library`, await page.screenshot({ type: "jpeg", quality: 60 }));
    if (Number(width) > 1000) {
      print(`${name}-filters`, await page.screenshot({ type: "jpeg", quality: 60 }));
    } else if (await press(page, page.getByText("Mana", { exact: true }))) {
      // "Mana" without exact also matches the first card, "Costs 0 mana", and opens that instead of the filters.
      await page.waitForTimeout(400);
      print(`${name}-filters`, await page.screenshot({ type: "jpeg", quality: 60 }));
      await page.keyboard.press("Escape");
      // What screen readers get follows a moment later. Once the sheet is gone, the tab for the NPCs is where its button was.
      const closed = page.getByText("Mana cost", { exact: true }).first().waitFor({ state: "detached", timeout: 3000 });
      if (!(await closed.then(() => true, () => false))) {
        await press(page, page.getByRole("button", { name: /^Show / }));
        await page.waitForTimeout(300);
      }
    } else {
      fail(`Filters were not found on ${name}`);
    }
    if (await openNamedCard(page, CARD)) {
      await page.waitForTimeout(400);
      print(`${name}-card`, await page.screenshot({ type: "jpeg", quality: 60 }));
      await pressNamed(page, "Back");
      await page.waitForTimeout(300);
    } else {
      fail(`${CARD} was not opened on ${name}`);
    }
    if (await pressNamed(page, "Settings")) {
      await page.waitForTimeout(300);
      print(`${name}-settings`, await page.screenshot({ type: "jpeg", quality: 60 }));
    } else {
      fail(`Settings was not found on ${name}`);
    }
    await context.close();
  }
}

/** Hearts, a sound's menu, a board, and whether all of it is still there after the page was loaded again. */
async function favoritesShots(name, options) {
  const context = await browser.newContext(options);
  const page = await openPage(context, name);
  const shot = async (what) => print(`${name}-${what}`, await page.screenshot({ type: "jpeg", quality: 60 }));
  // A row with a sound has the names of its buttons in its own.
  const named = (role, label) => page.getByRole(role, { name: label, exact: true });
  const need = async (what, why) => {
    if (!(await press(page, what))) fail(`${why} was not found on ${name}:\n${await outline(page)}`);
  };
  await press(page, page.getByRole("button", { name: "Art only" }));
  if (!(await openNamedCard(page, CARD))) fail(`${CARD} was not opened on ${name} for the favorites`);
  await need(named("button", `Add ${CARD} to your favorites`), "The card's heart");
  await page.mouse.move(options.viewport.width * 0.85, options.viewport.height / 2);
  await page.mouse.wheel(0, 500);
  await page.waitForTimeout(1000);
  await need(named("button", "Add Play to your favorites"), "The heart of a sound");
  await need(named("button", "Add Attack to your favorites"), "The heart of another sound");
  await shot("hearts");
  await pressNamed(page, "Back");
  await need(named("tab", "Favorites"), "The way to the favorites");
  await page.waitForTimeout(3000);
  await shot("favorite-sounds");

  const pad = tagged(page, "pad");
  if (options.isMobile) {
    const box = await pad.first().boundingBox({ timeout: 10_000 }).catch(() => null);
    if (box) {
      await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
      await page.mouse.down();
      await page.waitForTimeout(900);
      await page.mouse.up();
      await page.waitForTimeout(800);
    } else {
      fail(`No pad was found on ${name}:\n${await outline(page)}`);
    }
  } else {
    await need(named("button", "Share, move and boards"), "The menu of a sound");
  }
  // What screen readers get follows a moment later.
  await named("button", "Remove from favorites").first().waitFor({ state: "attached", timeout: 10_000 }).catch(() => null);
  await shot("sound-menu");
  // The other one is behind the menu.
  await need(named("button", "New board").last(), "New board");
  await write(page, "Golems");
  await need(named("button", "Save"), "Save");
  await shot("board-in-menu");

  await page.reload();
  await tagged(page, "favorites").first().waitFor({ state: "attached", timeout: 60_000 }).catch(() => fail(`The favorites did not open again on ${name}`));
  await page.waitForTimeout(3000);
  if ((await pad.count()) !== 2) fail(`${await pad.count()} of 2 sounds are still favorites on ${name}`);
  await need(page.getByText("Golems", { exact: true }), "The new board");
  await page.waitForTimeout(500);
  if ((await pad.count()) !== 1) fail(`${await pad.count()} sounds instead of 1 are on the board on ${name}`);
  await need(pad, "The pad on the board");
  await page.waitForTimeout(500);
  await shot("board");
  await need(named("tab", "Cards 1"), "The favorite cards");
  await page.waitForTimeout(1500);
  await shot("favorite-cards");
  await context.close();
}
/** Checks and corrects what a computer wrote down. */
async function wordsShots(name, options) {
  const context = await browser.newContext(options);
  const page = await openPage(context, name);
  const shot = async (what) => print(`${name}-${what}`, await page.screenshot({ type: "jpeg", quality: 60 }));
  const need = async (what, why) => {
    if (!(await press(page, what))) fail(`${why} was not found on ${name}:\n${await outline(page)}`);
  };
  await press(page, page.getByRole("button", { name: "Art only" }));
  if (!(await openNamedCard(page, "Pandaren Importer"))) fail(`Pandaren Importer was not opened on ${name}`);
  await page.mouse.move(options.viewport.width * 0.85, options.viewport.height / 2);
  await page.mouse.wheel(0, 500);
  await page.waitForTimeout(1500);
  await shot("transcript-wrong");
  const row = tagged(page, "sound-row").filter({ hasText: "Attack" });
  const box = await row.first().boundingBox({ timeout: 10_000 }).catch(() => null);
  if (!box) {
    fail(`The attack was not found on ${name}:\n${await outline(page)}`);
  } else {
    await page.mouse.move(box.x + box.width / 3, box.y + box.height / 2);
    await page.mouse.down();
    await page.waitForTimeout(900);
    await page.mouse.up();
  }
  if (!(await waitForTag(page, "words-sheet", 10_000))) fail(`Holding a sound did nothing on ${name}:\n${await outline(page)}`);
  await page.waitForTimeout(1500);
  await shot("check-the-words");
  await need(page.getByRole("button", { name: "Fix the words", exact: true }), "Fix the words");
  await shot("fix-the-words");
  await need(page.getByRole("button", { name: "Save", exact: true }), "Save");
  const isKept = await page.evaluate(() => JSON.stringify(localStorage)).then((all) => all.includes("priceless"));
  if (!isKept) fail(`The words were not kept on ${name}`);
  await page.goto(`${page.url().split("#")[0]}#words`);
  await page.reload();
  if (!(await waitForTag(page, "line-to-check", 60_000))) fail(`There is no line to check on ${name}:\n${await outline(page)}`);
  await page.waitForTimeout(2000);
  await shot("help-with-the-words");
  await context.close();
}

/** What nobody can collect: the places, one of them, and a boss. A link to him works without the list of cards. */
async function npcShots(name, options) {
  const context = await browser.newContext(options);
  const page = await openPage(context, name);
  const shot = async (what) => print(`${name}-${what}`, await page.screenshot({ type: "jpeg", quality: 60 }));
  await press(page, page.getByRole("button", { name: "All the details" }));
  const need = async (what, why) => {
    if (!(await press(page, what))) fail(`${why} was not found on ${name}:\n${await outline(page)}`);
  };
  await need(page.getByRole("tab", { name: "NPCs", exact: true }), "The way to the NPCs");
  const place = page.getByText("Curse of Naxxramas");
  await place.first().waitFor({ state: "attached", timeout: 60_000 }).catch(() => null);
  await page.waitForTimeout(3000);
  await shot("places");
  await need(place, "Naxxramas");
  await page.waitForTimeout(6000);
  if (!page.url().includes("#npcs?page=NAXX")) fail(`The address of a place is ${page.url()} on ${name}`);
  await shot("place");
  await press(page, page.getByRole("textbox"));
  await write(page, "Maexxna");
  await page.waitForTimeout(2000);
  await need(page.getByRole("button", { name: "Maexxna" }), "Maexxna");
  if (!(await isAtCard(page, true))) fail(`Maexxna was not opened on ${name}`);
  await page.waitForTimeout(6000);
  await shot("boss");
  await page.reload();
  const again = await page.getByText("During the fight").or(page.getByText("Found in")).first().waitFor({ state: "attached", timeout: 60_000 }).then(() => true, () => false);
  if (!again) fail(`A link to Maexxna did not open on ${name}:\n${await outline(page)}`);
  // A boss and his weapon are on the opponent's side, and each leads to the other.
  await page.goto(`${page.url().split("#")[0]}#card/NAX9_01`);
  await page.reload();
  const weapon = tagged(page, "card-tile").filter({ hasText: "Runeblade" });
  const isThere = await weapon.first().waitFor({ state: "attached", timeout: 60_000 }).then(() => true, () => false);
  if (!isThere) fail(`Baron Rivendare has no weapon on ${name}:\n${await outline(page)}`);
  await page.waitForTimeout(5000);
  await shot("boss-on-his-side");
  if (await press(page, weapon)) {
    const isBack = await page.getByText("Belongs to").first().waitFor({ state: "attached", timeout: 30_000 }).then(() => true, () => false);
    if (!isBack || !page.url().includes("#card/NAX9_05")) fail(`His weapon was not opened on ${name}: ${page.url()}`);
    await page.waitForTimeout(6000);
    await shot("his-weapon");
  } else if (isThere) {
    fail(`His weapon could not be pressed on ${name}:\n${await outline(page)}`);
  }
  await context.close();
}
/** What somebody looked at last stays, unless a link asks for something else. */
async function addressCheck(name, options) {
  const context = await browser.newContext(options);
  const page = await openPage(context, name);
  await press(page, page.getByRole("button", { name: "Art only" }));
  if (!(await press(page, page.getByText("Name: A to Z", { exact: true })))) fail(`The order can't be chosen on ${name}`);
  await page.waitForTimeout(1500);
  for (const list of ["library", "npcs"]) {
    const wanted = list === "library" ? "#library?sort=NAME_UP" : "#npcs";
    await page.evaluate((hash) => { location.hash = hash; }, `#${list}`);
    await page.waitForTimeout(list === "npcs" ? 8000 : 1500);
    for (let i = 0; i < 6; i++) {
      const now = await page.evaluate(() => location.hash);
      if (now !== wanted) fail(`The address is ${now} instead of ${wanted} on ${name}`);
      await page.waitForTimeout(150);
    }
  }
  await page.evaluate(() => { location.hash = "#library?q=golem&sort=NAME_DOWN"; });
  await page.waitForTimeout(2000);
  const now = await page.evaluate(() => location.hash);
  if (now !== "#library?q=golem&sort=NAME_DOWN") fail(`A link became ${now} on ${name}`);
  if ((await page.getByRole("textbox").first().inputValue().catch(() => "")) !== "golem") print(`${name}-link`, await page.screenshot({ type: "jpeg", quality: 60 }));
  await context.close();
}
await addressCheck("web-address-computer", matrix["web-computer-light"]);
await npcShots("web-npcs-phone", matrix["web-phone-dark"]);
await npcShots("web-npcs-computer", matrix["web-computer-light"]);
await favoritesShots("web-favorites-phone", matrix["web-phone-dark"]);
await favoritesShots("web-favorites-computer", matrix["web-computer-light"]);
await wordsShots("web-words-phone", matrix["web-phone-dark"]);
await wordsShots("web-words-computer", matrix["web-computer-light"]);

await browser.close();

/** The same few steps in the other browsers. The engine of Safari has no graphics chip here, so it may be missing WebGL. */
async function otherBrowser(kind, name) {
  let other;
  try {
    other = await kind.launch(kind === firefox ? { firefoxUserPrefs: { "webgl.force-enabled": true, "webgl.disabled": false } } : {});
    const page = await openPage(await other.newContext({ viewport: { width: 1280, height: 800 } }), name);
    const shot = async (what) => print(`${name}-${what}`, await page.screenshot({ type: "jpeg", quality: 60 }));
    const webgl = await hasWebGl(page);
    console.log(`${name} has WebGL 2: ${webgl}`);
    if (!webgl) await shot("without-webgl");
    if (!webgl) return; // Then the page says so, and there is nothing else to see.
    if (!(await pressNamed(page, "All the details"))) fail(`The first question was not shown on ${name}`);
    if (!(await waitForTag(page, "whole card", 60_000))) fail(`No whole card was painted on ${name}`);
    await shot("library");
    await pressNamed(page, "Switch to list view");
    if (!(await openNamedCard(page, CARD))) {
      await shot("not-opened");
      return fail(`${CARD} was not opened on ${name}:\n${await outline(page)}`);
    }
    await shot("card");
    await page.mouse.move(overCard(page), 500);
    await page.mouse.wheel(0, 500);
    await page.waitForTimeout(1000);
    const row = tagged(page, "sound-row").filter({ hasText: /[0-9]/ });
    await row.first().waitFor({ state: "attached", timeout: 30_000 }).catch(() => null);
    if (await press(page, row)) {
      await page.waitForTimeout(700);
      await shot("sound-playing");
    } else {
      await shot("no-sound");
      fail(`No sound was loaded on ${name}`);
    }
    await pressNamed(page, "Back");
    await entranceStrip(page, name, "Lord Jaraxxus", "55-hero");
  } catch (error) {
    fail(`${name} stopped: ${error}`);
  } finally {
    await other?.close().catch(() => null);
  }
}
await otherBrowser(firefox, "web-firefox");
await otherBrowser(webkit, "web-webkit");

process.exit(problems ? 1 : 0);
