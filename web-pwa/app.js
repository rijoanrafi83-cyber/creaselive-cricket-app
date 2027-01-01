// CreaseLive Web/iPhone PWA — Full Feature Parity with CreaseLive Android.
import { initializeApp } from "https://www.gstatic.com/firebasejs/11.4.0/firebase-app.js";
import {
  getAuth, GoogleAuthProvider, signInWithPopup, signInWithRedirect, getRedirectResult,
  onAuthStateChanged, signOut
} from "https://www.gstatic.com/firebasejs/11.4.0/firebase-auth.js";
import { getFirestore } from "https://www.gstatic.com/firebasejs/11.4.0/firebase-firestore.js";

import { FIREBASE_CONFIG, FIRESTORE_DATABASE_ID } from "./firebase-config.js";
import { I18N, LANGUAGES, SHOT_ZONES, computeCareerBadges } from "./i18n.js";
import {
  decodeSnapshot, encodeSnapshot, oversText, runRate, extrasTotal, activeInnings, maxWicketsFor,
  safeId, makeCode, appendPlayerIfMissing, ensureBatter, ensureBowler,
  powerplayPhase, requiredRunRate, projectedScore, projectedScoreMatrix,
  winProbabilityBatting, formatLiveResultText, computeMvpLeaderboard, expandLegacyDismissals,
  renamePlayerInSnapshot, createInitialSnapshot, computeDelivery,
  effectiveTotalOvers, teamColorFor, replayMatchAfterBallEdit
} from "./engine.js";
import {
  el, svgIcon, googleIcon, livePulseBadge, ballPill, currentOverStrip, winProbabilityBar,
  wagonWheelChart, partnershipBarsChart, manhattanBarChart, wormLineChart,
  shareCareerCard
} from "./charts.js";
import {
  defaultProfile, isGuestSaved, setGuestSaved, hasGuestData, loadGuestMatches,
  ensureCloudProfile, subscribeMatches, subscribeBalls, subscribeProfile,
  createMatch, saveDelivery, undoDelivery, updateMatchFields, deleteMatch,
  updateProfileFields, logPersonalStat, importGuestDataToCloud,
  replaceMatchAndBalls, exportBackupBundle, importBackupBundle
} from "./storage.js";
import {
  openConfirmModal, openRulesModal, openGuestSyncOfferModal,
  openMatchSummaryShareModal, openNewMatchModal, openManageSquadsModal,
  openWicketModal, openExtrasModal, openShotZoneModal, openDrsModal,
  openBowlerModal, openReplaceBatterModal, openStart2ndInningsModal,
  openSuperOverModal, openEditProfileModal, openLogStatModal, openStreamUrlModal,
  openMatchPreviewModal, openSeriesStandingsModal, openDlsCalculatorModal, openEditDeliveryModal,
  openCreateTournamentModal, openTournamentHubModal, openStartFixtureModal
} from "./modals.js";
import {
  generateRoundRobinFixtures, generateKnockoutBracketFixtures, resolveKnockoutBracket,
  normalizeTournamentType, computeTournamentStandings,
  subscribeTournaments, saveTournamentRecord, deleteTournamentRecord
} from "./tournaments.js";

// Initialize Firebase
const fbApp = initializeApp(FIREBASE_CONFIG);
const auth = getAuth(fbApp);
const db = getFirestore(fbApp, FIRESTORE_DATABASE_ID);

// Preferences stored in localStorage
const prefGet = (k, d) => localStorage.getItem(k) ?? d;
const prefBool = (k, d = true) => {
  const v = localStorage.getItem(k);
  return v === null ? d : v === "1";
};

const state = {
  authReady: false,
  user: null,
  isGuest: isGuestSaved(),
  tab: "matches", // matches | score | feed | stream | profile
  feedSub: "commentary", // commentary | scorecard | analytics
  commFilter: "ALL", // ALL | WICKETS | BOUNDARIES | MILESTONES | EXTRAS
  commInnings: "ALL", // ALL | 1 | 2
  matchFilter: "ALL", // ALL | LIVE | COMPLETED | T20I | ODI | TEST
  searchQuery: "",
  scorecardInnings: 1,
  analyticsInnings: 1,
  matches: [],
  tournaments: [],
  activeMatchId: null,
  balls: [],
  profile: defaultProfile("guest", "Guest Scorer"),
  shortRunNext: false,
  selectedShotZone: null,
  appLang: prefGet("cl_app_lang", "bn"),
  commLang: prefGet("cl_comm_lang", prefGet("cl_app_lang", "bn")),
  themeMode: prefGet("cl_theme", "dark"), // dark | light | system
  voiceEnabled: prefBool("cl_voice", true),
  notifyWickets: prefBool("cl_nw", true),
  notifyMilestones: prefBool("cl_nm", true),
  notifyBoundaries: prefBool("cl_nb", true),
  notifyOvers: prefBool("cl_no", true),
  hapticsEnabled: prefBool("cl_hap", true),
  busy: false,
  syncOfferedForUid: null,
  scoreFx: { kind: "", seq: 0, matchId: null }
};

let scoreFxTimer = null;
function triggerScoreFx(matchId, kind) {
  if (!kind) return;
  if (scoreFxTimer) clearTimeout(scoreFxTimer);
  state.scoreFx = { kind, seq: (state.scoreFx.seq || 0) + 1, matchId };
  const ttl = kind === "six" ? 1250 : kind === "four" ? 1100 : kind === "wicket" ? 1100 : 480;
  scoreFxTimer = setTimeout(() => {
    state.scoreFx = { kind: "", seq: state.scoreFx.seq, matchId: null };
    document.querySelectorAll(".scoreboard-card.fx-active").forEach((card) => {
      card.classList.remove("fx-active", "fx-run", "fx-four", "fx-six", "fx-wicket");
    });
    document.querySelectorAll(".score-fx-badge, .score-fx-glow, .score-fx-sparks").forEach((n) => n.remove());
  }, ttl);
}

let unsubMatches = null;
let unsubTournaments = null;
let unsubBalls = null;
let unsubProfile = null;
let toastTimer = null;
let bannerTimer = null;
let persistentVideoEl = null;
let persistentVideoUrl = "";
let persistentVideoError = false;

const t = () => I18N[state.appLang] || I18N.en;
const currentMatch = () => state.matches.find((m) => m.id === state.activeMatchId) || null;
const isStandaloneIos = () => window.navigator.standalone === true || window.matchMedia?.("(display-mode: standalone)").matches;

function applyThemeAndDir() {
  const prefersDark = window.matchMedia?.("(prefers-color-scheme: dark)").matches ?? true;
  const resolved = state.themeMode === "system" ? (prefersDark ? "dark" : "light") : state.themeMode;
  document.documentElement.setAttribute("data-theme", resolved);
  const metaTheme = document.querySelector('meta[name="theme-color"]');
  if (metaTheme) metaTheme.setAttribute("content", resolved === "dark" ? "#0A1116" : "#F2F6F3");
  document.documentElement.setAttribute("lang", state.appLang);
  document.documentElement.setAttribute("dir", t().dir || "ltr");
}
window.matchMedia?.("(prefers-color-scheme: dark)").addEventListener?.("change", () => {
  if (state.themeMode === "system") applyThemeAndDir();
});

let undoToastTimer = null;
function dismissUndoToast() {
  clearTimeout(undoToastTimer);
  const existing = document.getElementById("undo-toast");
  if (existing) existing.remove();
}
function showUndoToast(label) {
  dismissUndoToast();
  const bar = el("div", { id: "undo-toast", className: "undo-toast", role: "status" }, [
    el("span", { className: "undo-toast-msg", text: `Ball logged: ${label}` }),
    el("button", {
      type: "button",
      className: "undo-toast-btn",
      text: "UNDO",
      onClick: () => {
        dismissUndoToast();
        performUndo();
      }
    })
  ]);
  document.body.appendChild(bar);
  undoToastTimer = setTimeout(dismissUndoToast, 4200);
}

function showToast(msg) {
  const node = document.getElementById("toast");
  if (!node) return;
  node.textContent = String(msg || "");
  node.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => node.classList.add("hidden"), 2600);
}

function showBannerAlert(title, body, isWicket = false) {
  const node = document.getElementById("banner-alert");
  if (!node) return;
  while (node.firstChild) node.removeChild(node.firstChild);
  node.className = isWicket ? "banner-alert wicket" : "banner-alert";
  node.appendChild(el("strong", { text: title }));
  if (body) node.appendChild(el("span", { className: "small", text: body }));
  clearTimeout(bannerTimer);
  bannerTimer = setTimeout(() => node.classList.add("hidden"), 4200);

  if (state.hapticsEnabled && navigator.vibrate) {
    navigator.vibrate(isWicket ? [90, 50, 90] : [45]);
  }
  if (typeof Notification !== "undefined" && Notification.permission === "granted") {
    if (navigator.serviceWorker?.ready) {
      navigator.serviceWorker.ready
        .then((reg) => reg.showNotification(title, { body, icon: "./icons/icon-192.png", tag: "creaslive-alert" }))
        .catch(() => { try { new Notification(title, { body, icon: "./icons/icon-192.png" }); } catch (_) {} });
    } else {
      try { new Notification(title, { body, icon: "./icons/icon-192.png" }); } catch (_) {}
    }
  }
}

// Tuned Web Speech API commentary (Safari/browser native voice, warm pace)
function pickBestVoice(langCode) {
  if (!("speechSynthesis" in window)) return null;
  const voices = window.speechSynthesis.getVoices() || [];
  if (!voices.length) return null;
  const prefix = langCode === "bn" ? "bn" : langCode === "hi" ? "hi" : langCode === "ur" ? "ur" : "en";
  const matches = voices.filter((v) => String(v.lang || "").toLowerCase().startsWith(prefix));
  const pool = matches.length ? matches : voices;
  return (
    pool.find((v) => /enhanced|premium|natural|neural|google|samantha|daniel|rish[ai]|piya|tanishaa/i.test(v.name)) ||
    pool.find((v) => v.localService) ||
    pool[0]
  );
}

function speakText(raw, langCode = state.commLang) {
  if (!state.voiceEnabled || !("speechSynthesis" in window)) return;
  const clean = expandLegacyDismissals(raw, langCode).trim();
  if (!clean) return;
  try {
    window.speechSynthesis.cancel();
    const utt = new SpeechSynthesisUtterance(clean);
    const meta = LANGUAGES.find((l) => l.code === langCode) || LANGUAGES[1];
    utt.lang = meta.locale;
    const voice = pickBestVoice(langCode);
    if (voice) utt.voice = voice;
    utt.rate = langCode === "bn" || langCode === "ur" ? 0.94 : 0.98;
    utt.pitch = 1.02;
    window.speechSynthesis.speak(utt);
  } catch (_) {}
}

function stopSubscriptions() {
  unsubMatches?.(); unsubMatches = null;
  unsubTournaments?.(); unsubTournaments = null;
  unsubBalls?.(); unsubBalls = null;
  unsubProfile?.(); unsubProfile = null;
}

function subscribeBallsForActive() {
  unsubBalls?.(); unsubBalls = null;
  if (!state.activeMatchId) {
    state.balls = [];
    return;
  }
  const uid = state.isGuest ? "guest" : state.user?.uid;
  if (!uid) return;
  unsubBalls = subscribeBalls(db, uid, state.isGuest, state.activeMatchId, (list) => {
    state.balls = list;
    render({ fromSnapshot: true });
  }, (err) => showToast(err.message || "Failed to load commentary"));
}

function startDataSubscriptions() {
  stopSubscriptions();
  const uid = state.isGuest ? "guest" : state.user?.uid;
  if (!uid) return;

  unsubProfile = subscribeProfile(db, uid, state.isGuest, state.user?.displayName, (prof) => {
    state.profile = prof;
    render({ fromSnapshot: true });
  }, (err) => showToast(err.message || "Profile sync error"));

  unsubMatches = subscribeMatches(db, uid, state.isGuest, (list) => {
    state.matches = list;
    if (!state.activeMatchId || !list.some((m) => m.id === state.activeMatchId)) {
      state.activeMatchId = list[0]?.id || null;
      subscribeBallsForActive();
    }
    render({ fromSnapshot: true });
  }, (err) => showToast(err.message || "Matches sync error"));

  unsubTournaments = subscribeTournaments(db, uid, state.isGuest, (list) => {
    state.tournaments = list || [];
    render({ fromSnapshot: true });
  }, () => {});
}

function friendlyAuthError(err) {
  const code = err?.code || "";
  if (code === "auth/unauthorized-domain") {
    return state.appLang === "bn"
      ? "এই ডোমেইনটি Firebase Authorized Domains-এ যোগ করা হয়নি।"
      : "This domain is not added in Firebase Authorized Domains.";
  }
  if (code === "auth/network-request-failed") {
    return state.appLang === "bn"
      ? "ইন্টারনেট সংযোগ নেই। গেস্ট মোডে অফলাইনে ব্যবহার করতে পারেন।"
      : "Network error. You can continue offline in Guest Mode.";
  }
  if (code === "auth/web-storage-unsupported") {
    return state.appLang === "bn"
      ? "এই ব্রাউজারে কুকি/স্টোরেজ ব্লক আছে। Safari-তে খুলে সাইন ইন করুন বা গেস্ট মোড ব্যবহার করুন।"
      : "Browser storage/cookies are blocked. Open in Safari to sign in or use Guest Mode.";
  }
  return err?.message || "Google Sign-In failed";
}

async function handleGoogleSignIn() {
  const provider = new GoogleAuthProvider();
  provider.setCustomParameters({ prompt: "select_account" });
  try {
    // Try popup first even on iOS 16.4+ PWAs: cross-origin signInWithRedirect drops silently under Safari ITP
    await signInWithPopup(auth, provider);
  } catch (err) {
    if (err?.code === "auth/popup-blocked" || err?.code === "auth/operation-not-supported-in-this-environment") {
      try {
        await signInWithRedirect(auth, provider);
      } catch (e2) {
        showToast(friendlyAuthError(e2));
      }
    } else if (err?.code !== "auth/popup-closed-by-user" && err?.code !== "auth/cancelled-popup-request") {
      showToast(friendlyAuthError(err));
    }
  }
}

function enterGuestMode() {
  state.isGuest = true;
  setGuestSaved(true);
  startDataSubscriptions();
  render();
}

async function handleSignOutOrExitGuest() {
  stopSubscriptions();
  state.activeMatchId = null;
  state.matches = [];
  state.balls = [];
  if (state.isGuest && !state.user) {
    state.isGuest = false;
    setGuestSaved(false);
    render();
    return;
  }
  state.isGuest = false;
  setGuestSaved(false);
  try { await signOut(auth); } catch (_) {}
  render();
}

// ---------- Match & Scoring Actions ----------
async function performCreateMatch(form) {
  if (state.busy) return;
  const uid = state.isGuest ? "guest" : state.user?.uid;
  if (!uid) return;
  state.busy = true;
  const matchId = safeId();
  const snap = createInitialSnapshot(form);
  const i1 = snap.innings1;
  const obj = {
    title: form.title,
    format: form.format,
    venue: form.venue,
    teamA: form.teamA,
    teamACode: form.teamACode,
    teamB: form.teamB,
    teamBCode: form.teamBCode,
    totalOvers: form.totalOvers,
    maxOversPerBowler: form.maxOversPerBowler,
    tossWinner: form.tossWinner,
    tossDecision: form.tossDecision,
    innings1Team: i1.bt,
    innings2Team: i1.blt,
    resultText: `1st Innings • ${i1.bt} 0/0 (0.0)`,
    streamUrl: form.streamUrl || "",
    snapshotJson: encodeSnapshot(snap)
  };
  try {
    const localList = await createMatch(db, uid, state.isGuest, matchId, obj);
    if (localList) state.matches = localList;
    state.activeMatchId = matchId;
    state.tab = "score";
    state.scorecardInnings = 1;
    state.analyticsInnings = 1;
    state.commInnings = "ALL";
    subscribeBallsForActive();
    showToast("Match created!");
  } catch (err) {
    showToast(err.message || "Could not create match");
  } finally {
    state.busy = false;
    render();
  }
}

async function handleCreateTournament(form) {
  const uid = state.isGuest ? "guest" : state.user?.uid;
  if (!uid) return;
  const tournamentType = normalizeTournamentType(form.tournamentType);
  const fixtures = (form.teams || []).length >= 2
    ? (tournamentType === "KNOCKOUT"
        ? generateKnockoutBracketFixtures(form.teams, Boolean(form.shuffleKnockout))
        : generateRoundRobinFixtures(form.teams, form.doubleRoundRobin))
    : [];
  const tn = {
    id: `tn_${Date.now().toString(36)}`,
    userId: uid,
    name: form.name,
    format: form.format,
    tournamentType,
    totalOvers: form.totalOvers,
    maxOversPerBowler: form.maxOversPerBowler,
    venue: form.venue,
    drsPerTeam: form.drsPerTeam,
    doubleRoundRobin: tournamentType === "LEAGUE" ? Boolean(form.doubleRoundRobin) : false,
    teams: form.teams,
    fixtures
  };
  try {
    const localList = await saveTournamentRecord(db, uid, state.isGuest, tn);
    if (localList) state.tournaments = localList;
    const label = tournamentType === "KNOCKOUT" ? "Knockout" : "Points Table";
    showToast(
      fixtures.length > 0
        ? `${label} "${tn.name}" created with ${fixtures.length} matches!`
        : `${label} "${tn.name}" created — add teams & matches anytime.`
    );
  } catch (err) {
    showToast(err.message || "Could not create tournament");
  }
  render();
}

async function handleSaveTournament(tn) {
  const uid = state.isGuest ? "guest" : state.user?.uid;
  if (!uid) return;
  try {
    const localList = await saveTournamentRecord(db, uid, state.isGuest, tn);
    if (localList) state.tournaments = localList;
  } catch (err) {
    showToast(err.message || "Could not update tournament");
  }
  render();
}

async function handleDeleteTournament(tnId) {
  const uid = state.isGuest ? "guest" : state.user?.uid;
  if (!uid) return;
  try {
    const localList = await deleteTournamentRecord(db, uid, state.isGuest, tnId);
    if (localList) state.tournaments = localList;
    showToast("Tournament deleted.");
  } catch (err) {
    showToast(err.message || "Could not delete tournament");
  }
  render();
}

async function handleStartFixtureMatch(tournament, fixture, setup) {
  const uid = state.isGuest ? "guest" : state.user?.uid;
  const tA = (tournament.teams || []).find((x) => x.id === fixture.teamAId);
  const tB = (tournament.teams || []).find((x) => x.id === fixture.teamBId);
  if (!uid || !tA || !tB) return;
  const matchId = safeId();
  const snap = createInitialSnapshot({
    teamA: tA.name,
    teamACode: tA.code,
    teamB: tB.name,
    teamBCode: tB.code,
    tossWinner: setup.tossWinner,
    tossDecision: setup.tossDecision,
    format: tournament.format,
    opener1: setup.opener1,
    opener2: setup.opener2,
    openingBowler: setup.openingBowler,
    teamASquad: tA.players || [],
    teamBSquad: tB.players || [],
    pitchCondition: setup.pitch || "Balanced Track",
    umpires: setup.umpires || "",
    seriesName: tournament.name,
    teamAColorHex: tA.colorHex || "",
    teamBColorHex: tB.colorHex || "",
    drsCount: tournament.drsPerTeam ?? 2
  });
  const i1 = snap.innings1;
  const obj = {
    title: `${tournament.name} • M${fixture.matchNumber}: ${tA.code} vs ${tB.code}`.slice(0, 120),
    format: tournament.format,
    venue: tournament.venue || "Stadium",
    teamA: tA.name,
    teamACode: tA.code,
    teamB: tB.name,
    teamBCode: tB.code,
    totalOvers: tournament.totalOvers,
    maxOversPerBowler: tournament.maxOversPerBowler,
    tossWinner: setup.tossWinner,
    tossDecision: setup.tossDecision,
    innings1Team: i1.bt,
    innings2Team: i1.blt,
    resultText: `1st Innings • ${i1.bt} 0/0 (0.0)`,
    streamUrl: "",
    snapshotJson: encodeSnapshot(snap)
  };
  try {
    const localMatches = await createMatch(db, uid, state.isGuest, matchId, obj);
    if (localMatches) state.matches = localMatches;
    const updatedTn = {
      ...tournament,
      fixtures: (tournament.fixtures || []).map((f) => f.id === fixture.id ? { ...f, matchId } : f)
    };
    const localTn = await saveTournamentRecord(db, uid, state.isGuest, updatedTn);
    if (localTn) state.tournaments = localTn;
    state.activeMatchId = matchId;
    state.tab = "score";
    state.scorecardInnings = 1;
    state.analyticsInnings = 1;
    state.commInnings = "ALL";
    subscribeBallsForActive();
    showToast(`Match started: ${tA.code} vs ${tB.code}`);
  } catch (err) {
    showToast(err.message || "Could not start match");
  }
  render();
}

async function performDelivery(input) {
  const m = currentMatch();
  if (!m || m.status !== "LIVE" || state.busy) return;
  const snap = decodeSnapshot(m.snapshotJson);
  if (!snap) return;
  if (snap.needNewBowler) {
    promptNextBowler(m, snap);
    return;
  }
  state.busy = true;
  let updatedSnap = null;
  let nextMatchObj = null;
  try {
    const merged = {
      ...input,
      shortRun: state.shortRunNext,
      shotZone: state.selectedShotZone
    };
    const { matchPatch, ballId, ballObj, alerts, commentary } = computeDelivery(m, snap, merged, state.commLang);
    state.shortRunNext = false;
    state.selectedShotZone = null;

    const uid = state.isGuest ? "guest" : state.user?.uid;
    const res = await saveDelivery(db, uid, state.isGuest, m.id, matchPatch, ballId, ballObj);
    if (res) {
      state.matches = res.matches;
      state.balls = res.balls;
    }

    // Trigger milestone/wicket/boundary/over alerts
    const topAlert = alerts.find((a) => (a.isWicket && state.notifyWickets) || (["50", "100", "150", "HAT-TRICK", "3-FER", "5-FER", "MAIDEN"].includes(a.tag) && state.notifyMilestones) || (a.isBoundary && state.notifyBoundaries) || (a.tag === "OVER" && state.notifyOvers));
    if (topAlert) showBannerAlert(topAlert.title, topAlert.body, Boolean(topAlert.isWicket));
    else if (state.hapticsEnabled && navigator.vibrate) navigator.vibrate(15);

    // Lightweight GPU celebration state (only on real delivery progression)
    const fxKind = ballObj.wicket
      ? "wicket"
      : (ballObj.runsBat === 6 || ballObj.displayLabel === "6")
        ? "six"
        : (ballObj.runsBat === 4 || ballObj.displayLabel === "4")
          ? "four"
          : (Number(ballObj.runsBat || 0) + Number(ballObj.extraRuns || 0) > 0 || ballObj.extraType === "WIDE" || ballObj.extraType === "NO_BALL")
            ? "run"
            : "";
    if (fxKind) triggerScoreFx(m.id, fxKind);

    speakText(commentary, state.commLang);
    if (matchPatch.status !== "COMPLETED") {
      showUndoToast(ballObj.displayLabel || "0");
    }

    updatedSnap = decodeSnapshot(matchPatch.snapshotJson);
    if (updatedSnap?.needNewBowler && matchPatch.status === "LIVE") {
      nextMatchObj = { ...m, ...matchPatch };
    }
  } catch (err) {
    showToast(err.message || "Error saving ball");
  } finally {
    state.busy = false;
    render();
  }

  if (nextMatchObj && updatedSnap) {
    setTimeout(() => promptNextBowler(nextMatchObj, updatedSnap), 350);
  }
}

async function performUndo() {
  const m = currentMatch();
  if (!m || m.status === "COMPLETED" || state.busy) return;
  const snap = decodeSnapshot(m.snapshotJson);
  if (!snap || !snap.history?.length) { showToast("Nothing to undo"); return; }
  const prevRaw = snap.history[snap.history.length - 1];
  const prevSnap = decodeSnapshot(prevRaw);
  if (!prevSnap) return;
  prevSnap.history = snap.history.slice(0, -1);

  const i1 = prevSnap.innings1;
  const i2 = prevSnap.innings2;
  const restored = {
    status: "LIVE",
    currentInnings: prevSnap.activeInningsNumber,
    innings1Score: i1.r, innings1Wickets: i1.w, innings1Balls: i1.lb, innings1Team: i1.bt,
    innings2Score: i2 ? i2.r : 0, innings2Wickets: i2 ? i2.w : 0, innings2Balls: i2 ? i2.lb : 0,
    innings2Team: i2 ? i2.bt : i1.blt,
    target: prevSnap.activeInningsNumber === 2 ? (Number(prevSnap.dlsTarget || 0) > 0 ? Number(prevSnap.dlsTarget) : i1.r + 1) : 0,
    resultText: formatLiveResultText(m, prevSnap),
    snapshotJson: encodeSnapshot(prevSnap)
  };
  const delBallId = `b_${String(Math.max(1, (snap.nextSequence || 2) - 1)).padStart(6, "0")}`;
  const uid = state.isGuest ? "guest" : state.user?.uid;
  state.busy = true;
  try {
    const res = await undoDelivery(db, uid, state.isGuest, m.id, restored, delBallId);
    if (res) { state.matches = res.matches; state.balls = res.balls; }
    showToast("Last ball undone");
  } catch (err) {
    showToast(err.message || "Undo failed");
  } finally {
    state.busy = false;
    render();
  }
}

async function applyDlsToMatch({ revisedTarget, revisedOvers }) {
  const m = currentMatch();
  if (!m || m.status === "COMPLETED") return;
  const snap = decodeSnapshot(m.snapshotJson);
  if (!snap) return;
  const safeTarget = Math.max(1, Math.floor(Number(revisedTarget || 1)));
  const safeOvers = Math.max(1, Math.min(50, Math.floor(Number(revisedOvers || m.totalOvers || 20))));
  snap.dlsTarget = safeTarget;
  snap.dlsOvers = safeOvers;
  const inn = activeInnings(snap);
  let nextResult = m.resultText || "";
  if (snap.activeInningsNumber === 2) {
    const ballsLeft = Math.max(0, safeOvers * 6 - (inn.lb || 0));
    nextResult = `${inn.bc} need ${Math.max(0, safeTarget - (inn.r || 0))} off ${ballsLeft} balls (DLS)`;
  }
  await saveSnapshotPatch(m, snap, { target: safeTarget, resultText: nextResult });
  showToast(`DLS applied: Target ${safeTarget} in ${safeOvers} ov`);
}

async function performEditPastDelivery(m, ball, editedInput) {
  if (!m || m.status === "COMPLETED" || state.busy) return;
  const allBallsAsc = [...state.balls].sort((a, b) => Number(a.sequence || 0) - Number(b.sequence || 0));
  if (!allBallsAsc.length) { showToast("No ball log loaded."); return; }
  state.busy = true;
  try {
    const replayed = replayMatchAfterBallEdit(m, allBallsAsc, ball.sequence, editedInput, state.commLang);
    if (!replayed) { showToast("Could not replay delivery."); return; }
    const uid = state.isGuest ? "guest" : state.user?.uid;
    const res = await replaceMatchAndBalls(db, uid, state.isGuest, m.id, replayed.matchPatch, replayed.updatedBalls);
    if (res) { state.matches = res.matches; state.balls = res.balls; }
    showToast("Delivery updated & innings replayed");
  } catch (err) {
    showToast(err.message || "Edit failed");
  } finally {
    state.busy = false;
    render();
  }
}

async function handleExportBackup() {
  try {
    const uid = state.isGuest ? "guest" : state.user?.uid;
    const bundle = await exportBackupBundle(db, uid, state.isGuest, state.matches, state.profile);
    const json = JSON.stringify(bundle, null, 2);
    const blob = new Blob([json], { type: "application/json" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    const stamp = new Date().toISOString().slice(0, 10);
    a.href = url;
    a.download = `creaselive-backup-${stamp}.json`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    showToast(`Exported ${bundle.matches.length} match${bundle.matches.length === 1 ? "" : "es"}`);
  } catch (err) {
    showToast(err.message || "Backup export failed");
  }
}

function handleImportBackupClick() {
  const input = document.createElement("input");
  input.type = "file";
  input.accept = ".json,application/json";
  input.addEventListener("change", async () => {
    const file = input.files?.[0];
    if (!file) return;
    try {
      const text = await file.text();
      const uid = state.isGuest ? "guest" : state.user?.uid;
      const res = await importBackupBundle(db, uid, state.isGuest, text);
      if (res.matches) state.matches = res.matches;
      showToast(`Restored ${res.importedCount} match${res.importedCount === 1 ? "" : "es"}`);
      render();
    } catch (err) {
      showToast(err.message || "Restore failed");
    }
  });
  input.click();
}

async function performSwapStrike() {
  const m = currentMatch();
  if (!m || m.status !== "LIVE") return;
  const snap = decodeSnapshot(m.snapshotJson);
  if (!snap) return;
  const inn = activeInnings(snap);
  [inn.sn, inn.nsn] = [inn.nsn, inn.sn];
  await saveSnapshotPatch(m, snap, {});
  showToast(`Strike: ${inn.sn}`);
}

async function saveSnapshotPatch(m, snap, extraFields = {}) {
  const i1 = snap.innings1;
  const i2 = snap.innings2;
  const patch = {
    currentInnings: snap.activeInningsNumber,
    innings1Score: i1.r, innings1Wickets: i1.w, innings1Balls: i1.lb, innings1Team: i1.bt,
    innings2Score: i2 ? i2.r : 0, innings2Wickets: i2 ? i2.w : 0, innings2Balls: i2 ? i2.lb : 0,
    innings2Team: i2 ? i2.bt : i1.blt,
    snapshotJson: encodeSnapshot(snap),
    ...extraFields
  };
  const uid = state.isGuest ? "guest" : state.user?.uid;
  try {
    const res = await updateMatchFields(db, uid, state.isGuest, m.id, patch);
    if (res) state.matches = res;
    render();
  } catch (err) {
    showToast(err.message || "Update failed");
  }
}

function getSquadsForInnings(m, snap, inn) {
  const batIsA = inn.bt.toLowerCase() === m.teamA.toLowerCase();
  return {
    battingSquad: batIsA ? snap.sqA : snap.sqB,
    bowlingSquad: batIsA ? snap.sqB : snap.sqA
  };
}

function promptManageSquads(m, snap) {
  openManageSquadsModal({
    match: m,
    snap,
    t: t(),
    onSave: async ({ sqA, sqB, renamesA, renamesB }) => {
      const next = decodeSnapshot(m.snapshotJson);
      if (!next) return;
      next.sqA = sqA;
      next.sqB = sqB;
      renamePlayerInSnapshot(next, m.teamA, true, renamesA);
      renamePlayerInSnapshot(next, m.teamB, false, renamesB);
      await saveSnapshotPatch(m, next);
      showToast("Squads updated");
    }
  });
}

function promptNextBowler(m, snap) {
  const inn = activeInnings(snap);
  const { bowlingSquad } = getSquadsForInnings(m, snap, inn);
  openBowlerModal({
    match: m,
    inn,
    bowlingSquad,
    onManageSquads: () => promptManageSquads(m, snap),
    onSelect: async (name) => {
      const next = decodeSnapshot(m.snapshotJson);
      const nInn = activeInnings(next);
      nInn.cbn = name;
      ensureBowler(nInn, name);
      if (nInn.blt.toLowerCase() === m.teamA.toLowerCase()) next.sqA = appendPlayerIfMissing(next.sqA, name);
      else next.sqB = appendPlayerIfMissing(next.sqB, name);
      next.needNewBowler = false;
      await saveSnapshotPatch(m, next);
      showToast(`${name} to bowl`);
    }
  });
}

function promptEndInnings(m, snap) {
  openConfirmModal({
    title: snap.activeInningsNumber === 1 ? "Declare / End 1st Innings?" : "End Match Now?",
    body: snap.activeInningsNumber === 1
      ? `Close ${snap.innings1.bt} innings on ${snap.innings1.r}/${snap.innings1.w} and move to Innings Break?`
      : "Finalize the match with the current score?",
    confirmLabel: "End Innings",
    cancelLabel: t().cancel,
    destructive: true,
    onConfirm: async () => {
      const next = decodeSnapshot(m.snapshotJson);
      const inn = activeInnings(next);
      inn.dec = true;
      inn.cmp = true;
      next.needNewBowler = false;
      if (next.activeInningsNumber === 1) {
        const target = inn.r + 1;
        await saveSnapshotPatch(m, next, {
          status: "INNINGS_BREAK",
          target,
          resultText: `Innings Break • ${inn.blt} need ${target} to win`
        });
      } else {
        const tVal = Number(m.target || 0);
        const maxW = maxWicketsFor(next);
        let resText = "Match Ended";
        if (tVal > 0 && inn.r >= tVal) resText = `${inn.bt} won by ${Math.max(0, maxW - inn.w)} wicket${maxW - inn.w === 1 ? "" : "s"}`;
        else if (tVal > 0 && inn.r === tVal - 1) resText = "Match Tied!";
        else if (tVal > 0) resText = `${inn.blt} won by ${tVal - 1 - inn.r} runs`;
        await saveSnapshotPatch(m, next, { status: "COMPLETED", resultText: resText });
      }
    }
  });
}

function promptStart2ndInnings(m, snap) {
  const batIsA = snap.innings1.blt.toLowerCase() === m.teamA.toLowerCase();
  const batSquad = batIsA ? snap.sqA : snap.sqB;
  const bowlSquad = batIsA ? snap.sqB : snap.sqA;
  openStart2ndInningsModal({
    snap, batSquad, bowlSquad,
    onConfirm: async (o1, o2, bw) => {
      const next = decodeSnapshot(m.snapshotJson);
      const i1 = next.innings1;
      const drsCount = next.superOver ? 1 : (m.format === "TEST" ? 3 : m.format === "CUSTOM" ? 1 : 2);
      next.innings2 = {
        n: 2, bt: i1.blt, blt: i1.bt, bc: i1.blc, blc: i1.bc,
        r: 0, w: 0, lb: 0, wd: 0, nb: 0, by: 0, lby: 0, pen: 0,
        sn: o1, nsn: o2, cbn: bw, pbn: "", fh: false,
        col: [], cor: 0, cot: 0, cow: 0, coex: false, pr: 0, pb: 0, ltm: 0,
        drsb: drsCount, drsw: drsCount, dec: false, cmp: false,
        bat: [
          { nm: o1, r: 0, b: 0, f4: 0, f6: 0, out: false, dt: "not out", a50: false, a100: false, a150: false },
          { nm: o2, r: 0, b: 0, f4: 0, f6: 0, out: false, dt: "not out", a50: false, a100: false, a150: false }
        ],
        bwl: [{ nm: bw, lb: 0, m: 0, r: 0, w: 0, wd: 0, nb: 0, a3: false, a5: false, cwb: 0 }],
        fow: [], ovs: [], shots: [], phs: []
      };
      next.activeInningsNumber = 2;
      next.needNewBowler = false;
      const target = i1.r + 1;
      await saveSnapshotPatch(m, next, {
        status: "LIVE",
        target,
        resultText: `${i1.blc} need ${target} to win`
      });
      state.scorecardInnings = 2;
      state.analyticsInnings = 2;
      render();
    }
  });
}

function promptSuperOver(m, snap) {
  openSuperOverModal({
    match: m,
    snap,
    onConfirm: async (firstBat, firstBowl, o1, o2, bw) => {
      const uid = state.isGuest ? "guest" : state.user?.uid;
      if (!uid) return;
      const soId = safeId();
      const soSnap = createInitialSnapshot({
        teamA: firstBat, teamACode: makeCode(firstBat, "TA"),
        teamB: firstBowl, teamBCode: makeCode(firstBowl, "TB"),
        tossWinner: firstBat, tossDecision: "BAT", format: "CUSTOM",
        opener1: o1, opener2: o2, openingBowler: bw,
        teamASquad: snap.sqB, teamBSquad: snap.sqA,
        pitch: snap.pitch, umpires: snap.umpires, drsCount: 1, superOver: true
      });
      const obj = {
        title: `${m.teamACode} vs ${m.teamBCode} • Super Over`,
        format: "CUSTOM",
        venue: m.venue,
        teamA: firstBat, teamACode: makeCode(firstBat, "TA"),
        teamB: firstBowl, teamBCode: makeCode(firstBowl, "TB"),
        totalOvers: 1,
        maxOversPerBowler: 1,
        tossWinner: firstBat,
        tossDecision: "BAT",
        innings1Team: firstBat,
        innings2Team: firstBowl,
        resultText: `Super Over • ${firstBat} 0/0 (0.0)`,
        streamUrl: m.streamUrl || "",
        snapshotJson: encodeSnapshot(soSnap)
      };
      const localList = await createMatch(db, uid, state.isGuest, soId, obj);
      if (localList) state.matches = localList;
      state.activeMatchId = soId;
      state.tab = "score";
      subscribeBallsForActive();
      showToast("Super Over started!");
      render();
    }
  });
}

// ---------- UI Views ----------
function renderAuthScreen() {
  const tr = t();
  const langRow = el("div", { className: "auth-lang-row" },
    LANGUAGES.map((l) => el("button", {
      type: "button",
      className: state.appLang === l.code ? "auth-lang-chip active" : "auth-lang-chip",
      text: l.native,
      onClick: () => {
        state.appLang = l.code;
        state.commLang = l.code;
        localStorage.setItem("cl_app_lang", l.code);
        localStorage.setItem("cl_comm_lang", l.code);
        applyThemeAndDir();
        render();
      }
    }))
  );

  const feats = [
    ["cricket", tr.featRules, tr.featRulesSub],
    ["tv", tr.featStream, tr.featStreamSub],
    ["bellActive", tr.featAlerts, tr.featAlertsSub],
    ["profile", tr.featStats, tr.featStatsSub]
  ];

  return el("div", { className: "auth-screen" }, [
    el("img", { src: "./images/img_match_pitch.jpg", alt: "International cricket pitch at dusk", className: "auth-bg-img" }),
    el("div", { className: "auth-bg-scrim" }),
    el("div", { className: "auth-inner" }, [
      langRow,
      el("div", { className: "auth-hero" }, [
        el("div", { className: "auth-logo-tile" }, [
          el("img", {
            src: "./images/img_six_emblem.jpg",
            alt: "CreaseLive cricket bat hitting a six",
            className: "auth-logo-img"
          })
        ]),
        el("h1", { className: "auth-title", text: "CREASELIVE" }),
        el("p", { className: "auth-sub", text: tr.tagline })
      ]),
      el("div", { className: "auth-features" },
        feats.map(([ic, title, sub]) => el("div", { className: "auth-feat-row" }, [
          el("div", { className: "auth-feat-icon-box" }, [svgIcon(ic, 19)]),
          el("div", { className: "auth-feat-copy" }, [
            el("strong", { text: title }),
            el("span", { text: sub })
          ])
        ]))
      ),
      el("div", { className: "auth-actions" }, [
        el("button", { type: "button", className: "auth-guest-btn", onClick: enterGuestMode }, [
          svgIcon("profile", 20),
          el("span", { text: tr.continueGuest })
        ]),
        el("button", { type: "button", className: "auth-google-btn", onClick: handleGoogleSignIn }, [
          googleIcon(18),
          el("span", { text: tr.signInGoogle })
        ]),
        el("p", { className: "auth-hint", text: tr.guestHint })
      ])
    ])
  ]);
}

function renderMatchesTab() {
  const tr = t();
  const root = el("div", { className: "stack-sm" });

  // Hero Broadcast Stadium Banner — exact Android img_stadium_stream.jpg backdrop
  root.appendChild(el("div", { className: "photo-hero" }, [
    el("img", { src: "./images/img_stadium_stream.jpg", alt: "Night cricket stadium floodlights", className: "photo-hero-img" }),
    el("div", { className: "photo-hero-scrim" }),
    el("div", { className: "photo-hero-content" }, [
      el("div", { className: "row-between" }, [
        livePulseBadge("CREASELIVE STUDIO", true),
        el("button", {
          type: "button",
          className: "icon-btn translucent",
          "aria-label": tr.mccRules,
          onClick: () => openRulesModal(tr)
        }, [svgIcon("book", 18)])
      ]),
      el("div", { className: "stack-xs" }, [
        el("h2", { className: "photo-hero-title", text: tr.liveMatchCenter }),
        el("span", { className: "photo-hero-sub", text: tr.heroSub }),
        el("div", { className: "hero-actions-row", style: { marginTop: "8px" } }, [
          el("button", {
            type: "button",
            className: "btn btn-primary",
            onClick: () => openNewMatchModal({ t: tr, onCreate: performCreateMatch })
          }, [svgIcon("plus", 18), el("span", { text: tr.newMatch.replace(/^\+\s*/, "") })]),
          el("button", {
            type: "button",
            className: "btn btn-tonal",
            onClick: () => openCreateTournamentModal({ onCreate: handleCreateTournament })
          }, [svgIcon("trophy", 16), el("span", { text: "New Tournament" })])
        ])
      ])
    ])
  ]));

  // Guest banner
  if (state.isGuest) {
    root.appendChild(el("div", { className: "alert-strip warn guest-strip" }, [
      el("div", { className: "stack-0", style: { flex: "1" } }, [
        el("strong", { text: tr.guestBannerTitle }),
        el("span", { className: "tiny", text: tr.guestBannerSub })
      ]),
      el("button", { type: "button", className: "btn btn-sm btn-google", style: { flexShrink: 0 }, onClick: handleGoogleSignIn }, [
        googleIcon(15),
        el("span", { text: "Google" })
      ])
    ]));
  }

  // Quick Tournament & DLS Tools Row
  root.appendChild(el("div", { className: "quick-tools-row" }, [
    el("button", {
      type: "button",
      className: "btn btn-tonal btn-sm",
      onClick: () => openCreateTournamentModal({ onCreate: handleCreateTournament })
    }, [svgIcon("trophy", 15), el("span", { text: "Create Tournament" })]),
    el("button", {
      type: "button",
      className: "btn btn-tonal btn-sm",
      onClick: () => openDlsCalculatorModal({
        activeMatch: null,
        snap: null,
        t: tr,
        lang: state.appLang,
        onApply: null
      })
    }, [svgIcon("droplet", 15), el("span", { text: "DLS Calculator" })])
  ]));

  // Dedicated Tournaments list section
  if ((state.tournaments || []).length > 0) {
    root.appendChild(el("div", { className: "stack-xs" }, [
      el("h3", { className: "section-heading", text: `Tournaments (${state.tournaments.length})` }),
      ...state.tournaments.map((tn) => {
        const isKo = normalizeTournamentType(tn.tournamentType) === "KNOCKOUT";
        const st = computeTournamentStandings(tn, state.matches);
        const br = isKo ? resolveKnockoutBracket(tn, state.matches) : null;
        const doneCount = br ? br.completedMatches : st.completedMatches;
        const totalCount = br ? br.totalMatches : st.totalMatches;
        const subText = br?.championTeam
          ? `Champion: ${br.championTeam.name} • ${doneCount}/${totalCount} done`
          : `${tn.format} • ${tn.totalOvers} ov • ${(tn.teams || []).length} teams • ${doneCount}/${totalCount} done`;
        return el("button", {
          type: "button",
          className: "tn-card",
          onClick: () => openTournamentHubModal({
            tournament: tn,
            allMatches: state.matches,
            onSaveTournament: handleSaveTournament,
            onDeleteTournament: handleDeleteTournament,
            onStartFixture: (tour, fx) => openStartFixtureModal({
              tournament: tour,
              fixture: fx,
              onStart: (setup) => handleStartFixtureMatch(tour, fx, setup)
            }),
            onOpenMatch: (matchId) => {
              state.activeMatchId = matchId;
              state.tab = "score";
              subscribeBallsForActive();
              render();
            }
          })
        }, [
          el("div", { className: "tn-card-icon" }, [svgIcon("trophy", 18)]),
          el("div", { className: "stack-0", style: { flex: "1", textAlign: "start", minWidth: 0 } }, [
            el("div", { className: "row-gap", style: { gap: "6px", flexWrap: "nowrap" } }, [
              el("strong", { text: tn.name, style: { overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" } }),
              el("span", { className: isKo ? "tn-type-badge ko" : "tn-type-badge", text: isKo ? "Knockout" : "Points Table" })
            ]),
            el("span", { className: br?.championTeam ? "tiny accent-text" : "tiny muted", text: subText })
          ]),
          el("span", { className: "tiny bold accent-text", text: "Open" })
        ]);
      })
    ]));
  }

  // Section header matching Android MatchesScreen (single MCC Rules button lives in hero)
  root.appendChild(el("div", { className: "row-between section-bar" }, [
    el("h3", { className: "section-heading", text: tr.yourMatches }),
    el("span", { className: "tag tag-pill", text: `${state.matches.length} ${state.matches.length === 1 ? "match" : "matches"}` })
  ]));

  // Search bar
  const searchInput = el("input", {
    type: "search",
    "data-search-input": "1",
    value: state.searchQuery,
    placeholder: tr.searchPh,
    onInput: () => { state.searchQuery = searchInput.value; renderMatchesList(listWrap); }
  });
  root.appendChild(el("div", { className: "search-box" }, [
    svgIcon("search", 18),
    searchInput
  ]));

  // Filter chips
  const filters = [
    ["ALL", tr.all], ["LIVE", tr.live], ["COMPLETED", tr.completed],
    ["T20I", "T20I"], ["ODI", "ODI"], ["TEST", "TEST"]
  ];
  root.appendChild(el("div", { className: "chip-scroll" },
    filters.map(([k, lbl]) => el("button", {
      type: "button",
      className: state.matchFilter === k ? "chip chip-active" : "chip",
      text: lbl,
      onClick: () => { state.matchFilter = k; render(); }
    }))
  ));

  const listWrap = el("div", { className: "stack-sm" });
  renderMatchesList(listWrap);
  root.appendChild(listWrap);
  return root;
}

function renderMatchesList(container) {
  const tr = t();
  while (container.firstChild) container.removeChild(container.firstChild);
  const q = state.searchQuery.trim().toLowerCase();
  const filtered = state.matches.filter((m) => {
    if (state.matchFilter === "LIVE" && m.status !== "LIVE" && m.status !== "INNINGS_BREAK") return false;
    if (state.matchFilter === "COMPLETED" && m.status !== "COMPLETED") return false;
    if (["T20I", "ODI", "TEST"].includes(state.matchFilter) && m.format !== state.matchFilter) return false;
    if (q) {
      const sName = decodeSnapshot(m.snapshotJson)?.series || "";
      const hay = `${m.title} ${m.teamA} ${m.teamB} ${m.venue} ${m.format} ${sName}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });

  if (!state.matches.length) {
    container.appendChild(el("div", { className: "card center-col" }, [
      el("p", { className: "muted small", text: tr.noMatches }),
      el("button", { type: "button", className: "btn btn-primary", text: tr.startNewMatch, onClick: () => openNewMatchModal({ t: tr, onCreate: performCreateMatch }) })
    ]));
    return;
  }
  if (!filtered.length) {
    container.appendChild(el("div", { className: "card center-col" }, [
      el("p", { className: "muted small", text: tr.noMatchesFilter })
    ]));
    return;
  }

  filtered.forEach((m) => {
    const snap = decodeSnapshot(m.snapshotJson);
    const inn = snap ? activeInnings(snap) : null;
    const isSel = m.id === state.activeMatchId;
    const card = el("div", {
      className: isSel ? "match-card selected" : "match-card",
      onClick: () => {
        state.activeMatchId = m.id;
        state.tab = m.status === "COMPLETED" ? "feed" : "score";
        state.scorecardInnings = m.currentInnings || 1;
        state.analyticsInnings = m.currentInnings || 1;
        subscribeBallsForActive();
        render();
      }
    }, [
      el("div", { className: "row-between" }, [
        el("div", { className: "row-gap wrap min-w-0" }, [
          m.status === "LIVE"
            ? livePulseBadge(tr.live.toUpperCase())
            : el("span", { className: "tag tag-pill", text: String(m.status || "").replace(/_/g, " ") }),
          el("span", { className: "tag tag-primary", text: m.format }),
          snap?.series ? el("span", { className: "tag tag-gold", text: snap.series }) : null,
          snap?.superOver ? el("span", { className: "tag tag-tertiary", text: "SUPER OVER" }) : null
        ]),
        el("div", { className: "row-gap", style: { gap: "2px", flexShrink: 0 } }, [
          el("button", {
            type: "button", className: "icon-btn", "aria-label": tr.sharePoster,
            onClick: (e) => { e.stopPropagation(); openMatchSummaryShareModal({ match: m, snap, t: tr, showToast }); }
          }, [svgIcon("share", 18)]),
          el("button", {
            type: "button", className: "icon-btn danger-text", "aria-label": tr.delete,
            onClick: (e) => {
              e.stopPropagation();
              openConfirmModal({
                title: "Delete Match?",
                body: `Delete "${m.title}" permanently?`,
                confirmLabel: tr.delete,
                cancelLabel: tr.cancel,
                destructive: true,
                onConfirm: async () => {
                  const uid = state.isGuest ? "guest" : state.user?.uid;
                  try {
                    const res = await deleteMatch(db, uid, state.isGuest, m.id, m.status);
                    if (res) state.matches = res;
                    if (state.activeMatchId === m.id) {
                      state.activeMatchId = state.matches[0]?.id || null;
                      subscribeBallsForActive();
                    }
                    render();
                  } catch (err) {
                    showToast(err.message || "Delete failed");
                  }
                }
              });
            }
          }, [svgIcon("trash", 18)])
        ])
      ]),
      el("div", { className: "stack-0" }, [
        el("strong", { className: "match-card-title", text: m.title }),
        el("div", { className: "row-gap tiny muted min-w-0", style: { gap: "5px" } }, [
          svgIcon("stadium", 13),
          el("span", { className: "text-ellipsis", text: `${m.venue}${snap?.pitch ? ` • ${snap.pitch}` : ""}` })
        ])
      ]),
      el("div", { className: "vs-grid" }, [
        el("div", { className: "stack-0 min-w-0" }, [
          el("div", { className: "row-gap min-w-0", style: { gap: "5px" } }, [
            teamColorFor(m, snap, snap?.innings1?.bt || m.teamA)
              ? el("span", { className: "team-dot", style: { background: teamColorFor(m, snap, snap?.innings1?.bt || m.teamA) } })
              : null,
            el("span", { className: "vs-team-label text-ellipsis", text: snap?.innings1?.bt || m.innings1Team || m.teamA })
          ]),
          el("span", { className: "vs-score-num", text: `${m.innings1Score || 0}/${m.innings1Wickets || 0} (${oversText(m.innings1Balls || 0)})` })
        ]),
        el("span", { className: "vs-divider", text: "VS" }),
        el("div", { className: "stack-0 min-w-0", style: { textAlign: "end" } }, [
          el("div", { className: "row-gap min-w-0", style: { gap: "5px", justifyContent: "flex-end" } }, [
            el("span", { className: "vs-team-label text-ellipsis", text: snap?.innings2?.bt || m.innings2Team || m.teamB }),
            teamColorFor(m, snap, snap?.innings2?.bt || m.teamB)
              ? el("span", { className: "team-dot", style: { background: teamColorFor(m, snap, snap?.innings2?.bt || m.teamB) } })
              : null
          ]),
          el("span", {
            className: (snap?.innings2 || (m.innings2Balls || 0) > 0 || (m.innings2Score || 0) > 0) ? "vs-score-num" : "vs-score-num vs-yet",
            text: (snap?.innings2 || (m.innings2Balls || 0) > 0 || (m.innings2Score || 0) > 0)
              ? `${m.innings2Score || 0}/${m.innings2Wickets || 0} (${oversText(m.innings2Balls || 0)})`
              : "Yet to bat"
          })
        ])
      ]),
      (m.status === "LIVE" && inn && (inn.lb || 0) > 0)
        ? winProbabilityBar(inn.bc, inn.blc, winProbabilityBatting(m, inn, snap.superOver), tr.winProb, teamColorFor(m, snap, inn.bt), teamColorFor(m, snap, inn.blt))
        : null,
      el("div", { className: "match-card-footer" }, [
        el("span", { className: "tiny accent-text text-ellipsis", style: { fontWeight: 700, flex: "1" }, text: m.resultText || "" }),
        el("div", { className: "row-gap", style: { gap: "6px", flexShrink: 0 } }, [
          el("button", {
            type: "button",
            className: "h2h-btn",
            "aria-label": "Head-to-head match preview",
            onClick: (e) => {
              e.stopPropagation();
              openMatchPreviewModal({
                match: m,
                snap,
                allMatches: state.matches,
                t: tr,
                onOpenMatch: () => {
                  state.activeMatchId = m.id;
                  state.tab = m.status === "COMPLETED" ? "feed" : "score";
                  state.scorecardInnings = m.currentInnings || 1;
                  state.analyticsInnings = m.currentInnings || 1;
                  subscribeBallsForActive();
                  render();
                },
                onShare: () => openMatchSummaryShareModal({ match: m, snap, t: tr, showToast })
              });
            }
          }, [svgIcon("stats", 13), el("span", { text: "H2H" })]),
          el("span", { className: "row-gap tiny accent-text mono", style: { fontWeight: 700, gap: "3px", flexShrink: 0 } }, [
            el("span", { text: m.status === "COMPLETED" ? "View" : "Score" }),
            svgIcon("play", 14)
          ])
        ])
      ])
    ]);
    container.appendChild(card);
  });
}

function renderNoActiveMatch() {
  const tr = t();
  return el("div", { className: "card center-col" }, [
    el("strong", { text: tr.noActiveMatch }),
    el("p", { className: "muted small", text: tr.noActiveMatchBody }),
    el("button", { type: "button", className: "btn btn-primary", text: tr.startNewMatch, onClick: () => openNewMatchModal({ t: tr, onCreate: performCreateMatch }) })
  ]);
}

function renderScoreTab() {
  const tr = t();
  const m = currentMatch();
  if (!m) return renderNoActiveMatch();
  const snap = decodeSnapshot(m.snapshotJson);
  if (!snap) return renderNoActiveMatch();
  const inn = activeInnings(snap);
  const locked = m.status !== "LIVE";
  const pp = powerplayPhase(m.format, Math.floor(inn.lb / 6) + 1);
  const rrr = requiredRunRate(m, inn);
  const proj = projectedScore(m, inn);
  const striker = inn.bat.find((b) => b.nm === inn.sn) || { nm: inn.sn, r: 0, b: 0, f4: 0, f6: 0 };
  const nonStriker = inn.bat.find((b) => b.nm === inn.nsn) || { nm: inn.nsn, r: 0, b: 0, f4: 0, f6: 0 };
  const bowler = inn.bwl.find((bw) => bw.nm === inn.cbn) || { nm: inn.cbn, lb: 0, m: 0, r: 0, w: 0 };
  const { battingSquad } = getSquadsForInnings(m, snap, inn);

  const effOvers = effectiveTotalOvers(m, snap);
  const batTeamColor = teamColorFor(m, snap, inn.bt);
  const bowlTeamColor = teamColorFor(m, snap, inn.blt);

  const mainPane = el("div", { className: "score-pane-main" });
  const sidePane = el("div", { className: "score-pane-side" });
  const root = el("div", { className: "score-layout" }, [mainPane, sidePane]);

  // Broadcast Scoreboard Header Card — exact Android LiveScoreScreen layout + smooth GPU fx
  const fxKind = state.scoreFx.matchId === m.id ? state.scoreFx.kind : "";
  const fxBadgeText = fxKind === "six" ? "SIX!  •  +6" : fxKind === "four" ? "FOUR  •  +4" : fxKind === "wicket" ? "WICKET" : "";
  const fxCardCls = fxKind ? `scoreboard-card fx-active fx-${fxKind}` : "scoreboard-card";

  mainPane.appendChild(el("div", {
    className: fxCardCls,
    style: batTeamColor ? { borderColor: `color-mix(in srgb, ${batTeamColor} 55%, var(--outline))` } : null
  }, [
    (fxKind === "four" || fxKind === "six" || fxKind === "wicket")
      ? el("div", { className: "score-fx-glow", "aria-hidden": "true" })
      : null,
    fxKind === "six"
      ? el("div", { className: "score-fx-sparks", "aria-hidden": "true" }, [
        el("i"), el("i"), el("i"), el("i"), el("i"), el("i")
      ])
      : null,
    fxBadgeText
      ? el("span", { className: `score-fx-badge fx-${fxKind}`, text: fxBadgeText })
      : null,
    el("div", { className: "row-between" }, [
      el("div", { className: "row-gap wrap" }, [
        m.status === "LIVE"
          ? livePulseBadge(`LIVE • ${m.format}`)
          : el("span", { className: "tag tag-gold tag-pill", text: m.status }),
        snap.dlsTarget > 0 ? el("span", { className: "tag tag-gold", text: "DLS" }) : null,
        snap.superOver
          ? el("span", { className: "tag tag-gold", text: "SUPER OVER" })
          : (pp && !locked ? el("span", { className: "tag tag-primary", text: pp }) : null)
      ]),
      el("div", { className: "row-gap", style: { gap: "4px" } }, [
        m.status !== "COMPLETED"
          ? el("button", {
            type: "button",
            className: snap.dlsTarget > 0 ? "header-dls-btn active" : "header-dls-btn",
            "aria-label": "Open DLS rain target calculator",
            onClick: () => openDlsCalculatorModal({ activeMatch: m, snap, t: tr, lang: state.appLang, onApply: applyDlsToMatch })
          }, [svgIcon("droplet", 14), el("span", { text: "DLS" })])
          : null,
        el("button", { type: "button", className: "icon-btn", "aria-label": tr.sharePoster, onClick: () => openMatchSummaryShareModal({ match: m, snap, t: tr, showToast }) }, [svgIcon("share", 19)]),
        el("button", {
          type: "button",
          className: state.voiceEnabled ? "icon-btn on" : "icon-btn",
          "aria-label": tr.liveAudio,
          onClick: () => {
            state.voiceEnabled = !state.voiceEnabled;
            localStorage.setItem("cl_voice", state.voiceEnabled ? "1" : "0");
            if (!state.voiceEnabled) window.speechSynthesis?.cancel?.();
            render();
          }
        }, [svgIcon(state.voiceEnabled ? "speaker" : "muted", 19)])
      ])
    ]),
    el("div", { className: "row-gap", style: { gap: "6px" } }, [
      batTeamColor ? el("span", { className: "team-dot", style: { background: batTeamColor } }) : null,
      el("div", { className: "tiny mono muted", text: `${inn.bt.toUpperCase()} • ${(snap.activeInningsNumber === 2 ? tr.secondInn : tr.firstInn).toUpperCase()}${m.target ? ` • TARGET ${m.target}` : ""}` })
    ]),
    el("div", { className: "row-between", style: { alignItems: "flex-end" } }, [
      el("div", { style: { display: "flex", alignItems: "baseline", flexWrap: "wrap" } }, [
        el("span", { className: "score-hero-num", text: `${inn.r}/${inn.w}` }),
        el("span", { className: "score-hero-ov", text: `(${oversText(inn.lb)}${effOvers ? `/${effOvers}` : ""} ov)` })
      ]),
      el("div", { className: "rate-col" }, [
        el("span", { className: "rate-crr", text: `CRR ${runRate(inn.r, inn.lb)}` }),
        rrr !== null
          ? el("span", { className: rrr > 12 ? "rate-rrr danger" : "rate-rrr", text: `RRR ${rrr.toFixed(2)}` })
          : (proj !== null ? el("span", { className: "rate-rrr", text: `PROJ ${proj}` }) : null)
      ])
    ]),
    el("div", { className: "small accent-text", style: { fontWeight: 600 }, text: m.resultText || "" }),
    (inn.lb > 0 || m.target > 0)
      ? winProbabilityBar(inn.bc, inn.blc, winProbabilityBatting(m, inn, snap.superOver), tr.winProb, batTeamColor, bowlTeamColor)
      : null,
    inn.fh ? el("div", { className: "alert-strip freehit" }, [svgIcon("bolt", 16), el("span", { text: tr.freeHitActive })]) : null,
    el("div", { className: "divider" }),
    el("div", { className: "stat-mini-grid" }, [
      el("div", { className: "stat-mini" }, [el("span", { text: tr.partnership }), el("strong", { text: `${inn.pr} (${inn.pb})` })]),
      el("div", { className: "stat-mini" }, [el("span", { text: tr.extras }), el("strong", { text: `${extrasTotal(inn)} (w${inn.wd || 0} nb${inn.nb || 0} b${inn.by || 0} lb${inn.lby || 0})` })]),
      el("div", { className: "stat-mini" }, [el("span", { text: tr.drsLeft }), el("strong", { text: `${inn.bc} ${inn.drsb} • ${inn.blc} ${inn.drsw}` })])
    ]),
    (snap.pitch || snap.umpires)
      ? el("div", { className: "tiny mono muted", text: `${snap.pitch ? `Pitch: ${snap.pitch}` : ""}${snap.pitch && snap.umpires ? "  •  " : ""}${snap.umpires ? `Umpires: ${snap.umpires}` : ""}` })
      : null
  ]));

  // Status Banners
  if (m.status === "COMPLETED") {
    mainPane.appendChild(el("div", { className: "alert-strip info wrap" }, [
      el("span", { text: tr.posterComplete }),
      el("button", { type: "button", className: "btn btn-sm btn-primary", text: tr.sharePoster, onClick: () => openMatchSummaryShareModal({ match: m, snap, t: tr, showToast }) })
    ]));
    if (String(m.resultText || "").toLowerCase().includes("tied")) {
      mainPane.appendChild(el("div", { className: "alert-strip warn wrap" }, [
        el("div", { className: "stack-xs" }, [el("strong", { text: tr.tiedTitle }), el("span", { className: "tiny", text: tr.tiedBody })]),
        el("button", { type: "button", className: "btn btn-sm btn-primary", text: tr.superOver, onClick: () => promptSuperOver(m, snap) })
      ]));
    }
  } else if (m.status === "INNINGS_BREAK") {
    mainPane.appendChild(el("div", { className: "alert-strip warn wrap" }, [
      el("div", { className: "stack-xs" }, [el("strong", { text: tr.inningsBreak }), el("span", { className: "tiny", text: m.resultText })]),
      el("button", { type: "button", className: "btn btn-sm btn-primary", text: tr.start2ndInn, onClick: () => promptStart2ndInnings(m, snap) })
    ]));
  } else if (snap.needNewBowler) {
    mainPane.appendChild(el("div", { className: "alert-strip warn wrap" }, [
      el("div", { className: "stack-xs" }, [el("strong", { text: tr.overComplete }), el("span", { className: "tiny", text: tr.pickNextBowler })]),
      el("button", { type: "button", className: "btn btn-sm btn-primary", text: tr.chooseBowler, onClick: () => promptNextBowler(m, snap) })
    ]));
  }

  // Scorer Tools aligned right above Score Delivery for quick shot direction & modifiers
  const zoneMeta = SHOT_ZONES.find((z) => z.id === state.selectedShotZone);
  const activeToolStatus = (() => {
    if (state.shortRunNext && zoneMeta) return `${tr.shortRun} (-1) • ${zoneMeta.shortLabel}`;
    if (state.shortRunNext) return `${tr.shortRun} (-1) armed`;
    if (zoneMeta) return `${zoneMeta.shortLabel}`;
    return "";
  })();

  const primaryRuns = [
    [0, tr.dot, "pad-0"], [1, tr.run, "pad-123"], [2, tr.runs, "pad-123"], [3, tr.runs, "pad-123"]
  ];
  mainPane.appendChild(el("div", { className: "card" }, [
    el("div", { className: "scorer-tools-section" }, [
      el("div", { className: "scorer-tools-head" }, [
        el("span", { className: "field-label", text: tr.scorerTools || "Scorer Tools" }),
        activeToolStatus
          ? el("span", {
              className: state.shortRunNext ? "scorer-tools-badge warn" : "scorer-tools-badge",
              text: activeToolStatus
            })
          : null
      ]),
      el("div", { className: "chip-scroll" }, [
        el("button", {
          type: "button",
          className: state.shortRunNext ? "chip chip-warn" : "chip",
          text: `${tr.shortRun} (-1)${state.shortRunNext ? " ✓" : ""}`,
          onClick: () => { state.shortRunNext = !state.shortRunNext; render(); }
        }),
        el("button", {
          type: "button",
          className: state.selectedShotZone ? "chip chip-active" : "chip",
          text: zoneMeta ? zoneMeta.shortLabel : tr.wagonWheel,
          onClick: () => openShotZoneModal({
            currentZone: state.selectedShotZone,
            onSelect: (z) => { state.selectedShotZone = z; render(); },
            onClear: () => { state.selectedShotZone = null; render(); }
          })
        }),
        el("button", {
          type: "button", className: "chip", text: tr.drsReview,
          disabled: locked,
          onClick: () => openDrsModal({
            inn,
            onApply: async (team, outcome) => {
              const next = decodeSnapshot(m.snapshotJson);
              const nInn = activeInnings(next);
              if (outcome === "LOST") {
                if (team === "BAT") nInn.drsb = Math.max(0, nInn.drsb - 1);
                else nInn.drsw = Math.max(0, nInn.drsw - 1);
              }
              await saveSnapshotPatch(m, next);
              showBannerAlert("DRS Verdict", `${team === "BAT" ? nInn.bt : nInn.blt}: ${outcome}`, false);
            }
          })
        }),
        el("button", {
          type: "button", className: "chip", text: "DLS",
          disabled: locked,
          onClick: () => openDlsCalculatorModal({ activeMatch: m, snap, t: tr, lang: state.appLang, onApply: applyDlsToMatch })
        }),
        el("button", {
          type: "button", className: "chip", text: tr.manageSquads,
          onClick: () => promptManageSquads(m, snap)
        })
      ])
    ]),
    el("div", { className: "form-subdivider scorer-tools-divider" }),
    el("div", { className: "row-between tiny muted", style: { marginBottom: "10px" } }, [
      el("strong", { text: (locked ? tr.scoringLocked : tr.scoreDelivery).toUpperCase() }),
      m.target > 0 && !locked ? el("span", { className: "gold-text mono", text: `TARGET ${m.target}` }) : null
    ]),
    el("div", { className: "pad-runs" },
      primaryRuns.map(([num, lbl, cls]) => el("button", {
        type: "button",
        className: `pad-btn ${cls}`,
        disabled: locked || state.busy,
        onClick: () => performDelivery({ runsBat: num, extraType: "NONE" })
      }, [
        el("span", { className: "pad-num", text: String(num) }),
        el("span", { className: "pad-lbl", text: lbl })
      ]))
    ),
    el("div", { className: "pad-boundaries" }, [
      el("button", {
        type: "button",
        className: "pad-btn pad-4",
        disabled: locked || state.busy,
        onClick: () => performDelivery({ runsBat: 4, extraType: "NONE" })
      }, [
        el("span", { className: "pad-num", text: "4" }),
        el("span", { className: "pad-lbl", text: tr.four })
      ]),
      el("button", {
        type: "button",
        className: "pad-btn pad-6",
        disabled: locked || state.busy,
        onClick: () => performDelivery({ runsBat: 6, extraType: "NONE" })
      }, [
        el("span", { className: "pad-num", text: "6" }),
        el("span", { className: "pad-lbl", text: tr.six })
      ]),
      el("button", {
        type: "button",
        className: "pad-btn pad-w",
        disabled: locked || state.busy,
        onClick: () => {
          const { battingSquad, bowlingSquad } = getSquadsForInnings(m, snap, inn);
          openWicketModal({
            match: m, snap, inn, battingSquad, bowlingSquad, t: tr,
            onManageSquads: () => promptManageSquads(m, snap),
            onConfirm: (wPayload) => performDelivery({ isWicket: true, ...wPayload })
          });
        }
      }, [
        el("span", { className: "pad-num", text: "W" }),
        el("span", { className: "pad-lbl", text: tr.wicket })
      ])
    ]),
    el("div", { className: "pad-extras" }, [
      ...[["WD", "WIDE"], ["NB", "NO_BALL"], ["BYE", "BYE"], ["LB", "LEG_BYE"]].map(([lbl, type]) =>
        el("button", {
          type: "button", className: "pad-ex", disabled: locked || state.busy, text: lbl,
          onClick: () => openExtrasModal({ type, t: tr, onConfirm: (ex) => performDelivery(ex) })
        })
      ),
      el("button", {
        type: "button", className: "pad-ex", disabled: locked || state.busy, text: "+5P",
        onClick: () => performDelivery({ extraType: "PENALTY", extraRuns: 5 })
      })
    ]),
    el("div", { className: "pad-actions" }, [
      el("button", {
        type: "button", className: "btn btn-ghost btn-sm",
        disabled: m.status === "COMPLETED" || !snap.history?.length,
        onClick: performUndo
      }, [svgIcon("undo", 15), el("span", { text: tr.undo })]),
      el("button", {
        type: "button", className: "btn btn-ghost btn-sm",
        disabled: locked,
        onClick: performSwapStrike
      }, [svgIcon("swap", 15), el("span", { text: tr.swap })]),
      el("button", {
        type: "button", className: "btn btn-ghost btn-sm danger-text",
        disabled: locked,
        onClick: () => promptEndInnings(m, snap)
      }, [svgIcon("flag", 15), el("span", { text: tr.endInn })])
    ])
  ]));

  // Batters Card (tap to retire/replace)
  const batterRow = (b, isStriker) => {
    const sr = b.b > 0 ? ((b.r * 100) / b.b).toFixed(1) : "0.0";
    return el("button", {
      type: "button",
      className: isStriker ? "crease-row striker" : "crease-row",
      onClick: () => {
        if (locked) return;
        openReplaceBatterModal({
          currentName: b.nm, inn, battingSquad,
          onManageSquads: () => promptManageSquads(m, snap),
          onConfirm: async (newName) => {
            const next = decodeSnapshot(m.snapshotJson);
            const nInn = activeInnings(next);
            ensureBatter(nInn, newName);
            if (b.nm === nInn.sn) nInn.sn = newName;
            else nInn.nsn = newName;
            if (nInn.bt.toLowerCase() === m.teamA.toLowerCase()) next.sqA = appendPlayerIfMissing(next.sqA, newName);
            else next.sqB = appendPlayerIfMissing(next.sqB, newName);
            await saveSnapshotPatch(m, next);
          }
        });
      }
    }, [
      el("strong", { className: "text-ellipsis", style: { fontSize: "14px" }, text: `${b.nm}${isStriker ? " *" : ""}` }),
      el("strong", { className: "mono", style: { fontSize: "13px" }, text: `${b.r || 0}(${b.b || 0})` }),
      el("span", { className: "tiny mono muted", text: `${b.f4 || 0}/${b.f6 || 0}` }),
      el("span", { className: "tiny mono muted", text: sr })
    ]);
  };
  const ec = bowler.lb > 0 ? (bowler.r / (bowler.lb / 6)).toFixed(1) : "0.0";
  // Unified Batters + Bowler Card matching Android LiveScoreScreen
  sidePane.appendChild(el("div", { className: "card stack-xs", style: { padding: "14px" } }, [
    el("div", { className: "crease-header" }, [
      el("span", { text: tr.batters.toUpperCase() }),
      el("span", { text: "R(B)" }),
      el("span", { text: "4s/6s" }),
      el("span", { text: "SR" })
    ]),
    batterRow(striker, true),
    batterRow(nonStriker, false),
    el("div", { className: "divider" }),
    el("button", {
      type: "button", className: "crease-row",
      onClick: () => { if (!locked) promptNextBowler(m, snap); }
    }, [
      el("div", { className: "stack-0 min-w-0" }, [
        el("span", { className: "tiny mono accent-text", style: { fontSize: "10px", fontWeight: 700 }, text: tr.bowler.toUpperCase() }),
        el("strong", { className: "text-ellipsis", style: { fontSize: "14.5px" }, text: bowler.nm })
      ]),
      el("strong", { className: "mono", style: { fontSize: "13px" }, text: `${bowler.w || 0}-${bowler.r || 0}` }),
      el("span", { className: "tiny mono muted", text: `${oversText(bowler.lb || 0)} ov` }),
      el("span", { className: "tiny mono gold-text", style: { fontWeight: 700 }, text: ec })
    ])
  ]));

  // Current Over Strip
  sidePane.appendChild(currentOverStrip(inn, tr));

  // Independent Commentary Language selector remains below This Over
  sidePane.appendChild(el("div", { className: "card stack-xs" }, [
    el("span", { className: "field-label", text: tr.commLangLabel }),
    el("div", { className: "chip-scroll" },
      LANGUAGES.map((l) => el("button", {
        type: "button",
        className: state.commLang === l.code ? "chip chip-accent" : "chip",
        text: l.native,
        onClick: () => { state.commLang = l.code; localStorage.setItem("cl_comm_lang", l.code); render(); }
      }))
    )
  ]));

  return root;
}

function renderFeedTab() {
  const tr = t();
  const m = currentMatch();
  if (!m) return renderNoActiveMatch();
  const snap = decodeSnapshot(m.snapshotJson);
  if (!snap) return renderNoActiveMatch();

  const root = el("div", { className: "stack-sm" });
  root.appendChild(el("div", { className: "segmented" }, [
    ["commentary", tr.subCommentary],
    ["scorecard", tr.subScorecard],
    ["analytics", tr.subAnalytics]
  ].map(([k, lbl]) => el("button", {
    type: "button",
    className: state.feedSub === k ? "seg-btn active" : "seg-btn",
    text: lbl,
    onClick: () => { state.feedSub = k; render(); }
  }))));

  if (state.feedSub === "commentary") root.appendChild(renderCommentarySub(m, snap));
  else if (state.feedSub === "scorecard") root.appendChild(renderScorecardSub(m, snap));
  else root.appendChild(renderAnalyticsSub(m, snap));
  return root;
}

function renderCommentarySub(m, snap) {
  const tr = t();
  const wrap = el("div", { className: "stack-sm" });
  const filterChildren = [];
  if (snap.innings2) {
    filterChildren.push(el("div", { className: "seg-3" }, [
      ["ALL", tr.all],
      [1, `${snap.innings1.bc} Inn 1`],
      [2, `${snap.innings2.bc} Inn 2`]
    ].map(([k, lbl]) => el("button", {
      type: "button",
      className: state.commInnings === k ? "seg-opt active" : "seg-opt",
      text: lbl,
      onClick: () => { state.commInnings = k; render(); }
    }))));
    filterChildren.push(el("div", { className: "form-subdivider" }));
  }
  filterChildren.push(el("div", { className: "chip-scroll" }, [
    ["ALL", tr.all], ["WICKETS", tr.fWickets], ["BOUNDARIES", tr.fBoundaries],
    ["MILESTONES", tr.fMilestones], ["EXTRAS", tr.fExtras]
  ].map(([k, lbl]) => el("button", {
    type: "button",
    className: state.commFilter === k ? "chip chip-active" : "chip",
    text: lbl,
    onClick: () => { state.commFilter = k; render(); }
  }))));
  wrap.appendChild(el("div", { className: "card stack-xs", style: { padding: "12px" } }, filterChildren));

  const filtered = state.balls.filter((b) => {
    if (snap.innings2 && state.commInnings !== "ALL" && Number(b.innings || 1) !== Number(state.commInnings)) return false;
    if (state.commFilter === "WICKETS") return b.wicket;
    if (state.commFilter === "BOUNDARIES") return b.runsBat === 4 || b.runsBat === 6;
    if (state.commFilter === "MILESTONES") return Boolean(b.milestoneTag);
    if (state.commFilter === "EXTRAS") return b.extraType && b.extraType !== "NONE";
    return true;
  });

  if (!filtered.length) {
    wrap.appendChild(el("div", { className: "card center-col" }, [el("p", { className: "muted small", text: tr.noDeliveries })]));
    return wrap;
  }

  filtered.forEach((b) => {
    wrap.appendChild(el("div", { className: "comm-card" }, [
      el("div", { className: "comm-over-col" }, [
        ballPill(b.displayLabel),
        el("span", { className: "tiny muted mono", text: `${b.overNumber}.${b.ballInOver}` })
      ]),
      el("div", { className: "comm-body" }, [
        el("div", { className: "row-between", style: { gap: "6px" } }, [
          el("div", { className: "row-gap min-w-0", style: { gap: "5px", flex: "1" } }, [
            snap.innings2 ? el("span", { className: "tag", style: { fontSize: "9px", padding: "1px 5px", flexShrink: 0 }, text: `INN ${b.innings || 1}` }) : null,
            el("span", { className: "tiny muted text-ellipsis", text: `${b.bowlerName} → ${b.batterName}` })
          ]),
          el("strong", { className: "tiny accent-text mono", style: { flexShrink: 0 }, text: `${b.teamScoreAfter}/${b.teamWicketsAfter}` })
        ]),
        b.milestoneTag ? el("span", { className: "tag tag-gold", style: { alignSelf: "flex-start" }, text: b.milestoneTag }) : null,
        el("div", { className: "small", text: expandLegacyDismissals(b.commentary, state.commLang) })
      ]),
      el("div", { className: "comm-actions" }, [
        el("button", {
          type: "button", className: "icon-btn", "aria-label": "Speak commentary",
          onClick: () => speakText(b.commentary, state.commLang)
        }, [svgIcon("speaker", 16)]),
        m.status !== "COMPLETED"
          ? el("button", {
              type: "button", className: "icon-btn comm-edit-btn", "aria-label": "Edit delivery",
              onClick: () => openEditDeliveryModal({
                ball: b, t: tr,
                onSave: (editedInput) => performEditPastDelivery(m, b, editedInput)
              })
            }, [svgIcon("edit", 15)])
          : null
      ])
    ]));
  });
  return wrap;
}

function renderScorecardSub(m, snap) {
  const tr = t();
  const wrap = el("div", { className: "stack-sm" });
  const inn = state.scorecardInnings === 2 && snap.innings2 ? snap.innings2 : snap.innings1;

  if (snap.innings2) {
    wrap.appendChild(el("div", { className: "seg-2" }, [
      el("button", { type: "button", className: state.scorecardInnings === 1 ? "seg-opt active" : "seg-opt", text: `${snap.innings1.bc} ${snap.innings1.r}/${snap.innings1.w}`, onClick: () => { state.scorecardInnings = 1; render(); } }),
      el("button", { type: "button", className: state.scorecardInnings === 2 ? "seg-opt active" : "seg-opt", text: `${snap.innings2.bc} ${snap.innings2.r}/${snap.innings2.w}`, onClick: () => { state.scorecardInnings = 2; render(); } })
    ]));
  }

  wrap.appendChild(el("div", { className: "card stack-xs" }, [
    el("div", { className: "row-between" }, [
      el("strong", { className: "min-w-0 text-ellipsis", text: `${inn.bt} — ${inn.r}/${inn.w} (${oversText(inn.lb)} ov)` }),
      el("button", { type: "button", className: "btn btn-ghost btn-sm", style: { flexShrink: 0 }, text: tr.share, onClick: () => openMatchSummaryShareModal({ match: m, snap, t: tr, showToast }) })
    ]),
    el("span", { className: "tiny muted", text: `${m.venue} • ${snap.pitch}${snap.umpires ? ` • Ump: ${snap.umpires}` : ""} • DRS: ${inn.bc} ${inn.drsb} | ${inn.blc} ${inn.drsw}` })
  ]));

  // Batting Table
  const batRows = inn.bat.filter((b) => (b.b || 0) > 0 || b.out || b.nm === inn.sn || b.nm === inn.nsn);
  wrap.appendChild(el("div", { className: "card table-wrap" }, [
    el("table", { className: "sc-table" }, [
      el("thead", {}, [el("tr", {}, [el("th", { text: tr.batters }), el("th", { text: "R" }), el("th", { text: "B" }), el("th", { text: "4s" }), el("th", { text: "6s" }), el("th", { text: "SR" })])]),
      el("tbody", {}, batRows.map((b) => {
        const sr = b.b > 0 ? ((b.r * 100) / b.b).toFixed(0) : "0";
        return el("tr", {}, [
          el("td", {}, [
            el("div", { style: { fontWeight: 700 }, text: `${b.nm}${!b.out && (b.nm === inn.sn || b.nm === inn.nsn) ? "*" : ""}` }),
            el("div", { className: "tiny muted", text: b.out ? b.dt : "not out" })
          ]),
          el("td", {}, [el("strong", { text: String(b.r || 0) })]),
          el("td", { text: String(b.b || 0) }),
          el("td", { text: String(b.f4 || 0) }),
          el("td", { text: String(b.f6 || 0) }),
          el("td", { text: sr })
        ]);
      }))
    ]),
    el("div", { className: "tiny muted", style: { marginTop: "8px" }, text: `${tr.extras}: ${extrasTotal(inn)} (WD ${inn.wd || 0}, NB ${inn.nb || 0}, B ${inn.by || 0}, LB ${inn.lby || 0}, Pen ${inn.pen || 0})` }),
    (() => {
      const { battingSquad } = getSquadsForInnings(m, snap, inn);
      const batted = new Set(batRows.map((b) => b.nm.toLowerCase()));
      const dnb = (battingSquad || []).filter((n) => !batted.has(n.toLowerCase()));
      return dnb.length
        ? el("div", { className: "tiny muted", style: { marginTop: "6px", paddingTop: "6px", borderTop: "1px solid var(--outline-soft)" }, text: `Did not bat: ${dnb.join(", ")}` })
        : null;
    })()
  ]));

  // Fall of Wickets
  if (inn.fow?.length) {
    wrap.appendChild(el("div", { className: "card stack-xs" }, [
      el("strong", { text: tr.fallOfWickets }),
      el("div", { className: "chip-row" },
        inn.fow.map((f) => el("span", { className: "tag", text: `${f.wn}-${f.s} (${f.bn}, ${f.ov})` }))
      )
    ]));
  }

  // Bowling Table
  wrap.appendChild(el("div", { className: "card table-wrap" }, [
    el("strong", { text: tr.bowling, style: { display: "block", marginBottom: "6px" } }),
    el("table", { className: "sc-table" }, [
      el("thead", {}, [el("tr", {}, [el("th", { text: tr.bowler }), el("th", { text: "O" }), el("th", { text: "M" }), el("th", { text: "R" }), el("th", { text: "W" }), el("th", { text: "EC" })])]),
      el("tbody", {}, inn.bwl.map((bw) => {
        const ec = bw.lb > 0 ? (bw.r / (bw.lb / 6)).toFixed(2) : "0.00";
        return el("tr", {}, [
          el("td", { style: { fontWeight: 700 }, text: bw.nm }),
          el("td", { text: oversText(bw.lb || 0) }),
          el("td", { text: String(bw.m || 0) }),
          el("td", { text: String(bw.r || 0) }),
          el("td", {}, [el("strong", { className: "accent-text", text: String(bw.w || 0) })]),
          el("td", { text: ec })
        ]);
      }))
    ])
  ]));

  return wrap;
}

function renderAnalyticsSub(m, snap) {
  const tr = t();
  const wrap = el("div", { className: "stack-sm" });
  const inn = state.analyticsInnings === 2 && snap.innings2 ? snap.innings2 : snap.innings1;

  if (snap.innings2) {
    wrap.appendChild(el("div", { className: "seg-2" }, [
      el("button", { type: "button", className: state.analyticsInnings === 1 ? "seg-opt active" : "seg-opt", text: `${snap.innings1.bc} Inn 1`, onClick: () => { state.analyticsInnings = 1; render(); } }),
      el("button", { type: "button", className: state.analyticsInnings === 2 ? "seg-opt active" : "seg-opt", text: `${snap.innings2.bc} Inn 2`, onClick: () => { state.analyticsInnings = 2; render(); } })
    ]));
  }

  wrap.appendChild(el("div", { className: "card" }, [
    winProbabilityBar(inn.bc, inn.blc, winProbabilityBatting(m, inn, snap.superOver), tr.winProb)
  ]));

  if (inn.n === 1 && m.totalOvers > 0) {
    const matrix = projectedScoreMatrix(m, inn);
    wrap.appendChild(el("div", { className: "card stack-xs" }, [
      el("strong", { text: tr.projMatrix }),
      el("div", { className: "grid-4" },
        matrix.map(([lbl, val]) => el("div", { className: "kpi-tile" }, [
          el("strong", { text: String(val) }),
          el("span", { text: lbl })
        ]))
      )
    ]));
  }

  wrap.appendChild(el("div", { className: "card stack-xs" }, [
    el("strong", { text: `${tr.wagonWheel} • ${inn.bc}` }),
    wagonWheelChart(inn.shots || [])
  ]));

  wrap.appendChild(el("div", { className: "card stack-xs" }, [
    el("strong", { text: `${tr.partnerships} • ${inn.bc}` }),
    partnershipBarsChart(inn)
  ]));

  wrap.appendChild(el("div", { className: "card stack-xs" }, [
    el("strong", { text: `${tr.manhattan} • ${inn.bc}` }),
    manhattanBarChart(inn.ovs || [], inn.bc)
  ]));

  wrap.appendChild(el("div", { className: "card stack-xs" }, [
    el("strong", { text: tr.worm }),
    wormLineChart(snap.innings1, snap.innings2)
  ]));

  const mvp = computeMvpLeaderboard(m);
  wrap.appendChild(el("div", { className: "card stack-xs" }, [
    el("strong", { text: tr.mvpLeaderboard }),
    mvp.length
      ? el("div", { className: "list-clean" }, mvp.map((p, i) =>
          el("div", { className: "list-row row-between" }, [
            el("div", { className: "row-gap min-w-0", style: { flex: "1" } }, [
              el("span", { className: "rank-badge mono", text: String(i + 1) }),
              el("div", { className: "stack-0 min-w-0" }, [
                el("strong", { className: "small text-ellipsis", text: `${p.name} (${p.teamCode})` }),
                el("span", { className: "tiny muted text-ellipsis", text: p.summary })
              ])
            ]),
            el("span", { className: "tag tag-gold", style: { flexShrink: 0 }, text: `${p.points} pts` })
          ])
        ))
      : el("span", { className: "muted small", text: "Score deliveries to compute MVP leaderboard." })
  ]));

  return wrap;
}

function renderStreamTab() {
  const tr = t();
  const m = currentMatch();
  if (!m) return renderNoActiveMatch();
  const snap = decodeSnapshot(m.snapshotJson);
  if (!snap) return renderNoActiveMatch();
  const inn = activeInnings(snap);
  const sUrl = String(m.streamUrl || "").trim();
  const safeHttps = sUrl.startsWith("https://");

  const root = el("div", { className: "stack-sm" });

  // 16:9 Stream Stage with Stadium Photo Backdrop & Picture-in-Stream Bug
  const stage = el("div", { className: "stream-stage" });
  if (safeHttps) {
    if (!persistentVideoEl || persistentVideoUrl !== sUrl) {
      const vid = document.createElement("video");
      vid.className = "stream-video";
      vid.src = sUrl;
      vid.controls = true;
      vid.playsInline = true;
      vid.autoplay = false;
      vid.setAttribute("playsinline", "");
      vid.setAttribute("webkit-playsinline", "");
      vid.addEventListener("error", () => {
        persistentVideoError = true;
        render();
      });
      vid.addEventListener("loadeddata", () => {
        if (persistentVideoError) {
          persistentVideoError = false;
          render();
        }
      });
      persistentVideoEl = vid;
      persistentVideoUrl = sUrl;
      persistentVideoError = false;
    }
    stage.appendChild(persistentVideoEl);
    if (persistentVideoError) {
      stage.appendChild(el("div", { className: "stream-error-note" }, [
        svgIcon("tv", 32),
        el("strong", { text: "Stream could not load" }),
        el("span", { className: "tiny muted", text: "Check that the URL is a direct HTTPS .mp4 or Safari-compatible .m3u8 stream with CORS enabled." }),
        el("button", { type: "button", className: "btn btn-primary btn-sm", text: tr.changeStream, onClick: () => openStreamUrlModal({
          currentUrl: sUrl, t: tr,
          onSave: async (url) => {
            persistentVideoEl = null; persistentVideoUrl = ""; persistentVideoError = false;
            const uid = state.isGuest ? "guest" : state.user?.uid;
            const res = await updateMatchFields(db, uid, state.isGuest, m.id, { streamUrl: url });
            if (res) state.matches = res;
            render();
          }
        }) })
      ]));
    }
  } else {
    persistentVideoEl = null;
    persistentVideoUrl = "";
    persistentVideoError = false;
    stage.appendChild(el("img", { src: "./images/img_stadium_stream.jpg", alt: "Live cricket stadium broadcast view", className: "stream-bg-img" }));
    stage.appendChild(el("div", { className: "stream-bg-scrim" }));
    stage.appendChild(el("div", { className: "stream-empty" }, [
      svgIcon("tv", 40),
      el("strong", { style: { fontSize: "16px" }, text: tr.watchLive }),
      el("span", { className: "tiny", style: { color: "#C2D4E2" }, text: "Add a direct HTTPS .m3u8 (HLS) or .mp4 stream URL." }),
      el("button", { type: "button", className: "btn btn-primary btn-sm", text: tr.connectStream, onClick: () => openStreamUrlModal({
        currentUrl: sUrl, t: tr,
        onSave: async (url) => {
          const uid = state.isGuest ? "guest" : state.user?.uid;
          const res = await updateMatchFields(db, uid, state.isGuest, m.id, { streamUrl: url });
          if (res) state.matches = res;
          render();
        }
      }) })
    ]));
  }
  stage.appendChild(el("div", { className: "stream-overlay-top" }, [
    livePulseBadge(safeHttps ? "ON AIR • STREAM" : "LIVE • BROADCAST"),
    el("span", { className: "tag", style: { background: "rgba(10,17,22,0.68)", color: "#ECF3F8" }, text: m.format })
  ]));
  stage.appendChild(el("div", { className: "stream-bug", text: `${inn.bc} ${inn.r}/${inn.w} (${oversText(inn.lb)}) • CRR ${runRate(inn.r, inn.lb)}` }));
  root.appendChild(stage);

  // Actions Row (balanced clean grid)
  root.appendChild(el("div", { className: safeHttps ? "stream-actions-grid three" : "stream-actions-grid" }, [
    el("button", {
      type: "button", className: "btn btn-primary btn-sm", text: safeHttps ? tr.changeStream : tr.connectStream,
      onClick: () => openStreamUrlModal({
        currentUrl: sUrl, t: tr,
        onSave: async (url) => {
          persistentVideoEl = null; persistentVideoUrl = ""; persistentVideoError = false;
          const uid = state.isGuest ? "guest" : state.user?.uid;
          const res = await updateMatchFields(db, uid, state.isGuest, m.id, { streamUrl: url });
          if (res) state.matches = res;
          render();
        }
      })
    }),
    safeHttps ? el("button", {
      type: "button", className: "btn btn-ghost btn-sm danger-text", text: tr.stop,
      onClick: async () => {
        persistentVideoEl = null; persistentVideoUrl = ""; persistentVideoError = false;
        const uid = state.isGuest ? "guest" : state.user?.uid;
        const res = await updateMatchFields(db, uid, state.isGuest, m.id, { streamUrl: "" });
        if (res) state.matches = res;
        render();
      }
    }) : null,
    el("button", { type: "button", className: "btn btn-ghost btn-sm", text: tr.sharePoster, onClick: () => openMatchSummaryShareModal({ match: m, snap, t: tr, showToast }) })
  ]));

  // Live Audio Commentary Card (separated cleanly)
  root.appendChild(el("div", { className: "card stack-sm" }, [
    el("div", { className: "toggle-row", style: { borderBottom: 0, padding: 0 } }, [
      el("div", { className: "stack-0" }, [
        el("strong", { text: tr.liveAudio }),
        el("span", { className: "tiny muted", text: tr.audioSub })
      ]),
      el("input", {
        type: "checkbox", className: "switch", checked: state.voiceEnabled,
        onChange: (e) => {
          state.voiceEnabled = e.target.checked;
          localStorage.setItem("cl_voice", state.voiceEnabled ? "1" : "0");
          if (!state.voiceEnabled) window.speechSynthesis?.cancel?.();
          render();
        }
      })
    ]),
    el("div", { className: "form-subdivider" }),
    el("div", { className: "stack-xs" }, [
      el("span", { className: "field-label", text: tr.commLangLabel }),
      el("div", { className: "chip-row" },
        LANGUAGES.map((l) => el("button", {
          type: "button",
          className: state.commLang === l.code ? "chip chip-active" : "chip",
          text: l.native,
          onClick: () => { state.commLang = l.code; localStorage.setItem("cl_comm_lang", l.code); render(); }
        }))
      )
    ])
  ]));

  // Broadcast Radar Card
  const striker = inn.bat.find((b) => b.nm === inn.sn) || { nm: inn.sn, r: 0, b: 0 };
  const bowler = inn.bwl.find((bw) => bw.nm === inn.cbn) || { nm: inn.cbn, w: 0, r: 0, lb: 0 };
  root.appendChild(el("div", { className: "card stack-sm" }, [
    el("strong", { text: tr.broadcastRadar }),
    winProbabilityBar(inn.bc, inn.blc, winProbabilityBatting(m, inn, snap.superOver), tr.winProb),
    el("div", { className: "grid-2" }, [
      el("div", { className: "kpi-tile min-w-0" }, [el("strong", { text: `${striker.r}(${striker.b})` }), el("span", { className: "text-ellipsis", text: `${tr.striker}: ${striker.nm}` })]),
      el("div", { className: "kpi-tile min-w-0" }, [el("strong", { text: `${bowler.w}/${bowler.r}` }), el("span", { className: "text-ellipsis", text: `${tr.bowler}: ${bowler.nm}` })])
    ]),
    el("span", { className: "tiny muted", text: `${m.venue} • ${snap.pitch} • DRS: ${inn.bc} ${inn.drsb} | ${inn.blc} ${inn.drsw}` })
  ]));

  root.appendChild(currentOverStrip(inn, tr));

  // Key Highlights Ticker
  const highlights = state.balls.filter((b) => b.wicket || b.runsBat === 4 || b.runsBat === 6 || Boolean(b.milestoneTag)).slice(0, 12);
  root.appendChild(el("div", { className: "card stack-xs" }, [
    el("strong", { text: tr.keyMoments }),
    highlights.length
      ? el("div", { className: "list-clean" }, highlights.map((h) =>
          el("div", { className: "list-row row-gap" }, [
            ballPill(h.displayLabel),
            el("div", { className: "stack-0 min-w-0", style: { flex: "1" } }, [
              el("strong", { className: "tiny mono", text: `${h.overNumber}.${h.ballInOver} • ${h.teamScoreAfter}/${h.teamWicketsAfter}` }),
              el("span", { className: "tiny muted", text: expandLegacyDismissals(h.commentary, state.commLang) })
            ])
          ])
        ))
      : el("span", { className: "muted small", text: tr.keyMomentsEmpty })
  ]));

  return root;
}

function renderProfileTab() {
  const tr = t();
  const p = state.profile || defaultProfile();
  const batAvg = p.careerOuts > 0 ? (p.careerRuns / p.careerOuts).toFixed(1) : "—";
  const sr = p.careerBallsFaced > 0 ? ((p.careerRuns * 100) / p.careerBallsFaced).toFixed(1) : "0.0";
  const econ = p.careerBallsBowled > 0 ? (p.careerRunsConceded / (p.careerBallsBowled / 6)).toFixed(2) : "0.00";
  const bowlAvg = p.careerWickets > 0 ? (p.careerRunsConceded / p.careerWickets).toFixed(1) : "—";
  const badges = computeCareerBadges(p);
  const initials = (p.displayName || "CL").split(/\s+/).map((w) => w[0]).join("").slice(0, 2).toUpperCase();

  const root = el("div", { className: "stack-sm" });

  // Profile Hero Banner — exact Android img_profile_banner.jpg backdrop
  root.appendChild(el("div", { className: "photo-hero", style: { minHeight: "178px" } }, [
    el("img", { src: "./images/img_profile_banner.jpg", alt: "Cricket player analytics banner", className: "photo-hero-img" }),
    el("div", { className: "photo-hero-scrim profile" }),
    el("div", { className: "photo-hero-content", style: { gap: "12px" } }, [
      el("div", { className: "row-gap" }, [
        el("div", { className: "avatar-circle", text: initials }),
        el("div", { className: "stack-xs", style: { flex: "1", gap: "3px" } }, [
          el("h2", { className: "photo-hero-title", style: { fontSize: "27px" }, text: p.displayName || "Cricket Player" }),
          el("span", { className: "tiny accent-text", style: { fontWeight: 700 }, text: `${p.playerRole} • ${p.battingStyle}${p.favoriteTeam ? ` • ${p.favoriteTeam}` : ""}` }),
          el("span", { className: state.isGuest ? "tag tag-gold" : "tag tag-primary", style: { alignSelf: "flex-start" }, text: state.isGuest ? tr.localGuestLabel : tr.cloudSynced })
        ])
      ]),
      el("div", { className: "profile-actions-grid" }, [
        el("button", { type: "button", className: "btn btn-primary btn-sm", text: tr.editProfile, onClick: () => openEditProfileModal({
          profile: p, t: tr,
          onSave: async (next) => {
            const uid = state.isGuest ? "guest" : state.user?.uid;
            const saved = await updateProfileFields(db, uid, state.isGuest, next);
            state.profile = saved;
            showToast("Profile updated");
            render();
          }
        }) }),
        el("button", { type: "button", className: "btn btn-ghost btn-sm hero-ghost-btn", text: tr.logStats, onClick: () => openLogStatModal({
          t: tr,
          onSave: async (entry) => {
            const uid = state.isGuest ? "guest" : state.user?.uid;
            const saved = await logPersonalStat(db, uid, state.isGuest, p, entry);
            state.profile = saved;
            showToast("Stats logged!");
            render();
          }
        }) }),
        el("button", { type: "button", className: "btn btn-ghost btn-sm hero-ghost-btn", text: tr.share, onClick: async () => {
          const r = await shareCareerCard(p);
          showToast(r === "copied" ? "Career card copied" : "Shared");
        } }),
        el("button", { type: "button", className: "btn btn-ghost btn-sm hero-danger-btn", text: state.isGuest ? tr.exitGuest : tr.signOut, onClick: handleSignOutOrExitGuest })
      ])
    ])
  ]));

  // Guest Google Sign-In Upgrade Card
  if (state.isGuest) {
    root.appendChild(el("div", { className: "card stack-xs" }, [
      el("strong", { text: tr.guestBannerTitle }),
      el("p", { className: "tiny muted", style: { margin: 0 }, text: tr.guestBannerSub }),
      el("button", { type: "button", className: "btn btn-google btn-full", onClick: handleGoogleSignIn }, [
        googleIcon(18),
        el("span", { text: tr.signInGoogle })
      ])
    ]));
  }

  // Career KPI Grid (12 tiles)
  const kpis = [
    [tr.matches, p.matchesPlayed || 0], [tr.runs, p.careerRuns || 0], [tr.best, p.highestScore || 0],
    [tr.batAvg, batAvg], [tr.sr, sr], ["50s/100s", `${p.fifties || 0}/${p.hundreds || 0}`],
    ["4s/6s", `${p.careerFours || 0}/${p.careerSixes || 0}`], [tr.wickets, p.careerWickets || 0], [tr.econ, econ],
    [tr.fiveWkt, p.fiveWicketHauls || 0], [tr.overs, oversText(p.careerBallsBowled || 0)], [tr.bowlAvg, bowlAvg]
  ];
  root.appendChild(el("div", { className: "card stack-xs" }, [
    el("strong", { text: tr.careerStats }),
    el("div", { className: "kpi-grid" }, kpis.map(([lbl, val]) =>
      el("div", { className: "kpi-tile" }, [el("strong", { text: String(val) }), el("span", { text: lbl })])
    ))
  ]));

  // Career Badges (8 badges)
  root.appendChild(el("div", { className: "card stack-xs" }, [
    el("div", { className: "row-between" }, [
      el("strong", { text: tr.careerBadges }),
      el("span", { className: "tag tag-primary tag-pill", text: `${badges.filter((b) => b.unlocked).length}/${badges.length} ${tr.unlocked}` })
    ]),
    el("div", { className: "badge-grid" }, badges.map((b) =>
      el("div", { className: b.unlocked ? "badge-tile unlocked" : "badge-tile" }, [
        el("span", { className: "badge-icon" }, [svgIcon("trophy", 18)]),
        el("div", { className: "stack-0 min-w-0" }, [
          el("strong", { className: "tiny text-ellipsis", text: b.title }),
          el("span", { className: "tiny muted", text: b.subtitle })
        ])
      ])
    ))
  ]));

  // Separate App Language & Commentary Language
  root.appendChild(el("div", { className: "card stack-sm" }, [
    el("strong", { text: tr.langSettings }),
    el("div", { className: "stack-xs" }, [
      el("span", { className: "field-label", text: tr.appLangLabel }),
      el("div", { className: "grid-2" }, LANGUAGES.map((l) => el("button", {
        type: "button",
        className: state.appLang === l.code ? "chip chip-active chip-fill" : "chip chip-fill",
        text: l.native,
        onClick: () => { state.appLang = l.code; localStorage.setItem("cl_app_lang", l.code); applyThemeAndDir(); render(); }
      })))
    ]),
    el("div", { className: "form-subdivider" }),
    el("div", { className: "stack-xs" }, [
      el("span", { className: "field-label", text: tr.commLangLabel }),
      el("span", { className: "tiny muted", text: tr.commLangSub }),
      el("div", { className: "grid-2" }, LANGUAGES.map((l) => el("button", {
        type: "button",
        className: state.commLang === l.code ? "chip chip-active chip-fill" : "chip chip-fill",
        text: l.native,
        onClick: () => { state.commLang = l.code; localStorage.setItem("cl_comm_lang", l.code); render(); }
      })))
    ])
  ]));

  // Display Theme (clean segmented bar)
  root.appendChild(el("div", { className: "card stack-xs" }, [
    el("strong", { text: tr.displayTheme }),
    el("div", { className: "seg-3" }, [
      ["dark", tr.dark], ["light", tr.light], ["system", tr.system]
    ].map(([mode, lbl]) => el("button", {
      type: "button",
      className: state.themeMode === mode ? "seg-opt active" : "seg-opt",
      text: lbl,
      onClick: () => { state.themeMode = mode; localStorage.setItem("cl_theme", mode); applyThemeAndDir(); render(); }
    })))
  ]));

  // Notifications & Alert Preferences
  const toggleRow = (lbl, key, lsKey) => el("div", { className: "toggle-row" }, [
    el("span", { className: "small", text: lbl }),
    el("input", {
      type: "checkbox", className: "switch", checked: state[key],
      onChange: (e) => { state[key] = e.target.checked; localStorage.setItem(lsKey, e.target.checked ? "1" : "0"); }
    })
  ]);
  root.appendChild(el("div", { className: "card stack-xs" }, [
    el("div", { className: "row-between" }, [
      el("strong", { text: tr.alertsNotifs }),
      el("button", {
        type: "button", className: "btn btn-ghost btn-sm", text: tr.testAlert,
        onClick: async () => {
          if (typeof Notification !== "undefined" && Notification.permission === "default") {
            try { await Notification.requestPermission(); } catch (_) {}
          }
          showBannerAlert("WICKET • CreaseLive Test", "Milestone & wicket alerts are active!", true);
          speakText(state.commLang === "bn" ? "দারুণ উইকেট! অ্যালার্ট সঠিকভাবে কাজ করছে।" : "Great wicket! Alerts are working.", state.commLang);
        }
      })
    ]),
    toggleRow(tr.notifyW, "notifyWickets", "cl_nw"),
    toggleRow(tr.notifyM, "notifyMilestones", "cl_nm"),
    toggleRow(tr.notifyB, "notifyBoundaries", "cl_nb"),
    toggleRow(tr.notifyO, "notifyOvers", "cl_no"),
    toggleRow(tr.haptics, "hapticsEnabled", "cl_hap")
  ]));

  // Offline Backup & Restore (Portable JSON compatible with Android CreaseLive)
  root.appendChild(el("div", { className: "card stack-xs" }, [
    el("strong", { text: "Offline Backup & Restore" }),
    el("span", { className: "tiny muted", text: "Export all matches, ball logs, and profile stats as portable JSON — works between iPhone & Android." }),
    el("div", { className: "quick-tools-row", style: { marginTop: "6px" } }, [
      el("button", {
        type: "button", className: "btn btn-tonal btn-sm",
        onClick: handleExportBackup
      }, [svgIcon("cloud", 15), el("span", { text: "Export JSON" })]),
      el("button", {
        type: "button", className: "btn btn-ghost btn-sm",
        onClick: handleImportBackupClick
      }, [svgIcon("edit", 15), el("span", { text: "Restore JSON" })])
    ])
  ]));

  // Resources & Guide
  root.appendChild(el("div", { className: "card stack-sm" }, [
    el("button", { type: "button", className: "btn btn-tonal btn-full", onClick: () => openRulesModal(tr) }, [
      svgIcon("book", 18),
      el("span", { text: tr.viewRules })
    ]),
    el("div", { className: "form-subdivider" }),
    el("div", { className: "stack-0" }, [
      el("strong", { className: "small", text: tr.installTitle }),
      el("p", { className: "tiny muted", style: { margin: 0 }, text: tr.installBody }),
      el("span", {
        className: "tiny muted mono",
        style: { marginTop: "6px", opacity: "0.75" },
        text: `CreaseLive Web v28 • ${isStandaloneIos() ? "Standalone" : "Browser"}`
      })
    ])
  ]));

  return root;
}

let pendingSnapshotRender = false;
const isEditableEl = (el) => {
  if (!el || !el.tagName) return false;
  if (el.tagName === "TEXTAREA") return true;
  if (el.tagName !== "INPUT") return false;
  const tp = (el.type || "text").toLowerCase();
  return !["checkbox", "radio", "color", "file", "button", "submit", "reset", "range", "hidden"].includes(tp);
};
const isModalVisible = () => {
  const mr = document.getElementById("modal-root");
  return Boolean(mr && !mr.classList.contains("hidden") && mr.firstChild);
};

function flushPendingSnapshotRender() {
  if (!pendingSnapshotRender) return;
  if (isEditableEl(document.activeElement) || isModalVisible()) return;
  pendingSnapshotRender = false;
  render();
}

function render(opts = null) {
  if (opts?.fromSnapshot && (isEditableEl(document.activeElement) || isModalVisible())) {
    pendingSnapshotRender = true;
    return;
  }
  pendingSnapshotRender = false;
  applyThemeAndDir();
  const root = document.getElementById("app");
  if (!root) return;
  const activeEl = document.activeElement;
  const restoreSearch = activeEl?.getAttribute?.("data-search-input") === "1";
  const selStart = restoreSearch ? activeEl.selectionStart : null;
  const selEnd = restoreSearch ? activeEl.selectionEnd : null;
  const prevScrollY = window.scrollY;
  while (root.firstChild) root.removeChild(root.firstChild);

  if (!state.authReady) {
    root.appendChild(el("div", { className: "loading-screen" }, [
      el("img", { src: "./icons/icon-192.png", alt: "CreaseLive", className: "loading-logo" }),
      el("div", { className: "loading-title", text: "CreaseLive" })
    ]));
    return;
  }

  if (!state.user && !state.isGuest) {
    root.appendChild(renderAuthScreen());
    return;
  }

  const tr = t();
  const m = currentMatch();

  const topbar = el("header", { className: "topbar" }, [
    el("div", { className: "brand-row min-w-0" }, [
      el("img", { src: "./icons/icon-192.png", alt: "CreaseLive", className: "brand-icon" }),
      el("div", { className: "stack-0 min-w-0" }, [
        el("span", { className: "brand-name", text: "CreaseLive" }),
        m ? el("span", { className: "tiny muted text-ellipsis", text: m.title }) : null
      ])
    ]),
    el("div", { className: "topbar-actions" }, [
      state.isGuest
        ? el("button", {
            type: "button",
            className: "tag tag-gold tag-btn",
            "aria-label": "Account and sign in",
            onClick: handleSignOutOrExitGuest,
            text: "GUEST"
          })
        : el("span", { className: "tag tag-primary", text: "SYNC" }),
      el("button", { type: "button", className: "icon-btn", "aria-label": tr.newMatch, onClick: () => openNewMatchModal({ t: tr, onCreate: performCreateMatch }) }, [svgIcon("plus", 18)])
    ])
  ]);

  let view;
  if (state.tab === "matches") view = renderMatchesTab();
  else if (state.tab === "score") view = renderScoreTab();
  else if (state.tab === "feed") view = renderFeedTab();
  else if (state.tab === "stream") view = renderStreamTab();
  else view = renderProfileTab();

  const navItems = [
    ["matches", "matches", tr.tabMatches],
    ["score", "score", tr.tabScore],
    ["feed", "feed", tr.tabFeed],
    ["stream", "stream", tr.tabStream],
    ["profile", "profile", tr.tabProfile]
  ];
  const nav = el("nav", { className: "bottom-nav", "aria-label": "Main navigation" },
    navItems.map(([key, icon, lbl]) => el("button", {
      type: "button",
      className: state.tab === key ? "nav-item active" : "nav-item",
      onClick: () => { state.tab = key; render(); window.scrollTo({ top: 0, behavior: "instant" }); }
    }, [
      el("span", { className: "nav-pill" }, [svgIcon(icon, 22, { active: state.tab === key })]),
      el("span", { className: "nav-label", text: lbl })
    ]))
  );

  const mainCol = el("div", { style: { flex: "1", display: "flex", flexDirection: "column", minWidth: "0" } }, [
    topbar,
    el("main", { className: "content-scroll" }, [view])
  ]);

  root.appendChild(el("div", { className: "app-main-layout" }, [mainCol, nav]));

  if (restoreSearch) {
    const nextSearch = root.querySelector('[data-search-input="1"]');
    if (nextSearch) {
      nextSearch.focus();
      try { if (selStart !== null && selEnd !== null) nextSearch.setSelectionRange(selStart, selEnd); } catch (_) {}
    }
  }
  if (prevScrollY > 0 && Math.abs(window.scrollY - prevScrollY) > 4) {
    window.scrollTo({ top: prevScrollY, behavior: "instant" });
  }
}

// ---------- Boot ----------
getRedirectResult(auth).catch((err) => {
  if (err && err.code && err.code !== "auth/null-user") {
    showToast(friendlyAuthError(err));
  }
});
onAuthStateChanged(auth, async (user) => {
  state.authReady = true;
  if (user) {
    state.user = user;
    state.isGuest = false;
    setGuestSaved(false);
    try { await ensureCloudProfile(db, user); } catch (_) {}

    if (hasGuestData() && state.syncOfferedForUid !== user.uid) {
      state.syncOfferedForUid = user.uid;
      const count = loadGuestMatches().length;
      openGuestSyncOfferModal({
        t: t(),
        guestMatchCount: count,
        onSync: async () => {
          try {
            showToast("Syncing guest data…");
            const n = await importGuestDataToCloud(db, user);
            showToast(`Synced ${n} match${n === 1 ? "" : "es"} to cloud!`);
          } catch (err) {
            showToast(err.message || "Sync failed");
          }
        },
        onSkip: () => {}
      });
    }
    startDataSubscriptions();
  } else {
    state.user = null;
    if (isGuestSaved()) {
      state.isGuest = true;
      startDataSubscriptions();
    } else {
      state.isGuest = false;
      stopSubscriptions();
    }
  }
  render();
});

// Service Worker registration
if ("serviceWorker" in navigator) {
  window.addEventListener("load", () => {
    navigator.serviceWorker.register("./sw.js").catch(() => {});
  });
}

// Preload voices on iOS Safari
if ("speechSynthesis" in window) {
  window.speechSynthesis.getVoices();
  window.speechSynthesis.onvoiceschanged = () => window.speechSynthesis.getVoices();
}

// ---------- iOS Home Screen Standalone PWA Keyboard & Viewport Safeguards ----------
(function setupIosKeyboardSupport() {
  const isIosStandalone =
    window.navigator.standalone === true ||
    (/iP(hone|od|ad)/.test(navigator.userAgent) && window.matchMedia?.("(display-mode: standalone)").matches);

  const syncViewportHeight = () => {
    const vvH = window.visualViewport?.height || window.innerHeight;
    if (vvH > 0) {
      document.documentElement.style.setProperty("--vv-height", `${Math.round(vvH)}px`);
    }
  };
  syncViewportHeight();
  window.visualViewport?.addEventListener("resize", syncViewportHeight);
  window.addEventListener("resize", syncViewportHeight);
  window.addEventListener("orientationchange", () => setTimeout(syncViewportHeight, 120));

  const setFocusClass = (node, active) => {
    if (!isEditableEl(node)) return;
    node.classList.toggle("input-focused", active);
    const searchBox = node.closest?.(".search-box");
    if (searchBox) searchBox.classList.toggle("input-focused", active);
  };

  document.addEventListener("focusin", (e) => {
    setFocusClass(e.target, true);
  });

  // Flush any deferred Firestore snapshot re-render once user finishes typing or closes a modal
  window.addEventListener("creaslive:modal-closed", () => {
    setTimeout(flushPendingSnapshotRender, 40);
  });
  document.addEventListener("focusout", (e) => {
    setFocusClass(e.target, false);
    setTimeout(() => {
      flushPendingSnapshotRender();
      // Reset stuck visualViewport offset on iOS standalone after keyboard dismissal
      if (isIosStandalone && isEditableEl(e.target) && !isEditableEl(document.activeElement)) {
        syncViewportHeight();
        if (!isModalVisible()) {
          window.scrollTo(0, 0);
        }
      }
    }, 120);
  });

  // Synchronous user-gesture focus assist for iOS standalone mode (no setTimeout, no preventDefault)
  if (isIosStandalone) {
    let downX = 0;
    let downY = 0;
    let downTarget = null;
    document.addEventListener("pointerdown", (e) => {
      downX = e.clientX;
      downY = e.clientY;
      downTarget = e.target;
    }, { passive: true });
    document.addEventListener("pointerup", (e) => {
      const moved = Math.hypot(e.clientX - downX, e.clientY - downY);
      if (moved > 10) return;
      const raw = downTarget || e.target;
      downTarget = null;
      const target = isEditableEl(raw) ? raw : raw?.closest?.(".search-box")?.querySelector?.("input");
      if (!target || !isEditableEl(target)) return;
      if (document.activeElement !== target) {
        target.focus();
      }
    }, { passive: true });
  }

  // On iOS standalone mode, returning from background can keep a ghost blinking caret with no keyboard.
  // Blurring on resume lets the next tap cleanly summon the software keyboard.
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "visible" && isIosStandalone && isEditableEl(document.activeElement)) {
      document.activeElement.blur();
      setTimeout(syncViewportHeight, 100);
    }
  });
})();

