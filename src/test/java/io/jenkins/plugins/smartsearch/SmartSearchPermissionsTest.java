package io.jenkins.plugins.smartsearch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.cloudbees.hudson.plugins.folder.Folder;
import hudson.model.Computer;
import hudson.model.FreeStyleProject;
import hudson.model.Item;
import hudson.model.User;
import hudson.plugins.git.GitSCM;
import hudson.plugins.git.UserRemoteConfig;
import hudson.security.ACL;
import hudson.security.ACLContext;
import hudson.slaves.DumbSlave;
import io.jenkins.plugins.smartsearch.engine.SmartSearchIndexService;
import io.jenkins.plugins.smartsearch.engine.SmartSearchIndexService.SearchResponse;
import io.jenkins.plugins.smartsearch.model.RepoRef;
import java.net.URL;
import java.util.Collections;
import jenkins.model.Jenkins;
import org.htmlunit.FailingHttpStatusCodeException;
import org.htmlunit.HttpMethod;
import org.htmlunit.WebRequest;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.MockAuthorizationStrategy;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class SmartSearchPermissionsTest {

    @Test
    void testFineGrainedRbacAcrossJobsReposAgentsAndAdmin(JenkinsRule j) throws Exception {
        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());

        // Create two folders with distinct repositories (including an embedded credential token to test scrubbing)
        Folder alphaFolder = j.jenkins.createProject(Folder.class, "team-alpha");
        FreeStyleProject alphaJob = alphaFolder.createProject(FreeStyleProject.class, "alpha-service-ci");
        alphaJob.setScm(new GitSCM(
                Collections.singletonList(new UserRemoteConfig(
                        "https://oauth2:ghp_SecretLeakTest123@github.com/acme/alpha-service.git", null, null, "aws-prod-deploy-key")),
                Collections.emptyList(),
                null,
                null,
                Collections.emptyList()));
        alphaJob.save();

        Folder secretFolder = j.jenkins.createProject(Folder.class, "team-secret");
        FreeStyleProject secretJob = secretFolder.createProject(FreeStyleProject.class, "classified-payroll");
        secretJob.setScm(new GitSCM(
                Collections.singletonList(new UserRemoteConfig(
                        "https://github.com/acme/secret-payroll.git", null, null, null)),
                Collections.emptyList(),
                null,
                null,
                Collections.emptyList()));
        secretJob.save();

        // Create two distinct build agents
        DumbSlave linuxBuilder = j.createSlave("linux-builder", "linux docker", null);
        DumbSlave prodDeployer = j.createSlave("prod-deployer", "linux production", null);
        assertNotNull(linuxBuilder);
        assertNotNull(prodDeployer);

        // Configure 4 distinct RBAC personas (with per-Node ACL override for ops-bob)
        MockAuthorizationStrategy auth = new MockAuthorizationStrategy() {
            @Override
            public ACL getACL(hudson.model.Node node) {
                ACL base = super.getACL(node);
                if (node != null && "linux-builder".equals(node.getNodeName())) {
                    return ACL.lambda2((a, permission) -> {
                        if ("ops-bob".equals(a.getName()) && permission.equals(Computer.EXTENDED_READ)) {
                            return true;
                        }
                        return base.hasPermission2(a, permission);
                    });
                }
                return base;
            }
        };
        auth.grant(Jenkins.ADMINISTER).everywhere().to("admin");

        // dev-alice: can only read team-alpha; zero Computer or Admin permissions
        auth.grant(Jenkins.READ).everywhere().to("dev-alice");
        auth.grant(Item.READ, Item.BUILD).onItems(alphaFolder, alphaJob).to("dev-alice");

        // ops-bob: global READ + per-node EXTENDED_READ only on linux-builder
        auth.grant(Jenkins.READ).everywhere().to("ops-bob");

        // sysread-carol: read-only system viewer (SYSTEM_READ), not ADMINISTER
        auth.grant(Jenkins.READ, Jenkins.SYSTEM_READ).everywhere().to("sysread-carol");

        j.jenkins.setAuthorizationStrategy(auth);

        SmartSearchIndexService service = SmartSearchIndexService.get();
        service.rebuildIndex();

        // 1. Verify Developer Alice: sees only team-alpha, 0 secret repos, 0 agents, 0 admin links, scrubbed URLs
        User alice = User.getById("dev-alice", true);
        try (ACLContext ignored = ACL.as2(alice.impersonate2())) {
            SearchResponse res = service.executeSearch("", 50, 50, 50, 50);
            assertFalse(res.isCanViewAgents(), "Developer without Computer perms should not see agents");
            assertFalse(res.isCanViewAdmin(), "Developer should not see admin links");
            assertFalse(res.isCanRebuildIndex(), "Developer should not be able to rebuild index");
            assertEquals(0, res.getTotalAgentCount(), "Agent count should be 0 for unpermitted user");
            assertEquals(1, res.getIndexedRepoCount(), "Developer should only see repos from readable jobs");

            SearchResponse secretAttempt = service.executeSearch("repo:secret-payroll", 50, 50, 50, 50);
            assertEquals(0, secretAttempt.getTotalMatchingJobs(), "Secret job must not leak via repo search");
            assertEquals(0, secretAttempt.getTotalMatchingRepos(), "Secret repo must not leak");

            SearchResponse agentAttempt = service.executeSearch("agent:linux", 50, 50, 50, 50);
            assertEquals(0, agentAttempt.getTotalMatchingAgents(), "Agents must not leak via explicit agent: query");

            SearchResponse alphaRepoSearch = service.executeSearch("repo:alpha-service", 50, 50, 50, 50);
            assertEquals(1, alphaRepoSearch.getTotalMatchingJobs());
            assertFalse(alphaRepoSearch.getJobs().get(0).isCanConfigure(), "Developer lacks Item.CONFIGURE");
            RepoRef repo = alphaRepoSearch.getRepos().get(0).getRepo();
            assertFalse(repo.getRawUrl().contains("ghp_SecretLeakTest123"), "Embedded Git token must be scrubbed");

            // Non-admin must not be able to audit credential IDs via cred:
            SearchResponse credAttempt = service.executeSearch("cred:aws-prod-deploy-key", 50, 50, 50, 50);
            assertEquals(0, credAttempt.getTotalMatchingJobs(), "Non-admin must not query credential IDs");
        }

        // Verify Alice's rendered HTML hides agent/admin capabilities
        JenkinsRule.WebClient aliceWc = j.createWebClient().login("dev-alice");
        String aliceHtml = aliceWc.goTo("smart-search").getWebResponse().getContentAsString();
        assertTrue(aliceHtml.contains("data-can-view-agents=\"false\""));
        assertTrue(aliceHtml.contains("data-can-view-admin=\"false\""));
        assertTrue(aliceHtml.contains("data-can-rebuild-index=\"false\""));

        // 2. Verify Ops Bob: sees ONLY linux-builder (with log access), NOT prod-deployer or built-in
        User bob = User.getById("ops-bob", true);
        try (ACLContext ignored = ACL.as2(bob.impersonate2())) {
            SearchResponse res = service.executeSearch("agent:", 50, 50, 50, 50);
            assertTrue(res.isCanViewAgents());
            assertFalse(res.isCanViewAdmin());
            assertEquals(1, res.getTotalAgentCount());
            assertEquals(1, res.getTotalMatchingAgents());
            assertEquals("linux-builder", res.getAgents().get(0).getName());
            assertTrue(res.getAgents().get(0).isCanViewLog(), "EXTENDED_READ grants agent log access");
        }

        // 3. Verify System Reader Carol: sees permitted SYSTEM_READ admin links, never Script Console, cannot rebuild
        User carol = User.getById("sysread-carol", true);
        try (ACLContext ignored = ACL.as2(carol.impersonate2())) {
            SearchResponse res = service.executeSearch("manage:", 50, 50, 50, 50);
            assertTrue(res.isCanViewAdmin(), "SYSTEM_READ user should see read-accessible ManagementLinks");
            assertFalse(res.isCanRebuildIndex(), "SYSTEM_READ user cannot trigger POST rebuild");
            assertTrue(res.getAdminLinks().stream().noneMatch(l -> l.getUrl().contains("script")),
                    "Script Console must never appear for SYSTEM_READ user");
        }

        JenkinsRule.WebClient carolWc = j.createWebClient().login("sysread-carol");
        WebRequest rebuildAttempt = new WebRequest(new URL(j.getURL() + "smart-search/rebuild"), HttpMethod.POST);
        carolWc.addCrumb(rebuildAttempt);
        try {
            carolWc.loadWebResponse(rebuildAttempt);
        } catch (FailingHttpStatusCodeException expected) {
            assertEquals(403, expected.getStatusCode());
        }
        // Note: loadWebResponse does not throw on 403 by default; assert status code directly as well
        assertEquals(403, carolWc.loadWebResponse(rebuildAttempt).getStatusCode());

        // 4. Verify Admin sees everything
        User admin = User.getById("admin", true);
        try (ACLContext ignored = ACL.as2(admin.impersonate2())) {
            SearchResponse res = service.executeSearch("", 50, 50, 50, 50);
            assertTrue(res.isCanViewAgents());
            assertTrue(res.isCanViewAdmin());
            assertTrue(res.isCanRebuildIndex());
            assertEquals(2, res.getIndexedRepoCount());
            assertEquals(3, res.getTotalAgentCount(), "Admin sees built-in + 2 slaves");

            SearchResponse adminCredAudit = service.executeSearch("cred:aws-prod-deploy-key", 50, 50, 50, 50);
            assertEquals(1, adminCredAudit.getTotalMatchingJobs(), "Admin can audit jobs referencing a credential ID");
            assertEquals("aws-prod-deploy-key", adminCredAudit.getJobs().get(0).getMatchedCredentialId());
        }
    }
}
