/*
 * Copyright (C) 2023 The Android Open Source Project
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

package com.android.quickstep.inputconsumers;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;

import androidx.annotation.Nullable;

import com.android.launcher3.R;
import com.android.launcher3.util.ResourceBasedOverride;
import com.android.launcher3.util.VibratorWrapper;
import com.android.quickstep.NavHandle;
import com.android.quickstep.SystemUiProxy;

/**
 * Class for extending nav handle long press behavior (Circle to Search / Contextual Search).
 */
public class NavHandleLongPressHandler implements ResourceBasedOverride {

    private static final String SEARCH_PRESS_HOLD_NAV_HANDLE_ENABLED =
            "search_press_hold_nav_handle_enabled";
    private static final String GOOGLE_SEARCH_PKG = "com.google.android.googlequicksearchbox";
    private static final int ENTRYPOINT_LONG_PRESS_NAV_HANDLE = 1;
    private static final int INVOCATION_TYPE_HOME_BUTTON_LONG_PRESS = 5;

    @Nullable
    private Context mContext;

    public NavHandleLongPressHandler() {}

    public NavHandleLongPressHandler(Context context) {
        mContext = context.getApplicationContext();
    }

    /** Creates NavHandleLongPressHandler as specified by overrides */
    public static NavHandleLongPressHandler newInstance(Context context) {
        NavHandleLongPressHandler handler = Overrides.getObject(
                NavHandleLongPressHandler.class, context,
                R.string.nav_handle_long_press_handler_class);
        if (handler.mContext == null) {
            handler.mContext = context.getApplicationContext();
        }
        return handler;
    }

    private boolean isCircleToSearchEnabled() {
        if (mContext == null) {
            return false;
        }
        if (Settings.Secure.getInt(mContext.getContentResolver(),
                SEARCH_PRESS_HOLD_NAV_HANDLE_ENABLED, 1) != 1) {
            return false;
        }
        try {
            mContext.getPackageManager().getPackageInfo(GOOGLE_SEARCH_PKG, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /**
     * Called when nav handle is long pressed to get the Runnable that should be executed by the
     * caller to invoke long press behavior. If null is returned that means long press couldn't be
     * handled.
     *
     * @param navHandle to handle this long press
     */
    public @Nullable Runnable getLongPressRunnable(NavHandle navHandle) {
        if (!isCircleToSearchEnabled() || mContext == null) {
            return null;
        }
        final Context appContext = mContext;
        return () -> {
            Bundle args = new Bundle();
            args.putInt("omni.entry_point", ENTRYPOINT_LONG_PRESS_NAV_HANDLE);
            args.putBoolean("omni.enable_cs_helper", true);
            args.putBoolean("omni.enable_vis", true);
            args.putLong("invocation_time_ms", SystemClock.elapsedRealtime());
            args.putInt("invocation_type", INVOCATION_TYPE_HOME_BUTTON_LONG_PRESS);
            SystemUiProxy.INSTANCE.get(appContext).startAssistant(args);
            VibratorWrapper vibrator = VibratorWrapper.INSTANCE.get(appContext);
            vibrator.cancelVibrate();
            vibrator.vibrateForSearchHint();
        };
    }

    /**
     * Called when nav handle gesture starts.
     *
     * @param navHandle to handle the animation for this touch
     */
    public void onTouchStarted(NavHandle navHandle) {
        if (isCircleToSearchEnabled()) {
            navHandle.animateNavBarLongPress(true, true, 200L);
        }
    }

    /**
     * Called when nav handle gesture is finished by the user lifting their finger or the system
     * cancelling the touch for some other reason.
     *
     * @param navHandle to handle the animation for this touch
     * @param reason why the touch ended
     */
    public void onTouchFinished(NavHandle navHandle, String reason) {
        if (isCircleToSearchEnabled()) {
            navHandle.animateNavBarLongPress(false, true, 200L);
        }
    }
}
