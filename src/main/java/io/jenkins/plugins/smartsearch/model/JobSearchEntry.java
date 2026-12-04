package io.jenkins.plugins.smartsearch.model;

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable indexed snapshot of a Jenkins Item (Job, Pipeline, Folder, Multibranch).
 */
public final class JobSearchEntry {

    private final String fullName;
    private final String name;
    private final String displayName;
    private final String fullDisplayName;
    private final String folderPath;
    private final String url;
    private final String kind;
    private final String status;
    private final boolean branchJob;
    private final boolean primaryBranch;
    private final int lastBuildNumber;
    private final long lastBuildTimestamp;
    private final String assignedLabel;
    private final String lastBuiltOn;
    private final List<RepoRef> repos;
    private final List<String> credentialIds;

    public JobSearchEntry(
            @NonNull String fullName,
            @NonNull String name,
            @NonNull String displayName,
            @NonNull String fullDisplayName,
            @NonNull String folderPath,
            @NonNull String url,
            @NonNull String kind,
            @NonNull String status,
            boolean branchJob,
            boolean primaryBranch,
            int lastBuildNumber,
            long lastBuildTimestamp,
            @CheckForNull String assignedLabel,
            @CheckForNull String lastBuiltOn,
            @NonNull List<RepoRef> repos,
            @NonNull List<String> credentialIds) {
        this.fullName = Objects.requireNonNull(fullName);
        this.name = Objects.requireNonNull(name);
        this.displayName = Objects.requireNonNull(displayName);
        this.fullDisplayName = Objects.requireNonNull(fullDisplayName);
        this.folderPath = Objects.requireNonNull(folderPath);
        this.url = Objects.requireNonNull(url);
        this.kind = Objects.requireNonNull(kind);
        this.status = Objects.requireNonNull(status);
        this.branchJob = branchJob;
        this.primaryBranch = primaryBranch;
        this.lastBuildNumber = lastBuildNumber;
        this.lastBuildTimestamp = lastBuildTimestamp;
        this.assignedLabel = assignedLabel;
        this.lastBuiltOn = lastBuiltOn;
        this.repos = Collections.unmodifiableList(new ArrayList<>(repos));
        this.credentialIds = Collections.unmodifiableList(new ArrayList<>(credentialIds));
    }

    @NonNull
    public String getFullName() {
        return fullName;
    }

    @NonNull
    public String getName() {
        return name;
    }

    @NonNull
    public String getDisplayName() {
        return displayName;
    }

    @NonNull
    public String getFullDisplayName() {
        return fullDisplayName;
    }

    @NonNull
    public String getFolderPath() {
        return folderPath;
    }

    @NonNull
    public String getUrl() {
        return url;
    }

    @NonNull
    public String getKind() {
        return kind;
    }

    @NonNull
    public String getStatus() {
        return status;
    }

    public boolean isBranchJob() {
        return branchJob;
    }

    public boolean isPrimaryBranch() {
        return primaryBranch;
    }

    public int getLastBuildNumber() {
        return lastBuildNumber;
    }

    public long getLastBuildTimestamp() {
        return lastBuildTimestamp;
    }

    @CheckForNull
    public String getAssignedLabel() {
        return assignedLabel;
    }

    @CheckForNull
    public String getLastBuiltOn() {
        return lastBuiltOn;
    }

    @NonNull
    public List<RepoRef> getRepos() {
        return repos;
    }

    @NonNull
    public List<String> getCredentialIds() {
        return credentialIds;
    }
}
