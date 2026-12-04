package io.jenkins.plugins.smartsearch.model;

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable snapshot of a Jenkins build agent / Computer node for fast non-blocking search.
 */
public final class AgentSearchEntry {

    private final String name;
    private final String displayName;
    private final String url;
    private final String status;
    private final String statusDetail;
    private final boolean online;
    private final boolean temporarilyOffline;
    private final boolean builtIn;
    private final int busyExecutors;
    private final int totalExecutors;
    private final String description;
    private final String osDescription;
    private final String remoteFs;
    private final List<String> labels;
    private final boolean canConfigure;
    private final boolean canViewLog;

    public AgentSearchEntry(
            @NonNull String name,
            @NonNull String displayName,
            @NonNull String url,
            @NonNull String status,
            @NonNull String statusDetail,
            boolean online,
            boolean temporarilyOffline,
            boolean builtIn,
            int busyExecutors,
            int totalExecutors,
            @CheckForNull String description,
            @CheckForNull String osDescription,
            @CheckForNull String remoteFs,
            @NonNull List<String> labels,
            boolean canConfigure,
            boolean canViewLog) {
        this.name = Objects.requireNonNull(name);
        this.displayName = Objects.requireNonNull(displayName);
        this.url = Objects.requireNonNull(url);
        this.status = Objects.requireNonNull(status);
        this.statusDetail = Objects.requireNonNull(statusDetail);
        this.online = online;
        this.temporarilyOffline = temporarilyOffline;
        this.builtIn = builtIn;
        this.busyExecutors = busyExecutors;
        this.totalExecutors = totalExecutors;
        this.description = description;
        this.osDescription = osDescription;
        this.remoteFs = remoteFs;
        this.labels = Collections.unmodifiableList(new ArrayList<>(labels));
        this.canConfigure = canConfigure;
        this.canViewLog = canViewLog;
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
    public String getUrl() {
        return url;
    }

    @NonNull
    public String getStatus() {
        return status;
    }

    @NonNull
    public String getStatusDetail() {
        return statusDetail;
    }

    public boolean isOnline() {
        return online;
    }

    public boolean isTemporarilyOffline() {
        return temporarilyOffline;
    }

    public boolean isBuiltIn() {
        return builtIn;
    }

    public int getBusyExecutors() {
        return busyExecutors;
    }

    public int getTotalExecutors() {
        return totalExecutors;
    }

    @CheckForNull
    public String getDescription() {
        return description;
    }

    @CheckForNull
    public String getOsDescription() {
        return osDescription;
    }

    @CheckForNull
    public String getRemoteFs() {
        return remoteFs;
    }

    @NonNull
    public List<String> getLabels() {
        return labels;
    }

    public boolean isCanConfigure() {
        return canConfigure;
    }

    public boolean isCanViewLog() {
        return canViewLog;
    }
}
