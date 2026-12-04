package io.jenkins.plugins.smartsearch.engine;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.model.Computer;
import hudson.model.Executor;
import hudson.model.Item;
import hudson.model.Job;
import hudson.model.Queue;
import hudson.model.Run;
import hudson.model.User;
import hudson.model.UserProperty;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import jenkins.model.Jenkins;
import net.sf.json.JSONArray;
import net.sf.json.JSONObject;

/**
 * Provides a fast, live, ACL-filtered operational pulse for the zero-query Command Palette:
 * currently running builds, queued items, and the user's starred/favorite Jenkins jobs.
 */
public final class SmartSearchPulseService {

    private SmartSearchPulseService() {}

    @NonNull
    public static JSONObject collectPulse(@NonNull Jenkins jenkins) {
        jenkins.checkPermission(Jenkins.READ);

        JSONArray runningArr = new JSONArray();
        Set<String> seenRuns = new LinkedHashSet<>();

        for (Computer computer : jenkins.getComputers()) {
            boolean canSeeNode = SmartSearchPermissionHelper.canViewAgent(jenkins, computer);
            String nodeName = (computer instanceof Jenkins.MasterComputer || computer.getName().isEmpty())
                    ? "(built-in)"
                    : computer.getDisplayName();

            for (Executor executor : computer.getAllExecutors()) {
                if (!executor.isBusy()) {
                    continue;
                }
                Queue.Executable exec = executor.getCurrentExecutable();
                if (exec instanceof Run<?, ?>) {
                    Run<?, ?> run = (Run<?, ?>) exec;
                    Job<?, ?> parent = run.getParent();
                    if (!parent.hasPermission(Item.READ) || !run.hasPermission(Item.READ)) {
                        continue;
                    }
                    String key = parent.getFullName() + "#" + run.getNumber();
                    if (!seenRuns.add(key)) {
                        continue;
                    }
                    long elapsedMs = Math.max(0L, System.currentTimeMillis() - run.getStartTimeInMillis());
                    JSONObject obj = new JSONObject();
                    obj.put("jobName", parent.getDisplayName());
                    obj.put("fullName", parent.getFullName());
                    obj.put("buildNumber", run.getNumber());
                    obj.put("url", run.getUrl());
                    obj.put("consoleUrl", run.getUrl() + "console");
                    obj.put("elapsedHuman", formatDuration(elapsedMs));
                    obj.put("agentName", canSeeNode ? nodeName : "");
                    runningArr.add(obj);
                }
            }
        }

        JSONArray queuedArr = new JSONArray();
        Queue queue = jenkins.getQueue();
        for (Queue.Item qItem : queue.getItems()) {
            if (qItem == null) {
                continue;
            }
            Queue.Task task = qItem.task;
            if (task instanceof Item && !((Item) task).hasPermission(Item.READ)) {
                continue;
            }
            if (!(task instanceof Item) && !jenkins.hasPermission(Jenkins.ADMINISTER)) {
                continue;
            }
            long waitMs = Math.max(0L, System.currentTimeMillis() - qItem.getInQueueSince());
            String url = (task instanceof Item) ? ((Item) task).getUrl() : "";
            String why = qItem.getWhy();
            JSONObject obj = new JSONObject();
            obj.put("id", qItem.getId());
            obj.put("name", task.getDisplayName());
            obj.put("fullName", task instanceof Item ? ((Item) task).getFullName() : task.getDisplayName());
            obj.put("url", url);
            obj.put("why", why != null ? why : "Waiting in build queue");
            obj.put("waitHuman", formatDuration(waitMs));
            queuedArr.add(obj);
            if (queuedArr.size() >= 6) {
                break;
            }
        }

        JSONArray favoritesArr = collectUserFavorites(jenkins);

        JSONObject root = new JSONObject();
        root.put("running", runningArr);
        root.put("queued", queuedArr);
        root.put("favorites", favoritesArr);
        return root;
    }

    @NonNull
    private static JSONArray collectUserFavorites(@NonNull Jenkins jenkins) {
        JSONArray arr = new JSONArray();
        User current = User.current();
        if (current == null) {
            return arr;
        }
        try {
            List<String> favoriteFullNames = new ArrayList<>();
            for (UserProperty prop : current.getAllProperties()) {
                if (prop == null) {
                    continue;
                }
                if (prop.getClass().getName().endsWith(".FavoriteUserProperty")) {
                    Method getAll = prop.getClass().getMethod("getAllFavorites");
                    Object result = getAll.invoke(prop);
                    if (result instanceof Iterable<?>) {
                        for (Object entry : (Iterable<?>) result) {
                            if (entry instanceof String) {
                                favoriteFullNames.add((String) entry);
                            }
                        }
                    }
                    break;
                }
            }
            for (String fullName : favoriteFullNames) {
                Item item = jenkins.getItemByFullName(fullName);
                if (item == null || !item.hasPermission(Item.READ)) {
                    continue;
                }
                JSONObject obj = new JSONObject();
                obj.put("fullName", item.getFullName());
                obj.put("displayName", item.getDisplayName());
                obj.put("url", item.getUrl());
                if (item instanceof Job<?, ?>) {
                    Job<?, ?> job = (Job<?, ?>) item;
                    Run<?, ?> last = job.getLastBuild();
                    obj.put("lastBuildNumber", last != null ? last.getNumber() : 0);
                    obj.put("canViewConsole", SmartSearchPermissionHelper.canViewLatestConsole(item));
                } else {
                    obj.put("lastBuildNumber", 0);
                    obj.put("canViewConsole", false);
                }
                arr.add(obj);
                if (arr.size() >= 6) {
                    break;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Optional favorite plugin not installed or incompatible
        }
        return arr;
    }

    @NonNull
    private static String formatDuration(long ms) {
        long sec = ms / 1000L;
        if (sec < 60) {
            return sec + "s";
        }
        long min = sec / 60;
        long remSec = sec % 60;
        if (min < 60) {
            return min + "m " + remSec + "s";
        }
        long hr = min / 60;
        long remMin = min % 60;
        return hr + "h " + remMin + "m";
    }
}
