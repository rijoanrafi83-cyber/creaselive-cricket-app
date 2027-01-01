// All CreaseLive modal sheets matching Android dialogs (New Match, Squads, Wicket, Extras, DRS, Wagon Wheel, Bowler, Replace, 2nd Inn, Super Over, Profile, Log Stat, Stream, Rules, Poster Share, Guest Sync).
import {
  MATCH_FORMATS, MATCH_PRESETS, SHOT_ZONES, PLAYER_ROLES, BATTING_STYLES, BOWLING_STYLES, MCC_RULES
} from "./i18n.js";
import {
  allowedWicketTypes, makeCode, normalizeSquad, oversText, formatShareSummary, decodeSnapshot,
  activeInnings, runRate, extrasTotal, winProbabilityBatting, computeHeadToHead,
  TEAM_COLOR_PALETTE, computeDls, cricketOversToDecimal, availableSeriesNames, computeSeriesStandings
} from "./engine.js";
import {
  el, svgIcon, livePulseBadge, winProbabilityBar, renderMatchSummaryPoster, renderFullScorecardPoster, shareTextOrCopy, POSTER_THEMES
} from "./charts.js";
import {
  TOURNAMENT_TYPES, normalizeTournamentType, generateKnockoutBracketFixtures,
  resolveKnockoutBracket, computeTournamentStandings, mergeRoundRobinFixtures
} from "./tournaments.js";

const modalRoot = () => document.getElementById("modal-root");

const onModalEsc = (e) => { if (e.key === "Escape") closeModal(); };

export function closeModal() {
  document.removeEventListener("keydown", onModalEsc);
  const root = modalRoot();
  if (!root) return;
  root.classList.add("hidden");
  while (root.firstChild) root.removeChild(root.firstChild);
  window.dispatchEvent(new CustomEvent("creaslive:modal-closed"));
}

export function openModal(title, bodyNode, footerNodes = [], wide = false) {
  const root = modalRoot();
  if (!root) return;
  while (root.firstChild) root.removeChild(root.firstChild);
  const backdrop = el("div", {
    className: "modal-backdrop",
    onClick: (e) => { if (e.target === backdrop) closeModal(); }
  });
  const sheet = el("div", { className: wide ? "modal-sheet modal-wide" : "modal-sheet", role: "dialog", "aria-modal": "true" }, [
    el("div", { className: "modal-header" }, [
      el("h3", { text: title }),
      el("button", { type: "button", className: "icon-btn", "aria-label": "Close", onClick: closeModal }, [svgIcon("close", 20)])
    ]),
    el("div", { className: "modal-body" }, [bodyNode]),
    footerNodes.length ? el("div", { className: "modal-footer" }, footerNodes) : null
  ]);
  backdrop.appendChild(sheet);
  root.appendChild(backdrop);
  root.classList.remove("hidden");
  document.addEventListener("keydown", onModalEsc);
}

function field(labelText, inputNode) {
  return el("label", { className: "field" }, [
    el("span", { className: "field-label", text: labelText }),
    inputNode
  ]);
}

function chipRow(items, selected, onSelect, labelFn = (x) => x, keyFn = (x) => x) {
  const wrap = el("div", { className: "chip-row" });
  items.forEach((it) => {
    const k = keyFn(it);
    wrap.appendChild(el("button", {
      type: "button",
      className: k === selected ? "chip chip-active" : "chip",
      text: labelFn(it),
      onClick: () => onSelect(k)
    }));
  });
  return wrap;
}

export function openConfirmModal({ title, body, confirmLabel = "Confirm", cancelLabel = "Cancel", destructive = false, onConfirm }) {
  openModal(
    title,
    el("p", { className: "muted", text: body }),
    [
      el("button", { type: "button", className: "btn btn-ghost", text: cancelLabel, onClick: closeModal }),
      el("button", {
        type: "button",
        className: destructive ? "btn btn-danger" : "btn btn-primary",
        text: confirmLabel,
        onClick: () => { closeModal(); onConfirm?.(); }
      })
    ]
  );
}

export function openRulesModal(t) {
  const body = el("div", { className: "stack-xs" },
    MCC_RULES.map(([heading, desc], i) =>
      el("div", { className: "rule-item row-gap", style: { alignItems: "flex-start" } }, [
        el("span", { className: "rule-num mono", text: String(i + 1).padStart(2, "0") }),
        el("div", { className: "stack-0 min-w-0", style: { flex: "1" } }, [
          el("strong", { className: "small", text: heading }),
          el("p", { className: "muted tiny", text: desc })
        ])
      ])
    )
  );
  openModal(t.mccRules || "MCC International Rules", body, [
    el("button", { type: "button", className: "btn btn-primary", text: t.close || "Close", onClick: closeModal })
  ]);
}

export function openGuestSyncOfferModal({ t, guestMatchCount, onSync, onSkip }) {
  const extra = guestMatchCount > 0 ? ` (${guestMatchCount} local match${guestMatchCount === 1 ? "" : "es"})` : "";
  openModal(
    t.syncOfferTitle,
    el("p", { className: "muted", text: `${t.syncOfferBody}${extra}` }),
    [
      el("button", { type: "button", className: "btn btn-ghost", text: t.skip, onClick: () => { closeModal(); onSkip?.(); } }),
      el("button", { type: "button", className: "btn btn-primary", text: t.syncToCloud, onClick: () => { closeModal(); onSync?.(); } })
    ]
  );
}

const POSTER_THEME_SWATCHES = {
  BROADCAST_DARK: "linear-gradient(135deg, #050D14 0%, #0D2832 55%, #10B981 100%)",
  EDITORIAL_LIGHT: "linear-gradient(135deg, #F7F9F8 0%, #DDEAE5 55%, #0F6E56 100%)",
  TEAM_DUEL: "linear-gradient(135deg, #0EA5E9 0%, #0B1622 50%, #F59E0B 100%)",
  ROYAL_GOLD: "linear-gradient(135deg, #1B160C 0%, #78350F 55%, #FBBF24 100%)"
};
const POSTER_TAGLINE_PRESETS = ["Final", "Champions!", "Match Result", "Thriller Finish", "League Match"];

export function openMatchSummaryShareModal({ match, snap, t, showToast }) {
  const defaultOpts = () => ({
    theme: "BROADCAST_DARK",
    ratio: "PORTRAIT",
    showVenueAndToss: true,
    showMvp: true,
    showTopBatters: true,
    showTopBowlers: true,
    showStatsStrip: true,
    customTagline: ""
  });
  let opts = defaultOpts();
  let activeEditorTab = "style"; // style | sections | text
  let latest = { dataUrl: "", blob: null };
  let renderSeq = 0;

  const metaLine = el("span", { className: "tiny muted" });
  const previewWrap = el("div", { className: "poster-preview-wrap" }, [
    el("div", { className: "poster-loading muted small", text: "Generating broadcast summary poster…" })
  ]);
  const tabBar = el("div", { className: "seg-3" });
  const controlsWrap = el("div", { className: "poster-controls" });
  const taglineIn = el("input", {
    type: "text",
    className: "input",
    maxlength: 48,
    placeholder: "e.g. Weekend Cup Final"
  });
  const countLabel = el("span", { className: "tiny muted", text: "0/48 characters" });
  let tagTimer = null;
  taglineIn.addEventListener("input", () => {
    opts.customTagline = taglineIn.value;
    countLabel.textContent = `${taglineIn.value.length}/48 characters`;
    clearTimeout(tagTimer);
    tagTimer = setTimeout(() => { regenerate(); }, 160);
  });

  const downloadLink = el("a", {
    href: "#",
    download: `${(match.teamACode || "match")}_vs_${(match.teamBCode || "live")}.png`,
    className: "btn btn-ghost btn-sm",
    text: "Save PNG"
  });

  const updateMeta = () => {
    const th = POSTER_THEMES.find((x) => x.id === opts.theme)?.label || "Broadcast Dark";
    metaLine.textContent = `${th} • ${opts.ratio === "SQUARE" ? "1080×1080 Post" : "1080×1350 Story"}`;
  };

  const renderTabs = () => {
    while (tabBar.firstChild) tabBar.removeChild(tabBar.firstChild);
    [["style", "Style"], ["sections", "Sections"], ["text", "Text"]].forEach(([k, label]) => {
      tabBar.appendChild(el("button", {
        type: "button",
        className: activeEditorTab === k ? "seg-opt active" : "seg-opt",
        text: label,
        onClick: () => { activeEditorTab = k; renderTabs(); renderControls(); }
      }));
    });
  };

  const renderControls = () => {
    updateMeta();
    while (controlsWrap.firstChild) controlsWrap.removeChild(controlsWrap.firstChild);

    if (activeEditorTab === "style") {
      controlsWrap.appendChild(el("span", { className: "field-label", text: "Theme" }));
      controlsWrap.appendChild(el("div", { className: "poster-theme-grid" }, POSTER_THEMES.map((th) => el("button", {
        type: "button",
        className: opts.theme === th.id ? "poster-theme-card active" : "poster-theme-card",
        onClick: () => { opts.theme = th.id; renderControls(); regenerate(); }
      }, [
        el("div", { className: "poster-swatch-bar", style: { background: POSTER_THEME_SWATCHES[th.id] || POSTER_THEME_SWATCHES.BROADCAST_DARK } }),
        el("span", { className: "tiny bold", text: th.label })
      ]))));

      controlsWrap.appendChild(el("span", { className: "field-label", text: "Aspect Ratio" }));
      controlsWrap.appendChild(el("div", { className: "grid-2" }, [
        ["PORTRAIT", "4:5 Portrait", "1080×1350 • Story"],
        ["SQUARE", "1:1 Square", "1080×1080 • Post"]
      ].map(([id, title, sub]) => el("button", {
        type: "button",
        className: opts.ratio === id ? "poster-ratio-card active" : "poster-ratio-card",
        onClick: () => { opts.ratio = id; renderControls(); regenerate(); }
      }, [
        el("strong", { className: "tiny", text: title }),
        el("span", { className: "tiny", style: { opacity: "0.8" }, text: sub })
      ]))));
      return;
    }

    if (activeEditorTab === "sections") {
      const isFull = opts.showVenueAndToss && opts.showMvp && opts.showTopBatters && opts.showTopBowlers && opts.showStatsStrip;
      const isCompact = !opts.showVenueAndToss && opts.showMvp && opts.showTopBatters && opts.showTopBowlers && !opts.showStatsStrip;
      const isMinimal = !opts.showVenueAndToss && !opts.showMvp && !opts.showTopBatters && !opts.showTopBowlers && !opts.showStatsStrip;
      controlsWrap.appendChild(el("div", { className: "row-gap wrap", style: { gap: "6px" } }, [
        el("button", {
          type: "button",
          className: isFull ? "chip active" : "chip",
          text: "Full Card",
          onClick: () => {
            Object.assign(opts, { showVenueAndToss: true, showMvp: true, showTopBatters: true, showTopBowlers: true, showStatsStrip: true });
            renderControls(); regenerate();
          }
        }),
        el("button", {
          type: "button",
          className: isCompact ? "chip active" : "chip",
          text: "Compact",
          onClick: () => {
            Object.assign(opts, { showVenueAndToss: false, showMvp: true, showTopBatters: true, showTopBowlers: true, showStatsStrip: false });
            renderControls(); regenerate();
          }
        }),
        el("button", {
          type: "button",
          className: isMinimal ? "chip active" : "chip",
          text: "Score Only",
          onClick: () => {
            Object.assign(opts, { showVenueAndToss: false, showMvp: false, showTopBatters: false, showTopBowlers: false, showStatsStrip: false });
            renderControls(); regenerate();
          }
        })
      ]));

      const rows = [
        ["showVenueAndToss", "Venue & Toss", "Stadium name and toss summary"],
        ["showMvp", "Player of the Match", "MVP highlight badge & points"],
        ["showTopBatters", "Top Batters", "Leading scorers from both innings"],
        ["showTopBowlers", "Top Bowlers", "Best bowling figures & economy"],
        ["showStatsStrip", "Stats Strip", "Fours, sixes, run rate & extras"]
      ];
      rows.forEach(([key, title, sub]) => {
        const chk = el("input", { type: "checkbox", checked: Boolean(opts[key]) });
        chk.addEventListener("change", () => { opts[key] = chk.checked; renderControls(); regenerate(); });
        controlsWrap.appendChild(el("label", { className: "poster-toggle-row" }, [
          el("div", { className: "stack-0" }, [
            el("strong", { className: "small", text: title }),
            el("span", { className: "tiny muted", text: sub })
          ]),
          chk
        ]));
      });
      return;
    }

    taglineIn.value = opts.customTagline;
    countLabel.textContent = `${(opts.customTagline || "").length}/48 characters`;
    controlsWrap.appendChild(field("Custom Tagline", taglineIn));
    controlsWrap.appendChild(el("div", { className: "row-between" }, [
      countLabel,
      opts.customTagline
        ? el("button", {
            type: "button",
            className: "btn btn-sm btn-ghost",
            text: "Clear",
            onClick: () => { opts.customTagline = ""; taglineIn.value = ""; renderControls(); regenerate(); }
          })
        : null
    ]));
    controlsWrap.appendChild(el("span", { className: "field-label", text: "Quick Presets" }));
    controlsWrap.appendChild(el("div", { className: "chip-scroll" }, POSTER_TAGLINE_PRESETS.map((p) => el("button", {
      type: "button",
      className: opts.customTagline === p ? "chip active" : "chip",
      text: p,
      onClick: () => { opts.customTagline = p; taglineIn.value = p; renderControls(); regenerate(); }
    }))));
  };

  const regenerate = async () => {
    const seq = ++renderSeq;
    try {
      const res = await renderMatchSummaryPoster(match, snap, opts);
      if (seq !== renderSeq) return;
      latest = res;
      downloadLink.href = res.dataUrl;
      while (previewWrap.firstChild) previewWrap.removeChild(previewWrap.firstChild);
      previewWrap.appendChild(el("img", { src: res.dataUrl, alt: `${match.title} summary poster`, className: "poster-img" }));
    } catch (_) {
      if (seq !== renderSeq) return;
      while (previewWrap.firstChild) previewWrap.removeChild(previewWrap.firstChild);
      previewWrap.appendChild(el("div", { className: "muted small", text: "Could not render poster image." }));
    }
  };

  const topMeta = el("div", { className: "row-between" }, [
    metaLine,
    el("button", {
      type: "button",
      className: "btn btn-sm btn-ghost",
      text: "Reset",
      onClick: () => { opts = defaultOpts(); renderControls(); regenerate(); }
    })
  ]);

  const body = el("div", { className: "stack-sm" }, [topMeta, previewWrap, tabBar, controlsWrap]);
  const footer = [
    el("button", {
      type: "button",
      className: "btn btn-ghost btn-sm",
      text: "Full PNG",
      onClick: async () => {
        try {
          const full = await renderFullScorecardPoster(match, snap);
          if (full.blob && navigator.canShare) {
            const f = new File([full.blob], "creaselive-full-scorecard.png", { type: "image/png" });
            if (navigator.canShare({ files: [f] })) {
              await navigator.share({ files: [f], title: `${match.title} Scorecard` });
              return;
            }
          }
          const a = document.createElement("a");
          a.href = full.dataUrl;
          a.download = `${(match.teamACode || "match")}_scorecard.png`;
          a.click();
          showToast("Full scorecard saved");
        } catch (_) {
          showToast("Could not export scorecard");
        }
      }
    }),
    downloadLink,
    el("button", {
      type: "button",
      className: "btn btn-primary btn-sm",
      text: t.share || "Share",
      onClick: async () => {
        if (latest.blob && navigator.canShare) {
          const file = new File([latest.blob], "creaselive-summary.png", { type: "image/png" });
          if (navigator.canShare({ files: [file] })) {
            try {
              await navigator.share({ files: [file], title: match.title, text: formatShareSummary(match) });
              return;
            } catch (_) { /* fall through */ }
          }
        }
        const r = await shareTextOrCopy(match.title, formatShareSummary(match));
        showToast(r === "copied" ? "Summary copied" : "Shared");
      }
    })
  ];
  openModal(t.sharePoster || "Match Summary Poster", body, footer, true);
  renderTabs();
  renderControls();
  regenerate();
}

// Reusable squad editor block (add single or comma-separated, numbered rows, inline rename, remove, conditional clear)
function buildSquadEditor(label, players, onChange, { compactHeader = false } = {}) {
  let list = [...players];
  const wrap = el("div", { className: "squad-box" });
  const input = el("input", {
    type: "text",
    className: "input",
    placeholder: "Name(s), comma separated"
  });
  const addBtn = el("button", {
    type: "button",
    className: "btn btn-tonal btn-sm squad-add-btn",
    onClick: () => addFn()
  }, [svgIcon("plus", 16), el("span", { text: "Add" })]);
  const listEl = el("div", { className: "squad-list" });
  const titleEl = el("strong", { className: "small", text: label });
  const countEl = el("span", { className: "tiny muted mono" });
  const clearBtn = el("button", {
    type: "button",
    className: "link-btn tiny danger-text",
    text: "Clear",
    onClick: () => {
      list = [];
      onChange([]);
      render();
    }
  });

  const render = () => {
    countEl.textContent = `${list.length} ${list.length === 1 ? "player" : "players"}`;
    clearBtn.classList.toggle("hidden", list.length === 0);
    while (listEl.firstChild) listEl.removeChild(listEl.firstChild);

    if (!list.length) {
      listEl.appendChild(el("div", {
        className: "squad-empty muted tiny",
        text: "No players added yet. Type names separated by commas."
      }));
      return;
    }

    list.forEach((p, idx) => {
      const row = el("div", { className: "squad-item" });
      const num = el("span", { className: "squad-num mono tiny", text: `${idx + 1}.` });
      const nameInput = el("input", {
        type: "text",
        className: "input squad-name-input",
        value: p,
        "aria-label": `${label} player ${idx + 1}`,
        onInput: () => {
          const nv = nameInput.value.trim();
          if (nv) {
            list[idx] = nv;
            onChange(normalizeSquad(list));
          }
        }
      });
      const del = el("button", {
        type: "button",
        className: "icon-btn danger-text squad-del-btn",
        "aria-label": `Remove ${p}`,
        onClick: () => {
          list.splice(idx, 1);
          const next = normalizeSquad(list);
          list = next;
          onChange(next);
          render();
        }
      }, [svgIcon("close", 16)]);
      row.appendChild(num);
      row.appendChild(nameInput);
      row.appendChild(del);
      listEl.appendChild(row);
    });
  };

  const addFn = () => {
    const raw = input.value.trim();
    if (!raw) return;
    const parts = raw.split(/[,;\n،]+/).map((s) => s.trim()).filter(Boolean);
    list = normalizeSquad([...list, ...parts]);
    input.value = "";
    onChange([...list]);
    render();
  };
  input.addEventListener("keydown", (e) => {
    if (e.key === "Enter") { e.preventDefault(); addFn(); }
  });

  if (!compactHeader) {
    wrap.appendChild(el("div", { className: "row-between" }, [
      el("div", { className: "row-gap", style: { minWidth: 0 } }, [
        svgIcon("users", 16),
        titleEl
      ]),
      el("div", { className: "row-gap" }, [countEl, clearBtn])
    ]));
  } else {
    wrap.appendChild(el("div", { className: "row-between" }, [
      countEl,
      clearBtn
    ]));
  }
  wrap.appendChild(el("div", { className: "squad-add-row" }, [input, addBtn]));
  wrap.appendChild(listEl);
  render();
  return {
    node: wrap,
    setList: (next) => { list = [...next]; render(); },
    setLabel: (nextLabel) => { titleEl.textContent = nextLabel; }
  };
}

function formSection(title, children, trailing = null) {
  const header = trailing
    ? el("div", { className: "row-between form-section-head" }, [
        el("span", { className: "form-section-title", text: title }),
        trailing
      ])
    : el("div", { className: "form-section-head" }, [
        el("span", { className: "form-section-title", text: title })
      ]);
  return el("section", { className: "form-section" }, [header, ...children]);
}

export function openNewMatchModal({ t, onCreate }) {
  let format = "T20I";
  let tossSide = "A";
  let tossDecision = "BAT";
  let sqA = [];
  let sqB = [];
  let selectedPreset = "";
  let colorA = "";
  let colorB = "";

  const colorPickerRow = (labelText, getVal, setVal) => {
    const row = el("div", { className: "color-swatches" });
    const draw = () => {
      while (row.firstChild) row.removeChild(row.firstChild);
      TEAM_COLOR_PALETTE.forEach((opt) => {
        const active = getVal().toUpperCase() === opt.hex.toUpperCase();
        row.appendChild(el("button", {
          type: "button",
          className: active ? "color-swatch active" : "color-swatch",
          style: { background: opt.hex },
          "aria-label": `${labelText}: ${opt.label}`,
          title: opt.label,
          onClick: () => {
            setVal(active ? "" : opt.hex);
            draw();
          }
        }));
      });
    };
    draw();
    return el("div", { className: "stack-xs" }, [
      el("span", { className: "field-label", text: `${labelText} (optional)` }),
      row
    ]);
  };
  let showSquads = false;
  let activeSquadTab = "A";

  const titleIn = el("input", { className: "input", placeholder: "e.g. Weekend Cup Final" });
  const venueIn = el("input", { className: "input", placeholder: "e.g. Shere Bangla Stadium" });
  const pitchIn = el("input", { className: "input", placeholder: "e.g. Balanced Night Track" });
  const umpiresIn = el("input", { className: "input", placeholder: "e.g. A. Rashid, M. Ali" });
  const streamIn = el("input", { className: "input", type: "url", placeholder: "https://example.com/live.m3u8" });

  const teamAIn = el("input", { className: "input", placeholder: "Team A name" });
  const teamACodeIn = el("input", { className: "input code-input", placeholder: "BAN", maxLength: 5 });
  const teamBIn = el("input", { className: "input", placeholder: "Team B name" });
  const teamBCodeIn = el("input", { className: "input code-input", placeholder: "IND", maxLength: 5 });

  const oversIn = el("input", { className: "input mono", type: "number", value: "20", min: "0", max: "200" });
  const maxBwlIn = el("input", { className: "input mono", type: "number", value: "4", min: "0", max: "100" });
  const drsIn = el("input", { className: "input mono drs-input", type: "number", value: "2", min: "0", max: "10" });

  const opener1In = el("input", { className: "input", placeholder: "Striker name" });
  const opener2In = el("input", { className: "input", placeholder: "Non-striker name" });
  const bowlerIn = el("input", { className: "input", placeholder: "Opening bowler name" });

  const errEl = el("div", { className: "alert-strip danger hidden", role: "alert" });
  const formatDesc = el("div", { className: "tiny form-hint" });
  const presetsWrap = el("div", { className: "chip-scroll" });
  const clearPresetBtn = el("button", {
    type: "button",
    className: "link-btn tiny form-clear-btn hidden",
    text: "Clear",
    onClick: () => clearFormToBlank()
  });
  const fmtWrap = el("div");
  const oversGridWrap = el("div", { className: "grid-2" }, [
    field("Overs (0 = Unl.)", oversIn),
    field("Max / Bowler", maxBwlIn)
  ]);
  const tossWinnerWrap = el("div", { className: "seg-2" });
  const tossDecisionWrap = el("div", { className: "seg-2" });
  const tossSummary = el("div", { className: "tiny form-summary" });

  const squadCountSub = el("span", { className: "tiny muted mono" });
  const squadChevron = el("span", { className: "accordion-chevron" }, [svgIcon("chevronDown", 18)]);
  const squadPanel = el("div", { className: "squad-accordion-body hidden" });
  const squadTabsWrap = el("div", { className: "seg-2" });
  const squadEditorSlot = el("div");

  const openerHint = el("span", { className: "tiny muted" });
  const openerChipsWrap = el("div", { className: "chip-scroll hidden" });
  const bowlerHint = el("span", { className: "tiny muted" });
  const bowlerChipsWrap = el("div", { className: "chip-scroll hidden" });

  const teamALabel = () => teamAIn.value.trim() || "Team A";
  const teamBLabel = () => teamBIn.value.trim() || "Team B";
  const teamACodeLabel = () => teamACodeIn.value.trim().toUpperCase() || teamALabel();
  const teamBCodeLabel = () => teamBCodeIn.value.trim().toUpperCase() || teamBLabel();
  const batFirstIsA = () => (tossSide === "A" && tossDecision === "BAT") || (tossSide === "B" && tossDecision === "BOWL");

  const showError = (msg) => {
    errEl.textContent = msg;
    errEl.classList.remove("hidden");
    errEl.scrollIntoView({ behavior: "smooth", block: "nearest" });
  };
  const clearError = () => {
    errEl.textContent = "";
    errEl.classList.add("hidden");
  };

  const sqAEd = buildSquadEditor("Team A", sqA, (l) => {
    sqA = l;
    renderSquadMeta();
    renderOpeningChips();
  }, { compactHeader: true });

  const sqBEd = buildSquadEditor("Team B", sqB, (l) => {
    sqB = l;
    renderSquadMeta();
    renderOpeningChips();
  }, { compactHeader: true });

  const renderFormat = () => {
    const meta = MATCH_FORMATS.find((f) => f.id === format);
    formatDesc.textContent = meta?.desc || "";
    oversGridWrap.classList.toggle("hidden", format === "TEST");
    while (fmtWrap.firstChild) fmtWrap.removeChild(fmtWrap.firstChild);
    fmtWrap.appendChild(chipRow(MATCH_FORMATS, format, (k) => {
      format = k;
      const m = MATCH_FORMATS.find((x) => x.id === k);
      oversIn.value = String(m.defaultOvers);
      maxBwlIn.value = String(m.defaultMaxPerBowler);
      drsIn.value = String(m.defaultDrs);
      const cA = teamACodeIn.value.trim().toUpperCase();
      const cB = teamBCodeIn.value.trim().toUpperCase();
      if (cA && cB && (selectedPreset || /vs.*•/.test(titleIn.value))) {
        titleIn.value = `${cA} vs ${cB} • ${m.label}`;
      }
      renderFormat();
    }, (x) => x.label, (x) => x.id));
  };

  const renderToss = () => {
    const aShort = teamACodeLabel();
    const bShort = teamBCodeLabel();
    while (tossWinnerWrap.firstChild) tossWinnerWrap.removeChild(tossWinnerWrap.firstChild);
    tossWinnerWrap.appendChild(el("button", {
      type: "button",
      className: tossSide === "A" ? "seg-opt active" : "seg-opt",
      text: `${aShort} won`,
      onClick: () => { tossSide = "A"; renderToss(); renderOpeningChips(); }
    }));
    tossWinnerWrap.appendChild(el("button", {
      type: "button",
      className: tossSide === "B" ? "seg-opt active" : "seg-opt",
      text: `${bShort} won`,
      onClick: () => { tossSide = "B"; renderToss(); renderOpeningChips(); }
    }));

    while (tossDecisionWrap.firstChild) tossDecisionWrap.removeChild(tossDecisionWrap.firstChild);
    tossDecisionWrap.appendChild(el("button", {
      type: "button",
      className: tossDecision === "BAT" ? "seg-opt active" : "seg-opt",
      text: "Bat First",
      onClick: () => { tossDecision = "BAT"; renderToss(); renderOpeningChips(); }
    }));
    tossDecisionWrap.appendChild(el("button", {
      type: "button",
      className: tossDecision === "BOWL" ? "seg-opt active" : "seg-opt",
      text: "Bowl First",
      onClick: () => { tossDecision = "BOWL"; renderToss(); renderOpeningChips(); }
    }));

    const batTeam = batFirstIsA() ? aShort : bShort;
    const bowlTeam = batFirstIsA() ? bShort : aShort;
    tossSummary.textContent = `${batTeam} batting first • ${bowlTeam} bowling first`;
    renderSquadMeta();
  };

  const renderSquadMeta = () => {
    const aShort = teamACodeIn.value.trim().toUpperCase() || "A";
    const bShort = teamBCodeIn.value.trim().toUpperCase() || "B";
    squadCountSub.textContent = `${aShort}: ${sqA.length} • ${bShort}: ${sqB.length}`;
    squadPanel.classList.toggle("hidden", !showSquads);
    squadChevron.classList.toggle("open", showSquads);

    while (squadTabsWrap.firstChild) squadTabsWrap.removeChild(squadTabsWrap.firstChild);
    squadTabsWrap.appendChild(el("button", {
      type: "button",
      className: activeSquadTab === "A" ? "seg-opt active" : "seg-opt",
      text: `${teamACodeIn.value.trim().toUpperCase() || "Team A"} (${sqA.length})`,
      onClick: () => { activeSquadTab = "A"; renderSquadMeta(); }
    }));
    squadTabsWrap.appendChild(el("button", {
      type: "button",
      className: activeSquadTab === "B" ? "seg-opt active" : "seg-opt",
      text: `${teamBCodeIn.value.trim().toUpperCase() || "Team B"} (${sqB.length})`,
      onClick: () => { activeSquadTab = "B"; renderSquadMeta(); }
    }));

    while (squadEditorSlot.firstChild) squadEditorSlot.removeChild(squadEditorSlot.firstChild);
    squadEditorSlot.appendChild(activeSquadTab === "A" ? sqAEd.node : sqBEd.node);
  };

  const renderOpeningChips = () => {
    const aBats = batFirstIsA();
    const batTeamName = aBats ? teamACodeLabel() : teamBCodeLabel();
    const bowlTeamName = aBats ? teamBCodeLabel() : teamACodeLabel();
    const batSquad = aBats ? sqA : sqB;
    const bowlSquad = aBats ? sqB : sqA;

    openerHint.textContent = `Batting first: ${batTeamName}`;
    bowlerHint.textContent = `Bowling first: ${bowlTeamName}`;

    const o1Val = opener1In.value.trim();
    const o2Val = opener2In.value.trim();
    const bwVal = bowlerIn.value.trim();

    while (openerChipsWrap.firstChild) openerChipsWrap.removeChild(openerChipsWrap.firstChild);
    openerChipsWrap.classList.toggle("hidden", batSquad.length === 0);
    batSquad.forEach((p) => {
      const picked = (o1Val && o1Val === p) || (o2Val && o2Val === p);
      openerChipsWrap.appendChild(el("button", {
        type: "button",
        className: picked ? "chip chip-active" : "chip",
        text: p,
        onClick: () => {
          const cur1 = opener1In.value.trim();
          const cur2 = opener2In.value.trim();
          if (cur1 === p) opener1In.value = "";
          else if (cur2 === p) opener2In.value = "";
          else if (!cur1) opener1In.value = p;
          else if (!cur2) opener2In.value = p;
          else opener1In.value = p;
          renderOpeningChips();
        }
      }));
    });

    while (bowlerChipsWrap.firstChild) bowlerChipsWrap.removeChild(bowlerChipsWrap.firstChild);
    bowlerChipsWrap.classList.toggle("hidden", bowlSquad.length === 0);
    [...bowlSquad].reverse().forEach((bw) => {
      bowlerChipsWrap.appendChild(el("button", {
        type: "button",
        className: bwVal === bw ? "chip chip-active" : "chip",
        text: bw,
        onClick: () => {
          bowlerIn.value = bw;
          renderOpeningChips();
        }
      }));
    });
  };

  const renderPresets = () => {
    clearPresetBtn.classList.toggle("hidden", !selectedPreset);
    while (presetsWrap.firstChild) presetsWrap.removeChild(presetsWrap.firstChild);
    MATCH_PRESETS.forEach((p) => {
      presetsWrap.appendChild(el("button", {
        type: "button",
        className: selectedPreset === p.label ? "chip chip-active" : "chip",
        text: p.label,
        onClick: () => {
          selectedPreset = p.label;
          format = p.format;
          const m = MATCH_FORMATS.find((x) => x.id === p.format);
          teamAIn.value = p.teamA;
          teamACodeIn.value = p.teamACode || makeCode(p.teamA, "TMA");
          teamBIn.value = p.teamB;
          teamBCodeIn.value = p.teamBCode || makeCode(p.teamB, "TMB");
          venueIn.value = p.venue;
          pitchIn.value = p.pitch;
          oversIn.value = String(m.defaultOvers);
          maxBwlIn.value = String(m.defaultMaxPerBowler);
          drsIn.value = String(m.defaultDrs);
          titleIn.value = p.label;
          sqA = [...p.sqA];
          sqB = [...p.sqB];
          sqAEd.setList(sqA);
          sqBEd.setList(sqB);
          opener1In.value = p.sqA[0] || "";
          opener2In.value = p.sqA[1] || "";
          bowlerIn.value = p.sqB[7] || p.sqB[6] || p.sqB[0] || "";
          tossSide = "A";
          tossDecision = "BAT";
          clearError();
          renderPresets();
          renderFormat();
          renderToss();
          renderOpeningChips();
        }
      }));
    });
  };

  const clearFormToBlank = () => {
    selectedPreset = "";
    format = "T20I";
    tossSide = "A";
    tossDecision = "BAT";
    teamAIn.value = "";
    teamACodeIn.value = "";
    teamBIn.value = "";
    teamBCodeIn.value = "";
    titleIn.value = "";
    venueIn.value = "";
    pitchIn.value = "";
    umpiresIn.value = "";
    streamIn.value = "";
    opener1In.value = "";
    opener2In.value = "";
    bowlerIn.value = "";
    oversIn.value = "20";
    maxBwlIn.value = "4";
    drsIn.value = "2";
    sqA = [];
    sqB = [];
    showSquads = false;
    activeSquadTab = "A";
    sqAEd.setList(sqA);
    sqBEd.setList(sqB);
    clearError();
    renderPresets();
    renderFormat();
    renderToss();
    renderOpeningChips();
  };

  teamAIn.addEventListener("input", () => { renderToss(); renderOpeningChips(); clearError(); });
  teamBIn.addEventListener("input", () => { renderToss(); renderOpeningChips(); clearError(); });
  teamACodeIn.addEventListener("input", () => {
    teamACodeIn.value = teamACodeIn.value.toUpperCase().slice(0, 5);
    renderToss();
    renderOpeningChips();
  });
  teamBCodeIn.addEventListener("input", () => {
    teamBCodeIn.value = teamBCodeIn.value.toUpperCase().slice(0, 5);
    renderToss();
    renderOpeningChips();
  });
  opener1In.addEventListener("input", renderOpeningChips);
  opener2In.addEventListener("input", renderOpeningChips);
  bowlerIn.addEventListener("input", renderOpeningChips);

  renderPresets();
  renderFormat();
  renderToss();
  renderOpeningChips();

  squadPanel.appendChild(el("p", {
    className: "tiny muted",
    style: { margin: "0" },
    text: "Add players now or update later from Manage Squads."
  }));
  squadPanel.appendChild(squadTabsWrap);
  squadPanel.appendChild(squadEditorSlot);

  const squadAccordion = el("section", { className: "squad-accordion" }, [
    el("button", {
      type: "button",
      className: "squad-accordion-btn",
      onClick: () => { showSquads = !showSquads; renderSquadMeta(); }
    }, [
      el("div", { className: "row-gap", style: { minWidth: 0 } }, [
        el("span", { className: "squad-acc-icon" }, [svgIcon("users", 18)]),
        el("div", { className: "stack-0", style: { textAlign: "start" } }, [
          el("strong", { className: "small", text: "Team Squads (Optional)" }),
          squadCountSub
        ])
      ]),
      squadChevron
    ]),
    squadPanel
  ]);

  const body = el("div", { className: "match-form" }, [
    formSection("Quick Presets (Optional)", [presetsWrap], clearPresetBtn),
    formSection("Match Format", [fmtWrap, formatDesc]),
    formSection("Teams", [
      el("div", { className: "team-code-row" }, [
        field("Team A Name", teamAIn),
        field("Code", teamACodeIn)
      ]),
      el("div", { className: "team-code-row" }, [
        field("Team B Name", teamBIn),
        field("Code", teamBCodeIn)
      ])
    ]),
    formSection("Rules & Toss", [
      oversGridWrap,
      el("div", { className: "drs-row" }, [
        el("div", { className: "stack-0" }, [
          el("span", { className: "field-label", text: "DRS Reviews / Team" }),
          el("span", { className: "tiny muted", text: "Umpire decision reviews per innings" })
        ]),
        drsIn
      ]),
      el("div", { className: "form-subdivider" }),
      el("div", { className: "stack-xs" }, [
        el("span", { className: "field-label", text: "Toss Winner" }),
        tossWinnerWrap
      ]),
      el("div", { className: "stack-xs" }, [
        el("span", { className: "field-label", text: "Decision" }),
        tossDecisionWrap
      ]),
      tossSummary
    ]),
    formSection("Match Details (Optional)", [
      field("Match Title", titleIn),
      colorPickerRow("Team A Color", () => colorA, (v) => { colorA = v; }),
      colorPickerRow("Team B Color", () => colorB, (v) => { colorB = v; }),
      field("Venue / Stadium", venueIn),
      field("Pitch Condition", pitchIn),
      field("Umpires", umpiresIn)
    ]),
    squadAccordion,
    formSection("Opening Players", [
      el("div", { className: "stack-xs" }, [
        el("div", { className: "row-between" }, [
          el("span", { className: "field-label", text: "Opening Batters" }),
          openerHint
        ]),
        openerChipsWrap,
        field("Opener 1 (Striker)", opener1In),
        field("Opener 2 (Non-Striker)", opener2In)
      ]),
      el("div", { className: "form-subdivider" }),
      el("div", { className: "stack-xs" }, [
        el("div", { className: "row-between" }, [
          el("span", { className: "field-label", text: "Opening Bowler" }),
          bowlerHint
        ]),
        bowlerChipsWrap,
        field("Bowler Name", bowlerIn)
      ])
    ]),
    formSection("Live Stream (Optional)", [
      field("HTTPS Stream URL (.m3u8 / .mp4)", streamIn)
    ]),
    errEl
  ]);

  openModal(
    "Create New Match",
    body,
    [
      el("button", { type: "button", className: "btn btn-ghost", text: t.cancel, onClick: closeModal }),
      el("button", { type: "button", className: "btn btn-primary", text: t.startMatch, onClick: () => {
        const teamA = teamAIn.value.trim();
        const teamB = teamBIn.value.trim();
        if (!teamA || !teamB) {
          showError("Enter both Team A and Team B names.");
          (!teamA ? teamAIn : teamBIn).focus();
          return;
        }
        if (teamA.toLowerCase() === teamB.toLowerCase()) {
          showError("Team A and Team B must be different.");
          teamBIn.focus();
          return;
        }
        const o1 = opener1In.value.trim();
        const o2 = opener2In.value.trim();
        if (o1 && o2 && o1.toLowerCase() === o2.toLowerCase()) {
          showError("Opener 1 and Opener 2 must be different players.");
          opener2In.focus();
          return;
        }
        const sUrl = streamIn.value.trim();
        if (sUrl) {
          try {
            const parsed = new URL(sUrl);
            if (parsed.protocol !== "https:" || !parsed.hostname) throw new Error();
          } catch (_) {
            showError("Enter a valid https:// stream URL.");
            streamIn.focus();
            return;
          }
        }
        const codeA = (teamACodeIn.value.trim().toUpperCase() || makeCode(teamA, "TMA")).slice(0, 5);
        const codeB = (teamBCodeIn.value.trim().toUpperCase() || makeCode(teamB, "TMB")).slice(0, 5);
        const meta = MATCH_FORMATS.find((f) => f.id === format);
        closeModal();
        onCreate?.({
          title: titleIn.value.trim() || `${codeA} vs ${codeB} • ${meta?.label || format}`,
          format,
          venue: venueIn.value.trim() || "Cricket Ground",
          pitch: pitchIn.value.trim() || "Balanced Night Track",
          umpires: umpiresIn.value.trim(),
          streamUrl: sUrl,
          teamA, teamACode: codeA,
          teamB, teamBCode: codeB,
          totalOvers: format === "TEST" ? 0 : Math.max(0, Math.min(200, Number(oversIn.value || 20))),
          maxOversPerBowler: format === "TEST" ? 0 : Math.max(0, Math.min(100, Number(maxBwlIn.value || 4))),
          drsCount: Math.max(0, Math.min(10, Number(drsIn.value || 2))),
          tossWinner: tossSide === "A" ? teamA : teamB,
          tossDecision,
          opener1: o1,
          opener2: o2,
          openingBowler: bowlerIn.value.trim(),
          teamASquad: sqA,
          teamBSquad: sqB,
          seriesName: "",
          teamAColorHex: colorA,
          teamBColorHex: colorB
        });
      }})
    ],
    true
  );
}

export function openManageSquadsModal({ match, snap, t, onSave }) {
  const origA = [...(snap.sqA || [])];
  const origB = [...(snap.sqB || [])];
  let sqA = [...origA];
  let sqB = [...origB];
  let activeTab = "A";
  const renamesA = {};
  const renamesB = {};

  const tabsWrap = el("div", { className: "seg-2" });
  const editorSlot = el("div");

  const makeEd = (title, initial, onList, renamesObj) => {
    let items = [...initial];
    const box = el("div", { className: "squad-box" });
    const addIn = el("input", { className: "input", placeholder: "Name(s), comma separated" });
    const listWrap = el("div", { className: "squad-list" });
    const countEl = el("span", { className: "tiny muted mono" });
    const clearBtn = el("button", {
      type: "button",
      className: "link-btn tiny danger-text",
      text: "Clear",
      onClick: () => {
        items = [];
        Object.keys(renamesObj).forEach((k) => delete renamesObj[k]);
        onList([]);
        draw();
      }
    });
    const draw = () => {
      countEl.textContent = `${items.length} ${items.length === 1 ? "player" : "players"}`;
      clearBtn.classList.toggle("hidden", items.length === 0);
      while (listWrap.firstChild) listWrap.removeChild(listWrap.firstChild);
      if (!items.length) {
        listWrap.appendChild(el("div", {
          className: "squad-empty muted tiny",
          text: "No players in this squad yet. Type names separated by commas."
        }));
        return;
      }
      items.forEach((p, idx) => {
        const origName = p;
        const inp = el("input", {
          className: "input squad-name-input",
          value: p,
          "aria-label": `${title} player ${idx + 1}`,
          onInput: () => {
            const nv = inp.value.trim();
            if (nv) {
              if (nv !== origName) renamesObj[origName] = nv;
              else delete renamesObj[origName];
              items[idx] = nv;
              onList(normalizeSquad(items));
            }
          }
        });
        listWrap.appendChild(el("div", { className: "squad-item" }, [
          el("span", { className: "squad-num mono tiny", text: `${idx + 1}.` }),
          inp,
          el("button", {
            type: "button",
            className: "icon-btn danger-text squad-del-btn",
            "aria-label": `Remove ${p}`,
            onClick: () => {
              items.splice(idx, 1);
              delete renamesObj[origName];
              onList(normalizeSquad(items));
              draw();
            }
          }, [svgIcon("close", 16)])
        ]));
      });
    };
    const addPlayer = () => {
      const parts = addIn.value.split(/[,;\n،]+/).map((s) => s.trim()).filter(Boolean);
      if (!parts.length) return;
      items = normalizeSquad([...items, ...parts]);
      addIn.value = "";
      onList([...items]);
      draw();
    };
    addIn.addEventListener("keydown", (e) => {
      if (e.key === "Enter") { e.preventDefault(); addPlayer(); }
    });
    box.appendChild(el("div", { className: "row-between" }, [countEl, clearBtn]));
    box.appendChild(el("div", { className: "squad-add-row" }, [
      addIn,
      el("button", { type: "button", className: "btn btn-tonal btn-sm squad-add-btn", onClick: addPlayer }, [
        svgIcon("plus", 16),
        el("span", { text: "Add" })
      ])
    ]));
    box.appendChild(listWrap);
    draw();
    return box;
  };

  const edA = makeEd(match.teamA, sqA, (l) => { sqA = l; renderTabs(); }, renamesA);
  const edB = makeEd(match.teamB, sqB, (l) => { sqB = l; renderTabs(); }, renamesB);

  const renderTabs = () => {
    while (tabsWrap.firstChild) tabsWrap.removeChild(tabsWrap.firstChild);
    tabsWrap.appendChild(el("button", {
      type: "button",
      className: activeTab === "A" ? "seg-opt active" : "seg-opt",
      text: `${match.teamACode || match.teamA} (${sqA.length})`,
      onClick: () => { activeTab = "A"; renderTabs(); }
    }));
    tabsWrap.appendChild(el("button", {
      type: "button",
      className: activeTab === "B" ? "seg-opt active" : "seg-opt",
      text: `${match.teamBCode || match.teamB} (${sqB.length})`,
      onClick: () => { activeTab = "B"; renderTabs(); }
    }));
    while (editorSlot.firstChild) editorSlot.removeChild(editorSlot.firstChild);
    editorSlot.appendChild(activeTab === "A" ? edA : edB);
  };
  renderTabs();

  const body = el("div", { className: "match-form" }, [
    el("div", { className: "alert-strip info", style: { justifyContent: "flex-start" }, text: "Renaming a player updates batters, bowlers, fall of wickets, partnerships, and wagon wheel." }),
    formSection("Select Team Squad", [tabsWrap, editorSlot])
  ]);

  openModal(t.manageSquads || "Manage Squads", body, [
    el("button", { type: "button", className: "btn btn-ghost", text: t.cancel, onClick: closeModal }),
    el("button", { type: "button", className: "btn btn-primary", text: t.save, onClick: () => {
      closeModal();
      onSave?.({ sqA: normalizeSquad(sqA), sqB: normalizeSquad(sqB), renamesA, renamesB });
    }})
  ], true);
}

export function openWicketModal({ match, snap, inn, battingSquad, bowlingSquad, t, onManageSquads, onConfirm }) {
  let extraType = "NONE";
  const allowed = () => allowedWicketTypes(extraType, Boolean(inn.fh));
  let wicketType = allowed()[0]?.id || "RUN_OUT";
  let dismissedName = inn.sn;
  let completedRuns = 0;
  const fielderIn = el("input", { className: "input", placeholder: "Fielder / Keeper name (optional)" });
  const nextBatIn = el("input", { className: "input", placeholder: "Next batter name" });
  const wrap = el("div", { className: "match-form" });

  const alreadyOut = new Set(inn.bat.filter((b) => b.out).map((b) => b.nm.toLowerCase()));
  const availBatters = (battingSquad || []).filter((n) =>
    !alreadyOut.has(n.toLowerCase()) &&
    n.toLowerCase() !== inn.sn.toLowerCase() &&
    n.toLowerCase() !== inn.nsn.toLowerCase()
  );

  const render = () => {
    const types = allowed();
    if (!types.some((x) => x.id === wicketType)) wicketType = types[0]?.id || "RUN_OUT";
    while (wrap.firstChild) wrap.removeChild(wrap.firstChild);

    if (inn.fh) {
      wrap.appendChild(el("div", { className: "alert-strip warn", style: { justifyContent: "flex-start" }, text: t.freeHitActive }));
    }

    wrap.appendChild(formSection("Delivery Type", [
      el("div", { className: "seg-3" }, [
        { id: "NONE", label: "Legal Ball" },
        { id: "WIDE", label: "Wide + W" },
        { id: "NO_BALL", label: "No Ball + W" }
      ].map((x) => el("button", {
        type: "button",
        className: extraType === x.id ? "seg-opt active" : "seg-opt",
        text: x.label,
        onClick: () => { extraType = x.id; render(); }
      })))
    ]));

    wrap.appendChild(formSection("Dismissal Mode (MCC Laws)", [
      chipRow(types, wicketType, (k) => { wicketType = k; render(); }, (x) => x.label, (x) => x.id)
    ]));

    if (wicketType === "RUN_OUT") {
      wrap.appendChild(formSection("Run Out Details", [
        el("span", { className: "field-label", text: "Batter Run Out" }),
        el("div", { className: "seg-2" }, [inn.sn, inn.nsn].map((nm) => el("button", {
          type: "button",
          className: dismissedName === nm ? "seg-opt active" : "seg-opt",
          text: nm,
          onClick: () => { dismissedName = nm; render(); }
        }))),
        el("span", { className: "field-label", text: "Completed Runs Before Run Out" }),
        chipRow([0, 1, 2, 3], completedRuns, (k) => { completedRuns = k; render(); }, (x) => String(x), (x) => x)
      ]));
    }

    if (["CAUGHT", "RUN_OUT", "STUMPED"].includes(wicketType)) {
      wrap.appendChild(formSection("Fielder / Keeper (Optional)", [
        fielderIn,
        bowlingSquad?.length ? el("div", { className: "chip-scroll" }, bowlingSquad.slice(0, 11).map((nm) => el("button", {
          type: "button",
          className: fielderIn.value === nm ? "chip chip-active" : "chip",
          text: nm,
          onClick: () => { fielderIn.value = nm; render(); }
        }))) : null
      ]));
    }

    wrap.appendChild(formSection(
      "Next Batter",
      [
        nextBatIn,
        availBatters.length ? el("div", { className: "chip-scroll" }, availBatters.slice(0, 11).map((nm) => el("button", {
          type: "button",
          className: nextBatIn.value === nm ? "chip chip-active" : "chip",
          text: nm,
          onClick: () => { nextBatIn.value = nm; render(); }
        }))) : null
      ],
      el("button", { type: "button", className: "link-btn tiny", style: { padding: "0 4px", minHeight: "24px" }, text: "Manage Squads", onClick: () => { closeModal(); onManageSquads?.(); } })
    ));
  };
  render();

  openModal("Record Wicket", wrap, [
    el("button", { type: "button", className: "btn btn-ghost", text: t.cancel, onClick: closeModal }),
    el("button", { type: "button", className: "btn btn-danger", text: t.confirmOut, onClick: () => {
      closeModal();
      onConfirm?.({
        extraType,
        wicketType,
        dismissedBatterName: wicketType === "RUN_OUT" ? dismissedName : inn.sn,
        runsBat: extraType === "WIDE" ? 0 : (wicketType === "RUN_OUT" ? completedRuns : 0),
        extraRuns: extraType === "WIDE" && wicketType === "RUN_OUT" ? completedRuns : 0,
        fielderName: fielderIn.value.trim(),
        newBatterName: nextBatIn.value.trim()
      });
    }})
  ]);
}

export function openExtrasModal({ type, t, onConfirm }) {
  let runs = type === "BYE" || type === "LEG_BYE" ? 1 : 0;
  const wrap = el("div", { className: "match-form" });
  const titles = { WIDE: "Wide Ball (WD)", NO_BALL: "No Ball (NB)", BYE: "Bye (B)", LEG_BYE: "Leg Bye (LB)" };

  const render = () => {
    while (wrap.firstChild) wrap.removeChild(wrap.firstChild);
    const total = type === "WIDE" || type === "NO_BALL" ? 1 + runs : runs;
    wrap.appendChild(el("div", { className: "form-section center-col" }, [
      el("div", { className: "big-kpi", text: `+${total} run${total === 1 ? "" : "s"}` }),
      el("div", { className: "tiny muted", text: type === "NO_BALL" ? "Next legal delivery will be a Free Hit!" : type === "WIDE" ? "Charged to bowler • Not a legal ball" : "Legal ball • Team extra" })
    ]));
    const opts = type === "BYE" || type === "LEG_BYE" ? [1, 2, 3, 4] : [0, 1, 2, 3, 4, 6];
    wrap.appendChild(formSection(type === "NO_BALL" ? "Runs Off Bat" : "Additional Runs", [
      el("div", { className: opts.length === 4 ? "grid-4" : "grid-3" }, opts.map((n) => el("button", {
        type: "button",
        className: runs === n ? "chip chip-active chip-fill" : "chip chip-fill",
        style: { minHeight: "44px" },
        text: String(n),
        onClick: () => { runs = n; render(); }
      })))
    ]));
  };
  render();

  openModal(titles[type] || type, wrap, [
    el("button", { type: "button", className: "btn btn-ghost", text: t.cancel, onClick: closeModal }),
    el("button", { type: "button", className: "btn btn-primary", text: t.addExtra, onClick: () => {
      closeModal();
      if (type === "NO_BALL") onConfirm?.({ extraType: type, runsBat: runs, extraRuns: 0 });
      else onConfirm?.({ extraType: type, runsBat: 0, extraRuns: runs });
    }})
  ]);
}

export function openShotZoneModal({ currentZone, onSelect, onClear }) {
  const wrap = el("div", { className: "match-form" }, [
    el("p", { className: "muted small", style: { margin: 0 }, text: "Tag the direction of the next scoring shot for the Wagon Wheel." }),
    formSection("Field Zones", [
      el("div", { className: "grid-2" },
        SHOT_ZONES.map((z) => el("button", {
          type: "button",
          className: currentZone === z.id ? "chip chip-active chip-fill" : "chip chip-fill",
          style: { minHeight: "44px" },
          text: `${z.shortLabel} • ${z.label}`,
          onClick: () => { closeModal(); onSelect?.(z.id); }
        }))
      )
    ])
  ]);
  openModal("Wagon Wheel Direction", wrap, [
    el("button", { type: "button", className: "btn btn-ghost", text: "Clear Zone", onClick: () => { closeModal(); onClear?.(); } }),
    el("button", { type: "button", className: "btn btn-primary", text: "Close", onClick: closeModal })
  ]);
}

export function openDrsModal({ inn, onApply }) {
  let team = "BAT";
  let outcome = "RETAINED";
  const wrap = el("div", { className: "match-form" });
  const render = () => {
    while (wrap.firstChild) wrap.removeChild(wrap.firstChild);
    wrap.appendChild(formSection("Reviewing Team", [
      el("div", { className: "seg-2" }, [
        { id: "BAT", label: `${inn.bc || inn.bt} (${inn.drsb} left)` },
        { id: "BOWL", label: `${inn.blc || inn.blt} (${inn.drsw} left)` }
      ].map((x) => el("button", {
        type: "button",
        className: team === x.id ? "seg-opt active" : "seg-opt",
        text: x.label,
        onClick: () => { team = x.id; render(); }
      })))
    ]));
    wrap.appendChild(formSection("Third Umpire Verdict", [
      el("div", { className: "stack-xs" }, [
        { id: "OVERTURNED", label: "Overturned (Review Retained)" },
        { id: "RETAINED", label: "Umpire's Call (Review Retained)" },
        { id: "LOST", label: "Decision Stands (-1 Review)" }
      ].map((x) => el("button", {
        type: "button",
        className: outcome === x.id ? "chip chip-active chip-fill" : "chip chip-fill",
        style: { minHeight: "44px", justifyContent: "space-between" },
        text: x.label,
        onClick: () => { outcome = x.id; render(); }
      })))
    ]));
  };
  render();
  openModal("DRS Review", wrap, [
    el("button", { type: "button", className: "btn btn-ghost", text: "Cancel", onClick: closeModal }),
    el("button", { type: "button", className: "btn btn-primary", text: "Log Review", onClick: () => {
      closeModal();
      onApply?.(team, outcome);
    }})
  ]);
}

export function openBowlerModal({ match, inn, bowlingSquad, onManageSquads, onSelect }) {
  const input = el("input", { className: "input", placeholder: "Enter next bowler name" });
  const err = el("div", { className: "alert-strip danger hidden", role: "alert" });
  const maxOvers = Number(match.maxOversPerBowler || 0);
  const bowledMap = new Map((inn.bwl || []).map((bw) => [bw.nm.toLowerCase(), bw]));

  const chips = el("div", { className: "chip-row" });
  const candidates = normalizeSquad([...(bowlingSquad || []), ...(inn.bwl || []).map((b) => b.nm)]);
  candidates.forEach((name) => {
    const bw = bowledMap.get(name.toLowerCase());
    const oversUsed = bw ? Math.floor((bw.lb || 0) / 6) : 0;
    const isPrev = inn.pbn && name.toLowerCase() === inn.pbn.toLowerCase();
    const maxed = maxOvers > 0 && oversUsed >= maxOvers;
    const lbl = `${name}${bw ? ` (${oversText(bw.lb)})` : ""}${isPrev ? " • Last" : ""}${maxed ? " • Max" : ""}`;
    chips.appendChild(el("button", {
      type: "button",
      className: isPrev || maxed ? "chip chip-disabled" : "chip",
      disabled: isPrev || maxed,
      text: lbl,
      onClick: () => { input.value = name; err.classList.add("hidden"); }
    }));
  });

  const body = el("div", { className: "match-form" }, [
    formSection(
      "Select Next Bowler",
      [
        input,
        candidates.length ? chips : el("span", { className: "tiny muted", text: "Type a bowler name or add players in Manage Squads." })
      ],
      el("button", { type: "button", className: "link-btn tiny", style: { padding: "0 4px", minHeight: "24px" }, text: "Manage Squads", onClick: () => { closeModal(); onManageSquads?.(); } })
    ),
    err
  ]);

  openModal("Choose Next Bowler", body, [
    el("button", { type: "button", className: "btn btn-ghost", text: "Cancel", onClick: closeModal }),
    el("button", { type: "button", className: "btn btn-primary", text: "Confirm Bowler", onClick: () => {
      const name = input.value.trim();
      const showE = (m) => { err.textContent = m; err.classList.remove("hidden"); };
      if (!name) { showE("Enter or tap a bowler."); return; }
      if (inn.pbn && name.toLowerCase() === inn.pbn.toLowerCase()) { showE(`${name} just bowled the previous over.`); return; }
      const bw = bowledMap.get(name.toLowerCase());
      if (maxOvers > 0 && bw && Math.floor((bw.lb || 0) / 6) >= maxOvers) {
        showE(`${name} reached the ${maxOvers}-over quota.`);
        return;
      }
      closeModal();
      onSelect?.(name);
    }})
  ]);
}

export function openReplaceBatterModal({ currentName, inn, battingSquad, onManageSquads, onConfirm }) {
  const input = el("input", { className: "input", placeholder: "New batter name" });
  const err = el("div", { className: "alert-strip danger hidden", role: "alert" });
  const outSet = new Set((inn.bat || []).filter((b) => b.out).map((b) => b.nm.toLowerCase()));
  const avail = (battingSquad || []).filter((n) => !outSet.has(n.toLowerCase()) && n.toLowerCase() !== inn.sn.toLowerCase() && n.toLowerCase() !== inn.nsn.toLowerCase());

  const body = el("div", { className: "match-form" }, [
    el("div", { className: "alert-strip info", style: { justifyContent: "flex-start" }, text: `Replace or retire ${currentName}.` }),
    formSection(
      "Incoming Batter",
      [
        input,
        avail.length ? chipRow(avail, "", (k) => { input.value = k; err.classList.add("hidden"); }) : el("span", { className: "tiny muted", text: "Type incoming batter name or manage squads." })
      ],
      el("button", { type: "button", className: "link-btn tiny", style: { padding: "0 4px", minHeight: "24px" }, text: "Manage Squads", onClick: () => { closeModal(); onManageSquads?.(); } })
    ),
    err
  ]);

  openModal("Retire / Replace Batter", body, [
    el("button", { type: "button", className: "btn btn-ghost", text: "Cancel", onClick: closeModal }),
    el("button", { type: "button", className: "btn btn-primary", text: "Replace", onClick: () => {
      const name = input.value.trim();
      const showE = (m) => { err.textContent = m; err.classList.remove("hidden"); };
      if (!name) { showE("Enter replacement batter name."); return; }
      const other = currentName === inn.sn ? inn.nsn : inn.sn;
      if (name.toLowerCase() === other.toLowerCase()) { showE("Already batting at the other end."); return; }
      closeModal();
      onConfirm?.(name);
    }})
  ]);
}

export function openStart2ndInningsModal({ snap, batSquad, bowlSquad, onConfirm }) {
  const o1 = el("input", { className: "input", value: batSquad?.[0] || "", placeholder: "Opener 1" });
  const o2 = el("input", { className: "input", value: batSquad?.[1] || "", placeholder: "Opener 2" });
  const bw = el("input", { className: "input", value: bowlSquad?.[0] || "", placeholder: "Opening Bowler" });
  const err = el("div", { className: "alert-strip danger hidden", role: "alert" });
  const target = (snap.innings1?.r || 0) + 1;
  const body = el("div", { className: "match-form" }, [
    el("div", { className: "alert-strip info", style: { justifyContent: "flex-start" }, text: `${snap.innings1.blt} need ${target} runs to win.` }),
    formSection(`Opening Batters • ${snap.innings1.blc}`, [
      field("Opener 1 (Striker)", o1),
      field("Opener 2 (Non-Striker)", o2)
    ]),
    formSection(`Opening Bowler • ${snap.innings1.bc}`, [
      field("Bowler Name", bw)
    ]),
    err
  ]);
  openModal("Start 2nd Innings", body, [
    el("button", { type: "button", className: "btn btn-ghost", text: "Cancel", onClick: closeModal }),
    el("button", { type: "button", className: "btn btn-primary", text: "Start Chase", onClick: () => {
      const n1 = o1.value.trim() || `${snap.innings1.blc} Opener 1`;
      const n2 = o2.value.trim() || `${snap.innings1.blc} Opener 2`;
      if (n1.toLowerCase() === n2.toLowerCase()) {
        err.textContent = "Opener 1 and Opener 2 must be different.";
        err.classList.remove("hidden");
        return;
      }
      closeModal();
      onConfirm?.(n1, n2, bw.value.trim() || `${snap.innings1.bc} Bowler 1`);
    }})
  ]);
}

export function openSuperOverModal({ match, snap, onConfirm }) {
  // ICC Super Over rule: team batting 2nd bats first in Super Over
  const firstBatTeam = snap.innings2?.bt || match.teamB;
  const firstBowlTeam = snap.innings2?.blt || match.teamA;
  const o1 = el("input", { className: "input", placeholder: `${firstBatTeam} Opener 1` });
  const o2 = el("input", { className: "input", placeholder: `${firstBatTeam} Opener 2` });
  const bw = el("input", { className: "input", placeholder: `${firstBowlTeam} Bowler` });
  const err = el("div", { className: "alert-strip danger hidden", role: "alert" });
  const body = el("div", { className: "match-form" }, [
    el("div", { className: "alert-strip warn", style: { justifyContent: "flex-start" }, text: `ICC Rule: ${firstBatTeam} bats first • 1 over • max 2 wickets • 1 DRS.` }),
    formSection(`Batting First • ${firstBatTeam}`, [
      field("Opener 1", o1),
      field("Opener 2", o2)
    ]),
    formSection(`Bowling First • ${firstBowlTeam}`, [
      field("Bowler Name", bw)
    ]),
    err
  ]);
  openModal("Start Super Over", body, [
    el("button", { type: "button", className: "btn btn-ghost", text: "Cancel", onClick: closeModal }),
    el("button", { type: "button", className: "btn btn-primary", text: "Start Super Over", onClick: () => {
      const n1 = o1.value.trim();
      const n2 = o2.value.trim();
      if (n1 && n2 && n1.toLowerCase() === n2.toLowerCase()) {
        err.textContent = "Opener 1 and Opener 2 must be different.";
        err.classList.remove("hidden");
        return;
      }
      closeModal();
      onConfirm?.(firstBatTeam, firstBowlTeam, n1, n2, bw.value.trim());
    }})
  ]);
}

export function openEditProfileModal({ profile, t, onSave }) {
  const nameIn = el("input", { className: "input", value: profile.displayName || "" });
  const teamIn = el("input", { className: "input", value: profile.favoriteTeam || "", placeholder: "e.g. Bangladesh" });
  let role = profile.playerRole || "ALL_ROUNDER";
  let batStyle = profile.battingStyle || "RIGHT_HAND";
  let bowlStyle = profile.bowlingStyle || "FAST";
  const wrap = el("div", { className: "match-form" });
  const render = () => {
    while (wrap.firstChild) wrap.removeChild(wrap.firstChild);
    wrap.appendChild(formSection("Player Identity", [
      field("Display Name", nameIn),
      field("Favorite Team", teamIn)
    ]));
    wrap.appendChild(formSection("Playing Style", [
      el("div", { className: "stack-xs" }, [
        el("span", { className: "field-label", text: "Player Role" }),
        chipRow(PLAYER_ROLES, role, (k) => { role = k; render(); }, (x) => x.label, (x) => x.id)
      ]),
      el("div", { className: "form-subdivider" }),
      el("div", { className: "stack-xs" }, [
        el("span", { className: "field-label", text: "Batting Style" }),
        chipRow(BATTING_STYLES, batStyle, (k) => { batStyle = k; render(); }, (x) => x.label, (x) => x.id)
      ]),
      el("div", { className: "form-subdivider" }),
      el("div", { className: "stack-xs" }, [
        el("span", { className: "field-label", text: "Bowling Style" }),
        chipRow(BOWLING_STYLES, bowlStyle, (k) => { bowlStyle = k; render(); }, (x) => x.label, (x) => x.id)
      ])
    ]));
  };
  render();
  openModal(t.editProfile || "Edit Profile", wrap, [
    el("button", { type: "button", className: "btn btn-ghost", text: t.cancel, onClick: closeModal }),
    el("button", { type: "button", className: "btn btn-primary", text: t.save, onClick: () => {
      closeModal();
      onSave?.({
        ...profile,
        displayName: nameIn.value.trim() || "Cricket Player",
        favoriteTeam: teamIn.value.trim(),
        playerRole: role,
        battingStyle: batStyle,
        bowlingStyle: bowlStyle
      });
    }})
  ]);
}

export function openLogStatModal({ t, onSave }) {
  const runs = el("input", { className: "input mono", type: "number", value: "0", min: "0" });
  const balls = el("input", { className: "input mono", type: "number", value: "0", min: "0" });
  const fours = el("input", { className: "input mono", type: "number", value: "0", min: "0" });
  const sixes = el("input", { className: "input mono", type: "number", value: "0", min: "0" });
  const wkts = el("input", { className: "input mono", type: "number", value: "0", min: "0", max: "10" });
  const overs = el("input", { className: "input mono", type: "number", value: "0", min: "0", step: "0.1" });
  const conc = el("input", { className: "input mono", type: "number", value: "0", min: "0" });
  const gotOut = el("input", { type: "checkbox", className: "switch" });
  const err = el("div", { className: "alert-strip danger hidden", role: "alert" });
  const body = el("div", { className: "match-form" }, [
    formSection("Batting Performance", [
      el("div", { className: "grid-2" }, [field("Runs Scored", runs), field("Balls Faced", balls)]),
      el("div", { className: "grid-2" }, [field("4s Hit", fours), field("6s Hit", sixes)]),
      el("label", { className: "toggle-row", style: { borderBottom: 0, paddingBottom: 0 } }, [
        el("span", { className: "small", text: "Dismissed (Got Out)" }),
        gotOut
      ])
    ]),
    formSection("Bowling Performance", [
      el("div", { className: "grid-2" }, [field("Wickets Taken", wkts), field("Overs (e.g. 3.4)", overs)]),
      field("Runs Conceded", conc)
    ]),
    err
  ]);
  openModal(t.logStats || "Log Match Performance", body, [
    el("button", { type: "button", className: "btn btn-ghost", text: t.cancel, onClick: closeModal }),
    el("button", { type: "button", className: "btn btn-primary", text: t.save, onClick: () => {
      const ovVal = Math.max(0, Number(overs.value || 0));
      const dec = Math.round((ovVal - Math.floor(ovVal)) * 10);
      const showE = (m) => { err.textContent = m; err.classList.remove("hidden"); };
      if (dec > 5) { showE("Overs decimal must be .0 to .5 (6 balls per over)."); return; }
      if (Number(runs.value) < 0 || Number(balls.value) < 0 || Number(conc.value) < 0) {
        showE("Stats cannot be negative.");
        return;
      }
      closeModal();
      onSave?.({
        runs: runs.value, balls: balls.value, fours: fours.value, sixes: sixes.value,
        gotOut: gotOut.checked, wickets: wkts.value, overs: ovVal, runsConceded: conc.value
      });
    }})
  ]);
}

export function openStreamUrlModal({ currentUrl, t, onSave }) {
  const input = el("input", { className: "input", type: "url", value: currentUrl || "", placeholder: "https://example.com/live/stream.m3u8" });
  const err = el("div", { className: "alert-strip danger hidden", role: "alert" });
  const body = el("div", { className: "match-form" }, [
    formSection("Stream Source", [
      el("p", { className: "muted tiny", style: { margin: 0 }, text: "Paste a direct HTTPS .m3u8 (HLS) or .mp4 stream URL. Insecure http:// URLs are blocked." }),
      field("Live Stream URL", input)
    ]),
    err
  ]);
  openModal(t.connectStream || "Live Stream URL", body, [
    el("button", { type: "button", className: "btn btn-ghost", text: "Clear", onClick: () => { closeModal(); onSave?.(""); } }),
    el("button", { type: "button", className: "btn btn-primary", text: t.save, onClick: () => {
      const val = input.value.trim();
      if (val) {
        try {
          const parsed = new URL(val);
          if (parsed.protocol !== "https:" || !parsed.hostname) throw new Error();
        } catch (_) {
          err.textContent = "Enter a valid https:// stream URL.";
          err.classList.remove("hidden");
          return;
        }
      }
      closeModal();
      onSave?.(val);
    }})
  ]);
}

function h2hStatRow(label, left, right, leftWins = false, rightWins = false) {
  return el("div", { className: "h2h-row" }, [
    el("span", { className: leftWins ? "h2h-val win-a" : "h2h-val", text: String(left) }),
    el("span", { className: "h2h-label", text: label }),
    el("span", { className: rightWins ? "h2h-val win-b" : "h2h-val", style: { textAlign: "end" }, text: String(right) })
  ]);
}

function h2hKpiCol(label, value, sub, toneClass = "") {
  return el("div", { className: "h2h-kpi" }, [
    el("span", { className: "tiny mono muted text-ellipsis", text: label }),
    el("strong", { className: `h2h-kpi-val ${toneClass}`.trim(), text: String(value) }),
    el("span", { className: "tiny muted", text: sub })
  ]);
}

export function openMatchPreviewModal({ match, snap, allMatches, t, onOpenMatch, onShare }) {
  const inn1 = snap?.innings1 || {
    bt: match.innings1Team || match.teamA, blt: match.innings2Team || match.teamB,
    bc: match.teamACode, blc: match.teamBCode,
    r: Number(match.innings1Score || 0), w: Number(match.innings1Wickets || 0),
    lb: Number(match.innings1Balls || 0), wd: 0, nb: 0, by: 0, lby: 0, pen: 0,
    drsb: 0, drsw: 0, bat: []
  };
  const inn2 = snap?.innings2 || ((Number(match.innings2Balls || 0) > 0 || Number(match.innings2Score || 0) > 0) ? {
    bt: match.innings2Team || match.teamB, blt: inn1.bt,
    bc: match.teamBCode, blc: match.teamACode,
    r: Number(match.innings2Score || 0), w: Number(match.innings2Wickets || 0),
    lb: Number(match.innings2Balls || 0), wd: 0, nb: 0, by: 0, lby: 0, pen: 0,
    drsb: 0, drsw: 0, bat: []
  } : null);
  const actInn = snap ? activeInnings(snap) : inn1;
  const teamACode = (match.teamACode || makeCode(match.teamA, "TMA")).toUpperCase();
  const teamBCode = (match.teamBCode || makeCode(match.teamB, "TMB")).toUpperCase();
  let formatFilter = "ALL";

  const tossLabel = match.tossDecision === "BOWL" ? "Bowl First" : "Bat First";
  const overview = el("div", { className: "form-section" }, [
    el("div", { className: "row-gap wrap" }, [
      match.status === "LIVE"
        ? livePulseBadge((t?.live || "LIVE").toUpperCase())
        : el("span", { className: "tag tag-pill", text: String(match.status || "").replace(/_/g, " ") }),
      el("span", { className: "tag tag-primary", text: match.format || "T20I" }),
      snap?.superOver ? el("span", { className: "tag tag-tertiary", text: "SUPER OVER" }) : null
    ]),
    el("div", { className: "stack-0" }, [
      el("strong", { className: "match-card-title", text: match.title }),
      el("div", { className: "row-gap tiny muted min-w-0", style: { gap: "5px" } }, [
        svgIcon("stadium", 13),
        el("span", { text: `${match.venue || ""}${snap?.pitch ? ` • ${snap.pitch}` : ""}` })
      ]),
      (match.tossWinner || snap?.umpires)
        ? el("div", { className: "row-gap tiny muted min-w-0", style: { gap: "5px", marginTop: "2px" } }, [
          svgIcon("book", 13),
          el("span", {
            text: `${match.tossWinner ? `Toss: ${match.tossWinner} (${tossLabel})` : ""}${match.tossWinner && snap?.umpires ? " • " : ""}${snap?.umpires ? `Umpires: ${snap.umpires}` : ""}`
          })
        ])
        : null
    ]),
    el("div", { className: "vs-grid" }, [
      el("div", { className: "stack-0 min-w-0" }, [
        el("span", { className: "vs-team-label text-ellipsis", text: inn1.bt }),
        el("span", { className: "vs-score-num", style: { fontSize: "21px" }, text: `${inn1.r || 0}/${inn1.w || 0} (${oversText(inn1.lb || 0)})` })
      ]),
      el("span", { className: "vs-divider", text: "VS" }),
      el("div", { className: "stack-0 min-w-0", style: { textAlign: "end" } }, [
        el("span", { className: "vs-team-label text-ellipsis", text: inn2?.bt || inn1.blt }),
        el("span", {
          className: inn2 ? "vs-score-num" : "vs-score-num vs-yet",
          style: { fontSize: inn2 ? "21px" : "16px" },
          text: inn2 ? `${inn2.r || 0}/${inn2.w || 0} (${oversText(inn2.lb || 0)})` : "Yet to bat"
        })
      ])
    ]),
    (match.status === "LIVE" && (actInn.lb || 0) > 0)
      ? winProbabilityBar(actInn.bc, actInn.blc, winProbabilityBatting(match, actInn, snap?.superOver), t?.winProb || "Win Prob")
      : null,
    match.resultText
      ? el("div", { className: "tiny accent-text", style: { fontWeight: 700 }, text: match.resultText })
      : null
  ]);

  let currentCard = null;
  if ((inn1.lb || 0) > 0 || (inn1.r || 0) > 0) {
    const lCode = (inn1.bc || makeCode(inn1.bt, "TMA")).toUpperCase();
    const rCode = (inn2?.bc || inn1.blc || makeCode(inn2?.bt || inn1.blt, "TMB")).toUpperCase();
    const f1 = (inn1.bat || []).reduce((acc, x) => acc + Number(x.f4 || 0), 0);
    const s1 = (inn1.bat || []).reduce((acc, x) => acc + Number(x.f6 || 0), 0);
    const f2 = (inn2?.bat || []).reduce((acc, x) => acc + Number(x.f4 || 0), 0);
    const s2 = (inn2?.bat || []).reduce((acc, x) => acc + Number(x.f6 || 0), 0);
    const rr1 = inn1.lb > 0 ? inn1.r / (inn1.lb / 6) : 0;
    const rr2 = inn2 && inn2.lb > 0 ? inn2.r / (inn2.lb / 6) : 0;

    currentCard = formSection("This Match", [
      el("div", { className: "divider", style: { margin: "2px 0" } }),
      h2hStatRow("Run Rate", runRate(inn1.r || 0, inn1.lb || 0), inn2 && inn2.lb > 0 ? runRate(inn2.r || 0, inn2.lb || 0) : "—", Boolean(inn2 && inn2.lb > 0 && rr1 > rr2), Boolean(inn2 && inn2.lb > 0 && rr2 > rr1)),
      h2hStatRow("4s / 6s", `${f1} / ${s1}`, inn2 ? `${f2} / ${s2}` : "—", Boolean(inn2 && (f1 + s1) > (f2 + s2)), Boolean(inn2 && (f2 + s2) > (f1 + s1))),
      h2hStatRow("Extras", String(extrasTotal(inn1)), inn2 ? String(extrasTotal(inn2)) : "—"),
      h2hStatRow("DRS Left", String(inn1.drsb ?? 0), String(inn2 ? (inn2.drsb ?? 0) : (inn1.drsw ?? 0)))
    ], el("span", { className: "tiny mono muted", text: `${lCode} vs ${rCode}` }));
  }

  const h2hWrap = el("div", { className: "form-section" });

  const renderH2H = () => {
    while (h2hWrap.firstChild) h2hWrap.removeChild(h2hWrap.firstChild);
    const stats = computeHeadToHead(allMatches, match.teamA, teamACode, match.teamB, teamBCode, formatFilter);

    h2hWrap.appendChild(el("div", { className: "form-section-head" }, [
      el("div", { className: "row-gap", style: { gap: "6px" } }, [
        el("span", { className: "accent-text", style: { display: "grid", placeItems: "center" } }, [svgIcon("stats", 16)]),
        el("span", { className: "form-section-title", style: { color: "var(--text)" }, text: "Head-to-Head" })
      ]),
      el("span", { className: "tag tag-pill", text: `${stats.totalMeetings} played` })
    ]));

    h2hWrap.appendChild(el("div", { className: "chip-scroll" }, [
      ["ALL", "All"], ["T20I", "T20I"], ["ODI", "ODI"], ["TEST", "Test"]
    ].map(([k, lbl]) => el("button", {
      type: "button",
      className: formatFilter === k ? "chip chip-active" : "chip",
      text: lbl,
      onClick: () => { formatFilter = k; renderH2H(); }
    }))));

    if (stats.totalMeetings === 0) {
      h2hWrap.appendChild(el("div", { className: "squad-empty stack-xs" }, [
        el("strong", {
          className: "small",
          text: formatFilter === "ALL"
            ? `No recorded meetings between ${teamACode} and ${teamBCode}`
            : `No ${formatFilter} meetings between ${teamACode} and ${teamBCode}`
        }),
        el("span", { className: "tiny muted", text: "Completed matches you score will build their live head-to-head comparison." })
      ]));
      return;
    }

    h2hWrap.appendChild(el("div", { className: "h2h-kpis" }, [
      h2hKpiCol(stats.teamA.code, stats.teamA.wins, stats.teamA.wins === 1 ? "win" : "wins", "win-a"),
      h2hKpiCol("TIED", stats.ties, stats.liveMeetings > 0 ? `${stats.liveMeetings} live` : "draws/ties", ""),
      h2hKpiCol(stats.teamB.code, stats.teamB.wins, stats.teamB.wins === 1 ? "win" : "wins", "win-b")
    ]));

    if (stats.completedMeetings > 0) {
      const tot = stats.completedMeetings;
      h2hWrap.appendChild(el("div", { className: "h2h-split" }, [
        stats.teamA.wins > 0 ? el("div", { className: "h2h-seg-a", style: { flex: String(stats.teamA.wins / tot) } }) : null,
        stats.ties > 0 ? el("div", { className: "h2h-seg-t", style: { flex: String(stats.ties / tot) } }) : null,
        stats.teamB.wins > 0 ? el("div", { className: "h2h-seg-b", style: { flex: String(stats.teamB.wins / tot) } }) : null
      ]));
    } else {
      h2hWrap.appendChild(el("p", {
        className: "tiny muted",
        style: { margin: 0, textAlign: "center" },
        text: "First meeting currently in progress — win tally updates when completed."
      }));
    }

    h2hWrap.appendChild(el("div", { className: "divider", style: { margin: "2px 0" } }));
    const ta = stats.teamA;
    const tb = stats.teamB;
    h2hWrap.appendChild(el("div", { className: "stack-xs" }, [
      h2hStatRow(
        "Highest Total",
        ta.highestTotal ?? "—",
        tb.highestTotal ?? "—",
        ta.highestTotal !== null && (tb.highestTotal === null || ta.highestTotal > tb.highestTotal),
        tb.highestTotal !== null && (ta.highestTotal === null || tb.highestTotal > ta.highestTotal)
      ),
      h2hStatRow("Lowest Total", ta.lowestTotal ?? "—", tb.lowestTotal ?? "—"),
      h2hStatRow(
        "Avg Score",
        ta.averageScore !== null ? ta.averageScore.toFixed(1) : "—",
        tb.averageScore !== null ? tb.averageScore.toFixed(1) : "—",
        ta.averageScore !== null && tb.averageScore !== null && ta.averageScore > tb.averageScore,
        ta.averageScore !== null && tb.averageScore !== null && tb.averageScore > ta.averageScore
      ),
      h2hStatRow(
        "Run Rate",
        ta.runRate !== null ? ta.runRate.toFixed(2) : "—",
        tb.runRate !== null ? tb.runRate.toFixed(2) : "—",
        ta.runRate !== null && tb.runRate !== null && ta.runRate > tb.runRate,
        ta.runRate !== null && tb.runRate !== null && tb.runRate > ta.runRate
      ),
      h2hStatRow(
        "Fours / Sixes",
        `${ta.totalFours} / ${ta.totalSixes}`,
        `${tb.totalFours} / ${tb.totalSixes}`,
        (ta.totalFours + ta.totalSixes) > (tb.totalFours + tb.totalSixes),
        (tb.totalFours + tb.totalSixes) > (ta.totalFours + ta.totalSixes)
      ),
      h2hStatRow(
        "Wickets Taken",
        String(ta.totalWicketsTaken),
        String(tb.totalWicketsTaken),
        ta.totalWicketsTaken > tb.totalWicketsTaken,
        tb.totalWicketsTaken > ta.totalWicketsTaken
      )
    ]));

    if (stats.recentMeetings.length) {
      h2hWrap.appendChild(el("div", { className: "divider", style: { margin: "2px 0" } }));
      h2hWrap.appendChild(el("span", { className: "field-label", text: "Recent Meetings" }));
      h2hWrap.appendChild(el("div", { className: "stack-xs" }, stats.recentMeetings.map((mt) => {
        const badgeText = mt.outcome === "TEAM_A"
          ? `${ta.code} WIN`
          : mt.outcome === "TEAM_B"
            ? `${tb.code} WIN`
            : mt.outcome === "TIE" ? "TIE" : "LIVE";
        const badgeCls = mt.outcome === "TEAM_A"
          ? "tag tag-primary tag-pill"
          : mt.outcome === "TEAM_B"
            ? "tag tag-tertiary tag-pill"
            : mt.outcome === "TIE" ? "tag tag-gold tag-pill" : "tag tag-pill";
        return el("div", { className: "h2h-meeting" }, [
          el("div", { className: "row-between", style: { gap: "8px" } }, [
            el("div", { className: "row-gap min-w-0", style: { gap: "6px", flex: "1" } }, [
              el("span", { className: "tag", text: mt.formatLabel }),
              el("span", { className: "tiny muted text-ellipsis", text: mt.venue || mt.title })
            ]),
            el("span", { className: badgeCls, style: { flexShrink: 0 }, text: badgeText })
          ]),
          el("strong", { className: "small mono", text: mt.scoreSummary }),
          mt.resultText ? el("span", { className: "tiny muted text-ellipsis", text: mt.resultText }) : null
        ]);
      })));
    }
  };
  renderH2H();

  const body = el("div", { className: "match-form" }, [overview, currentCard, h2hWrap]);
  openModal("Match Preview", body, [
    el("button", { type: "button", className: "btn btn-ghost", onClick: () => { closeModal(); onShare?.(); } }, [
      svgIcon("share", 16),
      el("span", { text: "Share" })
    ]),
    el("button", { type: "button", className: "btn btn-primary", style: { flex: "1" }, onClick: () => { closeModal(); onOpenMatch?.(); } }, [
      svgIcon("play", 15),
      el("span", { text: match.status === "COMPLETED" ? "View Scorecard" : "Open Live Score" })
    ])
  ], true);
}

export function openSeriesStandingsModal({ matches, t }) {
  const seriesNames = availableSeriesNames(matches);
  let selected = seriesNames[0] || "";
  const body = el("div", { className: "match-form" });

  const renderBody = () => {
    while (body.firstChild) body.removeChild(body.firstChild);
    if (!seriesNames.length) {
      body.appendChild(el("div", { className: "form-section center-col" }, [
        el("strong", { className: "small", text: "No Tournaments / Series Yet" }),
        el("p", {
          className: "tiny muted",
          style: { margin: 0, textAlign: "center" },
          text: "Add a Tournament / Series name when creating a match to track live points and ICC Net Run Rate."
        })
      ]));
      return;
    }

    body.appendChild(el("div", { className: "chip-scroll" }, seriesNames.map((name) => el("button", {
      type: "button",
      className: selected === name ? "chip chip-active" : "chip",
      text: name,
      onClick: () => { selected = name; renderBody(); }
    }))));

    const table = computeSeriesStandings(matches, selected);
    body.appendChild(el("div", { className: "row-between tiny muted" }, [
      el("span", { text: table.seriesName }),
      el("span", { className: "mono", text: `${table.completedMatches}/${table.totalMatches} completed` })
    ]));

    const thead = el("thead", {}, [
      el("tr", {}, [
        el("th", { text: "Team" }),
        el("th", { text: "P" }),
        el("th", { text: "W" }),
        el("th", { text: "L" }),
        el("th", { text: "T" }),
        el("th", { text: "Pts" }),
        el("th", { text: "NRR" })
      ])
    ]);
    const tbody = el("tbody", {}, table.rows.map((r, idx) => {
      const nrrStr = `${r.netRunRate >= 0 ? "+" : ""}${r.netRunRate.toFixed(3)}`;
      return el("tr", {}, [
        el("td", {}, [
          el("div", { className: "row-gap", style: { gap: "6px" } }, [
            el("span", { className: "tiny mono muted", text: `${idx + 1}.` }),
            el("strong", { className: "small text-ellipsis", text: r.teamCode || r.teamName })
          ])
        ]),
        el("td", { className: "mono", text: String(r.played) }),
        el("td", { className: "mono", text: String(r.won) }),
        el("td", { className: "mono", text: String(r.lost) }),
        el("td", { className: "mono", text: String(r.tied + r.noResult) }),
        el("td", { className: "mono accent-text", style: { fontWeight: 800 }, text: String(r.points) }),
        el("td", { className: r.netRunRate >= 0 ? "mono accent-text" : "mono muted", text: nrrStr })
      ]);
    }));
    body.appendChild(el("div", { className: "card table-wrap", style: { padding: "8px 10px" } }, [
      el("table", { className: "sc-table standings-table" }, [thead, tbody])
    ]));
    body.appendChild(el("p", {
      className: "tiny muted",
      style: { margin: 0 },
      text: "Points: Win = 2, Tie / No Result = 1. All-out innings count full allocated overs in ICC NRR."
    }));
  };

  renderBody();
  openModal("Series Points Table", body, [
    el("button", { type: "button", className: "btn btn-primary", text: t?.close || "Close", onClick: closeModal })
  ], true);
}

export function openDlsCalculatorModal({ activeMatch, snap, t, lang = "en", onApply }) {
  const isBn = lang === "bn";
  const activeInn = snap ? activeInnings(snap) : null;
  const isLiveChase = Boolean(activeMatch && activeMatch.status === "LIVE" && snap?.activeInningsNumber === 2);
  const isLivePrefilled = Boolean(activeMatch && activeMatch.status !== "COMPLETED");

  const initFormat = activeMatch?.format === "ODI" ? "ODI" : "T20I";
  const defOvers = activeMatch?.totalOvers > 0 ? Math.min(50, activeMatch.totalOvers) : (initFormat === "ODI" ? 50 : 20);
  const inn1Score = activeMatch
    ? (snap?.innings1?.r ?? activeMatch?.innings1Score ?? 0)
    : (initFormat === "ODI" ? 260 : 165);
  const defT2Overs = snap?.dlsRevisedOvers > 0
    ? Math.max(1, Math.min(defOvers, snap.dlsRevisedOvers))
    : Math.max(5, defOvers - (initFormat === "ODI" ? 10 : 4));
  const curWkts = isLiveChase ? Math.max(0, Math.min(9, activeInn?.w || 0)) : 0;

  const team1Label = snap?.innings1?.bc || "Team 1";
  const team2Label = snap?.innings2?.bc || snap?.innings1?.blc || "Team 2";

  let scenario = isLiveChase ? "mid" : "second"; // second | mid | first
  let fmt = initFormat;
  let initOvers = defOvers;
  let t2Wkts = curWkts;

  const t1ScoreIn = el("input", { className: "input mono", type: "number", min: "0", value: String(inn1Score) });
  const t2OvIn = el("input", { className: "input mono", type: "number", min: "1", max: "50", step: "0.1", value: String(defT2Overs) });
  const t1LostIn = el("input", { className: "input mono", type: "number", min: "0", step: "0.1", value: "2" });

  const scenarioWrap = el("div", { className: "dls-scenarios" });
  const fmtWrap = el("div", { className: "seg-2" });
  const initOvVal = el("span", { className: "dls-stepper-val mono", text: String(initOvers) });
  const t2OvVal = el("span", { className: "dls-stepper-val mono", text: String(defT2Overs) });
  const wktsVal = el("span", { className: "dls-stepper-val mono", text: String(t2Wkts) });

  const wktsRow = el("div", { className: "dls-stepper-row" });
  const t1LostField = el("div");
  const step2Sub = el("span", { className: "tiny muted" });
  const resBox = el("div", { className: "dls-result-box" });
  let lastResult = null;

  const makeStepCard = (num, title, subtitleNodeOrText, children) => {
    const subNode = typeof subtitleNodeOrText === "string"
      ? el("span", { className: "tiny muted", text: subtitleNodeOrText })
      : subtitleNodeOrText;
    return el("div", { className: "dls-step-card" }, [
      el("div", { className: "dls-step-head" }, [
        el("span", { className: "dls-step-badge", text: num }),
        el("div", { className: "stack-0" }, [
          el("strong", { className: "dls-step-title", text: title }),
          subNode
        ])
      ]),
      ...children
    ]);
  };

  const makeStepperBtn = (label, ariaLabel, onClick) => el("button", {
    type: "button",
    className: "dls-stepper-btn",
    "aria-label": ariaLabel,
    text: label,
    onClick
  });

  const makeResBar = (label, pct, primary) => {
    const widthPct = Math.max(2, Math.min(100, Number(pct || 0)));
    return el("div", { className: "dls-res-bar-wrap" }, [
      el("div", { className: "row-between" }, [
        el("span", { className: "tiny bold", text: label }),
        el("span", { className: "tiny mono bold", text: `${widthPct.toFixed(1)}%` })
      ]),
      el("div", { className: "dls-res-track" }, [
        el("div", {
          className: primary ? "dls-res-fill primary" : "dls-res-fill alt",
          style: { width: `${widthPct}%` }
        })
      ])
    ]);
  };

  const updateScenarioCopy = () => {
    if (scenario === "second") {
      step2Sub.textContent = isBn
        ? "২য় দল মোট কত ওভার খেলার সুযোগ পাবে তা ঠিক করুন"
        : "Set how many total overs Team 2 will get to chase.";
    } else if (scenario === "mid") {
      step2Sub.textContent = isBn
        ? "খেলা থামার সময় কত উইকেট পড়েছে এবং ২য় দল মোট কত ওভার পাবে"
        : "Set Team 2's revised total overs and wickets already lost.";
    } else {
      step2Sub.textContent = isBn
        ? "১ম ইনিংসে কত ওভার কাটা গেছে এবং ২য় দল কত ওভার পাবে"
        : "Enter overs lost during 1st innings and Team 2's total overs.";
    }
    wktsRow.classList.toggle("hidden", scenario !== "mid");
    t1LostField.classList.toggle("hidden", scenario !== "first");
  };

  const computeAndRender = () => {
    const safeInit = Math.max(1, Math.min(50, initOvers));
    const t1Score = Math.max(0, Math.floor(Number(t1ScoreIn.value || 0)));
    const t1Lost = scenario === "first"
      ? Math.max(0, Math.min(safeInit - 1, cricketOversToDecimal(Number(t1LostIn.value || 0))))
      : 0;
    const t2Ov = Math.max(1, Math.min(safeInit, cricketOversToDecimal(Number(t2OvIn.value || safeInit))));
    const effWkts = scenario === "mid" ? Math.max(0, Math.min(9, t2Wkts)) : 0;

    initOvVal.textContent = String(safeInit);
    t2OvVal.textContent = t2Ov % 1 === 0 ? String(t2Ov) : t2Ov.toFixed(1);
    wktsVal.textContent = String(t2Wkts);

    lastResult = computeDls({
      format: fmt,
      initialOvers: safeInit,
      team1Score: t1Score,
      team2RevisedOvers: t2Ov,
      team2WicketsLost: effWkts,
      team1OversLost: t1Lost
    });

    while (resBox.firstChild) resBox.removeChild(resBox.firstChild);
    resBox.appendChild(el("div", { className: "dls-step-head" }, [
      el("span", { className: "dls-step-badge active", text: "3" }),
      el("strong", {
        className: "tiny mono accent-text",
        text: isBn ? "চূড়ান্ত ডিএলএস ফলাফল" : "DLS RESULT SUMMARY"
      })
    ]));
    resBox.appendChild(el("div", { className: "row-between", style: { alignItems: "flex-end" } }, [
      el("div", { className: "stack-0" }, [
        el("span", { className: "tiny muted", text: isBn ? "নতুন জয়ের টার্গেট" : "Revised Target" }),
        el("strong", { className: "big-kpi accent-text", text: String(lastResult.revisedTarget) })
      ]),
      el("div", { className: "stack-0", style: { textAlign: "end" } }, [
        el("span", { className: "tiny muted", text: isBn ? "পার স্কোর (টাই)" : "Par Score (Tie)" }),
        el("strong", { className: "vs-score-num", text: String(lastResult.parScore) })
      ])
    ]));

    const ovText = t2Ov % 1 === 0 ? String(t2Ov) : t2Ov.toFixed(1);
    const explainText = isBn
      ? `জিততে ${team2Label}-কে ${ovText} ওভারে ${lastResult.revisedTarget} রান করতে হবে। এই মুহূর্তে ${lastResult.parScore} রান হলে ম্যাচ টাই হবে।`
      : `${team2Label} needs ${lastResult.revisedTarget} runs in ${ovText} overs to win. ${lastResult.parScore} runs is a tie (Par score).`;

    const summaryBox = el("div", { className: "dls-explain-box" }, [
      el("span", { className: "tiny bold", text: explainText })
    ]);
    if (isLiveChase && activeInn) {
      const diff = (activeInn.r || 0) - lastResult.parScore;
      let statusLine = "";
      if (diff > 0) statusLine = isBn ? `${team2Label} এখন (${activeInn.r}) পার স্কোর থেকে ${diff} রানে এগিয়ে।` : `${team2Label} (${activeInn.r}) is ${diff} runs ahead of Par.`;
      else if (diff < 0) statusLine = isBn ? `${team2Label} এখন (${activeInn.r}) পার স্কোর থেকে ${Math.abs(diff)} রানে পিছিয়ে।` : `${team2Label} (${activeInn.r}) is ${Math.abs(diff)} runs behind Par.`;
      else statusLine = isBn ? `${team2Label} এখন পার স্কোরে সমান সমান (${activeInn.r})!` : `${team2Label} is level with Par (${activeInn.r})!`;
      summaryBox.appendChild(el("span", {
        className: diff >= 0 ? "tiny bold accent-text" : "tiny bold danger-text",
        text: statusLine
      }));
    }
    resBox.appendChild(summaryBox);

    resBox.appendChild(el("div", { className: "stack-xs", style: { marginTop: "4px" } }, [
      el("span", {
        className: "tiny muted bold",
        text: isBn ? `ব্যাটিং রিসোর্স তুলনা (G50: ${lastResult.g50Used})` : `Resource Comparison (G50: ${lastResult.g50Used})`
      }),
      makeResBar(team1Label, lastResult.resourceTeam1Pct, true),
      makeResBar(team2Label, lastResult.resourceTeam2Pct, false)
    ]));
  };

  const renderScenarios = () => {
    while (scenarioWrap.firstChild) scenarioWrap.removeChild(scenarioWrap.firstChild);
    const items = [
      ["second", isBn ? "২য় ইনিংসের আগে" : "2nd Inn Rain"],
      ["mid", isBn ? "রান তাড়ার মাঝে" : "Mid-Chase Stop"],
      ["first", isBn ? "১ম ইনিংসে ওভার কাটা" : "1st Inn Shortened"]
    ];
    items.forEach(([key, label]) => {
      scenarioWrap.appendChild(el("button", {
        type: "button",
        className: scenario === key ? "chip active" : "chip",
        text: label,
        onClick: () => {
          scenario = key;
          renderScenarios();
          updateScenarioCopy();
          computeAndRender();
        }
      }));
    });
  };

  const renderFmt = () => {
    while (fmtWrap.firstChild) fmtWrap.removeChild(fmtWrap.firstChild);
    ["T20I", "ODI"].forEach((code) => {
      fmtWrap.appendChild(el("button", {
        type: "button",
        className: fmt === code ? "seg-opt active" : "seg-opt",
        text: code === "ODI" ? "ODI (50 ov)" : "T20I (20 ov)",
        onClick: () => {
          fmt = code;
          initOvers = code === "ODI" ? 50 : 20;
          if (Number(t2OvIn.value || 0) > initOvers) t2OvIn.value = String(initOvers);
          renderFmt();
          computeAndRender();
        }
      }));
    });
  };

  wktsRow.appendChild(el("div", { className: "stack-0", style: { flex: "1" } }, [
    el("span", { className: "dls-stepper-label", text: isBn ? `ইতিমধ্যে পড়া উইকেট (${team2Label})` : `Wickets Lost Before Rain (${team2Label})` }),
    el("span", { className: "tiny muted", text: isBn ? "উইকেট বেশি পড়লে পার স্কোর বেড়ে যায়" : "More wickets lost raises the DLS par score" })
  ]));
  wktsRow.appendChild(el("div", { className: "dls-stepper-controls" }, [
    makeStepperBtn("−", "Decrease wickets", () => { if (t2Wkts > 0) { t2Wkts -= 1; computeAndRender(); } }),
    wktsVal,
    makeStepperBtn("+", "Increase wickets", () => { if (t2Wkts < 9) { t2Wkts += 1; computeAndRender(); } })
  ]));

  t1LostField.appendChild(field(
    isBn ? "১ম ইনিংসে নষ্ট হওয়া ওভার" : "Overs Lost in 1st Innings",
    t1LostIn
  ));

  [t1ScoreIn, t2OvIn, t1LostIn].forEach((inp) => inp.addEventListener("input", computeAndRender));
  renderScenarios();
  renderFmt();
  updateScenarioCopy();
  computeAndRender();

  const body = el("div", { className: "match-form" }, [
    isLivePrefilled
      ? el("span", {
        className: "tag tag-primary tag-pill",
        style: { alignSelf: "flex-start" },
        text: isBn ? "লাইভ ম্যাচ থেকে তথ্য নেওয়া হয়েছে" : "LIVE MATCH PRE-FILLED"
      })
      : el("p", {
        className: "tiny muted",
        style: { margin: 0 },
        text: isBn ? "বৃষ্টিতে ওভার কমলে ৩টি সহজ ধাপে নতুন টার্গেট বের করুন।" : "Follow 3 simple steps to calculate the rain-adjusted target."
      }),
    el("div", { className: "stack-xs" }, [
      el("span", { className: "field-label", text: isBn ? "কখন বৃষ্টি হয়েছে?" : "When did rain interrupt?" }),
      scenarioWrap
    ]),
    makeStepCard(
      "1",
      isBn ? "ম্যাচ ও ১ম ইনিংস" : "Match & 1st Innings",
      isBn ? "বৃষ্টির আগের নির্ধারিত ওভার এবং ১ম দলের মোট রান লিখুন" : "Enter the original overs and Team 1's total runs.",
      [
        fmtWrap,
        el("div", { className: "dls-stepper-row" }, [
          el("div", { className: "stack-0", style: { flex: "1" } }, [
            el("span", { className: "dls-stepper-label", text: isBn ? "নির্ধারিত ওভার (বৃষ্টির আগে)" : "Scheduled Overs (before rain)" }),
            el("span", { className: "tiny muted", text: isBn ? "ম্যাচটি মূলত কত ওভারের ছিল" : "Full match length per side" })
          ]),
          el("div", { className: "dls-stepper-controls" }, [
            makeStepperBtn("−", "Decrease scheduled overs", () => {
              if (initOvers > 5) {
                initOvers -= 1;
                if (Number(t2OvIn.value || 0) > initOvers) t2OvIn.value = String(initOvers);
                computeAndRender();
              }
            }),
            initOvVal,
            makeStepperBtn("+", "Increase scheduled overs", () => {
              if (initOvers < 50) { initOvers += 1; computeAndRender(); }
            })
          ])
        ]),
        field(isBn ? `${team1Label}-এর মোট রান (১ম ইনিংস)` : `${team1Label} Total Runs (1st Innings)`, t1ScoreIn)
      ]
    ),
    makeStepCard(
      "2",
      isBn ? "বৃষ্টির বিরতি ও ওভার" : "Rain Interruption",
      step2Sub,
      [
        el("div", { className: "dls-stepper-row" }, [
          el("div", { className: "stack-0", style: { flex: "1" } }, [
            el("span", { className: "dls-stepper-label", text: isBn ? `${team2Label}-এর নতুন মোট ওভার` : `${team2Label} Total Overs (after rain)` }),
            el("span", { className: "tiny muted", text: isBn ? `সর্বোচ্চ ${initOvers} ওভার` : `Max ${initOvers} overs` })
          ]),
          el("div", { className: "dls-stepper-controls" }, [
            makeStepperBtn("−", "Decrease Team 2 overs", () => {
              const cur = Number(t2OvIn.value || initOvers);
              const next = Math.max(1, cur - 1);
              t2OvIn.value = next % 1 === 0 ? String(next) : next.toFixed(1);
              computeAndRender();
            }),
            t2OvVal,
            makeStepperBtn("+", "Increase Team 2 overs", () => {
              const cur = Number(t2OvIn.value || initOvers);
              const next = Math.min(initOvers, cur + 1);
              t2OvIn.value = next % 1 === 0 ? String(next) : next.toFixed(1);
              computeAndRender();
            })
          ])
        ]),
        field(isBn ? "দশমিক ওভার লিখুন (যেমন 14.3)" : "Exact Overs (e.g. 14.3)", t2OvIn),
        wktsRow,
        t1LostField
      ]
    ),
    resBox
  ]);

  const footer = [
    el("button", { type: "button", className: "btn btn-ghost", text: isBn ? "বন্ধ করুন" : (t?.close || "Close"), onClick: closeModal })
  ];
  if (isLivePrefilled && typeof onApply === "function") {
    footer.push(el("button", {
      type: "button",
      className: "btn btn-primary",
      text: isBn ? "ম্যাচে প্রয়োগ করুন" : "Apply Revised Target",
      onClick: () => {
        if (!lastResult) return;
        const revisedWhole = Math.max(1, Math.min(50, Math.floor(cricketOversToDecimal(Number(t2OvIn.value || defOvers)))));
        closeModal();
        onApply({ revisedTarget: lastResult.revisedTarget, revisedOvers: revisedWhole });
      }
    }));
  }
  openModal(isBn ? "ডিএলএস বৃষ্টি টার্গেট" : "DLS Rain Target", body, footer, true);
}

export function openEditDeliveryModal({ ball, t, onSave }) {
  let runsBat = Math.max(0, Number(ball.runsBat || 0));
  let extraType = ball.extraType || "NONE";
  let extraRuns = Math.max(0, Number(ball.extraRuns || 0));
  let isWicket = Boolean(ball.wicket);
  let wicketType = ball.wicketType || "CAUGHT";
  const dismissedIn = el("input", { className: "input", value: ball.dismissedBatter || ball.batterName || "", placeholder: "Dismissed batter" });
  const wrap = el("div", { className: "match-form" });

  const render = () => {
    while (wrap.firstChild) wrap.removeChild(wrap.firstChild);
    wrap.appendChild(el("div", { className: "alert-strip info", style: { justifyContent: "flex-start" } }, [
      el("span", { className: "tiny", text: `Ball ${ball.overNumber}.${ball.ballInOver} • ${ball.bowlerName} → ${ball.batterName}. Saving replays this innings cleanly.` })
    ]));

    wrap.appendChild(formSection("Extra Type", [
      chipRow(
        [
          { id: "NONE", label: "Legal" },
          { id: "WIDE", label: "Wide" },
          { id: "NO_BALL", label: "No Ball" },
          { id: "BYE", label: "Bye" },
          { id: "LEG_BYE", label: "Leg Bye" },
          { id: "PENALTY", label: "Penalty" }
        ],
        extraType,
        (k) => {
          extraType = k;
          if (k === "WIDE" || k === "BYE" || k === "LEG_BYE" || k === "PENALTY") runsBat = 0;
          if (k === "PENALTY") extraRuns = 5;
          render();
        },
        (x) => x.label,
        (x) => x.id
      )
    ]));

    if (extraType === "NONE" || extraType === "NO_BALL") {
      wrap.appendChild(formSection("Runs Off Bat", [
        el("div", { className: "grid-3" }, [0, 1, 2, 3, 4, 6].map((n) => el("button", {
          type: "button",
          className: runsBat === n ? "chip chip-active chip-fill" : "chip chip-fill",
          text: String(n),
          onClick: () => { runsBat = n; render(); }
        })))
      ]));
    }
    if (extraType === "WIDE" || extraType === "BYE" || extraType === "LEG_BYE") {
      wrap.appendChild(formSection("Extra Runs", [
        el("div", { className: "grid-3" }, [0, 1, 2, 3, 4].map((n) => el("button", {
          type: "button",
          className: extraRuns === n ? "chip chip-active chip-fill" : "chip chip-fill",
          text: String(n),
          onClick: () => { extraRuns = n; render(); }
        })))
      ]));
    }

    const wktChk = el("input", {
      type: "checkbox",
      className: "switch",
      checked: isWicket,
      onChange: (e) => { isWicket = e.target.checked; render(); }
    });
    const wktChildren = [
      el("label", { className: "toggle-row", style: { borderBottom: 0, paddingBottom: 0 } }, [
        el("span", { className: "small", text: "Wicket on this ball" }),
        wktChk
      ])
    ];
    if (isWicket) {
      const types = allowedWicketTypes(extraType, false);
      if (!types.some((x) => x.id === wicketType)) wicketType = types[0]?.id || "CAUGHT";
      wktChildren.push(chipRow(types, wicketType, (k) => { wicketType = k; render(); }, (x) => x.label, (x) => x.id));
      wktChildren.push(field("Dismissed Batter", dismissedIn));
    }
    wrap.appendChild(formSection("Dismissal", wktChildren));
  };
  render();

  openModal("Edit Delivery", wrap, [
    el("button", { type: "button", className: "btn btn-ghost", text: t?.cancel || "Cancel", onClick: closeModal }),
    el("button", {
      type: "button",
      className: "btn btn-primary",
      text: "Save & Replay",
      onClick: () => {
        closeModal();
        onSave?.({
          runsBat: ["WIDE", "BYE", "LEG_BYE", "PENALTY"].includes(extraType) ? 0 : runsBat,
          extraType,
          extraRuns: extraType === "PENALTY" ? 5 : (extraType === "NONE" || extraType === "NO_BALL" ? 0 : extraRuns),
          isWicket,
          wicketType: isWicket ? wicketType : "",
          dismissedBatterName: isWicket ? (dismissedIn.value.trim() || ball.batterName) : ""
        });
      }
    })
  ]);
}

function knockoutSummaryText(teamCount) {
  if (teamCount < 2) return "Add 2+ teams to build the elimination bracket";
  let size = 2;
  while (size < teamCount) size *= 2;
  const byes = size - teamCount;
  const rounds = Math.round(Math.log2(size));
  const startName = size === 2
    ? "Direct Final"
    : size === 4
      ? "Semi-Finals → Final"
      : size === 8
        ? "Quarter-Finals → SF → Final"
        : "Round of 16 → QF → SF → Final";
  return byes > 0 ? `${startName} (${byes} auto BYE)` : `${startName} • ${rounds} rounds`;
}

function buildTournamentTypeSelector(selected, onSelect) {
  return el("div", { className: "tn-type-grid" }, TOURNAMENT_TYPES.map((tp) => el("button", {
    type: "button",
    className: selected === tp.id ? "tn-type-card active" : "tn-type-card",
    onClick: () => onSelect(tp.id)
  }, [
    el("strong", { className: "small", text: tp.label }),
    el("span", { className: "tiny", style: { opacity: "0.85" }, text: tp.subtitle })
  ])));
}

export function openCreateTournamentModal({ onCreate }) {
  let tournamentType = "LEAGUE";
  let format = "T20I";
  let doubleRoundRobin = false;
  let shuffleKnockout = false;
  const nameIn = el("input", { type: "text", className: "input", placeholder: "e.g. Dhaka Premier Cup 2026" });
  const oversIn = el("input", { type: "number", className: "input mono", min: "1", max: "200", value: "20" });
  const maxBwlIn = el("input", { type: "number", className: "input mono", min: "1", max: "100", value: "4" });
  const drsIn = el("input", { type: "number", className: "input mono", min: "0", max: "10", value: "2" });
  const venueIn = el("input", { type: "text", className: "input", placeholder: "Stadium name (optional)" });
  const errEl = el("div", { className: "alert-strip danger hidden", role: "alert" });

  const drafts = [0, 1].map((i) => ({
    id: `t_${Date.now().toString(36)}_${i}`,
    name: "",
    code: "",
    colorHex: TEAM_COLOR_PALETTE[i % TEAM_COLOR_PALETTE.length]?.hex || "",
    playersText: ""
  }));

  const typeWrap = el("div");
  const modeRuleWrap = el("div");
  const fmtWrap = el("div", { className: "row-gap wrap" });
  const countWrap = el("div", { className: "chip-scroll" });
  const teamsWrap = el("div", { className: "stack-sm" });
  const rrToggle = el("input", { type: "checkbox", checked: false });
  rrToggle.addEventListener("change", () => { doubleRoundRobin = rrToggle.checked; });
  const shuffleToggle = el("input", { type: "checkbox", checked: false });
  shuffleToggle.addEventListener("change", () => { shuffleKnockout = shuffleToggle.checked; });

  const renderModeRule = () => {
    while (modeRuleWrap.firstChild) modeRuleWrap.removeChild(modeRuleWrap.firstChild);
    if (tournamentType === "LEAGUE") {
      modeRuleWrap.appendChild(el("label", { className: "row-between tn-toggle-row" }, [
        el("div", { className: "stack-0" }, [
          el("span", { className: "dls-stepper-label", text: "Double Round-Robin" }),
          el("span", { className: "tiny muted", text: "Each team plays every other team twice" })
        ]),
        rrToggle
      ]));
    } else {
      modeRuleWrap.appendChild(el("label", { className: "row-between tn-toggle-row" }, [
        el("div", { className: "stack-0" }, [
          el("span", { className: "dls-stepper-label", text: "Shuffle Bracket Seed" }),
          el("span", { className: "tiny muted", text: knockoutSummaryText(drafts.length) })
        ]),
        shuffleToggle
      ]));
    }
  };

  const renderType = () => {
    while (typeWrap.firstChild) typeWrap.removeChild(typeWrap.firstChild);
    typeWrap.appendChild(buildTournamentTypeSelector(tournamentType, (next) => {
      tournamentType = next;
      renderType();
      renderModeRule();
    }));
  };

  const setTeamCount = (target) => {
    const safe = Math.max(0, Math.min(16, target));
    while (drafts.length < safe) {
      const idx = drafts.length;
      drafts.push({
        id: `t_${Date.now().toString(36)}_${idx}_${Math.random().toString(36).slice(2, 5)}`,
        name: "",
        code: "",
        colorHex: TEAM_COLOR_PALETTE[idx % TEAM_COLOR_PALETTE.length]?.hex || "",
        playersText: ""
      });
    }
    while (drafts.length > safe) drafts.pop();
    renderCounts();
    renderTeams();
    renderModeRule();
  };

  const renderFmt = () => {
    while (fmtWrap.firstChild) fmtWrap.removeChild(fmtWrap.firstChild);
    [["T20I", "T20I", 20, 4], ["ODI", "ODI", 50, 10], ["CUSTOM", "Custom", 10, 2]].forEach(([code, label, ov, mb]) => {
      fmtWrap.appendChild(el("button", {
        type: "button",
        className: format === code ? "chip active" : "chip",
        text: label,
        onClick: () => {
          format = code;
          oversIn.value = String(ov);
          maxBwlIn.value = String(mb);
          renderFmt();
        }
      }));
    });
  };

  const renderCounts = () => {
    while (countWrap.firstChild) countWrap.removeChild(countWrap.firstChild);
    [0, 2, 3, 4, 5, 6, 8].forEach((n) => {
      countWrap.appendChild(el("button", {
        type: "button",
        className: drafts.length === n ? "chip active" : "chip",
        text: n === 0 ? "Later" : `${n} Teams`,
        onClick: () => setTeamCount(n)
      }));
    });
  };

  const renderTeams = () => {
    while (teamsWrap.firstChild) teamsWrap.removeChild(teamsWrap.firstChild);
    if (drafts.length === 0) {
      teamsWrap.appendChild(el("div", {
        className: "tn-team-card tiny muted",
        text: "No teams added yet. You can add teams, players, and schedule matches anytime later inside the tournament hub."
      }));
      return;
    }
    drafts.forEach((d, idx) => {
      const tName = el("input", { type: "text", className: "input", value: d.name, placeholder: "Team Name" });
      tName.addEventListener("input", () => { d.name = tName.value; errEl.classList.add("hidden"); });
      const tCode = el("input", { type: "text", className: "input mono", value: d.code, maxlength: 5, placeholder: "Code" });
      tCode.addEventListener("input", () => { d.code = tCode.value.toUpperCase(); tCode.value = d.code; });
      const tPlayers = el("textarea", {
        className: "input",
        rows: 2,
        value: d.playersText,
        placeholder: "Players (optional, comma-separated)"
      });
      tPlayers.addEventListener("input", () => { d.playersText = tPlayers.value; });

      const swatches = el("div", { className: "color-swatches" });
      TEAM_COLOR_PALETTE.forEach((opt) => {
        swatches.appendChild(el("button", {
          type: "button",
          className: d.colorHex === opt.hex ? "color-swatch active" : "color-swatch",
          "aria-label": opt.name,
          style: { background: opt.hex },
          onClick: () => { d.colorHex = d.colorHex === opt.hex ? "" : opt.hex; renderTeams(); }
        }));
      });

      const header = el("div", { className: "row-between" }, [
        el("strong", { className: "tiny accent-text", text: `TEAM ${idx + 1}` }),
        el("button", {
          type: "button",
          className: "icon-btn",
          "aria-label": `Remove team ${idx + 1}`,
          onClick: () => { drafts.splice(idx, 1); renderCounts(); renderTeams(); }
        }, [svgIcon("trash", 15)])
      ]);

      teamsWrap.appendChild(el("div", { className: "tn-team-card" }, [
        header,
        el("div", { className: "grid-2" }, [tName, tCode]),
        tPlayers,
        swatches
      ]));
    });
  };

  renderType();
  renderModeRule();
  renderFmt();
  renderCounts();
  renderTeams();

  const body = el("div", { className: "match-form" }, [
    el("p", {
      className: "tiny muted",
      style: { margin: 0 },
      text: "Choose Points Table (League) or Knockout (Bracket). Add teams now or later."
    }),
    field("Tournament Name *", nameIn),
    el("div", { className: "stack-xs" }, [
      el("span", { className: "field-label", text: "Tournament System" }),
      typeWrap
    ]),
    formSection("Format & Rules", [
      fmtWrap,
      el("div", { className: "grid-3" }, [
        field("Overs", oversIn),
        field("Max/Bowler", maxBwlIn),
        field("DRS", drsIn)
      ]),
      field("Default Venue (optional)", venueIn),
      modeRuleWrap
    ]),
    formSection("Teams & Players (Optional Now)", [
      el("div", { className: "row-between", style: { gap: "8px" } }, [
        countWrap,
        el("button", {
          type: "button",
          className: "btn btn-sm btn-tonal",
          text: "+ Team",
          onClick: () => setTeamCount(drafts.length + 1)
        })
      ]),
      teamsWrap
    ]),
    errEl
  ]);

  openModal("New Tournament", body, [
    el("button", { type: "button", className: "btn btn-ghost", text: "Cancel", onClick: closeModal }),
    el("button", {
      type: "button",
      className: "btn btn-primary",
      text: "Create Tournament",
      onClick: () => {
        const cleanName = nameIn.value.trim();
        if (!cleanName) {
          errEl.textContent = "Please enter a tournament name.";
          errEl.classList.remove("hidden");
          return;
        }
        const builtTeams = drafts.map((d) => {
          const nm = String(d.name || "").trim();
          if (!nm) return null;
          const players = [...new Set(String(d.playersText || "").split(/[,\n]+/).map((p) => p.trim()).filter(Boolean))];
          return {
            id: d.id,
            name: nm,
            code: String(d.code || makeCode(nm, "TM")).trim().toUpperCase().slice(0, 6),
            colorHex: d.colorHex || "",
            players
          };
        }).filter(Boolean);

        closeModal();
        onCreate?.({
          name: cleanName,
          tournamentType,
          shuffleKnockout,
          format,
          totalOvers: Math.max(1, Math.min(200, Math.floor(Number(oversIn.value || 20)))),
          maxOversPerBowler: Math.max(1, Math.min(100, Math.floor(Number(maxBwlIn.value || 4)))),
          venue: venueIn.value.trim() || "Stadium",
          drsPerTeam: Math.max(0, Math.min(10, Math.floor(Number(drsIn.value || 2)))),
          doubleRoundRobin,
          teams: builtTeams
        });
      }
    })
  ], true);
}

export function openTournamentHubModal({
  tournament, allMatches, onSaveTournament, onDeleteTournament, onStartFixture, onOpenMatch, initialTab = "fixtures"
}) {
  let activeTab = initialTab; // fixtures | points | teams | settings
  let current = { ...tournament };

  const tabBar = el("div", { className: "seg-4" });
  const content = el("div", { className: "stack-sm" });
  const byId = new Map((allMatches || []).map((m) => [m.id, m]));
  const teamById = (id) => (current.teams || []).find((tm) => tm.id === id);

  const reopenHub = (tab = activeTab) => {
    openTournamentHubModal({
      tournament: current,
      allMatches,
      onSaveTournament,
      onDeleteTournament,
      onStartFixture,
      onOpenMatch,
      initialTab: tab
    });
  };

  const openFixtureEditor = (existingFx = null) => {
    if ((current.teams || []).length < 2) return;
    let aId = existingFx ? existingFx.teamAId : current.teams[0].id;
    let bId = existingFx ? existingFx.teamBId : current.teams[1].id;
    const roundIn = el("input", { type: "text", className: "input", value: existingFx?.roundLabel || "League", placeholder: "League, Semi-Final, Final" });
    const aSel = el("select", { className: "input" }, current.teams.map((tm) => el("option", { value: tm.id, text: `${tm.name} (${tm.code})`, selected: tm.id === aId })));
    const bSel = el("select", { className: "input" }, current.teams.map((tm) => el("option", { value: tm.id, text: `${tm.name} (${tm.code})`, selected: tm.id === bId })));
    aSel.addEventListener("change", () => { aId = aSel.value; });
    bSel.addEventListener("change", () => { bId = bSel.value; });

    openModal(existingFx ? `Edit Match M${existingFx.matchNumber}` : "Add Match", el("div", { className: "match-form" }, [
      field("Round Label", roundIn),
      field("Team A", aSel),
      field("Team B", bSel)
    ]), [
      el("button", { type: "button", className: "btn btn-ghost", text: "Cancel", onClick: () => reopenHub("fixtures") }),
      el("button", {
        type: "button",
        className: "btn btn-primary",
        text: existingFx ? "Save" : "Add",
        onClick: async () => {
          if (aId === bId) return;
          let updatedFixtures;
          if (!existingFx) {
            const nextNum = Math.max(0, ...(current.fixtures || []).map((f) => Number(f.matchNumber || 0))) + 1;
            updatedFixtures = [...(current.fixtures || []), {
              id: `fx_${nextNum}_${Date.now().toString(36).slice(-4)}`,
              roundLabel: roundIn.value.trim() || "League",
              matchNumber: nextNum,
              teamAId: aId,
              teamBId: bId,
              matchId: ""
            }];
          } else {
            updatedFixtures = (current.fixtures || []).map((f) =>
              f.id === existingFx.id ? { ...f, roundLabel: roundIn.value.trim() || "League", teamAId: aId, teamBId: bId } : f
            );
          }
          current = { ...current, fixtures: updatedFixtures };
          await onSaveTournament?.(current);
          reopenHub("fixtures");
        }
      })
    ]);
  };

  const openTeamEditor = (existingTeam = null) => {
    let colorHex = existingTeam?.colorHex || TEAM_COLOR_PALETTE[(current.teams || []).length % TEAM_COLOR_PALETTE.length]?.hex || "";
    const tName = el("input", { type: "text", className: "input", value: existingTeam?.name || "", placeholder: "Team Name *" });
    const tCode = el("input", { type: "text", className: "input mono", maxlength: 5, value: existingTeam?.code || "", placeholder: "Short Code" });
    tCode.addEventListener("input", () => { tCode.value = tCode.value.toUpperCase(); });
    const tPlayers = el("textarea", {
      className: "input",
      rows: 3,
      value: (existingTeam?.players || []).join(", "),
      placeholder: "Players (comma-separated, add now or later)"
    });
    const swatches = el("div", { className: "color-swatches" });
    const drawSwatches = () => {
      while (swatches.firstChild) swatches.removeChild(swatches.firstChild);
      TEAM_COLOR_PALETTE.forEach((opt) => {
        swatches.appendChild(el("button", {
          type: "button",
          className: colorHex === opt.hex ? "color-swatch active" : "color-swatch",
          "aria-label": opt.name,
          style: { background: opt.hex },
          onClick: () => { colorHex = colorHex === opt.hex ? "" : opt.hex; drawSwatches(); }
        }));
      });
    };
    drawSwatches();

    openModal(existingTeam ? "Edit Team" : "Add Team", el("div", { className: "match-form" }, [
      field("Team Name *", tName),
      field("Short Code", tCode),
      el("div", { className: "stack-xs" }, [el("span", { className: "field-label", text: "Jersey Color" }), swatches]),
      field("Players (optional, comma-separated)", tPlayers)
    ]), [
      el("button", { type: "button", className: "btn btn-ghost", text: "Cancel", onClick: () => reopenHub("teams") }),
      el("button", {
        type: "button",
        className: "btn btn-primary",
        text: existingTeam ? "Save Team" : "Add Team",
        onClick: async () => {
          const clean = tName.value.trim();
          if (!clean) return;
          const players = [...new Set(tPlayers.value.split(/[,\n]+/).map((x) => x.trim()).filter(Boolean))];
          const saved = {
            id: existingTeam?.id || `t_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 5)}`,
            name: clean,
            code: (tCode.value.trim().toUpperCase() || makeCode(clean, "TM")).slice(0, 6),
            colorHex,
            players
          };
          const updatedTeams = existingTeam
            ? (current.teams || []).map((x) => x.id === existingTeam.id ? saved : x)
            : [...(current.teams || []), saved];
          current = { ...current, teams: updatedTeams };
          await onSaveTournament?.(current);
          reopenHub("teams");
        }
      })
    ]);
  };

  const bracketScoreForTeam = (match, team) => {
    if (!match || !team) return "";
    const snap = decodeSnapshot(match.snapshotJson);
    const nm = String(team.name || "").trim().toLowerCase();
    const cd = String(team.code || "").trim().toLowerCase();
    const inn = [snap?.innings1, snap?.innings2].filter(Boolean).find((x) =>
      String(x.bt || "").trim().toLowerCase() === nm || String(x.bc || "").trim().toLowerCase() === cd
    );
    return inn ? `${inn.r || 0}/${inn.w || 0} (${oversText(inn.lb || 0)})` : "";
  };

  const renderContent = () => {
    while (content.firstChild) content.removeChild(content.firstChild);
    const isKo = normalizeTournamentType(current.tournamentType) === "KNOCKOUT";
    const standings = computeTournamentStandings(current, allMatches);
    const bracket = isKo ? resolveKnockoutBracket(current, allMatches) : null;

    if (activeTab === "fixtures" && isKo && bracket) {
      // Knockout Bracket View
      const hasStarted = (current.fixtures || []).some((f) => Boolean(f.matchId));
      if (bracket.championTeam) {
        content.appendChild(el("div", { className: "ko-champ-banner" }, [
          svgIcon("trophy", 28),
          el("div", { className: "stack-0" }, [
            el("span", { className: "tiny bold", text: "TOURNAMENT CHAMPION" }),
            el("strong", { text: `${bracket.championTeam.name} (${bracket.championTeam.code})` })
          ])
        ]));
      }
      if ((current.teams || []).length >= 2) {
        content.appendChild(el("div", { className: "row-between", style: { gap: "6px", flexWrap: "wrap" } }, [
          el("span", { className: "tiny muted", text: knockoutSummaryText((current.teams || []).length) }),
          !hasStarted
            ? el("div", { className: "row-gap", style: { gap: "6px" } }, [
                el("button", {
                  type: "button",
                  className: "btn btn-sm btn-ghost",
                  text: "Shuffle",
                  onClick: async () => {
                    current = { ...current, fixtures: generateKnockoutBracketFixtures(current.teams, true) };
                    await onSaveTournament?.(current);
                    renderContent();
                  }
                }),
                !(current.fixtures || []).length
                  ? el("button", {
                      type: "button",
                      className: "btn btn-sm btn-primary",
                      text: "Build Bracket",
                      onClick: async () => {
                        current = { ...current, fixtures: generateKnockoutBracketFixtures(current.teams, false) };
                        await onSaveTournament?.(current);
                        renderContent();
                      }
                    })
                  : null
              ])
            : null
        ]));
      }

      if ((current.teams || []).length < 2) {
        content.appendChild(el("div", { className: "tn-team-card stack-sm" }, [
          el("span", { className: "small muted", text: "Add at least 2 teams to generate the Knockout bracket." }),
          el("button", { type: "button", className: "btn btn-sm btn-primary", text: "+ Add Team", onClick: () => openTeamEditor(null) })
        ]));
      } else if (!bracket.rounds.length) {
        content.appendChild(el("div", { className: "tn-team-card stack-sm" }, [
          el("span", { className: "small muted", text: "No knockout bracket generated yet." }),
          el("div", { className: "row-gap wrap" }, [
            el("button", {
              type: "button",
              className: "btn btn-sm btn-primary",
              text: "Generate Bracket",
              onClick: async () => {
                current = { ...current, fixtures: generateKnockoutBracketFixtures(current.teams, false) };
                await onSaveTournament?.(current);
                renderContent();
              }
            }),
            el("button", {
              type: "button",
              className: "btn btn-sm btn-tonal",
              text: "Shuffle & Build",
              onClick: async () => {
                current = { ...current, fixtures: generateKnockoutBracketFixtures(current.teams, true) };
                await onSaveTournament?.(current);
                renderContent();
              }
            })
          ])
        ]));
      } else {
        bracket.rounds.forEach(([roundTitle, items]) => {
          content.appendChild(el("div", { className: "ko-round-label", text: roundTitle }));
          items.forEach((item) => {
            const fx = item.fixture;
            const lm = item.linkedMatch;
            const winId = item.winnerTeam?.id;
            const ready = Boolean(item.teamA && item.teamB);
            const slotRow = (team) => {
              const isW = Boolean(winId && team && winId === team.id);
              const isOut = Boolean(winId && team && winId !== team.id);
              const sc = lm ? bracketScoreForTeam(lm, team) : "";
              return el("div", { className: isOut ? "ko-slot-row eliminated" : "ko-slot-row" }, [
                el("div", { className: "row-gap", style: { gap: "8px", minWidth: 0, flex: "1" } }, [
                  el("span", { className: "team-dot", style: { background: team?.colorHex || (team ? "var(--primary)" : "var(--outline)") } }),
                  el("span", {
                    className: isW ? "small bold accent-text" : "small",
                    style: { overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" },
                    text: team ? `${team.name} (${team.code})${isW ? " ✓" : ""}` : "TBD"
                  })
                ]),
                sc ? el("span", { className: isW ? "tiny mono bold accent-text" : "tiny mono muted", text: sc }) : null
              ]);
            };
            content.appendChild(el("div", { className: winId ? "ko-match-card decided" : "ko-match-card" }, [
              el("div", { className: "row-between", style: { gap: "8px" } }, [
                el("span", { className: "tiny muted bold", text: `M${fx.matchNumber} • ${fx.roundLabel}` }),
                lm
                  ? el("button", {
                      type: "button",
                      className: "btn btn-sm btn-tonal",
                      text: lm.status === "COMPLETED" ? "Summary" : "Score Live",
                      onClick: () => { closeModal(); onOpenMatch?.(lm.id); }
                    })
                  : (ready
                      ? el("button", {
                          type: "button",
                          className: "btn btn-sm btn-primary",
                          text: "Start",
                          onClick: () => { closeModal(); onStartFixture?.(current, fx); }
                        })
                      : el("span", { className: "tiny muted", text: "Awaiting Winner" }))
              ]),
              slotRow(item.teamA),
              el("div", { className: "ko-slot-divider" }),
              slotRow(item.teamB),
              lm && lm.status === "COMPLETED" && lm.resultText
                ? el("span", { className: "tiny accent-text", text: lm.resultText })
                : null
            ]));
          });
        });
      }
      return;
    }

    if (activeTab === "fixtures") {
      content.appendChild(el("div", { className: "row-between", style: { gap: "6px", flexWrap: "wrap" } }, [
        el("span", { className: "tiny muted bold", text: `${standings.completedMatches} / ${standings.totalMatches} COMPLETED` }),
        (current.teams || []).length >= 2
          ? el("div", { className: "row-gap", style: { gap: "6px" } }, [
              el("button", {
                type: "button",
                className: "btn btn-sm btn-ghost",
                text: "Auto",
                onClick: async () => {
                  current = { ...current, fixtures: mergeRoundRobinFixtures(current.fixtures, current.teams, current.doubleRoundRobin) };
                  await onSaveTournament?.(current);
                  renderContent();
                }
              }),
              el("button", { type: "button", className: "btn btn-sm btn-tonal", text: "+ Add Match", onClick: () => openFixtureEditor(null) })
            ])
          : null
      ]));

      if ((current.teams || []).length < 2) {
        content.appendChild(el("div", { className: "tn-team-card stack-sm" }, [
          el("span", { className: "small muted", text: "Add at least 2 teams to schedule fixtures and start tournament matches." }),
          el("button", { type: "button", className: "btn btn-sm btn-primary", text: "+ Add Team", onClick: () => openTeamEditor(null) })
        ]));
      } else if (!(current.fixtures || []).length) {
        content.appendChild(el("div", { className: "tn-team-card stack-sm" }, [
          el("span", { className: "small muted", text: "No matches scheduled yet. Generate a round-robin schedule automatically or add matches manually." }),
          el("div", { className: "row-gap wrap" }, [
            el("button", {
              type: "button",
              className: "btn btn-sm btn-primary",
              text: "Generate Round-Robin",
              onClick: async () => {
                current = { ...current, fixtures: mergeRoundRobinFixtures(current.fixtures, current.teams, current.doubleRoundRobin) };
                await onSaveTournament?.(current);
                renderContent();
              }
            }),
            el("button", { type: "button", className: "btn btn-sm btn-tonal", text: "Manual Match", onClick: () => openFixtureEditor(null) })
          ])
        ]));
      }

      (current.fixtures || []).forEach((fx) => {
        const tA = teamById(fx.teamAId);
        const tB = teamById(fx.teamBId);
        const lm = fx.matchId ? byId.get(fx.matchId) : null;
        let subLine = `${current.format} • ${current.totalOvers} ov`;
        if (lm) {
          if (lm.status === "COMPLETED") subLine = lm.resultText || "Completed";
          else {
            const snap = JSON.parse(lm.snapshotJson || "{}");
            const inn = snap?.innings2 || snap?.innings1;
            subLine = inn ? `${inn.bc || ""} ${inn.r || 0}/${inn.w || 0} (${oversText(inn.lb || 0)})` : "LIVE";
          }
        }
        content.appendChild(el("div", { className: "tn-fixture-card", style: { flexDirection: "column", alignItems: "stretch" } }, [
          el("div", { className: "row-between", style: { gap: "10px" } }, [
            el("div", { className: "stack-0", style: { flex: "1", minWidth: 0 } }, [
              el("span", { className: "tiny muted", text: `M${fx.matchNumber} • ${fx.roundLabel}` }),
              el("strong", { text: `${tA?.code || "TBA"} vs ${tB?.code || "TBA"}` }),
              el("span", { className: lm ? "tiny accent-text" : "tiny muted", text: subLine })
            ]),
            lm
              ? el("button", {
                type: "button",
                className: "btn btn-sm btn-tonal",
                text: lm.status === "COMPLETED" ? "Summary" : "Score Live",
                onClick: () => { closeModal(); onOpenMatch?.(lm.id); }
              })
              : (tA && tB
                ? el("button", {
                  type: "button",
                  className: "btn btn-sm btn-primary",
                  text: "Start",
                  onClick: () => { closeModal(); onStartFixture?.(current, fx); }
                })
                : null)
          ]),
          !lm
            ? el("div", { className: "row-gap", style: { justifyContent: "flex-end", gap: "4px" } }, [
                el("button", { type: "button", className: "btn btn-sm btn-ghost", text: "Edit", onClick: () => openFixtureEditor(fx) }),
                el("button", {
                  type: "button",
                  className: "btn btn-sm btn-ghost danger-text",
                  text: "Remove",
                  onClick: async () => {
                    current = { ...current, fixtures: (current.fixtures || []).filter((x) => x.id !== fx.id) };
                    await onSaveTournament?.(current);
                    renderContent();
                  }
                })
              ])
            : null
        ]));
      });
    } else if (activeTab === "points" && isKo && bracket) {
      content.appendChild(el("div", { className: "row-between" }, [
        el("span", { className: "tiny muted bold", text: `ALL MATCHES (${bracket.totalMatches})` }),
        (current.teams || []).length >= 2
          ? el("button", { type: "button", className: "btn btn-sm btn-tonal", text: "+ Add Match", onClick: () => openFixtureEditor(null) })
          : null
      ]));
      [...bracket.fixturesById.values()].forEach((item) => {
        const fx = item.fixture;
        const lm = item.linkedMatch;
        content.appendChild(el("div", { className: "tn-fixture-card", style: { flexDirection: "column", alignItems: "stretch" } }, [
          el("div", { className: "row-between", style: { gap: "10px" } }, [
            el("div", { className: "stack-0", style: { flex: "1", minWidth: 0 } }, [
              el("span", { className: "tiny muted", text: `M${fx.matchNumber} • ${fx.roundLabel}` }),
              el("strong", { text: `${item.teamA?.code || "TBD"} vs ${item.teamB?.code || "TBD"}` })
            ]),
            lm
              ? el("button", {
                  type: "button",
                  className: "btn btn-sm btn-tonal",
                  text: lm.status === "COMPLETED" ? "Summary" : "Score Live",
                  onClick: () => { closeModal(); onOpenMatch?.(lm.id); }
                })
              : (item.teamA && item.teamB
                  ? el("button", {
                      type: "button",
                      className: "btn btn-sm btn-primary",
                      text: "Start",
                      onClick: () => { closeModal(); onStartFixture?.(current, fx); }
                    })
                  : null)
          ]),
          !lm
            ? el("div", { className: "row-gap", style: { justifyContent: "flex-end", gap: "4px" } }, [
                el("button", { type: "button", className: "btn btn-sm btn-ghost", text: "Edit", onClick: () => openFixtureEditor(fx) }),
                el("button", {
                  type: "button",
                  className: "btn btn-sm btn-ghost danger-text",
                  text: "Remove",
                  onClick: async () => {
                    current = { ...current, fixtures: (current.fixtures || []).filter((x) => x.id !== fx.id) };
                    await onSaveTournament?.(current);
                    renderContent();
                  }
                })
              ])
            : null
        ]));
      });
    } else if (activeTab === "points") {
      content.appendChild(el("span", { className: "tiny muted", text: "2 pts Win • 1 pt Tie / No Result • ICC NRR" }));
      const table = el("table", { className: "data-table standings-table" }, [
        el("thead", {}, [
          el("tr", {}, [
            el("th", { text: "Team" }),
            el("th", { text: "P", className: "num" }),
            el("th", { text: "W", className: "num" }),
            el("th", { text: "L", className: "num" }),
            el("th", { text: "Pts", className: "num" }),
            el("th", { text: "NRR", className: "num" })
          ])
        ]),
        el("tbody", {}, standings.rows.map((r, i) => el("tr", {}, [
          el("td", {}, [el("strong", { text: `${i + 1}. ${r.teamCode}` })]),
          el("td", { className: "num mono", text: String(r.played) }),
          el("td", { className: "num mono", text: String(r.won) }),
          el("td", { className: "num mono", text: String(r.lost) }),
          el("td", { className: "num mono accent-text", text: String(r.points) }),
          el("td", {
            className: r.netRunRate >= 0 ? "num mono accent-text" : "num mono danger-text",
            text: `${r.netRunRate >= 0 ? "+" : ""}${r.netRunRate.toFixed(3)}`
          })
        ])))
      ]);
      content.appendChild(el("div", { className: "table-wrap" }, [table]));
    } else if (activeTab === "teams") {
      content.appendChild(el("div", { className: "row-between" }, [
        el("span", { className: "tiny muted bold", text: `REGISTERED TEAMS (${(current.teams || []).length})` }),
        el("button", { type: "button", className: "btn btn-sm btn-primary", text: "+ Add Team", onClick: () => openTeamEditor(null) })
      ]));
      if (!(current.teams || []).length) {
        content.appendChild(el("div", { className: "tn-team-card tiny muted", text: "No teams yet. Tap \"+ Add Team\" to register squads anytime." }));
      }
      (current.teams || []).forEach((tm) => {
        const locked = (current.fixtures || []).some((fx) => fx.matchId && (fx.teamAId === tm.id || fx.teamBId === tm.id));
        const addIn = el("input", { type: "text", className: "input", placeholder: "Add player(s), comma-sep" });
        const addBtn = el("button", {
          type: "button",
          className: "btn btn-sm btn-primary",
          text: "Add",
          onClick: async () => {
            const parts = addIn.value.split(/[,\n]+/).map((x) => x.trim()).filter(Boolean);
            if (!parts.length) return;
            current = {
              ...current,
              teams: current.teams.map((x) => x.id === tm.id ? { ...x, players: [...new Set([...(x.players || []), ...parts])] } : x)
            };
            await onSaveTournament?.(current);
            renderContent();
          }
        });
        const pList = el("div", { className: "stack-xs" }, (tm.players || []).map((p) =>
          el("div", { className: "row-between" }, [
            el("span", { className: "tiny", text: p }),
            el("button", {
              type: "button",
              className: "icon-btn",
              "aria-label": `Remove ${p}`,
              onClick: async () => {
                current = {
                  ...current,
                  teams: current.teams.map((x) => x.id === tm.id ? { ...x, players: (x.players || []).filter((n) => n !== p) } : x)
                };
                await onSaveTournament?.(current);
                renderContent();
              }
            }, [svgIcon("close", 14)])
          ])
        ));
        content.appendChild(el("div", { className: "tn-team-card" }, [
          el("div", { className: "row-between", style: { gap: "6px" } }, [
            el("div", { className: "row-gap", style: { minWidth: 0, flex: "1" } }, [
              el("span", { className: "team-dot", style: { background: tm.colorHex || "var(--primary)" } }),
              el("strong", { text: `${tm.name} (${tm.code})` })
            ]),
            el("div", { className: "row-gap", style: { gap: "2px" } }, [
              el("button", { type: "button", className: "btn btn-sm btn-ghost", text: "Edit", onClick: () => openTeamEditor(tm) }),
              !locked
                ? el("button", {
                  type: "button",
                  className: "btn btn-sm btn-ghost danger-text",
                  text: "Del",
                  onClick: async () => {
                    current = {
                      ...current,
                      teams: (current.teams || []).filter((x) => x.id !== tm.id),
                      fixtures: (current.fixtures || []).filter((fx) => fx.matchId || (fx.teamAId !== tm.id && fx.teamBId !== tm.id))
                    };
                    await onSaveTournament?.(current);
                    renderContent();
                  }
                })
                : null
            ])
          ]),
          (tm.players || []).length ? pList : el("span", { className: "tiny muted", text: "No players added yet." }),
          el("div", { className: "row-gap" }, [
            el("div", { style: { flex: "1" } }, [addIn]),
            addBtn
          ])
        ]));
      });
    } else {
      // Live Settings Tab
      let tType = normalizeTournamentType(current.tournamentType);
      let fmt = current.format || "T20I";
      let dbl = Boolean(current.doubleRoundRobin);
      const nameIn = el("input", { type: "text", className: "input", value: current.name || "" });
      const oversIn = el("input", { type: "number", className: "input mono", min: "1", max: "200", value: String(current.totalOvers || 20) });
      const maxBwlIn = el("input", { type: "number", className: "input mono", min: "1", max: "100", value: String(current.maxOversPerBowler || 4) });
      const drsIn = el("input", { type: "number", className: "input mono", min: "0", max: "10", value: String(current.drsPerTeam ?? 2) });
      const venueIn = el("input", { type: "text", className: "input", value: current.venue || "" });
      const rrChk = el("input", { type: "checkbox", checked: dbl });
      rrChk.addEventListener("change", () => { dbl = rrChk.checked; });
      const typeBox = el("div");
      const rrWrap = el("div");
      const drawType = () => {
        while (typeBox.firstChild) typeBox.removeChild(typeBox.firstChild);
        typeBox.appendChild(buildTournamentTypeSelector(tType, (next) => { tType = next; drawType(); drawRr(); }));
      };
      const drawRr = () => {
        while (rrWrap.firstChild) rrWrap.removeChild(rrWrap.firstChild);
        if (tType === "LEAGUE") {
          rrWrap.appendChild(el("label", { className: "row-between tn-toggle-row" }, [
            el("div", { className: "stack-0" }, [
              el("span", { className: "dls-stepper-label", text: "Double Round-Robin" }),
              el("span", { className: "tiny muted", text: "Used when auto-generating fixtures" })
            ]),
            rrChk
          ]));
        }
      };
      const fmtRow = el("div", { className: "row-gap wrap" });
      const drawFmt = () => {
        while (fmtRow.firstChild) fmtRow.removeChild(fmtRow.firstChild);
        [["T20I", "T20I", 20, 4], ["ODI", "ODI", 50, 10], ["CUSTOM", "Custom", 10, 2]].forEach(([c, lbl, ov, mb]) => {
          fmtRow.appendChild(el("button", {
            type: "button",
            className: fmt === c ? "chip active" : "chip",
            text: lbl,
            onClick: () => { fmt = c; oversIn.value = String(ov); maxBwlIn.value = String(mb); drawFmt(); }
          }));
        });
      };
      drawType();
      drawRr();
      drawFmt();

      content.appendChild(el("div", { className: "match-form" }, [
        field("Tournament Name *", nameIn),
        el("div", { className: "stack-xs" }, [el("span", { className: "field-label", text: "Tournament System" }), typeBox]),
        el("div", { className: "stack-xs" }, [el("span", { className: "field-label", text: "Format" }), fmtRow]),
        el("div", { className: "grid-3" }, [field("Overs", oversIn), field("Max/Bowler", maxBwlIn), field("DRS", drsIn)]),
        field("Default Venue", venueIn),
        rrWrap,
        el("button", {
          type: "button",
          className: "btn btn-primary",
          text: "Save Settings",
          onClick: async () => {
            const nm = nameIn.value.trim();
            if (!nm) return;
            current = {
              ...current,
              name: nm,
              tournamentType: tType,
              format: fmt,
              totalOvers: Math.max(1, Math.min(200, Math.floor(Number(oversIn.value || 20)))),
              maxOversPerBowler: Math.max(1, Math.min(100, Math.floor(Number(maxBwlIn.value || 4)))),
              drsPerTeam: Math.max(0, Math.min(10, Math.floor(Number(drsIn.value || 2)))),
              venue: venueIn.value.trim() || "Stadium",
              doubleRoundRobin: tType === "LEAGUE" ? dbl : false
            };
            await onSaveTournament?.(current);
            reopenHub("settings");
          }
        })
      ]));
    }
  };

  const renderTabs = () => {
    while (tabBar.firstChild) tabBar.removeChild(tabBar.firstChild);
    const isKo = normalizeTournamentType(current.tournamentType) === "KNOCKOUT";
    const tabs = isKo
      ? [["fixtures", "Bracket"], ["points", "Matches"], ["teams", "Teams"], ["settings", "Settings"]]
      : [["fixtures", "Fixtures"], ["points", "Points"], ["teams", "Teams"], ["settings", "Settings"]];
    tabs.forEach(([k, label]) => {
      tabBar.appendChild(el("button", {
        type: "button",
        className: activeTab === k ? "seg-opt active" : "seg-opt",
        text: label,
        onClick: () => { activeTab = k; renderTabs(); renderContent(); }
      }));
    });
  };

  renderTabs();
  renderContent();

  const typeLabel = normalizeTournamentType(current.tournamentType) === "KNOCKOUT" ? "Knockout" : "Points Table";
  const body = el("div", { className: "stack-sm" }, [
    el("span", {
      className: "tiny muted",
      text: `${typeLabel} • ${current.format} • ${current.totalOvers} ov • ${(current.teams || []).length} teams • ${current.venue || "Stadium"}`
    }),
    tabBar,
    content
  ]);

  openModal(current.name, body, [
    el("button", {
      type: "button",
      className: "btn btn-ghost danger-text",
      text: "Delete",
      onClick: () => {
        openConfirmModal({
          title: "Delete Tournament?",
          message: `Delete "${current.name}" schedule and team list? Existing match scorecards remain safe.`,
          confirmLabel: "Delete",
          danger: true,
          onConfirm: () => { onDeleteTournament?.(current.id); }
        });
      }
    }),
    el("button", { type: "button", className: "btn btn-primary", text: "Done", onClick: closeModal })
  ], true);
}

export function openStartFixtureModal({ tournament, fixture, onStart }) {
  const tA = (tournament.teams || []).find((x) => x.id === fixture.teamAId);
  const tB = (tournament.teams || []).find((x) => x.id === fixture.teamBId);
  if (!tA || !tB) return;

  let tossSide = "A";
  let tossDecision = "BAT";
  const o1In = el("input", { type: "text", className: "input", placeholder: "Striker" });
  const o2In = el("input", { type: "text", className: "input", placeholder: "Non-striker" });
  const bwlIn = el("input", { type: "text", className: "input", placeholder: "Opening Bowler" });
  const pitchIn = el("input", { type: "text", className: "input", placeholder: "Pitch (optional)" });
  const umpIn = el("input", { type: "text", className: "input", placeholder: "Umpires (optional)" });

  const tossWrap = el("div", { className: "seg-2", role: "group", "aria-label": "Toss Winner" });
  const decWrap = el("div", { className: "seg-2", role: "group", "aria-label": "Toss Decision" });
  const tossSummary = el("div", { className: "tiny form-summary" });
  const batChips = el("div", { className: "row-gap wrap" });
  const bowlChips = el("div", { className: "row-gap wrap" });

  const codeA = tA.code || tA.name;
  const codeB = tB.code || tB.name;

  const tossBtns = [["A", codeA], ["B", codeB]].map(([k, label]) => {
    const btn = el("button", {
      type: "button",
      className: "seg-opt",
      text: label,
      onClick: () => { tossSide = k; renderControls(); }
    });
    tossWrap.appendChild(btn);
    return [k, btn];
  });
  const decBtns = [["BAT", "Bat First"], ["BOWL", "Bowl First"]].map(([k, label]) => {
    const btn = el("button", {
      type: "button",
      className: "seg-opt",
      text: label,
      onClick: () => { tossDecision = k; renderControls(); }
    });
    decWrap.appendChild(btn);
    return [k, btn];
  });

  const renderControls = () => {
    const batFirstA = (tossSide === "A" && tossDecision === "BAT") || (tossSide === "B" && tossDecision === "BOWL");
    const batSq = batFirstA ? (tA.players || []) : (tB.players || []);
    const bwlSq = batFirstA ? (tB.players || []) : (tA.players || []);

    tossBtns.forEach(([k, btn]) => {
      const isActive = tossSide === k;
      btn.classList.toggle("active", isActive);
      btn.setAttribute("aria-pressed", String(isActive));
    });
    decBtns.forEach(([k, btn]) => {
      const isActive = tossDecision === k;
      btn.classList.toggle("active", isActive);
      btn.setAttribute("aria-pressed", String(isActive));
    });
    const batTeam = batFirstA ? codeA : codeB;
    const bowlTeam = batFirstA ? codeB : codeA;
    tossSummary.textContent = `${batTeam} batting first • ${bowlTeam} bowling first`;

    while (batChips.firstChild) batChips.removeChild(batChips.firstChild);
    batSq.forEach((p) => {
      batChips.appendChild(el("button", {
        type: "button",
        className: (o1In.value === p || o2In.value === p) ? "chip active" : "chip",
        text: p,
        onClick: () => {
          if (o1In.value === p) o1In.value = "";
          else if (o2In.value === p) o2In.value = "";
          else if (!o1In.value) o1In.value = p;
          else if (!o2In.value) o2In.value = p;
          else o1In.value = p;
          renderControls();
        }
      }));
    });
    while (bowlChips.firstChild) bowlChips.removeChild(bowlChips.firstChild);
    [...bwlSq].reverse().forEach((p) => {
      bowlChips.appendChild(el("button", {
        type: "button",
        className: bwlIn.value === p ? "chip active" : "chip",
        text: p,
        onClick: () => { bwlIn.value = p; renderControls(); }
      }));
    });
  };
  renderControls();

  const body = el("div", { className: "match-form" }, [
    el("p", {
      className: "tiny muted",
      style: { margin: 0 },
      text: `${tournament.name} • M${fixture.matchNumber} (${fixture.roundLabel}) • ${tournament.format} • ${tournament.totalOvers} ov • ${tournament.venue || "Stadium"}`
    }),
    el("div", { className: "stack-xs" }, [
      el("span", { className: "field-label", text: "Toss Winner" }),
      tossWrap
    ]),
    el("div", { className: "stack-xs" }, [
      el("span", { className: "field-label", text: "Decision" }),
      decWrap
    ]),
    tossSummary,
    batChips,
    field("Striker", o1In),
    field("Non-striker", o2In),
    bowlChips,
    field("Opening Bowler", bwlIn),
    field("Pitch (optional)", pitchIn),
    field("Umpires (optional)", umpIn)
  ]);

  openModal(`${tA.code} vs ${tB.code}`, body, [
    el("button", { type: "button", className: "btn btn-ghost", text: "Cancel", onClick: closeModal }),
    el("button", {
      type: "button",
      className: "btn btn-primary",
      text: "Start Match",
      onClick: () => {
        closeModal();
        onStart?.({
          tossWinner: tossSide === "A" ? tA.name : tB.name,
          tossDecision,
          opener1: o1In.value.trim(),
          opener2: o2In.value.trim(),
          openingBowler: bwlIn.value.trim(),
          pitch: pitchIn.value.trim() || "Balanced Track",
          umpires: umpIn.value.trim()
        });
      }
    })
  ]);
}



