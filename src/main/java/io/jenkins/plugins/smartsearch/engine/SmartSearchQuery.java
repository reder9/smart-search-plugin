package io.jenkins.plugins.smartsearch.engine;

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Parses natural & scoped query expressions such as:
 * - "billing-api" (All categories, fuzzy match on name, path, repo, labels)
 * - "python-plugin #16 console" (Direct jump to build #16 console output)
 * - "repo:reder9/python" or "cred:aws-prod-key" (Admin-only credential usage audit)
 * - "agent:builder" or "offline" (Natural status/agent lookup without requiring prefixes)
 */
public final class SmartSearchQuery {

    public enum Scope {
        ALL,
        JOBS,
        REPOS,
        AGENTS,
        ADMIN
    }

    public enum SubTarget {
        NONE,
        CONSOLE,
        CHANGES,
        ARTIFACTS,
        CONFIGURE
    }

    private final String rawQuery;
    private final Scope scope;
    private final String repoFilter;
    private final String labelFilter;
    private final String statusFilter;
    @SuppressWarnings("lgtm[jenkins/plaintext-storage]")
    private final String credentialFilter; // lgtm[jenkins/plaintext-storage]
    private final Integer buildNumber;
    private final SubTarget subTarget;
    private final List<String> terms;

    private SmartSearchQuery(
            @NonNull String rawQuery,
            @NonNull Scope scope,
            @CheckForNull String repoFilter,
            @CheckForNull String labelFilter,
            @CheckForNull String statusFilter,
            @CheckForNull String credentialFilter,
            @CheckForNull Integer buildNumber,
            @NonNull SubTarget subTarget,
            @NonNull List<String> terms) {
        this.rawQuery = rawQuery;
        this.scope = scope;
        this.repoFilter = repoFilter;
        this.labelFilter = labelFilter;
        this.statusFilter = statusFilter;
        this.credentialFilter = credentialFilter;
        this.buildNumber = buildNumber;
        this.subTarget = subTarget;
        this.terms = Collections.unmodifiableList(new ArrayList<>(terms));
    }

    @NonNull
    public static SmartSearchQuery parse(@CheckForNull String input) {
        String raw = input != null ? input.trim() : "";
        if (raw.isEmpty()) {
            return new SmartSearchQuery(
                    "", Scope.ALL, null, null, null, null, null, SubTarget.NONE, Collections.emptyList());
        }

        Scope scope = Scope.ALL;
        String repoFilter = null;
        String labelFilter = null;
        String statusFilter = null;
        String credentialFilter = null;
        Integer buildNumber = null;
        SubTarget subTarget = SubTarget.NONE;
        List<String> freeTerms = new ArrayList<>();

        String[] tokens = raw.split("\\s+");
        for (int i = 0; i < tokens.length; i++) {
            String token = tokens[i];
            if (token.isEmpty()) {
                continue;
            }
            // Build number jump token (e.g. "#16")
            if (token.startsWith("#") && token.length() > 1 && token.substring(1).matches("\\d+")) {
                try {
                    buildNumber = Integer.parseInt(token.substring(1));
                    if (scope == Scope.ALL) {
                        scope = Scope.JOBS;
                    }
                    continue;
                } catch (NumberFormatException ignored) {
                    // fall through as regular term
                }
            }

            // Sub-page jump keyword when combined with a job term or build number (e.g. "my-job #16 console", "my-job config")
            String lowerToken = token.toLowerCase(Locale.ROOT);
            if ((buildNumber != null || !freeTerms.isEmpty()) && i == tokens.length - 1) {
                SubTarget maybeTarget = parseSubTarget(lowerToken);
                if (maybeTarget != SubTarget.NONE) {
                    subTarget = maybeTarget;
                    continue;
                }
            }

            int colon = token.indexOf(':');
            if (colon > 0) {
                String prefix = token.substring(0, colon).toLowerCase(Locale.ROOT);
                String val = token.substring(colon + 1).trim();
                switch (prefix) {
                    case "job":
                    case "jobs":
                    case "pipeline":
                    case "folder":
                        scope = Scope.JOBS;
                        if (!val.isEmpty()) {
                            freeTerms.add(val.toLowerCase(Locale.ROOT));
                        }
                        continue;
                    case "repo":
                    case "repos":
                    case "scm":
                    case "git":
                        if (scope == Scope.ALL) {
                            scope = Scope.REPOS;
                        }
                        if (!val.isEmpty()) {
                            repoFilter = val.toLowerCase(Locale.ROOT);
                        }
                        continue;
                    case "cred":
                    case "creds":
                    case "credential":
                    case "credentials":
                        scope = Scope.JOBS;
                        if (!val.isEmpty()) {
                            credentialFilter = val.toLowerCase(Locale.ROOT);
                        }
                        continue;
                    case "agent":
                    case "agents":
                    case "node":
                    case "nodes":
                    case "computer":
                        scope = Scope.AGENTS;
                        if (!val.isEmpty()) {
                            freeTerms.add(val.toLowerCase(Locale.ROOT));
                        }
                        continue;
                    case "label":
                    case "labels":
                        if (scope == Scope.ALL) {
                            scope = Scope.AGENTS;
                        }
                        if (!val.isEmpty()) {
                            labelFilter = val.toLowerCase(Locale.ROOT);
                        }
                        continue;
                    case "status":
                    case "state":
                        if (!val.isEmpty()) {
                            statusFilter = normalizeStatusFilter(val);
                        }
                        continue;
                    case "manage":
                    case "admin":
                    case "system":
                    case "config":
                        scope = Scope.ADMIN;
                        if (!val.isEmpty()) {
                            freeTerms.add(val.toLowerCase(Locale.ROOT));
                        }
                        continue;
                    default:
                        break;
                }
            }
            freeTerms.add(lowerToken);
        }

        // Zero-syntax natural shorthand: typing just "offline" or "failing" works with no prefix!
        if (scope == Scope.ALL && statusFilter == null && freeTerms.size() == 1) {
            String single = freeTerms.get(0);
            if ("offline".equals(single)) {
                statusFilter = "OFFLINE";
                scope = Scope.AGENTS;
                freeTerms.clear();
            } else if ("failing".equals(single)) {
                statusFilter = "FAILURE";
                scope = Scope.JOBS;
                freeTerms.clear();
            }
        }

        return new SmartSearchQuery(
                raw, scope, repoFilter, labelFilter, statusFilter, credentialFilter, buildNumber, subTarget, freeTerms);
    }

    @NonNull
    private static SubTarget parseSubTarget(@NonNull String lower) {
        switch (lower) {
            case "console":
            case "log":
            case "logs":
                return SubTarget.CONSOLE;
            case "changes":
            case "commits":
                return SubTarget.CHANGES;
            case "artifact":
            case "artifacts":
                return SubTarget.ARTIFACTS;
            case "config":
            case "configure":
                return SubTarget.CONFIGURE;
            default:
                return SubTarget.NONE;
        }
    }

    @NonNull
    private static String normalizeStatusFilter(@NonNull String rawStatus) {
        String lower = rawStatus.toLowerCase(Locale.ROOT);
        switch (lower) {
            case "fail":
            case "failed":
            case "failing":
            case "failure":
            case "broken":
                return "FAILURE";
            case "ok":
            case "pass":
            case "passed":
            case "passing":
            case "success":
            case "healthy":
                return "SUCCESS";
            case "warn":
            case "warning":
            case "unstable":
                return "UNSTABLE";
            case "run":
            case "running":
            case "building":
                return "RUNNING";
            case "disabled":
                return "DISABLED";
            case "online":
            case "ready":
            case "connected":
                return "ONLINE";
            case "offline":
            case "disconnected":
            case "down":
                return "OFFLINE";
            case "busy":
            case "active":
                return "BUSY";
            default:
                return lower.toUpperCase(Locale.ROOT);
        }
    }

    public boolean isEmpty() {
        return scope == Scope.ALL
                && repoFilter == null
                && labelFilter == null
                && statusFilter == null
                && credentialFilter == null
                && buildNumber == null
                && terms.isEmpty();
    }

    public boolean mentionsBranchKeyword() {
        for (String t : terms) {
            if (t.startsWith("pr-")
                    || t.equals("pr")
                    || t.startsWith("mr-")
                    || t.startsWith("feature")
                    || t.startsWith("feat/")
                    || t.startsWith("bugfix")
                    || t.startsWith("hotfix")
                    || t.equals("main")
                    || t.equals("master")
                    || t.equals("develop")) {
                return true;
            }
        }
        return false;
    }

    @NonNull
    public String getRawQuery() {
        return rawQuery;
    }

    @NonNull
    public Scope getScope() {
        return scope;
    }

    @CheckForNull
    public String getRepoFilter() {
        return repoFilter;
    }

    @CheckForNull
    public String getLabelFilter() {
        return labelFilter;
    }

    @CheckForNull
    public String getStatusFilter() {
        return statusFilter;
    }

    @CheckForNull
    public String getCredentialFilter() {
        return credentialFilter;
    }

    @CheckForNull
    public Integer getBuildNumber() {
        return buildNumber;
    }

    @NonNull
    public SubTarget getSubTarget() {
        return subTarget;
    }

    @NonNull
    public List<String> getTerms() {
        return terms;
    }
}
