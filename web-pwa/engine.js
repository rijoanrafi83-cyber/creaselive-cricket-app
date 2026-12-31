// Complete MCC-rules Cricket Engine & MatchSnapshotCodec (100% compatible with CreaseLive Android).
import { WICKET_TYPES } from "./i18n.js";

export function decodeInnings(o = {}, fallbackNum = 1) {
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
    cot: o.cot ?? o.cor ?? 0,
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

export function decodeSnapshot(jsonStr) {
  try {
    const root = JSON.parse(jsonStr || "{}");
    if (!root || !root.innings1) return null;
    return {
      activeInningsNumber: root.activeInningsNumber || 1,
      nextSequence: root.nextSequence || 1,
      needNewBowler: Boolean(root.needNewBowler),
      superOver: Boolean(root.superOver),
      pitch: root.pitch || "Balanced Night Track",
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

export function encodeSnapshot(snap, includeHistory = true) {
  const out = {
    activeInningsNumber: snap.activeInningsNumber,
    nextSequence: snap.nextSequence,
    needNewBowler: Boolean(snap.needNewBowler),
    superOver: Boolean(snap.superOver),
    pitch: snap.pitch || "Balanced Night Track",
    umpires: snap.umpires || "",
    sqA: snap.sqA || [],
    sqB: snap.sqB || [],
    innings1: { ...snap.innings1, shots: (snap.innings1.shots || []).slice(-80) }
  };
  if (snap.innings2) {
    out.innings2 = { ...snap.innings2, shots: (snap.innings2.shots || []).slice(-80) };
  }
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

export const oversText = (legalBalls) => `${Math.floor((legalBalls || 0) / 6)}.${(legalBalls || 0) % 6}`;
export const runRateNum = (runs, legalBalls) => (legalBalls > 0 ? runs / (legalBalls / 6) : 0);
export const runRate = (runs, legalBalls) => runRateNum(runs, legalBalls).toFixed(2);
export const extrasTotal = (inn) => (inn.wd || 0) + (inn.nb || 0) + (inn.by || 0) + (inn.lby || 0) + (inn.pen || 0);
export const activeInnings = (snap) => (snap.activeInningsNumber === 2 && snap.innings2 ? snap.innings2 : snap.innings1);
export const maxWicketsFor = (snap) => (snap?.superOver ? 2 : 10);

const TEAM_CODE_ALIASES = {
  "বাংলাদেশ": "BAN", "बांग्लादेश": "BAN", "بنگلہ دیش": "BAN", "bangladesh": "BAN",
  "ভারত": "IND", "भारत": "IND", "بھارت": "IND", "india": "IND",
  "পাকিস্তান": "PAK", "पाकिस्तान": "PAK", "پاکستان": "PAK", "pakistan": "PAK",
  "অস্ট্রেলিয়া": "AUS", "ऑस्ट्रेलिया": "AUS", "آسٹریلیا": "AUS", "australia": "AUS",
  "ইংল্যান্ড": "ENG", "इंग्लैंड": "ENG", "انگلینڈ": "ENG", "england": "ENG",
  "শ্রীলঙ্কা": "SL", "श्रीलंका": "SL", "سری لنکا": "SL", "sri lanka": "SL",
  "আফগানিস্তান": "AFG", "अफगानिस्तान": "AFG", "افغانستان": "AFG", "afghanistan": "AFG",
  "নিউজিল্যান্ড": "NZ", "न्यूज़ीलैंड": "NZ", "نیوزی لینڈ": "NZ", "new zealand": "NZ",
  "দক্ষিণ আফ্রিকা": "RSA", "दक्षिण अफ्रीका": "RSA", "جنوبی افریقہ": "RSA", "south africa": "RSA",
  "ওয়েস্ট ইন্ডিজ": "WI", "वेस्ट इंडीज": "WI", "ویسٹ انڈیز": "WI", "west indies": "WI",
  "নেপাল": "NEP", "नेपाल": "NEP", "نیپال": "NEP", "nepal": "NEP",
  "জিম্বাবুয়ে": "ZIM", "ज़िम्बाब्वे": "ZIM", "زمبابوے": "ZIM", "zimbabwe": "ZIM",
  "আয়ারল্যান্ড": "IRE", "आयरलैंड": "IRE", "آئرلینڈ": "IRE", "ireland": "IRE",
  "নেদারল্যান্ডস": "NED", "नीदरलैंड्स": "NED", "نیدرلینڈز": "NED", "netherlands": "NED",
  "স্কটল্যান্ড": "SCO", "स्कॉटलैंड": "SCO", "اسکاٹ لینڈ": "SCO", "scotland": "SCO"
};

export function makeCode(name, fallback) {
  const trimmed = String(name || "").trim();
  const alias = TEAM_CODE_ALIASES[trimmed.toLowerCase()];
  if (alias) return alias;
  const clean = trimmed.replace(/[^A-Za-z0-9\s]/g, "");
  const parts = clean.split(/\s+/).filter(Boolean);
  if (parts.length >= 2) return (parts[0][0] + parts[1][0] + (parts[2]?.[0] || "")).toUpperCase().slice(0, 4);
  if (parts.length === 1) return parts[0].toUpperCase().slice(0, 3);
  return fallback;
}

export const safeId = () =>
  "m_" + (globalThis.crypto?.randomUUID ? crypto.randomUUID().replaceAll("-", "") : Math.random().toString(36).slice(2) + Date.now().toString(36)).slice(0, 16);

export function normalizeSquad(list) {
  const seen = new Set();
  const out = [];
  for (const raw of list || []) {
    const clean = String(raw || "").trim();
    if (!clean) continue;
    const key = clean.toLowerCase();
    if (!seen.has(key)) {
      seen.add(key);
      out.push(clean);
    }
  }
  return out;
}

export function appendPlayerIfMissing(list, name) {
  const clean = String(name || "").trim();
  if (!clean) return list || [];
  if ((list || []).some((p) => p.toLowerCase() === clean.toLowerCase())) return [...list];
  return [...(list || []), clean];
}

export function ensureBatter(inn, name) {
  let b = inn.bat.find((x) => x.nm === name);
  if (!b) {
    b = { nm: name, r: 0, b: 0, f4: 0, f6: 0, out: false, dt: "not out", a50: false, a100: false, a150: false };
    inn.bat.push(b);
  }
  return b;
}

export function ensureBowler(inn, name) {
  let bw = inn.bwl.find((x) => x.nm === name);
  if (!bw) {
    bw = { nm: name, lb: 0, m: 0, r: 0, w: 0, wd: 0, nb: 0, a3: false, a5: false, cwb: 0 };
    inn.bwl.push(bw);
  }
  return bw;
}

export function allowedWicketTypes(extraType, isFreeHit) {
  if (extraType === "PENALTY") return [];
  if (extraType === "WIDE") {
    const base = WICKET_TYPES.filter((w) => ["RUN_OUT", "STUMPED", "HIT_WICKET", "OBSTRUCTING_FIELD"].includes(w.id));
    return isFreeHit ? base.filter((w) => w.allowedOnFreeHit) : base;
  }
  if (extraType === "NO_BALL" || isFreeHit) {
    return WICKET_TYPES.filter((w) => w.allowedOnFreeHit);
  }
  return WICKET_TYPES;
}

export function powerplayPhase(format, currentOverOneBased) {
  if (format === "T20I") return currentOverOneBased <= 6 ? "Powerplay P1" : "";
  if (format === "ODI") {
    if (currentOverOneBased <= 10) return "Powerplay P1";
    if (currentOverOneBased <= 40) return "Powerplay P2";
    if (currentOverOneBased <= 50) return "Powerplay P3";
    return "";
  }
  if (format === "TEST") return currentOverOneBased > 80 ? "New Ball Available" : "Red-Ball Session";
  return "";
}

export function requiredRunRate(match, inn) {
  if (Number(match.currentInnings) !== 2 || !match.target || !match.totalOvers) return null;
  const need = Math.max(0, Number(match.target) - inn.r);
  const ballsLeft = Math.max(0, Number(match.totalOvers) * 6 - inn.lb);
  if (ballsLeft <= 0) return null;
  return (need * 6) / ballsLeft;
}

export function projectedScore(match, inn) {
  if (!match.totalOvers || !inn.lb) return null;
  return Math.round((inn.r / inn.lb) * (Number(match.totalOvers) * 6));
}

export function projectedScoreMatrix(match, inn) {
  if (!match.totalOvers) return [];
  const totalBalls = Number(match.totalOvers) * 6;
  const oversLeft = Math.max(0, totalBalls - inn.lb) / 6;
  const curProj = projectedScore(match, inn) ?? inn.r;
  return [
    ["CRR", curProj],
    ["8 rpo", Math.round(inn.r + oversLeft * 8)],
    ["10 rpo", Math.round(inn.r + oversLeft * 10)],
    ["12 rpo", Math.round(inn.r + oversLeft * 12)]
  ];
}

export function winProbabilityBatting(match, inn, isSuperOver = false) {
  if (match.status === "COMPLETED" && Number(match.currentInnings) === 2) {
    if (match.target > 0 && inn.r >= match.target) return 1;
    if (match.target > 0 && inn.r === match.target - 1) return 0.5;
    return 0;
  }
  const maxW = isSuperOver ? 2 : 10;
  const wktsInHand = Math.max(0, maxW - inn.w);
  const crr = runRateNum(inn.r, inn.lb);
  if (Number(match.currentInnings) === 2 && match.target > 0 && match.totalOvers > 0) {
    const need = Math.max(0, match.target - inn.r);
    if (need <= 0) return 1;
    const ballsLeft = Math.max(0, match.totalOvers * 6 - inn.lb);
    if (ballsLeft <= 0 || wktsInHand <= 0) return 0;
    const rrr = (need * 6) / ballsLeft;
    const rateMargin = Math.max(-12, Math.min(12, crr - rrr));
    const wicketFactor = (wktsInHand - maxW / 2) * 0.28;
    const z = Math.max(-6, Math.min(6, rateMargin * 0.35 + wicketFactor));
    return Math.max(0.03, Math.min(0.97, 1 / (1 + Math.exp(-z))));
  }
  const parRate = match.format === "T20I" ? 8.2 : match.format === "ODI" ? 5.8 : match.format === "TEST" ? 3.4 : 7.5;
  const z = Math.max(-5, Math.min(5, (crr - parRate) * 0.28 + (wktsInHand - (maxW * 0.6)) * 0.22));
  return Math.max(0.08, Math.min(0.92, 1 / (1 + Math.exp(-z))));
}

export function formatLiveResultText(match, snap) {
  const inn = activeInnings(snap);
  const maxBalls = Number(match.totalOvers || 0) > 0 ? Number(match.totalOvers) * 6 : 0;
  const target = snap.activeInningsNumber === 2 ? (snap.innings1?.r || 0) + 1 : 0;
  if (snap.activeInningsNumber === 1) {
    return `${snap.superOver ? "Super Over" : "1st Innings"} • ${inn.bt} ${inn.r}/${inn.w} (${oversText(inn.lb)})`;
  }
  const need = Math.max(0, target - inn.r);
  if (maxBalls > 0) {
    const ballsLeft = Math.max(0, maxBalls - inn.lb);
    return `${inn.bc} need ${need} off ${ballsLeft} balls`;
  }
  return `${inn.bt} need ${need} runs`;
}

export function computeMvpLeaderboard(match) {
  const snap = decodeSnapshot(match.snapshotJson);
  if (!snap) return [];
  const map = new Map();
  const add = (name, teamCode, pts, note) => {
    const cur = map.get(name) || { name, teamCode, points: 0, notes: [] };
    cur.points += pts;
    cur.notes.push(note);
    map.set(name, cur);
  };
  [snap.innings1, snap.innings2].filter(Boolean).forEach((inn) => {
    inn.bat.filter((b) => (b.b || 0) > 0 || (b.r || 0) > 0).forEach((b) => {
      let pts = (b.r || 0) + (b.f4 || 0) * 1 + (b.f6 || 0) * 2;
      if (b.r >= 100) pts += 16;
      else if (b.r >= 50) pts += 8;
      if (b.b >= 10 && (b.r * 100) / b.b >= 150) pts += 6;
      add(b.nm, inn.bc, pts, `${b.r}(${b.b})`);
    });
    inn.bwl.filter((bw) => (bw.lb || 0) > 0 || (bw.w || 0) > 0).forEach((bw) => {
      let pts = (bw.w || 0) * 25 + (bw.m || 0) * 12;
      if (bw.w >= 5) pts += 16;
      else if (bw.w >= 3) pts += 8;
      if (bw.lb >= 12 && runRateNum(bw.r || 0, bw.lb || 0) <= 6) pts += 6;
      add(bw.nm, inn.blc, pts, `${bw.w}/${bw.r}`);
    });
  });
  return [...map.values()]
    .map((x) => ({ name: x.name, teamCode: x.teamCode, points: x.points, summary: x.notes.join(" • ") }))
    .sort((a, b) => b.points - a.points)
    .slice(0, 5);
}

/**
 * Computes real head-to-head statistics between two playing teams from saved/synced matches.
 * Matches teams case-insensitively by full name or short code in either home/away order.
 */
export function computeHeadToHead(matches, teamA, teamACode, teamB, teamBCode, formatFilter = "ALL") {
  const normAName = String(teamA || "").trim().toLowerCase();
  const normACode = String(teamACode || "").trim().toLowerCase();
  const normBName = String(teamB || "").trim().toLowerCase();
  const normBCode = String(teamBCode || "").trim().toLowerCase();

  const matchesSide = (candName, candCode, targetName, targetCode) => {
    const cn = String(candName || "").trim().toLowerCase();
    const cc = String(candCode || "").trim().toLowerCase();
    if (targetName && cn && cn === targetName) return true;
    if (targetCode && cc && cc === targetCode) return true;
    if (targetCode && cn && cn === targetCode) return true;
    if (targetName && cc && cc === targetName) return true;
    return false;
  };

  const sideOf = (candName, candCode) => {
    if (matchesSide(candName, candCode, normAName, normACode)) return "TEAM_A";
    if (matchesSide(candName, candCode, normBName, normBCode)) return "TEAM_B";
    return null;
  };

  const winnerFromText = (raw, m) => {
    const clean = String(raw || "").trim().toLowerCase();
    if (clean.includes("tied") || clean.includes("tie!")) return "TIE";
    const candidates = [
      [String(m.teamA || "").trim().toLowerCase(), String(m.teamACode || "").trim().toLowerCase(), sideOf(m.teamA, m.teamACode)],
      [String(m.teamB || "").trim().toLowerCase(), String(m.teamBCode || "").trim().toLowerCase(), sideOf(m.teamB, m.teamBCode)]
    ];
    for (const [nm, cd, side] of candidates) {
      if (!side) continue;
      if (nm && clean.startsWith(`${nm} won`)) return side;
      if (cd && clean.startsWith(`${cd} won`)) return side;
    }
    return null;
  };

  const matching = (matches || []).filter((m) => {
    if (formatFilter && formatFilter !== "ALL" && m.format !== formatFilter) return false;
    const direct = matchesSide(m.teamA, m.teamACode, normAName, normACode) &&
      matchesSide(m.teamB, m.teamBCode, normBName, normBCode);
    const reversed = matchesSide(m.teamA, m.teamACode, normBName, normBCode) &&
      matchesSide(m.teamB, m.teamBCode, normAName, normACode);
    return direct || reversed;
  });

  const makeTeam = (name, code) => ({
    name: String(name || code || "").trim(),
    code: String(code || String(name || "").trim().slice(0, 3)).trim().toUpperCase(),
    wins: 0, inningsBatted: 0, totalRuns: 0, totalLegalBalls: 0,
    highestTotal: null, lowestFull: null, lowestFallback: null,
    totalFours: 0, totalSixes: 0, totalWicketsTaken: 0
  });

  const a = makeTeam(teamA, teamACode);
  const b = makeTeam(teamB, teamBCode);
  let ties = 0;
  let completedMeetings = 0;
  let liveMeetings = 0;
  const recentMeetings = [];

  for (const m of matching) {
    const snap = decodeSnapshot(m.snapshotJson);
    const i1 = snap?.innings1 || {
      bt: m.innings1Team || m.teamA, bc: m.teamACode,
      r: Number(m.innings1Score || 0), w: Number(m.innings1Wickets || 0),
      lb: Number(m.innings1Balls || 0), cmp: false, dec: false, bat: []
    };
    const i2 = snap?.innings2 || ((Number(m.innings2Balls || 0) > 0 || Number(m.innings2Score || 0) > 0) ? {
      bt: m.innings2Team || m.teamB, blt: i1.bt, bc: m.teamBCode, blc: m.teamACode,
      r: Number(m.innings2Score || 0), w: Number(m.innings2Wickets || 0),
      lb: Number(m.innings2Balls || 0), cmp: false, dec: false, bat: []
    } : null);
    const maxW = maxWicketsFor(snap);
    const totalOvers = Number(m.totalOvers || 0);

    for (const inn of [i1, i2].filter(Boolean)) {
      const hasActivity = (inn.lb || 0) > 0 || (inn.r || 0) > 0 || (inn.w || 0) > 0 || inn.cmp || inn.dec;
      if (!hasActivity) continue;
      const batSide = sideOf(inn.bt, inn.bc);
      if (!batSide) continue;
      const isFull = Boolean(inn.cmp || inn.dec || (inn.w || 0) >= maxW || (totalOvers > 0 && (inn.lb || 0) >= totalOvers * 6));
      const fours = (inn.bat || []).reduce((acc, x) => acc + Number(x.f4 || 0), 0);
      const sixes = (inn.bat || []).reduce((acc, x) => acc + Number(x.f6 || 0), 0);
      const target = batSide === "TEAM_A" ? a : b;
      const opp = batSide === "TEAM_A" ? b : a;
      target.inningsBatted += 1;
      target.totalRuns += Number(inn.r || 0);
      target.totalLegalBalls += Number(inn.lb || 0);
      target.highestTotal = target.highestTotal === null ? Number(inn.r || 0) : Math.max(target.highestTotal, Number(inn.r || 0));
      if (isFull) {
        target.lowestFull = target.lowestFull === null ? Number(inn.r || 0) : Math.min(target.lowestFull, Number(inn.r || 0));
      } else {
        target.lowestFallback = target.lowestFallback === null ? Number(inn.r || 0) : Math.min(target.lowestFallback, Number(inn.r || 0));
      }
      target.totalFours += fours;
      target.totalSixes += sixes;
      opp.totalWicketsTaken += Number(inn.w || 0);
    }

    let outcome = "LIVE";
    if (m.status === "COMPLETED") {
      completedMeetings += 1;
      let resolved = winnerFromText(m.resultText, m);
      if (!resolved) {
        if (i2 && ((i2.lb || 0) > 0 || (i2.r || 0) > 0 || (i1.r || 0) > 0)) {
          const s1 = sideOf(i1.bt, i1.bc);
          const s2 = sideOf(i2.bt, i2.bc);
          if ((i1.r || 0) > (i2.r || 0) && s1) resolved = s1;
          else if ((i2.r || 0) > (i1.r || 0) && s2) resolved = s2;
          else resolved = "TIE";
        } else {
          resolved = "TIE";
        }
      }
      outcome = resolved;
      if (resolved === "TEAM_A") a.wins += 1;
      else if (resolved === "TEAM_B") b.wins += 1;
      else if (resolved === "TIE") ties += 1;
    } else {
      liveMeetings += 1;
    }

    const scoreSummary = i2 && ((i2.lb || 0) > 0 || (i2.r || 0) > 0 || (i2.w || 0) > 0)
      ? `${i1.bc || i1.bt} ${i1.r || 0}/${i1.w || 0}  vs  ${i2.bc || i2.bt} ${i2.r || 0}/${i2.w || 0}`
      : `${i1.bc || i1.bt} ${i1.r || 0}/${i1.w || 0}  •  ${oversText(i1.lb || 0)} ov`;

    recentMeetings.push({
      matchId: m.id,
      title: m.title,
      formatLabel: m.format || "T20I",
      venue: m.venue || "",
      scoreSummary,
      resultText: m.resultText || "",
      outcome
    });
  }

  const finalize = (s) => ({
    name: s.name,
    code: s.code,
    wins: s.wins,
    inningsBatted: s.inningsBatted,
    totalRuns: s.totalRuns,
    totalLegalBalls: s.totalLegalBalls,
    averageScore: s.inningsBatted > 0 ? s.totalRuns / s.inningsBatted : null,
    runRate: s.totalLegalBalls > 0 ? s.totalRuns / (s.totalLegalBalls / 6) : null,
    highestTotal: s.highestTotal,
    lowestTotal: s.lowestFull !== null ? s.lowestFull : s.lowestFallback,
    totalFours: s.totalFours,
    totalSixes: s.totalSixes,
    totalWicketsTaken: s.totalWicketsTaken
  });

  return {
    teamA: finalize(a),
    teamB: finalize(b),
    totalMeetings: matching.length,
    completedMeetings,
    liveMeetings,
    ties,
    recentMeetings: recentMeetings.slice(0, 5)
  };
}

export function formatShareSummary(match) {
  const snap = decodeSnapshot(match.snapshotJson);
  if (!snap) return `${match.title}\n${match.resultText || ""}`;
  const i1 = snap.innings1;
  const i2 = snap.innings2;
  const lines = [
    `🏏 ${match.title} (${match.format})`,
    `📍 ${match.venue}`,
    "",
    `${i1.bt}: ${i1.r}/${i1.w} (${oversText(i1.lb)} ov)`
  ];
  if (i2) lines.push(`${i2.bt}: ${i2.r}/${i2.w} (${oversText(i2.lb)} ov)`);
  lines.push("", `Status: ${match.resultText}`);
  const mvp = computeMvpLeaderboard(match)[0];
  if (mvp) lines.push(`⭐ Top Impact: ${mvp.name} (${mvp.teamCode}) — ${mvp.summary}`);
  lines.push("Scored live on CreaseLive");
  return lines.join("\n");
}

export function formatPlayerShareCard(profile) {
  const p = profile || {};
  const batAvg = p.careerOuts > 0 ? (p.careerRuns / p.careerOuts).toFixed(1) : "—";
  const sr = p.careerBallsFaced > 0 ? ((p.careerRuns * 100) / p.careerBallsFaced).toFixed(1) : "0.0";
  const econ = p.careerBallsBowled > 0 ? (p.careerRunsConceded / (p.careerBallsBowled / 6)).toFixed(2) : "0.00";
  const bowlAvg = p.careerWickets > 0 ? (p.careerRunsConceded / p.careerWickets).toFixed(1) : "0.0";
  return [
    `🏏 ${p.displayName || "Cricket Player"} — Career Cricket Card`,
    `Role: ${p.playerRole || "ALL_ROUNDER"}`,
    `Matches: ${p.matchesPlayed || 0}`,
    `Batting: ${p.careerRuns || 0} runs | HS ${p.highestScore || 0} | Avg ${batAvg} | SR ${sr}`,
    `50s/100s: ${p.fifties || 0}/${p.hundreds || 0} | 4s/6s: ${p.careerFours || 0}/${p.careerSixes || 0}`,
    `Bowling: ${p.careerWickets || 0} wkts | Econ ${econ} | Avg ${bowlAvg}`,
    "Tracked on CreaseLive"
  ].join("\n");
}

// ---------- Natural Broadcast Commentary (zero robotic abbreviations) ----------
export function expandLegacyDismissals(raw, lang) {
  let text = String(raw || "")
    .replaceAll("[FREE HIT]", "Free hit.")
    .replaceAll(" — ", ", ")
    .replaceAll("-এর", " এর")
    .replaceAll("-কে", " কে")
    .replaceAll("MCC নিয়ম", "ক্রিকেটের নিয়ম");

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
    case "TIMED_OUT": return "timed out";
    case "OBSTRUCTING_FIELD": return "obstructing the field";
    case "HIT_BALL_TWICE": return "hit the ball twice";
    default: return "out";
  }
}

function pickVariant(arr, seq) {
  return arr[Math.abs(seq || 0) % arr.length];
}

function naturalWicketLine(type, dismissed, bowler, fielder, lang, seq) {
  const f = (fielder || "").trim();
  if (lang === "bn") {
    if (type === "BOWLED") return pickVariant([
      `ক্লিন বোল্ড! ${bowler} এর দারুণ এক ডেলিভারিতে সরাসরি স্টাম্প ছিটকে গেল, সাজঘরে ফিরছেন ${dismissed}।`,
      `বোল্ড বাই ${bowler}! নিখুঁত লাইন ও লেন্থের বল, কিছু করার ছিল না ${dismissed} এর!`,
      `উইকেট! সোজা স্টাম্প উড়িয়ে দিলেন ${bowler}, ফিরে যেতে হচ্ছে ${dismissed} কে।`
    ], seq);
    if (type === "CAUGHT") return f ? pickVariant([
      `আউট! ${bowler} এর বলে দুর্দান্ত একটা ক্যাচ ধরলেন ${f}! ফিরে যাচ্ছেন ${dismissed}।`,
      `উইকেট! হাওয়ায় ভাসিয়ে দিয়েছিলেন ${dismissed}, কোনো ভুল না করে দারুণ ক্যাচ নিলেন ${f}! বোলার ছিলেন ${bowler}।`,
      `চমৎকার ক্যাচ ধরলেন ${f}! ${bowler} পেলেন বড় একটি সাফল্য, আউট হলেন ${dismissed}।`
    ], seq) : `আউট! নিজের বলেই দুর্দান্ত ক্যাচ ধরলেন ${bowler}! ফিরছেন ${dismissed}।`;
    if (type === "CAUGHT_AND_BOWLED") return `আউট! নিজের বলেই দুর্দান্ত ফিরতি ক্যাচ ধরলেন ${bowler}! ফিরে যেতে হচ্ছে ${dismissed} কে।`;
    if (type === "LBW") return `আউট! এলবিডব্লিউ! ${bowler} এর বল সরাসরি প্যাডে লেগেছে, ফিরে যাচ্ছেন ${dismissed}।`;
    if (type === "RUN_OUT") return f ? `রান আউট! ${f} এর নিখুঁত থ্রোতে ক্রিজের বাইরে ধরা পড়লেন ${dismissed}!` : `রান আউট! সামান্য ব্যবধানে ক্রিজের বাইরে থাকলেন ${dismissed}!`;
    if (type === "STUMPED") return f ? `আউট! ${bowler} এর বলে দারুণ স্টাম্পিং করলেন ${f}! ফিরে যাচ্ছেন ${dismissed}।` : `আউট! ${bowler} এর বলে স্টাম্পড হলেন ${dismissed}!`;
    if (type === "HIT_WICKET") return `হিট উইকেট! দুর্ভাগ্যজনকভাবে স্টাম্পে আঘাত করলেন ${dismissed}, উইকেট পেলেন ${bowler}।`;
    if (type === "TIMED_OUT") return `টাইমড আউট! নির্ধারিত সময়ের মধ্যে মাঠে না আসায় আউট ঘোষিত হলেন ${dismissed}।`;
    if (type === "OBSTRUCTING_FIELD") return `ফিল্ডে বাধা দেওয়ার অপরাধে আউট হলেন ${dismissed}!`;
    if (type === "HIT_BALL_TWICE") return `বলে দুবার আঘাত করায় আউট ঘোষিত হলেন ${dismissed}!`;
    return `উইকেট! ফিরে যাচ্ছেন ${dismissed}, দারুণ সাফল্য পেলেন ${bowler}!`;
  }
  if (lang === "hi") {
    if (type === "BOWLED") return `क्लीन बोल्ड! ${bowler} ने शानदार गेंद पर स्टंप्स उड़ा दिए, आउट हुए ${dismissed}!`;
    if (type === "CAUGHT") return f ? `आउट! ${bowler} की गेंद पर ${f} ने शानदार कैच पकड़ा! वापस लौट रहे हैं ${dismissed}।` : `आउट! खुद ही शानदार कैच पकड़ा ${bowler} ने!`;
    if (type === "LBW") return `एलबीडब्ल्यू! ${bowler} ने ${dismissed} को सीधे पैड पर फंसा लिया!`;
    if (type === "RUN_OUT") return f ? `रन आउट! ${f} के सटीक थ्रो पर लौट रहे हैं ${dismissed}!` : `रन आउट! क्रीज से बाहर रह गए ${dismissed}!`;
    if (type === "STUMPED") return f ? `स्टंप्ड! ${bowler} की गेंद पर ${f} की बिजली जैसी स्टंपिंग!` : `स्टंप्ड आउट हुए ${dismissed}!`;
    return `विकेट! ${bowler} को बड़ी सफलता, आउट हुए ${dismissed}!`;
  }
  if (lang === "ur") {
    if (type === "BOWLED") return `کلین بولڈ! ${bowler} نے اسٹمپس اڑا دیے، آؤٹ ہوئے ${dismissed}!`;
    if (type === "CAUGHT") return f ? `آؤٹ! ${bowler} کی گیند پر ${f} نے شاندار کیچ پکڑا! واپس جا رہے ہیں ${dismissed}۔` : `آؤٹ! خود ہی شاندار کیچ پکڑا ${bowler} نے!`;
    if (type === "LBW") return `ایل بی ڈبلیو! ${bowler} نے ${dismissed} کو شکار کر لیا!`;
    if (type === "RUN_OUT") return f ? `رن آؤٹ! ${f} کی عمدہ تھرو نے ${dismissed} کو پویلین بھیج دیا!` : `رن آؤٹ! کریز سے باہر رہ گئے ${dismissed}!`;
    if (type === "STUMPED") return f ? `اسٹمپڈ! ${bowler} کی گیند پر ${f} کی زبردست اسٹمپنگ!` : `اسٹمپڈ آؤٹ ہوئے ${dismissed}!`;
    return `وکٹ! ${bowler} کو بڑی کامیابی ملی، آؤٹ ہوئے ${dismissed}!`;
  }
  if (type === "BOWLED") return pickVariant([
    `Clean bowled by ${bowler}! The stumps are shattered and ${dismissed} departs!`,
    `TIMBER! ${bowler} beats the bat and crashes straight into the stumps!`,
    `Gone! Bowled by ${bowler} with a peach of a delivery!`
  ], seq);
  if (type === "CAUGHT") return f ? pickVariant([
    `OUT! Brilliant catch by ${f} off the bowling of ${bowler}! ${dismissed} has to go.`,
    `In the air and taken! ${f} makes no mistake and ${bowler} gets the breakthrough!`,
    `What a grab by ${f}! ${dismissed} walks back, credit to ${bowler}!`
  ], seq) : `OUT! Caught and bowled by ${bowler}! Terrific return catch!`;
  if (type === "CAUGHT_AND_BOWLED") return `OUT! Terrific return catch by ${bowler} off his own bowling!`;
  if (type === "LBW") return `OUT! Trapped right in front! ${bowler} wins the LBW appeal against ${dismissed}!`;
  if (type === "RUN_OUT") return f ? `RUN OUT! Sharp throw by ${f} catches ${dismissed} short of the crease!` : `RUN OUT! ${dismissed} is stranded short!`;
  if (type === "STUMPED") return f ? `OUT! Lightning stumping by ${f} off ${bowler}! ${dismissed} walks back.` : `OUT! Stumped off ${bowler}!`;
  if (type === "HIT_WICKET") return `HIT WICKET! Unfortunate for ${dismissed}, wicket credited to ${bowler}.`;
  return `WICKET! ${dismissed} departs, struck by ${bowler}!`;
}

function buildDeliveryCommentary({ batter, dismissed, bowler, runsBat, extraType, extraRuns, wicket, wicketType, fielder, isOverComplete, overNum, team, score, wickets, lang, seq, milestoneNote, shortRun }) {
  let line = "";
  if (extraType === "PENALTY") {
    line = lang === "bn" ? "৫ রান পেনাল্টি যোগ হলো ব্যাটিং দলের সংগ্রহে।"
      : lang === "hi" ? "बल्लेबाज़ी टीम को 5 पेनल्टी रन मिले।"
      : lang === "ur" ? "بیٹنگ ٹیم کو 5 پینلٹی رنز ملے۔"
      : "5 penalty runs awarded to the batting side.";
  } else if (wicket) {
    line = naturalWicketLine(wicketType, dismissed, bowler, fielder, lang, seq);
  } else if (lang === "bn") {
    if (extraType === "WIDE") line = extraRuns > 0 ? `ওয়াইড বল, সাথে আরও ${extraRuns} রান দৌড়ে নিলেন ব্যাটাররা!` : `ওয়াইড বল। লাইনের বাইরে করলেন ${bowler}।`;
    else if (extraType === "NO_BALL") line = runsBat > 0 ? `নো-বল! ব্যাট থেকে ${runsBat} রান, পরের বল ফ্রি হিট!` : `নো-বল! ওভারস্টেপ করলেন ${bowler}, পরের বল ফ্রি হিট!`;
    else if (extraType === "BYE") line = `বাই রান! ${extraRuns} রান যোগ হলো।`;
    else if (extraType === "LEG_BYE") line = `লেগ-বাই! ${extraRuns} রান যোগ হলো।`;
    else if (runsBat === 6) line = pickVariant([`ছক্কা! বিশাল ছক্কা হাঁকালেন ${batter}!`, `বল মাঠের বাইরে! ${bowler} এর বলে দারুণ ছক্কা ${batter} এর!`], seq);
    else if (runsBat === 4) line = pickVariant([`চার! চমৎকার শটে বাউন্ডারি আদায় করলেন ${batter}!`, `দুর্দান্ত চার! গ্যাপ খুঁজে নিলেন ${batter}!`], seq);
    else if (runsBat === 0) line = pickVariant([`ভালো বল করলেন ${bowler}, কোনো রান নয়।`, `ডট বল, সতর্ক হয়ে খেললেন ${batter}।`], seq);
    else if (runsBat === 1) line = `১ রান নিয়ে স্ট্রাইক বদলালেন ${batter}।`;
    else line = `চমৎকার দৌড়ে ${runsBat} রান তুলে নিলেন ব্যাটাররা।`;
  } else if (lang === "hi") {
    if (extraType === "WIDE") line = extraRuns > 0 ? `वाइड और साथ में ${extraRuns} रन!` : `वाइड गेंद! ${bowler} लाइन से बाहर।`;
    else if (extraType === "NO_BALL") line = `नो-बॉल! बल्ले से ${runsBat} रन, अगली गेंद फ्री हिट!`;
    else if (extraType === "BYE") line = `बाई के ${extraRuns} रन।`;
    else if (extraType === "LEG_BYE") line = `लेग-बाई के ${extraRuns} रन।`;
    else if (runsBat === 6) line = `छक्का! ${batter} का लाजवाब शॉट!`;
    else if (runsBat === 4) line = `चौका! शानदार बाउंड्री ${batter} के बल्ले से!`;
    else if (runsBat === 0) line = `अच्छी गेंद ${bowler} की, कोई रन नहीं।`;
    else line = `${batter} ने ${runsBat} रन लिए।`;
  } else if (lang === "ur") {
    if (extraType === "WIDE") line = `وائیڈ بال! ${bowler} لائن سے ہٹ گئے۔`;
    else if (extraType === "NO_BALL") line = `نو بال! بیٹ سے ${runsBat} رنز، اگلی گیند فری ہٹ!`;
    else if (extraType === "BYE") line = `بائی کے ${extraRuns} رنز۔`;
    else if (extraType === "LEG_BYE") line = `لیگ بائی کے ${extraRuns} رنز۔`;
    else if (runsBat === 6) line = `چھکا! ${batter} کا زبردست شاٹ!`;
    else if (runsBat === 4) line = `چوکا! شاندار باؤنڈری ${batter} کی!`;
    else if (runsBat === 0) line = `عمدہ گیند ${bowler} کی، کوئی رن نہیں۔`;
    else line = `${batter} نے ${runsBat} رنز لیے۔`;
  } else {
    if (extraType === "WIDE") line = extraRuns > 0 ? `Wide plus ${extraRuns} extra run${extraRuns === 1 ? "" : "s"}!` : `Wide ball from ${bowler}.`;
    else if (extraType === "NO_BALL") line = runsBat > 0 ? `No-ball! ${runsBat} off the bat. Free hit coming up!` : `No-ball! ${bowler} oversteps. Free hit next!`;
    else if (extraType === "BYE") line = `${extraRuns} bye${extraRuns === 1 ? "" : "s"} taken.`;
    else if (extraType === "LEG_BYE") line = `${extraRuns} leg bye${extraRuns === 1 ? "" : "s"}.`;
    else if (runsBat === 6) line = pickVariant([`SIX! Huge strike from ${batter} off ${bowler}!`, `Launched over the ropes! Maximum by ${batter}!`], seq);
    else if (runsBat === 4) line = pickVariant([`FOUR! Cracked to the boundary by ${batter}!`, `Glorious timing! Four runs for ${batter}!`], seq);
    else if (runsBat === 0) line = pickVariant([`Good delivery from ${bowler}. No run.`, `Dot ball, solidly defended by ${batter}.`], seq);
    else if (runsBat === 1) line = `Single taken by ${batter}.`;
    else line = `${runsBat} runs! Crisp running between the wickets.`;
  }
  if (shortRun) line += lang === "bn" ? " (শর্ট রান -১)" : " (1 short run deducted)";
  if (milestoneNote) line += ` ${milestoneNote}`;
  if (isOverComplete) {
    line += lang === "bn"
      ? ` ${overNum} ওভার শেষে ${team} এর সংগ্রহ ${wickets} উইকেটে ${score} রান।`
      : lang === "hi"
      ? ` ${overNum} ओवर बाद ${team} का स्कोर ${score}/${wickets}।`
      : lang === "ur"
      ? ` ${overNum} اوور مکمل، ${team} کا اسکور ${score}/${wickets}۔`
      : ` End of over ${overNum}: ${team} are ${score} for ${wickets}.`;
  }
  return line;
}

export function renamePlayerInSnapshot(snap, teamName, isTeamA, renamesMap) {
  const entries = Object.entries(renamesMap || {}).filter(([o, n]) => o && n && o.toLowerCase() !== n.toLowerCase());
  if (!entries.length) return snap;
  const swapName = (val) => {
    if (!val) return val;
    for (const [oldN, newN] of entries) {
      if (val.toLowerCase() === oldN.toLowerCase()) return newN;
    }
    return val;
  };
  const escapeRx = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const replaceDismissal = (dt) => {
    if (!dt) return dt;
    let out = dt;
    for (const [oldN, newN] of entries) {
      // Unicode-safe token boundary so Bengali/Hindi/Urdu and dotted names (e.g. R. Sharma) rename accurately
      const rx = new RegExp(`(^|[\\s(,])${escapeRx(oldN)}(?=$|[\\s),.!।۔])`, "gi");
      out = out.replace(rx, (_, pre) => `${pre}${newN}`);
    }
    return out;
  };

  const patchInnings = (inn) => {
    if (!inn) return;
    const isBatting = inn.bt.toLowerCase() === teamName.toLowerCase();
    const isBowling = inn.blt.toLowerCase() === teamName.toLowerCase();
    if (isBatting) {
      inn.sn = swapName(inn.sn);
      inn.nsn = swapName(inn.nsn);
      inn.bat.forEach((b) => { b.nm = swapName(b.nm); });
      inn.fow.forEach((f) => { f.bn = swapName(f.bn); });
      inn.shots.forEach((s) => { s.b = swapName(s.b); });
      inn.phs.forEach((p) => { p.b1 = swapName(p.b1); p.b2 = swapName(p.b2); });
    }
    if (isBowling) {
      inn.cbn = swapName(inn.cbn);
      inn.pbn = swapName(inn.pbn);
      inn.bwl.forEach((bw) => { bw.nm = swapName(bw.nm); });
      inn.ovs.forEach((ov) => { ov.bw = swapName(ov.bw); });
      inn.bat.forEach((b) => { b.dt = replaceDismissal(b.dt); });
      inn.fow.forEach((f) => { f.dt = replaceDismissal(f.dt); });
    }
  };
  patchInnings(snap.innings1);
  patchInnings(snap.innings2);
  if (isTeamA) snap.sqA = normalizeSquad(snap.sqA.map(swapName));
  else snap.sqB = normalizeSquad(snap.sqB.map(swapName));
  return snap;
}

export function createInitialSnapshot({
  teamA, teamACode, teamB, teamBCode, tossWinner, tossDecision, format,
  opener1, opener2, openingBowler, teamASquad = [], teamBSquad = [],
  pitch = "Balanced Night Track", umpires = "", drsCount = 2, superOver = false
}) {
  const safeA = teamA.trim();
  const safeB = teamB.trim();
  const teamABats = (tossWinner.toLowerCase() === safeA.toLowerCase() && tossDecision === "BAT") ||
    (tossWinner.toLowerCase() === safeB.toLowerCase() && tossDecision === "BOWL");
  const bt = teamABats ? safeA : safeB;
  const bc = teamABats ? teamACode : teamBCode;
  const blt = teamABats ? safeB : safeA;
  const blc = teamABats ? teamBCode : teamACode;

  const p1 = (opener1 || "").trim() || `${bc} Opener 1`;
  let p2 = (opener2 || "").trim() || `${bc} Opener 2`;
  if (p1.toLowerCase() === p2.toLowerCase()) p2 = `${p2} 2`;
  const b1 = (openingBowler || "").trim() || `${blc} Bowler 1`;

  let sqA = normalizeSquad(teamASquad);
  let sqB = normalizeSquad(teamBSquad);
  if (teamABats) {
    sqA = appendPlayerIfMissing(appendPlayerIfMissing(sqA, p1), p2);
    sqB = appendPlayerIfMissing(sqB, b1);
  } else {
    sqB = appendPlayerIfMissing(appendPlayerIfMissing(sqB, p1), p2);
    sqA = appendPlayerIfMissing(sqA, b1);
  }

  return {
    activeInningsNumber: 1,
    nextSequence: 1,
    needNewBowler: false,
    superOver: Boolean(superOver),
    pitch: (pitch || "").trim() || "Balanced Night Track",
    umpires: (umpires || "").trim(),
    sqA,
    sqB,
    innings1: {
      n: 1, bt, blt, bc, blc,
      r: 0, w: 0, lb: 0, wd: 0, nb: 0, by: 0, lby: 0, pen: 0,
      sn: p1, nsn: p2, cbn: b1, pbn: "", fh: false,
      col: [], cor: 0, cot: 0, cow: 0, coex: false, pr: 0, pb: 0, ltm: 0,
      drsb: drsCount, drsw: drsCount, dec: false, cmp: false,
      bat: [
        { nm: p1, r: 0, b: 0, f4: 0, f6: 0, out: false, dt: "not out", a50: false, a100: false, a150: false },
        { nm: p2, r: 0, b: 0, f4: 0, f6: 0, out: false, dt: "not out", a50: false, a100: false, a150: false }
      ],
      bwl: [{ nm: b1, lb: 0, m: 0, r: 0, w: 0, wd: 0, nb: 0, a3: false, a5: false, cwb: 0 }],
      fow: [], ovs: [], shots: [], phs: []
    },
    history: []
  };
}

export function computeDelivery(match, snap, input, commentaryLang = "en") {
  const prevFrame = encodeSnapshot(snap, false);
  const inn = activeInnings(snap);
  const extraType = input.extraType || "NONE";
  const shortRun = Boolean(input.shortRun);
  let runsBat = ["WIDE", "BYE", "LEG_BYE", "PENALTY"].includes(extraType) ? 0 : Math.max(0, Number(input.runsBat || 0));
  let extraRuns = extraType === "PENALTY"
    ? 5
    : (extraType === "BYE" || extraType === "LEG_BYE" ? Math.max(1, Number(input.extraRuns || 1)) : Math.max(0, Number(input.extraRuns || 0)));

  if (shortRun) {
    if (runsBat > 0) runsBat = Math.max(0, runsBat - 1);
    else if (extraRuns > 0 && (extraType === "BYE" || extraType === "LEG_BYE" || extraType === "WIDE")) {
      extraRuns = Math.max(0, extraRuns - 1);
    }
  }

  const isLegal = extraType !== "WIDE" && extraType !== "NO_BALL" && extraType !== "PENALTY";
  const wasFreeHit = Boolean(inn.fh);
  const allowedList = allowedWicketTypes(extraType, wasFreeHit).map((w) => w.id);
  const isWicket = Boolean(input.isWicket) && allowedList.includes(input.wicketType || "CAUGHT");
  const wicketType = isWicket ? (input.wicketType || "CAUGHT") : "";

  const overBefore = Math.floor(inn.lb / 6);
  const ballInOverBefore = inn.lb % 6;

  const striker = ensureBatter(inn, inn.sn);
  const nonStriker = ensureBatter(inn, inn.nsn);
  const bowler = ensureBowler(inn, inn.cbn);

  let totalAdded = 0;
  let bowlerRuns = 0;
  if (extraType === "WIDE") {
    totalAdded = 1 + extraRuns;
    bowlerRuns = totalAdded;
    inn.wd += totalAdded;
    bowler.wd += 1;
  } else if (extraType === "NO_BALL") {
    const nbAdd = 1 + extraRuns;
    totalAdded = nbAdd + runsBat;
    bowlerRuns = totalAdded;
    inn.nb += nbAdd;
    bowler.nb += 1;
  } else if (extraType === "BYE") {
    totalAdded = extraRuns;
    inn.by += extraRuns;
  } else if (extraType === "LEG_BYE") {
    totalAdded = extraRuns;
    inn.lby += extraRuns;
  } else if (extraType === "PENALTY") {
    totalAdded = 5;
    inn.pen += 5;
  } else {
    totalAdded = runsBat;
    bowlerRuns = runsBat;
  }

  inn.r += totalAdded;
  bowler.r += bowlerRuns;

  if (extraType !== "WIDE" && extraType !== "PENALTY") {
    striker.b += 1;
    striker.r += runsBat;
    if (runsBat === 4) striker.f4 += 1;
    if (runsBat === 6) striker.f6 += 1;
  }

  if (input.shotZone && runsBat > 0) {
    inn.shots.push({ z: input.shotZone, r: runsBat, b: striker.nm });
    if (inn.shots.length > 80) inn.shots.shift();
  }

  if (isLegal) {
    inn.lb += 1;
    bowler.lb += 1;
  }

  const displayLabel = isWicket
    ? (extraType === "WIDE" ? "WD+W" : extraType === "NO_BALL" ? "NB+W" : "W")
    : extraType === "WIDE" ? (extraRuns > 0 ? `${1 + extraRuns}WD` : "WD")
    : extraType === "NO_BALL" ? (runsBat + extraRuns > 0 ? `${1 + runsBat + extraRuns}NB` : "NB")
    : extraType === "BYE" ? (extraRuns > 0 ? `${extraRuns}B` : "0")
    : extraType === "LEG_BYE" ? (extraRuns > 0 ? `${extraRuns}LB` : "0")
    : extraType === "PENALTY" ? "+5P"
    : String(runsBat);

  inn.col.push(displayLabel);
  inn.cor += bowlerRuns;
  inn.cot += totalAdded;
  if (extraType === "WIDE" || extraType === "NO_BALL") inn.coex = true;

  const alerts = [];
  let milestoneTag = "";
  let milestoneNote = "";
  let dismissedName = "";
  const fielder = (input.fielderName || "").trim();
  const maxWickets = maxWicketsFor(snap);

  if (isWicket) {
    const wtMeta = WICKET_TYPES.find((w) => w.id === wicketType);
    const dismissedIsNonStriker = wicketType === "RUN_OUT" && input.dismissedBatterName === inn.nsn;
    const victim = dismissedIsNonStriker ? nonStriker : striker;
    dismissedName = victim.nm;
    victim.out = true;
    victim.dt = formatDismissalCode(wicketType, inn.cbn, fielder);
    inn.w += 1;
    inn.cow += 1;

    if (wtMeta?.bowlerCredit) {
      bowler.w += 1;
      bowler.cwb = (bowler.cwb || 0) + 1;
      if (bowler.cwb === 3) {
        milestoneTag = "HAT-TRICK";
        milestoneNote = `HAT-TRICK by ${bowler.nm}!`;
        alerts.push({ title: "HAT-TRICK!", body: `${bowler.nm} takes 3 in 3!`, tag: "HAT-TRICK", isWicket: true });
      } else if (bowler.w === 5 && !bowler.a5) {
        bowler.a5 = true;
        milestoneTag = "5-FER";
        alerts.push({ title: "5-WICKET HAUL!", body: `${bowler.nm} (${bowler.w}/${bowler.r})`, tag: "5-FER", isWicket: true });
      } else if (bowler.w === 3 && !bowler.a3) {
        bowler.a3 = true;
        milestoneTag = "3-FER";
        alerts.push({ title: "3-WICKET HAUL!", body: `${bowler.nm} (${bowler.w}/${bowler.r})`, tag: "3-FER", isWicket: true });
      }
    } else if (isLegal) {
      bowler.cwb = 0;
    }

    alerts.push({ title: `WICKET • ${inn.bt} ${inn.r}/${inn.w}`, body: `${dismissedName} (${victim.r} off ${victim.b}) — ${victim.dt}`, tag: "WICKET", isWicket: true });

    // Include any runs/legal ball completed on the dismissal delivery (e.g. Run Out) in partnership
    if (extraType !== "PENALTY") {
      inn.pr += totalAdded;
      if (isLegal) inn.pb += 1;
    }

    inn.fow.push({ wn: inn.w, s: inn.r, ov: oversText(inn.lb), bn: dismissedName, dt: victim.dt });
    inn.phs.push({ wn: inn.w, b1: inn.sn, b2: inn.nsn, r: inn.pr, b: inn.pb });
    inn.pr = 0;
    inn.pb = 0;

    if (inn.w < maxWickets) {
      let nextBatter = (input.newBatterName || "").trim() || `${inn.bc} #${inn.w + 2}`;
      const otherEnd = dismissedIsNonStriker ? inn.sn : inn.nsn;
      if (nextBatter.toLowerCase() === otherEnd.toLowerCase()) nextBatter = `${inn.bc} #${inn.w + 2}`;
      if (inn.bt.toLowerCase() === match.teamA.toLowerCase()) snap.sqA = appendPlayerIfMissing(snap.sqA, nextBatter);
      else snap.sqB = appendPlayerIfMissing(snap.sqB, nextBatter);
      ensureBatter(inn, nextBatter);
      if (dismissedIsNonStriker) inn.nsn = nextBatter;
      else inn.sn = nextBatter;
    }
  } else {
    if (extraType === "PENALTY") {
      // Penalty does not rotate strike or affect legal ball count
    } else {
      if (isLegal) bowler.cwb = 0;
      inn.pr += totalAdded;
      if (isLegal) inn.pb += 1;
      const runningCount = (extraType === "WIDE" || extraType === "BYE" || extraType === "LEG_BYE") ? extraRuns : runsBat;
      if (runningCount % 2 === 1) {
        [inn.sn, inn.nsn] = [inn.nsn, inn.sn];
      }
      if (runsBat === 4) alerts.push({ title: "FOUR!", body: `${striker.nm} finds the boundary`, tag: "FOUR", isBoundary: true });
      if (runsBat === 6) alerts.push({ title: "SIX!", body: `${striker.nm} clears the ropes!`, tag: "SIX", isBoundary: true });
    }
  }

  // Batter milestones
  if (striker.r >= 150 && !striker.a150) {
    striker.a150 = true; milestoneTag = milestoneTag || "150";
    alerts.push({ title: `150 UP! ${striker.nm}`, body: `${striker.r} (${striker.b})`, tag: "150" });
  } else if (striker.r >= 100 && !striker.a100) {
    striker.a100 = true; milestoneTag = milestoneTag || "100";
    alerts.push({ title: `CENTURY! ${striker.nm}`, body: `${striker.r} (${striker.b})`, tag: "100" });
  } else if (striker.r >= 50 && !striker.a50) {
    striker.a50 = true; milestoneTag = milestoneTag || "50";
    alerts.push({ title: `HALF-CENTURY! ${striker.nm}`, body: `${striker.r} (${striker.b})`, tag: "50" });
  }

  // Team milestones every 50
  const milestoneStep = Math.floor(inn.r / 50) * 50;
  if (milestoneStep >= 50 && milestoneStep > (inn.ltm || 0)) {
    inn.ltm = milestoneStep;
    alerts.push({ title: `${inn.bc} ${milestoneStep} UP`, body: `${inn.r}/${inn.w} in ${oversText(inn.lb)} overs`, tag: `TEAM_${milestoneStep}` });
  }

  // Free hit transition
  if (extraType === "NO_BALL") inn.fh = true;
  else if (isLegal) inn.fh = false;

  // Over completion
  const isOverComplete = isLegal && inn.lb > 0 && inn.lb % 6 === 0;
  if (isOverComplete) {
    const isMaiden = inn.cor === 0 && !inn.coex;
    if (isMaiden) {
      bowler.m += 1;
      alerts.push({ title: "MAIDEN OVER!", body: `${bowler.nm} concedes 0 runs`, tag: "MAIDEN" });
    } else {
      alerts.push({ title: `Over ${Math.floor(inn.lb / 6)} Complete`, body: `${inn.bc} ${inn.r}/${inn.w} (${inn.cot} runs this over)`, tag: "OVER" });
    }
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
      const ballsLeft = maxBalls > 0 ? Math.max(0, maxBalls - inn.lb) : 0;
      resultText = maxBalls > 0
        ? `${inn.bc} need ${Math.max(0, target - inn.r)} off ${ballsLeft} balls`
        : `${inn.bt} need ${Math.max(0, target - inn.r)} runs`;
    }
  }

  const seq = Number(snap.nextSequence || 1);
  snap.nextSequence = seq + 1;
  snap.history = [...(snap.history || []).slice(-5), prevFrame];

  const commentary = buildDeliveryCommentary({
    batter: striker.nm,
    dismissed: dismissedName || striker.nm,
    bowler: bowler.nm,
    runsBat,
    extraType,
    extraRuns,
    wicket: isWicket,
    wicketType,
    fielder,
    isOverComplete,
    overNum: Math.floor(inn.lb / 6),
    team: inn.bt,
    score: inn.r,
    wickets: inn.w,
    lang: commentaryLang,
    seq,
    milestoneNote,
    shortRun
  }).slice(0, 500);

  const i1 = snap.innings1;
  const i2 = snap.innings2;
  const matchPatch = {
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
    snapshotJson: encodeSnapshot(snap)
  };

  const ballId = `b_${String(seq).padStart(6, "0")}`;
  const ballObj = {
    sequence: seq,
    innings: snap.activeInningsNumber,
    overNumber: Math.min(500, overBefore),
    ballInOver: Math.min(6, isLegal ? ballInOverBefore + 1 : ballInOverBefore),
    displayLabel: displayLabel.slice(0, 16) || "0",
    batterName: striker.nm.slice(0, 80),
    bowlerName: bowler.nm.slice(0, 80),
    runsBat,
    extraRuns,
    extraType,
    wicket: isWicket,
    wicketType: isWicket ? wicketType.slice(0, 40) : "",
    dismissedBatter: dismissedName.slice(0, 80),
    milestoneTag: milestoneTag.slice(0, 60),
    commentary,
    teamScoreAfter: inn.r,
    teamWicketsAfter: inn.w
  };

  return { matchPatch, ballId, ballObj, alerts, commentary };
}
