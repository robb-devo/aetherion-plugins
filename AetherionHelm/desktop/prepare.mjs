// Takes the offline page from the web app and bakes the panel address into it, like the Android build does.
// HELM_URL is set by the release workflow; the default matches web/capacitor.config.ts.
import { readFileSync, writeFileSync } from "node:fs";

const url = process.env.HELM_URL || "https://panel.donnernet.de";
const page = readFileSync(new URL("../web/public/offline.html", import.meta.url), "utf8").replace("__HELM_URL__", url);
writeFileSync(new URL("./offline.html", import.meta.url), page);
writeFileSync(new URL("./config.json", import.meta.url), JSON.stringify({ url }, null, 2));
console.log(`desktop app -> ${url}`);
