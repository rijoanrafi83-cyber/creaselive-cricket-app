import { initializeApp } from "https://www.gstatic.com/firebasejs/10.14.1/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  onAuthStateChanged,
  signOut
} from "https://www.gstatic.com/firebasejs/10.14.1/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  setDoc,
  updateDoc,
  deleteDoc,
  writeBatch,
  query,
  orderBy,
  onSnapshot,
  serverTimestamp
} from "https://www.gstatic.com/firebasejs/10.14.1/firebase-firestore.js";
import { FIREBASE_CONFIG, FIRESTORE_DATABASE_ID } from "./firebase-config.js";

// Initialize Firebase pointing to the exact same project & named Firestore database as Android.
const app = initializeApp(FIREBASE_CONFIG);
const auth = getAuth(app);
const db = getFirestore(app, FIRESTORE_DATABASE_ID);
const googleProvider = new GoogleAuthProvider();

// Register Service Worker for fast offline-ready shell on iPhone/Android.
if ("serviceWorker" in navigator) {
  window.addEventListener("load", () => {
    navigator.serviceWorker.register("./sw.js").catch(() => {});
  });
}

// ---------- Localization ----------
const I18N = {
  bn: {
    dir: "ltr",
    locale: "bn-BD",
    tabMatches: "ম্যাচ",
    tabScore: "স্কোর",
    tabFeed: "কমেন্ট্রি",
    tabSettings: "সেটিংস",
    subtitle: "iPhone ও Android লাইভ সিঙ্ক",
    signInTitle: "CreaseLive-এ স্বাগতম",
    signInSub: "Android অ্যাপের একই Google অ্যাকাউন্ট দিয়ে সাইন ইন করলে সব ম্যাচ, স্কোরকার্ড ও কমেন্ট্রি দুই ফোনেই রিয়েল-টাইমে সিঙ্ক হবে।",
    signInBtn: "Google দিয়ে সাইন ইন করুন",
    newMatch: "+ নতুন ম্যাচ",
    noMatches: "এখনো কোনো ম্যাচ নেই। উপরের বোতামে ট্যাপ করে নতুন ম্যাচ শুরু করুন।",
    selectMatchFirst: "প্রথমে একটি ম্যাচ নির্বাচন করুন।",
    swapStrike: "স্ট্রাইক বদল",
    changeBowler: "বোলার বদল",
    undo: "আগের বল বাতিল",
    start2nd: "২য় ইনিংস শুরু করুন",
    deleteMatch: "ম্যাচ মুছুন",
    batting: "ব্যাটিং",
    bowling: "বোলিং",
    fow: "উইকেট পতন",
    extras: "অতিরিক্ত",
    thisOver: "এই ওভার",
    noBallsYet: "এখনো কোনো বলের কমেন্ট্রি নেই।",
    freeHit: "ফ্রি হিট — শুধু রান আউট সম্ভব!",
    needBowler: "নতুন ওভারের জন্য পরের বোলার নির্বাচন করুন।",
    language: "ভাষা",
    theme: "থিম",
    dark: "ডার্ক",
    light: "লাইট",
    voice: "ভয়েস কমেন্ট্রি",
    on: "চালু",
    off: "বন্ধ",
    installTitle: "iPhone-এ অ্যাপ হিসেবে যোগ করুন",
    installBody: "Safari-তে নিচের Share বোতামে ট্যাপ করে 'Add to Home Screen' → 'Add' দিন। কোনো সাইডলোড বা Mac লাগবে না।",
    signOutBtn: "সাইন আউট",
    wicketTitle: "উইকেট রেকর্ড করুন",
    wicketType: "আউটের ধরন",
    fielderLabel: "ফিল্ডার / উইকেটকিপার (ঐচ্ছিক)",
    newBatterLabel: "নতুন ব্যাটার",
    cancel: "বাতিল",
    confirm: "নিশ্চিত করুন",
    createMatch: "ম্যাচ শুরু করুন",
    teamA: "টিম ১-এর নাম",
    teamB: "টিম ২-এর নাম",
    venue: "ভেন্যু",
    format: "ফরম্যাট",
    overs: "মোট ওভার",
    tossWinner: "টস জিতেছে",
    tossDecision: "সিদ্ধান্ত",
    batFirst: "প্রথমে ব্যাটিং",
    bowlFirst: "প্রথমে বোলিং",
    opener1: "ওপেনার ১",
    opener2: "ওপেনার ২",
    openingBowler: "শুরুর বোলার",
    squadAOptional: "টিম ১ স্কোয়াড (ঐচ্ছিক, কমা দিয়ে লিখুন)",
    squadBOptional: "টিম ২ স্কোয়াড (ঐচ্ছিক, কমা দিয়ে লিখুন)",
    extraRunsTitle: "অতিরিক্ত রান",
    runsOffBat: "ব্যাট থেকে রান",
    totalExtras: "অতিরিক্ত রান"
  },
  en: {
    dir: "ltr",
    locale: "en-US",
    tabMatches: "Matches",
    tabScore: "Score",
    tabFeed: "Feed",
    tabSettings: "Settings",
    subtitle: "iPhone & Android Live Sync",
    signInTitle: "Welcome to CreaseLive",
    signInSub: "Sign in with the same Google account used on Android to sync all matches, scorecards, and live commentary on both phones.",
    signInBtn: "Sign in with Google",
    newMatch: "+ New Match",
    noMatches: "No matches yet. Tap above to start a new match.",
    selectMatchFirst: "Select a match first.",
    swapStrike: "Swap Strike",
    changeBowler: "Bowler",
    undo: "Undo",
    start2nd: "Start 2nd Innings",
    deleteMatch: "Delete Match",
    batting: "Batting",
    bowling: "Bowling",
    fow: "Fall of Wickets",
    extras: "Extras",
    thisOver: "This Over",
    noBallsYet: "No commentary recorded yet.",
    freeHit: "FREE HIT — Only Run Out allowed!",
    needBowler: "Select a bowler for the next over.",
    language: "Language",
    theme: "Theme",
    dark: "Dark",
    light: "Light",
    voice: "Voice Commentary",
    on: "On",
    off: "Off",
    installTitle: "Install on iPhone Home Screen",
    installBody: "In Safari, tap Share → 'Add to Home Screen' → 'Add'. Runs full screen with no sideloading or Mac required.",
    signOutBtn: "Sign Out",
    wicketTitle: "Record Wicket",
    wicketType: "Dismissal Type",
    fielderLabel: "Fielder / Keeper (optional)",
    newBatterLabel: "New Batter",
    cancel: "Cancel",
    confirm: "Confirm",
    createMatch: "Start Match",
    teamA: "Team 1 Name",
    teamB: "Team 2 Name",
    venue: "Venue",
    format: "Format",
    overs: "Total Overs",
    tossWinner: "Toss Winner",
    tossDecision: "Decision",
    batFirst: "Bat First",
    bowlFirst: "Bowl First",
    opener1: "Opener 1",
    opener2: "Opener 2",
    openingBowler: "Opening Bowler",
    squadAOptional: "Team 1 Squad (optional, comma separated)",
    squadBOptional: "Team 2 Squad (optional, comma separated)",
    extraRunsTitle: "Extras Runs",
    runsOffBat: "Runs off bat",
    totalExtras: "Extra runs"
  },
  hi: {
    dir: "ltr",
    locale: "hi-IN",
    tabMatches: "मैच",
    tabScore: "स्कोर",
    tabFeed: "कमेंट्री",
    tabSettings: "सेटिंग्स",
    subtitle: "iPhone और Android लाइव सिंक",
    signInTitle: "CreaseLive में स्वागत है",
    signInSub: "Android वाले Google खाते से साइन इन करें और दोनों फ़ोन पर मैच, स्कोरकार্ড व कमेंट्री सिंक करें।",
    signInBtn: "Google से साइन इन करें",
    newMatch: "+ नया मैच",
    noMatches: "अभी कोई मैच नहीं है। ऊपर टैप करके शुरू करें।",
    selectMatchFirst: "पहले कोई मैच चुनें।",
    swapStrike: "स्ट्राइक बदलें",
    changeBowler: "गेंदबाज़ बदलें",
    undo: "पिछली गेंद हटाएँ",
    start2nd: "दूसरी पारी शुरू करें",
    deleteMatch: "मैच हटाएँ",
    batting: "बल्लेबाज़ी",
    bowling: "गेंदबाज़ी",
    fow: "विकेट पतन",
    extras: "अतिरिक्त",
    thisOver: "यह ओवर",
    noBallsYet: "अभी कोई कमेंट्री नहीं है।",
    freeHit: "फ्री हिट — केवल रन आउट संभव!",
    needBowler: "अगले ओवर के लिए गेंदबाज़ चुनें।",
    language: "भाषा",
    theme: "थीम",
    dark: "डार्क",
    light: "लाइट",
    voice: "वॉइस कमेंट्री",
    on: "चालू",
    off: "बंद",
    installTitle: "iPhone होम स्क्रीन पर जोड़ें",
    installBody: "Safari में Share दबाकर 'Add to Home Screen' → 'Add' चुनें।",
    signOutBtn: "साइन आउट",
    wicketTitle: "विकेट दर्ज करें",
    wicketType: "आउट का प्रकार",
    fielderLabel: "फील्डर / कीपर (वैकल्पिक)",
    newBatterLabel: "नया बल्लेबाज़",
    cancel: "रद्द करें",
    confirm: "पुष्टि करें",
    createMatch: "मैच शुरू करें",
    teamA: "टीम 1 का नाम",
    teamB: "टीम 2 का नाम",
    venue: "मैदान",
    format: "फ़ॉर्मेट",
    overs: "कुल ओवर",
    tossWinner: "टॉस विजेता",
    tossDecision: "निर्णय",
    batFirst: "पहले बल्लेबाज़ी",
    bowlFirst: "पहले गेंदबाज़ी",
    opener1: "ओपनर 1",
    opener2: "ओपनर 2",
    openingBowler: "शुरुआती गेंदबाज़",
    squadAOptional: "टीम 1 स्क्वॉड (वैकल्पिक, कॉमा से लिखें)",
    squadBOptional: "टीम 2 स्क्वॉड (वैकल्पिक, कॉमा से लिखें)",
    extraRunsTitle: "अतिरिक्त रन",
    runsOffBat: "बल्ले से रन",
    totalExtras: "अतिरिक्त रन"
  },
  ur: {
    dir: "rtl",
    locale: "ur-PK",
    tabMatches: "میچز",
    tabScore: "اسکور",
    tabFeed: "کمنٹری",
    tabSettings: "سیٹنگز",
    subtitle: "iPhone اور Android لائیو سنک",
    signInTitle: "CreaseLive میں خوش آمدید",
    signInSub: "Android والے Google اکاؤنٹ سے سائن ان کریں تاکہ دونوں فون پر میچ اور اسکور سنک رہیں۔",
    signInBtn: "Google سے سائن ان کریں",
    newMatch: "+ نیا میچ",
    noMatches: "ابھی کوئی میچ نہیں ہے۔ اوپر ٹیپ کر کے شروع کریں۔",
    selectMatchFirst: "پہلے ایک میچ منتخب کریں۔",
    swapStrike: "اسٹرائیک بدلیں",
    changeBowler: "بولر بدلیں",
    undo: "پچھلی گیند ختم",
    start2nd: "دوسری اننگز شروع",
    deleteMatch: "میچ حذف کریں",
    batting: "بیٹنگ",
    bowling: "بولنگ",
    fow: "وکٹوں کا گرنا",
    extras: "ایکسٹرا",
    thisOver: "یہ اوور",
    noBallsYet: "ابھی کوئی کمنٹری موجود نہیں۔",
    freeHit: "فری ہٹ — صرف رن آؤٹ ممکن!",
    needBowler: "اگلے اوور کے لیے بولر منتخب کریں۔",
    language: "زبان",
    theme: "تھیم",
    dark: "ڈارک",
    light: "لائٹ",
    voice: "وائس کمنٹری",
    on: "آن",
    off: "آف",
    installTitle: "iPhone ہوم اسکرین پر شامل کریں",
    installBody: "Safari میں Share دبا کر 'Add to Home Screen' → 'Add' منتخب کریں۔",
    signOutBtn: "سائن آؤٹ",
    wicketTitle: "وکٹ درج کریں",
    wicketType: "آؤٹ کی قسم",
    fielderLabel: "فیلڈر / کیپر (اختیاری)",
    newBatterLabel: "نیا بیٹر",
    cancel: "منسوخ",
    confirm: "تصدیق",
    createMatch: "میچ شروع کریں",
    teamA: "ٹیم 1 کا نام",
    teamB: "ٹیم 2 کا نام",
    venue: "میدان",
    format: "فارمیٹ",
    overs: "کل اوورز",
    tossWinner: "ٹاس جیتنے والی ٹیم",
    tossDecision: "فیصلہ",
    batFirst: "پہلے بیٹنگ",
    bowlFirst: "پہلے بولنگ",
    opener1: "اوپنر 1",
    opener2: "اوپنر 2",
    openingBowler: "شروع کا بولر",
    squadAOptional: "ٹیم 1 اسکواڈ (اختیاری، کوما سے لکھیں)",
    squadBOptional: "ٹیم 2 اسکواڈ (اختیاری، کوما سے لکھیں)",
    extraRunsTitle: "ایکسٹرا رنز",
    runsOffBat: "بیٹ سے رنز",
    totalExtras: "اضافی رنز"
  }
};

// ---------- App State ----------
const state = {
  user: null,
  authChecked: false,
  tab: "matches",
  lang: localStorage.getItem("cl_lang") || "bn",
  theme: localStorage.getItem("cl_theme") || "dark",
  voiceEnabled: localStorage.getItem("cl_voice") !== "0",
  matches: [],
  selectedMatchId: localStorage.getItem("cl_match") || null,
  balls: [],
  isScoring: false,
  unsubMatches: null,
  unsubBalls: null
};

const t = (key) => (I18N[state.lang] || I18N.en)[key] || I18N.en[key] || key;

// Safe DOM helper (never uses innerHTML on untrusted data).
function el(tag, attrs = {}, ...children) {
  const node = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs || {})) {
    if (v === null || v === undefined || v === false) continue;
    if (k === "class") node.className = v;
    else if (k === "text") node.textContent = String(v);
    else if (k.startsWith("on") && typeof v === "function") node.addEventListener(k.slice(2), v);
    else node.setAttribute(k, String(v));
  }
  for (const child of children.flat()) {
    if (child === null || child === undefined || child === false) continue;
    node.appendChild(typeof child === "string" ? document.createTextNode(child) : child);
  }
  return node;
}

let toastTimer = null;
function showToast(msg) {
  const node = document.getElementById("toast");
  node.textContent = msg;
  node.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => node.classList.add("hidden"), 3200);
}

function applyThemeAndLang() {
  document.body.classList.toggle("theme-light", state.theme === "light");
  document.body.classList.toggle("theme-dark", state.theme !== "light");
  const langCfg = I18N[state.lang] || I18N.bn;
  document.documentElement.lang = state.lang;
  document.documentElement.dir = langCfg.dir;
  document.getElementById("topbar-subtitle").textContent = t("subtitle");
  document.getElementById("btn-voice").classList.toggle("muted", !state.voiceEnabled);
  document.querySelectorAll("[data-i18n]").forEach((node) => {
    node.textContent = t(node.getAttribute("data-i18n"));
  });
}

// ---------- Natural Speech Synthesis (Web Speech API) ----------
function expandLegacyDismissals(raw, lang) {
  let text = String(raw || "")
    .replaceAll("[FREE HIT]", "Free hit.")
    .replaceAll(" — ", ", ")
    .replaceAll("-এর", " এর")
    .replaceAll("-কে", " কে");

  text = text.replace(/\bc\s*&\s*b\s+([^!.,।۔()]+)/gi, (_, bw) => {
    const b = bw.trim();
    if (lang === "bn") return `নিজেই দুর্দান্ত ক্যাচ ধরলেন ${b}`;
    if (lang === "hi") return `खुद ही शानदार कैच पकड़ा ${b} ने`;
    if (lang === "ur") return `خود ہی شاندار کیچ پکڑا ${b} نے`;
    return `caught and bowled by ${b}`;
  });
  text = text.replace(/\bc\s+([^!.,।۔()]+?)\s+b\s+([^!.,।۔()]+)/gi, (_, f, bw) => {
    const fi = f.trim();
    const b = bw.trim();
    if (lang === "bn") return `${b} এর বলে দারুণ একটা ক্যাচ ধরলেন ${fi}`;
    if (lang === "hi") return `${b} की गेंद पर ${fi} ने शानदार कैच पकड़ा`;
    if (lang === "ur") return `${b} کی گیند پر ${fi} نے شاندار کیچ پکڑا`;
    return `caught by ${fi} off ${b}`;
  });
  text = text.replace(/\bb\s+([^!.,।۔()]+)/g, (_, bw) => {
    const b = bw.trim();
    if (lang === "bn") return `বোল্ড বাই ${b}`;
    if (lang === "hi") return `बोल्ड बाय ${b}`;
    if (lang === "ur") return `بولڈ بائی ${b}`;
    return `bowled by ${b}`;
  });
  return text.replace(/\//g, " ");
}

function speakText(text) {
  if (!("speechSynthesis" in window) || !text) return;
  try {
    window.speechSynthesis.cancel();
    const cleaned = expandLegacyDismissals(text, state.lang);
    const utt = new SpeechSynthesisUtterance(cleaned);
    const locale = (I18N[state.lang] || I18N.en).locale;
    utt.lang = locale;
    utt.rate = 0.94;
    utt.pitch = 1.0;
    const voices = window.speechSynthesis.getVoices() || [];
    const match = voices.find((v) => v.lang && v.lang.toLowerCase().startsWith(state.lang));
    if (match) utt.voice = match;
    window.speechSynthesis.speak(utt);
  } catch (_) {}
}

// ---------- MatchSnapshotCodec (100% compatible with Android) ----------
function decodeInnings(o = {}, fallbackNum = 1) {
  return {
    n: o.n ?? fallbackNum,
    bt: o.bt || "Team A",
    blt: o.blt || "Team B",
    bc: o.bc || "TMA",
    blc: o.blc || "TMB",
    r: o.r || 0,
    w: o.w || 0,
    lb: o.lb || 0,
    wd: o.wd || 0,
    nb: o.nb || 0,
    by: o.by || 0,
    lby: o.lby || 0,
    pen: o.pen || 0,
    sn: o.sn || "Opener 1",
    nsn: o.nsn || "Opener 2",
    cbn: o.cbn || "Bowler 1",
    pbn: o.pbn || "",
    fh: Boolean(o.fh),
    col: Array.isArray(o.col) ? [...o.col] : [],
    cor: o.cor || 0,
    cot: o.cot || 0,
    cow: o.cow || 0,
    coex: Boolean(o.coex),
    pr: o.pr || 0,
    pb: o.pb || 0,
    ltm: o.ltm || 0,
    drsb: o.drsb ?? 2,
    drsw: o.drsw ?? 2,
    dec: Boolean(o.dec),
    cmp: Boolean(o.cmp),
    bat: Array.isArray(o.bat) ? o.bat.map((b) => ({ ...b })) : [],
    bwl: Array.isArray(o.bwl) ? o.bwl.map((bw) => ({ ...bw })) : [],
    fow: Array.isArray(o.fow) ? o.fow.map((f) => ({ ...f })) : [],
    ovs: Array.isArray(o.ovs) ? o.ovs.map((ov) => ({ ...ov, lbl: [...(ov.lbl || [])] })) : [],
    shots: Array.isArray(o.shots) ? o.shots.map((s) => ({ ...s })) : [],
    phs: Array.isArray(o.phs) ? o.phs.map((p) => ({ ...p })) : []
  };
}

function decodeSnapshot(jsonStr) {
  try {
    const root = JSON.parse(jsonStr || "{}");
    if (!root || !root.innings1) return null;
    return {
      activeInningsNumber: root.activeInningsNumber || 1,
      nextSequence: root.nextSequence || 1,
      needNewBowler: Boolean(root.needNewBowler),
      superOver: Boolean(root.superOver),
      pitch: root.pitch || "Balanced Track",
      umpires: root.umpires || "",
      sqA: Array.isArray(root.sqA) ? [...root.sqA] : [],
      sqB: Array.isArray(root.sqB) ? [...root.sqB] : [],
      innings1: decodeInnings(root.innings1, 1),
      innings2: root.innings2 ? decodeInnings(root.innings2, 2) : null,
      history: Array.isArray(root.history) ? [...root.history] : []
    };
  } catch (_) {
    return null;
  }
}

function encodeSnapshot(snap, includeHistory = true) {
  const out = {
    activeInningsNumber: snap.activeInningsNumber,
    nextSequence: snap.nextSequence,
    needNewBowler: Boolean(snap.needNewBowler),
    superOver: Boolean(snap.superOver),
    pitch: snap.pitch || "Balanced Track",
    umpires: snap.umpires || "",
    sqA: snap.sqA || [],
    sqB: snap.sqB || [],
    innings1: snap.innings1
  };
  if (snap.innings2) out.innings2 = snap.innings2;
  if (includeHistory) {
    const frames = (snap.history || []).slice(-6);
    while (frames.length > 0) {
      out.history = frames;
      const raw = JSON.stringify(out);
      if (raw.length <= 300000) return raw;
      frames.shift();
    }
    out.history = [];
  }
  return JSON.stringify(out);
}

const oversText = (legalBalls) => `${Math.floor(legalBalls / 6)}.${legalBalls % 6}`;
const runRate = (runs, legalBalls) => (legalBalls > 0 ? (runs / (legalBalls / 6)).toFixed(2) : "0.00");
const extrasTotal = (inn) => (inn.wd || 0) + (inn.nb || 0) + (inn.by || 0) + (inn.lby || 0) + (inn.pen || 0);
const activeInnings = (snap) => (snap.activeInningsNumber === 2 && snap.innings2 ? snap.innings2 : snap.innings1);
const makeCode = (name, fallback) => {
  const clean = (name || "").trim().replace(/[^A-Za-z0-9\s]/g, "");
  const parts = clean.split(/\s+/).filter(Boolean);
  if (parts.length >= 2) return (parts[0][0] + parts[1][0] + (parts[2]?.[0] || "")).toUpperCase().slice(0, 4);
  if (parts.length === 1) return parts[0].toUpperCase().slice(0, 3);
  return fallback;
};
const safeId = () => "m_" + (crypto.randomUUID ? crypto.randomUUID().replaceAll("-", "") : Math.random().toString(36).slice(2) + Date.now().toString(36)).slice(0, 16);

// ---------- Cricket Engine (matches Android MCC rules) ----------
function ensureBatter(inn, name) {
  let b = inn.bat.find((x) => x.nm === name);
  if (!b) {
    b = { nm: name, r: 0, b: 0, f4: 0, f6: 0, out: false, dt: "not out", a50: false, a100: false, a150: false };
    inn.bat.push(b);
  }
  return b;
}

function ensureBowler(inn, name) {
  let bw = inn.bwl.find((x) => x.nm === name);
  if (!bw) {
    bw = { nm: name, lb: 0, m: 0, r: 0, w: 0, wd: 0, nb: 0, a3: false, a5: false, cwb: 0 };
    inn.bwl.push(bw);
  }
  return bw;
}

function formatDismissalCode(type, bowler, fielder) {
  const f = (fielder || "").trim();
  switch (type) {
    case "BOWLED": return `b ${bowler}`;
    case "CAUGHT": return f ? `c ${f} b ${bowler}` : `c & b ${bowler}`;
    case "CAUGHT_AND_BOWLED": return `c & b ${bowler}`;
    case "LBW": return `lbw b ${bowler}`;
    case "RUN_OUT": return f ? `run out (${f})` : "run out";
    case "STUMPED": return f ? `st ${f} b ${bowler}` : `st b ${bowler}`;
    case "HIT_WICKET": return `hit wicket b ${bowler}`;
    default: return "out";
  }
}

function naturalWicketCommentary(type, dismissed, bowler, fielder, lang) {
  const f = (fielder || "").trim();
  if (lang === "bn") {
    if (type === "BOWLED") return `বোল্ড বাই ${bowler}! নিখুঁত ডেলিভারিতে স্টাম্প ছিটকে গেল, ফিরে যাচ্ছেন ${dismissed}।`;
    if (type === "CAUGHT") return f ? `আউট! ${bowler} এর বলে দারুণ একটা ক্যাচ ধরলেন ${f}! ফিরে যেতে হচ্ছে ${dismissed} কে।` : `আউট! নিজেই চমৎকার ক্যাচ ধরলেন ${bowler}!`;
    if (type === "CAUGHT_AND_BOWLED") return `আউট! নিজেই দুর্দান্ত ক্যাচ ধরলেন ${bowler}! ফিরছেন ${dismissed}।`;
    if (type === "LBW") return `আউট! এলবিডব্লিউ! ${bowler} এর বল সরাসরি প্যাডে লেগেছে, ফিরে যাচ্ছেন ${dismissed}।`;
    if (type === "RUN_OUT") return f ? `রান আউট! ${f} এর নিখুঁত থ্রোতে ফিরছেন ${dismissed}!` : `রান আউট! ক্রিজের বাইরে ধরা পড়লেন ${dismissed}!`;
    if (type === "STUMPED") return f ? `আউট! ${bowler} এর বলে দারুণ স্টাম্পিং করলেন ${f}! ফিরছেন ${dismissed}।` : `আউট! ${bowler} এর বলে স্টাম্পড হলেন ${dismissed}!`;
    return `উইকেট! ফিরে যাচ্ছেন ${dismissed}, দারুণ সাফল্য পেলেন ${bowler}!`;
  }
  if (lang === "hi") {
    if (type === "BOWLED") return `क्लीन बोल्ड! ${bowler} ने स्टंप्स उड़ा दिए, आउट हुए ${dismissed}!`;
    if (type === "CAUGHT") return f ? `आउट! ${bowler} की गेंद पर ${f} ने शानदार कैच पकड़ा! वापस लौट रहे हैं ${dismissed}।` : `आउट! खुद ही शानदार कैच पकड़ा ${bowler} ने!`;
    return `विकेट! ${bowler} को सफलता, आउट हुए ${dismissed}!`;
  }
  if (lang === "ur") {
    if (type === "BOWLED") return `کلین بولڈ! ${bowler} نے اسٹمپس اڑا دیے، آؤٹ ہوئے ${dismissed}!`;
    if (type === "CAUGHT") return f ? `آؤٹ! ${bowler} کی گیند پر ${f} نے شاندار کیچ پکڑ لیا! واپس جا رہے ہیں ${dismissed}۔` : `آؤٹ! خود ہی شاندار کیچ پکڑا ${bowler} نے!`;
    return `وکٹ! ${bowler} کو بڑی کامیابی ملی، آؤٹ ہوئے ${dismissed}!`;
  }
  if (type === "BOWLED") return `Clean bowled by ${bowler}! The stumps are shattered and ${dismissed} departs!`;
  if (type === "CAUGHT") return f ? `OUT! Brilliant catch by ${f} off the bowling of ${bowler}! ${dismissed} has to go.` : `OUT! Caught and bowled by ${bowler}!`;
  if (type === "CAUGHT_AND_BOWLED") return `OUT! Terrific catch by ${bowler} off his own bowling!`;
  if (type === "LBW") return `OUT! Trapped in front! ${bowler} wins the LBW appeal against ${dismissed}!`;
  if (type === "RUN_OUT") return f ? `RUN OUT! Sharp throw by ${f} catches ${dismissed} short!` : `RUN OUT! ${dismissed} is short of the crease!`;
  if (type === "STUMPED") return f ? `OUT! Stumped by ${f} off ${bowler}! ${dismissed} walks back.` : `OUT! Stumped off ${bowler}!`;
  return `WICKET! ${dismissed} departs, struck by ${bowler}!`;
}

function buildBallCommentary({ batter, dismissed, bowler, runsBat, extraType, extraRuns, wicket, wicketType, fielder, isOverComplete, overNum, team, score, wickets }) {
  const lang = state.lang;
  if (wicket) {
    const base = naturalWicketCommentary(wicketType, dismissed, bowler, fielder, lang);
    return isOverComplete ? `${base} (${overNum}.${0})` : base;
  }
  if (lang === "bn") {
    let line = "";
    if (extraType === "WIDE") line = extraRuns > 0 ? `ওয়াইড বল, সাথে আরও ${extraRuns} রান!` : `ওয়াইড বল। লাইনের বাইরে করলেন ${bowler}।`;
    else if (extraType === "NO_BALL") line = `নো-বল! ব্যাট থেকে ${runsBat} রান, পরের বল ফ্রি হিট!`;
    else if (extraType === "BYE") line = `বাই রান! ${extraRuns} রান দৌড়ে নিলেন ব্যাটাররা।`;
    else if (extraType === "LEG_BYE") line = `লেগ-বাই! ${extraRuns} রান যোগ হলো।`;
    else if (runsBat === 6) line = `ছক্কা! বিশাল ছক্কা হাঁকালেন ${batter}!`;
    else if (runsBat === 4) line = `চার! চমৎকার শটে বাউন্ডারি আদায় করলেন ${batter}!`;
    else if (runsBat === 0) line = `ভালো বল করলেন ${bowler}, কোনো রান নয়।`;
    else if (runsBat === 1) line = `১ রান নিয়ে স্ট্রাইক বদলালেন ${batter}।`;
    else line = `চমৎকার দৌড়ে ${runsBat} রান তুলে নিলেন ব্যাটাররা।`;
    if (isOverComplete) line += ` ${overNum} ওভার শেষে ${team} এর সংগ্রহ ${wickets} উইকেটে ${score} রান।`;
    return line;
  }
  if (lang === "hi") {
    let line = "";
    if (extraType === "WIDE") line = `वाइड गेंद! ${bowler} लाइन से बाहर।`;
    else if (extraType === "NO_BALL") line = `नो-बॉल! बल्ले से ${runsBat} रन, अगली गेंद फ्री हिट!`;
    else if (extraType === "BYE") line = `बाई के ${extraRuns} रन।`;
    else if (extraType === "LEG_BYE") line = `लेग-बाई के ${extraRuns} रन।`;
    else if (runsBat === 6) line = `छक्का! ${batter} का लाजवाब शॉट!`;
    else if (runsBat === 4) line = `चौका! शानदार बाउंड्री ${batter} के बल्ले से!`;
    else if (runsBat === 0) line = `अच्छी गेंद ${bowler} की, कोई रन नहीं।`;
    else line = `${batter} ने ${runsBat} रन लिए।`;
    if (isOverComplete) line += ` ${overNum} ओवर बाद ${team} का स्कोर ${score}/${wickets}।`;
    return line;
  }
  if (lang === "ur") {
    let line = "";
    if (extraType === "WIDE") line = `وائیڈ بال! ${bowler} لائن سے ہٹ گئے۔`;
    else if (extraType === "NO_BALL") line = `نو بال! بیٹ سے ${runsBat} رنز، اگلی گیند فری ہٹ!`;
    else if (extraType === "BYE") line = `بائی کے ${extraRuns} رنز۔`;
    else if (extraType === "LEG_BYE") line = `لیگ بائی کے ${extraRuns} رنز۔`;
    else if (runsBat === 6) line = `چھکا! ${batter} کا زبردست شاٹ!`;
    else if (runsBat === 4) line = `چوکا! شاندار باؤنڈری ${batter} کی!`;
    else if (runsBat === 0) line = `عمدہ گیند ${bowler} کی، کوئی رن نہیں۔`;
    else line = `${batter} نے ${runsBat} رنز لیے۔`;
    if (isOverComplete) line += ` ${overNum} اوور مکمل، ${team} کا اسکور ${score}/${wickets}۔`;
    return line;
  }
  let line = "";
  if (extraType === "WIDE") line = extraRuns > 0 ? `Wide plus ${extraRuns} extra run${extraRuns === 1 ? "" : "s"}!` : `Wide ball from ${bowler}.`;
  else if (extraType === "NO_BALL") line = `No-ball! ${runsBat} off the bat. Free hit coming up!`;
  else if (extraType === "BYE") line = `${extraRuns} bye${extraRuns === 1 ? "" : "s"} taken.`;
  else if (extraType === "LEG_BYE") line = `${extraRuns} leg bye${extraRuns === 1 ? "" : "s"}.`;
  else if (runsBat === 6) line = `SIX! Huge strike from ${batter} off ${bowler}!`;
  else if (runsBat === 4) line = `FOUR! Cracked to the boundary by ${batter}!`;
  else if (runsBat === 0) line = `Good delivery from ${bowler}. No run.`;
  else if (runsBat === 1) line = `Single taken by ${batter}.`;
  else line = `${runsBat} runs! Crisp running between the wickets.`;
  if (isOverComplete) line += ` End of over ${overNum}: ${team} are ${score} for ${wickets}.`;
  return line;
}

function appendToSquad(snap, teamName, playerName, match) {
  const clean = (playerName || "").trim();
  if (!clean) return;
  if (teamName === match.teamA && !snap.sqA.some((p) => p.toLowerCase() === clean.toLowerCase())) {
    snap.sqA.push(clean);
  } else if (teamName === match.teamB && !snap.sqB.some((p) => p.toLowerCase() === clean.toLowerCase())) {
    snap.sqB.push(clean);
  }
}

async function applyDelivery(match, input) {
  if (state.isScoring) return;
  if (!match || match.status === "COMPLETED") return;
  const snap = decodeSnapshot(match.snapshotJson);
  if (!snap) {
    showToast("Match data could not be decoded.");
    return;
  }
  if (snap.needNewBowler) {
    showToast(t("needBowler"));
    openBowlerModal(match, snap);
    return;
  }

  state.isScoring = true;
  try {
    const prevFrame = encodeSnapshot(snap, false);
    const inn = activeInnings(snap);
    const extraType = input.extraType || "NONE";
    const runsBat = extraType === "WIDE" || extraType === "BYE" || extraType === "LEG_BYE" ? 0 : Math.max(0, input.runsBat || 0);
    const extraRuns = extraType === "BYE" || extraType === "LEG_BYE"
      ? Math.max(1, input.extraRuns || 1)
      : Math.max(0, input.extraRuns || 0);
    const isLegal = extraType !== "WIDE" && extraType !== "NO_BALL";
    const wasFreeHit = Boolean(inn.fh);
    const allowedWicket = !wasFreeHit || ["RUN_OUT", "OBSTRUCTING_FIELD", "HIT_BALL_TWICE"].includes(input.wicketType);
    const isWicket = Boolean(input.isWicket) && allowedWicket;

    const overBefore = Math.floor(inn.lb / 6);
    const ballInOverBefore = inn.lb % 6;

    const striker = ensureBatter(inn, inn.sn);
    const bowler = ensureBowler(inn, inn.cbn);

    // Runs & extras accounting (matches Android CricketEngine exactly)
    let totalAdded = 0;
    let bowlerRuns = 0;
    if (extraType === "WIDE") {
      const add = 1 + extraRuns;
      inn.wd += add;
      bowler.wd += 1;
      totalAdded = add;
      bowlerRuns = add;
    } else if (extraType === "NO_BALL") {
      const nbAdd = 1 + extraRuns;
      inn.nb += nbAdd;
      bowler.nb += 1;
      totalAdded = nbAdd + runsBat;
      bowlerRuns = nbAdd + runsBat;
    } else if (extraType === "BYE") {
      inn.by += extraRuns;
      totalAdded = extraRuns;
    } else if (extraType === "LEG_BYE") {
      inn.lby += extraRuns;
      totalAdded = extraRuns;
    } else {
      totalAdded = runsBat;
      bowlerRuns = runsBat;
    }

    inn.r += totalAdded;
    bowler.r += bowlerRuns;

    if (extraType !== "WIDE") {
      striker.b += 1;
      striker.r += runsBat;
      if (runsBat === 4) striker.f4 += 1;
      if (runsBat === 6) striker.f6 += 1;
    }

    if (isLegal) {
      inn.lb += 1;
      bowler.lb += 1;
    }

    const displayLabel = isWicket
      ? extraType === "WIDE" ? "WD+W" : extraType === "NO_BALL" ? "NB+W" : "W"
      : extraType === "WIDE" ? (extraRuns > 0 ? `${1 + extraRuns}WD` : "WD")
      : extraType === "NO_BALL" ? (runsBat + extraRuns > 0 ? `${1 + runsBat + extraRuns}NB` : "NB")
      : extraType === "BYE" ? `${extraRuns}B`
      : extraType === "LEG_BYE" ? `${extraRuns}LB`
      : String(runsBat);

    inn.col.push(displayLabel);
    inn.cor += bowlerRuns;
    inn.cot += totalAdded;
    if (!isLegal) inn.coex = true;

    let dismissedName = "";
    const maxWickets = snap.superOver ? 2 : 10;
    const fielder = (input.fielderName || "").trim();

    if (isWicket) {
      dismissedName = inn.sn;
      striker.out = true;
      striker.dt = formatDismissalCode(input.wicketType, inn.cbn, fielder);
      inn.w += 1;
      inn.cow += 1;
      if (["BOWLED", "CAUGHT", "LBW", "STUMPED", "HIT_WICKET", "CAUGHT_AND_BOWLED"].includes(input.wicketType)) {
        bowler.w += 1;
        bowler.cwb = (bowler.cwb || 0) + 1;
      } else {
        bowler.cwb = 0;
      }
      inn.fow.push({ wn: inn.w, s: inn.r, ov: oversText(inn.lb), bn: dismissedName, dt: striker.dt });
      inn.phs.push({ wn: inn.w, b1: inn.sn, b2: inn.nsn, r: inn.pr, b: inn.pb });
      inn.pr = 0;
      inn.pb = 0;

      if (inn.w < maxWickets) {
        const nextBatter = (input.newBatterName || "").trim() || `Batter ${inn.w + 2}`;
        appendToSquad(snap, inn.bt, nextBatter, match);
        ensureBatter(inn, nextBatter);
        inn.sn = nextBatter;
      }
    } else {
      if (isLegal) bowler.cwb = 0;
      inn.pr += totalAdded;
      if (isLegal) inn.pb += 1;
      // Rotate strike on odd completed runs
      const runningCount = extraType === "WIDE" || extraType === "BYE" || extraType === "LEG_BYE" ? extraRuns : runsBat;
      if (runningCount % 2 === 1) {
        [inn.sn, inn.nsn] = [inn.nsn, inn.sn];
      }
    }

    // Free hit transition
    if (extraType === "NO_BALL") inn.fh = true;
    else if (isLegal) inn.fh = false;

    // Over completion check
    const isOverComplete = isLegal && inn.lb > 0 && inn.lb % 6 === 0;
    if (isOverComplete) {
      if (inn.cor === 0 && !inn.coex) bowler.m += 1;
      inn.ovs.push({ on: Math.floor(inn.lb / 6), r: inn.cot, w: inn.cow, cr: inn.r, bw: inn.cbn, lbl: [...inn.col] });
      inn.col = [];
      inn.cor = 0;
      inn.cot = 0;
      inn.cow = 0;
      inn.coex = false;
      inn.pbn = inn.cbn;
      [inn.sn, inn.nsn] = [inn.nsn, inn.sn];
    }

    // Innings / match completion
    const totalOversLimit = Number(match.totalOvers || 0);
    const maxBalls = totalOversLimit > 0 ? totalOversLimit * 6 : 0;
    const isAllOut = inn.w >= maxWickets;
    const oversDone = maxBalls > 0 && inn.lb >= maxBalls;
    let newStatus = match.status;
    let target = Number(match.target || 0);
    let resultText = match.resultText || "";

    if (snap.activeInningsNumber === 1) {
      if (isAllOut || oversDone) {
        inn.cmp = true;
        newStatus = "INNINGS_BREAK";
        target = inn.r + 1;
        resultText = `Innings Break • ${inn.blt} need ${target} to win`;
        snap.needNewBowler = false;
      } else {
        snap.needNewBowler = isOverComplete;
        resultText = `1st Innings • ${inn.bt} ${inn.r}/${inn.w} (${oversText(inn.lb)})`;
      }
    } else {
      if (target > 0 && inn.r >= target) {
        inn.cmp = true;
        newStatus = "COMPLETED";
        const wLeft = Math.max(0, maxWickets - inn.w);
        resultText = `${inn.bt} won by ${wLeft} wicket${wLeft === 1 ? "" : "s"}`;
        snap.needNewBowler = false;
      } else if (isAllOut || oversDone) {
        inn.cmp = true;
        newStatus = "COMPLETED";
        if (target > 0 && inn.r === target - 1) resultText = "Match Tied!";
        else if (target > 0) resultText = `${inn.blt} won by ${target - 1 - inn.r} runs`;
        else resultText = "Match Completed";
        snap.needNewBowler = false;
      } else {
        snap.needNewBowler = isOverComplete;
        resultText = `${inn.bt} need ${Math.max(0, target - inn.r)} runs`;
      }
    }

    const seq = Number(snap.nextSequence || 1);
    snap.nextSequence = seq + 1;
    snap.history = [...(snap.history || []).slice(-5), prevFrame];

    const commentary = buildBallCommentary({
      batter: striker.nm,
      dismissed: dismissedName || striker.nm,
      bowler: bowler.nm,
      runsBat,
      extraType,
      extraRuns,
      wicket: isWicket,
      wicketType: input.wicketType || "",
      fielder,
      isOverComplete,
      overNum: Math.floor(inn.lb / 6),
      team: inn.bt,
      score: inn.r,
      wickets: inn.w
    }).slice(0, 500);

    const uid = state.user.uid;
    const batch = writeBatch(db);
    const matchRef = doc(db, "users", uid, "matches", match.id);
    const i1 = snap.innings1;
    const i2 = snap.innings2;

    batch.update(matchRef, {
      status: newStatus,
      currentInnings: snap.activeInningsNumber,
      innings1Score: i1.r,
      innings1Wickets: i1.w,
      innings1Balls: i1.lb,
      innings1Team: i1.bt.slice(0, 60),
      innings2Score: i2 ? i2.r : 0,
      innings2Wickets: i2 ? i2.w : 0,
      innings2Balls: i2 ? i2.lb : 0,
      innings2Team: (i2 ? i2.bt : i1.blt).slice(0, 60),
      target,
      resultText: resultText.slice(0, 200),
      snapshotJson: encodeSnapshot(snap),
      updatedAt: serverTimestamp()
    });

    const ballId = `b_${String(seq).padStart(6, "0")}`;
    const ballRef = doc(db, "users", uid, "matches", match.id, "balls", ballId);
    batch.set(ballRef, {
      userId: uid,
      sequence: seq,
      innings: snap.activeInningsNumber,
      overNumber: overBefore,
      ballInOver: Math.min(6, isLegal ? ballInOverBefore + 1 : ballInOverBefore),
      displayLabel: displayLabel.slice(0, 16),
      batterName: striker.nm.slice(0, 80),
      bowlerName: bowler.nm.slice(0, 80),
      runsBat,
      extraRuns,
      extraType,
      wicket: isWicket,
      wicketType: isWicket ? String(input.wicketType || "CAUGHT").slice(0, 40) : "",
      dismissedBatter: dismissedName.slice(0, 80),
      milestoneTag: "",
      commentary,
      teamScoreAfter: inn.r,
      teamWicketsAfter: inn.w,
      createdAt: serverTimestamp()
    });

    if (state.voiceEnabled) speakText(commentary);
    await batch.commit();
  } catch (err) {
    showToast(err?.message || "Failed to save delivery.");
  } finally {
    state.isScoring = false;
  }
}

async function undoLastBall(match) {
  if (state.isScoring || !match || match.status === "COMPLETED") return;
  const snap = decodeSnapshot(match.snapshotJson);
  if (!snap || !snap.history || snap.history.length === 0) {
    showToast("Nothing to undo.");
    return;
  }
  state.isScoring = true;
  try {
    const prevJson = snap.history[snap.history.length - 1];
    const restored = decodeSnapshot(prevJson);
    if (!restored) {
      showToast("Undo frame invalid.");
      return;
    }
    restored.history = snap.history.slice(0, -1);
    const seqToDelete = Number(snap.nextSequence) - 1;
    const i1 = restored.innings1;
    const i2 = restored.innings2;
    const uid = state.user.uid;
    const batch = writeBatch(db);
    batch.update(doc(db, "users", uid, "matches", match.id), {
      status: "LIVE",
      currentInnings: restored.activeInningsNumber,
      innings1Score: i1.r,
      innings1Wickets: i1.w,
      innings1Balls: i1.lb,
      innings1Team: i1.bt.slice(0, 60),
      innings2Score: i2 ? i2.r : 0,
      innings2Wickets: i2 ? i2.w : 0,
      innings2Balls: i2 ? i2.lb : 0,
      innings2Team: (i2 ? i2.bt : i1.blt).slice(0, 60),
      target: Number(match.target || 0),
      resultText: "Last ball undone",
      snapshotJson: encodeSnapshot(restored),
      updatedAt: serverTimestamp()
    });
    if (seqToDelete >= 1) {
      batch.delete(doc(db, "users", uid, "matches", match.id, "balls", `b_${String(seqToDelete).padStart(6, "0")}`));
    }
    await batch.commit();
    showToast("Undone!");
  } catch (err) {
    showToast(err?.message || "Undo failed.");
  } finally {
    state.isScoring = false;
  }
}

async function swapStrike(match) {
  if (state.isScoring || !match || match.status === "COMPLETED") return;
  const snap = decodeSnapshot(match.snapshotJson);
  if (!snap) return;
  const inn = activeInnings(snap);
  [inn.sn, inn.nsn] = [inn.nsn, inn.sn];
  await updateDoc(doc(db, "users", state.user.uid, "matches", match.id), {
    snapshotJson: encodeSnapshot(snap),
    updatedAt: serverTimestamp()
  });
}

// ---------- Modals ----------
function openModal(contentNode) {
  const root = document.getElementById("modal-root");
  root.replaceChildren(el("div", { class: "modal-sheet" }, contentNode));
  root.classList.remove("hidden");
  root.onclick = (e) => {
    if (e.target === root) closeModal();
  };
}

function closeModal() {
  const root = document.getElementById("modal-root");
  root.classList.add("hidden");
  root.replaceChildren();
}

function openBowlerModal(match, snap) {
  const inn = activeInnings(snap);
  const bowlingSquad = inn.blt === match.teamA ? snap.sqA : snap.sqB;
  const nameInput = el("input", { type: "text", value: "", placeholder: "Bowler name" });
  const chips = bowlingSquad.map((p) =>
    el("button", { type: "button", class: "chip", text: p, onclick: () => { nameInput.value = p; } })
  );
  openModal(
    el("div", { class: "col" },
      el("h3", { style: "margin:0", text: t("changeBowler") }),
      chips.length ? el("div", { class: "chips" }, chips) : null,
      el("div", { class: "field" }, el("label", { text: t("changeBowler") }), nameInput),
      el("div", { class: "row" },
        el("button", { type: "button", class: "btn btn-secondary", style: "flex:1", text: t("cancel"), onclick: closeModal }),
        el("button", {
          type: "button",
          class: "btn btn-primary",
          style: "flex:1",
          text: t("confirm"),
          onclick: async () => {
            const bw = nameInput.value.trim();
            if (!bw) return;
            appendToSquad(snap, inn.blt, bw, match);
            ensureBowler(inn, bw);
            inn.cbn = bw;
            snap.needNewBowler = false;
            closeModal();
            await updateDoc(doc(db, "users", state.user.uid, "matches", match.id), {
              snapshotJson: encodeSnapshot(snap),
              updatedAt: serverTimestamp()
            });
          }
        })
      )
    )
  );
}

function openWicketModal(match, snap) {
  const inn = activeInnings(snap);
  const battingSquad = inn.bt === match.teamA ? snap.sqA : snap.sqB;
  const bowlingSquad = inn.blt === match.teamA ? snap.sqA : snap.sqB;
  const types = inn.fh
    ? ["RUN_OUT", "OBSTRUCTING_FIELD", "HIT_BALL_TWICE"]
    : ["CAUGHT", "BOWLED", "LBW", "RUN_OUT", "STUMPED", "CAUGHT_AND_BOWLED", "HIT_WICKET"];
  const typeSelect = el("select", {}, ...types.map((wt) => el("option", { value: wt, text: wt.replaceAll("_", " ") })));
  const fielderInput = el("input", { type: "text", placeholder: "e.g. Rabbi" });
  const batterInput = el("input", { type: "text", placeholder: "New batter name" });
  const fielderChips = bowlingSquad.map((p) =>
    el("button", { type: "button", class: "chip", text: p, onclick: () => { fielderInput.value = p; } })
  );
  const alreadyOut = new Set(inn.bat.filter((b) => b.out).map((b) => b.nm.toLowerCase()));
  const availBatters = battingSquad.filter((p) => !alreadyOut.has(p.toLowerCase()) && p !== inn.sn && p !== inn.nsn);
  const batterChips = availBatters.map((p) =>
    el("button", { type: "button", class: "chip", text: p, onclick: () => { batterInput.value = p; } })
  );

  openModal(
    el("div", { class: "col" },
      el("h3", { style: "margin:0", text: t("wicketTitle") }),
      el("div", { class: "field" }, el("label", { text: t("wicketType") }), typeSelect),
      el("div", { class: "field" }, el("label", { text: t("fielderLabel") }), fielderInput),
      fielderChips.length ? el("div", { class: "chips" }, fielderChips) : null,
      el("div", { class: "field" }, el("label", { text: t("newBatterLabel") }), batterInput),
      batterChips.length ? el("div", { class: "chips" }, batterChips) : null,
      el("div", { class: "row" },
        el("button", { type: "button", class: "btn btn-secondary", style: "flex:1", text: t("cancel"), onclick: closeModal }),
        el("button", {
          type: "button",
          class: "btn btn-danger",
          style: "flex:1",
          text: t("confirm"),
          onclick: async () => {
            closeModal();
            await applyDelivery(match, {
              isWicket: true,
              wicketType: typeSelect.value,
              fielderName: fielderInput.value.trim(),
              newBatterName: batterInput.value.trim()
            });
          }
        })
      )
    )
  );
}

function openExtraModal(match, extraType) {
  const batRunsSelect = el("select", {}, ...[0, 1, 2, 3, 4, 6].map((r) => el("option", { value: String(r), text: String(r) })));
  const extraRunsSelect = el("select", {}, ...[0, 1, 2, 3, 4].map((r) => el("option", { value: String(r), text: String(r) })));
  if (extraType === "BYE" || extraType === "LEG_BYE") extraRunsSelect.value = "1";
  openModal(
    el("div", { class: "col" },
      el("h3", { style: "margin:0", text: `${extraType.replaceAll("_", " ")} • ${t("extraRunsTitle")}` }),
      extraType === "NO_BALL"
        ? el("div", { class: "field" }, el("label", { text: t("runsOffBat") }), batRunsSelect)
        : null,
      el("div", { class: "field" }, el("label", { text: t("totalExtras") }), extraRunsSelect),
      el("div", { class: "row" },
        el("button", { type: "button", class: "btn btn-secondary", style: "flex:1", text: t("cancel"), onclick: closeModal }),
        el("button", {
          type: "button",
          class: "btn btn-gold",
          style: "flex:1",
          text: t("confirm"),
          onclick: async () => {
            closeModal();
            await applyDelivery(match, {
              extraType,
              runsBat: extraType === "NO_BALL" ? Number(batRunsSelect.value) : 0,
              extraRuns: Number(extraRunsSelect.value)
            });
          }
        })
      )
    )
  );
}

function openStart2ndInningsModal(match, snap) {
  const o1 = el("input", { type: "text", placeholder: t("opener1") });
  const o2 = el("input", { type: "text", placeholder: t("opener2") });
  const bw = el("input", { type: "text", placeholder: t("openingBowler") });
  openModal(
    el("div", { class: "col" },
      el("h3", { style: "margin:0", text: t("start2nd") }),
      el("div", { class: "field" }, el("label", { text: `${snap.innings1.blt} — ${t("opener1")}` }), o1),
      el("div", { class: "field" }, el("label", { text: `${snap.innings1.blt} — ${t("opener2")}` }), o2),
      el("div", { class: "field" }, el("label", { text: `${snap.innings1.bt} — ${t("openingBowler")}` }), bw),
      el("div", { class: "row" },
        el("button", { type: "button", class: "btn btn-secondary", style: "flex:1", text: t("cancel"), onclick: closeModal }),
        el("button", {
          type: "button",
          class: "btn btn-primary",
          style: "flex:1",
          text: t("confirm"),
          onclick: async () => {
            const p1 = o1.value.trim() || "Opener 1";
            const p2 = o2.value.trim() || "Opener 2";
            const b1 = bw.value.trim() || "Bowler 1";
            const i1 = snap.innings1;
            const i2 = {
              n: 2, bt: i1.blt, blt: i1.bt, bc: i1.blc, blc: i1.bc,
              r: 0, w: 0, lb: 0, wd: 0, nb: 0, by: 0, lby: 0, pen: 0,
              sn: p1, nsn: p2, cbn: b1, pbn: "", fh: false,
              col: [], cor: 0, cot: 0, cow: 0, coex: false, pr: 0, pb: 0, ltm: 0,
              drsb: 2, drsw: 2, dec: false, cmp: false,
              bat: [
                { nm: p1, r: 0, b: 0, f4: 0, f6: 0, out: false, dt: "not out", a50: false, a100: false, a150: false },
                { nm: p2, r: 0, b: 0, f4: 0, f6: 0, out: false, dt: "not out", a50: false, a100: false, a150: false }
              ],
              bwl: [{ nm: b1, lb: 0, m: 0, r: 0, w: 0, wd: 0, nb: 0, a3: false, a5: false, cwb: 0 }],
              fow: [], ovs: [], shots: [], phs: []
            };
            snap.innings2 = i2;
            snap.activeInningsNumber = 2;
            snap.needNewBowler = false;
            appendToSquad(snap, i2.bt, p1, match);
            appendToSquad(snap, i2.bt, p2, match);
            appendToSquad(snap, i2.blt, b1, match);
            const target = i1.r + 1;
            closeModal();
            await updateDoc(doc(db, "users", state.user.uid, "matches", match.id), {
              status: "LIVE",
              currentInnings: 2,
              innings2Team: i2.bt.slice(0, 60),
              target,
              resultText: `${i2.bt} need ${target} to win`,
              snapshotJson: encodeSnapshot(snap),
              updatedAt: serverTimestamp()
            });
          }
        })
      )
    )
  );
}

function openNewMatchModal() {
  const teamA = el("input", { type: "text", placeholder: "e.g. Bangladesh" });
  const teamB = el("input", { type: "text", placeholder: "e.g. India" });
  const venue = el("input", { type: "text", placeholder: "e.g. Mirpur Stadium" });
  const format = el("select", {}, ...["T20I", "ODI", "TEST", "CUSTOM"].map((f) => el("option", { value: f, text: f })));
  const overs = el("input", { type: "number", value: "20", min: "1", max: "200" });
  const tossSel = el("select", {}, el("option", { value: "A", text: "Team 1" }), el("option", { value: "B", text: "Team 2" }));
  const decisionSel = el("select", {}, el("option", { value: "BAT", text: t("batFirst") }), el("option", { value: "BOWL", text: t("bowlFirst") }));
  const o1 = el("input", { type: "text", placeholder: t("opener1") });
  const o2 = el("input", { type: "text", placeholder: t("opener2") });
  const bw = el("input", { type: "text", placeholder: t("openingBowler") });
  const sqA = el("textarea", { placeholder: "Player 1, Player 2, ..." });
  const sqB = el("textarea", { placeholder: "Player 1, Player 2, ..." });

  format.onchange = () => {
    if (format.value === "T20I") overs.value = "20";
    else if (format.value === "ODI") overs.value = "50";
    else if (format.value === "TEST") overs.value = "0";
    else overs.value = "10";
  };

  openModal(
    el("div", { class: "col" },
      el("h3", { style: "margin:0", text: t("newMatch") }),
      el("div", { class: "field" }, el("label", { text: t("teamA") }), teamA),
      el("div", { class: "field" }, el("label", { text: t("teamB") }), teamB),
      el("div", { class: "row" },
        el("div", { class: "field", style: "flex:1" }, el("label", { text: t("format") }), format),
        el("div", { class: "field", style: "flex:1" }, el("label", { text: t("overs") }), overs)
      ),
      el("div", { class: "field" }, el("label", { text: t("venue") }), venue),
      el("div", { class: "row" },
        el("div", { class: "field", style: "flex:1" }, el("label", { text: t("tossWinner") }), tossSel),
        el("div", { class: "field", style: "flex:1" }, el("label", { text: t("tossDecision") }), decisionSel)
      ),
      el("div", { class: "field" }, el("label", { text: t("opener1") }), o1),
      el("div", { class: "field" }, el("label", { text: t("opener2") }), o2),
      el("div", { class: "field" }, el("label", { text: t("openingBowler") }), bw),
      el("div", { class: "field" }, el("label", { text: t("squadAOptional") }), sqA),
      el("div", { class: "field" }, el("label", { text: t("squadBOptional") }), sqB),
      el("div", { class: "row" },
        el("button", { type: "button", class: "btn btn-secondary", style: "flex:1", text: t("cancel"), onclick: closeModal }),
        el("button", {
          type: "button",
          class: "btn btn-primary",
          style: "flex:1",
          text: t("createMatch"),
          onclick: async () => {
            const tA = teamA.value.trim();
            const tB = teamB.value.trim();
            if (!tA || !tB) {
              showToast("Enter both team names.");
              return;
            }
            const cA = makeCode(tA, "TMA");
            const cB = makeCode(tB, "TMB");
            const totalOv = Math.max(0, Math.min(200, Number(overs.value || 0)));
            const tossWinner = tossSel.value === "A" ? tA : tB;
            const decision = decisionSel.value;
            const teamABats = (tossWinner === tA && decision === "BAT") || (tossWinner === tB && decision === "BOWL");
            const bt = teamABats ? tA : tB;
            const bc = teamABats ? cA : cB;
            const blt = teamABats ? tB : tA;
            const blc = teamABats ? cB : cA;
            const p1 = o1.value.trim() || "Opener 1";
            const p2 = o2.value.trim() || "Opener 2";
            const b1 = bw.value.trim() || "Bowler 1";
            const listA = sqA.value.split(/[\n,]+/).map((s) => s.trim()).filter(Boolean);
            const listB = sqB.value.split(/[\n,]+/).map((s) => s.trim()).filter(Boolean);

            const snap = {
              activeInningsNumber: 1,
              nextSequence: 1,
              needNewBowler: false,
              superOver: false,
              pitch: "Balanced Track",
              umpires: "",
              sqA: listA,
              sqB: listB,
              innings1: {
                n: 1, bt, blt, bc, blc,
                r: 0, w: 0, lb: 0, wd: 0, nb: 0, by: 0, lby: 0, pen: 0,
                sn: p1, nsn: p2, cbn: b1, pbn: "", fh: false,
                col: [], cor: 0, cot: 0, cow: 0, coex: false, pr: 0, pb: 0, ltm: 0,
                drsb: 2, drsw: 2, dec: false, cmp: false,
                bat: [
                  { nm: p1, r: 0, b: 0, f4: 0, f6: 0, out: false, dt: "not out", a50: false, a100: false, a150: false },
                  { nm: p2, r: 0, b: 0, f4: 0, f6: 0, out: false, dt: "not out", a50: false, a100: false, a150: false }
                ],
                bwl: [{ nm: b1, lb: 0, m: 0, r: 0, w: 0, wd: 0, nb: 0, a3: false, a5: false, cwb: 0 }],
                fow: [], ovs: [], shots: [], phs: []
              },
              history: []
            };
            const matchId = safeId();
            const uid = state.user.uid;
            closeModal();
            try {
              await setDoc(doc(db, "users", uid, "matches", matchId), {
                userId: uid,
                title: `${cA} vs ${cB}`.slice(0, 120),
                format: format.value,
                venue: (venue.value.trim() || "Cricket Ground").slice(0, 120),
                teamA: tA.slice(0, 60),
                teamACode: cA,
                teamB: tB.slice(0, 60),
                teamBCode: cB,
                totalOvers: totalOv,
                maxOversPerBowler: totalOv > 0 ? Math.max(1, Math.ceil(totalOv / 5)) : 0,
                tossWinner: tossWinner.slice(0, 60),
                tossDecision: decision,
                status: "LIVE",
                currentInnings: 1,
                innings1Score: 0,
                innings1Wickets: 0,
                innings1Balls: 0,
                innings1Team: bt.slice(0, 60),
                innings2Score: 0,
                innings2Wickets: 0,
                innings2Balls: 0,
                innings2Team: blt.slice(0, 60),
                target: 0,
                resultText: "1st Innings in progress",
                streamUrl: "",
                snapshotJson: encodeSnapshot(snap),
                createdAt: serverTimestamp(),
                updatedAt: serverTimestamp()
              });
              selectMatch(matchId, "score");
            } catch (err) {
              showToast(err?.message || "Failed to create match.");
            }
          }
        })
      )
    )
  );
}

// ---------- Views ----------
function getActiveMatch() {
  return state.matches.find((m) => m.id === state.selectedMatchId) || state.matches[0] || null;
}

function renderAuthView() {
  const main = document.getElementById("main-content");
  document.getElementById("bottom-nav").classList.add("hidden");
  main.replaceChildren(
    el("div", { class: "auth-wrap" },
      el("img", { src: "./icons/icon-192.png", alt: "CreaseLive", class: "auth-logo" }),
      el("div", { class: "card col", style: "text-align:center; gap:14px;" },
        el("h2", { style: "margin:0", text: t("signInTitle") }),
        el("p", { class: "muted", style: "margin:0; line-height:1.5", text: t("signInSub") }),
        el("button", {
          type: "button",
          class: "btn btn-primary btn-full",
          text: t("signInBtn"),
          onclick: async () => {
            try {
              const isStandaloneIos = window.navigator.standalone === true;
              if (isStandaloneIos) {
                await signInWithRedirect(auth, googleProvider);
              } else {
                await signInWithPopup(auth, googleProvider);
              }
            } catch (err) {
              if (err?.code === "auth/popup-blocked") {
                await signInWithRedirect(auth, googleProvider);
              } else {
                showToast(err?.message || "Sign-in failed.");
              }
            }
          }
        }),
        el("div", { class: "divider" }),
        el("div", { class: "col", style: "text-align:left" },
          el("strong", { class: "small", text: t("installTitle") }),
          el("span", { class: "muted small", text: t("installBody") })
        )
      )
    )
  );
}

function statusBadge(match, snap) {
  const list = [];
  if (snap?.superOver) list.push(el("span", { class: "badge badge-so", text: "SUPER OVER" }));
  if (match.status === "LIVE") list.push(el("span", { class: "badge badge-live", text: "LIVE" }));
  else if (match.status === "INNINGS_BREAK") list.push(el("span", { class: "badge badge-break", text: "BREAK" }));
  else list.push(el("span", { class: "badge badge-done", text: "FINAL" }));
  return el("div", { class: "row wrap" }, list);
}

function renderMatchesTab() {
  const main = document.getElementById("main-content");
  const nodes = [
    el("div", { class: "row-between" },
      el("h2", { style: "margin:0", text: t("tabMatches") }),
      el("button", { type: "button", class: "btn btn-primary", text: t("newMatch"), onclick: openNewMatchModal })
    )
  ];

  if (state.matches.length === 0) {
    nodes.push(el("div", { class: "card muted", style: "text-align:center", text: t("noMatches") }));
  } else {
    state.matches.forEach((m) => {
      const snap = decodeSnapshot(m.snapshotJson);
      nodes.push(
        el("div", {
          class: `card col match-card${m.id === state.selectedMatchId ? " selected" : ""}`,
          onclick: () => selectMatch(m.id, "score")
        },
          el("div", { class: "row-between" },
            el("strong", { text: m.title }),
            statusBadge(m, snap)
          ),
          el("div", { class: "muted small", text: `${m.format} • ${m.venue}` }),
          el("div", { class: "row-between" },
            el("span", { text: `${m.innings1Team || m.teamA}: ${m.innings1Score}/${m.innings1Wickets} (${oversText(m.innings1Balls)})` }),
            m.currentInnings === 2 || m.innings2Balls > 0 || m.innings2Score > 0
              ? el("span", { text: `${m.innings2Team || m.teamB}: ${m.innings2Score}/${m.innings2Wickets} (${oversText(m.innings2Balls)})` })
              : null
          ),
          el("div", { class: "small", style: "color:var(--primary); font-weight:700", text: m.resultText || "" })
        )
      );
    });
  }
  main.replaceChildren(...nodes);
}

function renderScoreTab() {
  const main = document.getElementById("main-content");
  const match = getActiveMatch();
  if (!match) {
    main.replaceChildren(el("div", { class: "card muted", text: t("selectMatchFirst") }));
    return;
  }
  const snap = decodeSnapshot(match.snapshotJson);
  if (!snap) {
    main.replaceChildren(el("div", { class: "card muted", text: "Invalid match snapshot." }));
    return;
  }
  const inn = activeInnings(snap);
  const striker = inn.bat.find((b) => b.nm === inn.sn) || { nm: inn.sn, r: 0, b: 0 };
  const nonStriker = inn.bat.find((b) => b.nm === inn.nsn) || { nm: inn.nsn, r: 0, b: 0 };
  const bowler = inn.bwl.find((bw) => bw.nm === inn.cbn) || { nm: inn.cbn, lb: 0, r: 0, w: 0 };

  const nodes = [
    el("div", { class: "card hero-card col" },
      el("div", { class: "row-between" },
        el("span", { class: "small", style: "opacity:0.85; font-weight:700", text: `${match.title} • ${match.format}` }),
        statusBadge(match, snap)
      ),
      el("div", { class: "row-between", style: "align-items:baseline" },
        el("div", {},
          el("div", { class: "small", style: "opacity:0.85; font-weight:700", text: inn.bt }),
          el("div", { class: "score-big", text: `${inn.r}/${inn.w}` })
        ),
        el("div", { style: "text-align:right" },
          el("div", { class: "score-overs", text: `${oversText(inn.lb)} ov` }),
          el("div", { class: "meta-pill", text: `CRR ${runRate(inn.r, inn.lb)}` })
        )
      ),
      match.target > 0 && snap.activeInningsNumber === 2
        ? el("div", { class: "small", style: "color:#fde68a; font-weight:700", text: `Target ${match.target} • Need ${Math.max(0, match.target - inn.r)}` })
        : el("div", { class: "small", style: "opacity:0.85", text: match.resultText || "" }),
      inn.fh ? el("div", { class: "free-hit-bar", text: t("freeHit") }) : null
    ),
    el("div", { class: "card col" },
      el("div", { class: "row-between small" },
        el("strong", { text: `🏏 ${striker.nm} *` }),
        el("span", { text: `${striker.r} (${striker.b})` })
      ),
      el("div", { class: "row-between small muted" },
        el("span", { text: nonStriker.nm }),
        el("span", { text: `${nonStriker.r} (${nonStriker.b})` })
      ),
      el("div", { class: "divider" }),
      el("div", { class: "row-between small" },
        el("strong", { text: `🎯 ${bowler.nm}` }),
        el("span", { text: `${bowler.w}/${bowler.r} (${oversText(bowler.lb)})` })
      ),
      el("div", { class: "small muted", style: "margin-top:4px", text: t("thisOver") }),
      el("div", { class: "over-bubbles" },
        inn.col.length
          ? inn.col.map((lbl) => {
              const cls = lbl.includes("W") && !lbl.startsWith("WD") && lbl !== "1WD" ? "wicket"
                : lbl.includes("WD") || lbl.includes("NB") || lbl.includes("B") ? "extra"
                : lbl === "4" ? "four"
                : lbl === "6" ? "six" : "";
              return el("span", { class: `ball-bubble ${cls}`, text: lbl });
            })
          : el("span", { class: "muted small", text: "—" })
      )
    )
  ];

  if (match.status === "INNINGS_BREAK") {
    nodes.push(
      el("button", {
        type: "button",
        class: "btn btn-gold btn-full",
        text: t("start2nd"),
        onclick: () => openStart2ndInningsModal(match, snap)
      })
    );
  } else if (match.status === "LIVE") {
    if (snap.needNewBowler) {
      nodes.push(
        el("button", {
          type: "button",
          class: "btn btn-gold btn-full",
          text: `🎯 ${t("needBowler")}`,
          onclick: () => openBowlerModal(match, snap)
        })
      );
    }
    nodes.push(
      el("div", { class: "card col" },
        el("div", { class: "pad-grid" },
          ...[0, 1, 2, 3].map((r) => el("button", { type: "button", class: "pad-btn", text: String(r), onclick: () => applyDelivery(match, { runsBat: r }) })),
          el("button", { type: "button", class: "pad-btn four", text: "4", onclick: () => applyDelivery(match, { runsBat: 4 }) }),
          el("button", { type: "button", class: "pad-btn six", text: "6", onclick: () => applyDelivery(match, { runsBat: 6 }) }),
          el("button", { type: "button", class: "pad-btn extra", text: "WD", onclick: () => openExtraModal(match, "WIDE") }),
          el("button", { type: "button", class: "pad-btn extra", text: "NB", onclick: () => openExtraModal(match, "NO_BALL") }),
          el("button", { type: "button", class: "pad-btn extra", text: "BYE", onclick: () => openExtraModal(match, "BYE") }),
          el("button", { type: "button", class: "pad-btn extra", text: "LB", onclick: () => openExtraModal(match, "LEG_BYE") }),
          el("button", { type: "button", class: "pad-btn wicket", style: "grid-column: span 2", text: "OUT / W", onclick: () => openWicketModal(match, snap) })
        ),
        el("div", { class: "row wrap" },
          el("button", { type: "button", class: "btn btn-secondary", style: "flex:1", text: t("swapStrike"), onclick: () => swapStrike(match) }),
          el("button", { type: "button", class: "btn btn-secondary", style: "flex:1", text: t("changeBowler"), onclick: () => openBowlerModal(match, snap) }),
          el("button", { type: "button", class: "btn btn-secondary", style: "flex:1", text: t("undo"), onclick: () => undoLastBall(match) })
        )
      )
    );
  }

  // Scorecard Card
  nodes.push(
    el("div", { class: "card col" },
      el("h3", { style: "margin:0", text: `${inn.bt} — ${t("batting")}` }),
      el("div", { class: "table-wrap" },
        el("table", { class: "score-table" },
          el("thead", {}, el("tr", {},
            el("th", { text: "Batter" }), el("th", { class: "num", text: "R" }),
            el("th", { class: "num", text: "B" }), el("th", { class: "num", text: "4s" }),
            el("th", { class: "num", text: "6s" }), el("th", { class: "num", text: "SR" })
          )),
          el("tbody", {},
            inn.bat.map((b) => el("tr", {},
              el("td", {},
                el("div", { text: `${b.nm}${!b.out && b.nm === inn.sn ? " *" : ""}` }),
                el("div", { class: "small muted", text: b.dt || "not out" })
              ),
              el("td", { class: "num", text: String(b.r || 0) }),
              el("td", { class: "num", text: String(b.b || 0) }),
              el("td", { class: "num", text: String(b.f4 || 0) }),
              el("td", { class: "num", text: String(b.f6 || 0) }),
              el("td", { class: "num", text: b.b > 0 ? ((b.r * 100) / b.b).toFixed(0) : "0" })
            ))
          )
        )
      ),
      el("div", { class: "small muted", text: `${t("extras")}: ${extrasTotal(inn)} (WD ${inn.wd}, NB ${inn.nb}, B ${inn.by}, LB ${inn.lby}, P ${inn.pen})` }),
      el("div", { class: "divider" }),
      el("h3", { style: "margin:0", text: `${inn.blt} — ${t("bowling")}` }),
      el("div", { class: "table-wrap" },
        el("table", { class: "score-table" },
          el("thead", {}, el("tr", {},
            el("th", { text: "Bowler" }), el("th", { class: "num", text: "O" }),
            el("th", { class: "num", text: "M" }), el("th", { class: "num", text: "R" }),
            el("th", { class: "num", text: "W" }), el("th", { class: "num", text: "ECON" })
          )),
          el("tbody", {},
            inn.bwl.map((bw) => el("tr", {},
              el("td", { text: bw.nm }),
              el("td", { class: "num", text: oversText(bw.lb || 0) }),
              el("td", { class: "num", text: String(bw.m || 0) }),
              el("td", { class: "num", text: String(bw.r || 0) }),
              el("td", { class: "num", text: String(bw.w || 0) }),
              el("td", { class: "num", text: runRate(bw.r || 0, bw.lb || 0) })
            ))
          )
        )
      ),
      inn.fow.length
        ? el("div", { class: "col", style: "margin-top:6px" },
            el("strong", { class: "small", text: t("fow") }),
            el("div", { class: "small muted", text: inn.fow.map((f) => `${f.wn}-${f.s} (${f.bn}, ${f.ov})`).join(" • ") })
          )
        : null
    ),
    el("button", {
      type: "button",
      class: "btn btn-danger",
      text: t("deleteMatch"),
      onclick: async () => {
        if (!confirm(`Delete ${match.title}?`)) return;
        try {
          await deleteDoc(doc(db, "users", state.user.uid, "matches", match.id));
          state.selectedMatchId = null;
          state.tab = "matches";
          render();
        } catch (err) {
          showToast(err?.message || "Delete failed.");
        }
      }
    })
  );

  main.replaceChildren(...nodes);
}

function renderCommentaryTab() {
  const main = document.getElementById("main-content");
  const match = getActiveMatch();
  if (!match) {
    main.replaceChildren(el("div", { class: "card muted", text: t("selectMatchFirst") }));
    return;
  }
  const nodes = [
    el("h2", { style: "margin:0", text: `${match.title} • ${t("tabFeed")}` })
  ];
  if (!state.balls.length) {
    nodes.push(el("div", { class: "card muted", text: t("noBallsYet") }));
  } else {
    state.balls.forEach((b) => {
      const cls = b.wicket ? "wicket" : b.displayLabel === "4" ? "four" : b.displayLabel === "6" ? "six" : b.extraType !== "NONE" ? "extra" : "";
      nodes.push(
        el("div", { class: "commentary-item" },
          el("div", { class: "col", style: "align-items:center; gap:4px" },
            el("span", { class: `ball-bubble ${cls}`, text: b.displayLabel }),
            el("span", { class: "commentary-over", text: `${b.overNumber}.${b.ballInOver}` })
          ),
          el("div", { class: "commentary-text", text: expandLegacyDismissals(b.commentary, state.lang) }),
          el("button", {
            type: "button",
            class: "icon-btn",
            "aria-label": "Play commentary",
            text: "🔊",
            onclick: () => speakText(b.commentary)
          })
        )
      );
    });
  }
  main.replaceChildren(...nodes);
}

function renderSettingsTab() {
  const main = document.getElementById("main-content");
  main.replaceChildren(
    el("div", { class: "card col" },
      el("strong", { text: state.user?.displayName || "CreaseLive User" }),
      el("span", { class: "muted small", text: state.user?.email || "" })
    ),
    el("div", { class: "card col" },
      el("strong", { text: t("language") }),
      el("div", { class: "chips" },
        ...[
          ["bn", "বাংলা"],
          ["en", "English"],
          ["hi", "हिन्दी"],
          ["ur", "اردو"]
        ].map(([code, label]) =>
          el("button", {
            type: "button",
            class: `chip${state.lang === code ? " active" : ""}`,
            text: label,
            onclick: () => {
              state.lang = code;
              localStorage.setItem("cl_lang", code);
              applyThemeAndLang();
              render();
            }
          })
        )
      ),
      el("div", { class: "divider" }),
      el("div", { class: "row-between" },
        el("strong", { text: t("theme") }),
        el("button", {
          type: "button",
          class: "btn btn-secondary",
          text: state.theme === "dark" ? t("dark") : t("light"),
          onclick: () => {
            state.theme = state.theme === "dark" ? "light" : "dark";
            localStorage.setItem("cl_theme", state.theme);
            applyThemeAndLang();
            render();
          }
        })
      ),
      el("div", { class: "row-between" },
        el("strong", { text: t("voice") }),
        el("button", {
          type: "button",
          class: `btn ${state.voiceEnabled ? "btn-primary" : "btn-secondary"}`,
          text: state.voiceEnabled ? t("on") : t("off"),
          onclick: () => {
            state.voiceEnabled = !state.voiceEnabled;
            localStorage.setItem("cl_voice", state.voiceEnabled ? "1" : "0");
            applyThemeAndLang();
            render();
          }
        })
      )
    ),
    el("div", { class: "card col" },
      el("strong", { text: t("installTitle") }),
      el("p", { class: "muted small", style: "margin:0; line-height:1.5", text: t("installBody") })
    ),
    el("button", {
      type: "button",
      class: "btn btn-danger btn-full",
      text: t("signOutBtn"),
      onclick: async () => {
        await signOut(auth);
      }
    })
  );
}

function render() {
  applyThemeAndLang();
  if (!state.authChecked) {
    document.getElementById("main-content").replaceChildren(
      el("div", { class: "card muted", style: "text-align:center", text: "Loading…" })
    );
    return;
  }
  if (!state.user) {
    renderAuthView();
    return;
  }
  document.getElementById("bottom-nav").classList.remove("hidden");
  document.querySelectorAll(".nav-item").forEach((btn) => {
    btn.classList.toggle("active", btn.getAttribute("data-tab") === state.tab);
  });
  if (state.tab === "matches") renderMatchesTab();
  else if (state.tab === "score") renderScoreTab();
  else if (state.tab === "commentary") renderCommentaryTab();
  else renderSettingsTab();
}

function selectMatch(matchId, switchTab) {
  state.selectedMatchId = matchId;
  localStorage.setItem("cl_match", matchId);
  if (switchTab) state.tab = switchTab;
  subscribeBalls();
  render();
}

function subscribeBalls() {
  if (state.unsubBalls) {
    state.unsubBalls();
    state.unsubBalls = null;
  }
  state.balls = [];
  if (!state.user || !state.selectedMatchId) return;
  const q = query(
    collection(db, "users", state.user.uid, "matches", state.selectedMatchId, "balls"),
    orderBy("sequence", "desc")
  );
  state.unsubBalls = onSnapshot(q, (snap) => {
    state.balls = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
    if (state.tab === "commentary") renderCommentaryTab();
  }, (err) => showToast(err?.message || "Failed to load commentary."));
}

async function ensureUserProfile(user) {
  const ref = doc(db, "users", user.uid);
  const existing = await getDoc(ref);
  if (!existing.exists()) {
    await setDoc(ref, {
      userId: user.uid,
      displayName: (user.displayName || "Cricket Player").trim().slice(0, 80),
      playerRole: "ALL_ROUNDER",
      battingStyle: "RIGHT_HAND",
      bowlingStyle: "MEDIUM",
      favoriteTeam: "",
      matchesPlayed: 0,
      careerRuns: 0,
      careerBallsFaced: 0,
      highestScore: 0,
      careerOuts: 0,
      careerFours: 0,
      careerSixes: 0,
      fifties: 0,
      hundreds: 0,
      careerWickets: 0,
      careerBallsBowled: 0,
      careerRunsConceded: 0,
      fiveWicketHauls: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  }
}

// ---------- Wire Controls & Auth Listener ----------
document.getElementById("btn-theme").onclick = () => {
  state.theme = state.theme === "dark" ? "light" : "dark";
  localStorage.setItem("cl_theme", state.theme);
  render();
};

document.getElementById("btn-voice").onclick = () => {
  state.voiceEnabled = !state.voiceEnabled;
  localStorage.setItem("cl_voice", state.voiceEnabled ? "1" : "0");
  applyThemeAndLang();
  showToast(state.voiceEnabled ? `${t("voice")}: ${t("on")}` : `${t("voice")}: ${t("off")}`);
};

document.querySelectorAll(".nav-item").forEach((btn) => {
  btn.onclick = () => {
    state.tab = btn.getAttribute("data-tab");
    render();
  };
});

getRedirectResult(auth).catch((err) => {
  if (err?.message) showToast(err.message);
});

onAuthStateChanged(auth, async (user) => {
  state.authChecked = true;
  state.user = user;
  if (state.unsubMatches) { state.unsubMatches(); state.unsubMatches = null; }
  if (state.unsubBalls) { state.unsubBalls(); state.unsubBalls = null; }
  state.matches = [];
  state.balls = [];

  if (user) {
    ensureUserProfile(user).catch(() => {});
    const q = query(
      collection(db, "users", user.uid, "matches"),
      orderBy("updatedAt", "desc")
    );
    state.unsubMatches = onSnapshot(q, (snap) => {
      state.matches = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      if (!state.selectedMatchId || !state.matches.some((m) => m.id === state.selectedMatchId)) {
        state.selectedMatchId = state.matches[0]?.id || null;
        if (state.selectedMatchId) localStorage.setItem("cl_match", state.selectedMatchId);
        subscribeBalls();
      }
      render();
    }, (err) => showToast(err?.message || "Failed to sync matches."));
  }
  render();
});
