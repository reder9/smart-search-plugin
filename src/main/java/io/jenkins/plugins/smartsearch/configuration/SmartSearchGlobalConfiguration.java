package io.jenkins.plugins.smartsearch.configuration;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import hudson.Extension;
import hudson.ExtensionList;
import hudson.util.FormValidation;
import jenkins.model.GlobalConfiguration;
import jenkins.model.Jenkins;
import net.sf.json.JSONObject;
import org.jenkinsci.Symbol;
import org.kohsuke.stapler.DataBoundSetter;
import org.kohsuke.stapler.QueryParameter;
import org.kohsuke.stapler.StaplerRequest2;
import org.kohsuke.stapler.verb.POST;

/**
 * Global configuration for Smart Search under Manage Jenkins -> System.
 */
@Extension
@Symbol("smartSearch")
public class SmartSearchGlobalConfiguration extends GlobalConfiguration {

    private boolean enhanceCommandPalette = true;
    private boolean indexScmRepositories = true;
    private boolean deNoiseMultibranchBranches = true;
    private boolean restrictAgentsToPermittedUsers = true;
    private int maxDropdownPerGroup = 6;

    @SuppressFBWarnings(
            value = "MC_OVERRIDABLE_METHOD_CALL_IN_CONSTRUCTOR",
            justification = "Standard Jenkins GlobalConfiguration idiom")
    public SmartSearchGlobalConfiguration() {
        load();
    }

    public static SmartSearchGlobalConfiguration get() {
        SmartSearchGlobalConfiguration cfg = ExtensionList.lookupSingleton(SmartSearchGlobalConfiguration.class);
        return cfg;
    }

    public boolean isEnhanceCommandPalette() {
        return enhanceCommandPalette;
    }

    @DataBoundSetter
    public void setEnhanceCommandPalette(boolean enhanceCommandPalette) {
        this.enhanceCommandPalette = enhanceCommandPalette;
        save();
    }

    public boolean isIndexScmRepositories() {
        return indexScmRepositories;
    }

    @DataBoundSetter
    public void setIndexScmRepositories(boolean indexScmRepositories) {
        this.indexScmRepositories = indexScmRepositories;
        save();
    }

    public boolean isDeNoiseMultibranchBranches() {
        return deNoiseMultibranchBranches;
    }

    @DataBoundSetter
    public void setDeNoiseMultibranchBranches(boolean deNoiseMultibranchBranches) {
        this.deNoiseMultibranchBranches = deNoiseMultibranchBranches;
        save();
    }

    public boolean isRestrictAgentsToPermittedUsers() {
        return restrictAgentsToPermittedUsers;
    }

    @DataBoundSetter
    public void setRestrictAgentsToPermittedUsers(boolean restrictAgentsToPermittedUsers) {
        this.restrictAgentsToPermittedUsers = restrictAgentsToPermittedUsers;
        save();
    }

    public int getMaxDropdownPerGroup() {
        return maxDropdownPerGroup;
    }

    @DataBoundSetter
    public void setMaxDropdownPerGroup(int maxDropdownPerGroup) {
        if (maxDropdownPerGroup >= 2 && maxDropdownPerGroup <= 25) {
            this.maxDropdownPerGroup = maxDropdownPerGroup;
            save();
        }
    }

    @Override
    public boolean configure(StaplerRequest2 req, JSONObject json) throws FormException {
        req.bindJSON(this, json);
        save();
        return true;
    }

    @POST
    public FormValidation doCheckMaxDropdownPerGroup(@QueryParameter String value) {
        Jenkins.get().checkAnyPermission(Jenkins.ADMINISTER, Jenkins.MANAGE);
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < 2 || parsed > 25) {
                return FormValidation.error("Must be between 2 and 25 items per category.");
            }
            return FormValidation.ok();
        } catch (NumberFormatException e) {
            return FormValidation.error("Please enter a valid integer between 2 and 25.");
        }
    }
}
