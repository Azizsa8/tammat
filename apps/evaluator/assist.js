// Camera assistant for the driver app: looks at a camera frame with an NVIDIA-hosted vision model
// and speaks the guidance with ElevenLabs. Keys stay on this server (environment variables);
// the apps never see them.
//
//   GET  /api/assist/status            {vision, voice}
//   POST /api/assist/look  {shot, shotName, lang, image: "data:image/jpeg;base64,..."}
//                                      -> {ok, framed, damage, sees, say}
//   POST /api/assist/say   {text, lang} -> audio/mpeg
//
// Environment: NVIDIA_API_KEY, NVIDIA_BASE_URL (default integrate.api.nvidia.com/v1), NVIDIA_VISION_MODEL (default meta/llama-4-maverick-17b-128e-instruct),
// ELEVENLABS_API_KEY, ELEVENLABS_VOICE_ID, ELEVENLABS_MODEL (default eleven_flash_v2_5),
// ASSIST_DAILY_LIMIT (calls per day across all users, default 4000).
import crypto from "node:crypto";

const NV_KEY = process.env.NVIDIA_API_KEY || "";
const NV_BASE = (process.env.NVIDIA_BASE_URL || "https://integrate.api.nvidia.com/v1").replace(/\/$/, ""); // or a self-hosted NIM
const NV_MODEL = process.env.NVIDIA_VISION_MODEL || "meta/llama-4-maverick-17b-128e-instruct";
const EL_KEY = process.env.ELEVENLABS_API_KEY || "";
const EL_VOICE = process.env.ELEVENLABS_VOICE_ID || "JBFqnCBsd6RMkjVDRZzb";
const EL_MODEL = process.env.ELEVENLABS_MODEL || "eleven_flash_v2_5";
const DAILY = Number(process.env.ASSIST_DAILY_LIMIT || 4000);
const MAX_IMAGE = 700_000; // a 640 px JPEG at quality 0.6 is about 40-80 KB

// What each shot of the capture plan must show (ids as the evaluation centre stores them).
const SHOTS = {
  front: "the whole front of the car, straight on, bumper to roof",
  frontRightCorner: "the front-right corner of the car at about 45 degrees",
  rightSide: "the whole right side of the car, front to back",
  rearRightCorner: "the rear-right corner of the car at about 45 degrees",
  rear: "the whole rear of the car, straight on",
  rearLeftCorner: "the rear-left corner of the car at about 45 degrees",
  leftSide: "the whole left side of the car, front to back",
  frontLeftCorner: "the front-left corner of the car at about 45 degrees",
  roof: "the roof of the car from above or at a high angle",
  damageCloseUp: "a close-up of the damaged area, filling most of the frame",
  ownPlate: "the car's own number plate, readable",
  otherPlate: "the other car's number plate, readable",
  wholeScene: "a wide view of the whole scene with all the cars involved and the road",
};

// Limits: per address per minute, and one daily cap for all users so a leaked page can't drain credit.
const perIp = new Map();
let day = "", dayCount = 0;
function allowed(ip, kind, perMinute) {
  const today = new Date().toISOString().slice(0, 10);
  if (today !== day) { day = today; dayCount = 0; }
  if (dayCount >= DAILY) return false;
  const k = kind + ":" + ip, now = Date.now();
  const list = (perIp.get(k) || []).filter((t) => now - t < 60_000);
  if (list.length >= perMinute) return false;
  list.push(now); perIp.set(k, list); dayCount++;
  if (perIp.size > 5000) perIp.clear();
  return true;
}
setInterval(() => { const n = Date.now(); for (const [k, v] of perIp) if (!v.some((t) => n - t < 60_000)) perIp.delete(k); }, 300_000).unref();

// Spoken lines repeat a lot ("step back a little"): keep the audio instead of paying for it again.
const voiceCache = new Map();
const VOICE_CACHE_MAX = 300;

function prompt(shot, shotName, lang) {
  const want = SHOTS[shot] || shotName || "the car";
  const ar = lang !== "en";
  return [
    "You are the camera guide inside Tammat, a Saudi app that helps a driver document a car accident with photos.",
    `The driver is pointing the phone camera at the scene. The photo they must take now: ${want}.`,
    "Look at the frame and answer with ONE JSON object and nothing else:",
    '{"framed": true|false, "ok": true|false, "damage": true|false, "sees": "<what you see, max 8 words>", "say": "<one instruction>"}',
    "framed: the requested view is in the frame. ok: framed AND the photo would be usable (sharp, lit, not too close or far).",
    "damage: you can see dents, scratches, broken lights or glass.",
    ar
      ? 'say: one short spoken instruction in Saudi Najdi Arabic, max 12 words, friendly and calm, e.g. "ارجع خطوتين عشان تبان الزاوية كاملة" or "ممتاز، كذا واضحة، صوّر الحين".'
      : 'say: one short spoken instruction in English, max 12 words, e.g. "Step back two paces so the whole corner fits" or "Good, that is clear. Take the photo now".',
    "If ok is true, tell them to take the photo now. If not, say exactly what to change: move left/right, step back/closer, more light, hold steady, show the plate.",
    "If you see fire, smoke, someone injured, or the person standing in traffic, say only that their safety comes first and to move away and call 997 or 911.",
    "Never say who caused the accident, never mention fault, blame, money or insurance decisions.",
  ].join("\n");
}

function parseJson(text) {
  const m = String(text || "").match(/\{[\s\S]*\}/);
  if (!m) return null;
  try { return JSON.parse(m[0]); } catch { return null; }
}
const clip = (v, n) => (typeof v === "string" ? v.replace(/\s+/g, " ").trim().slice(0, n) : "");

async function look(b) {
  const image = typeof b.image === "string" ? b.image : "";
  if (!/^data:image\/(jpeg|png|webp);base64,[A-Za-z0-9+/=]+$/.test(image) || image.length > MAX_IMAGE) throw Object.assign(new Error("image must be a jpeg/png data URL under 700 KB"), { code: 400 });
  const shot = clip(b.shot, 40), lang = b.lang === "en" ? "en" : "ar";
  const r = await fetch(`${NV_BASE}/chat/completions`, {
    method: "POST",
    headers: { Authorization: `Bearer ${NV_KEY}`, "Content-Type": "application/json", Accept: "application/json" },
    body: JSON.stringify({
      model: NV_MODEL, max_tokens: 160, temperature: 0.2, stream: false,
      messages: [{ role: "user", content: [{ type: "text", text: prompt(shot, clip(b.shotName, 80), lang) }, { type: "image_url", image_url: { url: image } }] }],
    }),
    signal: AbortSignal.timeout(15_000),
  });
  if (!r.ok) { console.error("vision", r.status, (await r.text()).slice(0, 300)); throw Object.assign(new Error("vision model unavailable"), { code: 502 }); }
  const data = await r.json();
  const j = parseJson(data.choices?.[0]?.message?.content) || {};
  return { ok: !!j.ok, framed: !!j.framed, damage: !!j.damage, sees: clip(j.sees, 120), say: clip(j.say, 160), model: NV_MODEL };
}

async function say(b) {
  const text = clip(b.text, 220);
  if (!text) throw Object.assign(new Error("empty"), { code: 400 });
  const lang = b.lang === "en" ? "en" : "ar";
  const key = crypto.createHash("sha256").update(`${EL_VOICE}|${EL_MODEL}|${lang}|${text}`).digest("hex");
  if (voiceCache.has(key)) { const buf = voiceCache.get(key); voiceCache.delete(key); voiceCache.set(key, buf); return buf; }
  const r = await fetch(`https://api.elevenlabs.io/v1/text-to-speech/${encodeURIComponent(EL_VOICE)}?output_format=mp3_22050_32`, {
    method: "POST",
    headers: { "xi-api-key": EL_KEY, "Content-Type": "application/json", Accept: "audio/mpeg" },
    body: JSON.stringify({ text, model_id: EL_MODEL, ...(EL_MODEL.includes("multilingual_v2") ? {} : { language_code: lang }) }),
    signal: AbortSignal.timeout(15_000),
  });
  if (!r.ok) { console.error("voice", r.status, (await r.text()).slice(0, 300)); throw Object.assign(new Error("voice unavailable"), { code: 502 }); }
  const buf = Buffer.from(await r.arrayBuffer());
  voiceCache.set(key, buf);
  if (voiceCache.size > VOICE_CACHE_MAX) voiceCache.delete(voiceCache.keys().next().value);
  return buf;
}

export async function assist(req, res, action, { send, readBody }) {
  const ip = String(req.headers["cf-connecting-ip"] || req.socket.remoteAddress || "?").slice(0, 64);
  if (action === "status" && req.method === "GET") return send(res, 200, { vision: !!NV_KEY, voice: !!EL_KEY, model: NV_KEY ? NV_MODEL : null });
  if (req.method !== "POST") return send(res, 405, { error: "method" });
  let b;
  try { b = JSON.parse((await readBody(req, MAX_IMAGE + 4000)).toString("utf8")); } catch (e) { return send(res, e.code === 413 ? 413 : 400, { error: e.code === 413 ? "too large" : "bad json" }); }
  if (action === "look") {
    if (!NV_KEY) return send(res, 503, { error: "vision not configured" });
    if (!allowed(ip, "look", 30)) return send(res, 429, { error: "slow down" });
    return send(res, 200, await look(b));
  }
  if (action === "say") {
    if (!EL_KEY) return send(res, 503, { error: "voice not configured" });
    if (!allowed(ip, "say", 30)) return send(res, 429, { error: "slow down" });
    const buf = await say(b);
    return send(res, 200, buf, { "Content-Type": "audio/mpeg", "Cache-Control": "private, max-age=86400" });
  }
  return send(res, 404, { error: "not found" });
}
