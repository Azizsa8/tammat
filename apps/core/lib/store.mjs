// Core's own data folder. No other app reads it: they go through the API.
// Claims and accidents are one JSON file each; writes go to a temp file and are renamed into place.
import { mkdir, readFile, writeFile, rename, readdir, appendFile, stat } from "node:fs/promises";
import { join } from "node:path";

export async function openStore(dir) {
  for (const d of ["claims", "accidents"]) await mkdir(join(dir, d), { recursive: true });
  const claims = new Map(), accidents = new Map();
  for (const [map, sub] of [[claims, "claims"], [accidents, "accidents"]]) {
    for (const f of await readdir(join(dir, sub))) {
      if (!f.endsWith(".json")) continue;
      const o = JSON.parse(await readFile(join(dir, sub, f), "utf8"));
      map.set(o.id, o);
    }
  }
  const readJson = async (f, fallback) => {
    try { return JSON.parse(await readFile(join(dir, f), "utf8")); } catch { return fallback; }
  };
  const writeJson = async (f, value) => {
    const p = join(dir, f), tmp = `${p}.${process.pid}.tmp`;
    await writeFile(tmp, JSON.stringify(value, null, 1), { mode: 0o600 });
    await rename(tmp, p);
  };
  const readLines = async (f) => {
    try { return (await readFile(join(dir, f), "utf8")).split("\n").filter(Boolean).map((l) => JSON.parse(l)); } catch { return []; }
  };
  const mtime = async (f) => { try { return (await stat(join(dir, f))).mtimeMs; } catch { return 0; } };
  const appendLine = (f, value) => appendFile(join(dir, f), JSON.stringify(value) + "\n", { mode: 0o600 });

  // One change at a time per key, so two requests can't both read the same old claim.
  const locks = new Map();
  const withLock = (key, fn) => {
    const run = (locks.get(key) || Promise.resolve()).then(fn, fn);
    locks.set(key, run.catch(() => {}));
    return run;
  };

  return {
    dir, claims, accidents, readJson, writeJson, readLines, appendLine, withLock, mtime,
    saveClaim: (c) => { claims.set(c.id, c); return writeJson(join("claims", `${c.id}.json`), c); },
    saveAccident: (a) => { accidents.set(a.id, a); return writeJson(join("accidents", `${a.id}.json`), a); },
  };
}
