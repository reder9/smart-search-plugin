package io.jenkins.plugins.smartsearch.engine;

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import hudson.model.Action;
import hudson.model.Item;
import hudson.model.Job;
import hudson.model.ParameterDefinition;
import hudson.model.ParametersDefinitionProperty;
import hudson.model.Run;
import hudson.model.StringParameterDefinition;
import hudson.scm.SCM;
import io.jenkins.plugins.smartsearch.model.RepoRef;
import java.lang.reflect.Method;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import jenkins.triggers.SCMTriggerItem;

/**
 * Safely extracts SCM repository URLs and normalized owner/repo slugs across Freestyle,
 * Pipeline, Multibranch, Organization Folders, BuildData actions, and Pipeline scripts
 * without requiring hard runtime dependencies on optional SCM plugins.
 */
public final class ScmMetadataExtractor {

    private static final Pattern SCP_GIT_PATTERN =
            Pattern.compile("^(?:[A-Za-z0-9._-]+@)?([A-Za-z0-9.-]+):([A-Za-z0-9._/-]+?)(?:\\.git)?/?$");

    private static final Pattern SCRIPT_SCM_URL_PATTERN = Pattern.compile(
            "(?:https?://(?:github\\.com|gitlab\\.[A-Za-z0-9.-]+|bitbucket\\.org|dev\\.azure\\.com|gitea\\.[A-Za-z0-9.-]+)/[^'\"\\s)]+"
                    + "|git@[A-Za-z0-9.-]+:[A-Za-z0-9._/-]+(?:\\.git)?"
                    + "|/workspace/Plugins/[A-Za-z0-9._-]+)");

    private static final Pattern SCRIPT_CRED_ID_PATTERN = Pattern.compile(
            "(?:credentialsId\\s*[:=]\\s*['\"]([^'\"\\s${}]+)['\"]|credentials\\(\\s*['\"]([^'\"\\s${}]+)['\"]\\s*\\))");

    private ScmMetadataExtractor() {}

    /**
     * Safely extracts referenced Credential IDs (never secret values) from SCM configs,
     * Multibranch sources, and Pipeline scripts for Admin-only credential rotation audits.
     */
    @NonNull
    public static List<String> extractCredentialIdsForItem(@NonNull Item item) {
        Set<String> ids = new LinkedHashSet<>();

        SCMTriggerItem triggerItem = SCMTriggerItem.SCMTriggerItems.asSCMTriggerItem(item);
        if (triggerItem != null) {
            try {
                for (SCM scm : triggerItem.getSCMs()) {
                    extractCredIdsFromScm(scm, ids);
                }
            } catch (RuntimeException ignored) {
                // ignore broken plugin SCM
            }
        }

        Object sources = invokeNoArg(item, "getSCMSources");
        if (sources instanceof Iterable<?>) {
            for (Object source : (Iterable<?>) sources) {
                if (source != null) {
                    Object credId = invokeNoArg(source, "getCredentialsId");
                    addCredId(credId, ids);
                }
            }
        }

        Object definition = invokeNoArg(item, "getDefinition");
        if (definition != null) {
            Object scm = invokeNoArg(definition, "getScm");
            if (scm != null) {
                extractCredIdsFromScm(scm, ids);
            }
            Object scriptObj = invokeNoArg(definition, "getScript");
            if (scriptObj instanceof String) {
                Matcher m = SCRIPT_CRED_ID_PATTERN.matcher((String) scriptObj);
                while (m.find()) {
                    String id = m.group(1) != null ? m.group(1) : m.group(2);
                    addCredId(id, ids);
                }
            }
        }

        return new ArrayList<>(ids);
    }

    private static void extractCredIdsFromScm(@CheckForNull Object scm, @NonNull Set<String> ids) {
        if (scm == null) {
            return;
        }
        Object userRemoteConfigs = invokeNoArg(scm, "getUserRemoteConfigs");
        if (userRemoteConfigs instanceof Iterable<?>) {
            for (Object cfg : (Iterable<?>) userRemoteConfigs) {
                addCredId(invokeNoArg(cfg, "getCredentialsId"), ids);
            }
        }
        addCredId(invokeNoArg(scm, "getCredentialsId"), ids);
    }

    private static void addCredId(@CheckForNull Object raw, @NonNull Set<String> ids) {
        if (raw instanceof String) {
            String trimmed = ((String) raw).trim();
            if (!trimmed.isEmpty() && !trimmed.contains("${")) {
                ids.add(trimmed);
            }
        }
    }

    @NonNull
    public static List<RepoRef> extractForItem(@NonNull Item item) {
        Set<RepoRef> collected = new LinkedHashSet<>();

        // 1. Standard SCMTriggerItem (AbstractProject, WorkflowJob with CpsScmFlowDefinition / cached SCMs)
        SCMTriggerItem triggerItem = SCMTriggerItem.SCMTriggerItems.asSCMTriggerItem(item);
        if (triggerItem != null) {
            try {
                Collection<? extends SCM> scms = triggerItem.getSCMs();
                for (SCM scm : scms) {
                    extractFromScmObject(scm, "SCM Config", collected);
                }
            } catch (RuntimeException ignored) {
                // Guard against broken plugin SCM implementations
            }
        }

        // 2. Multibranch & Organization Folder SCMSourceOwner (via reflection so scm-api stays optional)
        extractFromScmSourcesReflectively(item, collected);

        // 3. WorkflowJob definition (CpsScmFlowDefinition or inline CpsFlowDefinition script URLs)
        extractFromWorkflowDefinitionReflectively(item, collected);

        // 4. Job build history (BuildData remoteUrls from dynamic Pipeline git/checkout steps + parameters)
        if (item instanceof Job<?, ?>) {
            Job<?, ?> job = (Job<?, ?>) item;
            extractFromLastBuildActions(job, collected);
            extractFromJobParameters(job, collected);
        }

        return new ArrayList<>(collected);
    }

    private static void extractFromScmObject(@CheckForNull Object scm, @NonNull String sourceType, @NonNull Set<RepoRef> out) {
        if (scm == null) {
            return;
        }
        // GitSCM: getUserRemoteConfigs() -> UserRemoteConfig.getUrl()
        Object userRemoteConfigs = invokeNoArg(scm, "getUserRemoteConfigs");
        if (userRemoteConfigs instanceof Iterable<?>) {
            for (Object cfg : (Iterable<?>) userRemoteConfigs) {
                Object urlObj = invokeNoArg(cfg, "getUrl");
                if (urlObj instanceof String) {
                    addIfValid((String) urlObj, sourceType, out);
                }
            }
        }
        // Fallback: GitSCM.getRepositories() -> RemoteConfig.getURIs()
        Object repositories = invokeNoArg(scm, "getRepositories");
        if (repositories instanceof Iterable<?>) {
            for (Object repo : (Iterable<?>) repositories) {
                Object uris = invokeNoArg(repo, "getURIs");
                if (uris instanceof Iterable<?>) {
                    for (Object uri : (Iterable<?>) uris) {
                        if (uri != null) {
                            addIfValid(uri.toString(), sourceType, out);
                        }
                    }
                }
            }
        }
        // Generic SCM getters (Subversion, Mercurial, custom SCMs)
        for (String getter : new String[] {"getRemote", "getRepositoryUrl", "getScmUrl", "getUrl"}) {
            Object val = invokeNoArg(scm, getter);
            if (val instanceof String) {
                addIfValid((String) val, sourceType, out);
            }
        }
    }

    private static void extractFromScmSourcesReflectively(@NonNull Item item, @NonNull Set<RepoRef> out) {
        Object sources = invokeNoArg(item, "getSCMSources");
        if (!(sources instanceof Iterable<?>)) {
            return;
        }
        for (Object source : (Iterable<?>) sources) {
            if (source == null) {
                continue;
            }
            Object remote = invokeNoArg(source, "getRemote");
            if (remote instanceof String && !((String) remote).isBlank()) {
                addIfValid((String) remote, "Branch Source", out);
                continue;
            }
            Object repoUrl = invokeNoArg(source, "getRepositoryUrl");
            if (repoUrl instanceof String && !((String) repoUrl).isBlank()) {
                addIfValid((String) repoUrl, "Branch Source", out);
                continue;
            }
            // GitHubSCMSource / BitbucketSCMSource: getRepoOwner() + getRepository()
            Object owner = invokeNoArg(source, "getRepoOwner");
            Object repo = invokeNoArg(source, "getRepository");
            if (owner instanceof String && repo instanceof String
                    && !((String) owner).isBlank() && !((String) repo).isBlank()) {
                Object serverUrl = invokeNoArg(source, "getApiUri");
                String host = "github.com";
                if (serverUrl instanceof String && !((String) serverUrl).isBlank()) {
                    RepoRef parsedHost = parseRepoUrl((String) serverUrl, "Branch Source");
                    if (parsedHost != null) {
                        host = parsedHost.getHost();
                    }
                } else if (source.getClass().getName().toLowerCase(Locale.ROOT).contains("bitbucket")) {
                    host = "bitbucket.org";
                } else if (source.getClass().getName().toLowerCase(Locale.ROOT).contains("gitlab")) {
                    host = "gitlab.com";
                }
                String syntheticUrl = "https://" + host + "/" + owner + "/" + repo;
                addIfValid(syntheticUrl, "Branch Source", out);
            }
        }
    }

    private static void extractFromWorkflowDefinitionReflectively(@NonNull Item item, @NonNull Set<RepoRef> out) {
        Object definition = invokeNoArg(item, "getDefinition");
        if (definition == null) {
            return;
        }
        // CpsScmFlowDefinition.getScm()
        Object scm = invokeNoArg(definition, "getScm");
        if (scm != null) {
            extractFromScmObject(scm, "Pipeline SCM", out);
        }
        // Inline CpsFlowDefinition.getScript()
        Object scriptObj = invokeNoArg(definition, "getScript");
        if (scriptObj instanceof String) {
            String script = (String) scriptObj;
            Matcher m = SCRIPT_SCM_URL_PATTERN.matcher(script);
            while (m.find()) {
                addIfValid(m.group(), "Pipeline Script", out);
            }
        }
    }

    private static void extractFromLastBuildActions(@NonNull Job<?, ?> job, @NonNull Set<RepoRef> out) {
        Run<?, ?> run = job.getLastCompletedBuild();
        if (run == null) {
            run = job.getLastBuild();
        }
        if (run == null) {
            return;
        }
        try {
            for (Action action : run.getAllActions()) {
                if (action == null) {
                    continue;
                }
                // hudson.plugins.git.util.BuildData.getRemoteUrls()
                Object remoteUrls = invokeNoArg(action, "getRemoteUrls");
                if (remoteUrls instanceof Iterable<?>) {
                    for (Object url : (Iterable<?>) remoteUrls) {
                        if (url instanceof String) {
                            addIfValid((String) url, "Build Checkout", out);
                        }
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // Ignore transient action load failures
        }
    }

    @SuppressFBWarnings(
            value = "RCN_REDUNDANT_NULLCHECK_OF_NONNULL_VALUE",
            justification = "XStream-deserialized StringParameterDefinition may contain null defaultValue at runtime")
    private static void extractFromJobParameters(@NonNull Job<?, ?> job, @NonNull Set<RepoRef> out) {
        ParametersDefinitionProperty prop = job.getProperty(ParametersDefinitionProperty.class);
        if (prop == null) {
            return;
        }
        for (ParameterDefinition def : prop.getParameterDefinitions()) {
            if (def instanceof StringParameterDefinition) {
                String defaultVal = ((StringParameterDefinition) def).getDefaultValue();
                String rawName = def.getName();
                String paramName = rawName != null ? rawName.toLowerCase(Locale.ROOT) : "";
                if (defaultVal != null && !defaultVal.isBlank()
                        && (paramName.contains("repo") || paramName.contains("git") || paramName.contains("scm")
                                || defaultVal.endsWith(".git") || defaultVal.contains("github.com/")
                                || defaultVal.contains("gitlab.") || defaultVal.contains("bitbucket.org/"))) {
                    if (looksLikeScmUrl(defaultVal)) {
                        addIfValid(defaultVal, "Job Parameter", out);
                    }
                }
            }
        }
    }

    private static boolean looksLikeScmUrl(@NonNull String value) {
        String trimmed = value.trim();
        return trimmed.startsWith("http://")
                || trimmed.startsWith("https://")
                || trimmed.startsWith("ssh://")
                || trimmed.startsWith("git@")
                || trimmed.startsWith("git://")
                || trimmed.endsWith(".git");
    }

    private static void addIfValid(@CheckForNull String rawUrl, @NonNull String sourceType, @NonNull Set<RepoRef> out) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return;
        }
        RepoRef parsed = parseRepoUrl(rawUrl, sourceType);
        if (parsed != null) {
            out.add(parsed);
        }
    }

    /**
     * Parses HTTP(S), SSH, git@, file://, and local filesystem repository paths into a normalized {@link RepoRef}.
     */
    @CheckForNull
    public static RepoRef parseRepoUrl(@CheckForNull String rawInput, @NonNull String sourceType) {
        if (rawInput == null) {
            return null;
        }
        String cleaned = sanitizeUrlCredentials(rawInput.trim());
        if (cleaned.isEmpty() || cleaned.contains("${")) {
            return null;
        }

        // Handle SCP-like git@github.com:owner/repo.git syntax
        if (!cleaned.contains("://")) {
            Matcher scp = SCP_GIT_PATTERN.matcher(cleaned);
            if (scp.matches()) {
                String host = scp.group(1);
                String path = trimSlashesAndDotGit(scp.group(2));
                if (path.isEmpty()) {
                    return null;
                }
                String repoName = extractLastSegment(path);
                String webUrl = isLikelyWebGitHost(host) ? "https://" + host + "/" + path : null;
                return new RepoRef(cleaned, path, repoName, host, webUrl, sourceType);
            }
        }

        // Handle standard URI schemes (https://, http://, ssh://, git://, file://)
        if (cleaned.contains("://")) {
            try {
                URI uri = URI.create(cleaned);
                String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
                String host = uri.getHost();
                String path = trimSlashesAndDotGit(uri.getPath());
                if ("file".equals(scheme) || host == null || host.isBlank()) {
                    if (path.isEmpty()) {
                        return null;
                    }
                    String repoName = extractLastSegment(path);
                    String slug = extractLastTwoSegments(path);
                    return new RepoRef(cleaned, slug, repoName, "local", null, sourceType);
                }
                if (path.isEmpty()) {
                    return null;
                }
                // Strip "/scm/" prefix used by some Bitbucket Server URLs
                if (path.startsWith("scm/") && path.length() > 4) {
                    path = path.substring(4);
                }
                // Replace Azure DevOps "/_git/" with "/"
                path = path.replace("/_git/", "/");

                String repoName = extractLastSegment(path);
                String webUrl = ("http".equals(scheme) || "https".equals(scheme))
                        ? scheme + "://" + host + (uri.getPort() > 0 ? ":" + uri.getPort() : "") + "/" + path
                        : (isLikelyWebGitHost(host) ? "https://" + host + "/" + path : null);
                return new RepoRef(cleaned, path, repoName, host, webUrl, sourceType);
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }

        // Handle local workspace paths (e.g. /workspace/Plugins/sample-jenkins-plugin or D:\repos\my-repo)
        String normalizedLocal = cleaned.replace('\\', '/');
        if (normalizedLocal.startsWith("/") || normalizedLocal.matches("^[A-Za-z]:/.*")) {
            String path = trimSlashesAndDotGit(normalizedLocal);
            if (!path.isEmpty()) {
                String repoName = extractLastSegment(path);
                String slug = extractLastTwoSegments(path);
                return new RepoRef(cleaned, slug, repoName, "local", null, sourceType);
            }
        }

        return null;
    }

    @NonNull
    private static String sanitizeUrlCredentials(@NonNull String url) {
        // Strip embedded user:token@ from http(s):// or ssh:// URLs while keeping git@host:path intact
        if (url.contains("://")) {
            return url.replaceFirst("(?i)^([a-z][a-z0-9+.-]*://)[^/@\\s]+@", "$1");
        }
        return url;
    }

    private static boolean isLikelyWebGitHost(@NonNull String host) {
        String lower = host.toLowerCase(Locale.ROOT);
        return lower.contains("github")
                || lower.contains("gitlab")
                || lower.contains("bitbucket")
                || lower.contains("gitea")
                || lower.contains("codeberg")
                || lower.contains("azure");
    }

    @NonNull
    private static String trimSlashesAndDotGit(@CheckForNull String rawPath) {
        if (rawPath == null) {
            return "";
        }
        String p = rawPath.trim();
        while (p.startsWith("/")) {
            p = p.substring(1);
        }
        while (p.endsWith("/")) {
            p = p.substring(0, p.length() - 1);
        }
        if (p.endsWith(".git")) {
            p = p.substring(0, p.length() - 4);
        }
        while (p.endsWith("/")) {
            p = p.substring(0, p.length() - 1);
        }
        return p;
    }

    @NonNull
    private static String extractLastSegment(@NonNull String path) {
        int idx = path.lastIndexOf('/');
        return idx >= 0 && idx + 1 < path.length() ? path.substring(idx + 1) : path;
    }

    @NonNull
    private static String extractLastTwoSegments(@NonNull String path) {
        String[] parts = path.split("/");
        if (parts.length >= 2) {
            return parts[parts.length - 2] + "/" + parts[parts.length - 1];
        }
        return path;
    }

    @CheckForNull
    private static Object invokeNoArg(@NonNull Object target, @NonNull String methodName) {
        try {
            Method method = target.getClass().getMethod(methodName);
            return method.invoke(target);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return null;
        }
    }
}
