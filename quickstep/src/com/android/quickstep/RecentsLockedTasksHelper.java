/*
 * Copyright (C) 2026 IzumiYouka / OneirAeon
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.quickstep;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import androidx.annotation.Nullable;

import com.android.quickstep.views.TaskView;
import com.android.systemui.shared.recents.model.Task;

import java.util.HashSet;
import java.util.Set;

/**
 * Persists package names locked in Recents Overview so they are protected from Clear all
 * and upward swipe dismissal until unlocked.
 */
public final class RecentsLockedTasksHelper {

    private static final String PREFS_NAME = "recents_locked_tasks";
    private static final String KEY_LOCKED_PACKAGES = "locked_packages";

    private static Set<String> sLockedCache;

    private RecentsLockedTasksHelper() {}

    private static SharedPreferences getPrefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static Set<String> getLockedSet(Context context) {
        if (sLockedCache == null) {
            Set<String> stored = getPrefs(context).getStringSet(KEY_LOCKED_PACKAGES, null);
            sLockedCache = stored != null ? new HashSet<>(stored) : new HashSet<>();
        }
        return sLockedCache;
    }

    public static synchronized boolean isPackageLocked(Context context, @Nullable String pkg) {
        if (context == null || TextUtils.isEmpty(pkg)) {
            return false;
        }
        return getLockedSet(context).contains(pkg);
    }

    public static synchronized void setPackageLocked(
            Context context, @Nullable String pkg, boolean locked) {
        if (context == null || TextUtils.isEmpty(pkg)) {
            return;
        }
        Set<String> set = getLockedSet(context);
        boolean changed = locked ? set.add(pkg) : set.remove(pkg);
        if (changed) {
            getPrefs(context).edit()
                    .putStringSet(KEY_LOCKED_PACKAGES, new HashSet<>(set))
                    .apply();
        }
    }

    @Nullable
    public static String getPrimaryPackage(@Nullable TaskView taskView) {
        if (taskView == null) {
            return null;
        }
        Task task = taskView.getTask();
        if (task == null || task.key == null) {
            return null;
        }
        return task.key.getPackageName();
    }

    public static boolean isTaskViewLocked(@Nullable TaskView taskView) {
        if (taskView == null) {
            return false;
        }
        Context context = taskView.getContext();
        TaskView.TaskIdAttributeContainer[] containers = taskView.getTaskIdAttributeContainers();
        if (containers != null) {
            for (TaskView.TaskIdAttributeContainer container : containers) {
                if (container == null) {
                    continue;
                }
                Task task = container.getTask();
                if (task != null && task.key != null
                        && isPackageLocked(context, task.key.getPackageName())) {
                    return true;
                }
            }
        }
        return isPackageLocked(context, getPrimaryPackage(taskView));
    }

    /**
     * Toggles lock state for the given TaskView (for split-screen tasks, applies the same
     * target state to all tasks in the container). Returns the new locked state.
     */
    public static synchronized boolean toggleLock(Context context, @Nullable TaskView taskView) {
        if (context == null || taskView == null) {
            return false;
        }
        boolean targetLocked = !isTaskViewLocked(taskView);
        TaskView.TaskIdAttributeContainer[] containers = taskView.getTaskIdAttributeContainers();
        boolean updatedAny = false;
        if (containers != null) {
            for (TaskView.TaskIdAttributeContainer container : containers) {
                if (container == null) {
                    continue;
                }
                Task task = container.getTask();
                if (task != null && task.key != null) {
                    String pkg = task.key.getPackageName();
                    if (!TextUtils.isEmpty(pkg)) {
                        setPackageLocked(context, pkg, targetLocked);
                        updatedAny = true;
                    }
                }
            }
        }
        if (!updatedAny) {
            setPackageLocked(context, getPrimaryPackage(taskView), targetLocked);
        }
        return targetLocked;
    }
}
