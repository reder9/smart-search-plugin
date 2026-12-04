(function () {
  "use strict";

  const RECENT_STORAGE_KEY = "jenkins.smartSearch.recent.v1";
  const MAX_RECENT = 6;

  const SVG = {
    search: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="8"/><path d="m21 21-4.3-4.3"/></svg>',
    layers: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polygon points="12 2 2 7 12 12 22 7 12 2"/><polyline points="2 17 12 22 22 17"/><polyline points="2 12 12 17 22 12"/></svg>',
    folder: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z"/></svg>',
    branch: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="6" x2="6" y1="3" y2="15"/><circle cx="18" cy="6" r="3"/><circle cx="6" cy="18" r="3"/><path d="M18 9a9 9 0 0 1-9 9"/></svg>',
    repo: '<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 22v-4a4.8 4.8 0 0 0-1-3.5c3 0 6-2 6-5.5.08-1.25-.27-2.48-1-3.5.28-1.15.28-2.35 0-3.5 0 0-1 0-3 1.5-2.64-.5-5.36-.5-8 0C6 2 5 2 5 2c-.3 1.15-.3 2.35 0 3.5A5.403 5.403 0 0 0 4 9c0 3.5 3 5.5 6 5.5-.39.49-.68 1.05-.85 1.65-.17.6-.22 1.23-.15 1.85v4"/><path d="M9 18c-4.51 2-5-2-7-2"/></svg>',
    check: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>',
    xCircle: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><path d="m15 9-6 6"/><path d="m9 9 6 6"/></svg>',
    alert: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3Z"/><line x1="12" x2="12" y1="9" y2="13"/><line x1="12" x2="12.01" y1="17" y2="17"/></svg>',
    play: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><polygon points="10 8 16 12 10 16 10 8"/></svg>',
    minus: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="8" x2="16" y1="12" y2="12"/></svg>',
    agent: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect width="20" height="8" x="2" y="2" rx="2" ry="2"/><rect width="20" height="8" x="2" y="14" rx="2" ry="2"/><line x1="6" x2="6.01" y1="6" y2="6"/><line x1="6" x2="6.01" y1="18" y2="18"/></svg>',
    tag: '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z"/><circle cx="7.5" cy="7.5" r=".5" fill="currentColor"/></svg>',
    settings: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>',
    terminal: '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="4 17 10 11 4 5"/><line x1="12" x2="20" y1="19" y2="19"/></svg>',
    external: '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" x2="21" y1="14" y2="3"/></svg>',
    clock: '<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><polyline points="12 6 12 12 16 14"/></svg>',
    star: '<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>',
    key: '<svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="7.5" cy="15.5" r="5.5"/><path d="m21 2-9.6 9.6"/><path d="m15.5 7.5 3 3L22 7l-3-3"/></svg>',
    shield: '<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>'
  };

  function escapeHtml(str) {
    if (str === null || str === undefined) return "";
    return String(str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function highlightMatches(text, terms) {
    if (!text) return "";
    const str = String(text);
    if (!Array.isArray(terms) || terms.length === 0) return escapeHtml(str);
    const cleaned = terms
      .map(t => String(t || "").trim())
      .filter(t => t.length >= 2);
    if (cleaned.length === 0) return escapeHtml(str);

    const escapedTerms = cleaned.map(t => t.replace(/[.*+?^${}()|[\]\\]/g, "\\$&"));
    const re = new RegExp("(" + escapedTerms.join("|") + ")", "gi");
    const parts = str.split(re);
    if (parts.length === 1) return escapeHtml(str);
    return parts.map((p, idx) => (idx % 2 === 1 ? '<mark class="ss-mark">' + escapeHtml(p) + "</mark>" : escapeHtml(p))).join("");
  }

  function findScriptConfig() {
    const script = document.querySelector('script[src*="/plugin/smart-search/js/smart-search-palette.js"]');
    const rootUrl = (script && script.dataset.rootUrl !== undefined)
      ? script.dataset.rootUrl
      : (document.head && document.head.dataset.rooturl ? document.head.dataset.rooturl : "");
    const enhance = !script || script.dataset.enhancePalette !== "false";
    const preferencesUrl = (script && script.dataset.preferencesUrl) ? script.dataset.preferencesUrl : "";
    const canViewAgents = Boolean(script && script.dataset.canViewAgents === "true");
    const canViewAdmin = Boolean(script && script.dataset.canViewAdmin === "true");
    return { rootUrl: rootUrl.replace(/\/$/, ""), enhance, preferencesUrl, canViewAgents, canViewAdmin };
  }

  function buildCrumbHeaders() {
    const headers = { Accept: "application/json" };
    if (document.head && document.head.dataset.crumbHeader && document.head.dataset.crumbValue) {
      headers[document.head.dataset.crumbHeader] = document.head.dataset.crumbValue;
    } else if (window.crumb && window.crumb.fieldName && window.crumb.value) {
      headers[window.crumb.fieldName] = window.crumb.value;
    }
    return headers;
  }

  function buildUrl(rootUrl, rel) {
    if (!rel) return rootUrl || "/";
    if (/^https?:\/\//i.test(rel)) return rel;
    const cleanRel = rel.startsWith("/") ? rel.substring(1) : rel;
    return (rootUrl ? rootUrl : "") + "/" + cleanRel;
  }

  function recordCurrentPageVisit(rootUrl) {
    try {
      const path = window.location.pathname || "";
      const rel = rootUrl && path.startsWith(rootUrl) ? path.substring(rootUrl.length) : path;
      let kind = null;
      if (/^\/job\/[^/]+\/?/.test(rel) && !/\/(configure|console|build|changes)\/?$/.test(rel)) {
        kind = "JOB";
      } else if (/^\/computer\/[^/]+\/?$/.test(rel) && !rel.endsWith("/computer/") && !rel.endsWith("/computer/new/")) {
        kind = "AGENT";
      }
      if (!kind) return;

      const rawTitle = (document.title || "").replace(/\s*\[Jenkins\]\s*$/i, "").replace(/\s*-\s*Jenkins\s*$/i, "").trim();
      if (!rawTitle) return;

      const cleanUrl = rel.startsWith("/") ? rel.substring(1) : rel;
      const list = loadRecentVisits().filter(x => x.url !== cleanUrl);
      list.unshift({ title: rawTitle, url: cleanUrl, kind: kind, ts: Date.now() });
      localStorage.setItem(RECENT_STORAGE_KEY, JSON.stringify(list.slice(0, MAX_RECENT)));
    } catch (_) {
      // ignore storage errors
    }
  }

  function loadRecentVisits() {
    try {
      const raw = localStorage.getItem(RECENT_STORAGE_KEY);
      if (!raw) return [];
      const parsed = JSON.parse(raw);
      return Array.isArray(parsed) ? parsed : [];
    } catch (_) {
      return [];
    }
  }

  function clearRecentVisits() {
    try {
      localStorage.removeItem(RECENT_STORAGE_KEY);
    } catch (_) {
      // ignore
    }
  }

  function showToast(message) {
    let container = document.getElementById("ss-toast-container");
    if (!container) {
      container = document.createElement("div");
      container.id = "ss-toast-container";
      container.className = "ss-toast-container";
      document.body.appendChild(container);
    }
    const toast = document.createElement("div");
    toast.className = "ss-toast";
    toast.innerHTML = '<span class="ss-toast-icon">' + SVG.check + "</span><span>" + escapeHtml(message) + "</span>";
    container.appendChild(toast);
    requestAnimationFrame(() => toast.classList.add("ss-toast-visible"));
    setTimeout(() => {
      toast.classList.remove("ss-toast-visible");
      setTimeout(() => toast.remove(), 220);
    }, 2600);
  }

  function jobVisual(job) {
    if (job.kind === "FOLDER") return { svg: SVG.folder, cls: "ss-status-accent" };
    if (job.kind === "MULTIBRANCH") return { svg: SVG.branch, cls: "ss-status-purple" };
    switch (job.status) {
      case "SUCCESS": return { svg: SVG.check, cls: "ss-status-success" };
      case "FAILURE": return { svg: SVG.xCircle, cls: "ss-status-failure" };
      case "UNSTABLE": return { svg: SVG.alert, cls: "ss-status-warning" };
      case "RUNNING": return { svg: SVG.play, cls: "ss-status-accent" };
      case "DISABLED":
      case "ABORTED": return { svg: SVG.minus, cls: "" };
      default: return { svg: SVG.play, cls: "" };
    }
  }

  function initPalette() {
    if (document.getElementById("ss-command-backdrop")) return;
    const cfg = findScriptConfig();
    recordCurrentPageVisit(cfg.rootUrl);

    let canViewAgents = cfg.canViewAgents;
    let canViewAdmin = cfg.canViewAdmin;
    let enhanceEnabled = cfg.enhance;

    // Streamlined scope bar: only 3-5 core scopes (no noisy status pills)
    function buildScopes() {
      const list = [
        { id: "ALL", label: "All", prefix: "", svg: SVG.layers },
        { id: "JOBS", label: "Jobs", prefix: "job:", svg: SVG.folder },
        { id: "REPOS", label: "Repos", prefix: "repo:", svg: SVG.repo }
      ];
      if (canViewAgents) {
        list.push({ id: "AGENTS", label: "Agents", prefix: "agent:", svg: SVG.agent });
      }
      if (canViewAdmin) {
        list.push({ id: "ADMIN", label: "Admin", prefix: "manage:", svg: SVG.shield });
      }
      return list;
    }

    const placeholderText = canViewAgents
      ? "Search jobs, #build console, repos, agents, or offline..."
      : "Search jobs, #build console, folders, or Git repos...";

    const backdrop = document.createElement("div");
    backdrop.id = "ss-command-backdrop";
    backdrop.className = "ss-backdrop";
    backdrop.setAttribute("role", "dialog");
    backdrop.setAttribute("aria-modal", "true");
    backdrop.setAttribute("aria-label", "Smart Search Command Palette");

    backdrop.innerHTML =
      '<div class="ss-modal">' +
        '<div class="ss-input-row">' +
          '<span class="ss-search-icon">' + SVG.search + '</span>' +
          '<input id="ss-palette-input" class="ss-input" type="text" autocomplete="off" spellcheck="false" ' +
            'placeholder="' + escapeHtml(placeholderText) + '" />' +
          '<span id="ss-palette-spinner" class="ss-spinner"></span>' +
          '<button type="button" id="ss-palette-clear" class="ss-clear-btn">Clear</button>' +
        '</div>' +
        '<div id="ss-scope-bar" class="ss-scope-bar"></div>' +
        '<div id="ss-results-body" class="ss-results-body"></div>' +
        '<div class="ss-footer">' +
          '<div class="ss-shortcuts">' +
            '<span><kbd class="ss-kbd">Enter</kbd>Open</span>' +
            '<span><kbd class="ss-kbd">Ctrl+Enter</kbd>New Tab</span>' +
            '<span><kbd class="ss-kbd">Tab</kbd>Scope</span>' +
            '<span><kbd class="ss-kbd">Shift+Enter</kbd>Full Page</span>' +
          '</div>' +
          '<div class="ss-footer-links">' +
            '<a id="ss-open-explorer-link" class="ss-footer-link" href="' + escapeHtml(buildUrl(cfg.rootUrl, "smart-search")) + '">' +
              'Full Explorer ' + SVG.external +
            '</a>' +
            (cfg.preferencesUrl
              ? '<a class="ss-footer-link ss-footer-link-muted" href="' + escapeHtml(buildUrl(cfg.rootUrl, cfg.preferencesUrl)) + '" title="Open User Preferences">' +
                  SVG.settings + '<span>Preferences</span>' +
                '</a>'
              : "") +
            '<button type="button" id="ss-open-classic-btn" class="ss-footer-link ss-footer-link-muted">Switch to Classic</button>' +
          '</div>' +
        '</div>' +
      '</div>';

    document.body.appendChild(backdrop);

    const inputEl = document.getElementById("ss-palette-input");
    const spinnerEl = document.getElementById("ss-palette-spinner");
    const clearBtn = document.getElementById("ss-palette-clear");
    const scopeBarEl = document.getElementById("ss-scope-bar");
    const resultsBodyEl = document.getElementById("ss-results-body");
    const explorerLinkEl = document.getElementById("ss-open-explorer-link");
    const classicBtn = document.getElementById("ss-open-classic-btn");

    let selectedIndex = 0;
    let debounceTimer = null;
    let activeAbort = null;
    let bypassOnce = false;
    let latestPulse = null;

    function saveUserSearchPreference(mode, onComplete) {
      fetch(buildUrl(cfg.rootUrl, "smart-search/setUserMode?mode=" + encodeURIComponent(mode)), {
        method: "POST",
        credentials: "same-origin",
        headers: buildCrumbHeaders()
      })
        .then(r => r.json())
        .then(json => {
          const d = json && json.data ? json.data : json;
          if (d && typeof d.effectiveSmart === "boolean") {
            enhanceEnabled = d.effectiveSmart;
          }
          if (onComplete) onComplete(true);
        })
        .catch(() => {
          if (onComplete) onComplete(false);
        });
    }

    function attachClassicPaletteBanner() {
      const nativeDialog = document.getElementById("command-palette");
      if (!nativeDialog || document.getElementById("ss-classic-switcher")) return;
      const container = nativeDialog.querySelector(".jenkins-command-palette");
      if (!container) return;

      const bar = document.createElement("div");
      bar.id = "ss-classic-switcher";
      bar.className = "ss-classic-switcher";
      bar.innerHTML =
        '<span>Using Classic Jenkins Search</span>' +
        '<div class="ss-classic-switcher-actions">' +
          '<button type="button" id="ss-switch-to-smart-btn" class="ss-footer-link">Switch to Smart Search</button>' +
          (cfg.preferencesUrl
            ? '<a class="ss-footer-link ss-footer-link-muted" href="' + escapeHtml(buildUrl(cfg.rootUrl, cfg.preferencesUrl)) + '">Preferences</a>'
            : "") +
        '</div>';
      container.appendChild(bar);

      const switchBtn = document.getElementById("ss-switch-to-smart-btn");
      if (switchBtn) {
        switchBtn.addEventListener("click", () => {
          enhanceEnabled = true;
          saveUserSearchPreference("SMART", () => {
            if (typeof nativeDialog.close === "function" && nativeDialog.open) {
              nativeDialog.close();
            }
            openPalette();
            showToast("Saved preference: Smart Search enabled");
          });
        });
      }
    }

    function renderScopePills() {
      const scopes = buildScopes();
      const val = inputEl.value.trim().toLowerCase();
      let activeId = "ALL";
      if (/^(repo|repos|scm|git):/.test(val)) activeId = "REPOS";
      else if (/^(agent|agents|node|nodes|label):/.test(val) || val === "offline") activeId = "AGENTS";
      else if (/^(job|jobs|pipeline|folder|cred|creds|credential|credentials):/.test(val) || val === "failing") activeId = "JOBS";
      else if (/^(manage|admin|system|config):/.test(val)) activeId = "ADMIN";

      scopeBarEl.innerHTML = scopes.map(s =>
        '<button type="button" class="ss-scope-pill' + (s.id === activeId ? " ss-active" : "") + '" data-scope-id="' + s.id + '">' +
          s.svg + '<span>' + escapeHtml(s.label) + '</span>' +
        '</button>'
      ).join("");

      scopeBarEl.querySelectorAll(".ss-scope-pill").forEach(btn => {
        btn.addEventListener("click", () => {
          const picked = scopes.find(s => s.id === btn.dataset.scopeId);
          if (!picked) return;
          const hadExplicitScope = /^(job|jobs|pipeline|folder|repo|repos|scm|git|cred|creds|credential|credentials|agent|agents|node|nodes|label|manage|admin|system|config):/i.test(inputEl.value.trim());
          const stripped = inputEl.value
            .replace(/^(job|jobs|pipeline|folder|repo|repos|scm|git|cred|creds|credential|credentials|agent|agents|node|nodes|label|manage|admin|system|config):\S*\s*/i, "")
            .replace(/\bstatus:\S+\s*/gi, "")
            .trim();
          const carryText = hadExplicitScope && picked.id !== activeId && picked.id !== "ALL" ? "" : stripped;
          inputEl.value = picked.prefix ? (picked.prefix + carryText) : carryText;
          inputEl.focus();
          triggerQuery();
        });
      });
    }

    function updateExplorerHref() {
      const q = inputEl.value.trim();
      const base = buildUrl(cfg.rootUrl, "smart-search");
      explorerLinkEl.href = q ? (base + "?q=" + encodeURIComponent(q)) : base;
      clearBtn.classList.toggle("ss-visible", inputEl.value.length > 0);
    }

    function getNavigableItems() {
      return Array.from(resultsBodyEl.querySelectorAll(".ss-item"));
    }

    function highlightItem(idx, scroll) {
      const items = getNavigableItems();
      items.forEach(el => el.classList.remove("ss-selected"));
      if (items.length === 0) {
        selectedIndex = 0;
        return;
      }
      selectedIndex = ((idx % items.length) + items.length) % items.length;
      const target = items[selectedIndex];
      target.classList.add("ss-selected");
      if (scroll) {
        target.scrollIntoView({ block: "nearest" });
      }
    }

    function fetchPulseAndRender() {
      fetch(buildUrl(cfg.rootUrl, "smart-search/pulse"), {
        method: "GET",
        credentials: "same-origin",
        headers: { Accept: "application/json" }
      })
        .then(r => r.json())
        .then(json => {
          latestPulse = json && json.data ? json.data : json;
          if (!inputEl.value.trim() && backdrop.classList.contains("ss-open")) {
            renderZeroQueryState();
          }
        })
        .catch(() => {
          // ignore transient pulse fetch failures
        });
    }

    function renderZeroQueryState() {
      const running = latestPulse && Array.isArray(latestPulse.running) ? latestPulse.running : [];
      const queued = latestPulse && Array.isArray(latestPulse.queued) ? latestPulse.queued : [];
      const favorites = latestPulse && Array.isArray(latestPulse.favorites) ? latestPulse.favorites : [];
      const recent = loadRecentVisits().filter(r => canViewAgents || r.kind !== "AGENT");

      let html = "";

      if (running.length > 0) {
        html += '<div class="ss-section-header"><span><span class="ss-pulse-dot"></span>Running Now (' + running.length + ')</span></div>';
        running.forEach(r => {
          const runHref = buildUrl(cfg.rootUrl, r.url);
          const consoleHref = buildUrl(cfg.rootUrl, r.consoleUrl);
          html += '<a class="ss-item" href="' + escapeHtml(consoleHref) + '">' +
            '<div class="ss-item-left">' +
              '<span class="ss-item-icon ss-status-accent">' + SVG.play + '</span>' +
              '<div class="ss-item-text">' +
                '<div class="ss-item-title-row">' +
                  '<span class="ss-item-title">' + escapeHtml(r.jobName) + ' #' + r.buildNumber + '</span>' +
                  '<span class="ss-badge ss-badge-repo">' + escapeHtml(r.elapsedHuman) + '</span>' +
                '</div>' +
                '<div class="ss-item-sub">' +
                  '<span class="ss-crumb">' + escapeHtml(r.fullName) + '</span>' +
                  (r.agentName ? '<span>on ' + escapeHtml(r.agentName) + '</span>' : "") +
                '</div>' +
              '</div>' +
            '</div>' +
            '<div class="ss-item-actions">' +
              '<span class="ss-mini-btn" data-jump="' + escapeHtml(consoleHref) + '">' + SVG.terminal + '<span>Live Log</span></span>' +
              '<span class="ss-mini-btn" data-jump="' + escapeHtml(runHref) + '">Build</span>' +
            '</div>' +
          '</a>';
        });
      }

      if (queued.length > 0) {
        html += '<div class="ss-section-header"><span>Build Queue (' + queued.length + ')</span></div>';
        queued.forEach(q => {
          const href = q.url ? buildUrl(cfg.rootUrl, q.url) : buildUrl(cfg.rootUrl, "");
          html += '<a class="ss-item" href="' + escapeHtml(href) + '">' +
            '<div class="ss-item-left">' +
              '<span class="ss-item-icon ss-status-warning">' + SVG.clock + '</span>' +
              '<div class="ss-item-text">' +
                '<div class="ss-item-title-row">' +
                  '<span class="ss-item-title">' + escapeHtml(q.name) + '</span>' +
                  '<span class="ss-badge ss-badge-busy">Queued ' + escapeHtml(q.waitHuman) + '</span>' +
                '</div>' +
                '<div class="ss-item-sub"><span class="ss-crumb">' + escapeHtml(q.why) + '</span></div>' +
              '</div>' +
            '</div>' +
          '</a>';
        });
      }

      if (favorites.length > 0) {
        html += '<div class="ss-section-header"><span>Starred Jobs</span></div>';
        favorites.forEach(f => {
          const href = buildUrl(cfg.rootUrl, f.url);
          html += '<a class="ss-item" href="' + escapeHtml(href) + '">' +
            '<div class="ss-item-left">' +
              '<span class="ss-item-icon ss-status-warning">' + SVG.star + '</span>' +
              '<div class="ss-item-text">' +
                '<div class="ss-item-title-row"><span class="ss-item-title">' + escapeHtml(f.displayName) + '</span></div>' +
                '<div class="ss-item-sub">' +
                  '<span class="ss-crumb">' + escapeHtml(f.fullName) + '</span>' +
                  (f.lastBuildNumber > 0 ? '<span>#' + f.lastBuildNumber + '</span>' : "") +
                '</div>' +
              '</div>' +
            '</div>' +
            '<div class="ss-item-actions">' +
              (f.canViewConsole && f.lastBuildNumber > 0
                ? '<span class="ss-mini-btn" data-jump="' + escapeHtml(href + "lastBuild/console") + '">' + SVG.terminal + '<span>Console</span></span>'
                : "") +
            '</div>' +
          '</a>';
        });
      }

      if (recent.length > 0) {
        html += '<div class="ss-section-header"><span>' + (canViewAgents ? "Recent" : "Recent Jobs") + '</span>' +
          '<button type="button" id="ss-clear-recent-btn" class="ss-section-action">Clear</button></div>';
        recent.forEach(r => {
          const isAgent = r.kind === "AGENT";
          html += '<a class="ss-item" href="' + escapeHtml(buildUrl(cfg.rootUrl, r.url)) + '">' +
            '<div class="ss-item-left">' +
              '<span class="ss-item-icon ' + (isAgent ? "ss-status-accent" : "") + '">' + (isAgent ? SVG.agent : SVG.clock) + '</span>' +
              '<div class="ss-item-text">' +
                '<div class="ss-item-title-row"><span class="ss-item-title">' + escapeHtml(r.title) + '</span></div>' +
                '<div class="ss-item-sub"><span class="ss-crumb">/' + escapeHtml(r.url) + '</span></div>' +
              '</div>' +
            '</div>' +
          '</a>';
        });
      }

      if (!html) {
        const hint = canViewAgents
          ? 'Type a job name, <code>#16 console</code>, <code>repo:</code>, <code>offline</code>, or <code>cred:</code>'
          : 'Type a job name, <code>#16 console</code>, <code>repo:</code>, or <code>failing</code>';
        html = '<div class="ss-empty-state">' +
          '<div class="ss-empty-title">Start typing to jump anywhere</div>' +
          '<div>' + hint + '</div>' +
        '</div>';
      }

      resultsBodyEl.innerHTML = html;

      const clearRecentBtn = document.getElementById("ss-clear-recent-btn");
      if (clearRecentBtn) {
        clearRecentBtn.addEventListener("click", (ev) => {
          ev.stopPropagation();
          clearRecentVisits();
          renderZeroQueryState();
          showToast("Cleared recent history");
        });
      }

      bindRowHoverEvents();
      highlightItem(0, false);
    }

    function renderSearchPayload(data) {
      if (data && data.meta) {
        if (typeof data.meta.canViewAgents === "boolean" && data.meta.canViewAgents !== canViewAgents) {
          canViewAgents = data.meta.canViewAgents;
          renderScopePills();
        }
        if (typeof data.meta.canViewAdmin === "boolean" && data.meta.canViewAdmin !== canViewAdmin) {
          canViewAdmin = data.meta.canViewAdmin;
          renderScopePills();
        }
      }

      const buildJumps = Array.isArray(data.buildJumps) ? data.buildJumps : [];
      const jobs = Array.isArray(data.jobs) ? data.jobs : [];
      const agents = Array.isArray(data.agents) ? data.agents : [];
      const repos = Array.isArray(data.repos) ? data.repos : [];
      const adminLinks = Array.isArray(data.adminLinks) ? data.adminLinks : [];
      const counts = data.counts || {};
      const highlightTerms = []
        .concat(Array.isArray(data.terms) ? data.terms : [])
        .concat(data.repoFilter ? [data.repoFilter] : [])
        .concat(data.labelFilter ? [data.labelFilter] : [])
        .concat(data.credentialFilter ? [data.credentialFilter] : []);

      if (buildJumps.length === 0 && jobs.length === 0 && agents.length === 0 && repos.length === 0 && adminLinks.length === 0) {
        const emptyHint = canViewAgents
          ? 'Try a partial word, acronym (<code>dab</code>), <code>#16 console</code>, <code>repo:</code>, or <code>offline</code>'
          : 'Try a partial job name, <code>#16 console</code>, or <code>repo:&lt;name&gt;</code>';
        resultsBodyEl.innerHTML =
          '<div class="ss-empty-state">' +
            '<div class="ss-empty-title">No matches found</div>' +
            '<div>' + emptyHint + '</div>' +
          '</div>';
        return;
      }

      let html = "";

      if (buildJumps.length > 0) {
        html += '<div class="ss-section-header"><span>Direct Build Jump</span></div>';
        buildJumps.forEach(bj => {
          const href = buildUrl(cfg.rootUrl, bj.url);
          const icon = bj.kind === "CONSOLE" ? SVG.terminal : SVG.play;
          const statusCls = bj.status === "SUCCESS" ? "ss-status-success"
            : (bj.status === "FAILURE" ? "ss-status-failure" : "ss-status-accent");
          html += '<a class="ss-item" href="' + escapeHtml(href) + '">' +
            '<div class="ss-item-left">' +
              '<span class="ss-item-icon ' + statusCls + '">' + icon + '</span>' +
              '<div class="ss-item-text">' +
                '<div class="ss-item-title-row">' +
                  '<span class="ss-item-title">' + escapeHtml(bj.label) + '</span>' +
                  '<span class="ss-badge">' + escapeHtml(bj.status) + '</span>' +
                '</div>' +
                '<div class="ss-item-sub"><span class="ss-crumb">' + escapeHtml(bj.jobFullName) + '</span></div>' +
              '</div>' +
            '</div>' +
          '</a>';
        });
      }

      if (data.scope === "REPOS" && repos.length > 0) {
        html += renderReposSection(repos, counts.matchingRepos || repos.length, highlightTerms);
      }

      if (jobs.length > 0) {
        html += '<div class="ss-section-header">' +
          '<span>Jobs (' + (counts.matchingJobs || jobs.length) + ')</span>' +
          ((counts.matchingJobs || 0) > jobs.length
            ? '<a class="ss-section-action" href="' + escapeHtml(buildUrl(cfg.rootUrl, "smart-search?q=" + encodeURIComponent(inputEl.value.trim()))) + '">View all ' + counts.matchingJobs + '</a>'
            : "") +
        '</div>';

        jobs.forEach(j => {
          const vis = jobVisual(j);
          const repoSlug = j.matchedRepoSlug || (j.repos && j.repos.length > 0 ? j.repos[0].slug : "");
          const webRepoUrl = (j.repos && j.repos.length > 0 && j.repos[0].webUrl) ? j.repos[0].webUrl : "";
          const baseHref = buildUrl(cfg.rootUrl, j.url);
          const primaryHref = (data.subTarget === "CONFIGURE" && j.canConfigure)
            ? (baseHref + "configure")
            : ((data.subTarget === "CONSOLE" && j.canViewConsole && j.lastBuildNumber > 0)
              ? (baseHref + "lastBuild/console")
              : baseHref);

          const subtitleParts = [];
          if (j.folderPath) subtitleParts.push(j.folderPath);
          if (j.lastBuildNumber > 0) subtitleParts.push("#" + j.lastBuildNumber);
          if (j.lastBuiltOn) subtitleParts.push(j.lastBuiltOn);

          html += '<a class="ss-item" href="' + escapeHtml(primaryHref) + '">' +
            '<div class="ss-item-left">' +
              '<span class="ss-item-icon ' + vis.cls + '">' + vis.svg + '</span>' +
              '<div class="ss-item-text">' +
                '<div class="ss-item-title-row">' +
                  '<span class="ss-item-title">' + highlightMatches(j.displayName, highlightTerms) + '</span>' +
                  (repoSlug ? '<span class="ss-badge ss-badge-repo">' + SVG.repo + '<span>' + highlightMatches(repoSlug, highlightTerms) + '</span></span>' : "") +
                  (j.matchedCredentialId ? '<span class="ss-badge ss-badge-cred">' + SVG.key + '<span>' + highlightMatches(j.matchedCredentialId, highlightTerms) + '</span></span>' : "") +
                '</div>' +
                (subtitleParts.length > 0
                  ? '<div class="ss-item-sub"><span class="ss-crumb">' + highlightMatches(subtitleParts.join(" · "), highlightTerms) + '</span></div>'
                  : "") +
              '</div>' +
            '</div>' +
            '<div class="ss-item-actions">' +
              (j.canViewConsole && j.lastBuildNumber > 0 ? '<span class="ss-mini-btn" data-jump="' + escapeHtml(baseHref + "lastBuild/console") + '" title="Latest Console">' + SVG.terminal + '<span>Console</span></span>' : "") +
              (webRepoUrl ? '<span class="ss-mini-btn" data-external="' + escapeHtml(webRepoUrl) + '" title="Open Repository">' + SVG.external + '<span>Repo</span></span>' : "") +
              (j.canConfigure ? '<span class="ss-mini-btn" data-jump="' + escapeHtml(baseHref + "configure") + '" title="Configure">' + SVG.settings + '</span>' : "") +
            '</div>' +
          '</a>';
        });
      }

      if (agents.length > 0) {
        html += '<div class="ss-section-header">' +
          '<span>Build Agents (' + (counts.matchingAgents || agents.length) + ')</span>' +
          ((counts.matchingAgents || 0) > agents.length
            ? '<a class="ss-section-action" href="' + escapeHtml(buildUrl(cfg.rootUrl, "smart-search?q=" + encodeURIComponent("agent: " + inputEl.value.trim()))) + '">View all ' + counts.matchingAgents + '</a>'
            : "") +
        '</div>';

        agents.forEach(a => {
          const agentHref = buildUrl(cfg.rootUrl, a.url);
          let statusBadgeCls = "ss-badge-offline";
          let iconCls = "ss-status-failure";
          if (a.online && !a.temporarilyOffline) {
            statusBadgeCls = a.busyExecutors > 0 ? "ss-badge-busy" : "ss-badge-online";
            iconCls = a.busyExecutors > 0 ? "ss-status-warning" : "ss-status-success";
          } else if (a.temporarilyOffline) {
            statusBadgeCls = "ss-badge-busy";
            iconCls = "ss-status-warning";
          }

          const topLabels = Array.isArray(a.labels) ? a.labels.slice(0, 3) : [];
          html += '<a class="ss-item" href="' + escapeHtml(agentHref) + '">' +
            '<div class="ss-item-left">' +
              '<span class="ss-item-icon ' + iconCls + '">' + SVG.agent + '</span>' +
              '<div class="ss-item-text">' +
                '<div class="ss-item-title-row">' +
                  '<span class="ss-item-title">' + highlightMatches(a.displayName, highlightTerms) + '</span>' +
                  '<span class="ss-badge ' + statusBadgeCls + '">' + escapeHtml(a.status) + '</span>' +
                '</div>' +
                '<div class="ss-item-sub">' +
                  '<span>' + escapeHtml(a.statusDetail) + '</span>' +
                  topLabels.map(l => '<span class="ss-badge">' + SVG.tag + '<span>' + highlightMatches(l, highlightTerms) + '</span></span>').join("") +
                '</div>' +
              '</div>' +
            '</div>' +
            '<div class="ss-item-actions">' +
              (a.canViewLog ? '<span class="ss-mini-btn" data-jump="' + escapeHtml(agentHref + "log") + '" title="Agent Log">' + SVG.terminal + '<span>Log</span></span>' : "") +
              (a.canConfigure ? '<span class="ss-mini-btn" data-jump="' + escapeHtml(agentHref + "configure") + '" title="Configure Agent">' + SVG.settings + '</span>' : "") +
            '</div>' +
          '</a>';
        });
      }

      if (data.scope !== "REPOS" && repos.length > 0) {
        html += renderReposSection(repos, counts.matchingRepos || repos.length, highlightTerms);
      }

      if (adminLinks.length > 0) {
        html += '<div class="ss-section-header"><span>Administration (' + (counts.matchingAdminLinks || adminLinks.length) + ')</span></div>';
        adminLinks.forEach(al => {
          const href = buildUrl(cfg.rootUrl, al.url);
          html += '<a class="ss-item" href="' + escapeHtml(href) + '">' +
            '<div class="ss-item-left">' +
              '<span class="ss-item-icon ss-status-purple">' + SVG.shield + '</span>' +
              '<div class="ss-item-text">' +
                '<div class="ss-item-title-row"><span class="ss-item-title">' + highlightMatches(al.title, highlightTerms) + '</span></div>' +
                (al.description ? '<div class="ss-item-sub"><span class="ss-crumb">' + escapeHtml(al.description) + '</span></div>' : "") +
              '</div>' +
            '</div>' +
          '</a>';
        });
      }

      resultsBodyEl.innerHTML = html;
      bindRowHoverEvents();
      highlightItem(0, false);
    }

    function renderReposSection(repos, totalCount, highlightTerms) {
      let out = '<div class="ss-section-header"><span>Repositories (' + totalCount + ')</span></div>';
      repos.forEach(r => {
        out += '<a class="ss-item" href="#" data-filter-repo="' + escapeHtml(r.slug) + '">' +
          '<div class="ss-item-left">' +
            '<span class="ss-item-icon ss-status-accent">' + SVG.repo + '</span>' +
            '<div class="ss-item-text">' +
              '<div class="ss-item-title-row">' +
                '<span class="ss-item-title">' + highlightMatches(r.slug, highlightTerms) + '</span>' +
                '<span class="ss-badge ss-badge-repo">' + (r.jobCount || 0) + (r.jobCount === 1 ? " job" : " jobs") + '</span>' +
              '</div>' +
              '<div class="ss-item-sub"><span class="ss-crumb">' + escapeHtml(r.rawUrl) + '</span></div>' +
            '</div>' +
          '</div>' +
          '<div class="ss-item-actions">' +
            (r.webUrl ? '<span class="ss-mini-btn" data-external="' + escapeHtml(r.webUrl) + '" title="Open Repository">' + SVG.external + '<span>Open</span></span>' : "") +
          '</div>' +
        '</a>';
      });
      return out;
    }

    function bindRowHoverEvents() {
      const items = getNavigableItems();
      items.forEach((el, idx) => {
        el.addEventListener("mouseenter", () => highlightItem(idx, false));
        if (el.dataset.filterRepo) {
          el.addEventListener("click", (ev) => {
            ev.preventDefault();
            inputEl.value = "repo:" + el.dataset.filterRepo;
            inputEl.focus();
            triggerQuery();
          });
        }
      });

      resultsBodyEl.querySelectorAll("[data-jump]").forEach(btn => {
        btn.addEventListener("click", (ev) => {
          ev.preventDefault();
          ev.stopPropagation();
          if (ev.ctrlKey || ev.metaKey) {
            window.open(btn.dataset.jump, "_blank", "noopener,noreferrer");
          } else {
            window.location.href = btn.dataset.jump;
          }
        });
      });

      resultsBodyEl.querySelectorAll("[data-external]").forEach(btn => {
        btn.addEventListener("click", (ev) => {
          ev.preventDefault();
          ev.stopPropagation();
          window.open(btn.dataset.external, "_blank", "noopener,noreferrer");
        });
      });
    }

    function fetchSuggestions(rawQuery) {
      if (activeAbort) activeAbort.abort();
      activeAbort = new AbortController();
      spinnerEl.classList.add("ss-visible");

      const endpoint = buildUrl(cfg.rootUrl, "smart-search/suggest?q=" + encodeURIComponent(rawQuery));
      fetch(endpoint, {
        method: "GET",
        credentials: "same-origin",
        headers: { Accept: "application/json" },
        signal: activeAbort.signal
      })
        .then(r => r.json())
        .then(json => {
          spinnerEl.classList.remove("ss-visible");
          const data = json && json.data ? json.data : json;
          renderSearchPayload(data || {});
        })
        .catch(err => {
          if (err && err.name === "AbortError") return;
          spinnerEl.classList.remove("ss-visible");
        });
    }

    function triggerQuery() {
      renderScopePills();
      updateExplorerHref();
      const q = inputEl.value.trim();
      if (debounceTimer) clearTimeout(debounceTimer);
      if (!q) {
        if (activeAbort) activeAbort.abort();
        spinnerEl.classList.remove("ss-visible");
        renderZeroQueryState();
        return;
      }
      debounceTimer = setTimeout(() => fetchSuggestions(q), 70);
    }

    function openPalette() {
      backdrop.classList.add("ss-open");
      renderScopePills();
      updateExplorerHref();
      if (!inputEl.value.trim()) {
        renderZeroQueryState();
        fetchPulseAndRender();
      } else {
        triggerQuery();
      }
      requestAnimationFrame(() => {
        inputEl.focus();
        inputEl.select();
      });
    }

    function closePalette() {
      backdrop.classList.remove("ss-open");
    }

    inputEl.addEventListener("input", triggerQuery);

    clearBtn.addEventListener("click", () => {
      inputEl.value = "";
      inputEl.focus();
      triggerQuery();
    });

    backdrop.addEventListener("click", (ev) => {
      if (ev.target === backdrop) closePalette();
    });

    classicBtn.addEventListener("click", () => {
      closePalette();
      enhanceEnabled = false;
      attachClassicPaletteBanner();
      saveUserSearchPreference("CLASSIC", (saved) => {
        if (saved) {
          showToast("Saved preference: Classic Search enabled (change anytime in User -> Preferences)");
        }
      });
      const nativeBtn = document.getElementById("root-action-SearchAction");
      const nativeDialog = document.getElementById("command-palette");
      if (nativeBtn) {
        bypassOnce = true;
        nativeBtn.click();
      } else if (nativeDialog && typeof nativeDialog.showModal === "function") {
        nativeDialog.showModal();
      }
    });

    inputEl.addEventListener("keydown", (ev) => {
      if (ev.key === "ArrowDown") {
        ev.preventDefault();
        highlightItem(selectedIndex + 1, true);
      } else if (ev.key === "ArrowUp") {
        ev.preventDefault();
        highlightItem(selectedIndex - 1, true);
      } else if (ev.key === "Tab") {
        ev.preventDefault();
        const pillButtons = Array.from(scopeBarEl.querySelectorAll(".ss-scope-pill"));
        if (pillButtons.length > 0) {
          const curIdx = pillButtons.findIndex(b => b.classList.contains("ss-active"));
          const nextIdx = ev.shiftKey
            ? ((curIdx - 1 + pillButtons.length) % pillButtons.length)
            : ((curIdx + 1) % pillButtons.length);
          pillButtons[nextIdx].click();
        }
      } else if (ev.key === "Enter") {
        ev.preventDefault();
        if (ev.shiftKey) {
          window.location.href = explorerLinkEl.href;
          return;
        }
        const items = getNavigableItems();
        const active = items.length > 0 ? items[selectedIndex] : null;
        if ((ev.ctrlKey || ev.metaKey) && active && active.href && !active.dataset.filterRepo) {
          window.open(active.href, "_blank", "noopener,noreferrer");
          showToast("Opened in new tab");
          return;
        }
        if (active) {
          active.click();
        } else if (inputEl.value.trim()) {
          window.location.href = explorerLinkEl.href;
        }
      } else if (ev.key === "Escape") {
        ev.preventDefault();
        closePalette();
      }
    });

    document.addEventListener("keydown", (ev) => {
      if (ev.key === "Escape" && backdrop.classList.contains("ss-open")) {
        ev.preventDefault();
        closePalette();
        return;
      }
      const isModK = (ev.ctrlKey || ev.metaKey) && ev.key.toLowerCase() === "k";
      if (isModK && (enhanceEnabled || ev.shiftKey)) {
        ev.preventDefault();
        ev.stopPropagation();
        if (backdrop.classList.contains("ss-open")) {
          closePalette();
        } else {
          openPalette();
        }
      }
    }, true);

    attachClassicPaletteBanner();

    const nativeSearchButton = document.getElementById("root-action-SearchAction");
    if (nativeSearchButton) {
      nativeSearchButton.addEventListener("click", (ev) => {
        if (bypassOnce || !enhanceEnabled) {
          bypassOnce = false;
          attachClassicPaletteBanner();
          return;
        }
        ev.preventDefault();
        ev.stopImmediatePropagation();
        if (backdrop.classList.contains("ss-open")) {
          closePalette();
        } else {
          openPalette();
        }
      }, true);
    }

    window.JenkinsSmartSearch = {
      open: openPalette,
      close: closePalette
    };
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", initPalette);
  } else {
    initPalette();
  }
})();
