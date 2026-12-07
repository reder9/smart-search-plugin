package io.jenkins.plugins.smartsearch.configuration;

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.model.Descriptor.FormException;
import hudson.model.User;
import hudson.model.UserProperty;
import hudson.model.UserPropertyDescriptor;
import hudson.model.userproperty.UserPropertyCategory;
import hudson.util.ListBoxModel;
import java.util.Locale;
import jenkins.model.Jenkins;
import net.sf.json.JSONObject;
import org.jenkinsci.Symbol;
import org.kohsuke.stapler.DataBoundConstructor;
import org.kohsuke.stapler.DataBoundSetter;
import org.kohsuke.stapler.StaplerRequest2;
import org.kohsuke.stapler.verb.POST;

/**
 * Per-user preference under User -> Preferences allowing any user to choose between
 * Smart Search, Classic Jenkins Search, or following the controller default.
 */
public class SmartSearchUserProperty extends UserProperty {

    public static final String MODE_DEFAULT = "DEFAULT";
    public static final String MODE_SMART = "SMART";
    public static final String MODE_CLASSIC = "CLASSIC";

    private String searchMode = MODE_DEFAULT;

    @DataBoundConstructor
    public SmartSearchUserProperty(@CheckForNull String searchMode) {
        this.searchMode = normalizeMode(searchMode);
    }

    @NonNull
    public String getSearchMode() {
        return normalizeMode(searchMode);
    }

    @DataBoundSetter
    public void setSearchMode(@CheckForNull String searchMode) {
        this.searchMode = normalizeMode(searchMode);
    }

    @NonNull
    public static String normalizeMode(@CheckForNull String raw) {
        if (raw == null) {
            return MODE_DEFAULT;
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        switch (upper) {
            case MODE_SMART:
                return MODE_SMART;
            case MODE_CLASSIC:
                return MODE_CLASSIC;
            default:
                return MODE_DEFAULT;
        }
    }

    /**
     * Resolves whether Smart Search Command Palette is active for the currently authenticated user,
     * honoring their personal preference override when set.
     */
    public static boolean isEffectiveSmartSearchEnabled() {
        User current = User.current();
        if (current != null) {
            SmartSearchUserProperty prop = current.getProperty(SmartSearchUserProperty.class);
            if (prop != null) {
                String mode = prop.getSearchMode();
                if (MODE_SMART.equals(mode)) {
                    return true;
                }
                if (MODE_CLASSIC.equals(mode)) {
                    return false;
                }
            }
        }
        return SmartSearchGlobalConfiguration.get().isEnhanceCommandPalette();
    }

    @NonNull
    public static String getCurrentUserMode() {
        User current = User.current();
        if (current != null) {
            SmartSearchUserProperty prop = current.getProperty(SmartSearchUserProperty.class);
            if (prop != null) {
                return prop.getSearchMode();
            }
        }
        return MODE_DEFAULT;
    }

    @Extension
    @Symbol("smartSearchPreference")
    public static final class DescriptorImpl extends UserPropertyDescriptor {

        @NonNull
        @Override
        public String getDisplayName() {
            return "Smart Search";
        }

        @Override
        public UserProperty newInstance(User user) {
            return new SmartSearchUserProperty(MODE_DEFAULT);
        }

        @Override
        public UserProperty newInstance(@CheckForNull StaplerRequest2 req, @NonNull JSONObject formData)
                throws FormException {
            String mode = formData.optString("searchMode", MODE_DEFAULT);
            return new SmartSearchUserProperty(mode);
        }

        @NonNull
        @Override
        public UserPropertyCategory getUserPropertyCategory() {
            return UserPropertyCategory.get(UserPropertyCategory.Preferences.class);
        }

        @POST
        @SuppressWarnings("lgtm[jenkins/no-permission-check]")
        public ListBoxModel doFillSearchModeItems() {
            Jenkins.get().checkPermission(Jenkins.READ);
            ListBoxModel items = new ListBoxModel();
            boolean systemDefaultSmart = SmartSearchGlobalConfiguration.get().isEnhanceCommandPalette();
            String defaultSuffix = systemDefaultSmart ? " (Smart Search)" : " (Classic Jenkins Search)";
            items.add("Follow System Default" + defaultSuffix, MODE_DEFAULT);
            items.add("Smart Search Command Palette (Jobs, SCM Repos, Agents)", MODE_SMART);
            items.add("Classic Jenkins Search", MODE_CLASSIC);
            return items;
        }
    }
}
