package io.jenkins.plugins.smartsearch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import hudson.model.FreeStyleProject;
import hudson.util.FormValidation;
import io.jenkins.plugins.smartsearch.configuration.SmartSearchGlobalConfiguration;
import io.jenkins.plugins.smartsearch.engine.SmartSearchIndexService;
import io.jenkins.plugins.smartsearch.engine.SmartSearchIndexService.SearchResponse;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class SmartSearchConfigAndLifecycleTest {

    @Test
    void testGlobalConfigRoundtripAndValidation(JenkinsRule j) throws Exception {
        SmartSearchGlobalConfiguration cfg = SmartSearchGlobalConfiguration.get();
        cfg.setEnhanceCommandPalette(false);
        cfg.setIndexScmRepositories(false);
        cfg.setDeNoiseMultibranchBranches(false);
        cfg.setRestrictAgentsToPermittedUsers(false);
        cfg.setMaxDropdownPerGroup(12);

        j.configRoundtrip();

        SmartSearchGlobalConfiguration reloaded = SmartSearchGlobalConfiguration.get();
        assertFalse(reloaded.isEnhanceCommandPalette());
        assertFalse(reloaded.isIndexScmRepositories());
        assertFalse(reloaded.isDeNoiseMultibranchBranches());
        assertFalse(reloaded.isRestrictAgentsToPermittedUsers());
        assertEquals(12, reloaded.getMaxDropdownPerGroup());

        assertEquals(FormValidation.Kind.OK, reloaded.doCheckMaxDropdownPerGroup("6").kind);
        assertEquals(FormValidation.Kind.ERROR, reloaded.doCheckMaxDropdownPerGroup("1").kind);
        assertEquals(FormValidation.Kind.ERROR, reloaded.doCheckMaxDropdownPerGroup("50").kind);
        assertEquals(FormValidation.Kind.ERROR, reloaded.doCheckMaxDropdownPerGroup("abc").kind);
    }

    @Test
    void testItemListenerAutoSyncCreateRenameDelete(JenkinsRule j) throws Exception {
        SmartSearchIndexService service = SmartSearchIndexService.get();
        service.ensureInitialized();

        // Create should auto-index via SearchItemListener.onCreated
        FreeStyleProject job = j.createFreeStyleProject("ephemeral-deploy-alpha");
        SearchResponse afterCreate = service.executeSearch("ephemeral-deploy-alpha", 10, 10, 10, 10);
        assertEquals(1, afterCreate.getTotalMatchingJobs(), "Created job should be indexed automatically");

        // Rename should update via SearchItemListener.onLocationChanged
        job.renameTo("ephemeral-deploy-beta");
        assertEquals(0, service.executeSearch("ephemeral-deploy-alpha", 10, 10, 10, 10).getTotalMatchingJobs());
        assertEquals(1, service.executeSearch("ephemeral-deploy-beta", 10, 10, 10, 10).getTotalMatchingJobs());

        // Delete should remove via SearchItemListener.onDeleted
        job.delete();
        assertEquals(0, service.executeSearch("ephemeral-deploy-beta", 10, 10, 10, 10).getTotalMatchingJobs());
    }

    @Test
    void testCsvFormulaInjectionNeutralization() {
        assertEquals("'=CMD|'/C calc'!A0", SmartSearchAction.csvEscape("=CMD|'/C calc'!A0"));
        assertEquals("'+1+1", SmartSearchAction.csvEscape("+1+1"));
        assertEquals("'-2+3", SmartSearchAction.csvEscape("-2+3"));
        assertEquals("'@SUM(A1:A2)", SmartSearchAction.csvEscape("@SUM(A1:A2)"));
        assertEquals("\"safe,value\"", SmartSearchAction.csvEscape("safe,value"));
        assertTrue(SmartSearchAction.csvEscape(null).isEmpty());
    }
}
