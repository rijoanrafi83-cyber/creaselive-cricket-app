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

function createSvgEl(tag, attrs = {}) {
  const node = document.createElementNS("http://www.w3.org/2000/svg", tag);
  for (const [k, v] of Object.entries(attrs)) {
    if (v !== null && v !== undefined && v !== false) node.setAttribute(k, String(v));
  }
  return node;
}

// Optically centered, Lucide/SF-Symbols-grade vector icons with subtle duotone depth.
export function svgIcon(name, size = 18, opts = {}) {
  const active = Boolean(opts && opts.active);
  const sw = String(opts && opts.strokeWidth ? opts.strokeWidth : (active ? 2.1 : 1.85));
  const svg = createSvgEl("svg", {
    viewBox: "0 0 24 24",
    width: size,
    height: size,
    fill: "none",
    stroke: "currentColor",
    "stroke-width": sw,
    "stroke-linecap": "round",
    "stroke-linejoin": "round",
    "aria-hidden": "true",
    "shape-rendering": "geometricPrecision",
    class: "ui-icon"
  });
  svg.style.display = "block";
  svg.style.flexShrink = "0";

  // Exact Material 3 filled-when-active / outlined-when-inactive icons matching Android tabIcon
  const makeM3 = (isFilled, elems) => elems.map(([tag, attrs]) => {
    const out = { ...attrs };
    if (isFilled) {
      if (out.fill === undefined && out["data-stroke-only"] !== "1") out.fill = "currentColor";
      if (out.stroke === undefined && out["data-stroke-only"] !== "1") out.stroke = "none";
    }
    delete out["data-stroke-only"];
    return [tag, out];
  });

  const duotoneOpacity = active ? "0.14" : "0";
  const shapes = {
    // Cricket bat + stitched leather ball (for MCC Rules & cricket identity)
    cricket: [
      ["path", { d: "M15.4 3.6a2 2 0 0 1 2.83 0l2.17 2.17a2 2 0 0 1 0 2.83l-7.95 7.95a2 2 0 0 1-2.83 0L7.45 14.38a2 2 0 0 1 0-2.83Z", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["path", { d: "M15.4 3.6a2 2 0 0 1 2.83 0l2.17 2.17a2 2 0 0 1 0 2.83l-7.95 7.95a2 2 0 0 1-2.83 0L7.45 14.38a2 2 0 0 1 0-2.83Z" }],
      ["path", { d: "M8.5 15.5 4.2 19.8" }],
      ["path", { d: "M3.2 18.8l2 2" }],
      ["circle", { cx: "17.5", cy: "17.5", r: "3.1", fill: "currentColor", "fill-opacity": "0.28" }],
      ["circle", { cx: "17.5", cy: "17.5", r: "3.1" }],
      ["path", { d: "M15.4 15.4c1.2 1.1 2.9 2.8 4.1 4.1", "stroke-width": "1.2", "stroke-dasharray": "1.2 1.4" }]
    ],
    // Matches — Material Home (Filled when active, Outlined when inactive)
    matches: active
      ? makeM3(true, [
          ["path", { d: "M10.7 2.8a2 2 0 0 1 2.6 0l7.5 6.4c.44.38.7.93.7 1.52V19a2.5 2.5 0 0 1-2.5 2.5h-4a1 1 0 0 1-1-1v-5.2a1 1 0 0 0-1-1h-2a1 1 0 0 0-1 1v5.2a1 1 0 0 1-1 1H5A2.5 2.5 0 0 1 2.5 19v-8.28c0-.59.26-1.14.7-1.52l7.5-6.4Z" }]
        ])
      : [
          ["path", { d: "M3.5 10.6 11.2 3.9a1.2 1.2 0 0 1 1.6 0l7.7 6.7", "stroke-width": "1.95" }],
          ["path", { d: "M5.5 9.2V19a1.5 1.5 0 0 0 1.5 1.5h10A1.5 1.5 0 0 0 18.5 19V9.2", "stroke-width": "1.9" }],
          ["path", { d: "M9.8 20.5v-5.3a1 1 0 0 1 1-1h2.4a1 1 0 0 1 1 1v5.3", "stroke-width": "1.8" }]
        ],
    // Score — Material SportsCricket (bold solid bat + ball when active, clean outline when inactive)
    score: active
      ? [
          ["path", { d: "M15.1 3.1a1.9 1.9 0 0 1 2.68 0l2.12 2.12a1.9 1.9 0 0 1 0 2.68l-7.25 7.25a1.9 1.9 0 0 1-2.68 0L7.85 13.03a1.9 1.9 0 0 1 0-2.68L15.1 3.1Z", fill: "currentColor", stroke: "none" }],
          ["path", { d: "M8.8 14.3 4.1 19a1.15 1.15 0 0 0 1.62 1.62l4.7-4.7Z", fill: "currentColor", stroke: "none" }],
          ["circle", { cx: "17.7", cy: "17.7", r: "3.3", fill: "currentColor", stroke: "none" }]
        ]
      : [
          ["path", { d: "M15.1 3.1a1.9 1.9 0 0 1 2.68 0l2.12 2.12a1.9 1.9 0 0 1 0 2.68l-7.25 7.25a1.9 1.9 0 0 1-2.68 0L7.85 13.03a1.9 1.9 0 0 1 0-2.68L15.1 3.1Z", "stroke-width": "1.85" }],
          ["path", { d: "M8.5 14.6 4 19.1", "stroke-width": "2.1" }],
          ["circle", { cx: "17.7", cy: "17.7", r: "3.05", "stroke-width": "1.85" }]
        ],
    // Feed — Material Forum (dual speech bubbles: solid when active, outlined when inactive)
    feed: active
      ? [
          ["path", { d: "M4 3.5h11a2 2 0 0 1 2 2v6.8a2 2 0 0 1-2 2H8.2L4.7 17.4a.6.6 0 0 1-1-.45V5.5a2 2 0 0 1 2-2Z", fill: "currentColor", stroke: "none" }],
          ["path", { d: "M18.5 8h1a2 2 0 0 1 2 2v10a.6.6 0 0 1-1 .45L17.4 17.6H9.8a2 2 0 0 1-1.93-1.5H15a3.4 3.4 0 0 0 3.5-3.4V8Z", fill: "currentColor", "fill-opacity": "0.78", stroke: "none" }]
        ]
      : [
          ["path", { d: "M3.5 5.5a2 2 0 0 1 2-2h9.5a2 2 0 0 1 2 2v5.8a2 2 0 0 1-2 2H8.1l-3.4 3a.5.5 0 0 1-.83-.37V5.5Z", "stroke-width": "1.85" }],
          ["path", { d: "M17 8.5h1.5a2 2 0 0 1 2 2v8.7a.5.5 0 0 1-.83.37L16.7 17H9.8a1.8 1.8 0 0 1-1.8-1.6", "stroke-width": "1.85" }]
        ],
    // Stream — Material Tv (solid bevelled display + play glyph when active, outlined when inactive)
    stream: active
      ? [
          ["rect", { x: "2.5", y: "4", width: "19", height: "13.2", rx: "2.8", fill: "currentColor", stroke: "none" }],
          ["path", { d: "M8.5 20.5h7", "stroke-width": "2.2" }],
          ["path", { d: "M10.2 8.2 15.1 10.6 10.2 13V8.2Z", fill: "var(--primary-container, #064E3B)", stroke: "none" }]
        ]
      : [
          ["rect", { x: "2.8", y: "4.3", width: "18.4", height: "12.6", rx: "2.6", "stroke-width": "1.85" }],
          ["path", { d: "M10.4 8.4 14.9 10.6 10.4 12.8V8.4Z", fill: "currentColor", stroke: "none" }],
          ["path", { d: "M8.5 20.3h7", "stroke-width": "1.9" }]
        ],
    tvLive: [
      ["rect", { x: "2.5", y: "5", width: "19", height: "12.5", rx: "3", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["rect", { x: "2.5", y: "5", width: "19", height: "12.5", rx: "3" }],
      ["path", { d: "M9.9 8.9l5.2 2.35-5.2 2.35V8.9Z", fill: "currentColor", stroke: "none" }],
      ["path", { d: "M8 20.5h8" }],
      ["circle", { cx: "18.2", cy: "8.2", r: "1.1", fill: "currentColor", stroke: "none" }]
    ],
    tv: [
      ["rect", { x: "2.5", y: "4.5", width: "19", height: "13", rx: "3", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["rect", { x: "2.5", y: "4.5", width: "19", height: "13", rx: "3" }],
      ["path", { d: "M10.2 8.7l5 2.3-5 2.3V8.7Z", fill: "currentColor", stroke: "none" }],
      ["path", { d: "M8.5 20.5h7" }]
    ],
    // Profile — Material Person (solid head + shoulders when active, crisp outline when inactive)
    profile: active
      ? [
          ["circle", { cx: "12", cy: "8", r: "4.1", fill: "currentColor", stroke: "none" }],
          ["path", { d: "M4.2 19.8c0-3.65 3.4-5.9 7.8-5.9s7.8 2.25 7.8 5.9a1.2 1.2 0 0 1-1.2 1.2H5.4a1.2 1.2 0 0 1-1.2-1.2Z", fill: "currentColor", stroke: "none" }]
        ]
      : [
          ["circle", { cx: "12", cy: "8.1", r: "3.7", "stroke-width": "1.9" }],
          ["path", { d: "M4.8 19.6c0-3.35 3.2-5.4 7.2-5.4s7.2 2.05 7.2 5.4", "stroke-width": "1.9" }]
        ],
    stats: [
      ["rect", { x: "3.5", y: "12", width: "4.2", height: "8.2", rx: "1.4", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["rect", { x: "9.9", y: "7.5", width: "4.2", height: "12.7", rx: "1.4", fill: "currentColor", "fill-opacity": "0.26" }],
      ["rect", { x: "16.3", y: "4", width: "4.2", height: "16.2", rx: "1.4", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["rect", { x: "3.5", y: "12", width: "4.2", height: "8.2", rx: "1.4" }],
      ["rect", { x: "9.9", y: "7.5", width: "4.2", height: "12.7", rx: "1.4" }],
      ["rect", { x: "16.3", y: "4", width: "4.2", height: "16.2", rx: "1.4" }]
    ],
    bellActive: [
      ["path", { d: "M12 4.3a5.2 5.2 0 0 0-5.2 5.2c0 4.4-1.8 6-2.55 6.8a.6.6 0 0 0 .44 1h14.62a.6.6 0 0 0 .44-1c-.75-.8-2.55-2.4-2.55-6.8A5.2 5.2 0 0 0 12 4.3Z", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["path", { d: "M12 4.3a5.2 5.2 0 0 0-5.2 5.2c0 4.4-1.8 6-2.55 6.8a.6.6 0 0 0 .44 1h14.62a.6.6 0 0 0 .44-1c-.75-.8-2.55-2.4-2.55-6.8A5.2 5.2 0 0 0 12 4.3Z" }],
      ["path", { d: "M12 2.8v1.5" }],
      ["path", { d: "M9.9 19.6a2.35 2.35 0 0 0 4.2 0" }],
      ["path", { d: "M4.8 6.4a8.2 8.2 0 0 0-1.6 3.5" }],
      ["path", { d: "M19.2 6.4a8.2 8.2 0 0 1 1.6 3.5" }]
    ],
    bell: [
      ["path", { d: "M12 3.8a5.6 5.6 0 0 0-5.6 5.6c0 4.7-1.9 6.3-2.6 7a.6.6 0 0 0 .43 1h15.54a.6.6 0 0 0 .43-1c-.7-.7-2.6-2.3-2.6-7A5.6 5.6 0 0 0 12 3.8Z", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["path", { d: "M12 3.8a5.6 5.6 0 0 0-5.6 5.6c0 4.7-1.9 6.3-2.6 7a.6.6 0 0 0 .43 1h15.54a.6.6 0 0 0 .43-1c-.7-.7-2.6-2.3-2.6-7A5.6 5.6 0 0 0 12 3.8Z" }],
      ["path", { d: "M10 20a2.25 2.25 0 0 0 4 0" }]
    ],
    trophy: [
      ["path", { d: "M7.5 4h9v5.2a4.5 4.5 0 0 1-9 0V4Z", fill: "currentColor", "fill-opacity": "0.24" }],
      ["path", { d: "M7.5 4h9v5.2a4.5 4.5 0 0 1-9 0V4Z" }],
      ["path", { d: "M7.5 6.2H5.6a1.8 1.8 0 0 0-1.8 1.8v.4a3.2 3.2 0 0 0 3.2 3.2h.8" }],
      ["path", { d: "M16.5 6.2h1.9a1.8 1.8 0 0 1 1.8 1.8v.4a3.2 3.2 0 0 1-3.2 3.2h-.8" }],
      ["path", { d: "M12 13.7v4.1" }],
      ["path", { d: "M8.3 20.4h7.4a.8.8 0 0 0-.8-.8H9.1a.8.8 0 0 0-.8.8Z" }],
      ["path", { d: "M9.3 19.6a2.7 2.7 0 0 1 5.4 0" }]
    ],
    book: [
      ["path", { d: "M5 4.8A2.3 2.3 0 0 1 7.3 2.5H19v15.8H7.3A2.3 2.3 0 0 0 5 20.6V4.8Z", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["path", { d: "M5 4.8A2.3 2.3 0 0 1 7.3 2.5H19v15.8H7.3A2.3 2.3 0 0 0 5 20.6V4.8Z" }],
      ["path", { d: "M5 19.2A2.3 2.3 0 0 1 7.3 17H19v4.5H7.3A2.3 2.3 0 0 1 5 19.2Z" }],
      ["path", { d: "M9.5 7.5h6" }],
      ["path", { d: "M9.5 11h4.2" }]
    ],
    share: [
      ["path", { d: "M5 12.5v6a2.5 2.5 0 0 0 2.5 2.5h9a2.5 2.5 0 0 0 2.5-2.5v-6" }],
      ["path", { d: "M12 3.2v11.6" }],
      ["path", { d: "M8.2 7l3.8-3.8L15.8 7" }]
    ],
    trash: [
      ["path", { d: "M5.5 7.5h13l-.9 11.4a2.2 2.2 0 0 1-2.2 2H8.6a2.2 2.2 0 0 1-2.2-2L5.5 7.5Z", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["path", { d: "M4 6.5h16" }],
      ["path", { d: "M9.2 6.5V4.8a1.4 1.4 0 0 1 1.4-1.4h2.8a1.4 1.4 0 0 1 1.4 1.4v1.7" }],
      ["path", { d: "M5.8 6.5l.8 12.4a2.1 2.1 0 0 0 2.1 2h6.6a2.1 2.1 0 0 0 2.1-2l.8-12.4" }],
      ["path", { d: "M10.2 11v5.2" }],
      ["path", { d: "M13.8 11v5.2" }]
    ],
    speaker: [
      ["path", { d: "M11 5.4L6.4 9.2H3.6a1.1 1.1 0 0 0-1.1 1.1v3.4a1.1 1.1 0 0 0 1.1 1.1h2.8L11 18.6V5.4Z", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["path", { d: "M11 5.4L6.4 9.2H3.6a1.1 1.1 0 0 0-1.1 1.1v3.4a1.1 1.1 0 0 0 1.1 1.1h2.8L11 18.6V5.4Z" }],
      ["path", { d: "M14.8 8.9a4.5 4.5 0 0 1 0 6.2" }],
      ["path", { d: "M17.8 6.1a8.4 8.4 0 0 1 0 11.8" }]
    ],
    muted: [
      ["path", { d: "M11 5.4L6.4 9.2H3.6a1.1 1.1 0 0 0-1.1 1.1v3.4a1.1 1.1 0 0 0 1.1 1.1h2.8L11 18.6V5.4Z", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["path", { d: "M11 5.4L6.4 9.2H3.6a1.1 1.1 0 0 0-1.1 1.1v3.4a1.1 1.1 0 0 0 1.1 1.1h2.8L11 18.6V5.4Z" }],
      ["path", { d: "M21 9.5l-5 5" }],
      ["path", { d: "M16 9.5l5 5" }]
    ],
    search: [
      ["circle", { cx: "10.8", cy: "10.8", r: "6.8", fill: "currentColor", "fill-opacity": "0.1" }],
      ["circle", { cx: "10.8", cy: "10.8", r: "6.8" }],
      ["path", { d: "M15.9 15.9L20.5 20.5" }]
    ],
    swap: [
      ["path", { d: "M7.5 18.5v-13" }],
      ["path", { d: "M4.5 8.5l3-3 3 3" }],
      ["path", { d: "M16.5 5.5v13" }],
      ["path", { d: "M13.5 15.5l3 3 3-3" }]
    ],
    undo: [
      ["path", { d: "M8.8 13.8 4.2 9.2 8.8 4.6" }],
      ["path", { d: "M4.6 9.2H14a5.5 5.5 0 0 1 0 11h-3.5" }]
    ],
    plus: [
      ["path", { d: "M12 5v14" }],
      ["path", { d: "M5 12h14" }]
    ],
    check: [
      ["path", { d: "M4.8 12.6l4.7 4.7L19.2 7.2" }]
    ],
    edit: [
      ["path", { d: "M12 20h8.2" }],
      ["path", { d: "M16.2 3.8a2.2 2.2 0 0 1 3.1 3.1L8.4 17.8l-4.2 1 1-4.2L16.2 3.8Z", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["path", { d: "M16.2 3.8a2.2 2.2 0 0 1 3.1 3.1L8.4 17.8l-4.2 1 1-4.2L16.2 3.8Z" }]
    ],
    users: [
      ["circle", { cx: "9.2", cy: "8.2", r: "3.4", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["circle", { cx: "9.2", cy: "8.2", r: "3.4" }],
      ["path", { d: "M3 19.6c0-2.9 2.78-4.9 6.2-4.9s6.2 2 6.2 4.9" }],
      ["circle", { cx: "16.8", cy: "9", r: "2.6" }],
      ["path", { d: "M16.8 14.9c2.5.15 4.2 1.75 4.2 4.2" }]
    ],
    close: [
      ["path", { d: "M17.5 6.5l-11 11" }],
      ["path", { d: "M6.5 6.5l11 11" }]
    ],
    cloud: [
      ["path", { d: "M7.2 18.8h10a4.3 4.3 0 0 0 .9-8.5A6 6 0 0 0 6.6 8.8 4.4 4.4 0 0 0 7.2 18.8Z", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["path", { d: "M7.2 18.8h10a4.3 4.3 0 0 0 .9-8.5A6 6 0 0 0 6.6 8.8 4.4 4.4 0 0 0 7.2 18.8Z" }]
    ],
    radar: [
      ["circle", { cx: "12", cy: "12", r: "8.6", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["circle", { cx: "12", cy: "12", r: "8.6" }],
      ["circle", { cx: "12", cy: "12", r: "4.6" }],
      ["path", { d: "M12 12l5.2-5.2" }]
    ],
    flag: [
      ["path", { d: "M5 4h13.5l-2.6 4.8L18.5 13.6H5V4Z", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["path", { d: "M5 20.5V4h13.5l-2.6 4.8L18.5 13.6H5" }]
    ],
    stadium: [
      ["ellipse", { cx: "12", cy: "8.4", rx: "8.5", ry: "3.4", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["ellipse", { cx: "12", cy: "8.4", rx: "8.5", ry: "3.4" }],
      ["path", { d: "M3.5 8.4v7.2c0 1.88 3.8 3.4 8.5 3.4s8.5-1.52 8.5-3.4V8.4" }],
      ["path", { d: "M7.5 15.2h9" }]
    ],
    play: [
      ["path", { d: "M7 5.2l11.6 6.8L7 18.8V5.2Z", fill: "currentColor", "fill-opacity": "0.9" }],
      ["path", { d: "M7 5.2l11.6 6.8L7 18.8V5.2Z" }]
    ],
    bolt: [
      ["path", { d: "M13.2 2.8L4.5 13.2h6.8l-1 8 9.2-10.4h-6.8l.5-8Z", fill: "currentColor", "fill-opacity": "0.32" }],
      ["path", { d: "M13.2 2.8L4.5 13.2h6.8l-1 8 9.2-10.4h-6.8l.5-8Z" }]
    ],
    droplet: [
      ["path", { d: "M12 3.2C12 3.2 6 10 6 14.3a6 6 0 0 0 12 0C18 10 12 3.2 12 3.2Z", fill: "currentColor", "fill-opacity": duotoneOpacity }],
      ["path", { d: "M12 3.2C12 3.2 6 10 6 14.3a6 6 0 0 0 12 0C18 10 12 3.2 12 3.2Z" }]
    ],
    sparkles: [
      ["path", { d: "M12 3.2l1.6 4.7 4.7 1.6-4.7 1.6L12 15.8l-1.6-4.7-4.7-1.6 4.7-1.6L12 3.2Z", fill: "currentColor", "fill-opacity": "0.3" }],
      ["path", { d: "M12 3.2l1.6 4.7 4.7 1.6-4.7 1.6L12 15.8l-1.6-4.7-4.7-1.6 4.7-1.6L12 3.2Z" }],
      ["path", { d: "M18.6 14.8l.7 2 2 .7-2 .7-.7 2-.7-2-2-.7 2-.7.7-2Z" }]
    ],
    chevronRight: [
      ["path", { d: "M9.5 6.5l5.5 5.5-5.5 5.5" }]
    ],
    chevronDown: [
      ["path", { d: "M6.5 9.5l5.5 5.5 5.5-5.5" }]
    ]
  };

  for (const [tag, attrs] of shapes[name] || shapes.matches) {
    svg.appendChild(createSvgEl(tag, attrs));
  }
  return svg;
}

// Official crisp 4-color Google "G" mark for the Sign in with Google button
export function googleIcon(size = 18) {
  const svg = createSvgEl("svg", {
    viewBox: "0 0 24 24",
    width: size,
    height: size,
    "aria-hidden": "true",
    class: "ui-icon"
  });
  svg.style.display = "block";
  svg.style.flexShrink = "0";
  svg.appendChild(createSvgEl("path", { fill: "#4285F4", d: "M23.49 12.27c0-.79-.07-1.54-.19-2.27H12v4.51h6.47a5.54 5.54 0 0 1-2.4 3.63v3h3.86c2.26-2.08 3.56-5.15 3.56-8.87Z" }));
  svg.appendChild(createSvgEl("path", { fill: "#34A853", d: "M12 24c3.24 0 5.95-1.07 7.93-2.9l-3.86-3c-1.07.72-2.45 1.15-4.07 1.15-3.13 0-5.78-2.11-6.73-4.96H1.29v3.11A12 12 0 0 0 12 24Z" }));
  svg.appendChild(createSvgEl("path", { fill: "#FBBC05", d: "M5.27 14.29a7.18 7.18 0 0 1 0-4.58V6.6H1.29a12 12 0 0 0 0 10.8l3.98-3.11Z" }));
  svg.appendChild(createSvgEl("path", { fill: "#EA4335", d: "M12 4.75c1.76 0 3.34.61 4.58 1.8l3.44-3.44C17.95 1.19 15.24 0 12 0A12 12 0 0 0 1.29 6.6l3.98 3.11c.95-2.85 3.6-4.96 6.73-4.96Z" }));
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

export function winProbabilityBar(batCode, bowlCode, batProb, label = "Win Probability", batColor = "", bowlColor = "") {
  const clamped = Math.max(0.02, Math.min(0.98, Number(batProb ?? 0.5)));
  const batPct = Math.round(clamped * 100);
  const bowlPct = 100 - batPct;
  const batStyle = batColor ? { color: batColor } : {};
  const bowlStyle = bowlColor ? { color: bowlColor } : {};
  const fillBatStyle = batColor ? { width: `${batPct}%`, background: batColor } : { width: `${batPct}%` };
  const fillBowlStyle = bowlColor ? { width: `${bowlPct}%`, background: bowlColor } : { width: `${bowlPct}%` };
  return el("div", { className: "winprob" }, [
    el("div", { className: "row-between tiny" }, [
      el("span", { className: "wp-bat", style: batStyle, text: `${batCode} ${batPct}%` }),
      el("span", { className: "muted", text: label }),
      el("span", { className: "wp-bowl", style: bowlStyle, text: `${bowlPct}% ${bowlCode}` })
    ]),
    el("div", { className: "wp-track" }, [
      el("div", { className: "wp-fill-bat", style: fillBatStyle }),
      el("div", { className: "wp-fill-bowl", style: fillBowlStyle })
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

function scheduleCanvasDraw(wrap, drawFn) {
  let rafId = 0;
  const run = () => {
    cancelAnimationFrame(rafId);
    rafId = requestAnimationFrame(() => {
      if (!wrap.isConnected) return;
      drawFn();
    });
  };
  run();
  if (typeof ResizeObserver !== "undefined") {
    const ro = new ResizeObserver(() => {
      if (!wrap.isConnected) { ro.disconnect(); return; }
      run();
    });
    ro.observe(wrap);
  }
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

  scheduleCanvasDraw(wrap, () => {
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

  scheduleCanvasDraw(wrap, () => {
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

  scheduleCanvasDraw(wrap, () => {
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

export function brandEmblem(size = 56) {
  const uid = "clEmb";
  const svg = createSvgEl("svg", {
    viewBox: "0 0 80 80",
    width: size,
    height: size,
    "aria-hidden": "true",
    "shape-rendering": "geometricPrecision"
  });
  const defs = createSvgEl("defs");

  const batGrad = createSvgEl("linearGradient", { id: `${uid}Bat`, x1: "0%", y1: "0%", x2: "100%", y2: "100%" });
  batGrad.appendChild(createSvgEl("stop", { offset: "0%", "stop-color": "#A7F3D0" }));
  batGrad.appendChild(createSvgEl("stop", { offset: "48%", "stop-color": "#10B981" }));
  batGrad.appendChild(createSvgEl("stop", { offset: "100%", "stop-color": "#047857" }));
  defs.appendChild(batGrad);

  const handleGrad = createSvgEl("linearGradient", { id: `${uid}Hdl`, x1: "0%", y1: "0%", x2: "100%", y2: "100%" });
  handleGrad.appendChild(createSvgEl("stop", { offset: "0%", "stop-color": "#FDE68A" }));
  handleGrad.appendChild(createSvgEl("stop", { offset: "100%", "stop-color": "#D97706" }));
  defs.appendChild(handleGrad);

  const ballGrad = createSvgEl("radialGradient", { id: `${uid}Ball`, cx: "36%", cy: "32%", r: "68%" });
  ballGrad.appendChild(createSvgEl("stop", { offset: "0%", "stop-color": "#FF6B6B" }));
  ballGrad.appendChild(createSvgEl("stop", { offset: "52%", "stop-color": "#DC2626" }));
  ballGrad.appendChild(createSvgEl("stop", { offset: "100%", "stop-color": "#7F1D1D" }));
  defs.appendChild(ballGrad);
  svg.appendChild(defs);

  // Subtle field ring backdrop
  svg.appendChild(createSvgEl("circle", {
    cx: "40", cy: "40", r: "34",
    fill: "rgba(16,185,129,0.08)",
    stroke: "rgba(110,231,183,0.22)",
    "stroke-width": "1.5"
  }));

  // Sculpted angled cricket bat
  const batGroup = createSvgEl("g", { transform: "rotate(-45 40 40)" });
  // Blade shadow edge
  batGroup.appendChild(createSvgEl("rect", {
    x: "31", y: "10", width: "18", height: "39", rx: "5.5",
    fill: `url(#${uid}Bat)`
  }));
  // Center ridge highlight
  batGroup.appendChild(createSvgEl("rect", {
    x: "38.2", y: "13", width: "3.6", height: "33", rx: "1.8",
    fill: "rgba(255,255,255,0.34)"
  }));
  // Tapered shoulder collar
  batGroup.appendChild(createSvgEl("rect", {
    x: "36.2", y: "48", width: "7.6", height: "6", rx: "2",
    fill: "#065F46"
  }));
  // Gold grip handle
  batGroup.appendChild(createSvgEl("rect", {
    x: "37", y: "53", width: "6", height: "16.5", rx: "3",
    fill: `url(#${uid}Hdl)`
  }));
  // Grip wrap lines
  [57.5, 61.5, 65.5].forEach((gy) => {
    batGroup.appendChild(createSvgEl("line", {
      x1: "37.4", y1: String(gy), x2: "42.6", y2: String(gy),
      stroke: "rgba(120,53,15,0.55)", "stroke-width": "1.1"
    }));
  });
  svg.appendChild(batGroup);

  // Subtle drop ring behind ball for crisp separation
  svg.appendChild(createSvgEl("circle", { cx: "53.5", cy: "52.5", r: "13.2", fill: "#0C1821" }));
  // Glossy crimson leather ball
  svg.appendChild(createSvgEl("circle", { cx: "53.5", cy: "52.5", r: "11.2", fill: `url(#${uid}Ball)` }));
  // Stitched white seam
  svg.appendChild(createSvgEl("path", {
    d: "M46.4 45.4 Q53.5 52.5 60.6 59.6",
    fill: "none", stroke: "rgba(255,255,255,0.92)",
    "stroke-width": "1.45", "stroke-dasharray": "2.2 2", "stroke-linecap": "round"
  }));
  svg.appendChild(createSvgEl("path", {
    d: "M48.2 43.6 Q55.3 50.7 62.4 57.8",
    fill: "none", stroke: "rgba(255,255,255,0.58)",
    "stroke-width": "1.05", "stroke-dasharray": "2 2.2", "stroke-linecap": "round"
  }));
  // Specular highlight glint
  svg.appendChild(createSvgEl("ellipse", {
    cx: "49.5", cy: "47.6", rx: "2.8", ry: "1.6",
    transform: "rotate(-32 49.5 47.6)",
    fill: "rgba(255,255,255,0.5)"
  }));
  return svg;
}

export const POSTER_THEMES = [
  { id: "BROADCAST_DARK", label: "Broadcast Dark" },
  { id: "EDITORIAL_LIGHT", label: "Editorial Light" },
  { id: "TEAM_DUEL", label: "Team Duel" },
  { id: "ROYAL_GOLD", label: "Royal Gold" }
];

function blendHex(a, b, ratio) {
  const pa = (a || "#0B1622").replace("#", "");
  const pb = (b || "#10B981").replace("#", "");
  const ra = parseInt(pa.slice(0, 2), 16) || 11, ga = parseInt(pa.slice(2, 4), 16) || 22, ba = parseInt(pa.slice(4, 6), 16) || 34;
  const rb = parseInt(pb.slice(0, 2), 16) || 16, gb = parseInt(pb.slice(2, 4), 16) || 185, bb = parseInt(pb.slice(4, 6), 16) || 129;
  const inv = 1 - ratio;
  const r = Math.round(ra * inv + rb * ratio), g = Math.round(ga * inv + gb * ratio), bl = Math.round(ba * inv + bb * ratio);
  return `rgb(${r},${g},${bl})`;
}

function hexAlpha(hex, alpha) {
  const p = (hex || "#10B981").replace("#", "");
  const r = parseInt(p.slice(0, 2), 16) || 16, g = parseInt(p.slice(2, 4), 16) || 185, b = parseInt(p.slice(4, 6), 16) || 129;
  return `rgba(${r},${g},${b},${alpha})`;
}

function getPosterPalette(theme, colorA, colorB) {
  if (theme === "EDITORIAL_LIGHT") {
    return {
      bgTop: "#F7F9F8", bgMid: "#EFF4F2", bgBot: "#E6ECE9",
      glowL: "rgba(15,110,86,0.10)", glowR: "rgba(217,119,6,0.10)",
      frame: "rgba(15,110,86,0.28)", cardBg: "#FFFFFF", cardStroke: "rgba(15,23,42,0.12)",
      divider: "rgba(15,23,42,0.10)", text: "#0F1B24", textSub: "#334155", muted: "#64748B",
      accentA: "#0F6E56", accentB: "#0369A1", brandBg: "rgba(15,110,86,0.10)", brandStroke: "rgba(15,110,86,0.50)",
      brandText: "#0F6E56", gold: "#D97706", goldSoft: "rgba(217,119,6,0.12)", goldText: "#B45309",
      bannerA: "#0F6E56", bannerB: "#0D9488", bannerText: "#FFFFFF", isLight: true
    };
  }
  if (theme === "TEAM_DUEL") {
    const cA = colorA || "#10B981", cB = colorB || "#06B6D4";
    return {
      bgTop: blendHex("#081018", cA, 0.42), bgMid: "#0B1622", bgBot: blendHex("#081018", cB, 0.42),
      glowL: hexAlpha(cA, 0.32), glowR: hexAlpha(cB, 0.32),
      frame: hexAlpha(cA, 0.50), cardBg: "rgba(11,23,34,0.88)", cardStroke: "rgba(255,255,255,0.20)",
      divider: "rgba(255,255,255,0.16)", text: "#FFFFFF", textSub: "#E2EDF6", muted: "#A9C0D1",
      accentA: cA, accentB: cB, brandBg: "rgba(255,255,255,0.14)", brandStroke: "rgba(255,255,255,0.45)",
      brandText: "#FFFFFF", gold: "#FBBF24", goldSoft: "rgba(251,191,36,0.18)", goldText: "#FDE68A",
      bannerA: cA, bannerB: cB, bannerText: "#FFFFFF", isLight: false
    };
  }
  if (theme === "ROYAL_GOLD") {
    return {
      bgTop: "#0E0C08", bgMid: "#1B160C", bgBot: "#0A0906",
      glowL: "rgba(217,119,6,0.22)", glowR: "rgba(251,191,36,0.18)",
      frame: "rgba(245,158,11,0.55)", cardBg: "rgba(24,20,14,0.92)", cardStroke: "rgba(245,158,11,0.32)",
      divider: "rgba(245,158,11,0.22)", text: "#FEF3C7", textSub: "#EDE0C4", muted: "#BBA77C",
      accentA: "#FBBF24", accentB: "#D97706", brandBg: "rgba(245,158,11,0.16)", brandStroke: "rgba(251,191,36,0.65)",
      brandText: "#FDE68A", gold: "#FBBF24", goldSoft: "rgba(251,191,36,0.20)", goldText: "#FDE68A",
      bannerA: "#B45309", bannerB: "#D97706", bannerText: "#180F00", isLight: false
    };
  }
  return {
    bgTop: "#050D14", bgMid: "#0C1C29", bgBot: "#050B11",
    glowL: "rgba(16,185,129,0.20)", glowR: "rgba(245,158,11,0.16)",
    frame: "rgba(16,185,129,0.22)", cardBg: "rgba(15,31,44,0.94)", cardStroke: "rgba(255,255,255,0.16)",
    divider: "rgba(255,255,255,0.14)", text: "#F4F8FB", textSub: "#CFE0EC", muted: "#8FA9BC",
    accentA: colorA || "#10B981", accentB: colorB || "#22D3EE", brandBg: "rgba(16,185,129,0.14)", brandStroke: "rgba(16,185,129,0.52)",
    brandText: "#6EE7B7", gold: "#F59E0B", goldSoft: "rgba(245,158,11,0.18)", goldText: "#FCD34D",
    bannerA: "#059669", bannerB: "#B45309", bannerText: "#FFFFFF", isLight: false
  };
}

function rrect(ctx, x, y, w, h, r) {
  ctx.beginPath();
  if (ctx.roundRect) ctx.roundRect(x, y, w, h, r);
  else ctx.rect(x, y, w, h);
}

export async function renderMatchSummaryPoster(match, snap, options = {}) {
  if (document.fonts?.ready) {
    try { await document.fonts.ready; } catch (_) {}
  }
  const opts = {
    theme: options.theme || "BROADCAST_DARK",
    ratio: options.ratio || "PORTRAIT",
    showVenueAndToss: options.showVenueAndToss !== false,
    showMvp: options.showMvp !== false,
    showTopBatters: options.showTopBatters !== false,
    showTopBowlers: options.showTopBowlers !== false,
    showStatsStrip: options.showStatsStrip !== false,
    customTagline: String(options.customTagline || "").trim()
  };

  const i1 = snap?.innings1;
  const i2 = snap?.innings2;
  const colorFor = (name, code, fallback) => {
    const q = String(name || "").trim().toLowerCase();
    const qc = String(code || "").trim().toLowerCase();
    if (snap?.colorA && (q === String(match.teamA || "").trim().toLowerCase() || qc === String(match.teamACode || "").trim().toLowerCase())) return snap.colorA;
    if (snap?.colorB && (q === String(match.teamB || "").trim().toLowerCase() || qc === String(match.teamBCode || "").trim().toLowerCase())) return snap.colorB;
    return fallback;
  };
  const teamBName = i2?.bt || (i1?.bt === match.teamA ? match.teamB : match.teamA);
  const teamBCode = i2?.bc || (i1?.bc === match.teamACode ? match.teamBCode : match.teamACode);
  const p = getPosterPalette(
    opts.theme,
    colorFor(i1?.bt, i1?.bc, "#10B981"),
    colorFor(teamBName, teamBCode, "#22D3EE")
  );

  const isSquare = opts.ratio === "SQUARE";
  const maxBat = isSquare ? 2 : 4;
  const maxBowl = isSquare ? 2 : 3;
  const mvp = opts.showMvp ? computeMvpLeaderboard(match)[0] : null;
  const showInnDetails = opts.showTopBatters || opts.showTopBowlers;
  const inn1Rows = showInnDetails ? Math.max(1, Math.max(opts.showTopBatters ? (i1?.bat || []).slice(0, maxBat).length : 0, opts.showTopBowlers ? (i1?.bwl || []).slice(0, maxBowl).length : 0)) : 0;
  const inn1H = showInnDetails ? 108 + inn1Rows * 46 + 42 : 0;
  const inn2Rows = (i2 && showInnDetails) ? Math.max(1, Math.max(opts.showTopBatters ? (i2?.bat || []).slice(0, maxBat).length : 0, opts.showTopBowlers ? (i2?.bwl || []).slice(0, maxBowl).length : 0)) : 0;
  const inn2H = (i2 && showInnDetails) ? 108 + inn2Rows * 46 + 42 : 0;
  const tagH = opts.customTagline ? 42 : 0;
  const metaH = opts.showVenueAndToss ? 44 : 12;
  const mvpH = mvp ? (isSquare ? 132 : 152) : 0;
  const statsH = opts.showStatsStrip ? 116 : 0;

  const W = 1080;
  const PAD = 48;
  const neededH = 44 + 56 + tagH + 56 + metaH + 232 + 106 +
    (mvpH ? mvpH + 22 : 0) + (inn1H ? inn1H + 20 : 0) + (inn2H ? inn2H + 20 : 0) + statsH + 86;
  const H = isSquare ? Math.min(1480, Math.max(1080, neededH)) : Math.min(2200, Math.max(1220, neededH));

  const canvas = document.createElement("canvas");
  canvas.width = W;
  canvas.height = H;
  const ctx = canvas.getContext("2d");

  // Backdrop
  const bg = ctx.createLinearGradient(0, 0, W, H);
  bg.addColorStop(0, p.bgTop);
  bg.addColorStop(0.5, p.bgMid);
  bg.addColorStop(1, p.bgBot);
  ctx.fillStyle = bg;
  ctx.fillRect(0, 0, W, H);

  const gL = ctx.createRadialGradient(140, 120, 30, 140, 120, 520);
  gL.addColorStop(0, p.glowL); gL.addColorStop(1, "rgba(0,0,0,0)");
  ctx.fillStyle = gL; ctx.fillRect(0, 0, W, 680);

  const gR = ctx.createRadialGradient(W - 120, 220, 30, W - 120, 220, 480);
  gR.addColorStop(0, p.glowR); gR.addColorStop(1, "rgba(0,0,0,0)");
  ctx.fillStyle = gR; ctx.fillRect(0, 0, W, 760);

  // Subtle stadium arcs
  ctx.strokeStyle = p.isLight ? "rgba(15,23,42,0.05)" : "rgba(255,255,255,0.07)";
  ctx.lineWidth = 2;
  ctx.beginPath(); ctx.arc(W / 2, 440, 540, 0, Math.PI * 2); ctx.stroke();
  ctx.beginPath(); ctx.arc(W / 2, 440, 350, 0, Math.PI * 2); ctx.stroke();

  // Outer frame
  ctx.strokeStyle = p.frame;
  ctx.lineWidth = opts.theme === "ROYAL_GOLD" ? 3.5 : 2.5;
  rrect(ctx, 18, 18, W - 36, H - 36, 32); ctx.stroke();
  if (opts.theme === "ROYAL_GOLD") {
    ctx.strokeStyle = "rgba(245,158,11,0.36)"; ctx.lineWidth = 1.5;
    rrect(ctx, 28, 28, W - 56, H - 56, 26); ctx.stroke();
  }

  let y = 44;
  // Top brand pill
  ctx.fillStyle = p.brandBg; ctx.strokeStyle = p.brandStroke; ctx.lineWidth = 2;
  rrect(ctx, PAD, y, 250, 46, 23); ctx.fill(); ctx.stroke();
  ctx.fillStyle = p.brandText;
  ctx.beginPath(); ctx.arc(PAD + 28, y + 23, 7, 0, Math.PI * 2); ctx.fill();
  ctx.textAlign = "left";
  ctx.font = "800 26px 'Barlow Condensed', -apple-system, sans-serif";
  ctx.fillText("CREASELIVE", PAD + 48, y + 32);

  // Status pill
  const statusText = match.status === "COMPLETED" ? "FINAL RESULT" : (match.status === "INNINGS_BREAK" ? "INNINGS BREAK" : "LIVE SCORE");
  const statusColor = match.status === "COMPLETED" ? p.gold : (match.status === "INNINGS_BREAK" ? p.accentB : "#EF4444");
  ctx.font = "700 19px 'Plus Jakarta Sans', -apple-system, sans-serif";
  const stW = ctx.measureText(statusText).width + 38;
  ctx.fillStyle = hexAlpha(statusColor.startsWith("#") ? statusColor : "#F59E0B", 0.16);
  ctx.strokeStyle = hexAlpha(statusColor.startsWith("#") ? statusColor : "#F59E0B", 0.58);
  rrect(ctx, W - PAD - stW, y + 2, stW, 42, 21); ctx.fill(); ctx.stroke();
  ctx.textAlign = "center"; ctx.fillStyle = statusColor;
  ctx.fillText(statusText, W - PAD - stW / 2, y + 30);

  const fmtText = snap?.superOver ? `${match.format} • SO` : (match.format || "T20I");
  const fmtW = ctx.measureText(fmtText).width + 34;
  ctx.fillStyle = p.cardBg; ctx.strokeStyle = p.cardStroke;
  rrect(ctx, W - PAD - stW - 14 - fmtW, y + 2, fmtW, 42, 21); ctx.fill(); ctx.stroke();
  ctx.fillStyle = p.text;
  ctx.fillText(fmtText, W - PAD - stW - 14 - fmtW / 2, y + 30);
  y += 56;

  // Custom tagline
  ctx.textAlign = "left";
  if (opts.customTagline) {
    ctx.fillStyle = p.goldText;
    ctx.font = "700 22px 'Plus Jakarta Sans', -apple-system, sans-serif";
    ctx.fillText(`★ ${opts.customTagline.toUpperCase()}`, PAD, y + 26, W - PAD * 2);
    y += tagH;
  }

  // Title
  ctx.fillStyle = p.text;
  ctx.font = "800 54px 'Barlow Condensed', -apple-system, sans-serif";
  ctx.fillText(String(match.title || "MATCH").toUpperCase(), PAD, y + 46, W - PAD * 2);
  y += 56;

  // Venue & Toss
  if (opts.showVenueAndToss) {
    ctx.fillStyle = p.muted;
    ctx.font = "500 23px 'Plus Jakarta Sans', -apple-system, sans-serif";
    const metaParts = [match.venue || "International Ground"];
    if (match.tossWinner) metaParts.push(`Toss: ${match.tossWinner} chose to ${String(match.tossDecision || "bat").toLowerCase()}`);
    ctx.fillText(metaParts.join("  •  "), PAD, y + 22, W - PAD * 2);
    y += metaH;
  } else {
    y += 12;
  }

  // Winner detection
  const resLower = String(match.resultText || "").toLowerCase();
  const isNoWin = match.status !== "COMPLETED" || resLower.includes("tied") || resLower.includes("no result");
  let winnerName = null;
  if (!isNoWin && i2) {
    const tgt = Number(match.target || 0);
    if (tgt > 0 && (match.innings2Score || 0) >= tgt) winnerName = i2.bt;
    else if (tgt > 0 && (match.innings2Score || 0) < tgt - 1) winnerName = i1?.bt;
  }

  // Side-by-side VS Hero cards
  const gap = 22;
  const cardW = (W - PAD * 2 - gap) / 2;
  const cardH = 212;
  const drawHero = (x, code, name, score, overs, rr, accent, won) => {
    ctx.fillStyle = won ? blendHex(p.cardBg.startsWith("#") ? p.cardBg : "#0F1F2C", "#F59E0B", 0.16) : p.cardBg;
    ctx.strokeStyle = won ? p.gold : p.cardStroke;
    ctx.lineWidth = won ? 3.5 : 2;
    rrect(ctx, x, y, cardW, cardH, 26); ctx.fill(); ctx.stroke();

    ctx.fillStyle = hexAlpha(accent.startsWith("#") ? accent : "#10B981", 0.22);
    ctx.strokeStyle = accent; ctx.lineWidth = 2.5;
    ctx.beginPath(); ctx.arc(x + 48, y + 50, 29, 0, Math.PI * 2); ctx.fill(); ctx.stroke();
    ctx.textAlign = "center"; ctx.fillStyle = p.text;
    ctx.font = "800 24px 'Barlow Condensed', -apple-system, sans-serif";
    ctx.fillText(String(code || "TM").slice(0, 3).toUpperCase(), x + 48, y + 58);

    if (won) {
      ctx.fillStyle = p.gold;
      rrect(ctx, x + cardW - 118, y + 18, 100, 28, 14); ctx.fill();
      ctx.fillStyle = "#1A1100"; ctx.font = "800 13px 'Plus Jakarta Sans', sans-serif";
      ctx.fillText("★ WINNER", x + cardW - 68, y + 37);
    }

    ctx.textAlign = "left"; ctx.fillStyle = p.textSub;
    ctx.font = "700 22px 'Plus Jakarta Sans', -apple-system, sans-serif";
    ctx.fillText(String(name || "").toUpperCase(), x + 88, y + 58, cardW - (won ? 218 : 108));

    ctx.fillStyle = won && !p.isLight ? "#FDE68A" : p.text;
    ctx.font = "900 72px 'Barlow Condensed', -apple-system, sans-serif";
    ctx.fillText(score, x + 26, y + 154, cardW - 52);

    ctx.fillStyle = p.muted; ctx.font = "500 21px 'Plus Jakarta Sans', sans-serif";
    ctx.fillText(overs, x + 26, y + 190, cardW * 0.56);
    if (rr) {
      ctx.textAlign = "right"; ctx.fillStyle = accent;
      ctx.font = "700 19px 'JetBrains Mono', monospace";
      ctx.fillText(rr, x + cardW - 24, y + 190, cardW * 0.42);
    }
  };
  drawHero(PAD, i1?.bc || match.teamACode, i1?.bt || match.teamA, `${match.innings1Score || 0}/${match.innings1Wickets || 0}`, `(${oversText(match.innings1Balls || 0)} ov)`, `RR ${runRate(match.innings1Score || 0, match.innings1Balls || 0)}`, p.accentA, Boolean(winnerName && winnerName === i1?.bt));
  drawHero(PAD + cardW + gap, teamBCode, teamBName, i2 ? `${match.innings2Score || 0}/${match.innings2Wickets || 0}` : "—", i2 ? `(${oversText(match.innings2Balls || 0)} ov)` : "Yet to bat", i2 ? `RR ${runRate(match.innings2Score || 0, match.innings2Balls || 0)}` : "", p.accentB, Boolean(winnerName && winnerName === i2?.bt));

  // Center VS pill
  ctx.fillStyle = p.bgMid; ctx.strokeStyle = p.gold; ctx.lineWidth = 3;
  ctx.beginPath(); ctx.arc(W / 2, y + cardH / 2, 26, 0, Math.PI * 2); ctx.fill(); ctx.stroke();
  ctx.textAlign = "center"; ctx.fillStyle = p.goldText;
  ctx.font = "800 22px 'Barlow Condensed', sans-serif";
  ctx.fillText("VS", W / 2, y + cardH / 2 + 8);
  y += 232;

  // Result Banner
  const bGrad = ctx.createLinearGradient(PAD, y, W - PAD, y + 84);
  bGrad.addColorStop(0, p.bannerA); bGrad.addColorStop(1, p.bannerB);
  ctx.fillStyle = bGrad;
  rrect(ctx, PAD, y, W - PAD * 2, 84, 22); ctx.fill();
  ctx.textAlign = "center"; ctx.fillStyle = p.bannerText;
  ctx.font = "800 35px 'Barlow Condensed', -apple-system, sans-serif";
  const rText = String(match.resultText || match.status || "LIVE").toUpperCase();
  ctx.fillText(match.status === "COMPLETED" ? `🏆  ${rText}` : rText, W / 2, y + 54, W - PAD * 2 - 48);
  y += 106;

  // MVP Card
  if (mvp) {
    ctx.fillStyle = p.cardBg; ctx.strokeStyle = p.gold; ctx.lineWidth = 2.5;
    rrect(ctx, PAD, y, W - PAD * 2, mvpH, 24); ctx.fill(); ctx.stroke();
    ctx.fillStyle = p.goldSoft;
    ctx.beginPath(); ctx.arc(PAD + 68, y + mvpH / 2, 40, 0, Math.PI * 2); ctx.fill(); ctx.stroke();
    ctx.textAlign = "center"; ctx.fillStyle = p.goldText; ctx.font = "700 34px sans-serif";
    ctx.fillText("🏆", PAD + 68, y + mvpH / 2 + 12);

    ctx.textAlign = "left"; ctx.fillStyle = p.goldText;
    ctx.font = "700 18px 'Plus Jakarta Sans', sans-serif";
    ctx.fillText(match.status === "COMPLETED" ? "PLAYER OF THE MATCH" : "CURRENT MVP • IMPACT LEADER", PAD + 132, y + 42);
    ctx.fillStyle = p.text;
    ctx.font = "800 44px 'Barlow Condensed', sans-serif";
    ctx.fillText(`${mvp.name} (${mvp.teamCode})`, PAD + 132, y + 90, W - PAD * 2 - 310);
    ctx.fillStyle = p.textSub;
    ctx.font = "500 22px 'Plus Jakarta Sans', sans-serif";
    ctx.fillText(mvp.summary, PAD + 132, y + 122, W - PAD * 2 - 310);

    ctx.fillStyle = p.goldSoft;
    rrect(ctx, W - PAD - 160, y + mvpH / 2 - 36, 134, 72, 18); ctx.fill();
    ctx.textAlign = "center"; ctx.fillStyle = p.goldText;
    ctx.font = "800 32px 'JetBrains Mono', monospace";
    ctx.fillText(String(Math.round(mvp.points)), W - PAD - 93, y + mvpH / 2 + 4);
    ctx.font = "700 12px 'Plus Jakarta Sans', sans-serif";
    ctx.fillText("IMPACT PTS", W - PAD - 93, y + mvpH / 2 + 25);
    y += mvpH + 22;
  }

  // Innings details card
  const drawInnings = (title, inn, height, accent) => {
    ctx.fillStyle = p.cardBg; ctx.strokeStyle = p.cardStroke; ctx.lineWidth = 1.6;
    rrect(ctx, PAD, y, W - PAD * 2, height, 22); ctx.fill(); ctx.stroke();
    ctx.fillStyle = accent; rrect(ctx, PAD + 12, y + 18, 8, 40, 4); ctx.fill();

    ctx.textAlign = "left"; ctx.fillStyle = p.text;
    ctx.font = "800 30px 'Barlow Condensed', sans-serif";
    ctx.fillText(`${title}  •  ${String(inn.bt || "").toUpperCase()}`, PAD + 32, y + 48, 600);
    ctx.textAlign = "right"; ctx.fillStyle = accent;
    ctx.font = "800 32px 'Barlow Condensed', sans-serif";
    ctx.fillText(`${inn.r || 0}/${inn.w || 0}  (${oversText(inn.lb || 0)} ov)`, W - PAD - 26, y + 48);

    ctx.strokeStyle = p.divider; ctx.lineWidth = 1.4;
    ctx.beginPath(); ctx.moveTo(PAD + 26, y + 66); ctx.lineTo(W - PAD - 26, y + 66); ctx.stroke();

    const both = opts.showTopBatters && opts.showTopBowlers;
    const midX = W / 2 + 10;
    if (both) {
      ctx.beginPath(); ctx.moveTo(midX, y + 80); ctx.lineTo(midX, y + height - 46); ctx.stroke();
    }

    if (opts.showTopBatters) {
      const lS = PAD + 28, lR = both ? midX - 24 : W - PAD - 28;
      ctx.fillStyle = p.muted; ctx.font = "700 15px 'Plus Jakarta Sans', sans-serif";
      ctx.textAlign = "left"; ctx.fillText("TOP BATTERS", lS, y + 92);
      ctx.textAlign = "right"; ctx.fillText("R (B)", lR, y + 92);
      const topB = [...(inn.bat || [])].sort((a, b) => (b.r || 0) - (a.r || 0) || (a.b || 0) - (b.b || 0)).slice(0, maxBat);
      let ry = y + 126;
      topB.forEach((b) => {
        const star = !b.out && (b.nm === inn.sn || b.nm === inn.nsn) ? "*" : "";
        const sr = (b.b || 0) > 0 ? Math.round(((b.r || 0) * 100) / b.b) : 0;
        ctx.textAlign = "left"; ctx.fillStyle = p.text; ctx.font = "600 20px 'Plus Jakarta Sans', sans-serif";
        ctx.fillText(`${b.nm || ""}${star}`, lS, ry, lR - lS - 110);
        ctx.textAlign = "right"; ctx.font = "700 19px 'JetBrains Mono', monospace";
        ctx.fillText(`${b.r || 0} (${b.b || 0})`, lR, ry);
        ctx.textAlign = "left"; ctx.fillStyle = p.muted; ctx.font = "500 14px 'Plus Jakarta Sans', sans-serif";
        ctx.fillText(`${b.f4 || 0}×4  ${b.f6 || 0}×6  SR ${sr}`, lS, ry + 18);
        ry += 46;
      });
    }

    if (opts.showTopBowlers) {
      const rS = both ? midX + 20 : PAD + 28, rR = W - PAD - 28;
      ctx.fillStyle = p.muted; ctx.font = "700 15px 'Plus Jakarta Sans', sans-serif";
      ctx.textAlign = "left"; ctx.fillText("TOP BOWLERS", rS, y + 92);
      ctx.textAlign = "right"; ctx.fillText("W-R (OV)", rR, y + 92);
      const topBw = [...(inn.bwl || [])].sort((a, b) => (b.w || 0) - (a.w || 0) || (a.r || 0) - (b.r || 0)).slice(0, maxBowl);
      let by = y + 126;
      topBw.forEach((bw) => {
        const ec = (bw.lb || 0) > 0 ? ((bw.r || 0) / (bw.lb / 6)).toFixed(1) : "0.0";
        ctx.textAlign = "left"; ctx.fillStyle = p.text; ctx.font = "600 20px 'Plus Jakarta Sans', sans-serif";
        ctx.fillText(String(bw.nm || ""), rS, by, rR - rS - 140);
        ctx.textAlign = "right"; ctx.fillStyle = (bw.w || 0) > 0 ? (p.isLight ? "#B91C1C" : "#FCA5A5") : p.text;
        ctx.font = "700 19px 'JetBrains Mono', monospace";
        ctx.fillText(`${bw.w || 0}-${bw.r || 0} (${oversText(bw.lb || 0)})`, rR, by);
        ctx.textAlign = "left"; ctx.fillStyle = p.muted; ctx.font = "500 14px 'Plus Jakarta Sans', sans-serif";
        ctx.fillText(`Econ ${ec}  •  M ${bw.m || 0}`, rS, by + 18);
        by += 46;
      });
    }

    const ex = (inn.wd || 0) + (inn.nb || 0) + (inn.by || 0) + (inn.lby || 0) + (inn.pen || 0);
    ctx.strokeStyle = p.divider; ctx.lineWidth = 1.2;
    ctx.beginPath(); ctx.moveTo(PAD + 26, y + height - 38); ctx.lineTo(W - PAD - 26, y + height - 38); ctx.stroke();
    ctx.textAlign = "left"; ctx.fillStyle = p.muted; ctx.font = "500 16px 'Plus Jakarta Sans', sans-serif";
    ctx.fillText(`Extras: ${ex} (wd ${inn.wd || 0}, nb ${inn.nb || 0}, b ${inn.by || 0}, lb ${inn.lby || 0})  •  CRR ${runRate(inn.r || 0, inn.lb || 0)}`, PAD + 28, y + height - 14, W - PAD * 2 - 56);
    y += height + 20;
  };

  if (showInnDetails && i1) drawInnings("1ST INNINGS", i1, inn1H, p.accentA);
  if (showInnDetails && i2) drawInnings("2ND INNINGS", i2, inn2H, p.accentB);

  // Stats strip
  if (opts.showStatsStrip) {
    const allBat = [...(i1?.bat || []), ...(i2?.bat || [])];
    const ex1 = i1 ? (i1.wd || 0) + (i1.nb || 0) + (i1.by || 0) + (i1.lby || 0) + (i1.pen || 0) : 0;
    const ex2 = i2 ? (i2.wd || 0) + (i2.nb || 0) + (i2.by || 0) + (i2.lby || 0) + (i2.pen || 0) : 0;
    const tiles = [
      ["TOTAL RUNS", String((match.innings1Score || 0) + (match.innings2Score || 0)), p.accentA],
      ["WICKETS", String((match.innings1Wickets || 0) + (match.innings2Wickets || 0)), p.isLight ? "#B91C1C" : "#FCA5A5"],
      ["FOURS", String(allBat.reduce((s, b) => s + (b.f4 || 0), 0)), p.accentB],
      ["SIXES", String(allBat.reduce((s, b) => s + (b.f6 || 0), 0)), p.goldText],
      ["EXTRAS", String(ex1 + ex2), p.accentA]
    ];
    const tGap = 14, tW = (W - PAD * 2 - tGap * 4) / 5;
    tiles.forEach(([lbl, val, col], idx) => {
      const tx = PAD + idx * (tW + tGap);
      ctx.fillStyle = p.cardBg; ctx.strokeStyle = p.cardStroke; ctx.lineWidth = 1.4;
      rrect(ctx, tx, y, tW, 96, 18); ctx.fill(); ctx.stroke();
      ctx.textAlign = "center"; ctx.fillStyle = col;
      ctx.font = "800 38px 'Barlow Condensed', sans-serif";
      ctx.fillText(val, tx + tW / 2, y + 52);
      ctx.fillStyle = p.muted; ctx.font = "700 13px 'Plus Jakarta Sans', sans-serif";
      ctx.fillText(lbl, tx + tW / 2, y + 78);
    });
  }

  // Footer
  ctx.strokeStyle = p.divider; ctx.lineWidth = 1.4;
  ctx.beginPath(); ctx.moveTo(PAD, H - 72); ctx.lineTo(W - PAD, H - 72); ctx.stroke();
  ctx.textAlign = "left"; ctx.fillStyle = p.textSub;
  ctx.font = "700 18px 'Plus Jakarta Sans', sans-serif";
  ctx.fillText("Scored live with CreaseLive  •  MCC International Rules", PAD, H - 42);
  ctx.textAlign = "right"; ctx.fillStyle = p.muted;
  ctx.font = "500 16px 'Plus Jakarta Sans', sans-serif";
  ctx.fillText(new Date().toLocaleDateString(undefined, { day: "2-digit", month: "short", year: "numeric" }), W - PAD, H - 42);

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

export async function renderFullScorecardPoster(match, snap) {
  const inningsList = [snap?.innings1, snap?.innings2].filter(Boolean);
  const W = 1080;
  const rowH = 38;
  let totalH = 260;
  for (const inn of inningsList) {
    const batRows = Math.min(12, (inn.bat || []).length);
    const bwlRows = Math.min(10, (inn.bwl || []).length);
    totalH += 135 + (batRows + 2) * rowH + 60 + (bwlRows + 1) * rowH + 64;
  }
  totalH += 90;

  const canvas = document.createElement("canvas");
  canvas.width = W;
  canvas.height = totalH;
  const ctx = canvas.getContext("2d");

  ctx.fillStyle = "#F8FAF9";
  ctx.fillRect(0, 0, W, totalH);

  const primary = snap?.colorA || "#0F6E56";
  const colorFor = (name, code, fallback) => {
    const q = String(name || "").trim().toLowerCase();
    const qc = String(code || "").trim().toLowerCase();
    if (snap?.colorA && (q === String(match.teamA || "").trim().toLowerCase() || qc === String(match.teamACode || "").trim().toLowerCase())) return snap.colorA;
    if (snap?.colorB && (q === String(match.teamB || "").trim().toLowerCase() || qc === String(match.teamBCode || "").trim().toLowerCase())) return snap.colorB;
    return fallback;
  };

  // Header band
  ctx.fillStyle = primary;
  ctx.fillRect(0, 0, W, 196);
  ctx.textAlign = "left";
  ctx.fillStyle = "rgba(255,255,255,0.82)";
  ctx.font = "700 22px -apple-system, BlinkMacSystemFont, sans-serif";
  const topMeta = `CREASELIVE FULL SCORECARD${snap?.series ? `  •  ${snap.series.toUpperCase()}` : ""}`;
  ctx.fillText(topMeta, 56, 56, W - 112);

  ctx.fillStyle = "#FFFFFF";
  ctx.font = "800 44px 'Plus Jakarta Sans', -apple-system, sans-serif";
  ctx.fillText(String(match.title || "Match"), 56, 114, W - 112);

  ctx.fillStyle = "rgba(255,255,255,0.92)";
  ctx.font = "500 24px -apple-system, BlinkMacSystemFont, sans-serif";
  ctx.fillText(`${match.format || "T20I"}  •  ${match.venue || ""}  •  ${match.resultText || ""}`, 56, 158, W - 112);

  let y = 236;
  for (const inn of inningsList) {
    const acc = colorFor(inn.bt, inn.bc, inn.n === 1 ? "#0F6E56" : "#0369A1");
    // Innings card title bar
    ctx.fillStyle = "#FFFFFF";
    ctx.strokeStyle = "#E1E7E4";
    ctx.lineWidth = 2;
    ctx.beginPath();
    if (ctx.roundRect) ctx.roundRect(44, y, W - 88, 66, 14);
    else ctx.rect(44, y, W - 88, 66);
    ctx.fill();
    ctx.stroke();

    ctx.fillStyle = acc;
    ctx.beginPath();
    ctx.arc(76, y + 33, 9, 0, Math.PI * 2);
    ctx.fill();

    ctx.textAlign = "left";
    ctx.fillStyle = "#141A18";
    ctx.font = "700 28px -apple-system, BlinkMacSystemFont, sans-serif";
    ctx.fillText(`${inn.n === 1 ? "1st Innings" : "2nd Innings"} — ${inn.bt}`, 100, y + 43, 560);

    ctx.textAlign = "right";
    ctx.fillStyle = acc;
    ctx.font = "800 28px 'JetBrains Mono', monospace";
    ctx.fillText(`${inn.r}/${inn.w} (${oversText(inn.lb)} ov • RR ${runRate(inn.r, inn.lb)})`, W - 68, y + 43, 380);
    y += 96;

    // Batting header
    const colName = 56, colDesc = 330, colR = 720, colB = 795, col4 = 865, col6 = 930, colSR = W - 56;
    ctx.fillStyle = "#5C6662";
    ctx.font = "700 18px -apple-system, BlinkMacSystemFont, sans-serif";
    ctx.textAlign = "left";
    ctx.fillText("BATTER", colName, y);
    ctx.fillText("DISMISSAL", colDesc, y);
    ctx.textAlign = "right";
    ctx.fillText("R", colR, y);
    ctx.fillText("B", colB, y);
    ctx.fillText("4s", col4, y);
    ctx.fillText("6s", col6, y);
    ctx.fillText("SR", colSR, y);
    y += 12;
    ctx.strokeStyle = "#D4DCD8";
    ctx.lineWidth = 1.5;
    ctx.beginPath(); ctx.moveTo(56, y); ctx.lineTo(W - 56, y); ctx.stroke();
    y += 28;

    for (const b of (inn.bat || []).slice(0, 12)) {
      const sr = (b.b || 0) > 0 ? (((b.r || 0) * 100) / b.b).toFixed(1) : "0.0";
      ctx.textAlign = "left";
      ctx.fillStyle = "#141A18";
      ctx.font = "700 21px -apple-system, BlinkMacSystemFont, sans-serif";
      ctx.fillText(String(b.nm || ""), colName, y, 260);
      ctx.fillStyle = "#64746E";
      ctx.font = "500 18px -apple-system, BlinkMacSystemFont, sans-serif";
      ctx.fillText(b.out ? String(b.dt || "out") : "not out", colDesc, y, 330);
      ctx.textAlign = "right";
      ctx.fillStyle = "#141A18";
      ctx.font = "700 21px 'JetBrains Mono', monospace";
      ctx.fillText(String(b.r || 0), colR, y);
      ctx.fillStyle = "#5C6662";
      ctx.font = "500 20px 'JetBrains Mono', monospace";
      ctx.fillText(String(b.b || 0), colB, y);
      ctx.fillText(String(b.f4 || 0), col4, y);
      ctx.fillText(String(b.f6 || 0), col6, y);
      ctx.fillText(sr, colSR, y);
      y += rowH;
    }

    const ex = (inn.wd || 0) + (inn.nb || 0) + (inn.by || 0) + (inn.lby || 0) + (inn.pen || 0);
    ctx.textAlign = "left";
    ctx.fillStyle = "#5C6662";
    ctx.font = "600 19px -apple-system, BlinkMacSystemFont, sans-serif";
    ctx.fillText(`Extras: ${ex} (wd ${inn.wd || 0}, nb ${inn.nb || 0}, b ${inn.by || 0}, lb ${inn.lby || 0})`, colName, y, 700);
    ctx.textAlign = "right";
    ctx.fillStyle = "#141A18";
    ctx.font = "800 22px 'JetBrains Mono', monospace";
    ctx.fillText(`TOTAL ${inn.r}/${inn.w}`, colSR, y);
    y += 50;

    // Bowling header
    const bO = 720, bM = 795, bR = 865, bW = 930, bE = W - 56;
    ctx.fillStyle = "#5C6662";
    ctx.font = "700 18px -apple-system, BlinkMacSystemFont, sans-serif";
    ctx.textAlign = "left";
    ctx.fillText("BOWLER", colName, y);
    ctx.textAlign = "right";
    ctx.fillText("O", bO, y);
    ctx.fillText("M", bM, y);
    ctx.fillText("R", bR, y);
    ctx.fillText("W", bW, y);
    ctx.fillText("ECON", bE, y);
    y += 12;
    ctx.beginPath(); ctx.moveTo(56, y); ctx.lineTo(W - 56, y); ctx.stroke();
    y += 28;

    for (const bw of (inn.bwl || []).slice(0, 10)) {
      const ec = (bw.lb || 0) > 0 ? ((bw.r || 0) / (bw.lb / 6)).toFixed(2) : "0.00";
      ctx.textAlign = "left";
      ctx.fillStyle = "#141A18";
      ctx.font = "700 21px -apple-system, BlinkMacSystemFont, sans-serif";
      ctx.fillText(String(bw.nm || ""), colName, y, 420);
      ctx.textAlign = "right";
      ctx.fillStyle = "#5C6662";
      ctx.font = "500 20px 'JetBrains Mono', monospace";
      ctx.fillText(oversText(bw.lb || 0), bO, y);
      ctx.fillText(String(bw.m || 0), bM, y);
      ctx.fillText(String(bw.r || 0), bR, y);
      ctx.fillStyle = "#141A18";
      ctx.font = "700 21px 'JetBrains Mono', monospace";
      ctx.fillText(String(bw.w || 0), bW, y);
      ctx.fillStyle = "#5C6662";
      ctx.font = "500 20px 'JetBrains Mono', monospace";
      ctx.fillText(ec, bE, y);
      y += rowH;
    }
    y += 42;
  }

  ctx.textAlign = "center";
  ctx.fillStyle = "#7D8A85";
  ctx.font = "600 20px -apple-system, BlinkMacSystemFont, sans-serif";
  ctx.fillText("Scored live on CreaseLive" + (snap?.dlsTarget > 0 ? ` • DLS Target ${snap.dlsTarget} (${snap.dlsOvers} ov)` : ""), W / 2, totalH - 36);

  const dataUrl = canvas.toDataURL("image/png");
  const blob = await new Promise((resolve) => canvas.toBlob(resolve, "image/png"));
  return { dataUrl, blob };
}
