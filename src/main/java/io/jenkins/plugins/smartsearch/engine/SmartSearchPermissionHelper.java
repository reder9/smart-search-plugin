package io.jenkins.plugins.smartsearch.engine;

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import hudson.model.Computer;
import hudson.model.Item;
import hudson.model.Job;
import hudson.model.ManagementLink;
import hudson.model.Run;
import hudson.security.Permission;
import io.jenkins.plugins.smartsearch.configuration.SmartSearchGlobalConfiguration;
import jenkins.model.Jenkins;

/**
 * Centralizes fine-grained Jenkins ACL checks across Jobs, Runs, SCM metadata,
 * Build Agents (Computer), and Administrative ManagementLinks.
 */
public final class SmartSearchPermissionHelper {

    private SmartSearchPermissionHelper() {}

    public static boolean canViewAgent(@NonNull Jenkins jenkins, @NonNull Computer computer) {
        boolean restrict = SmartSearchGlobalConfiguration.get().isRestrictAgentsToPermittedUsers();
        if (!restrict) {
            return jenkins.hasPermission(Jenkins.READ);
        }
        if (jenkins.hasAnyPermission(Jenkins.ADMINISTER, Jenkins.MANAGE, Jenkins.SYSTEM_READ)) {
            return true;
        }
        return computer.hasAnyPermission(
                Computer.CONFIGURE,
                Computer.EXTENDED_READ,
                Computer.CONNECT,
                Computer.DISCONNECT,
                Computer.DELETE);
    }

    public static boolean canViewAgentByName(@NonNull Jenkins jenkins, @CheckForNull String nodeName) {
        if (nodeName == null || nodeName.isBlank()) {
            return false;
        }
        boolean restrict = SmartSearchGlobalConfiguration.get().isRestrictAgentsToPermittedUsers();
        if (!restrict) {
            return jenkins.hasPermission(Jenkins.READ);
        }
        if (jenkins.hasAnyPermission(Jenkins.ADMINISTER, Jenkins.MANAGE, Jenkins.SYSTEM_READ)) {
            return true;
        }
        Computer c = "(built-in)".equalsIgnoreCase(nodeName)
                ? jenkins.toComputer()
                : jenkins.getComputer(nodeName);
        return c != null && canViewAgent(jenkins, c);
    }

    public static boolean canViewAnyAgent(@NonNull Jenkins jenkins) {
        boolean restrict = SmartSearchGlobalConfiguration.get().isRestrictAgentsToPermittedUsers();
        if (!restrict) {
            return jenkins.hasPermission(Jenkins.READ);
        }
        if (jenkins.hasAnyPermission(Jenkins.ADMINISTER, Jenkins.MANAGE, Jenkins.SYSTEM_READ, Computer.CREATE)) {
            return true;
        }
        for (Computer c : jenkins.getComputers()) {
            if (canViewAgent(jenkins, c)) {
                return true;
            }
        }
        return false;
    }

    public static boolean canViewAgentLog(@NonNull Jenkins jenkins, @NonNull Computer computer, boolean builtIn) {
        if (builtIn) {
            return false;
        }
        if (jenkins.hasPermission(Jenkins.ADMINISTER)) {
            return true;
        }
        return computer.hasAnyPermission(Computer.EXTENDED_READ, Computer.CONNECT, Computer.CONFIGURE);
    }

    public static boolean canConfigureOrViewAgent(@NonNull Jenkins jenkins, @NonNull Computer computer) {
        if (jenkins.hasPermission(Jenkins.ADMINISTER)) {
            return true;
        }
        return computer.hasAnyPermission(Computer.CONFIGURE, Computer.EXTENDED_READ);
    }

    @SuppressFBWarnings(
            value = "RCN_REDUNDANT_NULLCHECK_OF_NONNULL_VALUE",
            justification = "Third-party ManagementLink implementations may still return null at runtime")
    public static boolean canViewManagementLink(@NonNull Jenkins jenkins, @NonNull ManagementLink ml) {
        // Jenkins' /manage/ endpoint itself requires at least SYSTEM_READ, MANAGE, or ADMINISTER
        if (!jenkins.hasAnyPermission(Jenkins.ADMINISTER, Jenkins.MANAGE, Jenkins.SYSTEM_READ)) {
            return false;
        }
        Permission req = ml.getRequiredPermission();
        if (req == null) {
            // In Jenkins Core, null getRequiredPermission() indicates the link is inactive/hidden
            return false;
        }
        return jenkins.hasPermission(req);
    }

    public static boolean canViewAnyAdminLink(@NonNull Jenkins jenkins) {
        return jenkins.hasAnyPermission(Jenkins.ADMINISTER, Jenkins.MANAGE, Jenkins.SYSTEM_READ);
    }

    public static boolean canRebuildIndex(@NonNull Jenkins jenkins) {
        return jenkins.hasAnyPermission(Jenkins.ADMINISTER, Jenkins.MANAGE);
    }

    public static boolean canConfigureOrViewJob(@NonNull Item item) {
        return item.hasAnyPermission(Item.CONFIGURE, Item.EXTENDED_READ);
    }

    public static boolean canViewLatestConsole(@NonNull Item item) {
        if (!(item instanceof Job<?, ?>)) {
            return false;
        }
        Run<?, ?> last = ((Job<?, ?>) item).getLastBuild();
        return last != null && last.hasPermission(Item.READ);
    }
}
