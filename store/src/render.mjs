// Renders the store screenshots with headless Chrome:
//   node store/src/render.mjs            all of them
//   node store/src/render.mjs ios 2      one (platform, panel index)
// Output: store/screenshots/app-store (1320 × 2868, iPhone 6.9")
//         store/screenshots/google-play (1440 × 2560, 9:16 phone) and the 1024 × 500 feature graphic.
// Needs Google Chrome and ImageMagick (`magick`, to drop the alpha channel the stores reject).

import { execFileSync } from "node:child_process";
import { mkdirSync, readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";
import vm from "node:vm";

const here = dirname(fileURLToPath(import.meta.url));
const chrome = process.env.CHROME ?? "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome";

const context = { globalThis: {} };
vm.runInNewContext(readFileSync(join(here, "panels.js"), "utf8"), context);
const { platforms, panels } = context.globalThis.STORE;

const outDirs = { ios: join(here, "../screenshots/app-store"), android: join(here, "../screenshots/google-play") };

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
