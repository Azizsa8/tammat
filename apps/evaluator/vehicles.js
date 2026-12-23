// Vehicle data for the evaluation centre and the claims desk, from the US NHTSA vPIC
// database (open, no key): VIN decoding and the models of a make for a year.
//   GET /api/vehicles/decode/:vin
//   GET /api/vehicles/models/:make?year=2024
// vPIC answers are cached in memory for a week; staff sessions only (checked by server.js).
const VPIC = "https://vpic.nhtsa.dot.gov/api/vehicles";
const TTL = 7 * 24 * 3600 * 1000;
const cache = new Map(); // key -> { at, data }

async function cached(key, fn) {
  const hit = cache.get(key);
  if (hit && Date.now() - hit.at < TTL) return hit.data;
  const data = await fn();
  cache.set(key, { at: Date.now(), data });
  if (cache.size > 1000) cache.delete(cache.keys().next().value);
  return data;
}
async function vpic(path) {
  const r = await fetch(`${VPIC}/${path}${path.includes("?") ? "&" : "?"}format=json`, { signal: AbortSignal.timeout(9000) });
  if (!r.ok) throw Object.assign(new Error(`vPIC ${r.status}`), { code: 502 });
  return r.json();
}

// VINs never use I, O or Q. The ninth character is a check digit for North American VINs only,
// so a failed check is reported, not refused.
const VIN_RE = /^[A-HJ-NPR-Z0-9]{17}$/;
const TRANS = { A: 1, B: 2, C: 3, D: 4, E: 5, F: 6, G: 7, H: 8, J: 1, K: 2, L: 3, M: 4, N: 5, P: 7, R: 9, S: 2, T: 3, U: 4, V: 5, W: 6, X: 7, Y: 8, Z: 9 };
const WEIGHTS = [8, 7, 6, 5, 4, 3, 2, 10, 0, 9, 8, 7, 6, 5, 4, 3, 2];
function checkDigitOk(vin) {
  const sum = [...vin].reduce((s, ch, i) => s + (/\d/.test(ch) ? +ch : TRANS[ch]) * WEIGHTS[i], 0);
  const r = sum % 11;
  return (r === 10 ? "X" : String(r)) === vin[8];
}
const val = (v) => (v && v !== "Not Applicable" && v !== "0" ? String(v).trim() : "");

export async function vehicles(req, res, kind, arg, { send }) {
  if (req.method !== "GET") return send(res, 405, { error: "method" });
  try {
    if (kind === "decode") {
      const vin = String(arg || "").toUpperCase();
      if (!VIN_RE.test(vin)) return send(res, 400, { error: "a VIN is 17 letters and digits, without I, O or Q" });
      const r = await cached("vin:" + vin, () => vpic(`DecodeVinValues/${vin}`));
      const x = r.Results?.[0] || {};
      const disp = parseFloat(x.DisplacementL);
      return send(res, 200, {
        vin, checkDigit: checkDigitOk(vin),
        make: val(x.Make), model: val(x.Model), year: val(x.ModelYear), trim: val(x.Trim) || val(x.Series),
        body: val(x.BodyClass), doors: val(x.Doors), drive: val(x.DriveType), fuel: val(x.FuelTypePrimary),
        engine: [val(x.EngineCylinders) && `${val(x.EngineCylinders)} cyl`, Number.isFinite(disp) && disp > 0 ? `${disp.toFixed(1)} L` : "", val(x.EngineModel)].filter(Boolean).join(" · "),
        transmission: val(x.TransmissionStyle), manufacturer: val(x.Manufacturer), plantCountry: val(x.PlantCountry), plantCity: val(x.PlantCity),
        airbags: [val(x.AirBagLocFront), val(x.AirBagLocSide), val(x.AirBagLocCurtain), val(x.AirBagLocKnee)].filter(Boolean),
        adas: { fcw: val(x.ForwardCollisionWarning), aeb: val(x.CIB) || val(x.AutomaticEmergencyBraking), lane: val(x.LaneDepartureWarning), blindSpot: val(x.BlindSpotMon), camera: val(x.RearVisibilitySystem) },
        note: val(x.ErrorCode) && x.ErrorCode !== "0" ? val(x.ErrorText).split(";")[0] : "",
        source: { name: "NHTSA vPIC", url: `${VPIC}/DecodeVinValues/${vin}?format=json` },
      });
    }
    if (kind === "models") {
      const make = String(arg || "").toLowerCase();
      if (!/^[a-z0-9 .-]{2,40}$/.test(make)) return send(res, 400, { error: "bad make" });
      const y = Number(new URL(req.url, "http://x").searchParams.get("year"));
      const year = Number.isInteger(y) && y >= 1990 && y <= new Date().getFullYear() + 1 ? y : new Date().getFullYear();
      const r = await cached(`models:${make}:${year}`, () => vpic(`GetModelsForMakeYear/make/${encodeURIComponent(make)}/modelyear/${year}`));
      const models = [...new Set((r.Results || []).map((m) => String(m.Model_Name || "").trim()).filter(Boolean))].sort((a, b) => a.localeCompare(b));
      return send(res, 200, { make, year, models, source: { name: "NHTSA vPIC", url: `${VPIC}/GetModelsForMakeYear/make/${encodeURIComponent(make)}/modelyear/${year}?format=json` } });
    }
    return send(res, 404, { error: "not found" });
  } catch (e) {
    return send(res, e.code === 502 ? 502 : 504, { error: "the NHTSA service did not answer; try again" });
  }
}
