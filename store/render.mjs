// The Google Play pictures: node store/render.mjs <dir of raw screens> <out dir>
import { createRequire } from "node:module";
import { readFileSync, mkdirSync, existsSync } from "node:fs";
const require = createRequire(process.env.PLAYWRIGHT_FROM ?? process.env.HOME + "/.founden-tools/node_modules/");
const { chromium } = require("playwright");
const [raw, out] = process.argv.slice(2);
mkdirSync(out, { recursive: true });
const MARK = "M15.46 45.83A19.5 19.5 0 1 1 48.54 45.83A60 60 0 0 0 45.8 28A15 15 0 0 1 36.8 37.4A9 9 0 0 0 38.8 32.6A34 34 0 0 1 20 40.2A14 14 0 0 0 15.46 45.83Z";
const img = (f) => `data:image/png;base64,${readFileSync(`${raw}/${f}.png`).toString("base64")}`;
const base = `*{margin:0;box-sizing:border-box}body{background:#0F766E;color:#fff;font-family:Roboto,-apple-system,"SF Pro Display",sans-serif;overflow:hidden;-webkit-font-smoothing:antialiased}`;
const phone = (f, words) => `<style>${base}body{width:1080px;height:1920px;text-align:center}h1{font-size:82px;line-height:1.1;font-weight:700;letter-spacing:-.02em;padding:92px 60px 60px;white-space:pre-line}
.s{width:832px;margin:0 auto;border-radius:52px 52px 0 0;overflow:hidden;box-shadow:0 24px 80px rgba(0,0,0,.28);height:1600px;background:#fff}.s img{width:100%;display:block}</style><h1>${words}</h1><div class=s><img src="${img(f)}"></div>`;
const shots = [
  ["store-photos", "01-photos", "Is it working?\nCompare month by month"],
  ["store-camera", "02-camera", "Every photo from\nthe same spot"],
  ["store-today", "03-today", "Know which month\ncounts"],
  ["store-pick", "04-pick", "Let a friend judge,\nwithout the dates"],
  ["store-shedding", "05-shedding", "See if you shed\nless hair"],
  ["store-prices", "06-prices", "What the same\ntreatment costs"],
];
const pages = [
  ["icon-512", 512, 512, `<style>${base}svg{width:512px;height:512px;display:block}</style><svg viewBox="0 0 64 64"><g transform="translate(32 32) scale(.98) translate(-32 -30.5)"><path fill="#fff" d="${MARK}"/></g></svg>`],
  ["feature-1024x500", 1024, 500, `<style>${base}body{width:1024px;height:500px;display:flex;align-items:center;padding-left:72px}svg{width:92px;height:92px;margin-left:-10px}h1{font-size:62px;line-height:1.06;font-weight:700;letter-spacing:-.02em;margin:18px 0 16px}p{font-size:27px;line-height:1.35;opacity:.92}.l{width:500px}.p{position:absolute;left:648px;top:64px;width:310px;border-radius:26px 26px 0 0;overflow:hidden;box-shadow:0 18px 50px rgba(0,0,0,.3);height:440px;background:#fff}.p img{width:100%;display:block}</style>
   <div class=l><svg viewBox="8 8 48 48"><path fill="#fff" d="${MARK}"/></svg><h1>Is your hair growing back?</h1><p>One matching photo a month shows what the mirror hides</p></div>${existsSync(`${raw}/store-photos.png`) ? `<div class=p><img src="${img("store-photos")}"></div>` : ""}`],
  ...shots.filter(([f]) => existsSync(`${raw}/${f}.png`)).map(([f, name, words]) => [`phone-${name}`, 1080, 1920, phone(f, words)]),
];
const browser = await chromium.launch({ headless: true, channel: "chrome" }).catch(() => chromium.launch({ headless: true }));
const page = await browser.newPage();
for (const [name, width, height, html] of pages) {
  await page.setViewportSize({ width, height });
  await page.setContent(`<!doctype html><meta charset=utf-8>${html}`, { waitUntil: "load" });
  await page.screenshot({ path: `${out}/${name}.png` });
  console.log(name);
}
await browser.close();
