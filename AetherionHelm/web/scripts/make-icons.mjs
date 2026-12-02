// Renders the Lullvane Bridge icons (web, Android launcher + splash, Windows) from one glyph.
// Needs playwright (not a project dependency): NODE_PATH=$(npm root -g) node scripts/make-icons.mjs
import { createRequire } from "node:module";
import { mkdirSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
const { chromium } = createRequire(import.meta.url)("playwright");
const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const res = join(root, "android/app/src/main/res");

// The mark: an L with a small star where a lantern would hang. Coordinates in a 64 box, centred on 32/32.
const glyph = (c = "#fff") => `<g fill="none" stroke="${c}" stroke-linecap="round" stroke-linejoin="round">
<path d="M23 13.5V46.5H43.5" stroke-width="7.2"/></g>
<path fill="${c}" d="M43.5 12.5 45.7 19.3 52.5 21.5 45.7 23.7 43.5 30.5 41.3 23.7 34.5 21.5 41.3 19.3Z"/>`;
const defs = `<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#a996ff"/><stop offset=".48" stop-color="#7461ff"/><stop offset="1" stop-color="#3fc4ff"/></linearGradient>
<radialGradient id="hl" cx=".28" cy=".18" r=".75"><stop offset="0" stop-color="#fff" stop-opacity=".42"/><stop offset=".55" stop-color="#fff" stop-opacity=".06"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></radialGradient>
<radialGradient id="lo" cx=".75" cy="1" r=".8"><stop offset="0" stop-color="#0b1440" stop-opacity=".45"/><stop offset="1" stop-color="#0b1440" stop-opacity="0"/></radialGradient>
<filter id="sh" x="-30%" y="-30%" width="160%" height="160%"><feDropShadow dx="0" dy="0.8" stdDeviation="1.3" flood-color="#1a1060" flood-opacity=".45"/></filter></defs>`;
const bg = (rx) => `<rect width="64" height="64" rx="${rx}" fill="url(#g)"/><rect width="64" height="64" rx="${rx}" fill="url(#lo)"/><rect width="64" height="64" rx="${rx}" fill="url(#hl)"/>`;
// scale the glyph around the centre (safe zones for maskable / adaptive icons)
const g = (s = 1) => `<g filter="url(#sh)" transform="translate(32 32) scale(${s}) translate(-32 -32)">${glyph()}</g>`;
const tile = (rx = 14.4, s = 1) => `<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64" viewBox="0 0 64 64">${defs}${bg(rx)}${g(s)}</svg>`;
writeFileSync(join(root, "public/favicon.svg"), tile());

const jobs = [];
const png = (file, size, svg, transparent = false) => jobs.push({ file, size, svg, transparent });
png("public/icon-512.png", 512, tile());
png("public/icon-192.png", 192, tile());
png("public/apple-touch-icon.png", 180, tile(0));
png("public/icon-maskable-512.png", 512, tile(0, 0.72));
png("build/icon.png", 512, tile());
for (const [d, px] of [["mdpi", 48], ["hdpi", 72], ["xhdpi", 96], ["xxhdpi", 144], ["xxxhdpi", 192]]) {
  const ad = (px / 48) * 108;
  png(`${res}/mipmap-${d}/ic_launcher.png`, px, tile(14.4), true);
  png(`${res}/mipmap-${d}/ic_launcher_round.png`, px, tile(32), true);
  png(`${res}/mipmap-${d}/ic_launcher_background.png`, ad, `<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64" viewBox="0 0 64 64">${defs}${bg(0)}</svg>`);
  png(`${res}/mipmap-${d}/ic_launcher_foreground.png`, ad, `<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64" viewBox="0 0 64 64">${defs}${g(0.62)}</svg>`, true);
}
const splash = (w, h) => {
  const s = Math.min(w, h) * 0.2;
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}"><rect width="${w}" height="${h}" fill="#04050a"/>
<g transform="translate(${(w - s) / 2} ${(h - s) / 2}) scale(${s / 64})">${defs}${bg(14.4)}${g(1)}</g></svg>`;
};
for (const [d, w, h] of [["mdpi", 480, 320], ["hdpi", 800, 480], ["xhdpi", 1280, 720], ["xxhdpi", 1600, 960], ["xxxhdpi", 1920, 1280]]) {
  png(`${res}/drawable-land-${d}/splash.png`, [w, h], splash(w, h));
  png(`${res}/drawable-port-${d}/splash.png`, [h, w], splash(h, w));
}
png(`${res}/drawable/splash.png`, [480, 320], splash(480, 320));

const b = await chromium.launch();
for (const j of jobs) {
  const [w, h] = Array.isArray(j.size) ? j.size : [j.size, j.size];
  const p = await b.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: 1 });
  const inner = j.svg.replace(/<svg [^>]*>/, (m) => m.replace(/width="\d+" height="\d+"/, `width="${w}" height="${h}"`));
  await p.setContent(`<body style="margin:0;background:transparent">${inner}</body>`);
  const out = j.file.startsWith("/") ? j.file : join(root, j.file);
  mkdirSync(dirname(out), { recursive: true });
  await p.screenshot({ path: out, omitBackground: j.transparent });
  await p.close();
}
await b.close();
console.log(jobs.length, "icons");
