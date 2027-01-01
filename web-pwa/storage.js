// Dual storage layer: Firebase Firestore (Google Sign-In) + localStorage Guest Mode.
// Strictly follows firestore.rules field names, bounds, and COMPLETED immutability.
import {
  collection, doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc,
  onSnapshot, query, orderBy, writeBatch, serverTimestamp
} from "https://www.gstatic.com/firebasejs/11.4.0/firebase-firestore.js";
import { encodeSnapshot, decodeSnapshot } from "./engine.js";

const K_GUEST = "cl_guest";
const K_MATCHES = "cl_guest_matches";
const K_BALLS = "cl_guest_balls";
const K_PROFILE = "cl_guest_profile";

export const defaultProfile = (uid = "guest", displayName = "Guest Scorer") => ({
  userId: uid,
  displayName: (displayName || "Cricket Player").slice(0, 80),
  playerRole: "ALL_ROUNDER",
  battingStyle: "RIGHT_HAND",
  bowlingStyle: "FAST",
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
  fiveWicketHauls: 0
});

const safeReadJson = (key, fallback) => {
  try {
    const raw = localStorage.getItem(key);
    return raw ? JSON.parse(raw) : fallback;
  } catch (_) {
    return fallback;
  }
};

function safeWrite(key, value) {
  try {
    localStorage.setItem(key, value);
    return true;
  } catch (err) {
    throw new Error("Device storage is full. Please free space or sign in with Google to sync.");
  }
}

export const isGuestSaved = () => {
  try {
    return localStorage.getItem(K_GUEST) === "1";
  } catch (_) {
    return false;
  }
};
export const setGuestSaved = (flag) => {
  try {
    sessionStorage.removeItem(K_GUEST);
    if (flag) localStorage.setItem(K_GUEST, "1");
    else localStorage.removeItem(K_GUEST);
  } catch (_) {}
};

export function loadGuestMatches() {
  const list = safeReadJson(K_MATCHES, []);
  return Array.isArray(list) ? list : [];
}
export function saveGuestMatches(list) {
  safeWrite(K_MATCHES, JSON.stringify(list || []));
}

export function loadGuestBalls(matchId) {
  const map = safeReadJson(K_BALLS, {});
  const list = map[matchId];
  return Array.isArray(list) ? list : [];
}
export function saveGuestBallsMap(map) {
  safeWrite(K_BALLS, JSON.stringify(map || {}));
}
export function loadAllGuestBallsMap() {
  const m = safeReadJson(K_BALLS, {});
  return m && typeof m === "object" ? m : {};
}

export function loadGuestProfile() {
  const saved = safeReadJson(K_PROFILE, null);
  return saved ? { ...defaultProfile("guest", saved.displayName || "Guest Scorer"), ...saved } : defaultProfile("guest", "Guest Scorer");
}
export function saveGuestProfile(profile) {
  safeWrite(K_PROFILE, JSON.stringify(profile));
}

export function hasGuestData() {
  const matches = loadGuestMatches();
  const prof = loadGuestProfile();
  const hasStats = (prof.matchesPlayed || 0) > 0 || (prof.careerRuns || 0) > 0 || (prof.careerWickets || 0) > 0;
  return matches.length > 0 || hasStats;
}

export function clearGuestData() {
  localStorage.removeItem(K_MATCHES);
  localStorage.removeItem(K_BALLS);
  localStorage.removeItem(K_PROFILE);
  localStorage.removeItem(K_GUEST);
}

function clampInt(v, max) {
  const n = Math.floor(Number(v) || 0);
  return Math.max(0, Math.min(max, n));
}

function sanitizeProfilePayload(userId, p) {
  const validRoles = ["BATTER", "BOWLER", "ALL_ROUNDER", "WICKET_KEEPER"];
  const validBats = ["RIGHT_HAND", "LEFT_HAND"];
  const validBowls = ["FAST", "MEDIUM", "SPIN_OFF", "SPIN_LEG", "NONE"];
  return {
    userId,
    displayName: String(p.displayName || "Cricket Player").trim().slice(0, 80) || "Cricket Player",
    playerRole: validRoles.includes(p.playerRole) ? p.playerRole : "ALL_ROUNDER",
    battingStyle: validBats.includes(p.battingStyle) ? p.battingStyle : "RIGHT_HAND",
    bowlingStyle: validBowls.includes(p.bowlingStyle) ? p.bowlingStyle : "FAST",
    favoriteTeam: String(p.favoriteTeam || "").trim().slice(0, 60),
    matchesPlayed: clampInt(p.matchesPlayed, 100000),
    careerRuns: clampInt(p.careerRuns, 10000000),
    careerBallsFaced: clampInt(p.careerBallsFaced, 10000000),
    highestScore: clampInt(p.highestScore, 2000),
    careerOuts: clampInt(p.careerOuts, 100000),
    careerFours: clampInt(p.careerFours, 1000000),
    careerSixes: clampInt(p.careerSixes, 1000000),
    fifties: clampInt(p.fifties, 100000),
    hundreds: clampInt(p.hundreds, 100000),
    careerWickets: clampInt(p.careerWickets, 100000),
    careerBallsBowled: clampInt(p.careerBallsBowled, 10000000),
    careerRunsConceded: clampInt(p.careerRunsConceded, 10000000),
    fiveWicketHauls: clampInt(p.fiveWicketHauls, 10000)
  };
}

export async function ensureCloudProfile(db, user) {
  const ref = doc(db, "users", user.uid);
  const snap = await getDoc(ref);
  if (!snap.exists()) {
    const payload = sanitizeProfilePayload(user.uid, defaultProfile(user.uid, user.displayName || "Cricket Player"));
    await setDoc(ref, { ...payload, createdAt: serverTimestamp(), updatedAt: serverTimestamp() });
  }
}

export function subscribeMatches(db, uid, isGuest, onData, onError) {
  if (isGuest) {
    const list = loadGuestMatches().sort((a, b) => (b.updatedAtMs || 0) - (a.updatedAtMs || 0));
    onData(list);
    return () => {};
  }
  const q = query(collection(db, "users", uid, "matches"), orderBy("updatedAt", "desc"));
  return onSnapshot(q, (snap) => {
    const list = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
    onData(list);
  }, (err) => onError?.(err));
}

export function subscribeBalls(db, uid, isGuest, matchId, onData, onError) {
  if (!matchId) {
    onData([]);
    return () => {};
  }
  if (isGuest) {
    const list = loadGuestBalls(matchId).sort((a, b) => (b.sequence || 0) - (a.sequence || 0));
    onData(list);
    return () => {};
  }
  const q = query(collection(db, "users", uid, "matches", matchId, "balls"), orderBy("sequence", "desc"));
  return onSnapshot(q, (snap) => {
    const list = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
    onData(list);
  }, (err) => onError?.(err));
}

export function subscribeProfile(db, uid, isGuest, displayName, onData, onError) {
  if (isGuest) {
    onData(loadGuestProfile());
    return () => {};
  }
  return onSnapshot(doc(db, "users", uid), (snap) => {
    if (snap.exists()) onData(snap.data());
    else onData(defaultProfile(uid, displayName));
  }, (err) => onError?.(err));
}

export async function createMatch(db, uid, isGuest, matchId, matchObj) {
  const teamA = String(matchObj.teamA || "Team A").trim().slice(0, 60) || "Team A";
  const teamB = String(matchObj.teamB || "Team B").trim().slice(0, 60) || "Team B";
  const clean = {
    userId: uid,
    title: String(matchObj.title || `${teamA} vs ${teamB}`).trim().slice(0, 120) || `${teamA} vs ${teamB}`,
    format: ["T20I", "ODI", "TEST", "CUSTOM"].includes(matchObj.format) ? matchObj.format : "T20I",
    venue: String(matchObj.venue || "Cricket Ground").trim().slice(0, 120) || "Cricket Ground",
    teamA,
    teamACode: String(matchObj.teamACode || "TMA").trim().slice(0, 6) || "TMA",
    teamB,
    teamBCode: String(matchObj.teamBCode || "TMB").trim().slice(0, 6) || "TMB",
    totalOvers: clampInt(matchObj.totalOvers, 200),
    maxOversPerBowler: clampInt(matchObj.maxOversPerBowler, 100),
    tossWinner: String(matchObj.tossWinner || teamA).trim().slice(0, 60) || teamA,
    tossDecision: matchObj.tossDecision === "BOWL" ? "BOWL" : "BAT",
    status: "LIVE",
    currentInnings: 1,
    innings1Score: 0,
    innings1Wickets: 0,
    innings1Balls: 0,
    innings1Team: String(matchObj.innings1Team).slice(0, 60),
    innings2Score: 0,
    innings2Wickets: 0,
    innings2Balls: 0,
    innings2Team: String(matchObj.innings2Team).slice(0, 60),
    target: 0,
    resultText: String(matchObj.resultText || "Match started").slice(0, 200),
    streamUrl: String(matchObj.streamUrl || "").trim().slice(0, 500),
    snapshotJson: String(matchObj.snapshotJson || "{}").slice(0, 349000)
  };
  if (isGuest) {
    const now = Date.now();
    const list = loadGuestMatches();
    list.unshift({ id: matchId, ...clean, createdAtMs: now, updatedAtMs: now });
    saveGuestMatches(list);
    return list;
  }
  await setDoc(doc(db, "users", uid, "matches", matchId), {
    ...clean,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  return null;
}

export async function saveDelivery(db, uid, isGuest, matchId, matchPatch, ballId, ballObj) {
  const safeBall = {
    userId: uid,
    sequence: clampInt(ballObj.sequence, 50000),
    innings: Math.max(1, Math.min(4, clampInt(ballObj.innings, 4))),
    overNumber: clampInt(ballObj.overNumber, 500),
    ballInOver: clampInt(ballObj.ballInOver, 6),
    displayLabel: String(ballObj.displayLabel || "0").slice(0, 16),
    batterName: String(ballObj.batterName || "").slice(0, 80),
    bowlerName: String(ballObj.bowlerName || "").slice(0, 80),
    runsBat: clampInt(ballObj.runsBat, 12),
    extraRuns: clampInt(ballObj.extraRuns, 12),
    extraType: ["NONE", "WIDE", "NO_BALL", "BYE", "LEG_BYE", "PENALTY"].includes(ballObj.extraType) ? ballObj.extraType : "NONE",
    wicket: Boolean(ballObj.wicket),
    wicketType: String(ballObj.wicketType || "").slice(0, 40),
    dismissedBatter: String(ballObj.dismissedBatter || "").slice(0, 80),
    milestoneTag: String(ballObj.milestoneTag || "").slice(0, 60),
    commentary: String(ballObj.commentary || "").slice(0, 500),
    teamScoreAfter: clampInt(ballObj.teamScoreAfter, 5000),
    teamWicketsAfter: clampInt(ballObj.teamWicketsAfter, 10)
  };
  if (isGuest) {
    const matches = loadGuestMatches().map((m) =>
      m.id === matchId ? { ...m, ...matchPatch, updatedAtMs: Date.now() } : m
    );
    saveGuestMatches(matches);
    const map = loadAllGuestBallsMap();
    const list = Array.isArray(map[matchId]) ? map[matchId] : [];
    list.unshift({ id: ballId, ...safeBall, createdAtMs: Date.now() });
    map[matchId] = list;
    saveGuestBallsMap(map);
    return { matches, balls: list };
  }
  const batch = writeBatch(db);
  batch.set(doc(db, "users", uid, "matches", matchId, "balls", ballId), {
    ...safeBall,
    createdAt: serverTimestamp()
  });
  batch.update(doc(db, "users", uid, "matches", matchId), {
    ...matchPatch,
    updatedAt: serverTimestamp()
  });
  await batch.commit();
  return null;
}

export async function undoDelivery(db, uid, isGuest, matchId, restoredPatch, deletedBallId) {
  if (isGuest) {
    const matches = loadGuestMatches().map((m) =>
      m.id === matchId ? { ...m, ...restoredPatch, updatedAtMs: Date.now() } : m
    );
    saveGuestMatches(matches);
    const map = loadAllGuestBallsMap();
    const list = (Array.isArray(map[matchId]) ? map[matchId] : []).filter((b) => b.id !== deletedBallId);
    map[matchId] = list;
    saveGuestBallsMap(map);
    return { matches, balls: list };
  }
  const batch = writeBatch(db);
  if (deletedBallId) batch.delete(doc(db, "users", uid, "matches", matchId, "balls", deletedBallId));
  batch.update(doc(db, "users", uid, "matches", matchId), {
    ...restoredPatch,
    updatedAt: serverTimestamp()
  });
  await batch.commit();
  return null;
}

export async function replaceMatchAndBalls(db, uid, isGuest, matchId, matchPatch, updatedBalls) {
  const safeBalls = (updatedBalls || []).map((b) => ({
    id: String(b.id || `b_${String(b.sequence || 1).padStart(6, "0")}`),
    userId: uid,
    sequence: clampInt(b.sequence, 50000),
    innings: Math.max(1, Math.min(4, clampInt(b.innings || 1, 4))),
    overNumber: clampInt(b.overNumber, 500),
    ballInOver: clampInt(b.ballInOver, 6),
    displayLabel: String(b.displayLabel || "0").slice(0, 16) || "0",
    batterName: String(b.batterName || "").slice(0, 80),
    bowlerName: String(b.bowlerName || "").slice(0, 80),
    runsBat: clampInt(b.runsBat, 12),
    extraRuns: clampInt(b.extraRuns, 12),
    extraType: ["NONE", "WIDE", "NO_BALL", "BYE", "LEG_BYE", "PENALTY"].includes(b.extraType) ? b.extraType : "NONE",
    wicket: Boolean(b.wicket),
    wicketType: String(b.wicketType || "").slice(0, 40),
    dismissedBatter: String(b.dismissedBatter || "").slice(0, 80),
    milestoneTag: String(b.milestoneTag || "").slice(0, 60),
    commentary: String(b.commentary || "").slice(0, 500),
    teamScoreAfter: clampInt(b.teamScoreAfter, 5000),
    teamWicketsAfter: clampInt(b.teamWicketsAfter, 10)
  }));
  if (isGuest) {
    const matches = loadGuestMatches().map((m) =>
      m.id === matchId ? { ...m, ...matchPatch, updatedAtMs: Date.now() } : m
    );
    saveGuestMatches(matches);
    const map = loadAllGuestBallsMap();
    map[matchId] = [...safeBalls]
      .sort((a, b) => b.sequence - a.sequence)
      .map((b) => ({ ...b, createdAtMs: Date.now() }));
    saveGuestBallsMap(map);
    return { matches, balls: map[matchId] };
  }
  const existingSnap = await getDocs(collection(db, "users", uid, "matches", matchId, "balls"));
  const bySeq = new Set(safeBalls.map((b) => b.sequence));
  const toDelete = existingSnap.docs.filter((d) => bySeq.has(Number(d.data().sequence || 0)));
  for (let i = 0; i < toDelete.length; i += 400) {
    const delBatch = writeBatch(db);
    toDelete.slice(i, i + 400).forEach((d) => delBatch.delete(d.ref));
    await delBatch.commit();
  }
  for (let i = 0; i < safeBalls.length; i += 400) {
    const setBatch = writeBatch(db);
    safeBalls.slice(i, i + 400).forEach((b) => {
      const bid = `b_${String(b.sequence).padStart(6, "0")}`;
      setBatch.set(doc(db, "users", uid, "matches", matchId, "balls", bid), {
        ...b,
        createdAt: serverTimestamp()
      });
    });
    await setBatch.commit();
  }
  await updateDoc(doc(db, "users", uid, "matches", matchId), {
    ...matchPatch,
    updatedAt: serverTimestamp()
  });
  return null;
}

export async function exportBackupBundle(db, uid, isGuest, matches, profile) {
  const entries = [];
  const guestBallsMap = isGuest ? loadAllGuestBallsMap() : null;
  for (const m of matches || []) {
    let balls = [];
    if (isGuest) {
      balls = Array.isArray(guestBallsMap?.[m.id]) ? guestBallsMap[m.id] : [];
    } else {
      try {
        const snap = await getDocs(collection(db, "users", uid, "matches", m.id, "balls"));
        balls = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      } catch (_) {
        balls = [];
      }
    }
    balls.sort((a, b) => Number(a.sequence || 0) - Number(b.sequence || 0));
    const { createdAt, updatedAt, ...cleanMatch } = m;
    const cleanBalls = balls.map(({ createdAt: _bc, ...cb }) => cb);
    entries.push({ match: cleanMatch, balls: cleanBalls });
  }
  const cleanProf = profile ? (() => {
    const { createdAt, updatedAt, userId, ...rest } = profile;
    return rest;
  })() : null;
  return {
    version: 1,
    app: "CreaseLive",
    exportedAt: new Date().toISOString(),
    profile: cleanProf,
    matches: entries
  };
}

export async function importBackupBundle(db, uid, isGuest, rawJson) {
  const parsed = JSON.parse(String(rawJson || "{}"));
  if (!parsed || !Array.isArray(parsed.matches) || (parsed.app && String(parsed.app).toLowerCase() !== "creaselive")) {
    throw new Error("Not a valid CreaseLive backup file.");
  }
  const entries = parsed.matches;
  let importedCount = 0;

  if (isGuest) {
    const curMatches = loadGuestMatches();
    const curBalls = loadAllGuestBallsMap();
    const byId = new Map(curMatches.map((m) => [m.id, m]));
    for (let i = 0; i < entries.length; i++) {
      const entry = entries[i];
      const mo = entry?.match || entry;
      if (!mo || typeof mo !== "object") continue;
      const decoded = decodeSnapshot(mo.snapshotJson);
      if (!decoded) continue;
      const safeId = String(mo.id || `bk_${Date.now()}_${i}`).replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 64) || `bk_${i}`;
      byId.set(safeId, {
        ...mo,
        id: safeId,
        userId: uid,
        snapshotJson: encodeSnapshot(decoded),
        updatedAtMs: Date.now()
      });
      if (Array.isArray(entry.balls)) {
        curBalls[safeId] = entry.balls
          .map((b, idx) => ({
            ...b,
            id: String(b.id || `b_${String(b.sequence || idx + 1).padStart(6, "0")}`),
            userId: uid,
            createdAtMs: Date.now()
          }))
          .sort((a, b) => Number(b.sequence || 0) - Number(a.sequence || 0));
      }
      importedCount += 1;
    }
    const mergedMatches = [...byId.values()].sort((a, b) => (b.updatedAtMs || 0) - (a.updatedAtMs || 0));
    saveGuestMatches(mergedMatches);
    saveGuestBallsMap(curBalls);
    if (parsed.profile && typeof parsed.profile === "object") {
      saveGuestProfile(sanitizeProfilePayload(uid, parsed.profile));
    }
    return { importedCount, matches: mergedMatches };
  }

  for (let i = 0; i < entries.length; i++) {
    const entry = entries[i];
    const mo = entry?.match || entry;
    if (!mo || typeof mo !== "object") continue;
    const matchId = String(mo.id || `bk_${Date.now()}_${i}`).replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 64);
    if (!matchId) continue;
    const mRef = doc(db, "users", uid, "matches", matchId);
    const existing = await getDoc(mRef);
    if (existing.exists()) continue;
    const decoded = decodeSnapshot(mo.snapshotJson);
    if (!decoded) continue;
    const wasCompleted = mo.status === "COMPLETED";
    const safeTeamA = String(mo.teamA || "Team A").trim().slice(0, 60) || "Team A";
    const safeTeamB = String(mo.teamB || "Team B").trim().slice(0, 60) || "Team B";
    await setDoc(mRef, {
      userId: uid,
      title: String(mo.title || `${safeTeamA} vs ${safeTeamB}`).trim().slice(0, 120) || "Match",
      format: ["T20I", "ODI", "TEST", "CUSTOM"].includes(mo.format) ? mo.format : "T20I",
      venue: String(mo.venue || "Cricket Ground").trim().slice(0, 120) || "Cricket Ground",
      teamA: safeTeamA,
      teamACode: String(mo.teamACode || "TMA").trim().slice(0, 6) || "TMA",
      teamB: safeTeamB,
      teamBCode: String(mo.teamBCode || "TMB").trim().slice(0, 6) || "TMB",
      totalOvers: clampInt(mo.totalOvers, 200),
      maxOversPerBowler: clampInt(mo.maxOversPerBowler, 100),
      tossWinner: String(mo.tossWinner || safeTeamA).trim().slice(0, 60) || safeTeamA,
      tossDecision: mo.tossDecision === "BOWL" ? "BOWL" : "BAT",
      status: wasCompleted ? "INNINGS_BREAK" : (mo.status === "INNINGS_BREAK" ? "INNINGS_BREAK" : "LIVE"),
      currentInnings: Math.max(1, Math.min(4, clampInt(mo.currentInnings || 1, 4))),
      innings1Score: clampInt(mo.innings1Score, 5000),
      innings1Wickets: clampInt(mo.innings1Wickets, 10),
      innings1Balls: clampInt(mo.innings1Balls, 6000),
      innings1Team: String(mo.innings1Team || "").slice(0, 60),
      innings2Score: clampInt(mo.innings2Score, 5000),
      innings2Wickets: clampInt(mo.innings2Wickets, 10),
      innings2Balls: clampInt(mo.innings2Balls, 6000),
      innings2Team: String(mo.innings2Team || "").slice(0, 60),
      target: clampInt(mo.target, 5000),
      resultText: String(mo.resultText || "").slice(0, 200),
      streamUrl: String(mo.streamUrl || "").slice(0, 500),
      snapshotJson: encodeSnapshot(decoded),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
    const bList = Array.isArray(entry.balls) ? entry.balls : [];
    for (let j = 0; j < bList.length; j += 400) {
      const batch = writeBatch(db);
      bList.slice(j, j + 400).forEach((b) => {
        const bid = `b_${String(clampInt(b.sequence || 1, 50000)).padStart(6, "0")}`;
        batch.set(doc(db, "users", uid, "matches", matchId, "balls", bid), {
          userId: uid,
          sequence: clampInt(b.sequence, 50000),
          innings: Math.max(1, Math.min(4, clampInt(b.innings || 1, 4))),
          overNumber: clampInt(b.overNumber, 500),
          ballInOver: clampInt(b.ballInOver, 6),
          displayLabel: String(b.displayLabel || "0").slice(0, 16) || "0",
          batterName: String(b.batterName || "").slice(0, 80),
          bowlerName: String(b.bowlerName || "").slice(0, 80),
          runsBat: clampInt(b.runsBat, 12),
          extraRuns: clampInt(b.extraRuns, 12),
          extraType: ["NONE", "WIDE", "NO_BALL", "BYE", "LEG_BYE", "PENALTY"].includes(b.extraType) ? b.extraType : "NONE",
          wicket: Boolean(b.wicket),
          wicketType: String(b.wicketType || "").slice(0, 40),
          dismissedBatter: String(b.dismissedBatter || "").slice(0, 80),
          milestoneTag: String(b.milestoneTag || "").slice(0, 60),
          commentary: String(b.commentary || "").slice(0, 500),
          teamScoreAfter: clampInt(b.teamScoreAfter, 5000),
          teamWicketsAfter: clampInt(b.teamWicketsAfter, 10),
          createdAt: serverTimestamp()
        });
      });
      await batch.commit();
    }
    if (wasCompleted) {
      await updateDoc(mRef, { status: "COMPLETED", updatedAt: serverTimestamp() });
    }
    importedCount += 1;
  }
  return { importedCount, matches: null };
}

export async function updateMatchFields(db, uid, isGuest, matchId, fields) {
  if (isGuest) {
    const matches = loadGuestMatches().map((m) =>
      m.id === matchId ? { ...m, ...fields, updatedAtMs: Date.now() } : m
    );
    saveGuestMatches(matches);
    return matches;
  }
  await updateDoc(doc(db, "users", uid, "matches", matchId), {
    ...fields,
    updatedAt: serverTimestamp()
  });
  return null;
}

export async function deleteMatch(db, uid, isGuest, matchId, matchStatus = "LIVE") {
  if (isGuest) {
    const matches = loadGuestMatches().filter((m) => m.id !== matchId);
    saveGuestMatches(matches);
    const map = loadAllGuestBallsMap();
    delete map[matchId];
    saveGuestBallsMap(map);
    return matches;
  }
  if (matchStatus !== "COMPLETED") {
    try {
      const snap = await getDocs(collection(db, "users", uid, "matches", matchId, "balls"));
      if (!snap.empty) {
        const docs = snap.docs;
        for (let i = 0; i < docs.length; i += 400) {
          const b = writeBatch(db);
          docs.slice(i, i + 400).forEach((d) => b.delete(d.ref));
          await b.commit();
        }
      }
    } catch (_) {
      // ignore if already empty
    }
  }
  await deleteDoc(doc(db, "users", uid, "matches", matchId));
  return null;
}

export async function updateProfileFields(db, uid, isGuest, nextProfile) {
  const clean = sanitizeProfilePayload(uid, nextProfile);
  if (isGuest) {
    saveGuestProfile(clean);
    return clean;
  }
  const ref = doc(db, "users", uid);
  const snap = await getDoc(ref);
  if (!snap.exists()) {
    await setDoc(ref, { ...clean, createdAt: serverTimestamp(), updatedAt: serverTimestamp() });
  } else {
    const { userId, ...updatable } = clean;
    await updateDoc(ref, { ...updatable, updatedAt: serverTimestamp() });
  }
  return clean;
}

export async function logPersonalStat(db, uid, isGuest, curProfile, entry) {
  const runs = clampInt(entry.runs, 1000);
  const balls = clampInt(entry.balls, 2000);
  const fours = clampInt(entry.fours, 300);
  const sixes = clampInt(entry.sixes, 200);
  const gotOut = Boolean(entry.gotOut);
  const wkts = clampInt(entry.wickets, 10);
  const oversRaw = Math.max(0, Number(entry.overs || 0));
  const whole = Math.floor(oversRaw);
  const decBalls = Math.round((oversRaw - whole) * 10);
  const bowledBalls = whole * 6 + Math.min(5, Math.max(0, decBalls));
  const conceded = clampInt(entry.runsConceded, 1000);

  const next = {
    ...curProfile,
    matchesPlayed: (curProfile.matchesPlayed || 0) + 1,
    careerRuns: (curProfile.careerRuns || 0) + runs,
    careerBallsFaced: (curProfile.careerBallsFaced || 0) + balls,
    highestScore: Math.max(curProfile.highestScore || 0, runs),
    careerOuts: (curProfile.careerOuts || 0) + (gotOut ? 1 : 0),
    careerFours: (curProfile.careerFours || 0) + fours,
    careerSixes: (curProfile.careerSixes || 0) + sixes,
    fifties: (curProfile.fifties || 0) + (runs >= 50 && runs < 100 ? 1 : 0),
    hundreds: (curProfile.hundreds || 0) + (runs >= 100 ? 1 : 0),
    careerWickets: (curProfile.careerWickets || 0) + wkts,
    careerBallsBowled: (curProfile.careerBallsBowled || 0) + bowledBalls,
    careerRunsConceded: (curProfile.careerRunsConceded || 0) + conceded,
    fiveWicketHauls: (curProfile.fiveWicketHauls || 0) + (wkts >= 5 ? 1 : 0)
  };
  return updateProfileFields(db, uid, isGuest, next);
}

export async function importGuestDataToCloud(db, user) {
  const guestMatches = loadGuestMatches();
  const ballsMap = loadAllGuestBallsMap();
  const guestProf = loadGuestProfile();

  let imported = 0;
  for (const gm of guestMatches) {
    const matchId = String(gm.id || `m_${Date.now()}`).replace(/[^a-zA-Z0-9_-]/g, "").slice(0, 100);
    if (!matchId) continue;
    const mRef = doc(db, "users", user.uid, "matches", matchId);
    const existing = await getDoc(mRef);
    if (existing.exists()) continue;

    // Create as non-COMPLETED first so firestore.rules allows ball subcollection inserts
    const wasCompleted = gm.status === "COMPLETED";
    const decoded = decodeSnapshot(gm.snapshotJson);
    const safeSnap = decoded ? encodeSnapshot(decoded) : String(gm.snapshotJson || "{}").slice(0, 349000);
    const safeTeamA = String(gm.teamA || "Team A").trim().slice(0, 60) || "Team A";
    const safeTeamB = String(gm.teamB || "Team B").trim().slice(0, 60) || "Team B";

    await setDoc(mRef, {
      userId: user.uid,
      title: String(gm.title || `${safeTeamA} vs ${safeTeamB}`).trim().slice(0, 120) || "Match",
      format: ["T20I", "ODI", "TEST", "CUSTOM"].includes(gm.format) ? gm.format : "T20I",
      venue: String(gm.venue || "Cricket Ground").trim().slice(0, 120) || "Cricket Ground",
      teamA: safeTeamA,
      teamACode: String(gm.teamACode || "TMA").trim().slice(0, 6) || "TMA",
      teamB: safeTeamB,
      teamBCode: String(gm.teamBCode || "TMB").trim().slice(0, 6) || "TMB",
      totalOvers: clampInt(gm.totalOvers, 200),
      maxOversPerBowler: clampInt(gm.maxOversPerBowler, 100),
      tossWinner: String(gm.tossWinner || safeTeamA).trim().slice(0, 60) || safeTeamA,
      tossDecision: gm.tossDecision === "BOWL" ? "BOWL" : "BAT",
      status: wasCompleted ? "INNINGS_BREAK" : (gm.status === "INNINGS_BREAK" ? "INNINGS_BREAK" : "LIVE"),
      currentInnings: Math.max(1, Math.min(4, clampInt(gm.currentInnings || 1, 4))),
      innings1Score: clampInt(gm.innings1Score, 5000),
      innings1Wickets: clampInt(gm.innings1Wickets, 10),
      innings1Balls: clampInt(gm.innings1Balls, 6000),
      innings1Team: String(gm.innings1Team || "").slice(0, 60),
      innings2Score: clampInt(gm.innings2Score, 5000),
      innings2Wickets: clampInt(gm.innings2Wickets, 10),
      innings2Balls: clampInt(gm.innings2Balls, 6000),
      innings2Team: String(gm.innings2Team || "").slice(0, 60),
      target: clampInt(gm.target, 5000),
      resultText: String(gm.resultText || "").slice(0, 200),
      streamUrl: String(gm.streamUrl || "").slice(0, 500),
      snapshotJson: safeSnap,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });

    const gBalls = Array.isArray(ballsMap[gm.id]) ? ballsMap[gm.id] : [];
    for (let i = 0; i < gBalls.length; i += 400) {
      const batch = writeBatch(db);
      gBalls.slice(i, i + 400).forEach((b) => {
        const bid = String(b.id || `b_${String(b.sequence || 1).padStart(6, "0")}`).replace(/[^a-zA-Z0-9_-]/g, "").slice(0, 64);
        if (!bid) return;
        batch.set(doc(db, "users", user.uid, "matches", matchId, "balls", bid), {
          userId: user.uid,
          sequence: clampInt(b.sequence, 50000),
          innings: Math.max(1, Math.min(4, clampInt(b.innings || 1, 4))),
          overNumber: clampInt(b.overNumber, 500),
          ballInOver: clampInt(b.ballInOver, 6),
          displayLabel: String(b.displayLabel || "0").slice(0, 16) || "0",
          batterName: String(b.batterName || "").slice(0, 80),
          bowlerName: String(b.bowlerName || "").slice(0, 80),
          runsBat: clampInt(b.runsBat, 12),
          extraRuns: clampInt(b.extraRuns, 12),
          extraType: ["NONE", "WIDE", "NO_BALL", "BYE", "LEG_BYE", "PENALTY"].includes(b.extraType) ? b.extraType : "NONE",
          wicket: Boolean(b.wicket),
          wicketType: String(b.wicketType || "").slice(0, 40),
          dismissedBatter: String(b.dismissedBatter || "").slice(0, 80),
          milestoneTag: String(b.milestoneTag || "").slice(0, 60),
          commentary: String(b.commentary || "").slice(0, 500),
          teamScoreAfter: clampInt(b.teamScoreAfter, 5000),
          teamWicketsAfter: clampInt(b.teamWicketsAfter, 10),
          createdAt: serverTimestamp()
        });
      });
      await batch.commit();
    }

    if (wasCompleted) {
      await updateDoc(mRef, { status: "COMPLETED", updatedAt: serverTimestamp() });
    }
    imported++;
  }

  // Merge guest profile stats ONLY after all matches imported successfully to avoid double-counting on retry
  const hasStats = (guestProf.matchesPlayed || 0) > 0 || (guestProf.careerRuns || 0) > 0 || (guestProf.careerWickets || 0) > 0;
  if (hasStats) {
    const ref = doc(db, "users", user.uid);
    const snap = await getDoc(ref);
    const base = snap.exists() ? snap.data() : defaultProfile(user.uid, user.displayName || guestProf.displayName);
    const merged = {
      ...base,
      displayName: base.displayName || guestProf.displayName || user.displayName || "Cricket Player",
      matchesPlayed: (base.matchesPlayed || 0) + (guestProf.matchesPlayed || 0),
      careerRuns: (base.careerRuns || 0) + (guestProf.careerRuns || 0),
      careerBallsFaced: (base.careerBallsFaced || 0) + (guestProf.careerBallsFaced || 0),
      highestScore: Math.max(base.highestScore || 0, guestProf.highestScore || 0),
      careerOuts: (base.careerOuts || 0) + (guestProf.careerOuts || 0),
      careerFours: (base.careerFours || 0) + (guestProf.careerFours || 0),
      careerSixes: (base.careerSixes || 0) + (guestProf.careerSixes || 0),
      fifties: (base.fifties || 0) + (guestProf.fifties || 0),
      hundreds: (base.hundreds || 0) + (guestProf.hundreds || 0),
      careerWickets: (base.careerWickets || 0) + (guestProf.careerWickets || 0),
      careerBallsBowled: (base.careerBallsBowled || 0) + (guestProf.careerBallsBowled || 0),
      careerRunsConceded: (base.careerRunsConceded || 0) + (guestProf.careerRunsConceded || 0),
      fiveWicketHauls: (base.fiveWicketHauls || 0) + (guestProf.fiveWicketHauls || 0)
    };
    await updateProfileFields(db, user.uid, false, merged);
  }

  clearGuestData();
  return imported;
}
