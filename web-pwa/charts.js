// Shared safe DOM helper, reusable scoreboard widgets, Canvas charts, and PNG Summary Poster generator.
import { SHOT_ZONES } from "./i18n.js";
import { oversText, runRate, computeMvpLeaderboard, formatPlayerShareCard } from "./engine.js";

export function el(tag, attrs = {}, children = []) {
  const node = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs || {})) {
    if (v === null || v === undefined || v === false) continue;
    if (k === "className") node.className = String(v);
    else if (k === "text") node.textContent = String(v);
    else if (k === "html") continue; // safety: never inject raw HTML
    else if (k.startsWith("on") && typeof v === "function") {
      node.addEventListener(k.slice(2).toLowerCase(), v);
    } else if (k === "style" && typeof v === "object") {
      Object.assign(node.style, v);
    } else if (k === "checked") {
      node.checked = Boolean(v);
    } else if (k === "disabled") {
      node.disabled = Boolean(v);
    } else if (k === "value") {
      node.value = String(v);
    } else {
      node.setAttribute(k, v === true ? "" : String(v));
    }
  }
  const list = Array.isArray(children) ? children : [children];
  for (const child of list) {
    if (child === null || child === undefined || child === false) continue;
    node.appendChild(typeof child === "string" || typeof child === "number" ? document.createTextNode(String(child)) : child);
  }
  return node;
}

export function svgIcon(name, size = 18) {
  const ns = "http://www.w3.org/2000/svg";
  const svg = document.createElementNS(ns, "svg");
  svg.setAttribute("viewBox", "0 0 24 24");
  svg.setAttribute("width", String(size));
  svg.setAttribute("height", String(size));
  svg.setAttribute("fill", "none");
  svg.setAttribute("stroke", "currentColor");
  svg.setAttribute("stroke-width", "2");
  svg.setAttribute("stroke-linecap", "round");
  svg.setAttribute("stroke-linejoin", "round");
  svg.setAttribute("aria-hidden", "true");
  const paths = {
    matches: ["M4 6h16", "M4 12h16", "M4 18h10"],
    score: ["M3 12h3l3-8 4 16 3-8h5"],
    feed: ["M4 5h16v11H7l-3 3V5z"],
    stream: ["M4 6h16v12H4z", "M10 9.5l5 2.5-5 2.5v-5z"],
    profile: ["M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8z", "M4 20a8 8 0 0 1 16 0"],
    share: ["M4 12v7a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-7", "M16 6l-4-4-4 4", "M12 2v13"],
    trash: ["M3 6h18", "M8 6V4h8v2", "M6 6l1 14h10l1-14"],
    speaker: ["M11 5L6 9H2v6h4l5 4V5z", "M15.5 8.5a5 5 0 0 1 0 7", "M19 5a9.5 9.5 0 0 1 0 14"],
    muted: ["M11 5L6 9H2v6h4l5 4V5z", "M22 9l-6 6", "M16 9l6 6"],
    search: ["M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16z", "M21 21l-4.35-4.35"],
    swap: ["M7 16V4m0 0L3 8m4-4l4 4", "M17 8v12m0 0l4-4m-4 4l-4-4"],
    undo: ["M9 14L4 9l5-5", "M20 20v-7a4 4 0 0 0-4-4H4"],
    plus: ["M12 5v14", "M5 12h14"],
    check: ["M5 13l4 4L19 7"],
    edit: ["M12 20h9", "M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z"],
    users: ["M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2", "M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8z", "M23 21v-2a4 4 0 0 0-3-3.87", "M16 3.13a4 4 0 0 1 0 7.75"],
    trophy: ["M8 21h8", "M12 17v4", "M7 4h10v6a5 5 0 0 1-10 0V4z", "M5 6H3v2a3 3 0 0 0 3 3", "M19 6h2v2a3 3 0 0 1-3 3"],
    bell: ["M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9", "M13.73 21a2 2 0 0 1-3.46 0"],
    book: ["M4 19.5A2.5 2.5 0 0 1 6.5 17H20", "M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"],
    close: ["M18 6L6 18", "M6 6l12 12"],
    tv: ["M2 7h20v12H2z", "M8 21h8", "M12 19v2"],
    cloud: ["M18 10h-1.26A8 8 0 1 0 9 20h9a5 5 0 0 0 0-10z"],
    radar: ["M12 12m-9 0a9 9 0 1 0 18 0a9 9 0 1 0 -18 0", "M12 12m-5 0a5 5 0 1 0 10 0a5 5 0 1 0 -10 0", "M12 12l4-4"],
    flag: ["M4 22V4h14l-2 5 2 5H4"],
    stadium: ["M3 10c0-2.5 4-4.5 9-4.5s9 2 9 4.5v6c0 2.5-4 4.5-9 4.5s-9-2-9-4.5v-6z", "M3 10c0 2.5 4 4.5 9 4.5s9-2 9-4.5"],
    play: ["M6 4l14 8-14 8V4z"],
    bolt: ["M13 2L3 14h9l-1 8 10-12h-9l1-8z"]
  };
  for (const d of paths[name] || paths.matches) {
    const p = document.createElementNS(ns, "path");
    p.setAttribute("d", d);
    svg.appendChild(p);
  }
  return svg;
}

export function livePulseBadge(label = "LIVE", emerald = false) {
  return el("span", { className: emerald ? "live-badge emerald" : "live-badge" }, [
    el("span", { className: "live-dot" }),
    el("span", { text: label })
  ]);
}

export function ballPillClass(label) {
  const u = String(label || "").toUpperCase();
  if (u.includes("W") && !u.includes("WD")) return "pill pill-w";
  if (u === "WD+W" || u === "NB+W") return "pill pill-w";
  if (u === "6") return "pill pill-6";
  if (u === "4") return "pill pill-4";
  if (u.includes("WD") || u.includes("NB") || u.includes("B") || u.includes("LB") || u.includes("P")) return "pill pill-ex";
  if (u === "0") return "pill pill-0";
  return "pill pill-run";
}

export function ballPill(label) {
  return el("span", { className: ballPillClass(label), text: String(label || "0") });
}

export function currentOverStrip(inn, t) {
  const items = inn?.col || [];
  return el("div", { className: "card over-strip-card" }, [
    el("div", { className: "row-between", style: { marginBottom: "8px" } }, [
      el("div", { className: "row-gap" }, [
        el("strong", { text: `${t.thisOver} (${Math.floor((inn?.lb || 0) / 6) + 1})` }),
        el("span", { className: "muted tiny", text: `${inn?.cot ?? inn?.cor ?? 0} ${t.runsWord}` })
      ]),
      el("span", { className: "tiny muted", text: inn?.cbn || "" })
    ]),
    el("div", { className: "over-pills" },
      items.length
        ? items.map((lbl) => ballPill(lbl))
        : [el("span", { className: "muted small", text: t.readyFirstBall })]
    )
  ]);
}

export function winProbabilityBar(batCode, bowlCode, batProb, label = "Win Probability") {
  const clamped = Math.max(0.02, Math.min(0.98, Number(batProb ?? 0.5)));
  const batPct = Math.round(clamped * 100);
  const bowlPct = 100 - batPct;
  return el("div", { className: "winprob" }, [
    el("div", { className: "row-between tiny" }, [
      el("span", { className: "wp-bat", text: `${batCode} ${batPct}%` }),
      el("span", { className: "muted", text: label }),
      el("span", { className: "wp-bowl", text: `${bowlPct}% ${bowlCode}` })
    ]),
    el("div", { className: "wp-track" }, [
      el("div", { className: "wp-fill-bat", style: { width: `${batPct}%` } }),
      el("div", { className: "wp-fill-bowl", style: { width: `${bowlPct}%` } })
    ])
  ]);
}

function getThemeColors() {
  const cs = getComputedStyle(document.documentElement);
  return {
    bg: cs.getPropertyValue("--bg").trim() || "#0A1116",
    surface: cs.getPropertyValue("--surface").trim() || "#111B22",
    surface2: cs.getPropertyValue("--surface-high").trim() || "#21313D",
    text: cs.getPropertyValue("--text").trim() || "#ECF3F8",
    muted: cs.getPropertyValue("--muted").trim() || "#94A9B9",
    border: cs.getPropertyValue("--outline-soft").trim() || "#1F2F3B",
    primary: cs.getPropertyValue("--primary").trim() || "#10B981",
    blue: "#06B6D4",
    gold: "#F59E0B",
    red: "#EF4444",
    purple: "#F59E0B"
  };
}

function setupCanvas(canvas, cssW, cssH) {
  const dpr = Math.min(window.devicePixelRatio || 1, 2);
  canvas.width = Math.round(cssW * dpr);
  canvas.height = Math.round(cssH * dpr);
  canvas.style.width = `${cssW}px`;
  canvas.style.height = `${cssH}px`;
  const ctx = canvas.getContext("2d");
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  return ctx;
}

export function wagonWheelChart(shots = []) {
  const wrap = el("div", { className: "chart-wrap wagon-wrap" });
  const canvas = document.createElement("canvas");
  canvas.className = "chart-canvas";
  wrap.appendChild(canvas);

  const legend = el("div", { className: "chart-legend" }, [
    el("span", { className: "legend-item" }, [el("i", { style: { background: "#F59E0B" } }), el("span", { text: "6s" })]),
    el("span", { className: "legend-item" }, [el("i", { style: { background: "#06B6D4" } }), el("span", { text: "4s" })]),
    el("span", { className: "legend-item" }, [el("i", { style: { background: "#10B981" } }), el("span", { text: "1–3s" })]),
    el("span", { className: "muted tiny", text: `${shots.length} tracked shots` })
  ]);
  wrap.appendChild(legend);

  requestAnimationFrame(() => {
    const size = Math.min(280, Math.max(220, (wrap.clientWidth || 260) - 16));
    const ctx = setupCanvas(canvas, size, size);
    const colors = getThemeColors();
    const cx = size / 2;
    const cy = size / 2;
    const r = size * 0.44;

    // Outfield grass oval
    const grad = ctx.createRadialGradient(cx, cy, r * 0.1, cx, cy, r);
    grad.addColorStop(0, "rgba(24,208,154,0.20)");
    grad.addColorStop(1, "rgba(8,38,30,0.88)");
    ctx.beginPath();
    ctx.arc(cx, cy, r, 0, Math.PI * 2);
    ctx.fillStyle = grad;
    ctx.fill();
    ctx.strokeStyle = "rgba(255,255,255,0.24)";
    ctx.lineWidth = 2;
    ctx.stroke();

    // 30-yard dotted circle
    ctx.save();
    ctx.setLineDash([5, 5]);
    ctx.beginPath();
    ctx.arc(cx, cy, r * 0.52, 0, Math.PI * 2);
    ctx.strokeStyle = "rgba(255,255,255,0.3)";
    ctx.lineWidth = 1.2;
    ctx.stroke();
    ctx.restore();

    // Pitch strip
    ctx.fillStyle = "#C9B38C";
    ctx.fillRect(cx - 5, cy - 16, 10, 32);

    // Zone labels
    ctx.font = "600 9px -apple-system, BlinkMacSystemFont, sans-serif";
    ctx.fillStyle = "rgba(255,255,255,0.58)";
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";
    for (const z of SHOT_ZONES) {
      const rad = (z.angleDeg - 90) * (Math.PI / 180);
      const lx = cx + Math.cos(rad) * (r * 0.87);
      const ly = cy + Math.sin(rad) * (r * 0.87);
      ctx.fillText(z.shortLabel, lx, ly);
    }

    // Shot rays
    const zoneMap = new Map(SHOT_ZONES.map((z) => [z.id, z]));
    shots.forEach((s, idx) => {
      const z = zoneMap.get(s.z);
      if (!z) return;
      const spread = ((idx % 5) - 2) * 4.5;
      const rad = (z.angleDeg + spread - 90) * (Math.PI / 180);
      const runs = Number(s.r || 1);
      const dist = runs >= 6 ? r * 0.99 : runs === 4 ? r * 0.94 : r * (0.35 + Math.min(3, runs) * 0.14);
      const ex = cx + Math.cos(rad) * dist;
      const ey = cy + Math.sin(rad) * dist;
      const col = runs >= 6 ? colors.gold : runs === 4 ? colors.blue : colors.primary;
      ctx.beginPath();
      ctx.moveTo(cx, cy);
      ctx.lineTo(ex, ey);
      ctx.strokeStyle = col;
      ctx.lineWidth = runs >= 4 ? 2.4 : 1.7;
      ctx.globalAlpha = 0.9;
      ctx.stroke();
      ctx.beginPath();
      ctx.arc(ex, ey, runs >= 4 ? 3.5 : 2.3, 0, Math.PI * 2);
      ctx.fillStyle = col;
      ctx.fill();
      ctx.globalAlpha = 1;
    });

    if (!shots.length) {
      ctx.font = "600 11px -apple-system, BlinkMacSystemFont, sans-serif";
      ctx.fillStyle = "rgba(255,255,255,0.72)";
      ctx.fillText("Tap Wagon Wheel while scoring", cx, cy + r * 0.3);
    }
  });

  return wrap;
}

export function partnershipBarsChart(inn) {
  const list = [...(inn?.phs || [])];
  if ((inn?.pr || 0) > 0 || (inn?.pb || 0) > 0) {
    list.push({ wn: (inn.w || 0) + 1, b1: inn.sn, b2: inn.nsn, r: inn.pr || 0, b: inn.pb || 0, live: true });
  }
  if (!list.length) {
    return el("div", { className: "muted small", text: "No partnerships recorded yet." });
  }
  const maxR = Math.max(10, ...list.map((p) => p.r || 0));
  return el("div", { className: "ph-list" },
    list.map((p) => {
      const pct = Math.max(6, Math.round(((p.r || 0) / maxR) * 100));
      return el("div", { className: "ph-row" }, [
        el("div", { className: "row-between tiny" }, [
          el("span", { text: `${p.wn}${p.live ? "*" : ""} • ${p.b1} & ${p.b2}` }),
          el("strong", { text: `${p.r} (${p.b})` })
        ]),
        el("div", { className: "ph-track" }, [
          el("div", { className: p.live ? "ph-fill ph-live" : "ph-fill", style: { width: `${pct}%` } })
        ])
      ]);
    })
  );
}

export function manhattanBarChart(overs = [], teamCode = "BAT") {
  const wrap = el("div", { className: "chart-wrap" });
  if (!overs.length) {
    wrap.appendChild(el("div", { className: "muted small", text: "Complete at least 1 over to display Manhattan chart." }));
    return wrap;
  }
  const canvas = document.createElement("canvas");
  canvas.className = "chart-canvas";
  wrap.appendChild(canvas);
  wrap.appendChild(el("div", { className: "chart-legend" }, [
    el("span", { className: "legend-item" }, [el("i", { style: { background: "#10B981" } }), el("span", { text: `${teamCode} runs` })]),
    el("span", { className: "legend-item" }, [el("i", { style: { background: "#F59E0B" } }), el("span", { text: "12+ over" })]),
    el("span", { className: "legend-item" }, [el("i", { style: { background: "#EF4444" } }), el("span", { text: "Wicket" })])
  ]));

  requestAnimationFrame(() => {
    const w = Math.max(260, (wrap.clientWidth || 300) - 8);
    const h = 170;
    const ctx = setupCanvas(canvas, w, h);
    const c = getThemeColors();
    const padL = 28, padR = 8, padT = 18, padB = 24;
    const plotW = w - padL - padR;
    const plotH = h - padT - padB;
    const maxR = Math.max(10, ...overs.map((o) => o.r || 0));

    // Grid lines
    ctx.strokeStyle = c.border;
    ctx.lineWidth = 1;
    ctx.font = "500 10px -apple-system, BlinkMacSystemFont, sans-serif";
    ctx.fillStyle = c.muted;
    ctx.textAlign = "right";
    for (let i = 0; i <= 2; i++) {
      const val = Math.round((maxR * i) / 2);
      const y = padT + plotH - (plotH * i) / 2;
      ctx.beginPath();
      ctx.moveTo(padL, y);
      ctx.lineTo(w - padR, y);
      ctx.stroke();
      ctx.fillText(String(val), padL - 5, y + 3);
    }

    const gap = Math.max(2, Math.min(6, plotW / (overs.length * 5)));
    const barW = Math.max(6, (plotW - gap * (overs.length - 1)) / overs.length);
    ctx.textAlign = "center";
    overs.forEach((ov, idx) => {
      const r = ov.r || 0;
      const x = padL + idx * (barW + gap);
      const bh = Math.max(2, (r / maxR) * plotH);
      const y = padT + plotH - bh;
      ctx.fillStyle = r >= 12 ? c.gold : c.primary;
      ctx.beginPath();
      if (ctx.roundRect) ctx.roundRect(x, y, barW, bh, [4, 4, 0, 0]);
      else ctx.rect(x, y, barW, bh);
      ctx.fill();

      // Wicket dots stacked above bar
      const wk = Math.min(4, ov.w || 0);
      for (let d = 0; d < wk; d++) {
        ctx.beginPath();
        ctx.arc(x + barW / 2, Math.max(6, y - 6 - d * 8), 3, 0, Math.PI * 2);
        ctx.fillStyle = c.red;
        ctx.fill();
      }

      if (overs.length <= 16 || idx % Math.ceil(overs.length / 12) === 0 || idx === overs.length - 1) {
        ctx.fillStyle = c.muted;
        ctx.fillText(String(ov.on || idx + 1), x + barW / 2, h - 7);
      }
    });
  });

  return wrap;
}

export function wormLineChart(inn1, inn2) {
  const wrap = el("div", { className: "chart-wrap" });
  const o1 = inn1?.ovs || [];
  const o2 = inn2?.ovs || [];
  if (!o1.length && !o2.length) {
    wrap.appendChild(el("div", { className: "muted small", text: "Complete at least 1 over to display Worm comparison." }));
    return wrap;
  }
  const canvas = document.createElement("canvas");
  canvas.className = "chart-canvas";
  wrap.appendChild(canvas);

  const legend = el("div", { className: "chart-legend" }, [
    el("span", { className: "legend-item" }, [el("i", { style: { background: "#10B981" } }), el("span", { text: `${inn1?.bc || "INN1"} (${inn1?.r || 0}/${inn1?.w || 0})` })])
  ]);
  if (inn2) {
    legend.appendChild(el("span", { className: "legend-item" }, [el("i", { style: { background: "#06B6D4" } }), el("span", { text: `${inn2.bc} (${inn2.r}/${inn2.w})` })]));
  }
  legend.appendChild(el("span", { className: "legend-item" }, [el("i", { style: { background: "#EF4444" } }), el("span", { text: "Wkt" })]));
  wrap.appendChild(legend);

  requestAnimationFrame(() => {
    const w = Math.max(260, (wrap.clientWidth || 300) - 8);
    const h = 180;
    const ctx = setupCanvas(canvas, w, h);
    const c = getThemeColors();
    const padL = 34, padR = 12, padT = 16, padB = 24;
    const plotW = w - padL - padR;
    const plotH = h - padT - padB;
    const maxOvers = Math.max(1, o1.length, o2.length);
    const maxRuns = Math.max(10, inn1?.r || 0, inn2?.r || 0, ...o1.map((o) => o.cr || 0), ...o2.map((o) => o.cr || 0));

    ctx.strokeStyle = c.border;
    ctx.lineWidth = 1;
    ctx.font = "500 10px -apple-system, BlinkMacSystemFont, sans-serif";
    ctx.fillStyle = c.muted;
    ctx.textAlign = "right";
    for (let i = 0; i <= 2; i++) {
      const val = Math.round((maxRuns * i) / 2);
      const y = padT + plotH - (plotH * i) / 2;
      ctx.beginPath();
      ctx.moveTo(padL, y);
      ctx.lineTo(w - padR, y);
      ctx.stroke();
      ctx.fillText(String(val), padL - 6, y + 3);
    }

    const drawSeries = (overs, color) => {
      if (!overs.length) return;
      ctx.beginPath();
      ctx.strokeStyle = color;
      ctx.lineWidth = 2.6;
      ctx.lineJoin = "round";
      const startX = padL;
      const startY = padT + plotH;
      ctx.moveTo(startX, startY);
      overs.forEach((ov, i) => {
        const x = padL + ((i + 1) / maxOvers) * plotW;
        const y = padT + plotH - ((ov.cr || 0) / maxRuns) * plotH;
        ctx.lineTo(x, y);
      });
      ctx.stroke();

      overs.forEach((ov, i) => {
        if ((ov.w || 0) > 0) {
          const x = padL + ((i + 1) / maxOvers) * plotW;
          const y = padT + plotH - ((ov.cr || 0) / maxRuns) * plotH;
          ctx.beginPath();
          ctx.arc(x, y, 4, 0, Math.PI * 2);
          ctx.fillStyle = c.red;
          ctx.fill();
          ctx.strokeStyle = c.bg;
          ctx.lineWidth = 1.4;
          ctx.stroke();
        }
      });
    };

    drawSeries(o1, c.primary);
    if (inn2) drawSeries(o2, c.blue);

    ctx.textAlign = "center";
    ctx.fillStyle = c.muted;
    ctx.fillText("0", padL, h - 7);
    ctx.fillText(`${Math.ceil(maxOvers / 2)} ov`, padL + plotW / 2, h - 7);
    ctx.fillText(`${maxOvers} ov`, padL + plotW, h - 7);
  });

  return wrap;
}

export async function renderMatchSummaryPoster(match, snap) {
  const W = 1080;
  const H = 1350;
  const canvas = document.createElement("canvas");
  canvas.width = W;
  canvas.height = H;
  const ctx = canvas.getContext("2d");

  // Floodlight Night midnight slate gradient matching Android MatchSummaryImageGenerator
  const bg = ctx.createLinearGradient(0, 0, 0, H);
  bg.addColorStop(0, "#111B22");
  bg.addColorStop(0.5, "#0A1116");
  bg.addColorStop(1, "#060B0E");
  ctx.fillStyle = bg;
  ctx.fillRect(0, 0, W, H);

  // Subtle emerald floodlight glow
  const glow = ctx.createRadialGradient(W * 0.5, 160, 40, W * 0.5, 160, 580);
  glow.addColorStop(0, "rgba(16,185,129,0.24)");
  glow.addColorStop(1, "rgba(16,185,129,0)");
  ctx.fillStyle = glow;
  ctx.fillRect(0, 0, W, 720);

  // Outer frame
  ctx.strokeStyle = "rgba(44,62,76,0.9)";
  ctx.lineWidth = 4;
  ctx.strokeRect(38, 38, W - 76, H - 76);

  // Brand header
  ctx.fillStyle = "#10B981";
  ctx.font = "800 34px 'Barlow Condensed', -apple-system, BlinkMacSystemFont, sans-serif";
  ctx.textAlign = "center";
  ctx.fillText("CREASELIVE • MATCH SUMMARY", W / 2, 118);

  // Format pill
  const formatLabel = snap?.superOver ? `${match.format} • SUPER OVER` : `${match.format} • ${match.status}`;
  ctx.fillStyle = "rgba(255,255,255,0.12)";
  ctx.beginPath();
  if (ctx.roundRect) ctx.roundRect(W / 2 - 220, 148, 440, 50, 25);
  else ctx.rect(W / 2 - 220, 148, 440, 50);
  ctx.fill();
  ctx.fillStyle = "#FBBF24";
  ctx.font = "700 24px -apple-system, BlinkMacSystemFont, sans-serif";
  ctx.fillText(formatLabel, W / 2, 181);

  // Match title & venue
  ctx.fillStyle = "#FFFFFF";
  ctx.font = "800 54px -apple-system, BlinkMacSystemFont, sans-serif";
  ctx.fillText(String(match.title || "Match").slice(0, 28), W / 2, 290);
  ctx.fillStyle = "#9CC3BA";
  ctx.font = "500 28px -apple-system, BlinkMacSystemFont, sans-serif";
  ctx.fillText(String(match.venue || "").slice(0, 44), W / 2, 340);

  // Team score panels
  const drawScoreBox = (y, team, code, score, wkts, balls, accent) => {
    ctx.fillStyle = "rgba(24, 37, 46, 0.94)";
    ctx.strokeStyle = accent;
    ctx.lineWidth = 3;
    ctx.beginPath();
    if (ctx.roundRect) ctx.roundRect(96, y, W - 192, 190, 26);
    else ctx.rect(96, y, W - 192, 190);
    ctx.fill();
    ctx.stroke();

    ctx.textAlign = "left";
    ctx.fillStyle = accent;
    ctx.font = "800 28px 'JetBrains Mono', monospace";
    ctx.fillText(code, 140, y + 66);
    ctx.fillStyle = "#ECF3F8";
    ctx.font = "700 40px 'Plus Jakarta Sans', -apple-system, sans-serif";
    ctx.fillText(String(team || "").slice(0, 18), 140, y + 124);

    ctx.textAlign = "right";
    ctx.fillStyle = "#FFFFFF";
    ctx.font = "900 76px 'Barlow Condensed', -apple-system, sans-serif";
    ctx.fillText(`${score}/${wkts}`, W - 140, y + 104);
    ctx.fillStyle = "#94A9B9";
    ctx.font = "600 26px 'JetBrains Mono', monospace";
    ctx.fillText(`${oversText(balls)} ov • RR ${runRate(score, balls)}`, W - 140, y + 150);
  };

  const i1 = snap?.innings1;
  const i2 = snap?.innings2;
  drawScoreBox(420, i1?.bt || match.teamA, i1?.bc || match.teamACode, match.innings1Score || 0, match.innings1Wickets || 0, match.innings1Balls || 0, "#10B981");
  if (i2 || (match.innings2Balls || 0) > 0 || (match.innings2Score || 0) > 0) {
    drawScoreBox(640, i2?.bt || match.teamB, i2?.bc || match.teamBCode, match.innings2Score || 0, match.innings2Wickets || 0, match.innings2Balls || 0, "#06B6D4");
  }

  // Result banner
  const resY = 885;
  ctx.fillStyle = "rgba(16,185,129,0.16)";
  ctx.beginPath();
  if (ctx.roundRect) ctx.roundRect(96, resY, W - 192, 108, 22);
  else ctx.rect(96, resY, W - 192, 108);
  ctx.fill();
  ctx.textAlign = "center";
  ctx.fillStyle = "#34D399";
  ctx.font = "800 34px 'Plus Jakarta Sans', -apple-system, sans-serif";
  ctx.fillText(String(match.resultText || "").slice(0, 42), W / 2, resY + 65);

  // MVP leaderboard
  const mvps = computeMvpLeaderboard(match).slice(0, 3);
  ctx.fillStyle = "#F59E0B";
  ctx.font = "800 28px 'Barlow Condensed', -apple-system, sans-serif";
  ctx.fillText("TOP IMPACT PERFORMERS", W / 2, 1072);
  mvps.forEach((m, idx) => {
    ctx.fillStyle = idx === 0 ? "#ECF3F8" : "#94A9B9";
    ctx.font = `${idx === 0 ? "800" : "600"} 30px -apple-system, BlinkMacSystemFont, sans-serif`;
    ctx.fillText(`${idx + 1}. ${m.name} (${m.teamCode}) — ${m.summary} • ${m.points} pts`, W / 2, 1130 + idx * 48);
  });

  // Footer
  ctx.fillStyle = "rgba(255,255,255,0.45)";
  ctx.font = "600 22px -apple-system, BlinkMacSystemFont, sans-serif";
  ctx.fillText("Scored Live on CreaseLive • MCC International Rules", W / 2, H - 72);

  const dataUrl = canvas.toDataURL("image/png");
  const blob = await new Promise((resolve) => canvas.toBlob(resolve, "image/png"));
  return { dataUrl, blob };
}

export async function shareTextOrCopy(title, text) {
  if (navigator.share) {
    try {
      await navigator.share({ title, text });
      return "shared";
    } catch (_) {
      // cancelled or unsupported
    }
  }
  try {
    await navigator.clipboard.writeText(text);
    return "copied";
  } catch (_) {
    return "manual";
  }
}

export async function shareCareerCard(profile) {
  return shareTextOrCopy("CreaseLive Career Card", formatPlayerShareCard(profile));
}
