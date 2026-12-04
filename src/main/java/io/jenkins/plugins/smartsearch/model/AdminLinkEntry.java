package io.jenkins.plugins.smartsearch.model;

import edu.umd.cs.findbugs.annotations.CheckForNull;
import edu.umd.cs.findbugs.annotations.NonNull;
import java.util.Objects;

/**
 * Represents an administrative ManagementLink or root action entry for quick admin navigation.
 */
public final class AdminLinkEntry {

    private final String title;
    private final String description;
    private final String category;
    private final String url;

    public AdminLinkEntry(
            @NonNull String title,
            @CheckForNull String description,
            @NonNull String category,
            @NonNull String url) {
        this.title = Objects.requireNonNull(title);
        this.description = description;
        this.category = Objects.requireNonNull(category);
        this.url = Objects.requireNonNull(url);
    }

    @NonNull
    public String getTitle() {
        return title;
    }

    @CheckForNull
    public String getDescription() {
        return description;
    }

    @NonNull
    public String getCategory() {
        return category;
    }

    @NonNull
    public String getUrl() {
        return url;
    }
}
