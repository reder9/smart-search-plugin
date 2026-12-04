package io.jenkins.plugins.smartsearch.api;

import edu.umd.cs.findbugs.annotations.NonNull;
import io.jenkins.plugins.smartsearch.engine.SmartSearchIndexService.BuildJumpMatch;
import io.jenkins.plugins.smartsearch.engine.SmartSearchIndexService.JobMatch;
import io.jenkins.plugins.smartsearch.engine.SmartSearchIndexService.RepoGroupMatch;
import io.jenkins.plugins.smartsearch.engine.SmartSearchIndexService.SearchResponse;
import io.jenkins.plugins.smartsearch.model.AdminLinkEntry;
import io.jenkins.plugins.smartsearch.model.AgentSearchEntry;
import io.jenkins.plugins.smartsearch.model.JobSearchEntry;
import io.jenkins.plugins.smartsearch.model.RepoRef;
import net.sf.json.JSONArray;
import net.sf.json.JSONObject;

/**
 * Serializes {@link SearchResponse} objects into Stapler-compatible JSON payloads.
 */
public final class SmartSearchJsonSerializer {

    private SmartSearchJsonSerializer() {}

    @NonNull
    public static JSONObject serialize(@NonNull SearchResponse res) {
        JSONObject root = new JSONObject();
        root.put("rawQuery", res.getQuery().getRawQuery());
        root.put("scope", res.getQuery().getScope().name());
        root.put("repoFilter", res.getQuery().getRepoFilter());
        root.put("labelFilter", res.getQuery().getLabelFilter());
        root.put("statusFilter", res.getQuery().getStatusFilter());
        root.put("credentialFilter", res.getQuery().getCredentialFilter());
        root.put("subTarget", res.getQuery().getSubTarget().name());

        JSONArray termsArr = new JSONArray();
        termsArr.addAll(res.getQuery().getTerms());
        root.put("terms", termsArr);

        JSONObject counts = new JSONObject();
        counts.put("matchingJobs", res.getTotalMatchingJobs());
        counts.put("matchingRepos", res.getTotalMatchingRepos());
        counts.put("matchingAgents", res.getTotalMatchingAgents());
        counts.put("matchingAdminLinks", res.getTotalMatchingAdminLinks());
        counts.put("indexedJobs", res.getIndexedJobCount());
        counts.put("indexedRepos", res.getIndexedRepoCount());
        counts.put("totalAgents", res.getTotalAgentCount());
        counts.put("onlineAgents", res.getOnlineAgentCount());
        counts.put("failingJobs", res.getFailingJobCount());
        root.put("counts", counts);

        JSONObject meta = new JSONObject();
        meta.put("canViewAgents", res.isCanViewAgents());
        meta.put("canViewAdmin", res.isCanViewAdmin());
        meta.put("canRebuildIndex", res.isCanRebuildIndex());
        meta.put("isAdmin", res.isCanViewAdmin());
        meta.put("lastRebuildDurationMs", res.getLastRebuildDurationMs());
        meta.put("lastIndexedTimestampMs", res.getLastIndexedTimestampMs());
        root.put("meta", meta);

        JSONArray buildJumpsArr = new JSONArray();
        for (BuildJumpMatch bj : res.getBuildJumps()) {
            JSONObject bjObj = new JSONObject();
            bjObj.put("label", bj.getLabel());
            bjObj.put("jobFullName", bj.getJobFullName());
            bjObj.put("buildNumber", bj.getBuildNumber());
            bjObj.put("status", bj.getStatus());
            bjObj.put("kind", bj.getKind());
            bjObj.put("url", bj.getUrl());
            buildJumpsArr.add(bjObj);
        }
        root.put("buildJumps", buildJumpsArr);

        JSONArray jobsArr = new JSONArray();
        for (JobMatch jm : res.getJobs()) {
            jobsArr.add(serializeJobMatch(jm));
        }
        root.put("jobs", jobsArr);

        JSONArray reposArr = new JSONArray();
        for (RepoGroupMatch rg : res.getRepos()) {
            reposArr.add(serializeRepoGroup(rg));
        }
        root.put("repos", reposArr);

        JSONArray agentsArr = new JSONArray();
        for (AgentSearchEntry ag : res.getAgents()) {
            agentsArr.add(serializeAgent(ag));
        }
        root.put("agents", agentsArr);

        JSONArray adminArr = new JSONArray();
        for (AdminLinkEntry al : res.getAdminLinks()) {
            JSONObject obj = new JSONObject();
            obj.put("title", al.getTitle());
            obj.put("description", al.getDescription() != null ? al.getDescription() : "");
            obj.put("category", al.getCategory());
            obj.put("url", al.getUrl());
            adminArr.add(obj);
        }
        root.put("adminLinks", adminArr);

        return root;
    }

    @NonNull
    private static JSONObject serializeJobMatch(@NonNull JobMatch jm) {
        JobSearchEntry e = jm.getEntry();
        JSONObject obj = new JSONObject();
        obj.put("fullName", e.getFullName());
        obj.put("name", e.getName());
        obj.put("displayName", e.getDisplayName());
        obj.put("fullDisplayName", e.getFullDisplayName());
        obj.put("folderPath", e.getFolderPath());
        obj.put("url", e.getUrl());
        obj.put("kind", e.getKind());
        obj.put("status", e.getStatus());
        obj.put("branchJob", e.isBranchJob());
        obj.put("primaryBranch", e.isPrimaryBranch());
        obj.put("lastBuildNumber", e.getLastBuildNumber());
        obj.put("lastBuildTimestamp", e.getLastBuildTimestamp());
        obj.put("assignedLabel", e.getAssignedLabel() != null ? e.getAssignedLabel() : "");
        obj.put("lastBuiltOn", jm.getVisibleLastBuiltOn() != null ? jm.getVisibleLastBuiltOn() : "");
        obj.put("canConfigure", jm.isCanConfigure());
        obj.put("canBuild", jm.isCanBuild());
        obj.put("canViewConsole", jm.isCanViewConsole());
        obj.put("matchedRepoSlug", jm.getMatchedRepoSlug() != null ? jm.getMatchedRepoSlug() : "");
        obj.put("matchedCredentialId", jm.getMatchedCredentialId() != null ? jm.getMatchedCredentialId() : "");
        if (!jm.getVisibleCredentialIds().isEmpty()) {
            JSONArray creds = new JSONArray();
            creds.addAll(jm.getVisibleCredentialIds());
            obj.put("credentialIds", creds);
        }

        JSONArray repos = new JSONArray();
        for (RepoRef r : e.getRepos()) {
            repos.add(serializeRepoRef(r));
        }
        obj.put("repos", repos);
        return obj;
    }

    @NonNull
    private static JSONObject serializeRepoGroup(@NonNull RepoGroupMatch rg) {
        JSONObject obj = serializeRepoRef(rg.getRepo());
        obj.put("jobCount", rg.getJobs().size());
        JSONArray linkedJobs = new JSONArray();
        for (JobSearchEntry j : rg.getJobs()) {
            JSONObject jObj = new JSONObject();
            jObj.put("fullName", j.getFullName());
            jObj.put("displayName", j.getDisplayName());
            jObj.put("folderPath", j.getFolderPath());
            jObj.put("url", j.getUrl());
            jObj.put("kind", j.getKind());
            jObj.put("status", j.getStatus());
            jObj.put("lastBuildNumber", j.getLastBuildNumber());
            linkedJobs.add(jObj);
        }
        obj.put("jobs", linkedJobs);
        return obj;
    }

    @NonNull
    private static JSONObject serializeRepoRef(@NonNull RepoRef r) {
        JSONObject obj = new JSONObject();
        obj.put("rawUrl", r.getRawUrl());
        obj.put("slug", r.getSlug());
        obj.put("repoName", r.getRepoName());
        obj.put("host", r.getHost());
        obj.put("webUrl", r.getWebUrl() != null ? r.getWebUrl() : "");
        obj.put("sourceType", r.getSourceType());
        return obj;
    }

    @NonNull
    private static JSONObject serializeAgent(@NonNull AgentSearchEntry a) {
        JSONObject obj = new JSONObject();
        obj.put("name", a.getName());
        obj.put("displayName", a.getDisplayName());
        obj.put("url", a.getUrl());
        obj.put("status", a.getStatus());
        obj.put("statusDetail", a.getStatusDetail());
        obj.put("online", a.isOnline());
        obj.put("temporarilyOffline", a.isTemporarilyOffline());
        obj.put("builtIn", a.isBuiltIn());
        obj.put("busyExecutors", a.getBusyExecutors());
        obj.put("totalExecutors", a.getTotalExecutors());
        obj.put("description", a.getDescription() != null ? a.getDescription() : "");
        obj.put("osDescription", a.getOsDescription() != null ? a.getOsDescription() : "");
        obj.put("remoteFs", a.getRemoteFs() != null ? a.getRemoteFs() : "");
        obj.put("canConfigure", a.isCanConfigure());
        obj.put("canViewLog", a.isCanViewLog());

        JSONArray labels = new JSONArray();
        for (String l : a.getLabels()) {
            labels.add(l);
        }
        obj.put("labels", labels);
        return obj;
    }
}
