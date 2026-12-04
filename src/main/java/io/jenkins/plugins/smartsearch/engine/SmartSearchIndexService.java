package io.jenkins.plugins.smartsearch.engine;

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.ExtensionList;
import hudson.model.AbstractProject;
import hudson.model.Computer;
import hudson.model.Item;
import hudson.model.ItemGroup;
import hudson.model.Job;
import hudson.model.Label;
import hudson.model.ManagementLink;
import hudson.model.Node;
import hudson.model.Result;
import hudson.model.Run;
import hudson.model.labels.LabelAtom;
import io.jenkins.plugins.smartsearch.configuration.SmartSearchGlobalConfiguration;
import io.jenkins.plugins.smartsearch.engine.SmartSearchQuery.Scope;
import io.jenkins.plugins.smartsearch.engine.SmartSearchScorer.WeightedField;
import io.jenkins.plugins.smartsearch.model.AdminLinkEntry;
import io.jenkins.plugins.smartsearch.model.AgentSearchEntry;
import io.jenkins.plugins.smartsearch.model.JobSearchEntry;
import io.jenkins.plugins.smartsearch.model.RepoRef;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;
import jenkins.model.Jenkins;
import jenkins.model.ParameterizedJobMixIn;

/**
 * In-memory, event-driven metadata index and query executor for jobs, SCM repositories,
 * build agents, node labels, and administrative tools.
 */
@Extension
public class SmartSearchIndexService {

    private static final Logger LOGGER = Logger.getLogger(SmartSearchIndexService.class.getName());

    private final ConcurrentHashMap<String, JobSearchEntry> jobIndex = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, String> cachedAgentOs = new ConcurrentHashMap<>();
    private final AtomicBoolean initialized = new AtomicBoolean(false);
    private final AtomicLong lastRebuildDurationMs = new AtomicLong(0L);
    private final AtomicLong lastIndexedTimestampMs = new AtomicLong(0L);

    @NonNull
    public static SmartSearchIndexService get() {
        return ExtensionList.lookupSingleton(SmartSearchIndexService.class);
    }

    public void ensureInitialized() {
        if (initialized.compareAndSet(false, true)) {
            rebuildIndex();
        }
    }

    /**
     * Rebuilds the complete in-memory item & SCM repository metadata index.
     */
    public synchronized long rebuildIndex() {
        Jenkins jenkins = Jenkins.getInstanceOrNull();
        if (jenkins == null) {
            return 0L;
        }
        long startNs = System.nanoTime();
        Map<String, JobSearchEntry> next = new LinkedHashMap<>();
        boolean indexRepos = SmartSearchGlobalConfiguration.get().isIndexScmRepositories();

        // Bypass per-user ACL during background index build so all items are indexed once;
        // strict Item.READ permission checks are enforced per user at query time.
        try (var ignored = hudson.security.ACL.as2(hudson.security.ACL.SYSTEM2)) {
            for (Item item : jenkins.getAllItems(Item.class)) {
                try {
                    JobSearchEntry entry = toJobEntry(item, indexRepos);
                    next.put(entry.getFullName(), entry);
                } catch (RuntimeException e) {
                    LOGGER.log(Level.WARNING, "Failed to index Jenkins item: " + item.getFullName(), e);
                }
            }
            for (Computer c : jenkins.getComputers()) {
                refreshAgentOsCacheNonBlocking(c);
            }
        }

        jobIndex.clear();
        jobIndex.putAll(next);
        initialized.set(true);

        long elapsedMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
        lastRebuildDurationMs.set(elapsedMs);
        lastIndexedTimestampMs.set(System.currentTimeMillis());
        return elapsedMs;
    }

    public void indexItem(@CheckForNull Item item) {
        if (item == null) {
            return;
        }
        boolean indexRepos = SmartSearchGlobalConfiguration.get().isIndexScmRepositories();
        try (var ignored = hudson.security.ACL.as2(hudson.security.ACL.SYSTEM2)) {
            JobSearchEntry entry = toJobEntry(item, indexRepos);
            jobIndex.put(entry.getFullName(), entry);
            lastIndexedTimestampMs.set(System.currentTimeMillis());
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, "Failed to incrementally index item: " + item.getFullName(), e);
        }
    }

    public void removeItem(@CheckForNull String fullName) {
        if (fullName == null) {
            return;
        }
        jobIndex.remove(fullName);
        String prefix = fullName + "/";
        jobIndex.keySet().removeIf(k -> k.startsWith(prefix));
        lastIndexedTimestampMs.set(System.currentTimeMillis());
    }

    public void handleLocationChanged(@NonNull String oldFullName, @NonNull String newFullName, @NonNull Item item) {
        removeItem(oldFullName);
        indexItem(item);
        if (item instanceof ItemGroup<?>) {
            Jenkins jenkins = Jenkins.getInstanceOrNull();
            if (jenkins != null) {
                try (var ignored = hudson.security.ACL.as2(hudson.security.ACL.SYSTEM2)) {
                    boolean indexRepos = SmartSearchGlobalConfiguration.get().isIndexScmRepositories();
                    for (Item child : jenkins.getAllItems(Item.class)) {
                        if (child.getFullName().startsWith(newFullName + "/")) {
                            jobIndex.put(child.getFullName(), toJobEntry(child, indexRepos));
                        }
                    }
                }
            }
        }
    }

    public void updateAgentCache(@CheckForNull Computer computer) {
        if (computer == null) {
            return;
        }
        refreshAgentOsCacheNonBlocking(computer);
    }

    private void refreshAgentOsCacheNonBlocking(@NonNull Computer computer) {
        String key = computer.getName().isEmpty() ? "(built-in)" : computer.getName();
        if (computer instanceof Jenkins.MasterComputer) {
            String osName = System.getProperty("os.name", "");
            String osArch = System.getProperty("os.arch", "");
            cachedAgentOs.put(key, (osName + " " + osArch).trim());
        }
    }

    @NonNull
    public SearchResponse executeSearch(@CheckForNull String rawQuery, int jobLimit, int agentLimit, int repoLimit, int adminLimit) {
        ensureInitialized();
        Jenkins jenkins = Jenkins.get();
        jenkins.checkPermission(Jenkins.READ);

        SmartSearchQuery query = SmartSearchQuery.parse(rawQuery);
        SmartSearchGlobalConfiguration cfg = SmartSearchGlobalConfiguration.get();
        boolean deNoiseBranches = cfg.isDeNoiseMultibranchBranches() && !query.mentionsBranchKeyword();

        List<ScoredResult<JobMatch>> matchedJobs = new ArrayList<>();
        List<BuildJumpMatch> buildJumps = new ArrayList<>();
        List<ScoredResult<RepoGroupMatch>> matchedRepos = new ArrayList<>();
        List<ScoredResult<AgentSearchEntry>> matchedAgents = new ArrayList<>();
        List<ScoredResult<AdminLinkEntry>> matchedAdmin = new ArrayList<>();

        boolean isFullAdmin = jenkins.hasPermission(Jenkins.ADMINISTER);

        // 1. Evaluate Jobs & Repositories (respecting Item.READ per item!)
        boolean includeJobs = query.getScope() == Scope.ALL
                || query.getScope() == Scope.JOBS
                || query.getScope() == Scope.REPOS
                || (query.getLabelFilter() != null && query.getScope() == Scope.ALL);

        Map<String, RepoAccumulator> repoBuckets = new LinkedHashMap<>();
        int totalReadableJobs = 0;
        int totalFailingJobs = 0;
        Set<String> allDistinctReadableRepos = ConcurrentHashMap.newKeySet();

        for (JobSearchEntry entry : jobIndex.values()) {
            Item liveItem = jenkins.getItemByFullName(entry.getFullName());
            if (liveItem == null || !liveItem.hasPermission(Item.READ)) {
                continue;
            }
            totalReadableJobs++;
            if ("FAILURE".equals(entry.getStatus())) {
                totalFailingJobs++;
            }
            for (RepoRef r : entry.getRepos()) {
                allDistinctReadableRepos.add(r.getSlug().toLowerCase(Locale.ROOT));
                repoBuckets
                        .computeIfAbsent(r.getSlug().toLowerCase(Locale.ROOT), k -> new RepoAccumulator(r))
                        .addJob(entry);
            }

            if (!includeJobs) {
                continue;
            }
            int score = scoreJob(entry, query, deNoiseBranches, jenkins, isFullAdmin);
            if (score > 0) {
                boolean canConfigure = SmartSearchPermissionHelper.canConfigureOrViewJob(liveItem);
                boolean canBuild = liveItem.hasPermission(Item.BUILD)
                        && !"FOLDER".equals(entry.getKind())
                        && !"MULTIBRANCH".equals(entry.getKind());
                boolean canViewConsole = SmartSearchPermissionHelper.canViewLatestConsole(liveItem);
                String visibleBuiltOn = SmartSearchPermissionHelper.canViewAgentByName(jenkins, entry.getLastBuiltOn())
                        ? entry.getLastBuiltOn()
                        : null;
                String matchedRepoSlug = findBestMatchingRepoSlug(entry, query);
                String matchedCredId = isFullAdmin ? findBestMatchingCredentialId(entry, query) : null;
                matchedJobs.add(new ScoredResult<>(
                        new JobMatch(
                                entry,
                                canConfigure,
                                canBuild,
                                canViewConsole,
                                visibleBuiltOn,
                                matchedRepoSlug,
                                matchedCredId,
                                isFullAdmin ? entry.getCredentialIds() : Collections.emptyList()),
                        score));
            }
        }

        // 2. Evaluate Distinct Repository Groups
        boolean includeRepos = query.getScope() == Scope.ALL || query.getScope() == Scope.REPOS;
        if (includeRepos) {
            for (RepoAccumulator acc : repoBuckets.values()) {
                int score = scoreRepoGroup(acc, query);
                if (score > 0) {
                    matchedRepos.add(new ScoredResult<>(acc.toMatch(), score));
                }
            }
        }

        // 3. Evaluate Build Agents (strictly filtered per-Computer permission!)
        boolean canViewAgents = SmartSearchPermissionHelper.canViewAnyAgent(jenkins);
        List<AgentSearchEntry> allAgents = canViewAgents ? collectLiveAgents(jenkins) : Collections.emptyList();
        int onlineAgentCount = 0;
        for (AgentSearchEntry a : allAgents) {
            if (a.isOnline() && !a.isTemporarilyOffline()) {
                onlineAgentCount++;
            }
        }

        boolean includeAgents = canViewAgents && (query.getScope() == Scope.ALL || query.getScope() == Scope.AGENTS);
        if (includeAgents) {
            for (AgentSearchEntry agent : allAgents) {
                int score = scoreAgent(agent, query);
                if (score > 0) {
                    matchedAgents.add(new ScoredResult<>(agent, score));
                }
            }
        }

        // 4. Evaluate Administrative Links (permission-gated per ManagementLink!)
        List<AdminLinkEntry> permittedAdminLinks = collectAdminLinks(jenkins);
        boolean canViewAdmin = !permittedAdminLinks.isEmpty();
        boolean canRebuildIndex = SmartSearchPermissionHelper.canRebuildIndex(jenkins);
        boolean includeAdmin = canViewAdmin && (query.getScope() == Scope.ALL || query.getScope() == Scope.ADMIN);
        if (includeAdmin && query.getRepoFilter() == null && query.getLabelFilter() == null && query.getStatusFilter() == null) {
            for (AdminLinkEntry link : permittedAdminLinks) {
                int score = scoreAdminLink(link, query);
                if (score > 0) {
                    matchedAdmin.add(new ScoredResult<>(link, score));
                }
            }
        }

        matchedJobs.sort(Comparator.<ScoredResult<JobMatch>>comparingInt(r -> r.score)
                .reversed()
                .thenComparing(r -> r.item.entry.getFullName(), String.CASE_INSENSITIVE_ORDER));
        matchedRepos.sort(Comparator.<ScoredResult<RepoGroupMatch>>comparingInt(r -> r.score)
                .reversed()
                .thenComparing(r -> r.item.repo.getSlug(), String.CASE_INSENSITIVE_ORDER));
        matchedAgents.sort(Comparator.<ScoredResult<AgentSearchEntry>>comparingInt(r -> r.score)
                .reversed()
                .thenComparing(r -> r.item.getDisplayName(), String.CASE_INSENSITIVE_ORDER));
        matchedAdmin.sort(Comparator.<ScoredResult<AdminLinkEntry>>comparingInt(r -> r.score)
                .reversed()
                .thenComparing(r -> r.item.getTitle(), String.CASE_INSENSITIVE_ORDER));

        // 5. Direct Build Number & Sub-Page Jump Resolution (e.g. "python-plugin #16 console")
        Integer requestedBuild = query.getBuildNumber();
        if (requestedBuild != null && !matchedJobs.isEmpty()) {
            int maxJobsToInspect = Math.min(3, matchedJobs.size());
            for (int i = 0; i < maxJobsToInspect; i++) {
                JobSearchEntry jobEntry = matchedJobs.get(i).item.entry;
                Item live = jenkins.getItemByFullName(jobEntry.getFullName());
                if (live instanceof Job<?, ?>) {
                    Run<?, ?> run = ((Job<?, ?>) live).getBuildByNumber(requestedBuild);
                    if (run != null && run.hasPermission(Item.READ)) {
                        Result runResult = run.getResult();
                        String status = run.isBuilding()
                                ? "RUNNING"
                                : (runResult != null ? runResult.toString() : "UNKNOWN");
                        String runUrl = run.getUrl();
                        SmartSearchQuery.SubTarget sub = query.getSubTarget();
                        if (sub == SmartSearchQuery.SubTarget.CONSOLE) {
                            buildJumps.add(new BuildJumpMatch(
                                    jobEntry.getDisplayName() + " #" + requestedBuild + " Console",
                                    jobEntry.getFullName(),
                                    requestedBuild,
                                    status,
                                    "CONSOLE",
                                    runUrl + "console"));
                        } else if (sub == SmartSearchQuery.SubTarget.CHANGES) {
                            buildJumps.add(new BuildJumpMatch(
                                    jobEntry.getDisplayName() + " #" + requestedBuild + " Changes",
                                    jobEntry.getFullName(),
                                    requestedBuild,
                                    status,
                                    "CHANGES",
                                    runUrl + "changes"));
                        } else if (sub == SmartSearchQuery.SubTarget.ARTIFACTS) {
                            buildJumps.add(new BuildJumpMatch(
                                    jobEntry.getDisplayName() + " #" + requestedBuild + " Artifacts",
                                    jobEntry.getFullName(),
                                    requestedBuild,
                                    status,
                                    "ARTIFACTS",
                                    runUrl + "artifact/"));
                        } else {
                            buildJumps.add(new BuildJumpMatch(
                                    jobEntry.getDisplayName() + " #" + requestedBuild,
                                    jobEntry.getFullName(),
                                    requestedBuild,
                                    status,
                                    "BUILD",
                                    runUrl));
                            buildJumps.add(new BuildJumpMatch(
                                    jobEntry.getDisplayName() + " #" + requestedBuild + " Console Output",
                                    jobEntry.getFullName(),
                                    requestedBuild,
                                    status,
                                    "CONSOLE",
                                    runUrl + "console"));
                        }
                    }
                }
            }
        }

        return new SearchResponse(
                query,
                buildJumps,
                slice(matchedJobs, jobLimit),
                matchedJobs.size(),
                slice(matchedRepos, repoLimit),
                matchedRepos.size(),
                slice(matchedAgents, agentLimit),
                matchedAgents.size(),
                slice(matchedAdmin, adminLimit),
                matchedAdmin.size(),
                totalReadableJobs,
                allDistinctReadableRepos.size(),
                allAgents.size(),
                onlineAgentCount,
                totalFailingJobs,
                canViewAgents,
                canViewAdmin,
                canRebuildIndex,
                lastRebuildDurationMs.get(),
                lastIndexedTimestampMs.get());
    }

    private int scoreJob(
            @NonNull JobSearchEntry entry,
            @NonNull SmartSearchQuery query,
            boolean deNoiseBranches,
            @NonNull Jenkins jenkins,
            boolean isFullAdmin) {
        String credFilter = query.getCredentialFilter();
        if (credFilter != null) {
            // Credential ID audit is strictly restricted to Jenkins Administrators
            if (!isFullAdmin) {
                return 0;
            }
            int bestCred = 0;
            for (String cid : entry.getCredentialIds()) {
                bestCred = Math.max(bestCred, SmartSearchScorer.scoreSingleToken(cid, credFilter));
            }
            if (bestCred <= 0) {
                return 0;
            }
            if (query.getTerms().isEmpty()) {
                return applyBranchAdjustment(bestCred, entry, deNoiseBranches);
            }
        }
        String statusFilter = query.getStatusFilter();
        if (statusFilter != null && !matchesJobStatus(entry.getStatus(), statusFilter)) {
            return 0;
        }
        String visibleBuiltOn = SmartSearchPermissionHelper.canViewAgentByName(jenkins, entry.getLastBuiltOn())
                ? entry.getLastBuiltOn()
                : null;
        String labelFilter = query.getLabelFilter();
        if (labelFilter != null) {
            String assigned = entry.getAssignedLabel();
            int labelScore = Math.max(
                    SmartSearchScorer.scoreSingleToken(assigned, labelFilter),
                    SmartSearchScorer.scoreSingleToken(visibleBuiltOn, labelFilter));
            if (labelScore <= 0) {
                return 0;
            }
        }
        String repoFilter = query.getRepoFilter();
        if (repoFilter != null) {
            int bestRepo = 0;
            for (RepoRef r : entry.getRepos()) {
                bestRepo = Math.max(bestRepo, SmartSearchScorer.scoreSingleToken(r.getRepoName(), repoFilter));
                bestRepo = Math.max(bestRepo, SmartSearchScorer.scoreSingleToken(r.getSlug(), repoFilter));
                bestRepo = Math.max(bestRepo, SmartSearchScorer.scoreSingleToken(r.getHost(), repoFilter));
            }
            if (bestRepo <= 0) {
                return 0;
            }
            if (query.getTerms().isEmpty()) {
                return applyBranchAdjustment(bestRepo, entry, deNoiseBranches);
            }
        } else if (query.getScope() == Scope.REPOS && entry.getRepos().isEmpty()) {
            return 0;
        }

        if (query.getTerms().isEmpty()) {
            // Scoped filter-only query (e.g. "job: status:failed" or "repo:")
            return applyBranchAdjustment(500, entry, deNoiseBranches);
        }

        List<WeightedField> fields = new ArrayList<>();
        if (query.getScope() != Scope.REPOS) {
            fields.add(new WeightedField(entry.getName(), 1.05));
            fields.add(new WeightedField(entry.getDisplayName(), 1.05));
            fields.add(new WeightedField(entry.getFullName(), 0.95));
            fields.add(new WeightedField(entry.getFullDisplayName(), 0.90));
            fields.add(new WeightedField(entry.getAssignedLabel(), 0.70));
            fields.add(new WeightedField(visibleBuiltOn, 0.65));
        }
        for (RepoRef r : entry.getRepos()) {
            double weight = query.getScope() == Scope.REPOS ? 1.05 : 0.92;
            fields.add(new WeightedField(r.getRepoName(), weight));
            fields.add(new WeightedField(r.getSlug(), weight * 0.96));
            fields.add(new WeightedField(r.getHost(), 0.65));
        }
        if (isFullAdmin) {
            for (String cid : entry.getCredentialIds()) {
                fields.add(new WeightedField(cid, 0.82));
            }
        }

        int base = SmartSearchScorer.scoreMultiField(fields, query.getTerms());
        if (base <= 0) {
            return 0;
        }
        return applyBranchAdjustment(base, entry, deNoiseBranches);
    }

    private int applyBranchAdjustment(int score, @NonNull JobSearchEntry entry, boolean deNoiseBranches) {
        if (!deNoiseBranches) {
            return score;
        }
        if ("FOLDER".equals(entry.getKind()) || "MULTIBRANCH".equals(entry.getKind())) {
            return score + 35;
        }
        if (entry.isBranchJob() && !entry.isPrimaryBranch()) {
            return Math.max(10, score - 110);
        }
        return score;
    }

    private boolean matchesJobStatus(@NonNull String jobStatus, @NonNull String filter) {
        if (jobStatus.equalsIgnoreCase(filter)) {
            return true;
        }
        return "FAILURE".equals(filter) && "UNSTABLE".equals(jobStatus);
    }

    @CheckForNull
    private String findBestMatchingCredentialId(@NonNull JobSearchEntry entry, @NonNull SmartSearchQuery query) {
        if (entry.getCredentialIds().isEmpty()) {
            return null;
        }
        String credFilter = query.getCredentialFilter();
        if (credFilter != null) {
            for (String cid : entry.getCredentialIds()) {
                if (SmartSearchScorer.scoreSingleToken(cid, credFilter) > 0) {
                    return cid;
                }
            }
        }
        for (String term : query.getTerms()) {
            for (String cid : entry.getCredentialIds()) {
                if (SmartSearchScorer.scoreSingleToken(cid, term) >= 560) {
                    return cid;
                }
            }
        }
        return null;
    }

    @CheckForNull
    private String findBestMatchingRepoSlug(@NonNull JobSearchEntry entry, @NonNull SmartSearchQuery query) {
        if (entry.getRepos().isEmpty()) {
            return null;
        }
        String repoFilter = query.getRepoFilter();
        if (repoFilter != null) {
            for (RepoRef r : entry.getRepos()) {
                if (SmartSearchScorer.scoreSingleToken(r.getSlug(), repoFilter) > 0
                        || SmartSearchScorer.scoreSingleToken(r.getRepoName(), repoFilter) > 0) {
                    return r.getSlug();
                }
            }
        }
        for (String term : query.getTerms()) {
            for (RepoRef r : entry.getRepos()) {
                if (SmartSearchScorer.scoreSingleToken(r.getRepoName(), term) >= 560
                        || SmartSearchScorer.scoreSingleToken(r.getSlug(), term) >= 560) {
                    return r.getSlug();
                }
            }
        }
        return entry.getRepos().get(0).getSlug();
    }

    private int scoreRepoGroup(@NonNull RepoAccumulator acc, @NonNull SmartSearchQuery query) {
        if (query.getLabelFilter() != null) {
            return 0;
        }
        String statusFilter = query.getStatusFilter();
        if (statusFilter != null) {
            boolean anyStatusMatch = false;
            for (JobSearchEntry j : acc.jobs) {
                if (matchesJobStatus(j.getStatus(), statusFilter)) {
                    anyStatusMatch = true;
                    break;
                }
            }
            if (!anyStatusMatch) {
                return 0;
            }
        }
        RepoRef r = acc.repo;
        String repoFilter = query.getRepoFilter();
        if (repoFilter != null) {
            int s = Math.max(
                    SmartSearchScorer.scoreSingleToken(r.getRepoName(), repoFilter),
                    SmartSearchScorer.scoreSingleToken(r.getSlug(), repoFilter));
            s = Math.max(s, SmartSearchScorer.scoreSingleToken(r.getHost(), repoFilter));
            if (s <= 0) {
                return 0;
            }
            if (query.getTerms().isEmpty()) {
                return s;
            }
        }
        if (query.getTerms().isEmpty()) {
            return query.getScope() == Scope.REPOS ? 600 : 0;
        }
        List<WeightedField> fields = List.of(
                new WeightedField(r.getRepoName(), 1.05),
                new WeightedField(r.getSlug(), 1.00),
                new WeightedField(r.getHost(), 0.70));
        return SmartSearchScorer.scoreMultiField(fields, query.getTerms());
    }

    private int scoreAgent(@NonNull AgentSearchEntry agent, @NonNull SmartSearchQuery query) {
        if (query.getRepoFilter() != null) {
            return 0;
        }
        String sf = query.getStatusFilter();
        if (sf != null) {
            if ("ONLINE".equals(sf) && (!agent.isOnline() || agent.isTemporarilyOffline())) {
                return 0;
            } else if ("OFFLINE".equals(sf) && (agent.isOnline() && !agent.isTemporarilyOffline())) {
                return 0;
            } else if ("BUSY".equals(sf) && agent.getBusyExecutors() <= 0) {
                return 0;
            } else if (!"ONLINE".equals(sf) && !"OFFLINE".equals(sf) && !"BUSY".equals(sf)
                    && !agent.getStatus().equalsIgnoreCase(sf)) {
                return 0;
            }
        }
        String labelFilter = query.getLabelFilter();
        if (labelFilter != null) {
            int bestLabel = 0;
            for (String lbl : agent.getLabels()) {
                bestLabel = Math.max(bestLabel, SmartSearchScorer.scoreSingleToken(lbl, labelFilter));
            }
            if (bestLabel <= 0) {
                return 0;
            }
            if (query.getTerms().isEmpty()) {
                return bestLabel;
            }
        }
        if (query.getTerms().isEmpty()) {
            return (query.getScope() == Scope.AGENTS || query.getStatusFilter() != null) ? 600 : 0;
        }

        List<WeightedField> fields = new ArrayList<>();
        fields.add(new WeightedField(agent.getName(), 1.05));
        fields.add(new WeightedField(agent.getDisplayName(), 1.05));
        fields.add(new WeightedField(agent.getStatus(), 0.75));
        fields.add(new WeightedField(agent.getOsDescription(), 0.80));
        fields.add(new WeightedField(agent.getDescription(), 0.75));
        if (agent.isCanConfigure()) {
            fields.add(new WeightedField(agent.getRemoteFs(), 0.65));
        }
        for (String lbl : agent.getLabels()) {
            fields.add(new WeightedField(lbl, 0.92));
        }
        return SmartSearchScorer.scoreMultiField(fields, query.getTerms());
    }

    private int scoreAdminLink(@NonNull AdminLinkEntry link, @NonNull SmartSearchQuery query) {
        if (query.getTerms().isEmpty()) {
            return query.getScope() == Scope.ADMIN ? 600 : 0;
        }
        List<WeightedField> fields = List.of(
                new WeightedField(link.getTitle(), 1.0),
                new WeightedField(link.getCategory(), 0.80),
                new WeightedField(link.getDescription(), 0.65));
        int raw = SmartSearchScorer.scoreMultiField(fields, query.getTerms());
        // Keep admin links slightly below exact job/agent matches in unscoped ALL queries unless high match
        if (query.getScope() == Scope.ALL && raw < 650) {
            return 0;
        }
        return raw;
    }

    @NonNull
    private List<AgentSearchEntry> collectLiveAgents(@NonNull Jenkins jenkins) {
        List<AgentSearchEntry> list = new ArrayList<>();

        for (Computer c : jenkins.getComputers()) {
            if (!SmartSearchPermissionHelper.canViewAgent(jenkins, c)) {
                continue;
            }
            boolean builtIn = c instanceof Jenkins.MasterComputer || c.getName().isEmpty();
            String rawName = builtIn ? "(built-in)" : c.getName();
            String displayName = c.getDisplayName();
            String url = builtIn ? "computer/(built-in)/" : c.getUrl();

            boolean online = c.isOnline();
            boolean tempOffline = c.isTemporarilyOffline();
            int busy = c.countBusy();
            int total = c.getNumExecutors();

            String status;
            String detail;
            if (tempOffline) {
                status = "TEMPORARILY_OFFLINE";
                String reason = c.getOfflineCauseReason();
                detail = !reason.isBlank() ? "Temp offline: " + reason : "Temporarily offline";
            } else if (online) {
                status = busy > 0 ? "BUSY" : "ONLINE";
                detail = total > 0 ? (busy + "/" + total + " executors busy") : "Orchestrator (0 executors)";
            } else if (c.isConnecting()) {
                status = "CONNECTING";
                detail = "Connecting...";
            } else {
                status = "OFFLINE";
                String reason = c.getOfflineCauseReason();
                detail = !reason.isBlank() ? reason : "Disconnected";
            }

            Node node = c.getNode();
            List<String> labels = new ArrayList<>();
            String description = null;
            String remoteFs = null;
            if (node != null) {
                description = node.getNodeDescription();
                Set<LabelAtom> atoms = node.getAssignedLabels();
                if (atoms != null) {
                    for (LabelAtom atom : atoms) {
                        String lbl = atom.getName();
                        if (!lbl.isBlank() && !lbl.equalsIgnoreCase(rawName)) {
                            labels.add(lbl);
                        }
                    }
                }
                if (node instanceof hudson.model.Slave) {
                    remoteFs = ((hudson.model.Slave) node).getRemoteFS();
                }
            }

            boolean canConfigure = SmartSearchPermissionHelper.canConfigureOrViewAgent(jenkins, c);
            boolean canViewLog = SmartSearchPermissionHelper.canViewAgentLog(jenkins, c, builtIn);
            String osDesc = cachedAgentOs.get(rawName);
            if (osDesc == null) {
                osDesc = inferOsFromLabelsOrPath(labels, remoteFs);
            }

            list.add(new AgentSearchEntry(
                    rawName,
                    displayName,
                    url,
                    status,
                    detail,
                    online,
                    tempOffline,
                    builtIn,
                    busy,
                    total,
                    description,
                    osDesc,
                    canConfigure ? remoteFs : null,
                    labels,
                    canConfigure,
                    canViewLog));
        }
        return list;
    }

    @CheckForNull
    private static String inferOsFromLabelsOrPath(@NonNull List<String> labels, @CheckForNull String remoteFs) {
        for (String l : labels) {
            String lower = l.toLowerCase(Locale.ROOT);
            if (lower.contains("macos") || lower.contains("darwin") || lower.contains("mac-")) {
                return "macOS";
            }
            if (lower.contains("windows") || lower.equals("win")) {
                return "Windows";
            }
            if (lower.contains("linux") || lower.contains("ubuntu") || lower.contains("debian") || lower.contains("alpine")) {
                return "Linux";
            }
        }
        if (remoteFs != null) {
            if (remoteFs.matches("^[A-Za-z]:\\\\.*")) {
                return "Windows";
            }
            if (remoteFs.startsWith("/Users/")) {
                return "macOS";
            }
            if (remoteFs.startsWith("/")) {
                return "Linux / Unix";
            }
        }
        return null;
    }

    @NonNull
    private List<AdminLinkEntry> collectAdminLinks(@NonNull Jenkins jenkins) {
        List<AdminLinkEntry> links = new ArrayList<>();
        for (ManagementLink ml : ManagementLink.all()) {
            String urlName = ml.getUrlName();
            String displayName = ml.getDisplayName();
            if (urlName == null || urlName.isBlank() || displayName == null || displayName.isBlank()) {
                continue;
            }
            if (!SmartSearchPermissionHelper.canViewManagementLink(jenkins, ml)) {
                continue;
            }
            String fullUrl = urlName.startsWith("manage/") || urlName.startsWith("/") || urlName.startsWith("http")
                    ? (urlName.startsWith("/") ? urlName.substring(1) : urlName)
                    : "manage/" + urlName;
            if (!fullUrl.endsWith("/") && !fullUrl.contains("?") && !fullUrl.startsWith("http")) {
                fullUrl = fullUrl + "/";
            }
            String cat = ml.getCategory().name();
            links.add(new AdminLinkEntry(displayName, ml.getDescription(), cat, fullUrl));
        }
        return links;
    }

    @NonNull
    private JobSearchEntry toJobEntry(@NonNull Item item, boolean indexRepos) {
        String fullName = item.getFullName();
        String name = item.getName();
        String displayName = item.getDisplayName();
        String fullDisplayName = item.getFullDisplayName();
        int slash = fullName.lastIndexOf('/');
        String folderPath = slash > 0 ? fullName.substring(0, slash) : "";
        String url = item.getUrl();

        String kind = classifyItemKind(item);
        boolean branchJob = isMultibranchChild(item);
        boolean primaryBranch = branchJob && isPrimaryBranchName(name) || isPrimaryBranchName(displayName);

        String status = "CONTAINER";
        int lastBuildNumber = 0;
        long lastBuildTimestamp = 0L;
        String assignedLabel = null;
        String lastBuiltOn = null;

        if (item instanceof Job<?, ?>) {
            Job<?, ?> job = (Job<?, ?>) item;
            status = resolveJobStatus(job);
            Run<?, ?> lastBuild = job.getLastBuild();
            if (lastBuild != null) {
                lastBuildNumber = lastBuild.getNumber();
                lastBuildTimestamp = lastBuild.getTimeInMillis();
                if (lastBuild instanceof hudson.model.AbstractBuild<?, ?>) {
                    String builtOnStr = ((hudson.model.AbstractBuild<?, ?>) lastBuild).getBuiltOnStr();
                    lastBuiltOn = (builtOnStr == null || builtOnStr.isEmpty()) ? "(built-in)" : builtOnStr;
                }
            }
            if (job instanceof AbstractProject<?, ?>) {
                Label lbl = ((AbstractProject<?, ?>) job).getAssignedLabel();
                if (lbl != null) {
                    assignedLabel = lbl.getExpression();
                }
            }
        }

        List<RepoRef> repos = indexRepos ? ScmMetadataExtractor.extractForItem(item) : Collections.emptyList();
        List<String> credentialIds = ScmMetadataExtractor.extractCredentialIdsForItem(item);

        return new JobSearchEntry(
                fullName,
                name,
                displayName,
                fullDisplayName,
                folderPath,
                url,
                kind,
                status,
                branchJob,
                primaryBranch,
                lastBuildNumber,
                lastBuildTimestamp,
                assignedLabel,
                lastBuiltOn,
                repos,
                credentialIds);
    }

    @NonNull
    private static String classifyItemKind(@NonNull Item item) {
        String className = item.getClass().getName();
        if (className.contains("MultiBranch") || className.contains("OrganizationFolder")) {
            return "MULTIBRANCH";
        }
        if (item instanceof ItemGroup<?> && !(item instanceof Job<?, ?>)) {
            return "FOLDER";
        }
        if (className.contains("WorkflowJob")) {
            return "PIPELINE";
        }
        if (item instanceof AbstractProject<?, ?>) {
            return "FREESTYLE";
        }
        return "JOB";
    }

    private static boolean isMultibranchChild(@NonNull Item item) {
        ItemGroup<?> parent = item.getParent();
        if (parent == null) {
            return false;
        }
        String parentClass = parent.getClass().getName();
        return parentClass.contains("MultiBranch") || parentClass.contains("ComputedFolder");
    }

    private static boolean isPrimaryBranchName(@CheckForNull String name) {
        if (name == null) {
            return false;
        }
        String lower = name.trim().toLowerCase(Locale.ROOT);
        return "main".equals(lower)
                || "master".equals(lower)
                || "develop".equals(lower)
                || "trunk".equals(lower)
                || "production".equals(lower)
                || "prod".equals(lower);
    }

    @NonNull
    private static String resolveJobStatus(@NonNull Job<?, ?> job) {
        if (job instanceof ParameterizedJobMixIn.ParameterizedJob<?, ?>
                && ((ParameterizedJobMixIn.ParameterizedJob<?, ?>) job).isDisabled()) {
            return "DISABLED";
        }
        if (job.isBuilding()) {
            return "RUNNING";
        }
        Run<?, ?> last = job.getLastCompletedBuild();
        if (last == null) {
            return "NOT_BUILT";
        }
        Result result = last.getResult();
        if (result == null) {
            return "RUNNING";
        }
        if (result == Result.SUCCESS) {
            return "SUCCESS";
        }
        if (result == Result.UNSTABLE) {
            return "UNSTABLE";
        }
        if (result == Result.ABORTED) {
            return "ABORTED";
        }
        return "FAILURE";
    }

    private static <T> List<T> slice(@NonNull List<ScoredResult<T>> scored, int limit) {
        int count = limit <= 0 ? scored.size() : Math.min(limit, scored.size());
        List<T> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            out.add(scored.get(i).item);
        }
        return out;
    }

    private static final class ScoredResult<T> {
        final T item;
        final int score;

        ScoredResult(T item, int score) {
            this.item = item;
            this.score = score;
        }
    }

    private static final class RepoAccumulator {
        final RepoRef repo;
        final List<JobSearchEntry> jobs = new ArrayList<>();

        RepoAccumulator(RepoRef repo) {
            this.repo = repo;
        }

        void addJob(JobSearchEntry job) {
            jobs.add(job);
        }

        RepoGroupMatch toMatch() {
            return new RepoGroupMatch(repo, jobs);
        }
    }

    public static final class BuildJumpMatch {
        private final String label;
        private final String jobFullName;
        private final int buildNumber;
        private final String status;
        private final String kind;
        private final String url;

        public BuildJumpMatch(
                @NonNull String label,
                @NonNull String jobFullName,
                int buildNumber,
                @NonNull String status,
                @NonNull String kind,
                @NonNull String url) {
            this.label = label;
            this.jobFullName = jobFullName;
            this.buildNumber = buildNumber;
            this.status = status;
            this.kind = kind;
            this.url = url;
        }

        @NonNull
        public String getLabel() {
            return label;
        }

        @NonNull
        public String getJobFullName() {
            return jobFullName;
        }

        public int getBuildNumber() {
            return buildNumber;
        }

        @NonNull
        public String getStatus() {
            return status;
        }

        @NonNull
        public String getKind() {
            return kind;
        }

        @NonNull
        public String getUrl() {
            return url;
        }
    }

    public static final class JobMatch {
        private final JobSearchEntry entry;
        private final boolean canConfigure;
        private final boolean canBuild;
        private final boolean canViewConsole;
        private final String visibleLastBuiltOn;
        private final String matchedRepoSlug;
        private final String matchedCredentialId;
        private final List<String> visibleCredentialIds;

        public JobMatch(
                @NonNull JobSearchEntry entry,
                boolean canConfigure,
                boolean canBuild,
                boolean canViewConsole,
                @CheckForNull String visibleLastBuiltOn,
                @CheckForNull String matchedRepoSlug,
                @CheckForNull String matchedCredentialId,
                @NonNull List<String> visibleCredentialIds) {
            this.entry = entry;
            this.canConfigure = canConfigure;
            this.canBuild = canBuild;
            this.canViewConsole = canViewConsole;
            this.visibleLastBuiltOn = visibleLastBuiltOn;
            this.matchedRepoSlug = matchedRepoSlug;
            this.matchedCredentialId = matchedCredentialId;
            this.visibleCredentialIds = Collections.unmodifiableList(new ArrayList<>(visibleCredentialIds));
        }

        @NonNull
        public JobSearchEntry getEntry() {
            return entry;
        }

        public boolean isCanConfigure() {
            return canConfigure;
        }

        public boolean isCanBuild() {
            return canBuild;
        }

        public boolean isCanViewConsole() {
            return canViewConsole;
        }

        @CheckForNull
        public String getVisibleLastBuiltOn() {
            return visibleLastBuiltOn;
        }

        @CheckForNull
        public String getMatchedRepoSlug() {
            return matchedRepoSlug;
        }

        @CheckForNull
        public String getMatchedCredentialId() {
            return matchedCredentialId;
        }

        @NonNull
        public List<String> getVisibleCredentialIds() {
            return visibleCredentialIds;
        }
    }

    public static final class RepoGroupMatch {
        private final RepoRef repo;
        private final List<JobSearchEntry> jobs;

        public RepoGroupMatch(@NonNull RepoRef repo, @NonNull List<JobSearchEntry> jobs) {
            this.repo = repo;
            this.jobs = Collections.unmodifiableList(new ArrayList<>(jobs));
        }

        @NonNull
        public RepoRef getRepo() {
            return repo;
        }

        @NonNull
        public List<JobSearchEntry> getJobs() {
            return jobs;
        }
    }

    public static final class SearchResponse {
        private final SmartSearchQuery query;
        private final List<BuildJumpMatch> buildJumps;
        private final List<JobMatch> jobs;
        private final int totalMatchingJobs;
        private final List<RepoGroupMatch> repos;
        private final int totalMatchingRepos;
        private final List<AgentSearchEntry> agents;
        private final int totalMatchingAgents;
        private final List<AdminLinkEntry> adminLinks;
        private final int totalMatchingAdminLinks;
        private final int indexedJobCount;
        private final int indexedRepoCount;
        private final int totalAgentCount;
        private final int onlineAgentCount;
        private final int failingJobCount;
        private final boolean canViewAgents;
        private final boolean canViewAdmin;
        private final boolean canRebuildIndex;
        private final long lastRebuildDurationMs;
        private final long lastIndexedTimestampMs;

        public SearchResponse(
                @NonNull SmartSearchQuery query,
                @NonNull List<BuildJumpMatch> buildJumps,
                @NonNull List<JobMatch> jobs,
                int totalMatchingJobs,
                @NonNull List<RepoGroupMatch> repos,
                int totalMatchingRepos,
                @NonNull List<AgentSearchEntry> agents,
                int totalMatchingAgents,
                @NonNull List<AdminLinkEntry> adminLinks,
                int totalMatchingAdminLinks,
                int indexedJobCount,
                int indexedRepoCount,
                int totalAgentCount,
                int onlineAgentCount,
                int failingJobCount,
                boolean canViewAgents,
                boolean canViewAdmin,
                boolean canRebuildIndex,
                long lastRebuildDurationMs,
                long lastIndexedTimestampMs) {
            this.query = query;
            this.buildJumps = Collections.unmodifiableList(new ArrayList<>(buildJumps));
            this.jobs = Collections.unmodifiableList(new ArrayList<>(jobs));
            this.totalMatchingJobs = totalMatchingJobs;
            this.repos = Collections.unmodifiableList(new ArrayList<>(repos));
            this.totalMatchingRepos = totalMatchingRepos;
            this.agents = Collections.unmodifiableList(new ArrayList<>(agents));
            this.totalMatchingAgents = totalMatchingAgents;
            this.adminLinks = Collections.unmodifiableList(new ArrayList<>(adminLinks));
            this.totalMatchingAdminLinks = totalMatchingAdminLinks;
            this.indexedJobCount = indexedJobCount;
            this.indexedRepoCount = indexedRepoCount;
            this.totalAgentCount = totalAgentCount;
            this.onlineAgentCount = onlineAgentCount;
            this.failingJobCount = failingJobCount;
            this.canViewAgents = canViewAgents;
            this.canViewAdmin = canViewAdmin;
            this.canRebuildIndex = canRebuildIndex;
            this.lastRebuildDurationMs = lastRebuildDurationMs;
            this.lastIndexedTimestampMs = lastIndexedTimestampMs;
        }

        @NonNull
        public SmartSearchQuery getQuery() {
            return query;
        }

        @NonNull
        public List<BuildJumpMatch> getBuildJumps() {
            return buildJumps;
        }

        @NonNull
        public List<JobMatch> getJobs() {
            return jobs;
        }

        public int getTotalMatchingJobs() {
            return totalMatchingJobs;
        }

        @NonNull
        public List<RepoGroupMatch> getRepos() {
            return repos;
        }

        public int getTotalMatchingRepos() {
            return totalMatchingRepos;
        }

        @NonNull
        public List<AgentSearchEntry> getAgents() {
            return agents;
        }

        public int getTotalMatchingAgents() {
            return totalMatchingAgents;
        }

        @NonNull
        public List<AdminLinkEntry> getAdminLinks() {
            return adminLinks;
        }

        public int getTotalMatchingAdminLinks() {
            return totalMatchingAdminLinks;
        }

        public int getIndexedJobCount() {
            return indexedJobCount;
        }

        public int getIndexedRepoCount() {
            return indexedRepoCount;
        }

        public int getTotalAgentCount() {
            return totalAgentCount;
        }

        public int getOnlineAgentCount() {
            return onlineAgentCount;
        }

        public int getFailingJobCount() {
            return failingJobCount;
        }

        public boolean isCanViewAgents() {
            return canViewAgents;
        }

        public boolean isCanViewAdmin() {
            return canViewAdmin;
        }

        public boolean isCanRebuildIndex() {
            return canRebuildIndex;
        }

        public long getLastRebuildDurationMs() {
            return lastRebuildDurationMs;
        }

        public long getLastIndexedTimestampMs() {
            return lastIndexedTimestampMs;
        }
    }
}
