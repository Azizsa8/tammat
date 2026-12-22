"""Approximate coordinates for each city and district in the MCC list, via OpenStreetMap Nominatim.

Writes geo.json: {"City|District": {"lat", "lng", "precision": "district"|"city"}, "City|": {...}}.
Cached: re-running only looks up what is missing. Nominatim allows 1 request a second.
These are area centres, not shop addresses, so the app shows distances as approximate.
"""
import csv, json, os, sys, time, urllib.parse, urllib.request
sys.stdout.reconfigure(encoding="utf-8")

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "geo.json")
UA = "tammat-workshop-directory/1.0 (prototype build script)"
SA = dict(min_lat=16.0, max_lat=32.6, min_lng=34.4, max_lng=55.7)

def look(q):
    url = "https://nominatim.openstreetmap.org/search?" + urllib.parse.urlencode({"q": q, "format": "json", "limit": 1, "countrycodes": "sa"})
    req = urllib.request.Request(url, headers={"User-Agent": UA, "Accept-Language": "en"})
    for attempt in range(3):
        try:
            d = json.loads(urllib.request.urlopen(req, timeout=20).read())
            time.sleep(1.1)
            if not d: return None
            lat, lng = float(d[0]["lat"]), float(d[0]["lon"])
            if SA["min_lat"] <= lat <= SA["max_lat"] and SA["min_lng"] <= lng <= SA["max_lng"]: return lat, lng
            return None
        except Exception as e:
            print("  lookup error:", q, type(e).__name__, e)
            time.sleep(3 * (attempt + 1))
    return None

def main():
    geo = json.load(open(OUT, encoding="utf-8")) if os.path.exists(OUT) else {}
    rows = list(csv.DictReader(open(os.path.join(HERE, "mcc-ws-tammat.csv"), encoding="utf-8-sig")))
    cities = {}
    pairs = set()
    for r in rows:
        c_en, c_ar, region = r["show-isEnglish 3"].strip().title(), r["show-isArabic 3"].strip(), r["show-isEnglish 2"].strip()
        cities[c_en] = (c_ar, region)
        d_en, d_ar = r["show-isEnglish 4"].strip(), r["show-isArabic 4"].strip()
        if d_en or d_ar: pairs.add((c_en, d_en, d_ar))
    miss = 0
    for c_en, (c_ar, region) in sorted(cities.items()):
        k = f"{c_en}|"
        if k in geo: continue
        p = look(f"{c_ar}, السعودية") or look(f"{c_en}, {region}, Saudi Arabia")
        if p: geo[k] = {"lat": round(p[0], 5), "lng": round(p[1], 5), "precision": "city"}
        else: miss += 1; print("city not found:", c_en, c_ar)
        json.dump(geo, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=0)
    for c_en, d_en, d_ar in sorted(pairs):
        k = f"{c_en}|{d_en}"
        if k in geo: continue
        c_ar = cities[c_en][0]
        p = look(f"{d_ar}، {c_ar}") or (look(f"{d_en}, {c_en}, Saudi Arabia") if d_en else None)
        city = geo.get(f"{c_en}|")
        # A district result far from its city is a namesake elsewhere: fall back to the city.
        if p and city and (abs(p[0] - city["lat"]) > 0.6 or abs(p[1] - city["lng"]) > 0.6): p = None
        if p: geo[k] = {"lat": round(p[0], 5), "lng": round(p[1], 5), "precision": "district"}
        else: miss += 1
        json.dump(geo, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=0)
    json.dump(geo, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, indent=0)
    print(f"{len(geo)} places, {miss} not found (those use the city centre)")

if __name__ == "__main__":
    main()
