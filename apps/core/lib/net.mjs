// Webhook delivery that can't be turned against Core's own network.
// The address is resolved at send time, every resolved address is checked, and the connection
// goes to the address that passed the check (no second lookup). Redirects are not followed.
import { request as httpsRequest } from "node:https";
import { request as httpRequest } from "node:http";
import { lookup as dnsLookup } from "node:dns";
import { isIP } from "node:net";

export function isPrivateAddress(ip) {
  let a = ip.toLowerCase();
  const mapped = /^::ffff:(\d+\.\d+\.\d+\.\d+)$/.exec(a);
  if (mapped) a = mapped[1];
  if (isIP(a) === 4) {
    const [p, q] = a.split(".").map(Number);
    return p === 0 || p === 10 || p === 127 || (p === 169 && q === 254) || (p === 172 && q >= 16 && q <= 31)
      || (p === 192 && q === 168) || (p === 100 && q >= 64 && q <= 127) || p >= 224;
  }
  return a === "::" || a === "::1" || /^f[cd]/.test(a) || /^fe[89ab]/.test(a) || a.startsWith("ff") || a.startsWith("64:ff9b");
}

export const normaliseHost = (h) => h.replace(/^\[|\]$/g, "").replace(/\.+$/, "").toLowerCase();

// Returns the HTTP status, or throws. allowLocal is for development and tests only.
export function postWebhook(rawUrl, headers, body, { allowLocal = false, timeoutMs = 5000 } = {}) {
  const u = new URL(rawUrl);
  const host = normaliseHost(u.hostname);
  const local = host === "localhost" || host === "127.0.0.1" || host === "::1";
  const devLocal = allowLocal && local && u.protocol === "http:";
  if (!devLocal && u.protocol !== "https:") return Promise.reject(new Error("webhook is not https"));
  const lookup = (hostname, opts, cb) => dnsLookup(hostname, { all: true }, (err, addrs) => {
    if (err) return cb(err);
    if (!devLocal && addrs.some((x) => isPrivateAddress(x.address))) return cb(new Error(`${hostname} resolves to a private address`));
    const pick = addrs[0];
    if (opts && opts.all) return cb(null, [pick]);
    cb(null, pick.address, pick.family);
  });
  // The status code is all Core needs: it settles as soon as it arrives and drops the body.
  // A hard deadline covers the lookup, the connection and a server that answers very slowly.
  return new Promise((resolve, reject) => {
    let done = false;
    const finish = (fn, v) => { if (!done) { done = true; clearTimeout(timer); fn(v); } };
    const req = (u.protocol === "https:" ? httpsRequest : httpRequest)(u, { method: "POST", headers: { ...headers, "Content-Length": Buffer.byteLength(body) }, lookup }, (res) => {
      finish(resolve, res.statusCode);
      res.destroy();
    });
    const timer = setTimeout(() => { req.destroy(); finish(reject, new Error("webhook timed out")); }, timeoutMs);
    req.on("error", (e) => finish(reject, e));
    req.end(body);
  });
}
