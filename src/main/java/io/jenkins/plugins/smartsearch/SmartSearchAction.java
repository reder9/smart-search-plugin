package io.jenkins.plugins.smartsearch;

import hudson.Extension;
import hudson.model.RootAction;
import hudson.model.User;
import hudson.util.HttpResponses;
import io.jenkins.plugins.smartsearch.api.SmartSearchJsonSerializer;
import io.jenkins.plugins.smartsearch.configuration.SmartSearchGlobalConfiguration;
import io.jenkins.plugins.smartsearch.configuration.SmartSearchUserProperty;
import io.jenkins.plugins.smartsearch.engine.SmartSearchIndexService;
import io.jenkins.plugins.smartsearch.engine.SmartSearchIndexService.JobMatch;
import io.jenkins.plugins.smartsearch.engine.SmartSearchIndexService.SearchResponse;
import io.jenkins.plugins.smartsearch.engine.SmartSearchPermissionHelper;
import io.jenkins.plugins.smartsearch.engine.SmartSearchPulseService;
import io.jenkins.plugins.smartsearch.model.JobSearchEntry;
import io.jenkins.plugins.smartsearch.model.RepoRef;
import jakarta.servlet.ServletException;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import jenkins.model.Jenkins;
import net.sf.json.JSONObject;
import org.kohsuke.stapler.HttpResponse;
import org.kohsuke.stapler.QueryParameter;
import org.kohsuke.stapler.StaplerRequest2;
import org.kohsuke.stapler.StaplerResponse2;
import org.kohsuke.stapler.interceptor.RequirePOST;
import org.kohsuke.stapler.verb.GET;

/**
 * Root action exposing the full-page Smart Search & Repository Explorer at {@code /smart-search}
 * as well as JSON endpoints consumed by the global {@code Ctrl+K} Command Palette.
 */
@Extension
public class SmartSearchAction implements RootAction {

    @Override
    public String getIconFileName() {
        if (!Jenkins.get().hasPermission(Jenkins.READ)) {
            return null;
        }
        return "symbol-compass-outline plugin-ionicons-api";
    }

    @Override
    public String getDisplayName() {
        return Messages.SmartSearch_DisplayName();
    }

    @Override
    public String getUrlName() {
        return "smart-search";
    }

    public boolean isCanViewAgents() {
        return SmartSearchPermissionHelper.canViewAnyAgent(Jenkins.get());
    }

    public boolean isCanViewAdmin() {
        return SmartSearchPermissionHelper.canViewAnyAdminLink(Jenkins.get());
    }

    public boolean isCanRebuildIndex() {
        return SmartSearchPermissionHelper.canRebuildIndex(Jenkins.get());
    }

    @GET
    public void doIndex(StaplerRequest2 req, StaplerResponse2 rsp) throws IOException, ServletException {
        Jenkins.get().checkPermission(Jenkins.READ);
        req.getView(this, "index.jelly").forward(req, rsp);
    }

    /**
     * Fast JSON query endpoint for both the quick Command Palette and the full-page Explorer.
     */
    @GET
    public HttpResponse doSuggest(
            @QueryParameter String q,
            @QueryParameter boolean full,
            @QueryParameter Integer limit) {
        Jenkins.get().checkPermission(Jenkins.READ);
        int cap;
        if (full) {
            cap = (limit != null && limit > 0) ? Math.min(limit, 500) : 250;
        } else {
            int configured = SmartSearchGlobalConfiguration.get().getMaxDropdownPerGroup();
            cap = (limit != null && limit > 0) ? Math.min(limit, 50) : configured;
        }

        SearchResponse response = SmartSearchIndexService.get().executeSearch(q, cap, cap, cap, cap);
        return HttpResponses.okJSON(SmartSearchJsonSerializer.serialize(response));
    }

    /**
     * Live operational pulse for the zero-query Command Palette (running builds, build queue, starred favorites).
     */
    @GET
    public HttpResponse doPulse() {
        Jenkins.get().checkPermission(Jenkins.READ);
        return HttpResponses.okJSON(SmartSearchPulseService.collectPulse(Jenkins.get()));
    }

    /**
     * Returns initial fleet/job/repository overview counts and lists for the full-page Explorer
     * and zero-query Command Palette pulse.
     */
    @GET
    public HttpResponse doOverview() {
        Jenkins.get().checkPermission(Jenkins.READ);
        SearchResponse allJobs = SmartSearchIndexService.get().executeSearch("job:", 250, 0, 0, 0);
        SearchResponse allRepos = SmartSearchIndexService.get().executeSearch("repo:", 0, 0, 250, 0);
        SearchResponse allAgents = SmartSearchIndexService.get().executeSearch("agent:", 0, 250, 0, 0);
        SearchResponse allAdmin = SmartSearchIndexService.get().executeSearch("manage:", 0, 0, 0, 100);

        JSONObject root = SmartSearchJsonSerializer.serialize(allJobs);
        JSONObject reposJson = SmartSearchJsonSerializer.serialize(allRepos);
        JSONObject agentsJson = SmartSearchJsonSerializer.serialize(allAgents);
        JSONObject adminJson = SmartSearchJsonSerializer.serialize(allAdmin);

        root.put("repos", reposJson.getJSONArray("repos"));
        root.put("agents", agentsJson.getJSONArray("agents"));
        root.put("adminLinks", adminJson.getJSONArray("adminLinks"));
        root.put("rawQuery", "");
        root.put("scope", "ALL");

        JSONObject counts = root.getJSONObject("counts");
        counts.put("matchingRepos", allRepos.getTotalMatchingRepos());
        counts.put("matchingAgents", allAgents.getTotalMatchingAgents());
        counts.put("matchingAdminLinks", allAdmin.getTotalMatchingAdminLinks());

        return HttpResponses.okJSON(root);
    }

    /**
     * Rebuilds the in-memory metadata & SCM index on demand (Administer or Manage only).
     */
    @RequirePOST
    public HttpResponse doRebuild() {
        Jenkins.get().checkAnyPermission(Jenkins.ADMINISTER, Jenkins.MANAGE);
        long durationMs = SmartSearchIndexService.get().rebuildIndex();
        SearchResponse snapshot = SmartSearchIndexService.get().executeSearch("job:", 1, 1, 1, 1);

        JSONObject result = new JSONObject();
        result.put("rebuilt", true);
        result.put("durationMs", durationMs);
        result.put("indexedJobs", snapshot.getIndexedJobCount());
        result.put("indexedRepos", snapshot.getIndexedRepoCount());
        result.put("totalAgents", snapshot.getTotalAgentCount());
        return HttpResponses.okJSON(result);
    }

    /**
     * Updates the current authenticated user's personal search preference (SMART, CLASSIC, or DEFAULT).
     */
    @RequirePOST
    public HttpResponse doSetUserMode(@QueryParameter String mode) throws IOException {
        Jenkins.get().checkPermission(Jenkins.READ);
        User current = User.current();
        if (current == null) {
            return HttpResponses.errorJSON("Sign in required to save personal search preferences.");
        }
        String normalized = SmartSearchUserProperty.normalizeMode(mode);
        current.addProperty(new SmartSearchUserProperty(normalized));
        current.save();

        JSONObject result = new JSONObject();
        result.put("saved", true);
        result.put("mode", normalized);
        result.put("effectiveSmart", SmartSearchUserProperty.isEffectiveSmartSearchEnabled());
        return HttpResponses.okJSON(result);
    }

    /**
     * Exports matching jobs and their SCM repository mappings as CSV for administrative audits.
     */
    @GET
    public void doExportCsv(@QueryParameter String q, StaplerResponse2 rsp) throws IOException {
        Jenkins.get().checkPermission(Jenkins.READ);
        String effectiveQuery = (q == null || q.isBlank()) ? "job:" : q;
        SearchResponse res = SmartSearchIndexService.get().executeSearch(effectiveQuery, 1000, 0, 0, 0);

        rsp.setContentType("text/csv; charset=UTF-8");
        rsp.setHeader("Content-Disposition", "attachment; filename=\"jenkins-smart-search-jobs.csv\"");

        try (PrintWriter writer = rsp.getWriter()) {
            writer.println("Full Name,Display Name,Kind,Status,Last Build,Repositories,Raw SCM URLs,Assigned Label,Last Built On");
            for (JobMatch jm : res.getJobs()) {
                JobSearchEntry e = jm.getEntry();
                List<String> slugs = new ArrayList<>();
                List<String> rawUrls = new ArrayList<>();
                for (RepoRef r : e.getRepos()) {
                    slugs.add(r.getSlug());
                    rawUrls.add(r.getRawUrl());
                }
                writer.println(String.join(
                        ",",
                        csvEscape(e.getFullName()),
                        csvEscape(e.getDisplayName()),
                        csvEscape(e.getKind()),
                        csvEscape(e.getStatus()),
                        csvEscape(e.getLastBuildNumber() > 0 ? ("#" + e.getLastBuildNumber()) : ""),
                        csvEscape(String.join("; ", slugs)),
                        csvEscape(String.join("; ", rawUrls)),
                        csvEscape(e.getAssignedLabel()),
                        csvEscape(jm.getVisibleLastBuiltOn())));
            }
        }
    }

    static String csvEscape(String val) {
        if (val == null || val.isEmpty()) {
            return "";
        }
        String safe = val;
        char first = safe.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            safe = "'" + safe;
        }
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }
}
