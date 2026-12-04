package io.jenkins.plugins.smartsearch.model;

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import java.util.Objects;

/**
 * Normalized SCM repository reference associated with a Jenkins item.
 */
public final class RepoRef {

    private final String rawUrl;
    private final String slug;
    private final String repoName;
    private final String host;
    private final String webUrl;
    private final String sourceType;

    public RepoRef(
            @NonNull String rawUrl,
            @NonNull String slug,
            @NonNull String repoName,
            @NonNull String host,
            @CheckForNull String webUrl,
            @NonNull String sourceType) {
        this.rawUrl = Objects.requireNonNull(rawUrl);
        this.slug = Objects.requireNonNull(slug);
        this.repoName = Objects.requireNonNull(repoName);
        this.host = Objects.requireNonNull(host);
        this.webUrl = webUrl;
        this.sourceType = Objects.requireNonNull(sourceType);
    }

    @NonNull
    public String getRawUrl() {
        return rawUrl;
    }

    @NonNull
    public String getSlug() {
        return slug;
    }

    @NonNull
    public String getRepoName() {
        return repoName;
    }

    @NonNull
    public String getHost() {
        return host;
    }

    @CheckForNull
    public String getWebUrl() {
        return webUrl;
    }

    @NonNull
    public String getSourceType() {
        return sourceType;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RepoRef)) return false;
        RepoRef other = (RepoRef) o;
        return slug.equalsIgnoreCase(other.slug) && host.equalsIgnoreCase(other.host);
    }

    @Override
    public int hashCode() {
        return Objects.hash(slug.toLowerCase(java.util.Locale.ROOT), host.toLowerCase(java.util.Locale.ROOT));
    }
}
