// Renders the Lullvane Bridge icons (web, Android launcher + splash, Windows). The mark is the Lullvane L from the brand
// folder of the website (same as the Minecraft server icon); around it sits a control-dial ring and a console prompt.
// Needs playwright (not a project dependency): NODE_PATH=$(npm root -g) node scripts/make-icons.mjs
import { createRequire } from "node:module";
import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
const { chromium } = createRequire(import.meta.url)("playwright");
const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const res = join(root, "android/app/src/main/res");

const brand = join(root, "../../website/public/brand");
const uri = (f) => "data:image/png;base64," + readFileSync(join(brand, f)).toString("base64");
const markBig = uri("lullvane-mark-512.png");
const markSmall = uri("lullvane-mark-128.png");

const defs = `<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#1c1240"/><stop offset=".55" stop-color="#0d0722"/><stop offset="1" stop-color="#05030f"/></linearGradient>
<radialGradient id="hl" cx=".3" cy=".15" r=".8"><stop offset="0" stop-color="#9d7bff" stop-opacity=".38"/><stop offset=".6" stop-color="#9d7bff" stop-opacity="0"/></radialGradient>
<filter id="sh" x="-30%" y="-30%" width="160%" height="160%"><feDropShadow dx="0" dy="0.6" stdDeviation="1.1" flood-color="#000" flood-opacity=".6"/></filter></defs>`;
const bg = (rx) => `<rect width="64" height="64" rx="${rx}" fill="url(#g)"/><rect width="64" height="64" rx="${rx}" fill="url(#hl)"/>`;
// control dial: tick marks around the mark, longer ones at the quarter points
const ticks = Array.from({ length: 36 }, (_, i) => {
  const a = (i * 10 * Math.PI) / 180;
  const long = i % 9 === 0;
  const r1 = 30.2, r0 = long ? 26.6 : 28.4;
  const f = (r) => `${(32 + r * Math.sin(a)).toFixed(2)} ${(32 - r * Math.cos(a)).toFixed(2)}`;
  return `<path d="M${f(r0)}L${f(r1)}" stroke="${long ? "#d9c8ff" : "#8d6bff"}" stroke-opacity="${long ? 0.95 : 0.6}" stroke-width="${long ? 1.5 : 0.9}" stroke-linecap="round"/>`;
}).join("");
const content = (mark) => `<g filter="url(#sh)">${ticks}<image href="${mark}" x="12" y="12" width="40" height="40"/>
<rect x="38.5" y="40" width="21" height="16.5" rx="4.2" fill="#0b0618" stroke="#e8c97a" stroke-width="1.3"/>
<path d="M43.4 44.3 47.2 47.6 43.4 50.9" fill="none" stroke="#e8c97a" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>
<path d="M49.6 51.2H54.6" stroke="#e8c97a" stroke-width="1.8" stroke-linecap="round"/></g>`;
const g = (s = 1, mark = markBig) => `<g transform="translate(32 32) scale(${s}) translate(-32 -32)">${content(mark)}</g>`;
const tile = (rx = 14.4, s = 1, mark = markBig) => `<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64" viewBox="0 0 64 64">${defs}${bg(rx)}${g(s, mark)}</svg>`;
writeFileSync(join(root, "public/favicon.svg"), tile(14.4, 1, markSmall));
writeFileSync(join(root, "public/brand-mark.png"), readFileSync(join(brand, "lullvane-mark-256.png")));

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
  png(`${res}/mipmap-${d}/ic_launcher_foreground.png`, ad, `<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64" viewBox="0 0 64 64">${defs}${g(0.64)}</svg>`, true);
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
