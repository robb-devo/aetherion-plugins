// Takes the offline page from the web app and bakes the panel address into it, like the Android build does.
// HELM_URL is set by the release workflow; the default matches web/capacitor.config.ts.
// config.json also carries this app's own fingerprint and where new versions are published (for the update popup).
import { readFileSync, writeFileSync } from "node:fs";
import { shellHash } from "./shell-hash.mjs";

const url = process.env.HELM_URL || "https://panel.donnernet.de";
const repo = process.env.GITHUB_REPOSITORY || "robb-devo/aetherion-plugins";
const page = readFileSync(new URL("../web/public/offline.html", import.meta.url), "utf8").replace("__HELM_URL__", url);
writeFileSync(new URL("./offline.html", import.meta.url), page);
const cfg = { url, shell: shellHash(), release: `https://github.com/${repo}/releases/download/aetherion-helm` };
writeFileSync(new URL("./config.json", import.meta.url), JSON.stringify(cfg, null, 2));
console.log(`desktop app -> ${url} (shell ${cfg.shell})`);
