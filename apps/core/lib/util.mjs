// Small shared helpers for Tammat Core. No dependencies beyond Node 22.
import { randomBytes, createHash, createHmac, timingSafeEqual } from "node:crypto";

export const hex = (bytes = 12) => randomBytes(bytes).toString("hex");
export const sha256 = (s) => createHash("sha256").update(s).digest("hex");
export const hmac = (secret, s) => createHmac("sha256", secret).update(s).digest("hex");
export const safeEq = (a, b) => {
  const x = Buffer.from(String(a)), y = Buffer.from(String(b));
  return x.length === y.length && timingSafeEqual(x, y);
};
export const round2 = (n) => Math.round(n * 100) / 100;

// Every error says what happened (message) and what to do next (next).
export class ApiError extends Error {
  constructor(status, code, message, next) {
    super(message);
    Object.assign(this, { status, code, next });
  }
}
export const fail = (status, code, message, next) => { throw new ApiError(status, code, message, next); };

// Saudi working week runs Sunday to Thursday; Friday and Saturday are the weekend.
// Legal clocks count working days in Riyadh time (UTC+3, no daylight saving).
const RIYADH = 3 * 3600e3, DAY = 86400e3;
export function addWorkingDays(fromIso, days) {
  let t = new Date(Date.parse(fromIso) + RIYADH);
  let left = days;
  while (left > 0) {
    t = new Date(t.getTime() + DAY);
    const d = t.getUTCDay();
    if (d !== 5 && d !== 6) left--;
  }
  return new Date(t.getTime() - RIYADH).toISOString();
}

// Input checks. Each one fails with a message the caller can act on.
export const str = (v, name, { max = 200, required = true } = {}) => {
  if (v == null || v === "") { if (required) fail(400, "missing_field", `${name} is missing.`, `Send ${name} and try again.`); return ""; }
  if (typeof v !== "string") fail(400, "bad_field", `${name} must be text.`, `Send ${name} as text.`);
  const s = v.trim();
  if (s.length > max) fail(400, "bad_field", `${name} is longer than ${max} characters.`, `Shorten ${name}.`);
  return s;
};
export const num = (v, name, { min = 0, max = 1e7, int = false } = {}) => {
  const n = typeof v === "string" && v.trim() !== "" ? Number(v) : v;
  if (typeof n !== "number" || !Number.isFinite(n) || n < min || n > max || (int && !Number.isInteger(n)))
    fail(400, "bad_field", `${name} must be a ${int ? "whole " : ""}number from ${min} to ${max}.`, `Correct ${name} and try again.`);
  return n;
};
export const oneOf = (v, name, list) => {
  if (!list.includes(v)) fail(400, "bad_field", `${name} must be one of: ${list.join(", ")}.`, `Pick one of the allowed values for ${name}.`);
  return v;
};
export const arr = (v, name, { min = 0, max = 100 } = {}) => {
  if (!Array.isArray(v) || v.length < min || v.length > max)
    fail(400, "bad_field", `${name} must be a list of ${min} to ${max} items.`, `Correct ${name} and try again.`);
  return v;
};
export const sha = (v, name) => {
  if (typeof v !== "string" || !/^[0-9a-f]{64}$/.test(v)) fail(400, "bad_field", `${name} must be a SHA-256 hash in hex.`, "Hash the photo with SHA-256 and send the hex string.");
  return v;
};
// Saudi mobile numbers, stored as +9665XXXXXXXX.
export const phone = (v, name) => {
  const s = String(v ?? "").replace(/[\s-]/g, "");
  const m = /^(?:\+?966|0)?(5\d{8})$/.exec(s);
  if (!m) fail(400, "bad_field", `${name} is not a Saudi mobile number.`, "Send it as 05XXXXXXXX or +9665XXXXXXXX.");
  return "+966" + m[1];
};
