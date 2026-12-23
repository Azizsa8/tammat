// Connected organisations and their API keys.
// A key is shown once when it is made; Core keeps only its SHA-256 hash.
import { hex, sha256, safeEq, fail } from "./util.mjs";
import { isIP } from "node:net";
import { normaliseHost, isPrivateAddress } from "./net.mjs";

export const ORG_TYPES = ["najm", "centre", "insurer", "workshop", "supplier", "tow"];
const KEY_RE = /^Bearer (tmk_([a-z]+-[0-9a-f]{8})\.[0-9a-f]{48})$/;

// Webhooks go to public HTTPS addresses only, so a key holder can't make Core call into its own network.
// Local addresses are allowed only when the server is started for development or tests.
function checkWebhookUrl(raw, allowLocal) {
  let u;
  try { u = new URL(raw); } catch { fail(400, "bad_webhook", "The webhook address is not a valid URL.", "Send a full https:// address."); }
  const host = normaliseHost(u.hostname);
  const local = host === "localhost" || host === "127.0.0.1" || host === "::1";
  if (allowLocal && local && u.protocol === "http:") return u.href;
  if (u.protocol !== "https:") fail(400, "bad_webhook", "Webhooks must use https.", "Use an https:// address.");
  // A literal address must be public; a name is checked again when each webhook is sent (lib/net.mjs).
  const privateIp = (isIP(host) && isPrivateAddress(host)) || local || host.endsWith(".internal") || host.endsWith(".local") || !host.includes(".");
  if (privateIp) fail(400, "bad_webhook", "Webhooks can't point at a private or local address.", "Use your app's public https address.");
  return u.href;
}

export function orgRegistry(store, { allowLocalWebhooks = false } = {}) {
  // The list and the file time it was read at change together, never one without the other.
  let snap = { orgs: [], mtime: 0 };
  // The admin tool (admin.mjs) writes orgs.json from another process. Re-read it when it changes,
  // so a rotated or disabled key stops working at once. A read error keeps the last good list.
  // The reload runs under the same lock as changes, so it can't overwrite a newer list.
  const refresh = async () => {
    if ((await store.mtime("orgs.json")) === snap.mtime) return;
    await store.withLock("orgs", async () => {
      const m = await store.mtime("orgs.json");
      if (m === snap.mtime) return;
      try { snap = { orgs: await store.readJsonStrict("orgs.json", []), mtime: m }; orgs = snap.orgs; }
      catch (e) { console.error("core: orgs.json could not be read; keeping the last good copy", e.message); }
    });
  };
  // Every change: one at a time in this process and across processes, made on a copy of a fresh
  // read, written, and only then made current. If the lock was lost mid-change, nothing is kept.
  const mutate = (fn) => store.withLock("orgs", () => store.withFileLock("orgs", async (held) => {
    const m = await store.mtime("orgs.json");
    const base = m === snap.mtime ? snap.orgs : await store.readJsonStrict("orgs.json", []);
    orgs = structuredClone(base);
    try {
      const out = await fn();
      if (!(await held()) || (await store.mtime("orgs.json")) !== m) fail(503, "busy", "Another change to the organisation list got in first.", "Try again.");
      const next = orgs, written = await store.writeJson("orgs.json", next);
      snap = { orgs: next, mtime: written };
      return out;
    } finally { orgs = snap.orgs; }
  }));
  // `orgs` is the working list: the current snapshot, or a copy while a change is being made.
  let orgs = snap.orgs;
  const get = (id) => orgs.find((o) => o.id === id);
  return {
    load: refresh,
    refresh,
    list: (type) => orgs.filter((o) => !o.disabled && (!type || o.type === type)),
    get,
    create: ({ type, name, settings = {} }) => mutate(async () => {
      if (!ORG_TYPES.includes(type)) fail(400, "bad_field", `type must be one of: ${ORG_TYPES.join(", ")}.`, "Pick an organisation type.");
      const code = settings.code ? String(settings.code).trim() : "";
      if (type === "insurer" && code && orgs.some((o) => o.type === "insurer" && (o.settings?.code || "").toLowerCase() === code.toLowerCase()))
        fail(409, "code_taken", `Another insurer already uses the code ${code}.`, "Pick a different code.");
      if (!name || String(name).length > 120) fail(400, "bad_field", "name is missing or too long.", "Give the organisation a name up to 120 characters.");
      const id = `${type}-${hex(4)}`, key = `tmk_${id}.${hex(24)}`;
      const org = { id, type, name: String(name), settings, keyHash: sha256(key), createdAt: new Date().toISOString() };
      orgs.push(org);
      return { org, key };
    }),
    rotateKey: (id) => mutate(async () => {
      const o = get(id);
      if (!o) fail(404, "org_not_found", "No organisation has this id.", "List organisations to find the id.");
      const key = `tmk_${id}.${hex(24)}`;
      o.keyHash = sha256(key);
      return key;
    }),
    update: (id, patch) => mutate(async () => {
      const o = get(id);
      if (!o) fail(404, "org_not_found", "No organisation has this id.", "List organisations to find the id.");
      Object.assign(o, patch);
      return o;
    }),
    // A new signing secret every time the address is set; it is returned once.
    setWebhook: (id, url) => mutate(async () => {
      const o = get(id);
      const href = checkWebhookUrl(url, allowLocalWebhooks);
      const secret = `whsec_${hex(24)}`;
      o.webhook = { url: href, secret, setAt: new Date().toISOString() };
      return secret;
    }),
    authenticate(header) {
      const m = KEY_RE.exec(header || "");
      if (!m) return null;
      const o = get(m[2]);
      if (!o || o.disabled) return null;
      return safeEq(o.keyHash, sha256(m[1])) ? o : null;
    },
  };
}
