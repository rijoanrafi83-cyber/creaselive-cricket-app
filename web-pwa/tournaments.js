// Standalone Tournament storage & pure helpers (1:1 parity with Android TournamentModels.kt)
import {
  collection, doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc, onSnapshot, query, orderBy, serverTimestamp
} from "https://www.gstatic.com/firebasejs/11.4.0/firebase-firestore.js";
import { decodeSnapshot, effectiveTotalOvers, maxWicketsFor, makeCode } from "./engine.js";

const GUEST_TOURNAMENTS_KEY = "cl_guest_tournaments_v1";

export function loadGuestTournaments() {
  try {
    const raw = localStorage.getItem(GUEST_TOURNAMENTS_KEY);
    const arr = raw ? JSON.parse(raw) : [];
    return Array.isArray(arr) ? arr : [];
  } catch (_) {
    return [];
  }
}

export function saveGuestTournaments(list) {
  try {
    localStorage.setItem(GUEST_TOURNAMENTS_KEY, JSON.stringify(list || []));
  } catch (_) {}
}

export function encodeTournamentPayload(t) {
  return JSON.stringify({
    drsPerTeam: Math.max(0, Math.min(10, Number(t.drsPerTeam ?? 2))),
    doubleRoundRobin: Boolean(t.doubleRoundRobin),
    teams: (t.teams || []).map((tm) => ({
      id: String(tm.id || "").slice(0, 32),
      name: String(tm.name || "").trim().slice(0, 60),
      code: String(tm.code || makeCode(tm.name, "TM")).trim().toUpperCase().slice(0, 6),
      colorHex: String(tm.colorHex || "").trim().slice(0, 10),
      players: [...new Set((tm.players || []).map((p) => String(p).trim().slice(0, 60)).filter(Boolean))]
    })),
    fixtures: (t.fixtures || []).map((f, idx) => ({
      id: String(f.id || `fx_${idx + 1}`).slice(0, 32),
      roundLabel: String(f.roundLabel || "League").trim().slice(0, 32),
      matchNumber: Number(f.matchNumber || idx + 1),
      teamAId: String(f.teamAId || "").slice(0, 32),
      teamBId: String(f.teamBId || "").slice(0, 32),
      matchId: String(f.matchId || "").trim().slice(0, 100)
    }))
  });
}

export function decodeTournamentDoc(id, data) {
  let payload = {};
  try {
    payload = typeof data.tournamentJson === "string" ? JSON.parse(data.tournamentJson || "{}") : (data.payload || data || {});
  } catch (_) {
    payload = {};
  }
  const teams = Array.isArray(payload.teams) ? payload.teams : (Array.isArray(data.teams) ? data.teams : []);
  const fixtures = Array.isArray(payload.fixtures) ? payload.fixtures : (Array.isArray(data.fixtures) ? data.fixtures : []);
  return {
    id,
    userId: data.userId || "",
    name: data.name || "Tournament",
    format: data.format || "T20I",
    totalOvers: Number(data.totalOvers ?? 20),
    maxOversPerBowler: Number(data.maxOversPerBowler ?? 4),
    venue: data.venue || "Stadium",
    drsPerTeam: Number(payload.drsPerTeam ?? data.drsPerTeam ?? 2),
    doubleRoundRobin: Boolean(payload.doubleRoundRobin ?? data.doubleRoundRobin),
    teams: teams.map((tm, i) => ({
      id: tm.id || `t_${i + 1}`,
      name: String(tm.name || `Team ${i + 1}`).trim(),
      code: String(tm.code || makeCode(tm.name || `T${i + 1}`, "TM")).toUpperCase().slice(0, 6),
      colorHex: String(tm.colorHex || ""),
      players: Array.isArray(tm.players) ? tm.players.filter(Boolean) : []
    })),
    fixtures: fixtures.map((f, i) => ({
      id: f.id || `fx_${i + 1}`,
      roundLabel: f.roundLabel || "League",
      matchNumber: Number(f.matchNumber || i + 1),
      teamAId: String(f.teamAId || ""),
      teamBId: String(f.teamBId || ""),
      matchId: String(f.matchId || "")
    })),
    updatedAtMillis: data.updatedAt?.toMillis?.() || Number(data.updatedAtMillis || Date.now())
  };
}

export function generateRoundRobinFixtures(teams, doubleRoundRobin = false) {
  if (!Array.isArray(teams) || teams.length < 2) return [];
  const out = [];
  let num = 1;
  const legs = doubleRoundRobin ? 2 : 1;
  for (let leg = 0; leg < legs; leg++) {
    for (let i = 0; i < teams.length; i++) {
      for (let j = i + 1; j < teams.length; j++) {
        const a = leg === 0 ? teams[i] : teams[j];
        const b = leg === 0 ? teams[j] : teams[i];
        out.push({
          id: `fx_${num}_${String(a.id).slice(0, 4)}_${String(b.id).slice(0, 4)}`,
          roundLabel: doubleRoundRobin ? `Leg ${leg + 1}` : "League",
          matchNumber: num,
          teamAId: a.id,
          teamBId: b.id,
          matchId: ""
        });
        num++;
      }
    }
  }
  return out;
}

export function mergeRoundRobinFixtures(existingFixtures, teams, doubleRoundRobin = false) {
  if (!Array.isArray(teams) || teams.length < 2) return existingFixtures || [];
  const merged = [...(existingFixtures || [])];
  const existingKeys = new Set();
  for (const fx of merged) {
    existingKeys.add(`${fx.teamAId}|${fx.teamBId}`);
  }
  const generated = generateRoundRobinFixtures(teams, doubleRoundRobin);
  let nextNum = merged.reduce((max, f) => Math.max(max, Number(f.matchNumber || 0)), 0) + 1;
  for (const g of generated) {
    const key = `${g.teamAId}|${g.teamBId}`;
    const rev = `${g.teamBId}|${g.teamAId}`;
    const exists = doubleRoundRobin
      ? existingKeys.has(key)
      : (existingKeys.has(key) || existingKeys.has(rev));
    if (!exists) {
      merged.push({
        ...g,
        id: `fx_${nextNum}_${String(g.teamAId).slice(0, 4)}_${String(g.teamBId).slice(0, 4)}`,
        matchNumber: nextNum
      });
      existingKeys.add(key);
      nextNum++;
    }
  }
  return merged;
}

export function computeTournamentStandings(tournament, allMatches) {
  const linkedIds = new Set((tournament.fixtures || []).map((f) => f.matchId).filter(Boolean));
  const key = String(tournament.name || "").trim().toLowerCase();
  const seenMatchIds = new Set();

  const map = new Map();
  for (const tm of tournament.teams || []) {
    map.set(tm.name.trim().toLowerCase(), {
      teamName: tm.name.trim(),
      teamCode: tm.code || makeCode(tm.name, "TM"),
      colorHex: tm.colorHex || "",
      played: 0, won: 0, lost: 0, tied: 0, noResult: 0, points: 0,
      runsScored: 0, oversFaced: 0, runsConceded: 0, oversBowled: 0
    });
  }
  const getAcc = (name, code) => {
    const k = String(name || "").trim().toLowerCase();
    if (!map.has(k)) {
      map.set(k, {
        teamName: String(name || "").trim(),
        teamCode: String(code || makeCode(name, "TM")).toUpperCase().slice(0, 6),
        colorHex: "",
        played: 0, won: 0, lost: 0, tied: 0, noResult: 0, points: 0,
        runsScored: 0, oversFaced: 0, runsConceded: 0, oversBowled: 0
      });
    }
    return map.get(k);
  };

  let completedMatches = 0;
  for (const m of allMatches || []) {
    const snap = decodeSnapshot(m.snapshotJson);
    const inSeries = key && String(snap?.series || "").trim().toLowerCase() === key;
    if (!linkedIds.has(m.id) && !inSeries) continue;
    if (seenMatchIds.has(m.id)) continue;
    seenMatchIds.add(m.id);

    if (m.status !== "COMPLETED" || !snap?.innings1 || !snap?.innings2) continue;
    completedMatches++;
    const i1 = snap.innings1;
    const i2 = snap.innings2;
    const acc1 = getAcc(i1.bt, i1.bc);
    const acc2 = getAcc(i1.blt, i1.blc);
    const resLower = String(m.resultText || "").toLowerCase();
    const isNoResult = resLower.includes("no result") || resLower.includes("abandoned");
    const isTie = resLower.includes("tied");
    const maxW = maxWicketsFor(snap);
    const allocatedOvers = Math.max(0, effectiveTotalOvers(m, snap));
    const i1Overs = allocatedOvers > 0 && i1.w >= maxW ? allocatedOvers : (i1.lb || 0) / 6;
    const i2Overs = allocatedOvers > 0 && i2.w >= maxW ? allocatedOvers : (i2.lb || 0) / 6;

    acc1.played++; acc2.played++;
    if (isNoResult) {
      acc1.noResult++; acc2.noResult++;
      acc1.points += 1; acc2.points += 1;
      continue;
    }
    acc1.runsScored += i1.r || 0;
    acc1.oversFaced += i1Overs;
    acc1.runsConceded += i2.r || 0;
    acc1.oversBowled += i2Overs;

    acc2.runsScored += i2.r || 0;
    acc2.oversFaced += i2Overs;
    acc2.runsConceded += i1.r || 0;
    acc2.oversBowled += i1Overs;

    const target = Number(m.target || 0) > 0 ? Number(m.target) : (i1.r || 0) + 1;
    if (isTie) {
      acc1.tied++; acc2.tied++;
      acc1.points += 1; acc2.points += 1;
    } else if ((i2.r || 0) >= target) {
      acc2.won++; acc1.lost++;
      acc2.points += 2;
    } else {
      acc1.won++; acc2.lost++;
      acc1.points += 2;
    }
  }

  const rows = [...map.values()].map((a) => ({
    ...a,
    netRunRate: (a.oversFaced > 0 ? a.runsScored / a.oversFaced : 0) - (a.oversBowled > 0 ? a.runsConceded / a.oversBowled : 0)
  })).sort((a, b) =>
    (b.points - a.points) || (b.won - a.won) || (b.netRunRate - a.netRunRate) || a.teamName.localeCompare(b.teamName)
  );

  return {
    seriesName: tournament.name,
    totalMatches: Math.max((tournament.fixtures || []).length, seenMatchIds.size),
    completedMatches,
    rows
  };
}

export function subscribeTournaments(db, uid, isGuest, onData, onError) {
  if (isGuest) {
    onData(loadGuestTournaments());
    return () => {};
  }
  const q = query(collection(db, "users", uid, "tournaments"), orderBy("updatedAt", "desc"));
  return onSnapshot(
    q,
    (snap) => {
      const list = snap.docs.map((d) => decodeTournamentDoc(d.id, d.data()));
      onData(list);
    },
    (err) => {
      onError?.(err);
      // Graceful fallback to local storage if rules not yet deployed
      onData(loadGuestTournaments());
    }
  );
}

export async function saveTournamentRecord(db, uid, isGuest, tournament) {
  const safeId = String(tournament.id || `tn_${Date.now().toString(36)}`).replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 100);
  const clean = {
    ...tournament,
    id: safeId,
    userId: uid,
    name: String(tournament.name || "Tournament").trim().slice(0, 80) || "Tournament",
    format: ["T20I", "ODI", "TEST", "CUSTOM"].includes(tournament.format) ? tournament.format : "T20I",
    totalOvers: Math.max(0, Math.min(200, Math.floor(Number(tournament.totalOvers ?? 20)))),
    maxOversPerBowler: Math.max(0, Math.min(100, Math.floor(Number(tournament.maxOversPerBowler ?? 4)))),
    venue: String(tournament.venue || "Stadium").trim().slice(0, 120) || "Stadium",
    updatedAtMillis: Date.now()
  };

  if (isGuest) {
    const existing = loadGuestTournaments().filter((x) => x.id !== safeId);
    const next = [clean, ...existing];
    saveGuestTournaments(next);
    return next;
  }

  const ref = doc(db, "users", uid, "tournaments", safeId);
  const existing = await getDoc(ref);
  if (existing.exists()) {
    await updateDoc(ref, {
      name: clean.name,
      format: clean.format,
      totalOvers: clean.totalOvers,
      maxOversPerBowler: clean.maxOversPerBowler,
      venue: clean.venue,
      tournamentJson: encodeTournamentPayload(clean),
      updatedAt: serverTimestamp()
    });
  } else {
    await setDoc(ref, {
      userId: uid,
      name: clean.name,
      format: clean.format,
      totalOvers: clean.totalOvers,
      maxOversPerBowler: clean.maxOversPerBowler,
      venue: clean.venue,
      tournamentJson: encodeTournamentPayload(clean),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    });
  }
  return null;
}

export async function deleteTournamentRecord(db, uid, isGuest, tournamentId) {
  if (isGuest) {
    const next = loadGuestTournaments().filter((x) => x.id !== tournamentId);
    saveGuestTournaments(next);
    return next;
  }
  await deleteDoc(doc(db, "users", uid, "tournaments", tournamentId));
  return null;
}
