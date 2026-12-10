// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/inputmethodservice/SoftInputWindow.java (Apache License 2.0); annotations removed.
// The window's states as AOSP's, with show() adding the window (AOSP shows it once at setToken, invisible, and
// lets the IME insets animation reveal it) and hide() hiding it.
/*
 * Copyright (C) 2007-2008 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */

package android.inputmethodservice;

import android.app.Dialog;
import android.os.IBinder;
import android.util.Log;
import android.view.KeyEvent;
import android.view.WindowManager;

/**
 * A {@link SoftInputWindow} is a {@link Dialog} that is intended to be used for a top-level input method window.
 * It will be displayed along the edge of the screen, moving the application user interface away from it so that
 * the focused item is always visible.
 */
final class SoftInputWindow extends Dialog {
    private static final String TAG = "SoftInputWindow";

    private final KeyEvent.DispatcherState mDispatcherState;
    private final InputMethodService mService;

    private static final int TOKEN_PENDING = 0, TOKEN_SET = 1, SHOWN_AT_LEAST_ONCE = 2, REJECTED_AT_LEAST_ONCE = 3,
            DESTROYED = 4;
    private int mWindowState = TOKEN_PENDING;

    /** Set the window token for the window: only once. */
    void setToken(IBinder token) {
        switch (mWindowState) {
            case TOKEN_PENDING:
                // Normal scenario.  Nothing to worry about.
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.token = token;
                getWindow().setAttributes(lp);
                mWindowState = TOKEN_SET;
                return;
            case TOKEN_SET:
            case SHOWN_AT_LEAST_ONCE:
            case REJECTED_AT_LEAST_ONCE:
                throw new IllegalStateException("setToken can be called only once");
            case DESTROYED:
                // Just ignore.  Since there are multiple event queues from the token is issued in the system
                // server to the timing when it arrives here, it can be delivered after the is already destroyed.
                // No one should be blamed because of such an unfortunate but possible scenario.
                Log.i(TAG, "Ignoring setToken() because window is already destroyed.");
                return;
            default:
                throw new IllegalStateException("Unexpected state=" + mWindowState);
        }
    }

    SoftInputWindow(InputMethodService service, int theme, KeyEvent.DispatcherState dispatcherState) {
        super(service, theme);
        mService = service;
        mDispatcherState = dispatcherState;
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        mDispatcherState.reset();
    }

    @Override
    public void show() {
        switch (mWindowState) {
            case TOKEN_PENDING:
                throw new IllegalStateException("Window token is not set yet.");
            case TOKEN_SET:
            case SHOWN_AT_LEAST_ONCE:
                // Normal scenario.  Nothing to worry about.
                try {
                    super.show();
                    mWindowState = SHOWN_AT_LEAST_ONCE;
                } catch (WindowManager.BadTokenException | WindowManager.InvalidDisplayException e) {
                    // Just ignore this exception.  Since show() can be requested from other components such as
                    // the system and there could be multiple event queues before the request finally arrives
                    // here, the system may have already invalidated the window token attached to our window.  In
                    // such a scenario, receiving BadTokenException here is an expected behavior.  We just ignore
                    // it and update the state so that we do not touch this window later.
                    Log.i(TAG, "Probably the IME window token is already invalidated. show() does nothing.");
                    mWindowState = REJECTED_AT_LEAST_ONCE;
                }
                return;
            case REJECTED_AT_LEAST_ONCE:
                // Just ignore.  In general we cannot completely avoid this kind of race condition.
                Log.i(TAG, "Not trying to call show() because it was already rejected once.");
                return;
            case DESTROYED:
                // Just ignore.  In general we cannot completely avoid this kind of race condition.
                Log.i(TAG, "Ignoring show() because the window is already destroyed.");
                return;
            default:
                throw new IllegalStateException("Unexpected state=" + mWindowState);
        }
    }

    void dismissForDestroyIfNecessary() {
        switch (mWindowState) {
            case TOKEN_PENDING:
            case TOKEN_SET:
                // nothing to do because the window has never been shown.
                mWindowState = DESTROYED;
                return;
            case SHOWN_AT_LEAST_ONCE:
                // Disable window animations to make sure that this window no longer shows up after the input
                // method is unbound.
                try {
                    getWindow().setWindowAnimations(0);
                    dismiss();
                } catch (WindowManager.BadTokenException e) {
                    // Just ignore this exception.  Since show() can be requested from other components such as
                    // the system and there could be multiple event queues before the request finally arrives
                    // here, the system may have already invalidated the window token attached to our window.  In
                    // such a scenario, receiving BadTokenException here is an expected behavior.  We just ignore
                    // it and update the state so that we do not touch this window later.
                    Log.i(TAG, "Probably the IME window token is already invalidated. No need to dismiss it.");
                }
                // Either way, consider that the window is destroyed.
                mWindowState = DESTROYED;
                return;
            case REJECTED_AT_LEAST_ONCE:
                // Just ignore.  In general we cannot completely avoid this kind of race condition.
                Log.i(TAG, "Not trying to dismiss the window because it is most likely unnecessary.");
                // Anyway, consider that the window is destroyed.
                mWindowState = DESTROYED;
                return;
            case DESTROYED:
                throw new IllegalStateException("dismissForDestroyIfNecessary can be called only once");
            default:
                throw new IllegalStateException("Unexpected state=" + mWindowState);
        }
    }
}
