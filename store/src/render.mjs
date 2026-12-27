// Renders the store screenshots with headless Chrome:
//   node store/src/render.mjs            all of them
//   node store/src/render.mjs ios 2      one (platform, panel index)
// Output: store/screenshots/app-store (1320 × 2868, iPhone 6.9")
//         store/screenshots/google-play (1440 × 2560, 9:16 phone) the 1024 × 500 feature graphic,
//         and the 512 × 512 app icon (from the launcher icon's vector drawables).
// Needs Google Chrome and ImageMagick (`magick`, to drop the alpha channel the stores reject).

import { execFileSync } from "node:child_process";
import { mkdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";
import vm from "node:vm";

const here = dirname(fileURLToPath(import.meta.url));
const chrome = process.env.CHROME ?? "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome";

const context = { globalThis: {} };
vm.runInNewContext(readFileSync(join(here, "panels.js"), "utf8"), context);
const { platforms, panels } = context.globalThis.STORE;

const outDirs = { ios: join(here, "../screenshots/app-store"), android: join(here, "../screenshots/google-play") };

const drawables = join(here, "../../packages/android/app/src/main/res/drawable");

/**
 * The launcher icon as Google Play wants it: a full square, which Play rounds itself. Shows the
 * middle 72 of the 108 units, the part a launcher can show.
 */
function iconPage() {
  const read = (name) => readFileSync(join(drawables, name), "utf8");
  const color = (argb) => `#${argb.slice(3)}`;
  const background = read("ic_launcher_background.xml");
  const [, top] = background.match(/startColor="(#\w{8})"/);
  const [, bottom] = background.match(/endColor="(#\w{8})"/);
  const paths = [...read("ic_launcher_foreground.xml").matchAll(/fillColor="(#\w{8})"\s+android:pathData="([^"]+)"/g)]
    .map(([, fill, d]) => `<path fill="${color(fill)}" d="${d}"/>`);
  if (paths.length === 0) throw new Error("No paths found in ic_launcher_foreground.xml");
  return `<!doctype html><style>*{margin:0}svg{display:block}</style>
<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="18 18 72 72">
<linearGradient id="g" gradientUnits="userSpaceOnUse" x1="54" y1="0" x2="54" y2="108">
<stop stop-color="${color(top)}"/><stop offset="1" stop-color="${color(bottom)}"/></linearGradient>
<path fill="url(#g)" d="M0 0h108v108H0z"/>${paths.join("")}</svg>`;
}

function shoot(page, query, width, height, out) {
  const url = `${pathToFileURL(join(here, page)).href}?${query}`;
  const raw = `${out}.raw.png`;
  execFileSync(chrome, [
    "--headless=new", "--disable-gpu", "--hide-scrollbars", "--allow-file-access-from-files",
    "--force-device-scale-factor=1", `--window-size=${width},${height}`, "--virtual-time-budget=6000",
    `--screenshot=${raw}`, url,
  ], { stdio: "ignore" });
  // Opaque 24-bit PNG at exactly the store size.
  execFileSync("magick", [raw, "-crop", `${width}x${height}+0+0`, "+repage", "-background", "#e9ece8",
    "-alpha", "remove", "-alpha", "off", `PNG24:${out}`]);
  execFileSync("rm", [raw]);
  console.log(out.replace(`${join(here, "..")}/`, "store/"));
}

const [onlyPlatform, onlyPanel] = process.argv.slice(2);
for (const [name, platform] of Object.entries(platforms)) {
  if (onlyPlatform && onlyPlatform !== name) continue;
  mkdirSync(outDirs[name], { recursive: true });
  panels.forEach((panel, index) => {
    if (onlyPanel !== undefined && Number(onlyPanel) !== index) return;
    shoot("screenshot.html", `platform=${name}&panel=${index}`, platform.width, platform.height,
      join(outDirs[name], `${panel.name}.png`));
  });
}
if (!onlyPlatform || onlyPlatform === "feature") {
  mkdirSync(outDirs.android, { recursive: true });
  shoot("feature.html", "", 1024, 500, join(outDirs.android, "feature-graphic.png"));
}
if (!onlyPlatform || onlyPlatform === "icon") {
  mkdirSync(outDirs.android, { recursive: true });
  const icon = join(here, "icon.tmp.html");
  writeFileSync(icon, iconPage());
  try {
    shoot("icon.tmp.html", "", 512, 512, join(outDirs.android, "icon.png"));
  } finally {
    rmSync(icon);
  }
}
