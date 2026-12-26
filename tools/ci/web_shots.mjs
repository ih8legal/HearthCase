/** Full browser screenshot and interaction matrix. Used by web.sh in CI. */
import { createRequire } from "node:module";

const { chromium } = createRequire(process.env.PLAYWRIGHT + "/")("playwright");
const address = process.argv[2];

function print(name, picture) {
  console.log(`SHOT-BEGIN ${name}`);
  console.log(picture.toString("base64").replace(/.{2000}/g, "$&\n"));
  console.log("SHOT-END");
}

const browser = await chromium.launch({ args: ["--use-angle=swiftshader", "--enable-unsafe-swiftshader"] });
let problems = 0;

async function openPage(context, name) {
  const page = await context.newPage();
  page.on("pageerror", (e) => { problems++; console.log(`ERROR on ${name}: ${e}`); });
  page.on("console", (m) => { if (m.type() === "error") console.log(`${name} says: ${m.text()}`); });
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

const matrix = {
  "web-phone-light": { viewport: { width: 412, height: 915 }, isMobile: true, hasTouch: true, colorScheme: "light" },
  "web-phone-dark": { viewport: { width: 412, height: 915 }, isMobile: true, hasTouch: true, colorScheme: "dark" },
  "web-computer-light": { viewport: { width: 1280, height: 800 }, colorScheme: "light" },
  "web-computer-dark": { viewport: { width: 1280, height: 800 }, colorScheme: "dark" },
};

for (const [name, options] of Object.entries(matrix)) {
  const context = await browser.newContext(options);
  const page = await openPage(context, name);
  if (!(await page.title()).includes("Hearthsounds")) {
    problems++;
    console.log(`Unexpected page title on ${name}: ${await page.title()}`);
  }
  print(`${name}-library`, await page.screenshot({ type: "jpeg", quality: 60 }));

  await page.keyboard.press("Tab");
  const focus = await page.evaluate(() => document.activeElement && document.activeElement !== document.body);
  if (!focus) {
    problems++;
    console.log(`Keyboard focus did not move to an interactive control on ${name}.`);
  }

  const search = page.getByRole("textbox").first();
  if (await search.count()) {
    await search.fill("zz-no-card-will-have-this-name-zz");
    await page.waitForTimeout(800);
    print(`${name}-no-results`, await page.screenshot({ type: "jpeg", quality: 60 }));
    await search.fill("");
    await page.waitForTimeout(800);
  } else {
    problems++;
    console.log(`The card search field was not exposed as a textbox on ${name}.`);
  }

  const tiles = page.getByTestId("card-tile");
  const count = await tiles.count();
  let foundSound = false;
  for (let i = 0; i < Math.min(count, 40); i++) {
    await tiles.nth(i).click();
    await page.waitForFunction(() => location.hash.startsWith("#card/"), null, { timeout: 10_000 }).catch(() => null);
    await page.waitForTimeout(900);
    if (await page.getByRole("button", { name: /play/i }).count()) {
      foundSound = true;
      break;
    }
    await page.goBack().catch(() => null);
    await page.waitForFunction(() => !location.hash.startsWith("#card/"), null, { timeout: 10_000 }).catch(() => null);
  }

  if (!foundSound) {
    problems++;
    console.log(`No playable card sound found after checking ${Math.min(count, 40)} cards on ${name}.`);
  } else {
    print(`${name}-card-page`, await page.screenshot({ type: "jpeg", quality: 60 }));
    await page.getByRole("button", { name: /play/i }).first().click();
    const paused = await page.getByRole("button", { name: /pause/i }).first().waitFor({ timeout: 10_000 }).then(() => true).catch(() => false);
    if (!paused) {
      problems++;
      console.log(`Sound did not enter its playing state on ${name}.`);
    }
    await page.waitForTimeout(700);
    print(`${name}-sound-playing`, await page.screenshot({ type: "jpeg", quality: 60 }));

    await page.goBack().catch(() => null);
    await page.waitForFunction(() => !location.hash.startsWith("#card/"), null, { timeout: 10_000 }).catch(() => null);
    await page.goForward().catch(() => null);
    await page.waitForFunction(() => location.hash.startsWith("#card/"), null, { timeout: 10_000 }).catch(() => null);
    if (!(await page.evaluate(() => location.hash.startsWith("#card/")))) {
      problems++;
      console.log(`Browser back/forward did not restore the card route on ${name}.`);
    }
  }
  await context.close();
}
await browser.close();
process.exit(problems ? 1 : 0);
