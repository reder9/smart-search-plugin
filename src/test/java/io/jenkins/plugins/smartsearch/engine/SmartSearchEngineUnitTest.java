package io.jenkins.plugins.smartsearch.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.jenkins.plugins.smartsearch.engine.SmartSearchQuery.Scope;
import io.jenkins.plugins.smartsearch.model.RepoRef;
import org.junit.jupiter.api.Test;

class SmartSearchEngineUnitTest {

    @Test
    void testParseRepoUrlsAcrossFormats() {
        RepoRef https = ScmMetadataExtractor.parseRepoUrl(
                "https://github.com/reder9/python-tool-jenkins-plugin.git", "SCM Config");
        assertNotNull(https);
        assertEquals("reder9/python-tool-jenkins-plugin", https.getSlug());
        assertEquals("python-tool-jenkins-plugin", https.getRepoName());
        assertEquals("github.com", https.getHost());
        assertEquals("https://github.com/reder9/python-tool-jenkins-plugin", https.getWebUrl());

        RepoRef sshScp = ScmMetadataExtractor.parseRepoUrl(
                "git@github.com:acme/billing-service.git", "SCM Config");
        assertNotNull(sshScp);
        assertEquals("acme/billing-service", sshScp.getSlug());
        assertEquals("billing-service", sshScp.getRepoName());
        assertEquals("github.com", sshScp.getHost());
        assertEquals("https://github.com/acme/billing-service", sshScp.getWebUrl());

        RepoRef sshUri = ScmMetadataExtractor.parseRepoUrl(
                "ssh://git@gitlab.example.org:2222/platform/core/auth-api.git", "Branch Source");
        assertNotNull(sshUri);
        assertEquals("platform/core/auth-api", sshUri.getSlug());
        assertEquals("auth-api", sshUri.getRepoName());
        assertEquals("gitlab.example.org", sshUri.getHost());

        RepoRef localWorkspace = ScmMetadataExtractor.parseRepoUrl(
                "/workspace/Plugins/sample-jenkins-plugin", "Pipeline Script");
        assertNotNull(localWorkspace);
        assertEquals("Plugins/sample-jenkins-plugin", localWorkspace.getSlug());
        assertEquals("sample-jenkins-plugin", localWorkspace.getRepoName());
        assertEquals("local", localWorkspace.getHost());

        assertNull(ScmMetadataExtractor.parseRepoUrl("${UNRESOLVED_REPO}", "Job Parameter"));
    }

    @Test
    void testQueryParserScopesAndFilters() {
        SmartSearchQuery q1 = SmartSearchQuery.parse("repo:billing-api status:failed");
        assertEquals(Scope.REPOS, q1.getScope());
        assertEquals("billing-api", q1.getRepoFilter());
        assertEquals("FAILURE", q1.getStatusFilter());

        SmartSearchQuery q2 = SmartSearchQuery.parse("agent:builder label:linux-docker status:online");
        assertEquals(Scope.AGENTS, q2.getScope());
        assertEquals("linux-docker", q2.getLabelFilter());
        assertEquals("ONLINE", q2.getStatusFilter());
        assertEquals(1, q2.getTerms().size());
        assertEquals("builder", q2.getTerms().get(0));

        SmartSearchQuery q3 = SmartSearchQuery.parse("manage:credentials");
        assertEquals(Scope.ADMIN, q3.getScope());
        assertEquals("credentials", q3.getTerms().get(0));

        SmartSearchQuery q4 = SmartSearchQuery.parse("python-plugin #16 console");
        assertEquals(Scope.JOBS, q4.getScope());
        assertEquals(16, q4.getBuildNumber());
        assertEquals(SmartSearchQuery.SubTarget.CONSOLE, q4.getSubTarget());
        assertEquals("python-plugin", q4.getTerms().get(0));

        SmartSearchQuery q5 = SmartSearchQuery.parse("offline");
        assertEquals(Scope.AGENTS, q5.getScope());
        assertEquals("OFFLINE", q5.getStatusFilter());
        assertTrue(q5.getTerms().isEmpty());

        SmartSearchQuery q6 = SmartSearchQuery.parse("cred:aws-prod-key");
        assertEquals(Scope.JOBS, q6.getScope());
        assertEquals("aws-prod-key", q6.getCredentialFilter());
    }

    @Test
    void testFuzzyAcronymAndTypoScoring() {
        int exact = SmartSearchScorer.scoreSingleToken("docker-agent-builder", "docker-agent-builder");
        int prefix = SmartSearchScorer.scoreSingleToken("docker-agent-builder", "docker-agent");
        int wordPrefix = SmartSearchScorer.scoreSingleToken("docker-agent-builder", "builder");
        int acronym = SmartSearchScorer.scoreSingleToken("docker-agent-builder", "dab");
        int typo = SmartSearchScorer.scoreSingleToken("python-plugin-verification", "pythn");

        assertTrue(exact > prefix, "Exact match should outscore prefix");
        assertTrue(prefix > wordPrefix, "Prefix should outscore inner word");
        assertTrue(acronym >= 700, "Acronym match 'dab' should score strongly");
        assertTrue(typo > 0, "1-edit typo 'pythn' should still match 'python'");
        assertEquals(0, SmartSearchScorer.scoreSingleToken("docker-agent-builder", "kubernetes"));
    }
}
