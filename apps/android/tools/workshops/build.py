"""Builds the workshop directory the driver app ships with.

Inputs (all in this folder):
  mcc-ws-tammat.csv        the MCC list of certified workshops (name, services, region, city, district)
  tawuniya-network.csv     repair workshops Tawuniya lists as covered on tawuniya.com (network coverage)
  aletihad-network.csv     repair centres Al Etihad lists on aletihad.sa/workshoplist
  geo.json                 approximate coordinates for each city and district (geocode.py writes it)

Output:
  ../../app/src/main/assets/workshops.json

An insurer "accepts" a certified workshop when the workshop's name contains one of that insurer's
brand keys below. Every key comes from a line on the insurer's own published list, and the match is
kept in the output (acceptedBy[].source) so it can be checked. Brand-level: when an insurer lists a
company, all of that company's certified branches count, because insurers contract the company.
"""
import csv, json, re, os, sys, hashlib

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "..", "app", "src", "main", "assets", "workshops.json")

NORM = str.maketrans({"أ": "ا", "إ": "ا", "آ": "ا", "ة": "ه", "ى": "ي", "ؤ": "و", "ئ": "ي", "ـ": ""})
def norm(s): return re.sub(r"\s+", " ", re.sub(r"[^\w\s]", " ", (s or "").translate(NORM))).strip()

# insurer id -> [(brand key as it appears in MCC names, the insurer's own list entry it comes from, city or None)]
# A city limits a key whose words are too common to match on alone.
INSURERS = {
    "tawuniya": {"ar": "التعاونية", "en": "Tawuniya", "source": "tawuniya.com/ar/individuals/customer-service/network-coverage", "keys": [
        ("نسمات المستقبل", "مركز نسمات المستقبل لصيانة المركبات", None),
        ("امان السريع", "شركة امان السريع للسيارات", None),
        ("الملحم لخدمات السيارات", "شركة الملحم لخدمة المركبات", None),
        ("الاتفاق القديم", "ورشة الاتفاق لصيانة المركبات", "الجبيل"),
        ("زهره الوفاء", "ورشة زهرة الوفاء", None),
        ("منيف عامر عبدالله النهدي", "ورشة منيف النهدي", None),
        ("سبع نجوم لصيانه", "مركز سبع نجوم لصيانة المركبات", "تبوك"),
        ("الفاو التقني", "مركز الفاو التقني لصيانة المركبات", None),
        ("اواصر العالميه", "أواصر العالمية", None),
        ("ماجد غلاب", "ورشة ماجد غلاب العمري لصيانة المركبات", None),
        ("سلطان احمد محمد الجويعي", "ورشة سلطان احمد", "الرياض"),
    ]},
    "aletihad": {"ar": "الاتحاد", "en": "Al Etihad", "source": "aletihad.sa/workshoplist", "keys": [
        ("امان السريع", "شركة أمان السريع المحدودة", None),
        ("بابقي", "شركة سالم صالح بابقى", None),
        ("عبداللطيف جميل لاعمال السمكره", "عبداللطيف جميل لاعمال السمكرة والدهان", None),
        ("خريطه السياره", "خريطة السيارة لصيانة السيارات", None),
        ("الجياد الابيض", "شركة الجياد الابيض التجارية", None),
        ("البراهيم لصيانه", "ماهر بن عبدالله بن عيسى البراهيم", "الاحساء"),
        ("دغمل", "شركة دغمل للتجارة", None),
        ("الفاتخ", "ورشة الفاتخ لصيانة السيارات", None),
        ("الربيع المميزه", "شركة الربيع المميزة للسيارات", None),
        ("سهم العز", "مجموعة سهم العز لصيانة السيارات", None),
        ("عصر الصوره", "مؤسسة عصر الصوره لصيانة السيارات", None),
        ("حسن الصواط", "شركة حسن الصواط لصيانة السيارات", None),
        ("الزقدي", "شركة عبدالله الزقدي وشركاه", None),
        ("الفاو التقني", "مركز الفاو التقني لصيانة السيارات", None),
        ("افاق الحديثه", "ورشة أفاق الحديثة لمكينيكا السيارات", None),
        ("امصار السعوديه", "مؤسسة أمصار السعودية لصيانة السيارات", None),
        ("ركن المعتز", "ورشة ركن المعتز لصيانة السيارات", None),
        ("الخليجيه للسيارات", "الشركة الخليجية للسيارات", None),
        ("سحاب الخزامي", "ورشة سحاب الخزامى لصيانة السيارات", None),
        ("كروه للتشغيل", "مؤسسة كروة للتشغيل والصيانة", None),
        ("اريج الصفوه", "شركة أريج الصفوة لخدمات السيارات", None),
        ("عربيه الحزم", "مركز عربية الحزم لصيانة السيارات", None),
        ("السياره المحترفه", "مركز السيارة المحترفة لصيانه السيارات", None),
        ("القوه التقنيه", "مؤسسة القوة التقنية لصيانة المعدات", None),
        ("شركه محركات", "شركة محركات المحدودة", None),
        ("سبع نجوم لصيانه", "سبع نجوم لصيانة السيارات", "تبوك"),
    ]},
}

# The 13 MCC service categories. Anything else in the column is free text left by a workshop.
SERVICES = {
    "Vehicle denting": ("body", "سمكرة", "Bodywork"), "Paint": ("paint", "دهان", "Paint"),
    "Mechanics": ("mech", "ميكانيكا", "Mechanics"), "Electricity": ("elec", "كهرباء", "Electrical"),
    "Conditioning systems": ("ac", "تكييف", "A/C"), "Engine cooling systems": ("cool", "تبريد المحرك", "Engine cooling"),
    "Oil Change and Tires": ("oil", "زيوت وإطارات", "Oil & tyres"), "Electronics systems": ("ecu", "إلكترونيات", "Electronics"),
    "Lighting systems": ("light", "إنارة", "Lighting"), "Vehicle modification": ("mod", "تعديل المركبات", "Modification"),
    "Hybrid vehicles": ("hybrid", "هجينة", "Hybrid"), "Glass repair and installation": ("glass", "زجاج", "Glass"),
    "Motorcycle repair": ("moto", "دراجات نارية", "Motorcycles"),
}

def city_ok(row_city, key_city):
    return key_city is None or norm(key_city) in norm(row_city) or norm(row_city) in norm(key_city)

def main():
    geo = json.load(open(os.path.join(HERE, "geo.json"), encoding="utf-8")) if os.path.exists(os.path.join(HERE, "geo.json")) else {}
    rows = list(csv.DictReader(open(os.path.join(HERE, "mcc-ws-tammat.csv"), encoding="utf-8-sig")))
    out, seen = [], set()
    for r in rows:
        name = r["title"].strip()
        city_ar, city_en = r["show-isArabic 3"].strip(), r["show-isEnglish 3"].strip().title()
        dist_ar, dist_en = r["show-isArabic 4"].strip(), r["show-isEnglish 4"].strip()
        key = (norm(name), norm(city_ar), norm(dist_ar))
        if key in seen: continue  # the export repeats some rows verbatim
        seen.add(key)
        services = []
        for part in r["show-isEnglish"].split(" - "):
            s = SERVICES.get(part.strip())
            if s and s[0] not in services: services.append(s[0])
        accepted = []
        n = norm(name)
        for ins, spec in INSURERS.items():
            for k, src, kc in spec["keys"]:
                if norm(k) in n and city_ok(city_ar, kc):
                    accepted.append({"insurer": ins, "source": src}); break
        g = geo.get(f"{city_en}|{dist_en}") or geo.get(f"{city_en}|")
        wid = "ws-" + hashlib.sha1("|".join(key).encode()).hexdigest()[:10]
        out.append({
            "id": wid, "name": name, "region": {"ar": r["show-isArabic 2"].strip(), "en": r["show-isEnglish 2"].strip()},
            "city": {"ar": city_ar, "en": city_en}, "district": {"ar": dist_ar, "en": dist_en} if dist_ar or dist_en else None,
            "services": services, "acceptedBy": accepted,
            "lat": g["lat"] if g else None, "lng": g["lng"] if g else None,
            "geoPrecision": (g["precision"] if g else None),
        })
    doc = {
        "source": "MCC certified workshops list (mcc-ws-tammat.csv), insurer networks as published by each insurer",
        "builtAt": __import__("datetime").date.today().isoformat(),
        "insurers": {k: {"ar": v["ar"], "en": v["en"], "source": v["source"]} for k, v in INSURERS.items()},
        "services": {v[0]: {"ar": v[1], "en": v[2]} for v in SERVICES.values()},
        "workshops": out,
    }
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    json.dump(doc, open(OUT, "w", encoding="utf-8"), ensure_ascii=False, separators=(",", ":"))
    print(f"{len(out)} workshops -> {os.path.normpath(OUT)}")
    for ins in INSURERS:
        hits = [w for w in out if any(a["insurer"] == ins for a in w["acceptedBy"])]
        print(f"  {ins}: {len(hits)} certified branches accepted")
        if "-v" in sys.argv:
            for w in hits: print("     ", w["name"], "|", w["city"]["ar"])
    print("  with coordinates:", sum(1 for w in out if w["lat"] is not None))

if __name__ == "__main__":
    main()
