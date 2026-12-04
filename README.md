# Smart Search Plugin for Jenkins

Fast, fuzzy, role-aware global search and Command Palette upgrade for Jenkins.

Smart Search maintains a lightweight, event-driven in-memory metadata index across **jobs, folders, SCM repositories, build agents, node labels, live running/queued builds, and administrative pages**—without taxing the controller with disk-heavy console-log indexing.

## Classic Jenkins Search vs. Smart Search

| Classic Jenkins Search | Smart Search (`Ctrl+K`) |
| :---: | :---: |
| ![Classic Jenkins Search](docs/images/classic-search.png) | ![Smart Search Command Palette](docs/images/smart-search-palette.png) |
| Rigid name/prefix lookup; no SCM repository search, no node label filtering, and no full-page results view. | Fuzzy & acronym matching, SCM `owner/repo` indexing with `<mark>` highlights, guaranteed agent slots, live running/queued pulse, and 1-click user switching back to Classic Search. |

### Feature Comparison

| Capability | Classic Jenkins Search | Smart Search |
| :--- | :---: | :---: |
| Fuzzy, acronym (`dab`), multi-token & typo matching | No | **Yes** |
| Search jobs by Git / SCM repository (`repo:owner/name`) | No | **Yes** |
| Direct `#build` & sub-page jumps (`#16 console`, `config`) | Partial | **Yes** |
| Build agent search by label & status (`label:`, `offline`) | No | **Yes** |
| Live Running Now, Build Queue & Starred Jobs pulse | No | **Yes** |
| Full-page filterable Explorer & Repo Audit (`/smart-search`) | Removed in 2.492+ | **Yes** |
| Admin-only Credential ID usage audit (`cred:`) | No | **Yes** |
| Per-node RBAC hiding agents from non-ops developers | No | **Yes** |
| Per-user opt-out to Classic Search (`User -> Preferences`) | N/A | **Yes** |

### Full-Page Search & Repository Explorer (`/smart-search`)

Press `Shift+Enter` from `Ctrl+K` (or open `/smart-search`) for clickable KPI cards, a **By Repository** mapping audit view, build agent status/labels, and CSV export:

![Smart Search Full-Page Repository Explorer](docs/images/smart-search-explorer.png)

## Highlights

* **Upgraded `Ctrl+K` / `Cmd+K` Command Palette:** Fuzzy, word-boundary, acronym (`dab` -> `docker-agent-builder`), multi-token, and typo-tolerant matching with inline matched-text highlighting.
* **Search Jobs by SCM Repository (`repo:`):** Find pipelines by GitHub/GitLab/Bitbucket `owner/repo` slug even when the Jenkins job name has nothing in common with the repository name. Automatically indexes Freestyle `GitSCM`, Pipeline SCM, Multibranch `SCMSource`, `BuildData` checkouts, and inline Pipeline scripts (with embedded URL credentials stripped).
* **Direct `#build` & Sub-Page Jumps:** Type `my-job #42 console`, `my-job #42 changes`, `my-job #42 artifacts`, or `my-job config` to jump directly to a build or sub-page.
* **Live Operational Pulse:** Opening `Ctrl+K` immediately surfaces **Running Now** builds (with elapsed time and 1-click Live Log), **Build Queue** items, **Starred Jobs** (synced with the `favorite` plugin), and **Recent** visits.
* **Build Agent & Label Discovery (`agent:`, `label:`, `offline`):** Guaranteed per-category slots ensure jobs never starve out build agents.
* **Full-Page Search & Repository Explorer (`/smart-search`):** Press `Shift+Enter` from `Ctrl+K` (or open `/smart-search`) for a full-page filterable explorer, a **By Repository** mapping audit view, and CSV export (with formula-injection neutralization).
* **Admin Credential ID Audit (`cred:`):** Strictly restricted to `Jenkins.ADMINISTER` users to locate jobs referencing a specific credential ID during rotation (never exposes secret values).
* **Per-User Preference (`User -> Preferences`):** Every user can flip between **Follow System Default**, **Smart Search**, and **Classic Jenkins Search** in their personal Preferences or via the 1-click switcher inside the search dialog.

## Permissions & Security Model

All search results, counts, CSV exports, and UI controls enforce Jenkins ACLs at query time:

| Category | Required Permission | Behavior When Unpermitted |
| :--- | :--- | :--- |
| **Jobs, Folders & SCM Repos** | `Item.READ` per item | Hidden from search, repo mappings, counts, and CSV exports. |
| **Build Agents & Labels** | Per-node `Computer.CONFIGURE`, `EXTENDED_READ`, `CONNECT`, `DISCONNECT`, `DELETE` (or global `SYSTEM_READ` / `MANAGE` / `ADMINISTER`) | Agents, `Agents` pill, KPI card, tab, and job `lastBuiltOn` node names are hidden. |
| **Admin Pages (`manage:`)** | `ADMINISTER`, `MANAGE`, or `SYSTEM_READ` + per-`ManagementLink` permission | `Admin` pill and `Admin Tools` tab hidden; `SYSTEM_READ` never sees `Script Console`. |
| **Credential ID Audit (`cred:`)** | `Jenkins.ADMINISTER` only | Returns `0` matches and omits `credentialIds` from JSON responses. |
| **Index Rebuild (`POST /smart-search/rebuild`)** | `Jenkins.ADMINISTER` or `Jenkins.MANAGE` | Returns HTTP `403 Forbidden`; button hidden in UI. |

## Keyboard Shortcuts

* `Ctrl+K` / `Cmd+K` — Open search palette (respects per-user preference)
* `Ctrl+Shift+K` / `Cmd+Shift+K` — Open Smart Search even when Classic Search is selected
* `Up` / `Down` — Navigate results
* `Tab` / `Shift+Tab` — Cycle scopes (`All`, `Jobs`, `Repos`, `Agents`, `Admin`)
* `Enter` — Open selected result
* `Ctrl+Enter` / `Cmd+Enter` — Open selected result in a new background tab
* `Shift+Enter` — Open the full-page Explorer (`/smart-search`) with the current query

## Configuration as Code (JCasC)

```yaml
unclassified:
  smartSearch:
    enhanceCommandPalette: true
    indexScmRepositories: true
    deNoiseMultibranchBranches: true
    restrictAgentsToPermittedUsers: true
    maxDropdownPerGroup: 6
```

## Building & Testing

```bash
mvn clean verify
```

## License

MIT License — see [LICENSE](LICENSE).
