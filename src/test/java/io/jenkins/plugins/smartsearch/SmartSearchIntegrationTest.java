package io.jenkins.plugins.smartsearch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cloudbees.hudson.plugins.folder.Folder;
import hudson.model.FreeStyleProject;
import hudson.model.Label;
import hudson.plugins.git.GitSCM;
import hudson.plugins.git.UserRemoteConfig;
import hudson.slaves.DumbSlave;
import hudson.slaves.OfflineCause;
import io.jenkins.plugins.smartsearch.engine.SmartSearchIndexService;
import io.jenkins.plugins.smartsearch.engine.SmartSearchIndexService.SearchResponse;
import java.net.URL;
import java.util.Collections;
import net.sf.json.JSONObject;
import org.htmlunit.HttpMethod;
import org.htmlunit.WebRequest;
import org.htmlunit.WebResponse;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class SmartSearchIntegrationTest {

    @Test
    void testJobRepoAndAgentSearchEndToEnd(JenkinsRule j) throws Exception {
        // 1. Create folder + Freestyle job whose name differs completely from its Git repository
        Folder platformFolder = j.jenkins.createProject(Folder.class, "platform-team");
        FreeStyleProject deployJob = platformFolder.createProject(FreeStyleProject.class, "nightly-staging-deploy");
        deployJob.setScm(new GitSCM(
                Collections.singletonList(new UserRemoteConfig("https://github.com/acme/billing-service.git", null, null, null)),
                Collections.emptyList(),
                null,
                null,
                Collections.emptyList()));
        deployJob.setAssignedLabel(Label.get("linux-docker"));
        deployJob.save();

        // 2. Create Pipeline job with inline GitHub checkout URL AND a null-default StringParameterDefinition
        WorkflowJob pipelineJob = j.jenkins.createProject(WorkflowJob.class, "audit-sync-pipeline");
        pipelineJob.addProperty(new hudson.model.ParametersDefinitionProperty(
                new hudson.model.StringParameterDefinition("OPTIONAL_TAG", (String) null)));
        pipelineJob.setDefinition(new CpsFlowDefinition(
                "node { sh 'git clone https://github.com/acme/inventory-ledger.git' }", true));
        pipelineJob.save();

        // 3. Create online & offline build agents with distinct labels
        DumbSlave builderAgent = j.createOnlineSlave(Label.get("linux-docker builder maven"));
        DumbSlave macOfflineAgent = j.createSlave("mac-arm64-runner", "macos darwin arm64", null);
        assertNotNull(macOfflineAgent.toComputer());
        macOfflineAgent.toComputer().setTemporarilyOffline(true, new OfflineCause.ByCLI("Maintenance window"));

        // Rebuild index to guarantee deterministic snapshot
        SmartSearchIndexService service = SmartSearchIndexService.get();
        service.rebuildIndex();

        // Verify searching by SCM repo name finds the differently-named Freestyle job!
        SearchResponse byRepoImplicit = service.executeSearch("billing-service", 10, 10, 10, 10);
        assertEquals(1, byRepoImplicit.getTotalMatchingJobs());
        assertEquals("platform-team/nightly-staging-deploy", byRepoImplicit.getJobs().get(0).getEntry().getFullName());
        assertEquals("acme/billing-service", byRepoImplicit.getJobs().get(0).getMatchedRepoSlug());

        // Verify explicit repo: scope finds inline Pipeline script repo too
        SearchResponse byRepoExplicit = service.executeSearch("repo:inventory-ledger", 10, 10, 10, 10);
        assertEquals(1, byRepoExplicit.getTotalMatchingJobs());
        assertEquals("audit-sync-pipeline", byRepoExplicit.getJobs().get(0).getEntry().getFullName());
        assertEquals(1, byRepoExplicit.getTotalMatchingRepos());

        // Verify agent search by label & offline status
        SearchResponse byLabel = service.executeSearch("label:builder", 10, 10, 10, 10);
        assertEquals(1, byLabel.getTotalMatchingAgents());
        assertEquals(builderAgent.getNodeName(), byLabel.getAgents().get(0).getName());

        SearchResponse offlineAgents = service.executeSearch("agent: status:offline", 10, 10, 10, 10);
        assertTrue(offlineAgents.getAgents().stream().anyMatch(a -> "mac-arm64-runner".equals(a.getName())));

        // Verify HTTP UI & JSON endpoints
        JenkinsRule.WebClient wc = j.createWebClient();
        String explorerHtml = wc.goTo("smart-search").getWebResponse().getContentAsString();
        assertTrue(explorerHtml.contains("id=\"smart-search-explorer-root\""));

        WebRequest suggestReq = new WebRequest(
                new URL(j.getURL() + "smart-search/suggest?q=repo:acme"), HttpMethod.GET);
        suggestReq.setAdditionalHeader("Accept", "application/json");
        WebResponse suggestResp = wc.loadWebResponse(suggestReq);
        assertEquals(200, suggestResp.getStatusCode());

        JSONObject root = JSONObject.fromObject(suggestResp.getContentAsString());
        JSONObject data = root.has("data") ? root.getJSONObject("data") : root;
        assertEquals(2, data.getJSONObject("counts").getInt("matchingJobs"));
        assertFalse(data.getJSONArray("repos").isEmpty());

        // Verify CSV export endpoint
        WebResponse csvResp = wc.goTo("smart-search/exportCsv?q=repo:acme", "text/csv").getWebResponse();
        assertEquals(200, csvResp.getStatusCode());
        assertTrue(csvResp.getContentAsString().contains("acme/billing-service"));

        // Verify live pulse endpoint returns running, queued, and favorites arrays
        WebRequest pulseReq = new WebRequest(new URL(j.getURL() + "smart-search/pulse"), HttpMethod.GET);
        pulseReq.setAdditionalHeader("Accept", "application/json");
        WebResponse pulseResp = wc.loadWebResponse(pulseReq);
        assertEquals(200, pulseResp.getStatusCode());
        JSONObject pulseRoot = JSONObject.fromObject(pulseResp.getContentAsString());
        JSONObject pulseData = pulseRoot.has("data") ? pulseRoot.getJSONObject("data") : pulseRoot;
        assertTrue(pulseData.has("running"));
        assertTrue(pulseData.has("queued"));
        assertTrue(pulseData.has("favorites"));

        // Run a fast local Freestyle build and verify direct "#1 console" jump resolution
        FreeStyleProject buildJumpJob = j.createFreeStyleProject("release-packager");
        j.buildAndAssertSuccess(buildJumpJob);
        service.rebuildIndex();
        SearchResponse buildJumpRes = service.executeSearch("release-packager #1 console", 10, 10, 10, 10);
        assertEquals(1, buildJumpRes.getBuildJumps().size());
        assertTrue(buildJumpRes.getBuildJumps().get(0).getUrl().endsWith("/1/console"));
    }

    @Test
    void testPerUserSearchPreferenceInPreferencesPageAndApi(JenkinsRule j) throws Exception {
        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());
        JenkinsRule.WebClient aliceWc = j.createWebClient().login("alice");
        JenkinsRule.WebClient bobWc = j.createWebClient().login("bob");

        // 1. Verify User -> Preferences page renders Smart Search mode selector
        String prefsHtml = aliceWc.goTo("user/alice/preferences").getWebResponse().getContentAsString();
        assertTrue(prefsHtml.contains("Classic Jenkins Search"), "User Preferences page should list Classic Jenkins Search option");
        assertTrue(prefsHtml.contains("Smart Search Command Palette"), "User Preferences page should list Smart Search option");

        // 2. Default should enhance palette
        String defaultDashboard = aliceWc.goTo("").getWebResponse().getContentAsString();
        assertTrue(defaultDashboard.contains("data-enhance-palette=\"true\""));

        // 3. Flip Alice to CLASSIC via API; verify Alice gets Classic while Bob stays on Smart Search
        WebRequest setClassic = new WebRequest(
                new URL(j.getURL() + "smart-search/setUserMode?mode=CLASSIC"), HttpMethod.POST);
        aliceWc.addCrumb(setClassic);
        assertEquals(200, aliceWc.loadWebResponse(setClassic).getStatusCode());

        String aliceClassicDashboard = aliceWc.goTo("").getWebResponse().getContentAsString();
        assertTrue(aliceClassicDashboard.contains("data-enhance-palette=\"false\""));
        assertTrue(aliceClassicDashboard.contains("data-user-search-mode=\"CLASSIC\""));

        String bobDashboard = bobWc.goTo("").getWebResponse().getContentAsString();
        assertTrue(bobDashboard.contains("data-enhance-palette=\"true\""));

        // 4. Flip Alice back to SMART
        WebRequest setSmart = new WebRequest(
                new URL(j.getURL() + "smart-search/setUserMode?mode=SMART"), HttpMethod.POST);
        aliceWc.addCrumb(setSmart);
        assertEquals(200, aliceWc.loadWebResponse(setSmart).getStatusCode());

        String aliceSmartDashboard = aliceWc.goTo("").getWebResponse().getContentAsString();
        assertTrue(aliceSmartDashboard.contains("data-enhance-palette=\"true\""));
        assertTrue(aliceSmartDashboard.contains("data-user-search-mode=\"SMART\""));
    }
}
