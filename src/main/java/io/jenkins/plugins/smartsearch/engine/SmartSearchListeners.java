package io.jenkins.plugins.smartsearch.engine;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.model.Computer;
import hudson.model.Item;
import hudson.model.Job;
import hudson.model.Run;
import hudson.model.TaskListener;
import hudson.model.listeners.ItemListener;
import hudson.model.listeners.RunListener;
import hudson.slaves.ComputerListener;

/**
 * Keeps {@link SmartSearchIndexService} synchronized in real time when jobs are created,
 * reconfigured, renamed, deleted, built, or when build agents connect/change configuration.
 */
public final class SmartSearchListeners {

    private SmartSearchListeners() {}

    @Extension
    public static class SearchItemListener extends ItemListener {

        @Override
        public void onLoaded() {
            SmartSearchIndexService.get().rebuildIndex();
        }

        @Override
        public void onCreated(Item item) {
            SmartSearchIndexService.get().indexItem(item);
        }

        @Override
        public void onUpdated(Item item) {
            SmartSearchIndexService.get().indexItem(item);
        }

        @Override
        public void onDeleted(Item item) {
            if (item != null) {
                SmartSearchIndexService.get().removeItem(item.getFullName());
            }
        }

        @Override
        public void onLocationChanged(Item item, String oldFullName, String newFullName) {
            if (item != null && oldFullName != null && newFullName != null) {
                SmartSearchIndexService.get().handleLocationChanged(oldFullName, newFullName, item);
            }
        }
    }

    @Extension
    public static class SearchRunListener extends RunListener<Run<?, ?>> {

        @Override
        public void onStarted(Run<?, ?> r, TaskListener listener) {
            if (r != null) {
                Job<?, ?> parent = r.getParent();
                SmartSearchIndexService.get().indexItem(parent);
            }
        }

        @Override
        public void onCompleted(Run<?, ?> r, @NonNull TaskListener listener) {
            if (r != null) {
                // Re-index job status and any BuildData SCM URLs discovered during execution
                Job<?, ?> parent = r.getParent();
                SmartSearchIndexService.get().indexItem(parent);
            }
        }
    }

    @Extension
    public static class SearchComputerListener extends ComputerListener {

        @Override
        public void onOnline(Computer c, TaskListener listener) {
            SmartSearchIndexService.get().updateAgentCache(c);
        }

        @Override
        public void onConfigurationChange() {
            SmartSearchIndexService.get().ensureInitialized();
        }
    }
}
