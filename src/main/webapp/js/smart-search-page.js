(function () {
  "use strict";

  const ICON = {
    search: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="8"/><path d="m21 21-4.3-4.3"/></svg>',
    refresh: '<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12a9 9 0 0 0-9-9 9.75 9.75 0 0 0-6.74 2.74L3 8"/><path d="M3 3v5h5"/><path d="M3 12a9 9 0 0 0 9 9 9.75 9.75 0 0 0 6.74-2.74L21 16"/><path d="M16 16h5v5"/></svg>',
    download: '<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" x2="12" y1="15" y2="3"/></svg>',
    folder: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z"/></svg>',
    branch: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="6" x2="6" y1="3" y2="15"/><circle cx="18" cy="6" r="3"/><circle cx="6" cy="18" r="3"/><path d="M18 9a9 9 0 0 1-9 9"/></svg>',
    repo: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 22v-4a4.8 4.8 0 0 0-1-3.5c3 0 6-2 6-5.5.08-1.25-.27-2.48-1-3.5.28-1.15.28-2.35 0-3.5 0 0-1 0-3 1.5-2.64-.5-5.36-.5-8 0C6 2 5 2 5 2c-.3 1.15-.3 2.35 0 3.5A5.403 5.403 0 0 0 4 9c0 3.5 3 5.5 6 5.5-.39.49-.68 1.05-.85 1.65-.17.6-.22 1.23-.15 1.85v4"/><path d="M9 18c-4.51 2-5-2-7-2"/></svg>',
    agent: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect width="20" height="8" x="2" y="2" rx="2" ry="2"/><rect width="20" height="8" x="2" y="14" rx="2" ry="2"/><line x1="6" x2="6.01" y1="6" y2="6"/><line x1="6" x2="6.01" y1="18" y2="18"/></svg>',
    check: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/></svg>',
    xCircle: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><path d="m15 9-6 6"/><path d="m9 9 6 6"/></svg>',
    alert: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3Z"/><line x1="12" x2="12" y1="9" y2="13"/><line x1="12" x2="12.01" y1="17" y2="17"/></svg>',
    play: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><polygon points="10 8 16 12 10 16 10 8"/></svg>',
    minus: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="8" x2="16" y1="12" y2="12"/></svg>',
    settings: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>',
    terminal: '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="4 17 10 11 4 5"/><line x1="12" x2="20" y1="19" y2="19"/></svg>',
    external: '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><polyline points="15 3 21 3 21 9"/><line x1="10" x2="21" y1="14" y2="3"/></svg>',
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

  function showToast(message, isError) {
    let container = document.getElementById("ss-toast-container");
    if (!container) {
      container = document.createElement("div");
      container.id = "ss-toast-container";
      container.className = "ss-toast-container";
      document.body.appendChild(container);
    }
    const toast = document.createElement("div");
    toast.className = "ss-toast";
    const iconCls = isError ? "ss-toast-icon ss-toast-icon-error" : "ss-toast-icon";
    toast.innerHTML = '<span class="' + iconCls + '">' + (isError ? ICON.xCircle : ICON.check) + "</span><span>" + escapeHtml(message) + "</span>";
    container.appendChild(toast);
    requestAnimationFrame(() => toast.classList.add("ss-toast-visible"));
    setTimeout(() => {
      toast.classList.remove("ss-toast-visible");
      setTimeout(() => toast.remove(), 220);
    }, 3000);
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

  function initExplorerPage() {
    const root = document.getElementById("smart-search-explorer-root");
    if (!root) return;

    const rootUrl = (root.dataset.rootUrl || "").replace(/\/$/, "");
    let canViewAgents = root.dataset.canViewAgents === "true";
    let canViewAdmin = root.dataset.canViewAdmin === "true";
    let canRebuildIndex = root.dataset.canRebuildIndex === "true";
    const params = new URLSearchParams(window.location.search);
    const initialQuery = params.get("q") || "";

    let activeTab = "ALL";
    let latestData = null;
    let debounceTimer = null;

    function urlFor(rel) {
      if (!rel) return rootUrl || "/";
      if (/^https?:\/\//i.test(rel)) return rel;
      const clean = rel.startsWith("/") ? rel.substring(1) : rel;
      return (rootUrl ? rootUrl : "") + "/" + clean;
    }

    const heroSubText = canViewAgents
      ? "Unified fuzzy search across Jenkins jobs, SCM repositories, build agents, node labels, and system pages."
      : "Unified fuzzy search across Jenkins jobs, folders, pipelines, and SCM repositories.";

    const inputPlaceholder = canViewAgents
      ? "Filter by job name, repo:owner/name, agent:builder, label:linux-docker, status:failed..."
      : "Filter by job name, folder path, repo:owner/name, status:failed...";

    root.innerHTML =
      '<div class="ss-hero">' +
        '<div>' +
          '<h1 class="ss-hero-title"><span class="ss-hero-badge">' + ICON.search + '</span><span>Smart Search &amp; Repository Explorer</span></h1>' +
          '<p class="ss-hero-sub">' + escapeHtml(heroSubText) + '</p>' +
        '</div>' +
        '<div class="ss-hero-actions">' +
          '<a id="ss-export-csv-btn" class="ss-btn" href="' + escapeHtml(urlFor("smart-search/exportCsv")) + '">' + ICON.download + '<span>Export CSV</span></a>' +
          (canRebuildIndex ? '<button type="button" id="ss-rebuild-index-btn" class="ss-btn ss-btn-primary">' + ICON.refresh + '<span>Rebuild Index</span></button>' : "") +
        '</div>' +
      '</div>' +
      '<div id="ss-kpi-strip" class="ss-kpi-grid"></div>' +
      '<div class="ss-search-panel">' +
        '<div class="ss-input-row">' +
          '<span class="ss-search-icon">' + ICON.search + '</span>' +
          '<input id="ss-page-input" class="ss-input" type="text" autocomplete="off" spellcheck="false" ' +
            'placeholder="' + escapeHtml(inputPlaceholder) + '" />' +
          '<span id="ss-page-spinner" class="ss-spinner"></span>' +
          '<button type="button" id="ss-page-clear" class="ss-clear-btn">Clear</button>' +
        '</div>' +
        '<div id="ss-page-tabs" class="ss-tabs"></div>' +
      '</div>' +
      '<div id="ss-page-results"></div>';

    const inputEl = document.getElementById("ss-page-input");
    const spinnerEl = document.getElementById("ss-page-spinner");
    const clearBtn = document.getElementById("ss-page-clear");
    const kpiStripEl = document.getElementById("ss-kpi-strip");
    const tabsEl = document.getElementById("ss-page-tabs");
    const resultsEl = document.getElementById("ss-page-results");
    const exportCsvBtn = document.getElementById("ss-export-csv-btn");
    const rebuildBtn = document.getElementById("ss-rebuild-index-btn");

    inputEl.value = initialQuery;

    function jobIconSpec(j) {
      if (j.kind === "FOLDER") return { svg: ICON.folder, cls: "ss-status-accent" };
      if (j.kind === "MULTIBRANCH") return { svg: ICON.branch, cls: "ss-status-purple" };
      if (j.status === "SUCCESS") return { svg: ICON.check, cls: "ss-status-success" };
      if (j.status === "FAILURE") return { svg: ICON.xCircle, cls: "ss-status-failure" };
      if (j.status === "UNSTABLE") return { svg: ICON.alert, cls: "ss-status-warning" };
      if (j.status === "RUNNING") return { svg: ICON.play, cls: "ss-status-accent" };
      if (j.status === "DISABLED" || j.status === "ABORTED") return { svg: ICON.minus, cls: "" };
      return { svg: ICON.play, cls: "" };
    }

    function renderKpis(data) {
      const c = (data && data.counts) ? data.counts : {};
      const m = (data && data.meta) ? data.meta : {};
      kpiStripEl.innerHTML =
        '<div class="ss-kpi-card" data-kpi-query="" data-kpi-tab="JOBS">' +
          '<div class="ss-kpi-label"><span>Indexed Jobs &amp; Folders</span>' + ICON.folder + '</div>' +
          '<div class="ss-kpi-value">' + (c.indexedJobs || 0) + '</div>' +
          '<div class="ss-kpi-foot">Last indexed in ' + (m.lastRebuildDurationMs || 1) + ' ms</div>' +
        '</div>' +
        '<div class="ss-kpi-card" data-kpi-query="" data-kpi-tab="REPOS">' +
          '<div class="ss-kpi-label"><span>SCM Repositories</span>' + ICON.repo + '</div>' +
          '<div class="ss-kpi-value">' + (c.indexedRepos || 0) + '</div>' +
          '<div class="ss-kpi-foot">Click to audit repo-to-job mappings</div>' +
        '</div>' +
        (canViewAgents
          ? '<div class="ss-kpi-card" data-kpi-query="" data-kpi-tab="AGENTS">' +
              '<div class="ss-kpi-label"><span>Online Build Agents</span>' + ICON.agent + '</div>' +
              '<div class="ss-kpi-value">' + (c.onlineAgents || 0) + ' / ' + (c.totalAgents || 0) + '</div>' +
              '<div class="ss-kpi-foot">Click to inspect connected &amp; offline nodes</div>' +
            '</div>'
          : "") +
        '<div class="ss-kpi-card" data-kpi-query="job: status:failed" data-kpi-tab="JOBS">' +
          '<div class="ss-kpi-label"><span>Failing Jobs</span>' + ICON.xCircle + '</div>' +
          '<div class="ss-kpi-value">' + (c.failingJobs || 0) + '</div>' +
          '<div class="ss-kpi-foot">Click to filter failing pipelines</div>' +
        '</div>';

      kpiStripEl.querySelectorAll(".ss-kpi-card").forEach(card => {
        card.addEventListener("click", () => {
          activeTab = card.dataset.kpiTab || "ALL";
          inputEl.value = card.dataset.kpiQuery || "";
          loadData();
        });
      });
    }

    function renderTabs(data) {
      const jobsCount = (data && data.jobs) ? data.jobs.length : 0;
      const reposCount = (data && data.repos) ? data.repos.length : 0;
      const agentsCount = (data && data.agents) ? data.agents.length : 0;
      const adminCount = (data && data.adminLinks) ? data.adminLinks.length : 0;

      const tabDefs = [
        { id: "ALL", label: "All Results" },
        { id: "JOBS", label: "Jobs & Pipelines (" + jobsCount + ")" },
        { id: "REPOS", label: "By Repository (" + reposCount + ")" }
      ];
      if (canViewAgents) {
        tabDefs.push({ id: "AGENTS", label: "Build Agents (" + agentsCount + ")" });
      }
      if (canViewAdmin) {
        tabDefs.push({ id: "ADMIN", label: "Admin Tools (" + adminCount + ")" });
      }
      if (!tabDefs.some(t => t.id === activeTab)) {
        activeTab = "ALL";
      }

      tabsEl.innerHTML = tabDefs.map(t =>
        '<button type="button" class="ss-tab' + (t.id === activeTab ? " ss-active" : "") + '" data-tab="' + t.id + '">' +
          escapeHtml(t.label) +
        '</button>'
      ).join("");

      tabsEl.querySelectorAll(".ss-tab").forEach(btn => {
        btn.addEventListener("click", () => {
          activeTab = btn.dataset.tab;
          renderTabs(latestData);
          renderResults(latestData);
        });
      });
    }

    function renderResults(data) {
      if (!data) return;
      const jobs = Array.isArray(data.jobs) ? data.jobs : [];
      const repos = Array.isArray(data.repos) ? data.repos : [];
      const agents = Array.isArray(data.agents) ? data.agents : [];
      const adminLinks = Array.isArray(data.adminLinks) ? data.adminLinks : [];

      let html = "";

      if ((activeTab === "ALL" || activeTab === "REPOS") && repos.length > 0) {
        html += '<div class="ss-card-section">' +
          '<div class="ss-card-header"><span>SCM Repository Mapping (' + repos.length + ')</span></div>' +
          '<div class="ss-repo-grid">' +
            repos.map(r => {
              const linked = Array.isArray(r.jobs) ? r.jobs : [];
              return '<div class="ss-repo-card">' +
                '<div class="ss-repo-card-head">' +
                  '<span class="ss-repo-slug">' + ICON.repo + '<span>' + escapeHtml(r.slug) + '</span></span>' +
                  '<div class="ss-repo-card-actions">' +
                    '<span class="ss-badge">' + escapeHtml(r.sourceType) + '</span>' +
                    (r.webUrl ? '<a class="ss-mini-btn" href="' + escapeHtml(r.webUrl) + '" target="_blank" rel="noopener noreferrer">' + ICON.external + '<span>Repo</span></a>' : "") +
                  '</div>' +
                '</div>' +
                '<div class="ss-repo-raw-url">' + escapeHtml(r.rawUrl) + '</div>' +
                '<div class="ss-repo-jobs">' +
                  linked.map(lj =>
                    '<a class="ss-repo-job-link" href="' + escapeHtml(urlFor(lj.url)) + '">' +
                      '<span>' + escapeHtml(lj.fullName) + '</span>' +
                      '<span class="ss-badge">' + escapeHtml(lj.status) + (lj.lastBuildNumber > 0 ? " #" + lj.lastBuildNumber : "") + '</span>' +
                    '</a>'
                  ).join("") +
                '</div>' +
              '</div>';
            }).join("") +
          '</div>' +
        '</div>';
      }

      if ((activeTab === "ALL" || activeTab === "JOBS") && jobs.length > 0) {
        html += '<div class="ss-card-section">' +
          '<div class="ss-card-header"><span>Jobs &amp; Pipelines (' + jobs.length + ')</span></div>' +
          '<div class="ss-card-list-pad">' +
            jobs.map(j => {
              const spec = jobIconSpec(j);
              const href = urlFor(j.url);
              const repoBadges = Array.isArray(j.repos)
                ? j.repos.map(r => '<span class="ss-badge ss-badge-repo">' + ICON.repo + '<span>' + escapeHtml(r.slug) + '</span></span>').join("")
                : "";
              return '<a class="ss-item" href="' + escapeHtml(href) + '">' +
                '<div class="ss-item-left">' +
                  '<span class="ss-item-icon ' + spec.cls + '">' + spec.svg + '</span>' +
                  '<div class="ss-item-text">' +
                    '<div class="ss-item-title-row">' +
                      '<span class="ss-item-title">' + escapeHtml(j.fullName) + '</span>' +
                      '<span class="ss-badge">' + escapeHtml(j.kind) + '</span>' +
                      '<span class="ss-badge">' + escapeHtml(j.status) + '</span>' +
                      repoBadges +
                    '</div>' +
                    '<div class="ss-item-sub">' +
                      (j.lastBuildNumber > 0 ? '<span>Last build: #' + j.lastBuildNumber + '</span>' : '<span>Never built</span>') +
                      (j.lastBuiltOn ? '<span>Last node: ' + escapeHtml(j.lastBuiltOn) + '</span>' : "") +
                      (j.assignedLabel ? '<span>Assigned label: ' + escapeHtml(j.assignedLabel) + '</span>' : "") +
                    '</div>' +
                  '</div>' +
                '</div>' +
                '<div class="ss-item-actions">' +
                  (j.canViewConsole && j.lastBuildNumber > 0 ? '<span class="ss-mini-btn" data-jump="' + escapeHtml(href + "lastBuild/console") + '">' + ICON.terminal + '<span>Console</span></span>' : "") +
                  (j.canConfigure ? '<span class="ss-mini-btn" data-jump="' + escapeHtml(href + "configure") + '">' + ICON.settings + '<span>Configure</span></span>' : "") +
                '</div>' +
              '</a>';
            }).join("") +
          '</div>' +
        '</div>';
      }

      if ((activeTab === "ALL" || activeTab === "AGENTS") && agents.length > 0) {
        html += '<div class="ss-card-section">' +
          '<div class="ss-card-header"><span>Build Agents (' + agents.length + ')</span></div>' +
          '<div class="ss-card-list-pad">' +
            agents.map(a => {
              const href = urlFor(a.url);
              const onlineOk = a.online && !a.temporarilyOffline;
              const badgeCls = onlineOk ? (a.busyExecutors > 0 ? "ss-badge-busy" : "ss-badge-online") : "ss-badge-offline";
              const iconCls = onlineOk ? (a.busyExecutors > 0 ? "ss-status-warning" : "ss-status-success") : "ss-status-failure";
              return '<a class="ss-item" href="' + escapeHtml(href) + '">' +
                '<div class="ss-item-left">' +
                  '<span class="ss-item-icon ' + iconCls + '">' + ICON.agent + '</span>' +
                  '<div class="ss-item-text">' +
                    '<div class="ss-item-title-row">' +
                      '<span class="ss-item-title">' + escapeHtml(a.displayName) + '</span>' +
                      '<span class="ss-badge ' + badgeCls + '">' + escapeHtml(a.status) + '</span>' +
                      (a.osDescription ? '<span class="ss-badge">' + escapeHtml(a.osDescription) + '</span>' : "") +
                    '</div>' +
                    '<div class="ss-item-sub">' +
                      '<span>' + escapeHtml(a.statusDetail) + '</span>' +
                      (a.remoteFs ? '<span>FS: ' + escapeHtml(a.remoteFs) + '</span>' : "") +
                      (Array.isArray(a.labels) ? a.labels.map(l => '<span class="ss-badge">' + escapeHtml(l) + '</span>').join("") : "") +
                    '</div>' +
                  '</div>' +
                '</div>' +
                '<div class="ss-item-actions">' +
                  (a.canViewLog ? '<span class="ss-mini-btn" data-jump="' + escapeHtml(href + "log") + '">' + ICON.terminal + '<span>Log</span></span>' : "") +
                  (a.canConfigure ? '<span class="ss-mini-btn" data-jump="' + escapeHtml(href + "configure") + '">' + ICON.settings + '<span>Configure</span></span>' : "") +
                '</div>' +
              '</a>';
            }).join("") +
          '</div>' +
        '</div>';
      }

      if ((activeTab === "ALL" || activeTab === "ADMIN") && adminLinks.length > 0 && (activeTab === "ADMIN" || inputEl.value.trim().length > 0)) {
        html += '<div class="ss-card-section">' +
          '<div class="ss-card-header"><span>Administration (' + adminLinks.length + ')</span></div>' +
          '<div class="ss-card-list-pad">' +
            adminLinks.map(al =>
              '<a class="ss-item" href="' + escapeHtml(urlFor(al.url)) + '">' +
                '<div class="ss-item-left">' +
                  '<span class="ss-item-icon ss-status-purple">' + ICON.shield + '</span>' +
                  '<div class="ss-item-text">' +
                    '<div class="ss-item-title-row"><span class="ss-item-title">' + escapeHtml(al.title) + '</span><span class="ss-badge">' + escapeHtml(al.category) + '</span></div>' +
                    (al.description ? '<div class="ss-item-sub"><span>' + escapeHtml(al.description) + '</span></div>' : "") +
                  '</div>' +
                '</div>' +
              '</a>'
            ).join("") +
          '</div>' +
        '</div>';
      }

      if (!html) {
        html = '<div class="ss-card-section"><div class="ss-empty-state">' +
          '<div class="ss-empty-title">No results match your current filter</div>' +
          '<div>Try clearing your filter or switching tabs above.</div>' +
        '</div></div>';
      }

      resultsEl.innerHTML = html;
      resultsEl.querySelectorAll("[data-jump]").forEach(btn => {
        btn.addEventListener("click", (ev) => {
          ev.preventDefault();
          ev.stopPropagation();
          window.location.href = btn.dataset.jump;
        });
      });
    }

    function loadData() {
      const q = inputEl.value.trim();
      clearBtn.classList.toggle("ss-visible", q.length > 0);
      exportCsvBtn.href = urlFor("smart-search/exportCsv" + (q ? "?q=" + encodeURIComponent(q) : ""));

      const nextUrl = window.location.pathname + (q ? "?q=" + encodeURIComponent(q) : "");
      window.history.replaceState(null, "", nextUrl);

      spinnerEl.classList.add("ss-visible");
      const endpoint = q
        ? urlFor("smart-search/suggest?full=true&q=" + encodeURIComponent(q))
        : urlFor("smart-search/overview");

      fetch(endpoint, {
        method: "GET",
        credentials: "same-origin",
        headers: { Accept: "application/json" }
      })
        .then(r => r.json())
        .then(json => {
          spinnerEl.classList.remove("ss-visible");
          latestData = json && json.data ? json.data : json;
          if (latestData && latestData.meta) {
            if (typeof latestData.meta.canViewAgents === "boolean") canViewAgents = latestData.meta.canViewAgents;
            if (typeof latestData.meta.canViewAdmin === "boolean") canViewAdmin = latestData.meta.canViewAdmin;
            if (typeof latestData.meta.canRebuildIndex === "boolean") canRebuildIndex = latestData.meta.canRebuildIndex;
          }
          renderKpis(latestData);
          renderTabs(latestData);
          renderResults(latestData);
        })
        .catch(() => {
          spinnerEl.classList.remove("ss-visible");
          showToast("Failed to load search results", true);
        });
    }

    inputEl.addEventListener("input", () => {
      if (debounceTimer) clearTimeout(debounceTimer);
      debounceTimer = setTimeout(loadData, 100);
    });

    clearBtn.addEventListener("click", () => {
      inputEl.value = "";
      inputEl.focus();
      loadData();
    });

    if (rebuildBtn) {
      rebuildBtn.addEventListener("click", () => {
        rebuildBtn.disabled = true;
        fetch(urlFor("smart-search/rebuild"), {
          method: "POST",
          credentials: "same-origin",
          headers: buildCrumbHeaders()
        })
          .then(r => r.json())
          .then(json => {
            rebuildBtn.disabled = false;
            const d = json && json.data ? json.data : json;
            showToast("Rebuilt search index (" + (d.indexedJobs || 0) + " jobs, " + (d.indexedRepos || 0) + " repos) in " + (d.durationMs || 1) + " ms", false);
            loadData();
          })
          .catch(() => {
            rebuildBtn.disabled = false;
            showToast("Failed to rebuild index", true);
          });
      });
    }

    loadData();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", initExplorerPage);
  } else {
    initExplorerPage();
  }
})();
