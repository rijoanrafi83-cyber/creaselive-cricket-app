// Standalone Tournament storage & pure helpers (1:1 parity with Android TournamentModels.kt)
import {
  collection, doc, getDoc, setDoc, updateDoc, deleteDoc, onSnapshot, query, orderBy, serverTimestamp
} from "https://www.gstatic.com/firebasejs/11.4.0/firebase-firestore.js";
import { decodeSnapshot, effectiveTotalOvers, maxWicketsFor, makeCode } from "./engine.js";

const GUEST_TOURNAMENTS_KEY = "cl_guest_tournaments_v1";

export const TOURNAMENT_TYPES = [
  { id: "LEAGUE", label: "Points Table", subtitle: "Round-robin league with NRR" },
  { id: "KNOCKOUT", label: "Knockout", subtitle: "Elimination bracket to Final" }
];

export function normalizeTournamentType(raw) {
  return String(raw || "").toUpperCase() === "KNOCKOUT" ? "KNOCKOUT" : "LEAGUE";
}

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
    tournamentType: normalizeTournamentType(t.tournamentType),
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
      matchId: String(f.matchId || "").trim().slice(0, 100),
      round: Math.max(1, Number(f.round || 1)),
      nextFixtureId: String(f.nextFixtureId || "").slice(0, 32),
      nextSlot: String(f.nextSlot || "").trim().toUpperCase().slice(0, 1)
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
  const tournamentType = normalizeTournamentType(payload.tournamentType ?? data.tournamentType);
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
    tournamentType,
    teams: teams.map((tm, i) => ({
      id: tm.id || `t_${i + 1}`,
      name: String(tm.name || `Team ${i + 1}`).trim(),
      code: String(tm.code || makeCode(tm.name || `T${i + 1}`, "TM")).toUpperCase().slice(0, 6),
      colorHex: String(tm.colorHex || ""),
      players: Array.isArray(tm.players) ? tm.players.filter(Boolean) : []
    })),
    fixtures: fixtures.map((f, i) => ({
      id: f.id || `fx_${i + 1}`,
      roundLabel: f.roundLabel || (tournamentType === "KNOCKOUT" ? "Knockout" : "League"),
      matchNumber: Number(f.matchNumber || i + 1),
      teamAId: String(f.teamAId || ""),
      teamBId: String(f.teamBId || ""),
      matchId: String(f.matchId || ""),
      round: Math.max(1, Number(f.round || 1)),
      nextFixtureId: String(f.nextFixtureId || ""),
      nextSlot: String(f.nextSlot || "").trim().toUpperCase().slice(0, 1)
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
          matchId: "",
          round: leg + 1,
          nextFixtureId: "",
          nextSlot: ""
        });
        num++;
      }
    }
  }
  return out;
}

export function generateKnockoutBracketFixtures(teams, shuffle = false) {
  if (!Array.isArray(teams) || teams.length < 2) return [];
  const list = [...teams];
  if (shuffle) {
    for (let i = list.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [list[i], list[j]] = [list[j], list[i]];
    }
  }
  const n = Math.min(16, list.length);
  const seeded = list.slice(0, n);

  let bracketSize = 2;
  while (bracketSize < n) bracketSize *= 2;
  const totalRounds = Math.round(Math.log2(bracketSize));

  const seedOrder = (size) => {
    let cur = [1, 2];
    while (cur.length < size) {
      const sum = cur.length * 2 + 1;
      const next = [];
      for (const s of cur) {
        next.push(s, sum - s);
      }
      cur = next;
    }
    return cur;
  };

  const slots = seedOrder(bracketSize).map((s) => (s <= n ? seeded[s - 1].id : ""));
  const nodesByRound = Array.from({ length: totalRounds + 1 }, () => []);

  const roundBase = (roundIdx) => {
    const remaining = bracketSize / (1 << (roundIdx - 1));
    if (remaining === 2) return "Final";
    if (remaining === 4) return "Semi-Final";
    if (remaining === 8) return "Quarter-Final";
    if (remaining === 16) return "Round of 16";
    return `Round ${roundIdx}`;
  };

  for (let r = totalRounds; r >= 1; r--) {
    const count = bracketSize / (1 << r);
    for (let i = 0; i < count; i++) {
      const nextNode = r < totalRounds ? nodesByRound[r + 1][Math.floor(i / 2)] : null;
      nodesByRound[r].push({
        id: `ko_r${r}_${i + 1}`,
        round: r,
        teamAId: "",
        teamBId: "",
        matchId: "",
        nextFixtureId: nextNode ? nextNode.id : "",
        nextSlot: nextNode ? (i % 2 === 0 ? "A" : "B") : ""
      });
    }
  }

  const round1 = nodesByRound[1];
  for (let i = 0; i < round1.length; i++) {
    const a = slots[i * 2];
    const b = slots[i * 2 + 1];
    const node = round1[i];
    if (a && b) {
      node.teamAId = a;
      node.teamBId = b;
    } else {
      const byeTeam = a || b;
      if (byeTeam && node.nextFixtureId) {
        const parent = nodesByRound[2][Math.floor(i / 2)];
        if (node.nextSlot === "A") parent.teamAId = byeTeam;
        else parent.teamBId = byeTeam;
      }
    }
  }

  const kept = [];
  for (let r = 1; r <= totalRounds; r++) {
    for (const node of nodesByRound[r]) {
      const isRound1Bye = r === 1 && (!node.teamAId || !node.teamBId);
      if (!isRound1Bye) kept.push(node);
    }
  }

  const groupedCounts = new Map();
  for (const node of kept) {
    groupedCounts.set(node.round, (groupedCounts.get(node.round) || 0) + 1);
  }
  const seenPerRound = new Map();
  return kept.map((node, idx) => {
    const totalInRound = groupedCounts.get(node.round) || 1;
    const pos = (seenPerRound.get(node.round) || 0) + 1;
    seenPerRound.set(node.round, pos);
    const base = roundBase(node.round);
    return {
      ...node,
      roundLabel: totalInRound === 1 ? base : `${base} ${pos}`,
      matchNumber: idx + 1
    };
  });
}

export function determineMatchWinner(match, teamA, teamB) {
  if (!match || match.status !== "COMPLETED") return null;
  const snap = decodeSnapshot(match.snapshotJson);
  const i1 = snap?.innings1;
  const i2 = snap?.innings2;
  if (!i1 || !i2) return null;
  const resLower = String(match.resultText || "").toLowerCase();
  if (resLower.includes("no result") || resLower.includes("abandoned")) return null;

  const target = Number(match.target || 0) > 0 ? Number(match.target) : (i1.r || 0) + 1;
  let winnerName = "";
  if (resLower.includes("tied")) {
    const cand = [teamA, teamB].filter(Boolean).find((tm) =>
      resLower.includes(`${tm.name.toLowerCase()} won`) || resLower.includes(`${tm.code.toLowerCase()} won`)
    );
    winnerName = cand?.name || "";
  } else if ((i2.r || 0) >= target) {
    winnerName = i2.bt || "";
  } else {
    winnerName = i1.bt || "";
  }
  if (!winnerName) return null;
  const wLow = winnerName.trim().toLowerCase();
  return [teamA, teamB].filter(Boolean).find((tm) =>
    tm.name.trim().toLowerCase() === wLow || tm.code.trim().toLowerCase() === wLow
  ) || null;
}

export function resolveKnockoutBracket(tournament, allMatches) {
  const byMatchId = new Map((allMatches || []).map((m) => [m.id, m]));
  const teamsById = new Map((tournament.teams || []).map((tm) => [tm.id, tm]));
  const sorted = [...(tournament.fixtures || [])].sort((a, b) => (a.round - b.round) || (a.matchNumber - b.matchNumber));

  const effA = new Map(sorted.map((f) => [f.id, f.teamAId || ""]));
  const effB = new Map(sorted.map((f) => [f.id, f.teamBId || ""]));
  const map = new Map();
  let completedMatches = 0;

  for (const fx of sorted) {
    const aId = effA.get(fx.id) || "";
    const bId = effB.get(fx.id) || "";
    const teamA = teamsById.get(aId) || null;
    const teamB = teamsById.get(bId) || null;
    const linkedMatch = fx.matchId ? (byMatchId.get(fx.matchId) || null) : null;
    const winnerTeam = linkedMatch ? determineMatchWinner(linkedMatch, teamA, teamB) : null;
    if (linkedMatch?.status === "COMPLETED") completedMatches++;

    map.set(fx.id, {
      fixture: { ...fx, teamAId: aId, teamBId: bId },
      teamA,
      teamB,
      winnerTeam,
      linkedMatch
    });

    if (winnerTeam && fx.nextFixtureId) {
      if (String(fx.nextSlot || "").toUpperCase() === "A") effA.set(fx.nextFixtureId, winnerTeam.id);
      else if (String(fx.nextSlot || "").toUpperCase() === "B") effB.set(fx.nextFixtureId, winnerTeam.id);
    }
  }

  const maxRound = sorted.reduce((m, f) => Math.max(m, f.round || 1), 1);
  const finalFx = [...sorted].reverse().find((f) => (f.round || 1) === maxRound);
  const championTeam = finalFx ? (map.get(finalFx.id)?.winnerTeam || null) : null;

  const roundMap = new Map();
  for (const fx of sorted) {
    const lbl = String(fx.roundLabel || "");
    let title;
    if (/^Round of 16/i.test(lbl)) title = "Round of 16";
    else if (/^Quarter-Final/i.test(lbl)) title = "Quarter-Finals";
    else if (/^Semi-Final/i.test(lbl)) title = "Semi-Finals";
    else if (/^Final$/i.test(lbl)) title = "Final";
    else title = lbl.replace(/\s+\d+$/, "").trim() || `Round ${fx.round || 1}`;
    if (!roundMap.has(title)) roundMap.set(title, []);
    roundMap.get(title).push(map.get(fx.id));
  }

  return {
    rounds: [...roundMap.entries()],
    fixturesById: map,
    championTeam,
    completedMatches,
    totalMatches: sorted.length
  };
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
    tournamentType: normalizeTournamentType(tournament.tournamentType),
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
