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
  // The lock file holds its owner's random token, and only that owner removes it. Taking over a
  // stale lock renames it to a unique name first: rename is atomic, so only one process wins it.
  const withFileLock = async (name, fn) => {
    const p = join(dir, `${name}.lock`), token = randomBytes(12).toString("hex");
    for (let i = 0; ; i++) {
      try { const h = await open(p, "wx"); await h.writeFile(token); await h.close(); break; } catch (e) {
        if (e.code !== "EEXIST") throw e;
        try {
          if (Date.now() - (await stat(p)).mtimeMs > 10_000) {
            // Take over only the lock we looked at: if another process replaced it in the
            // meantime, the moved file holds a different token and is put back untouched.
            const seen = await readFile(p, "utf8");
            const grave = `${p}.${token}.stale`;
            await rename(p, grave);
            if ((await readFile(grave, "utf8")) === seen) await unlink(grave).catch(() => {});
            else { try { const h = await open(p, "wx"); await h.writeFile(await readFile(grave, "utf8")); await h.close(); } catch {} await unlink(grave).catch(() => {}); }
            continue;
          }
        } catch {}
        if (i > 250) throw new Error(`${name} is locked by another process`);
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
