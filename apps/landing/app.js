/* Tammat landing runtime */
(() => {
  const APK = "https://github.com/Azizsa8/tammat/releases/download/android-latest/tammat.apk";
  const reduced = matchMedia("(prefers-reduced-motion: reduce)").matches;
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v));
  let lang = localStorage.getItem("tm.lang") || "ar";
  const T = (o) => (lang === "ar" ? o.ar : o.en);

  /* ---------- content ---------- */
  const APPS = [
    {
      id: "driver", title: { ar: "تطبيق السائق", en: "Driver app" }, ghost: { ar: "السائق", en: "Driver" },
      text: { ar: "أسئلة السلامة، 13 صورة موجّهة، تفاصيل الحادث وإرسال البلاغ مختوماً. كل هذا من جوالك في دقائق.", en: "Safety questions, 13 guided photos, the accident details and a sealed report, all from your phone in minutes." },
      vis: () => `<div class="phone"><div class="scr">
        <div class="bar"><i></i></div>
        <b style="font-size:15px">${T({ ar: "الصورة 4 من 13", en: "Photo 4 of 13" })}</b>
        <div class="shot"></div>
        <div class="card">${T({ ar: "الزاوية الأمامية اليمين. ابعد خطوتين عشان تطلع السيارة كاملة.", en: "Front-right corner. Step back two paces so the whole car is in frame." })}</div>
        <div class="chips"><span>${T({ ar: "سلامة ✓", en: "Safety ✓" })}</span><span>SHA-256 ✓</span><span>GPS ✓</span></div>
        <div class="btn">${T({ ar: "التقط", en: "Capture" })}</div></div></div>`,
    },
    {
      id: "voice", title: { ar: "المساعد الصوتي", en: "Voice guide" }, ghost: { ar: "صوت", en: "Voice" },
      text: { ar: "يكلمك باللهجة السعودية، يعبّي الحقول وانت تتكلم، ويقول لك وش الصورة الجاية ويتأكد إنها واضحة.", en: "It speaks a Saudi dialect, fills the fields as you talk, and tells you which photo comes next and checks it is clear." },
      vis: () => photo("img/capture.jpg", T({ ar: "«صوّر الصدام الأمامي من قريب»", en: "“Take the front bumper up close”" })),
    },
    {
      id: "najm", title: { ar: "إدارة نجم", en: "Najm administration" }, ghost: { ar: "نجم", en: "Najm" },
      text: { ar: "موظف نجم يستلم ملف كامل: صور موثّقة، موقع، أقوال الطرفين، وإعادة بناء ثلاثية الأبعاد للحادث. القرار يصدر من نجم.", en: "The Najm agent receives a complete file: verified photos, location, both statements and a 3D reconstruction. Najm issues the decision." },
      vis: () => photo("img/najm.jpg", T({ ar: "إعادة بناء ثلاثية الأبعاد · TM-1A891BAE", en: "3D reconstruction · TM-1A891BAE" })),
    },
    {
      id: "insurer", title: { ar: "تطبيق التأمين", en: "Insurer app" }, ghost: { ar: "التأمين", en: "Insurer" },
      text: { ar: "المطالبة توصل مع الأدلة من أول دقيقة. المقيّم يعتمد التقدير، والسائق يشوف الحالة بدون اتصالات.", en: "The claim arrives with its evidence from the first minute. The assessor approves the estimate, and the driver sees the status without calling." },
      vis: () => `<div class="dash"><div class="top"><i></i><i></i><i></i></div><div class="body">
        <b>${T({ ar: "مطالبة", en: "Claim" })} <span class="num">TM-1A891BAE</span></b>
        <div class="line"><span>${T({ ar: "قطع غيار", en: "Parts" })}</span><span class="num">6,450 SAR</span></div>
        <div class="line"><span>${T({ ar: "أجور العمل", en: "Labour" })}</span><span class="num">1,640 SAR</span></div>
        <div class="line"><span>${T({ ar: "ضريبة القيمة المضافة 15%", en: "VAT 15%" })}</span><span class="num">1,214 SAR</span></div>
        <div class="line tot"><span>${T({ ar: "الإجمالي المعتمد", en: "Approved total" })}</span><span class="num">9,304 SAR</span></div>
        <div class="track"><span class="ok"></span><span class="ok"></span><span class="ok"></span><span></span></div></div></div>`,
    },
    {
      id: "towing", title: { ar: "تطبيق السطحات", en: "Towing app" }, ghost: { ar: "السطحة", en: "Towing" },
      text: { ar: "الطلب يطلع من البلاغ مباشرة، أقرب سطحة تقبل، وتشوف وقت الوصول بالدقيقة لين توصل سيارتك للورشة.", en: "The request goes out from the report, the nearest truck accepts, and you see the arrival time to the minute until your car reaches the workshop." },
      vis: () => photo("img/towing.jpg", T({ ar: "السطحة توصل خلال 9 دقائق", en: "Tow truck arriving in 9 min" })),
    },
    {
      id: "workshop", title: { ar: "الصيانة وتوريد القطع", en: "Repair and parts sourcing" }, ghost: { ar: "الورشة", en: "Workshop" },
      text: { ar: "الورشة تستلم الملف، تطلب عروض قطع من أكثر من مورد، وتحدّث 7 مراحل إصلاح تتابعها انت لين التسليم.", en: "The workshop receives the file, requests parts quotes from several suppliers, and updates 7 repair stages you follow until handover." },
      vis: () => photo("img/workshop.jpg", T({ ar: "المرحلة 4 من 7 · تركيب القطع", en: "Stage 4 of 7 · Fitting parts" })),
    },
  ];
  const photo = (src, tag) => `<div class="vis-photo"><img src="${src}" alt="" loading="lazy" /><span class="tag">${tag}</span></div>`;

  const DIALOG = [
    ["ai", "هلا، أنا معك خطوة بخطوة. أول شيء: فيه أحد مصاب؟", "Hi, I'm with you step by step. First: is anyone hurt?"],
    ["me", "لا، الحمد لله.", "No, thank God."],
    ["ai", "زين. إذا تقدر حرّك السيارة على جنب الطريق، ووقف بعيد عن السيارات.", "Good. If you can, move the car to the side of the road and stand away from traffic.", "سلامة ✓ · Safety ✓"],
    ["ai", "الحين بنصوّر. ابدأ بالصدام الأمامي، وابعد شوي عشان تطلع السيارة كاملة.", "Now the photos. Start with the front bumper, and step back so the whole car shows."],
    ["ai", "الصورة واضحة. باقي لنا الزاوية اليمين الأمامية.", "That one's clear. Next is the front-right corner.", "الصور 2 من 13 · Photos 2 of 13"],
    ["ai", "قل لي وش صار بكلامك، وأنا أكتبه.", "Tell me what happened in your own words, and I'll write it down."],
    ["me", "كنت واقف عند الإشارة وصدمني من ورا.", "I was stopped at the light and got hit from behind."],
    ["ai", "تمام، كتبته. وش رقم لوحة السيارة الثانية؟", "Done, I've written it. What's the other car's plate number?", "الوصف ✓ · Statement ✓"],
    ["ai", "خلصنا. راجع البلاغ واضغط إرسال بنفسك، والقرار يصدر من نجم.", "We're done. Review the report and press send yourself. Najm issues the decision.", "جاهز للمراجعة · Ready to review"],
  ];

  const SLIDES = [
    { img: "img/capture.jpg", tab: { ar: "01 صوّر وأرسل", en: "01 Capture and send" }, title: { ar: "01 صوّر وأرسل", en: "01 Capture and send" }, text: { ar: "المساعد يوجّهك لكل صورة، وكل دليل يُختم ببصمة رقمية قبل ما يطلع من جوالك.", en: "The voice guide walks you through every photo, and each piece of evidence is sealed before it leaves your phone." } },
    { img: "img/najm.jpg", tab: { ar: "02 نجم يراجع", en: "02 Najm reviews" }, title: { ar: "02 نجم يستلم ملف كامل", en: "02 Najm receives a complete file" }, text: { ar: "صور موثّقة، موقع دقيق، وإعادة بناء ثلاثية الأبعاد. موظف نجم يراجع ويصدر القرار.", en: "Verified photos, a precise location and a 3D reconstruction. The Najm agent reviews and issues the decision." } },
    { img: "img/towing.jpg", tab: { ar: "03 السطحة", en: "03 Towing" }, title: { ar: "03 السطحة في الطريق", en: "03 The tow truck is on its way" }, text: { ar: "أقرب سطحة تستلم الطلب، وتشوف وقت وصولها، وتوصل سيارتك للورشة المعتمدة.", en: "The nearest tow truck takes the request, you see its arrival time, and it takes your car to the approved workshop." } },
    { img: "img/workshop.jpg", tab: { ar: "04 الإصلاح", en: "04 Repair" }, title: { ar: "04 الإصلاح والتسليم", en: "04 Repair and handover" }, text: { ar: "عروض القطع، موافقة التأمين، ومراحل الإصلاح كلها قدامك لين تستلم سيارتك.", en: "Parts quotes, the insurer's approval and every repair stage in front of you until you collect your car." } },
  ];

  /* ---------- i18n ---------- */
  function splitWords(el, text) {
    el.innerHTML = text.split(" ").map((w, i) => `<span class="w" style="--i:${i}"><span>${w}</span></span> `).join("");
  }
  function applyLang() {
    const html = document.documentElement;
    html.lang = lang; html.dir = lang === "ar" ? "rtl" : "ltr";
    $("#langLabel").textContent = lang === "ar" ? "EN" : "ع";
    $$("[data-ar][data-en]").forEach((el) => {
      const v = el.getAttribute("data-" + lang);
      if (el.classList.contains("split")) splitWords(el, v);
      else if (el.classList.contains("words")) el.innerHTML = v.split(" ").map((w) => `<span class="w">${w}</span>`).join(" ");
      else el.textContent = v;
    });
    buildApps(); buildDialog(); buildSlides();
    tick();
  }

  /* ---------- ecosystem accordion ---------- */
  let appIdx = -1;
  function buildApps() {
    $("#acc").innerHTML = APPS.map((a, i) => `<div class="acc-item" data-i="${i}">
      <button class="acc-head" type="button"><span>${T(a.title)}</span><span class="pm"></span></button>
      <div class="acc-body"><div><p>${T(a.text)}</p><a href="#journey">${T({ ar: "شوف الرحلة كاملة ›", en: "See the full journey ›" })}</a></div></div></div>`).join("");
    $("#appVisual").innerHTML = APPS.map((a, i) => `<div class="vis" data-i="${i}">${a.vis()}</div>`).join("");
    $$(".acc-head").forEach((b) => b.addEventListener("click", () => goApp(+b.parentElement.dataset.i)));
    const keep = appIdx; appIdx = -1; setApp(Math.max(0, keep));
  }
  function setApp(i) {
    if (i === appIdx) return;
    appIdx = i;
    $$(".acc-item").forEach((el) => el.classList.toggle("open", +el.dataset.i === i));
    $$(".vis").forEach((el) => el.classList.toggle("on", +el.dataset.i === i));
    const g = $("#ghostTitle"); g.style.opacity = 0;
    setTimeout(() => { g.textContent = T(APPS[i].ghost); g.style.opacity = 1; }, 180);
  }
  function goApp(i) {
    i = clamp(i, 0, APPS.length - 1);
    const sec = $("#apps");
    const span = sec.offsetHeight - innerHeight;
    scrollTo({ top: sec.offsetTop + span * ((i + 0.5) / APPS.length), behavior: "smooth" });
  }
  $("#appUp").addEventListener("click", () => goApp(appIdx - 1));
  $("#appDown").addEventListener("click", () => goApp(appIdx + 1));

  /* ---------- voice dialog ---------- */
  function buildDialog() {
    $("#dialog").innerHTML = DIALOG.map(([who, ar, en, fill]) =>
      `<li class="${who}">${lang === "ar" ? ar : en}${lang === "ar" ? `<small>${en}</small>` : ""}${fill ? `<span class="fill">${fill}</span>` : ""}</li>`).join("");
  }

  /* ---------- journey slides ---------- */
  let slideIdx = -1;
  function buildSlides() {
    $("#slides").innerHTML = SLIDES.map((s) => `<img src="${s.img}" alt="" loading="lazy" />`).join("");
    $("#tabs").innerHTML = SLIDES.map((s) => `<div class="tab"><span>${T(s.tab)}</span><span class="p"><i></i></span></div>`).join("");
    const keep = slideIdx; slideIdx = -1; setSlide(Math.max(0, keep));
  }
  function setSlide(i) {
    if (i === slideIdx) return;
    slideIdx = i;
    $$("#slides img").forEach((im, k) => im.classList.toggle("on", k === i));
    const card = $("#slideCard"); card.classList.add("swap");
    setTimeout(() => { $("#slideTitle").textContent = T(SLIDES[i].title); $("#slideText").textContent = T(SLIDES[i].text); card.classList.remove("swap"); }, 200);
  }

  /* ---------- scroll engine ---------- */
  const prog = (el) => { const r = el.getBoundingClientRect(); const span = r.height - innerHeight; return span > 0 ? clamp(-r.top / span) : 0; };
  let lastY = 0, ticking = false;
  function tick() {
    ticking = false;
    const y = scrollY;
    // nav: hide on scroll down, show on up; light style over white sections
    const nav = $(".nav");
    nav.classList.toggle("hide", y > lastY && y > 300);
    lastY = y;
    const probe = document.elementFromPoint(innerWidth / 2, 40);
    nav.classList.toggle("light", !!probe?.closest(".maskzone, .words-wrap, .features, .cta"));

    // accordion
    const pa = prog($("#apps"));
    setApp(Math.min(APPS.length - 1, Math.floor(pa * APPS.length)));

    // mask grows from a tile to full screen
    const pm = prog($("#maskzone"));
    const shape = $("#maskShape");
    const e = 1 - Math.pow(1 - clamp(pm / 0.7), 3);
    const vmin = Math.min(innerWidth, innerHeight);
    const startW = vmin * 0.38, endW = innerWidth;
    shape.style.width = startW + (endW - startW) * e + "px";
    shape.style.aspectRatio = "auto";
    shape.style.height = startW + (innerHeight - startW) * e + "px";
    shape.style.borderRadius = (30 - 30 * e) + "%";
    shape.querySelector("img").style.transform = `scale(${1.3 - 0.3 * e})`;
    shape.querySelector(".mask-tick").style.strokeDashoffset = 60 - 60 * clamp(pm / 0.25);
    shape.querySelector(".mask-tick").style.opacity = 1 - clamp((pm - 0.35) / 0.15);

    // words light up one by one
    const words = $$("#words .w");
    const wr = $("#words").getBoundingClientRect();
    const wp = clamp((innerHeight * 0.85 - wr.top) / (wr.height + innerHeight * 0.3));
    const on = Math.round(wp * words.length);
    words.forEach((w, i) => w.classList.toggle("on", i < on));

    // voice dialog
    const pv = prog($("#voice"));
    const lines = $$("#dialog li");
    const shown = Math.ceil(pv * (lines.length + 0.5));
    lines.forEach((li, i) => li.classList.toggle("on", i < shown));
    const lastShown = lines[Math.min(shown, lines.length) - 1];
    voiceSpeaking = !lastShown || lastShown.classList.contains("ai");
    $("#voiceState").textContent = voiceSpeaking ? (lang === "ar" ? "يتكلم" : "Speaking") : (lang === "ar" ? "يسمعك" : "Listening");

    // journey tabs
    const pj = prog($("#journey"));
    const n = SLIDES.length;
    setSlide(Math.min(n - 1, Math.floor(pj * n)));
    $$("#tabs .p i").forEach((bar, i) => { bar.style.transform = `scaleX(${clamp(pj * n - i)})`; });

    // nav active link
    const ids = ["journey", "voice", "apps"];
    let act = "top";
    for (const id of ids) { const r = $("#" + id).getBoundingClientRect(); if (r.top < innerHeight * 0.4 && r.bottom > 0) { act = id; break; } }
    $$(".links a").forEach((a) => a.classList.toggle("on", a.getAttribute("href") === "#" + act));
  }
  const req = () => { if (!ticking) { ticking = true; requestAnimationFrame(tick); } };
  addEventListener("scroll", req, { passive: true });
  addEventListener("resize", req);

  /* ---------- voice orb ---------- */
  let voiceSpeaking = true;
  function orb() {
    const c = $("#orb"); const x = c.getContext("2d");
    let level = 0, t0 = performance.now(), visible = false;
    new IntersectionObserver(([en]) => { visible = en.isIntersecting; if (visible) requestAnimationFrame(frame); }).observe(c);
    function frame(now) {
      if (!visible) return;
      const dpr = Math.min(devicePixelRatio || 1, 2);
      const w = c.clientWidth, h = c.clientHeight;
      if (c.width !== w * dpr) { c.width = w * dpr; c.height = h * dpr; }
      x.setTransform(dpr, 0, 0, dpr, 0, 0);
      x.clearRect(0, 0, w, h);
      const t = (now - t0) / 1000;
      level += ((voiceSpeaking ? 1 : 0.35) - level) * 0.05;
      const cx = w / 2, cy = h / 2, R = Math.min(w, h) * 0.3;
      const g = x.createRadialGradient(cx, cy, R * 0.2, cx, cy, R * 1.8);
      g.addColorStop(0, "rgba(47,191,113,.45)"); g.addColorStop(1, "rgba(47,191,113,0)");
      x.fillStyle = g; x.beginPath(); x.arc(cx, cy, R * 1.8, 0, Math.PI * 2); x.fill();
      for (let k = 0; k < 4; k++) {
        x.beginPath();
        const amp = (6 + k * 4) * level;
        for (let a = 0; a <= Math.PI * 2 + 0.01; a += Math.PI / 90) {
          const r = R + k * 10 + Math.sin(a * (3 + k) + t * (2 + k * 0.7)) * amp + Math.sin(a * 7 - t * 3) * amp * 0.4;
          const px = cx + Math.cos(a) * r, py = cy + Math.sin(a) * r;
          a === 0 ? x.moveTo(px, py) : x.lineTo(px, py);
        }
        x.strokeStyle = k === 0 ? "rgba(255,255,255,.9)" : `rgba(${k % 2 ? "200,164,90" : "47,191,113"},${0.55 - k * 0.1})`;
        x.lineWidth = k === 0 ? 2 : 1.4; x.stroke();
      }
      const core = x.createRadialGradient(cx - R * 0.3, cy - R * 0.3, 2, cx, cy, R);
      core.addColorStop(0, "#4be29a"); core.addColorStop(0.6, "#0a8a4a"); core.addColorStop(1, "#00432a");
      x.fillStyle = core; x.beginPath(); x.arc(cx, cy, R * (0.92 + level * 0.04 * Math.sin(t * 9)), 0, Math.PI * 2); x.fill();
      if (!reduced) requestAnimationFrame(frame);
    }
  }

  /* ---------- reveals ---------- */
  function reveals() {
    const io = new IntersectionObserver((es) => es.forEach((e) => { if (e.isIntersecting) { e.target.classList.add("in"); io.unobserve(e.target); } }), { threshold: 0.2 });
    $$(".reveal").forEach((el) => (reduced ? el.classList.add("in") : io.observe(el)));
  }

  /* ---------- QR ---------- */
  function qr() {
    const box = $("#qr");
    if (!box || typeof window.qrcode !== "function") return;
    const q = window.qrcode(0, "M"); q.addData(APK); q.make();
    box.innerHTML = q.createSvgTag({ cellSize: 3, margin: 0, scalable: true });
  }

  /* ---------- boot ---------- */
  $$("[data-apk]").forEach((a) => (a.href = APK));
  $("#langBtn").addEventListener("click", () => { lang = lang === "ar" ? "en" : "ar"; localStorage.setItem("tm.lang", lang); applyLang(); });
  document.body.classList.add("loading");
  applyLang();
  reveals();
  orb();
  const start = performance.now();
  let finished = false;
  const finish = () => {
    if (finished) return;
    finished = true;
    qr();
    setTimeout(() => {
      $("#loader").classList.add("done");
      document.body.classList.remove("loading");
      document.body.classList.add("ready");
    }, Math.max(0, 1500 - (performance.now() - start)));
  };
  if (document.readyState === "complete") finish(); else addEventListener("load", finish);
  setTimeout(finish, 2600); // never hold the page on a slow network
  addEventListener("load", qr); // QR library may arrive after the cap
})();
