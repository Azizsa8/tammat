// Core's own data folder. No other app reads it: they go through the API.
// Claims and accidents are one JSON file each; writes go to a temp file and are renamed into place.
import { mkdir, readFile, writeFile, rename, readdir, appendFile, stat, open, unlink } from "node:fs/promises";
import { randomBytes } from "node:crypto";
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
  // Returns the written file's modification time, taken before the rename, so a caller can tell
  // its own write from another process's write that lands right after.
  const writeJson = async (f, value) => {
    const p = join(dir, f), tmp = `${p}.${process.pid}.${randomBytes(6).toString("hex")}.tmp`;
    await writeFile(tmp, JSON.stringify(value, null, 1), { mode: 0o600 });
    const { mtimeMs } = await stat(tmp);
    await rename(tmp, p);
    return mtimeMs;
  };
  // Reads a JSON file: missing means `fallback`; any other failure throws (never silently empty).
  const readJsonStrict = async (f, fallback) => {
    try { return JSON.parse(await readFile(join(dir, f), "utf8")); } catch (e) { if (e.code === "ENOENT") return fallback; throw e; }
  };
  // A lock shared across processes (the server and admin.mjs): an exclusively created file.
  // A lock older than 10 seconds is from a process that died and is removed.
  // The lock file holds its owner's random token, and only that owner removes it. A lock is never
  // taken over automatically: if one is left behind by a process that died, the change stops with
  // a message naming the file to delete, instead of guessing that it is safe.
  const withFileLock = async (name, fn) => {
    const p = join(dir, `${name}.lock`), token = randomBytes(12).toString("hex");
    for (let i = 0; ; i++) {
      try { const h = await open(p, "wx"); await h.writeFile(token); await h.close(); break; } catch (e) {
        if (e.code !== "EEXIST") throw e;
        if (i > 250) throw Object.assign(new Error(`${p} is held by another process. If no admin command or Core server is changing organisations, delete that file and try again.`), { status: 503, code: "busy", next: "Try again in a moment." });
        await new Promise((r) => setTimeout(r, 20));
      }
    }
    const held = async () => { try { return (await readFile(p, "utf8")) === token; } catch { return false; } };
    try { return await fn(held); }
    finally { if (await held()) await unlink(p).catch(() => {}); }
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
    dir, claims, accidents, readJson, readJsonStrict, writeJson, readLines, appendLine, withLock, withFileLock, mtime,
    saveClaim: (c) => { claims.set(c.id, c); return writeJson(join("claims", `${c.id}.json`), c); },
    saveAccident: (a) => { accidents.set(a.id, a); return writeJson(join("accidents", `${a.id}.json`), a); },
  };
}
