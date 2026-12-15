// A fingerprint of this app's own code (not the panel, which comes from the server). The release publishes it as
// bridge-shell.txt; an installed app compares it with its own and offers the new installer when they differ.
// Line endings are ignored, so a Windows checkout gives the same value as a Linux one.
import { createHash } from "node:crypto";
import { readFileSync, readdirSync, statSync } from "node:fs";
import { join, relative } from "node:path";
import { fileURLToPath } from "node:url";

const root = fileURLToPath(new URL(".", import.meta.url));
const PARTS = ["main.js", "ai", "notify", "usage", "package.json"];

function files(p) {
  const full = join(root, p);
  if (!statSync(full).isDirectory()) return [p];
  return readdirSync(full).sort().flatMap((f) => files(join(p, f)));
}

export function shellHash() {
  const h = createHash("sha256");
  for (const f of PARTS.flatMap(files)) {
    h.update(relative(root, join(root, f)).replace(/\\/g, "/") + "\n");
    h.update(readFileSync(join(root, f), "utf8").replace(/\r\n/g, "\n"));
  }
  return h.digest("hex").slice(0, 16);
}

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) console.log(shellHash());
