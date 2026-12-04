package io.jenkins.plugins.smartsearch;

import hudson.Extension;
import hudson.model.PageDecorator;
import hudson.model.User;
import io.jenkins.plugins.smartsearch.configuration.SmartSearchUserProperty;
import io.jenkins.plugins.smartsearch.engine.SmartSearchPermissionHelper;
import jenkins.model.Jenkins;

/**
 * Injects the Smart Search Command Palette overlay and keyboard/header bindings across Jenkins pages.
 */
@Extension
public class SmartSearchPageDecorator extends PageDecorator {

    public boolean isReadable() {
        Jenkins j = Jenkins.getInstanceOrNull();
        return j != null && j.hasPermission(Jenkins.READ);
    }

    public boolean isEnhanceCommandPalette() {
        return SmartSearchUserProperty.isEffectiveSmartSearchEnabled();
    }

    public String getUserSearchMode() {
        return SmartSearchUserProperty.getCurrentUserMode();
    }

    public String getUserPreferencesUrl() {
        User current = User.current();
        if (current == null) {
            return "";
        }
        String userUrl = current.getUrl();
        if (!userUrl.endsWith("/")) {
            userUrl = userUrl + "/";
        }
        return userUrl + "preferences";
    }

    public boolean isCanViewAgents() {
        Jenkins j = Jenkins.getInstanceOrNull();
        return j != null && SmartSearchPermissionHelper.canViewAnyAgent(j);
    }

    public boolean isCanViewAdmin() {
        Jenkins j = Jenkins.getInstanceOrNull();
        return j != null && SmartSearchPermissionHelper.canViewAnyAdminLink(j);
    }
}
