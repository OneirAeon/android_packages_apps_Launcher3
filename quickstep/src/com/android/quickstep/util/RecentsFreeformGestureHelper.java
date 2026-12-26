/*
 * Copyright (C) 2026 OneirAeon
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
package com.android.quickstep.util;

import static android.app.WindowConfiguration.WINDOWING_MODE_FREEFORM;

import android.app.ActivityManager.RunningTaskInfo;
import android.app.ActivityOptions;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.launcher3.R;
import com.android.launcher3.Utilities;
import com.android.launcher3.statemanager.StatefulActivity;
import com.android.launcher3.views.BaseDragLayer;
import com.android.quickstep.TopTaskTracker;
import com.android.systemui.shared.system.ActivityManagerWrapper;

/**
 * Helper for triggering freeform mode when swiping up past a threshold from an open app.
 */
public final class RecentsFreeformGestureHelper {

    private static final String TAG = "RecentsFreeformGesture";

    public static final String KEY_ENABLED = "recents_freeform_gesture_enabled";
    public static final String KEY_THRESHOLD = "recents_freeform_gesture_threshold";
    public static final String KEY_METHOD = "recents_freeform_gesture_method";

    public static final int DEFAULT_THRESHOLD_PERCENT = 60;
    public static final int MIN_THRESHOLD_PERCENT = 35;
    public static final int MAX_THRESHOLD_PERCENT = 85;

    public static final int METHOD_LMO = 0;
    public static final int METHOD_NATIVE = 1;

    private static final String LMO_FREEFORM_PACKAGE = "com.libremobileos.freeform";
    private static final String LMO_ACTION_START_FREEFORM =
            "com.libremobileos.freeform.START_FREEFORM";
    private static final String LMO_PERMISSION_START_FREEFORM =
            "com.libremobileos.permission.START_FREEFORM";

    private static final String INDICATOR_TAG = "recents_freeform_gesture_pill";

    private RecentsFreeformGestureHelper() {}

    public static boolean isEnabled(@NonNull Context context) {
        return Settings.System.getInt(context.getContentResolver(), KEY_ENABLED, 0) == 1;
    }

    public static float getThresholdFraction(@NonNull Context context) {
        int raw = Settings.System.getInt(
                context.getContentResolver(), KEY_THRESHOLD, DEFAULT_THRESHOLD_PERCENT);
        int clamped = Math.max(MIN_THRESHOLD_PERCENT, Math.min(MAX_THRESHOLD_PERCENT, raw));
        return clamped / 100f;
    }

    public static int getMethod(@NonNull Context context) {
        return Settings.System.getInt(context.getContentResolver(), KEY_METHOD, METHOD_LMO);
    }

    public static boolean canTriggerForTask(@Nullable TopTaskTracker.CachedTaskInfo cachedTask) {
        if (cachedTask == null) {
            return false;
        }
        RunningTaskInfo topTask = cachedTask.getTopTask();
        if (topTask == null || topTask.taskId < 0) {
            return false;
        }
        return !cachedTask.isHomeTask()
                && !cachedTask.isRecentsTask()
                && !cachedTask.isFreeformTask();
    }

    public static void updateIndicator(@Nullable StatefulActivity<?> activity, boolean show) {
        if (activity == null) {
            return;
        }
        BaseDragLayer<?> dragLayer = activity.getDragLayer();
        if (dragLayer == null) {
            return;
        }
        View existing = dragLayer.findViewWithTag(INDICATOR_TAG);
        if (show) {
            View pill = existing != null ? existing : createIndicatorPill(activity, dragLayer);
            if (pill.getParent() == null) {
                BaseDragLayer.LayoutParams lp = new BaseDragLayer.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.gravity = Gravity.TOP | Gravity.END;
                lp.topMargin = getStatusBarInset(dragLayer) + Math.round(Utilities.dpToPx(20f));
                lp.setMarginEnd(Math.round(Utilities.dpToPx(20f)));
                lp.ignoreInsets = true;
                dragLayer.addView(pill, lp);
                pill.setAlpha(0f);
                pill.setScaleX(0.88f);
                pill.setScaleY(0.88f);
                pill.setTranslationY(-Utilities.dpToPx(12f));
            }
            pill.animate().cancel();
            pill.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .translationY(0f)
                    .setDuration(180)
                    .start();
        } else if (existing != null) {
            removeIndicatorAnimated(dragLayer, existing);
        }
    }

    public static void hideIndicator(@Nullable StatefulActivity<?> activity) {
        if (activity == null) {
            return;
        }
        BaseDragLayer<?> dragLayer = activity.getDragLayer();
        if (dragLayer == null) {
            return;
        }
        View existing = dragLayer.findViewWithTag(INDICATOR_TAG);
        if (existing != null) {
            removeIndicatorAnimated(dragLayer, existing);
        }
    }

    private static void removeIndicatorAnimated(BaseDragLayer<?> dragLayer, View pill) {
        pill.animate().cancel();
        pill.animate()
                .alpha(0f)
                .scaleX(0.9f)
                .scaleY(0.9f)
                .translationY(-Utilities.dpToPx(10f))
                .setDuration(130)
                .withEndAction(() -> {
                    if (pill.getParent() == dragLayer) {
                        dragLayer.removeView(pill);
                    }
                })
                .start();
    }

    private static int getStatusBarInset(View view) {
        WindowInsets insets = view.getRootWindowInsets();
        if (insets != null) {
            return insets.getInsets(WindowInsets.Type.statusBars()).top;
        }
        return Math.round(Utilities.dpToPx(24f));
    }

    private static View createIndicatorPill(Context context, ViewGroup parent) {
        LinearLayout pill = new LinearLayout(context);
        pill.setTag(INDICATOR_TAG);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);

        int padH = Math.round(Utilities.dpToPx(16f));
        int padV = Math.round(Utilities.dpToPx(10f));
        pill.setPadding(padH, padV, padH, padV);
        pill.setElevation(Utilities.dpToPx(6f));

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(Utilities.dpToPx(24f));
        bg.setColor(Color.argb(235, 240, 244, 250));
        pill.setBackground(bg);

        ImageView icon = new ImageView(context);
        int iconSize = Math.round(Utilities.dpToPx(18f));
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.setMarginEnd(Math.round(Utilities.dpToPx(8f)));
        icon.setImageResource(R.drawable.ic_caption_desktop_button_foreground);
        icon.setImageTintList(ColorStateList.valueOf(Color.rgb(24, 28, 32)));
        pill.addView(icon, iconLp);

        TextView label = new TextView(context);
        label.setText(R.string.recent_task_option_freeform);
        label.setTextColor(Color.rgb(24, 28, 32));
        label.setTextSize(14f);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setSingleLine(true);
        pill.addView(label);

        return pill;
    }

    public static void launchTaskInFreeform(
            @NonNull Context context, @NonNull TopTaskTracker.CachedTaskInfo cachedTask) {
        RunningTaskInfo topTask = cachedTask.getTopTask();
        if (topTask == null || topTask.taskId < 0) {
            return;
        }
        int method = getMethod(context);
        if (method == METHOD_LMO) {
            if (launchWithLmoFreeform(context, topTask)) {
                return;
            }
            Log.w(TAG, "LMOFreeform launch failed, falling back to native freeform");
        }
        launchWithNativeFreeform(context, topTask.taskId);
    }

    private static boolean launchWithLmoFreeform(
            @NonNull Context context, @NonNull RunningTaskInfo topTask) {
        ComponentName component = topTask.topActivity != null
                ? topTask.topActivity
                : topTask.baseActivity;
        String packageName = component != null ? component.getPackageName() : null;
        String activityName = component != null ? component.getClassName() : null;
        if (packageName == null || activityName == null) {
            return false;
        }
        try {
            Intent intent = new Intent(LMO_ACTION_START_FREEFORM);
            intent.setPackage(LMO_FREEFORM_PACKAGE);
            intent.putExtra("packageName", packageName);
            intent.putExtra("activityName", activityName);
            intent.putExtra("userId", topTask.userId);
            intent.putExtra("taskId", topTask.taskId);
            context.sendBroadcast(intent, LMO_PERMISSION_START_FREEFORM);
            return true;
        } catch (Exception e) {
            Log.w(TAG, "Failed to broadcast START_FREEFORM", e);
            return false;
        }
    }

    private static boolean launchWithNativeFreeform(@NonNull Context context, int taskId) {
        try {
            DisplayMetrics dm = context.getResources().getDisplayMetrics();
            int width = Math.round(dm.widthPixels * 0.75f);
            int height = Math.round(dm.heightPixels * 0.55f);
            int left = (dm.widthPixels - width) / 2;
            int top = (dm.heightPixels - height) / 2;

            ActivityOptions options = ActivityOptions.makeBasic();
            options.setLaunchWindowingMode(WINDOWING_MODE_FREEFORM);
            options.setLaunchBounds(new Rect(left, top, left + width, top + height));
            return ActivityManagerWrapper.getInstance().startActivityFromRecents(taskId, options);
        } catch (Exception e) {
            Log.w(TAG, "Failed to start task in native freeform", e);
            return false;
        }
    }
}
