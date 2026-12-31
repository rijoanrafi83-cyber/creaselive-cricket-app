// All CreaseLive modal sheets matching Android dialogs (New Match, Squads, Wicket, Extras, DRS, Wagon Wheel, Bowler, Replace, 2nd Inn, Super Over, Profile, Log Stat, Stream, Rules, Poster Share, Guest Sync).
import {
  MATCH_FORMATS, MATCH_PRESETS, SHOT_ZONES, PLAYER_ROLES, BATTING_STYLES, BOWLING_STYLES, MCC_RULES
} from "./i18n.js";
import {
  allowedWicketTypes, makeCode, normalizeSquad, oversText, formatShareSummary,
  activeInnings, runRate, extrasTotal, winProbabilityBatting, computeHeadToHead
} from "./engine.js";
import {
  el, svgIcon, livePulseBadge, winProbabilityBar, renderMatchSummaryPoster, shareTextOrCopy
} from "./charts.js";

const modalRoot = () => document.getElementById("modal-root");

const onModalEsc = (e) => { if (e.key === "Escape") closeModal(); };

export function closeModal() {
  document.removeEventListener("keydown", onModalEsc);
  const root = modalRoot();
  if (!root) return;
  root.classList.add("hidden");
  while (root.firstChild) root.removeChild(root.firstChild);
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

export function openMatchSummaryShareModal({ match, snap, t, showToast }) {
  const body = el("div", { className: "stack-sm center-col" }, [
    el("div", { className: "poster-loading muted small", text: "Generating broadcast summary poster…" })
  ]);
  const footer = [
    el("button", { type: "button", className: "btn btn-ghost", text: "Copy Text", onClick: async () => {
      const r = await shareTextOrCopy(match.title, formatShareSummary(match));
      showToast(r === "copied" ? "Match summary copied" : "Shared");
    }}),
    el("button", { type: "button", className: "btn btn-ghost", text: t.close, onClick: closeModal })
  ];
  openModal(t.sharePoster || "Match Summary Poster", body, footer, true);

  renderMatchSummaryPoster(match, snap).then(({ dataUrl, blob }) => {
    while (body.firstChild) body.removeChild(body.firstChild);
    const img = el("img", { src: dataUrl, alt: `${match.title} summary poster`, className: "poster-img" });
    body.appendChild(img);
    const actions = el("div", { className: "row-gap wrap", style: { justifyContent: "center" } }, [
      el("a", { href: dataUrl, download: `${(match.teamACode || "match")}_vs_${(match.teamBCode || "live")}.png`, className: "btn btn-ghost", text: "Download PNG" }),
      el("button", { type: "button", className: "btn btn-primary", text: t.share || "Share Poster", onClick: async () => {
        if (blob && navigator.canShare) {
          const file = new File([blob], "creaslive-summary.png", { type: "image/png" });
          if (navigator.canShare({ files: [file] })) {
            try {
              await navigator.share({ files: [file], title: match.title, text: formatShareSummary(match) });
              return;
            } catch (_) { /* fall through */ }
          }
        }
        const r = await shareTextOrCopy(match.title, formatShareSummary(match));
        showToast(r === "copied" ? "Summary copied" : "Shared");
      }})
    ]);
    body.appendChild(actions);
  }).catch(() => {
    body.textContent = "Could not render poster image.";
  });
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
          teamBSquad: sqB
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

