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
  let orgs = [], mtime = 0;
  // The admin tool (admin.mjs) writes orgs.json from another process. Re-read it when it changes,
  // so a rotated or disabled key stops working at once, and before every write, so a write here
  // can't put back an old key.
  const refresh = async () => {
    const m = await store.mtime("orgs.json");
    if (m !== mtime) { orgs = await store.readJson("orgs.json", []); mtime = m; }
  };
  const save = async () => { await store.writeJson("orgs.json", orgs); mtime = await store.mtime("orgs.json"); };
  const get = (id) => orgs.find((o) => o.id === id);
  return {
    load: refresh,
    refresh,
    list: (type) => orgs.filter((o) => !o.disabled && (!type || o.type === type)),
    get,
    async create({ type, name, settings = {} }) {
      if (!ORG_TYPES.includes(type)) fail(400, "bad_field", `type must be one of: ${ORG_TYPES.join(", ")}.`, "Pick an organisation type.");
      await refresh();
      const code = settings.code ? String(settings.code).trim() : "";
      if (type === "insurer" && code && orgs.some((o) => o.type === "insurer" && (o.settings?.code || "").toLowerCase() === code.toLowerCase()))
        fail(409, "code_taken", `Another insurer already uses the code ${code}.`, "Pick a different code.");
      if (!name || String(name).length > 120) fail(400, "bad_field", "name is missing or too long.", "Give the organisation a name up to 120 characters.");
      const id = `${type}-${hex(4)}`, key = `tmk_${id}.${hex(24)}`;
      const org = { id, type, name: String(name), settings, keyHash: sha256(key), createdAt: new Date().toISOString() };
      orgs.push(org);
      await save();
      return { org, key };
    },
    async rotateKey(id) {
      await refresh();
      const o = get(id);
      if (!o) fail(404, "org_not_found", "No organisation has this id.", "List organisations to find the id.");
      const key = `tmk_${id}.${hex(24)}`;
      o.keyHash = sha256(key);
      await save();
      return key;
    },
    async update(id, patch) {
      await refresh();
      const o = get(id);
      if (!o) fail(404, "org_not_found", "No organisation has this id.", "List organisations to find the id.");
      Object.assign(o, patch);
      await save();
      return o;
    },
    // A new signing secret every time the address is set; it is returned once.
    async setWebhook(id, url) {
      await refresh();
      const o = get(id);
      const href = checkWebhookUrl(url, allowLocalWebhooks);
      const secret = `whsec_${hex(24)}`;
      o.webhook = { url: href, secret, setAt: new Date().toISOString() };
      await save();
      return secret;
    },
    authenticate(header) {
      const m = KEY_RE.exec(header || "");
      if (!m) return null;
      const o = get(m[2]);
      if (!o || o.disabled) return null;
      return safeEq(o.keyHash, sha256(m[1])) ? o : null;
    },
  };
}
