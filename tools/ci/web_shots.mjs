/** Full browser screenshot and interaction matrix. Used by web.sh in CI. */
import { createRequire } from "node:module";

const { chromium } = createRequire(process.env.PLAYWRIGHT + "/")("playwright");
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

async function write(page, text) {
  await page.keyboard.type(text, { delay: 20 });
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

async function openPage(context, name) {
  const page = await context.newPage();
  page.on("pageerror", (e) => { problems++; console.log(`ERROR on ${name}: ${e}`); });
  page.on("console", (m) => { if (["error", "warning"].includes(m.type())) console.log(`${name} says: ${m.text()}`); });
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
  if (!drawn) {
    problems++;
    console.log(`Nothing was drawn on ${name}: ${await page.content()}`);
  }
  await page.waitForTimeout(2500);
  return page;
}

async function pressNamed(page, label) {
  if (await press(page, page.getByRole("button", { name: label }))) return true;
  if (await press(page, page.getByRole("radio", { name: label }))) return true;
  return press(page, page.getByText(label));
}

/** Clears the search and opens one card. The phone's page throws if the field is selected and then typed over. */
async function openNamedCard(page, label) {
  const search = page.getByRole("textbox");
  if (!(await press(page, search))) return false;
  await press(page, page.getByRole("button", { name: "Clear search" }));
  await press(page, search);
  await write(page, label);
  if (!(await press(page, tagged(page, "card-tile").filter({ hasText: label })))) return false;
  await page.waitForTimeout(1500);
  return isAtCard(page, true);
}

/** The pictures the app names the same way. Phone and computer, in the light theme. */
async function detailsShots(page, name) {
  if (await isAtCard(page, true)) await page.goBack().catch(() => null);
  await page.waitForTimeout(600);
  if (!(await pressNamed(page, "Settings"))) {
    fail(`Settings was not found on ${name}`);
    return;
  }
  await page.waitForTimeout(400);
  if (!(await pressNamed(page, "All the details"))) fail(`Could not choose all the details on ${name}`);
  await page.waitForTimeout(500);
  print(`${name}-25-settings`, await page.screenshot({ type: "jpeg", quality: 60 }));
  await pressNamed(page, "Back");
  await page.waitForTimeout(400);
  await pressNamed(page, "Switch to list view");
  await page.waitForTimeout(300);
  const search = page.getByRole("textbox");
  if (await press(page, search)) {
    await press(page, page.getByRole("button", { name: "Clear search" }));
    await press(page, search);
    await write(page, "Dark Deacon");
    print(`${name}-27-details-list`, await page.screenshot({ type: "jpeg", quality: 60 }));
  }
  if (await openNamedCard(page, "Dark Deacon")) {
    await page.waitForTimeout(800);
    print(`${name}-31-normal-art`, await page.screenshot({ type: "jpeg", quality: 60 }));
    if (await pressNamed(page, "Signature art")) {
      await page
        .waitForFunction(() => document.getElementById("moving art"), null, { timeout: 45_000 })
        .catch(() => null);
      await page.waitForTimeout(600);
      if ((await tagged(page, "moving art").count()) === 0) fail(`Signature art did not start moving on ${name}`);
      print(`${name}-32-signature-art`, await page.screenshot({ type: "jpeg", quality: 60 }));
    } else {
      fail(`Signature art was not offered on ${name}`);
    }
    await pressNamed(page, "Back");
  } else {
    fail(`Dark Deacon was not found on ${name}`);
  }
  if (await openNamedCard(page, "Ritual of Excess")) {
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
    await page.waitForTimeout(800);
    print(`${name}-33-hero-card`, await page.screenshot({ type: "jpeg", quality: 60 }));
    await pressNamed(page, "Back");
  } else {
    fail(`Deathstalker Rexxar was not found on ${name}`);
  }
  if (await openNamedCard(page, "Magni Bronzebeard")) {
    await page.waitForTimeout(800);
    print(`${name}-38-hero-skin`, await page.screenshot({ type: "jpeg", quality: 60 }));
  } else {
    fail(`Magni Bronzebeard was not found on ${name}`);
  }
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

  await press(page, page.getByRole("button", { name: "Clear search" }));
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

  // The sounds are below the art, which fills a computer's screen.
  await page.mouse.move(options.viewport.width / 2, options.viewport.height / 2);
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
  await context.close();
}
await browser.close();
process.exit(problems ? 1 : 0);
