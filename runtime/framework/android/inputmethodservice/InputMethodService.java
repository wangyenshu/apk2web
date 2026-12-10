// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/inputmethodservice/InputMethodService.java (Apache License 2.0); annotations removed.
// Trimmed to the public API and its state machine (input started, views started, window shown, fullscreen and
// extract mode, candidates): the system's side (InputMethodPrivilegedOperations) is a2w.Imes, there is no stylus,
// navigation bar, inline suggestion session or IME tracing, and the window's insets are computed for a2w.Imes on
// layout instead of through the hidden OnComputeInternalInsetsListener.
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

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.app.Dialog;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.graphics.Region;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.ResultReceiver;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.InputType;
import android.text.Layout;
import android.text.Spannable;
import android.text.TextUtils;
import android.text.method.MovementMethod;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.CompletionInfo;
import android.view.inputmethod.CursorAnchorInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.view.inputmethod.InlineSuggestionsResponse;
import android.view.inputmethod.InputBinding;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethod;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import a2w.jdk.FileDescriptor;
import java.io.PrintWriter;
import java.time.Duration;

/**
 * InputMethodService provides a standard implementation of an InputMethod, which final implementations can derive
 * from and customize.
 */
public class InputMethodService extends AbstractInputMethodService {
    static final String TAG = "InputMethodService";

    private static final long STYLUS_HANDWRITING_IDLE_TIMEOUT_MS = 10000;
    private static final long STYLUS_HANDWRITING_IDLE_TIMEOUT_MAX_MS = STYLUS_HANDWRITING_IDLE_TIMEOUT_MS * 3;

    public static final int BACK_DISPOSITION_DEFAULT = 0;
    @Deprecated
    public static final int BACK_DISPOSITION_WILL_NOT_DISMISS = 1;
    @Deprecated
    public static final int BACK_DISPOSITION_WILL_DISMISS = 2;
    public static final int BACK_DISPOSITION_ADJUST_NOTHING = 3;
    private static final int BACK_DISPOSITION_MIN = BACK_DISPOSITION_DEFAULT;
    private static final int BACK_DISPOSITION_MAX = BACK_DISPOSITION_ADJUST_NOTHING;

    /** (hidden) the window status the IME reports: active, visible */
    public static final int IME_ACTIVE = 0x1;
    public static final int IME_VISIBLE = 0x2;
    public static final int IME_INVISIBLE = 0x4;

    /** (hidden in AOSP's layout, input_method.xml) the area the extract and candidates frames share */
    private static final int FULLSCREEN_AREA_ID = 0x0102ff10;

    InputMethodManager mImm;
    private int mTheme = 0;

    LayoutInflater mInflater;
    TypedArray mThemeAttrs;
    View mRootView;
    SoftInputWindow mWindow;
    boolean mInitialized;
    boolean mViewsCreated;
    // IMPORTANT: should be accessed via isInputViewShown() instead of directly referencing it.
    boolean mDecorViewVisible;
    boolean mDecorViewWasVisible;
    boolean mInShowWindow;
    // True if the IME window is visible (as AOSP's mWindowVisible).
    boolean mWindowVisible;

    ViewGroup mFullscreenArea;
    FrameLayout mExtractFrame;
    FrameLayout mCandidatesFrame;
    FrameLayout mInputFrame;

    IBinder mToken;

    InputBinding mInputBinding;
    InputConnection mInputConnection;
    boolean mInputStarted;
    boolean mInputViewStarted;
    boolean mCandidatesViewStarted;
    InputConnection mStartedInputConnection;
    EditorInfo mInputEditorInfo;

    int mShowInputFlags;
    boolean mShowInputRequested;
    boolean mLastShowInputRequested;
    int mCandidatesVisibility;
    CompletionInfo[] mCurCompletions;

    boolean mFullscreenApplied;
    boolean mIsFullscreen;
    View mExtractView;
    boolean mExtractViewHidden;
    ExtractEditText mExtractEditText;
    ViewGroup mExtractAccessories;
    View mExtractAction;
    ExtractedText mExtractedText;
    int mExtractedToken;

    View mInputView;
    boolean mIsInputViewShown;

    int mStatusIcon;

    int mBackDisposition;

    private boolean mDestroyed;
    private boolean mLastWasInFullscreenMode;

    private long mStylusHwSessionsTimeout = STYLUS_HANDWRITING_IDLE_TIMEOUT_MS;
    private boolean mHandwriting;

    final Insets mTmpInsets = new Insets();
    final int[] mTmpLocation = new int[2];

    final View.OnClickListener mActionClickListener = v -> {
        final EditorInfo ei = getCurrentInputEditorInfo();
        final InputConnection ic = getCurrentInputConnection();
        if (ei != null && ic != null) {
            if (ei.actionId != 0) {
                ic.performEditorAction(ei.actionId);
            } else if ((ei.imeOptions & EditorInfo.IME_MASK_ACTION) != EditorInfo.IME_ACTION_NONE) {
                ic.performEditorAction(ei.imeOptions & EditorInfo.IME_MASK_ACTION);
            }
        }
    };

    // the runtime's: the insets of the window's layout go to the system's side (AOSP's mInsetsComputer)
    private final ViewTreeObserver.OnGlobalLayoutListener mInsetsComputer = () -> a2w.Imes.imeLayoutChanged(this);

    /**
     * Concrete implementation of {@link AbstractInputMethodService.AbstractInputMethodImpl} that provides all of
     * the standard behavior for an input method.
     */
    public class InputMethodImpl extends AbstractInputMethodImpl {

        private boolean mSystemCallingShowSoftInput;
        private boolean mSystemCallingHideSoftInput;

        public InputMethodImpl() {
            super();
        }
        /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
        public InputMethodImpl(a2w.Hidden hidden) {
            super();
        }

        /** Take care of attaching the given window token provided by the system. */
        @Override
        public void attachToken(IBinder token) {
            if (mToken != null) {
                throw new IllegalStateException("attachToken() must be called at most once. token=" + token);
            }
            mToken = token;
            mWindow.setToken(token);
        }

        /** Handle a new input binding, calling InputMethodService#onBindInput when done. */
        @Override
        public void bindInput(InputBinding binding) {
            mInputBinding = binding;
            mInputConnection = binding.getConnection();
            reportFullscreenMode();
            initialize();
            onBindInput();
        }

        /** Clear the current input binding. */
        @Override
        public void unbindInput() {
            onUnbindInput();
            mInputBinding = null;
            mInputConnection = null;
        }

        @Override
        public void startInput(InputConnection ic, EditorInfo editorInfo) {
            doStartInput(ic, editorInfo, false);
        }

        @Override
        public void restartInput(InputConnection ic, EditorInfo editorInfo) {
            doStartInput(ic, editorInfo, true);
        }

        /** (hidden) the system hides the window: hideSoftInput as the system calls it */
        public final void a2w$systemHide(int flags, ResultReceiver resultReceiver) {
            mSystemCallingHideSoftInput = true;
            try {
                hideSoftInput(flags, resultReceiver);
            } finally {
                mSystemCallingHideSoftInput = false;
            }
        }

        /** Handle a request by the system to hide the soft input area. */
        @Override
        public void hideSoftInput(int flags, ResultReceiver resultReceiver) {
            if (getApplicationInfo().targetSdkVersion >= Build.VERSION_CODES.R && !mSystemCallingHideSoftInput) {
                Log.e(TAG, "IME shouldn't call hideSoftInput on itself. Use requestHideSelf(int) itself");
                return;
            }
            final boolean wasVisible = isInputViewShown();
            mShowInputFlags = 0;
            mShowInputRequested = false;
            hideWindow();
            final boolean isVisible = isInputViewShown();
            final boolean visibilityChanged = isVisible != wasVisible;
            if (resultReceiver != null) {
                resultReceiver.send(visibilityChanged
                        ? InputMethodManager.RESULT_HIDDEN
                        : (wasVisible ? InputMethodManager.RESULT_UNCHANGED_SHOWN
                                : InputMethodManager.RESULT_UNCHANGED_HIDDEN), null);
            }
        }

        /** (hidden) the system shows the window: showSoftInput as the system calls it */
        public final void a2w$systemShow(int flags, ResultReceiver resultReceiver) {
            mSystemCallingShowSoftInput = true;
            try {
                showSoftInput(flags, resultReceiver);
            } finally {
                mSystemCallingShowSoftInput = false;
            }
        }

        /** Handle a request by the system to show the soft input area. */
        @Override
        public void showSoftInput(int flags, ResultReceiver resultReceiver) {
            if (getApplicationInfo().targetSdkVersion >= Build.VERSION_CODES.R && !mSystemCallingShowSoftInput) {
                Log.e(TAG, "IME shouldn't call showSoftInput on itself. Use requestShowSelf(int) itself");
                return;
            }
            final boolean wasVisible = isInputViewShown();
            if (dispatchOnShowInputRequested(flags, false)) {
                showWindow(true);
            }
            setImeWindowStatus(mapToImeWindowStatus(), mBackDisposition);
            final boolean isVisible = isInputViewShown();
            final boolean visibilityChanged = isVisible != wasVisible;
            if (resultReceiver != null) {
                resultReceiver.send(visibilityChanged
                        ? InputMethodManager.RESULT_SHOWN
                        : (wasVisible ? InputMethodManager.RESULT_UNCHANGED_SHOWN
                                : InputMethodManager.RESULT_UNCHANGED_HIDDEN), null);
            }
        }

        @Override
        public void changeInputMethodSubtype(InputMethodSubtype subtype) {
            dispatchOnCurrentInputMethodSubtypeChanged(subtype);
        }
    }

    /**
     * Called when an autofill session starts on the field this input method serves: the inline suggestions request
     * (sizes and style of the suggestions it shows), or null for none (a2w.InlineSuggestions).
     */
    /** (runtime) whether the input view has started (inline suggestions wait for it) */
    public boolean a2w$inputViewStarted() { return mInputViewStarted; }

    public InlineSuggestionsRequest onCreateInlineSuggestionsRequest(Bundle uiExtras) {
        return null;
    }

    /** Called with the autofill service's inline suggestions for the field (an empty response clears them); true if shown. */
    public boolean onInlineSuggestionsResponse(InlineSuggestionsResponse response) {
        return false;
    }

    /**
     * Concrete implementation of {@link AbstractInputMethodService.AbstractInputMethodSessionImpl} that provides
     * all of the standard behavior for an input method session.
     */
    public class InputMethodSessionImpl extends AbstractInputMethodSessionImpl {
        public InputMethodSessionImpl() {
            super();
        }
        /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
        public InputMethodSessionImpl(a2w.Hidden hidden) {
            super();
        }

        public void finishInput() {
            if (!isEnabled()) {
                return;
            }
            doFinishInput();
        }

        /** Call InputMethodService#onDisplayCompletions when the client's completions change. */
        public void displayCompletions(CompletionInfo[] completions) {
            if (!isEnabled()) {
                return;
            }
            mCurCompletions = completions;
            onDisplayCompletions(completions);
        }

        /** Call InputMethodService#onUpdateExtractedText when the extracted text changes. */
        public void updateExtractedText(int token, ExtractedText text) {
            if (!isEnabled()) {
                return;
            }
            onUpdateExtractedText(token, text);
        }

        /** Call InputMethodService#onUpdateSelection when the selection changes. */
        public void updateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd,
                int candidatesStart, int candidatesEnd) {
            if (!isEnabled()) {
                return;
            }
            InputMethodService.this.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd,
                    candidatesStart, candidatesEnd);
        }

        @Override
        public void viewClicked(boolean focusChanged) {
            if (!isEnabled()) {
                return;
            }
            InputMethodService.this.onViewClicked(focusChanged);
        }

        /** Call InputMethodService#onUpdateCursor when the cursor moves. */
        public void updateCursor(Rect newCursor) {
            if (!isEnabled()) {
                return;
            }
            InputMethodService.this.onUpdateCursor(newCursor);
        }

        /** Call InputMethodService#onAppPrivateCommand. */
        public void appPrivateCommand(String action, Bundle data) {
            if (!isEnabled()) {
                return;
            }
            InputMethodService.this.onAppPrivateCommand(action, data);
        }

        /** Handle a request by the system to toggle the soft input area. */
        @Deprecated
        public void toggleSoftInput(int showFlags, int hideFlags) {
            InputMethodService.this.onToggleSoftInput(showFlags, hideFlags);
        }

        /** Call InputMethodService#onUpdateCursorAnchorInfo. */
        public void updateCursorAnchorInfo(CursorAnchorInfo info) {
            if (!isEnabled()) {
                return;
            }
            InputMethodService.this.onUpdateCursorAnchorInfo(info);
        }
    }

    /** Information about where interesting parts of the input method UI appear. */
    public static final class Insets {
        /** The top part of the UI that the application's content should not cover. */
        public int contentTopInsets;
        /** The top part of the UI that is visible to the user. */
        public int visibleTopInsets;
        /** The region of the UI that touches are allowed in, with TOUCHABLE_INSETS_REGION. */
        public final Region touchableRegion = new Region();

        /** Option for touchableInsets: the entire window frame can be touched. */
        public static final int TOUCHABLE_INSETS_FRAME = 0;
        /** Option for touchableInsets: the area inside of the content insets can be touched. */
        public static final int TOUCHABLE_INSETS_CONTENT = 1;
        /** Option for touchableInsets: the area inside of the visible insets can be touched. */
        public static final int TOUCHABLE_INSETS_VISIBLE = 2;
        /** Option for touchableInsets: the region specified by touchableRegion can be touched. */
        public static final int TOUCHABLE_INSETS_REGION = 3;

        /** Determine which area of the window is touchable by the user. */
        public int touchableInsets;

        public Insets() {
        }
        /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
        public Insets(a2w.Hidden hidden) {
        }
    }

    public InputMethodService() {
        super();
    }
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public InputMethodService(a2w.Hidden hidden) {
        super();
    }

    /** You can call this to customize the theme used by your IME's window. Must be called before onCreate(). */
    @Override
    public void setTheme(int theme) {
        if (mWindow != null) {
            throw new IllegalStateException("Must be called before onCreate()");
        }
        mTheme = theme;
    }

    /** @deprecated Starting in API 21, hardware acceleration is always enabled on capable devices. */
    @Deprecated
    public boolean enableHardwareAcceleration() {
        if (mWindow != null) {
            throw new IllegalStateException("Must be called before onCreate()");
        }
        return true;
    }

    @Override public void onCreate() {
        if (mTheme == 0) {
            // Resources.selectSystemTheme: Theme_InputMethod before Honeycomb, Theme_Holo_InputMethod before ICS,
            // the device default after
            final int target = getApplicationInfo().targetSdkVersion;
            mTheme = target < Build.VERSION_CODES.HONEYCOMB ? a2w.Values.frameworkId("style/Theme.InputMethod")
                    : target < Build.VERSION_CODES.ICE_CREAM_SANDWICH ? a2w.Values.frameworkId("style/Theme.Holo.InputMethod")
                    : a2w.Values.frameworkId("style/Theme.DeviceDefault.InputMethod");
        }
        super.setTheme(mTheme);
        super.onCreate();
        mImm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        mInflater = (LayoutInflater) getSystemService(Context.LAYOUT_INFLATER_SERVICE);
        mWindow = new SoftInputWindow(this, mTheme, mDispatcherState);
        {
            final Window window = mWindow.getWindow();
            {
                final WindowManager.LayoutParams lp = window.getAttributes();
                lp.setTitle("InputMethod");
                lp.type = WindowManager.LayoutParams.TYPE_INPUT_METHOD;
                lp.width = WindowManager.LayoutParams.MATCH_PARENT;
                lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
                lp.gravity = Gravity.BOTTOM;
                window.setAttributes(lp);
            }
            final int windowFlags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS;
            final int windowFlagsMask = windowFlags | WindowManager.LayoutParams.FLAG_DIM_BEHIND;  // to be unset
            window.setFlags(windowFlags, windowFlagsMask);
        }
        initViews();
    }

    /**
     * This is a hook that subclasses can use to perform initialization of their interface. It is called for you
     * prior to any of your UI objects being created, both after the service is first created and after a
     * configuration change happens.
     */
    public void onInitializeInterface() {
        // Intentionally empty
    }

    void initialize() {
        if (!mInitialized) {
            mInitialized = true;
            onInitializeInterface();
        }
    }

    void initViews() {
        mInitialized = false;
        mViewsCreated = false;
        mShowInputRequested = false;
        mShowInputFlags = 0;

        mThemeAttrs = obtainStyledAttributes(com.android.internal.R.styleable.InputMethodService);
        // input_method.xml: the fullscreen area (extract and candidates frames) over the input area
        Context c = mWindow.getContext();
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout fullscreen = new LinearLayout(c);
        fullscreen.setOrientation(LinearLayout.VERTICAL);
        fullscreen.setId(FULLSCREEN_AREA_ID);
        FrameLayout extract = new FrameLayout(c);
        extract.setId(android.R.id.extractArea);
        extract.setVisibility(View.GONE);
        fullscreen.addView(extract, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        FrameLayout candidates = new FrameLayout(c);
        candidates.setId(android.R.id.candidatesArea);
        candidates.setVisibility(View.INVISIBLE);
        fullscreen.addView(candidates, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        root.addView(fullscreen, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        FrameLayout input = new FrameLayout(c);
        input.setId(android.R.id.inputArea);
        input.setVisibility(View.GONE);
        root.addView(input, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        mRootView = root;
        mWindow.setContentView(mRootView, new ViewGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        mRootView.getViewTreeObserver().addOnGlobalLayoutListener(mInsetsComputer);

        mFullscreenArea = fullscreen;

        mExtractViewHidden = false;
        mExtractFrame = extract;
        mExtractView = null;
        mExtractEditText = null;
        mExtractAccessories = null;
        mExtractAction = null;
        mFullscreenApplied = false;

        mCandidatesFrame = candidates;
        mInputFrame = input;
        mInputView = null;
        mIsInputViewShown = false;

        mExtractFrame.setVisibility(View.GONE);
        mCandidatesVisibility = getCandidatesHiddenVisibility();
        mCandidatesFrame.setVisibility(mCandidatesVisibility);
        mInputFrame.setVisibility(View.GONE);
    }

    @Override public void onDestroy() {
        mDestroyed = true;
        super.onDestroy();
        mRootView.getViewTreeObserver().removeOnGlobalLayoutListener(mInsetsComputer);
        doFinishInput();
        mWindow.dismissForDestroyIfNecessary();
    }

    /**
     * Take care of handling configuration changes. Subclasses of InputMethodService generally don't need to deal
     * directly with this on their own; the standard implementation here takes care of regenerating the input
     * method UI as a result of the configuration change, so you can rely on your onCreateXxxView() methods being
     * called as normal.
     */
    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        resetStateForNewConfiguration();
    }

    private void resetStateForNewConfiguration() {
        boolean visible = mDecorViewVisible;
        int showFlags = mShowInputFlags;
        boolean showingInput = mShowInputRequested;
        CompletionInfo[] completions = mCurCompletions;
        mRootView.getViewTreeObserver().removeOnGlobalLayoutListener(mInsetsComputer);
        initViews();
        mInputViewStarted = false;
        mCandidatesViewStarted = false;
        if (mInputStarted) {
            doStartInput(getCurrentInputConnection(), getCurrentInputEditorInfo(), true);
        }
        if (visible) {
            if (showingInput) {
                // If we were last showing the soft keyboard, try to do so again.
                if (dispatchOnShowInputRequested(showFlags, true)) {
                    showWindow(true);
                    if (completions != null) {
                        mCurCompletions = completions;
                        onDisplayCompletions(completions);
                    }
                } else {
                    hideWindow();
                }
            } else if (mCandidatesVisibility == View.VISIBLE) {
                // If the candidates are currently visible, make sure the window is shown for them.
                showWindow(false);
            } else {
                // Otherwise hide the window.
                hideWindow();
            }
            // If user uses hard keyboard, IME button should always be shown.
            boolean showing = onEvaluateInputViewShown();
            setImeWindowStatus(IME_ACTIVE | (showing ? IME_VISIBLE : 0), mBackDisposition);
        }
    }

    /**
     * Implement to return our standard {@link InputMethodImpl}.
     *
     * @deprecated Overriding or calling this method is strongly discouraged.
     */
    @Deprecated
    @Override
    public AbstractInputMethodImpl onCreateInputMethodInterface() {
        return new InputMethodImpl();
    }

    /**
     * Implement to return our standard {@link InputMethodSessionImpl}.
     *
     * @deprecated Overriding or calling this method is strongly discouraged.
     */
    @Deprecated
    @Override
    public AbstractInputMethodSessionImpl onCreateInputMethodSessionInterface() {
        return new InputMethodSessionImpl();
    }

    public LayoutInflater getLayoutInflater() {
        return mInflater;
    }

    public Dialog getWindow() {
        return mWindow;
    }

    /** Sets the disposition mode that indicates the expected affordance for the back button. */
    public void setBackDisposition(int disposition) {
        if (disposition == mBackDisposition) {
            return;
        }
        if (disposition > BACK_DISPOSITION_MAX || disposition < BACK_DISPOSITION_MIN) {
            Log.e(TAG, "Invalid back disposition value (" + disposition + ") specified.");
            return;
        }
        mBackDisposition = disposition;
        setImeWindowStatus(mapToImeWindowStatus(), mBackDisposition);
    }

    /** Retrieves the current disposition mode that indicates the expected back button affordance. */
    public int getBackDisposition() {
        return mBackDisposition;
    }

    /** Return the maximum width, in pixels, available the input method. */
    public int getMaxWidth() {
        final WindowManager windowManager = getSystemService(WindowManager.class);
        return windowManager.getCurrentWindowMetrics().getBounds().width();
    }

    /** Return the currently active InputBinding for the input method, or null if there is none. */
    public InputBinding getCurrentInputBinding() {
        return mInputBinding;
    }

    /** Retrieve the currently active InputConnection that is bound to the input method, or null if there is none. */
    public InputConnection getCurrentInputConnection() {
        InputConnection ic = mStartedInputConnection;
        if (ic != null) {
            return ic;
        }
        return mInputConnection;
    }

    /** Force switch to the last used input method and subtype. */
    public final boolean switchToPreviousInputMethod() {
        return a2w.Imes.switchToPreviousInputMethod(this);
    }

    /** Force switch to the next input method and subtype. */
    public final boolean switchToNextInputMethod(boolean onlyCurrentIme) {
        return a2w.Imes.switchToNextInputMethod(this, onlyCurrentIme);
    }

    /** Returns true if the current IME needs to offer the users ways to switch to a next input method. */
    public final boolean shouldOfferSwitchingToNextInputMethod() {
        return a2w.Imes.shouldOfferSwitchingToNextInputMethod(this);
    }

    public boolean getCurrentInputStarted() {
        return mInputStarted;
    }

    public EditorInfo getCurrentInputEditorInfo() {
        return mInputEditorInfo;
    }

    private void reportFullscreenMode() {
        a2w.Imes.reportFullscreenMode(this, mIsFullscreen);
    }

    /**
     * Re-evaluate whether the input method should be running in fullscreen mode, and update its UI if this has
     * changed since the last time it was evaluated.
     */
    public void updateFullscreenMode() {
        boolean isFullscreen = mShowInputRequested && onEvaluateFullscreenMode();
        boolean changed = mLastShowInputRequested != mShowInputRequested;
        if (mIsFullscreen != isFullscreen || !mFullscreenApplied) {
            changed = true;
            mIsFullscreen = isFullscreen;
            reportFullscreenMode();
            mFullscreenApplied = true;
            initialize();
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) mFullscreenArea.getLayoutParams();
            if (isFullscreen) {
                mFullscreenArea.setBackgroundDrawable(mThemeAttrs.getDrawable(
                        com.android.internal.R.styleable.InputMethodService_imeFullscreenBackground));
                lp.height = 0;
                lp.weight = 1;
            } else {
                mFullscreenArea.setBackgroundDrawable(null);
                lp.height = LinearLayout.LayoutParams.WRAP_CONTENT;
                lp.weight = 0;
            }
            ((ViewGroup) mFullscreenArea.getParent()).updateViewLayout(mFullscreenArea, lp);
            if (isFullscreen) {
                if (mExtractView == null) {
                    View v = onCreateExtractTextView();
                    if (v != null) {
                        setExtractView(v);
                    }
                }
                startExtractingText(false);
            }
            updateExtractFrameVisibility();
        }

        if (changed) {
            onConfigureWindow(mWindow.getWindow(), isFullscreen, !mShowInputRequested);
            mLastShowInputRequested = mShowInputRequested;
        }
    }

    /**
     * Update the given window's parameters for the given mode. This is called when the window is first displayed
     * and each time the fullscreen or candidates only mode changes.
     */
    public void onConfigureWindow(Window win, boolean isFullscreen, boolean isCandidatesOnly) {
        final int currentHeight = mWindow.getWindow().getAttributes().height;
        final int newHeight = isFullscreen ? MATCH_PARENT : WRAP_CONTENT;
        if (mIsInputViewShown && currentHeight != newHeight) {
            Log.w(TAG, "Window size has been changed. This may cause jankiness of resizing window: "
                    + currentHeight + " -> " + newHeight);
        }
        mWindow.getWindow().setLayout(MATCH_PARENT, newHeight);
    }

    /** Return whether the input method is currently running in fullscreen mode. */
    public boolean isFullscreenMode() {
        return mIsFullscreen;
    }

    /**
     * Override this to control when the input method should run in fullscreen mode. The default implementation
     * runs in fullsceen only when the screen is in landscape mode.
     */
    public boolean onEvaluateFullscreenMode() {
        Configuration config = getResources().getConfiguration();
        if (config.orientation != Configuration.ORIENTATION_LANDSCAPE) {
            return false;
        }
        if (mInputEditorInfo != null && (mInputEditorInfo.imeOptions & EditorInfo.IME_FLAG_NO_FULLSCREEN) != 0) {
            return false;
        }
        return true;
    }

    /** Controls the visibility of the extracted text area. */
    public void setExtractViewShown(boolean shown) {
        if (mExtractViewHidden == shown) {
            mExtractViewHidden = !shown;
            updateExtractFrameVisibility();
        }
    }

    /** Return whether the fullscreen extract view is shown. */
    public boolean isExtractViewShown() {
        return mIsFullscreen && !mExtractViewHidden;
    }

    void updateExtractFrameVisibility() {
        final int vis;
        updateCandidatesVisibility(mCandidatesVisibility == View.VISIBLE);

        if (isFullscreenMode()) {
            vis = mExtractViewHidden ? View.INVISIBLE : View.VISIBLE;
            // "vis" should be applied for the extract frame as well in the fullscreen mode.
            mExtractFrame.setVisibility(vis);
        } else {
            // mFullscreenArea visibility will according the candidate frame visibility once the extract frame is
            // gone.
            vis = mCandidatesVisibility;
            mExtractFrame.setVisibility(View.GONE);
        }

        if (mDecorViewWasVisible && mFullscreenArea.getVisibility() != vis) {
            int animRes = mThemeAttrs.getResourceId(vis == View.VISIBLE
                    ? com.android.internal.R.styleable.InputMethodService_imeExtractEnterAnimation
                    : com.android.internal.R.styleable.InputMethodService_imeExtractExitAnimation, 0);
            if (animRes != 0) {
                mFullscreenArea.startAnimation(android.view.animation.AnimationUtils.loadAnimation(this, animRes));
            }
        }
        mFullscreenArea.setVisibility(vis);
    }

    /**
     * Compute the interesting insets into your UI. The default implementation uses the top of the candidates
     * frame for the visible insets, and the top of the input frame for the content insets.
     */
    public void onComputeInsets(Insets outInsets) {
        int[] loc = mTmpLocation;
        if (mInputFrame.getVisibility() == View.VISIBLE) {
            mInputFrame.getLocationInWindow(loc);
        } else {
            View decor = getWindow().getWindow().getDecorView();
            loc[1] = decor.getHeight();
        }
        if (isFullscreenMode()) {
            // In fullscreen mode, we never resize the underlying window.
            View decor = getWindow().getWindow().getDecorView();
            outInsets.contentTopInsets = decor.getHeight();
        } else {
            outInsets.contentTopInsets = loc[1];
        }
        if (mCandidatesFrame.getVisibility() == View.VISIBLE) {
            mCandidatesFrame.getLocationInWindow(loc);
        }
        outInsets.visibleTopInsets = loc[1];
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE;
        outInsets.touchableRegion.setEmpty();
    }

    /**
     * Re-evaluate whether the soft input area should currently be shown, and update its UI if this has changed
     * since the last time it was evaluated.
     */
    public void updateInputViewShown() {
        boolean isShown = mShowInputRequested && onEvaluateInputViewShown();
        if (mIsInputViewShown != isShown && mDecorViewVisible) {
            mIsInputViewShown = isShown;
            mInputFrame.setVisibility(isShown ? View.VISIBLE : View.GONE);
            if (mInputView == null) {
                initialize();
                View v = onCreateInputView();
                if (v != null) {
                    setInputView(v);
                }
            }
        }
    }

    /** Returns true if we have been asked to show our input view. */
    public boolean isShowInputRequested() {
        return mShowInputRequested;
    }

    /** Return whether the soft input view is currently shown to the user. */
    public boolean isInputViewShown() {
        return mDecorViewVisible;
    }

    /**
     * Override this to control when the soft input area should be shown to the user. The default implementation
     * returns false when there is no hard keyboard or the keyboard is hidden unless the user shows an intention to
     * use software keyboard.
     */
    public boolean onEvaluateInputViewShown() {
        if (Settings.Secure.getInt(getContentResolver(), "show_ime_with_hard_keyboard", 0) != 0) {
            return true;
        }
        Configuration config = getResources().getConfiguration();
        return config.keyboard == Configuration.KEYBOARD_NOKEYS
                || config.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_YES;
    }

    /** Controls the visibility of the candidates display area. */
    public void setCandidatesViewShown(boolean shown) {
        updateCandidatesVisibility(shown);
        if (!mShowInputRequested && mDecorViewVisible != shown) {
            // If we are being asked to show the candidates view while the app has not asked for the input view to
            // be shown, then we need to update whether the window is shown.
            if (shown) {
                showWindow(false);
            } else {
                hideWindow();
            }
        }
    }

    void updateCandidatesVisibility(boolean shown) {
        int vis = shown ? View.VISIBLE : getCandidatesHiddenVisibility();
        if (mCandidatesVisibility != vis) {
            mCandidatesFrame.setVisibility(vis);
            mCandidatesVisibility = vis;
        }
    }

    /**
     * Returns the visibility mode (either View.INVISIBLE or View.GONE) of the candidates view when it is not shown.
     */
    public int getCandidatesHiddenVisibility() {
        return isExtractViewShown() ? View.GONE : View.INVISIBLE;
    }

    public void showStatusIcon(int iconResId) {
        mStatusIcon = iconResId;
        a2w.Imes.updateStatusIcon(this, getPackageName(), iconResId);
    }

    public void hideStatusIcon() {
        mStatusIcon = 0;
        a2w.Imes.updateStatusIcon(this, null, 0);
    }

    /** Force switch to a new input method, as identified by id. */
    public void switchInputMethod(String id) {
        a2w.Imes.setInputMethod(this, id, null, false);
    }

    /** Force switch to a new input method, as identified by id, and subtype. */
    public final void switchInputMethod(String id, InputMethodSubtype subtype) {
        a2w.Imes.setInputMethod(this, id, subtype, true);
    }

    public void setExtractView(View view) {
        mExtractFrame.removeAllViews();
        mExtractFrame.addView(view, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        mExtractView = view;
        if (view != null) {
            mExtractEditText = (ExtractEditText) view.findViewById(com.android.internal.R.id.inputExtractEditText);
            mExtractEditText.setIME(this);
            mExtractAction = view.findViewById(com.android.internal.R.id.inputExtractAction);
            if (mExtractAction != null) {
                mExtractAccessories = (ViewGroup) view.findViewById(com.android.internal.R.id.inputExtractAccessories);
            }
            startExtractingText(false);
        } else {
            mExtractEditText = null;
            mExtractAccessories = null;
            mExtractAction = null;
        }
    }

    /** Replaces the current candidates view with a new one. */
    public void setCandidatesView(View view) {
        mCandidatesFrame.removeAllViews();
        mCandidatesFrame.addView(view, new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
    }

    /** Replaces the current input view with a new one. */
    public void setInputView(View view) {
        mInputFrame.removeAllViews();
        mInputFrame.addView(view, new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        mInputView = view;
    }

    /**
     * Called by the framework to create the layout for showing extracted text: input_method_extract_view.xml, an
     * ExtractEditText beside an action button.
     */
    public View onCreateExtractTextView() {
        Context c = mWindow.getContext();
        ExtractEditLayout l = new ExtractEditLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        ExtractEditText et = new ExtractEditText(c);
        et.setId(com.android.internal.R.id.inputExtractEditText);
        et.setGravity(Gravity.TOP);
        et.setMinLines(1);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        l.addView(et, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
        FrameLayout acc = new FrameLayout(c);
        acc.setId(com.android.internal.R.id.inputExtractAccessories);
        int pad = (int) (8 * c.getResources().getDisplayMetrics().density);
        acc.setPaddingRelative(pad, 0, pad, 0);
        ExtractButton b = new ExtractButton(c);
        b.setId(com.android.internal.R.id.inputExtractAction);
        acc.addView(b, new FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER));
        l.addView(acc, new LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT));
        l.onFinishInflate();
        return l;
    }

    /** Create and return the view hierarchy used to show candidates. The default implementation returns null. */
    public View onCreateCandidatesView() {
        return null;
    }

    /** Create and return the view hierarchy used for the input area. The default implementation returns null. */
    public View onCreateInputView() {
        return null;
    }

    /** Called when the input view is being shown and input has started on a new editor. */
    public void onStartInputView(EditorInfo editorInfo, boolean restarting) {
        // Intentionally empty
    }

    /** Called when the input view is being hidden from the user. */
    public void onFinishInputView(boolean finishingInput) {
        if (!finishingInput) {
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) {
                ic.finishComposingText();
            }
        }
    }

    /** Called when only the candidates view has been shown for showing processing as the user enters text. */
    public void onStartCandidatesView(EditorInfo editorInfo, boolean restarting) {
        // Intentionally empty
    }

    /** Called when the candidates view is being hidden from the user. */
    public void onFinishCandidatesView(boolean finishingInput) {
        if (!finishingInput) {
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) {
                ic.finishComposingText();
            }
        }
    }

    /** Called to prepare stylus handwriting. The page has no stylus, so the system never asks. */
    public void onPrepareStylusHandwriting() {
        // Intentionally empty
    }

    /** Called when an app requests stylus handwriting; true when the IME is ready. The page has no stylus. */
    public boolean onStartStylusHandwriting() {
        // Intentionally empty
        return false;
    }

    /** Called when an app requests stylus handwriting without an input connection. */
    public boolean onStartConnectionlessStylusHandwriting(int inputType, CursorAnchorInfo cursorAnchorInfo) {
        // Intentionally empty
        return false;
    }

    /** Called when the current stylus handwriting session gets a stylus MotionEvent. */
    public void onStylusHandwritingMotionEvent(MotionEvent motionEvent) {
        // Intentionally empty
    }

    /** Called when the current stylus handwriting session was finished. */
    public void onFinishStylusHandwriting() {
        // Intentionally empty
    }

    /** Returns the stylus handwriting inking window: none, as no session starts on the page. */
    public final Window getStylusHandwritingWindow() {
        return null;
    }

    /** Finish the current stylus handwriting session (none on the page: nothing happens). */
    public final void finishStylusHandwriting() {
        if (!mHandwriting) {
            return;
        }
        mHandwriting = false;
        onFinishStylusHandwriting();
    }

    /** Finishes the current connectionless stylus handwriting session with the recognized text. */
    public final void finishConnectionlessStylusHandwriting(CharSequence text) {
        finishStylusHandwriting();
    }

    /** Sets the duration after which an idle stylus handwriting session will be finished, clamped to the max. */
    public final void setStylusHandwritingSessionTimeout(Duration duration) {
        long timeoutMs = duration.toMillis();
        if (timeoutMs <= 0) {
            throw new IllegalStateException("A positive value should be set for Stylus handwriting session timeout.");
        }
        if (timeoutMs > STYLUS_HANDWRITING_IDLE_TIMEOUT_MAX_MS) {
            timeoutMs = STYLUS_HANDWRITING_IDLE_TIMEOUT_MAX_MS;
        }
        mStylusHwSessionsTimeout = timeoutMs;
    }

    /** Returns the maximum stylus handwriting session idle-timeout for use with setStylusHandwritingSessionTimeout. */
    public static final Duration getStylusHandwritingIdleTimeoutMax() {
        return Duration.ofMillis(STYLUS_HANDWRITING_IDLE_TIMEOUT_MAX_MS);
    }

    /** Returns the duration after which an idle stylus handwriting session will be finished. */
    public final Duration getStylusHandwritingSessionTimeout() {
        return Duration.ofMillis(mStylusHwSessionsTimeout);
    }

    /**
     * The system has decided that it may be time to show your input method. This is called due to a corresponding
     * call to your InputMethod#showSoftInput.
     */
    public boolean onShowInputRequested(int flags, boolean configChange) {
        if (!onEvaluateInputViewShown()) {
            return false;
        }
        if ((flags & InputMethod.SHOW_EXPLICIT) == 0) {
            if (!configChange && onEvaluateFullscreenMode() && !isInputViewShown()) {
                // Don't show if this is not explicitly requested by the user and the input method is fullscreen
                // unless it is already shown.
                return false;
            }
            if (Settings.Secure.getInt(getContentResolver(), "show_ime_with_hard_keyboard", 0) == 0
                    && getResources().getConfiguration().keyboard != Configuration.KEYBOARD_NOKEYS) {
                // And if the device has a hard keyboard, even if it is currently hidden, don't show the input
                // method implicitly.
                return false;
            }
        }
        return true;
    }

    private boolean dispatchOnShowInputRequested(int flags, boolean configChange) {
        final boolean result = onShowInputRequested(flags, configChange);
        if (result) {
            mShowInputFlags = flags;
        } else {
            mShowInputFlags = 0;
        }
        return result;
    }

    public void showWindow(boolean showInput) {
        if (mInShowWindow) {
            Log.w(TAG, "Re-entrance in to showWindow");
            return;
        }
        mDecorViewWasVisible = mDecorViewVisible;
        mInShowWindow = true;
        final int previousImeWindowStatus = (mDecorViewVisible ? IME_ACTIVE : 0)
                | (isInputViewShown() ? (!mWindowVisible ? IME_INVISIBLE : IME_VISIBLE) : 0);
        startViews(prepareWindow(showInput));
        final int nextImeWindowStatus = mapToImeWindowStatus();
        if (previousImeWindowStatus != nextImeWindowStatus) {
            setImeWindowStatus(nextImeWindowStatus, mBackDisposition);
        }

        onWindowShown();
        mWindowVisible = true;
        mWindow.show();
        mDecorViewWasVisible = true;
        a2w.Imes.imeLayoutChanged(this);
        mInShowWindow = false;
    }

    private boolean prepareWindow(boolean showInput) {
        boolean doShowInput = false;
        mDecorViewVisible = true;
        if (!mShowInputRequested && mInputStarted && showInput) {
            doShowInput = true;
            mShowInputRequested = true;
        }

        initialize();
        updateFullscreenMode();
        updateInputViewShown();

        if (!mViewsCreated) {
            mViewsCreated = true;
            initialize();
            View v = onCreateCandidatesView();
            if (v != null) {
                setCandidatesView(v);
            }
        }
        return doShowInput;
    }

    private void startViews(boolean doShowInput) {
        if (mShowInputRequested) {
            if (!mInputViewStarted) {
                mInputViewStarted = true;
                onStartInputView(mInputEditorInfo, false);
                a2w.InlineSuggestions.inputViewStarted(this);
            }
        } else if (!mCandidatesViewStarted) {
            mCandidatesViewStarted = true;
            onStartCandidatesView(mInputEditorInfo, false);
        }
        if (doShowInput) startExtractingText(false);
    }

    private void finishViews(boolean finishingInput) {
        if (mInputViewStarted) {
            onFinishInputView(finishingInput);
        } else if (mCandidatesViewStarted) {
            onFinishCandidatesView(finishingInput);
        }
        mInputViewStarted = false;
        mCandidatesViewStarted = false;
    }

    public void hideWindow() {
        setImeWindowStatus(0, mBackDisposition);
        mWindowVisible = false;
        finishViews(false);
        if (mDecorViewVisible) {
            // It is important to have this here, since the call to onWindowHidden() below may be the last chance
            // for the view to release its window.
            if (mInputView != null) {
                mInputView.dispatchWindowVisibilityChanged(View.GONE);
            }
            mDecorViewVisible = false;
            mWindow.hide();
            onWindowHidden();
            mDecorViewWasVisible = false;
        }
        mLastWasInFullscreenMode = mIsFullscreen;
        updateFullscreenMode();
        a2w.Imes.imeLayoutChanged(this);
    }

    /** Called immediately before the input method window is shown to the user. */
    public void onWindowShown() {
        // Intentionally empty
    }

    /** Called when the input method window has been hidden from the user. */
    public void onWindowHidden() {
        // Intentionally empty
    }

    /** Called when a new client has bound to the input method. */
    public void onBindInput() {
        // Intentionally empty
    }

    /** Called when the previous bound client is no longer associated with the input method. */
    public void onUnbindInput() {
        // Intentionally empty
    }

    /** Called to inform the input method that text input has started in an editor. */
    public void onStartInput(EditorInfo attribute, boolean restarting) {
        // Intentionally empty
    }

    void doFinishInput() {
        finishViews(true);
        if (mInputStarted) {
            onFinishInput();
        }
        mInputStarted = false;
        mStartedInputConnection = null;
        mCurCompletions = null;
        finishStylusHandwriting();
    }

    void doStartInput(InputConnection ic, EditorInfo editorInfo, boolean restarting) {
        if (!restarting && mInputStarted) {
            doFinishInput();
        }
        mInputStarted = true;
        mStartedInputConnection = ic;
        mInputEditorInfo = editorInfo;
        initialize();
        onStartInput(editorInfo, restarting);
        if (mDecorViewVisible) {
            if (mShowInputRequested) {
                mInputViewStarted = true;
                onStartInputView(mInputEditorInfo, restarting);
                a2w.InlineSuggestions.inputViewStarted(this);
                startExtractingText(true);
            } else if (mCandidatesVisibility == View.VISIBLE) {
                mCandidatesViewStarted = true;
                onStartCandidatesView(mInputEditorInfo, restarting);
            }
        }
    }

    /** Called to inform the input method that text input has finished in the last editor. */
    public void onFinishInput() {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            ic.finishComposingText();
        }
    }

    /** Called when the application has reported auto-completion candidates that it would like to have the input
     * method displayed. */
    public void onDisplayCompletions(CompletionInfo[] completions) {
        // Intentionally empty
    }

    /** Called when the application has reported new extracted text to be shown due to changes in its current
     * text state. */
    public void onUpdateExtractedText(int token, ExtractedText text) {
        if (mExtractedToken != token) {
            return;
        }
        if (text != null) {
            if (mExtractEditText != null) {
                mExtractedText = text;
                mExtractEditText.setExtractedText(text);
            }
        }
    }

    /**
     * Called when the application has reported a new selection region of the text. This is called whether or not
     * the input method has requested extracted text updates.
     */
    public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd,
            int candidatesStart, int candidatesEnd) {
        final ExtractEditText eet = mExtractEditText;
        if (eet != null && isFullscreenMode() && mExtractedText != null) {
            final int off = mExtractedText.startOffset;
            eet.startInternalChanges();
            newSelStart -= off;
            newSelEnd -= off;
            final int len = eet.getText().length();
            if (newSelStart < 0) newSelStart = 0;
            else if (newSelStart > len) newSelStart = len;
            if (newSelEnd < 0) newSelEnd = 0;
            else if (newSelEnd > len) newSelEnd = len;
            eet.setSelection(newSelStart, newSelEnd);
            eet.finishInternalChanges();
        }
    }

    /** Called when the user tapped or clicked a text view. */
    @Deprecated
    public void onViewClicked(boolean focusChanged) {
        // Intentionally empty
    }

    /** Called when the user tapped or clicked an editor with a tool type. */
    public void onUpdateEditorToolType(int toolType) {
        // Intentionally empty
    }

    /** Called when the application has reported a new location of its text cursor. */
    @Deprecated
    public void onUpdateCursor(Rect newCursor) {
        // Intentionally empty
    }

    /** Called when the application has reported a new location of its text insertion point and characters in the
     * composition string. */
    public void onUpdateCursorAnchorInfo(CursorAnchorInfo cursorAnchorInfo) {
        // Intentionally empty
    }

    /** Close this input method's soft input area, removing it from the display. */
    public void requestHideSelf(int flags) {
        a2w.Imes.hideMySoftInput(this, flags);
    }

    /** Show the input method's soft input area, so the user sees the input method window and can interact with
     * it. */
    public final void requestShowSelf(int flags) {
        a2w.Imes.showMySoftInput(this, flags);
    }

    private boolean handleBack(boolean doIt) {
        if (mShowInputRequested) {
            // If the soft input area is shown, back closes it and we consume the back key.
            if (doIt) {
                requestHideSelf(0);
            }
            return true;
        } else if (mDecorViewVisible) {
            if (mCandidatesVisibility == View.VISIBLE) {
                // If we are showing candidates even if no input area, then hide them.
                if (doIt) setCandidatesViewShown(false);
            } else {
                // If we have the window visible for some other reason -- most likely to show candidates -- then
                // just get rid of it. This really shouldn't happen, but just in case...
                if (doIt) hideWindow();
            }
            return true;
        }
        return false;
    }

    private ExtractEditText getExtractEditTextIfVisible() {
        if (!isExtractViewShown() || !isInputViewShown()) {
            return null;
        }
        return mExtractEditText;
    }

    /**
     * Called back when a KeyEvent.KEYCODE_BACK or other key down is handled: the default closes the soft input
     * area on back, and moves the extract editor's cursor in fullscreen mode.
     */
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (handleBack(false)) {
                event.startTracking();
                return true;
            }
            return false;
        }
        return doMovementKey(keyCode, event, MOVEMENT_DOWN);
    }

    /** Default implementation of KeyEvent.Callback#onKeyLongPress: always returns false (doesn't handle the event). */
    public boolean onKeyLongPress(int keyCode, KeyEvent event) {
        return false;
    }

    /** Override this to intercept special key multiple events before they are processed by the application. */
    public boolean onKeyMultiple(int keyCode, int count, KeyEvent event) {
        return doMovementKey(keyCode, event, count);
    }

    /** Override this to intercept key up events before they are processed by the application. */
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.isTracking() && !event.isCanceled()) {
                return handleBack(true);
            }
        }
        return doMovementKey(keyCode, event, MOVEMENT_UP);
    }

    /** Override this to intercept trackball motion events before they are processed by the application. */
    @Override
    public boolean onTrackballEvent(MotionEvent event) {
        return false;
    }

    /** Override this to intercept generic motion events before they are processed by the application. */
    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        return false;
    }

    public void onAppPrivateCommand(String action, Bundle data) {
    }

    /** Handle a request by the system to toggle the soft input area. */
    private void onToggleSoftInput(int showFlags, int hideFlags) {
        if (isInputViewShown()) {
            requestHideSelf(hideFlags);
        } else {
            requestShowSelf(showFlags);
        }
    }

    static final int MOVEMENT_DOWN = -1;
    static final int MOVEMENT_UP = -2;

    void reportExtractedMovement(int keyCode, int count) {
        int dx = 0, dy = 0;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                dx = -count;
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                dx = count;
                break;
            case KeyEvent.KEYCODE_DPAD_UP:
                dy = -count;
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                dy = count;
                break;
        }
        onExtractedCursorMovement(dx, dy);
    }

    boolean doMovementKey(int keyCode, KeyEvent event, int count) {
        final ExtractEditText eet = getExtractEditTextIfVisible();
        if (eet != null) {
            // If we are in fullscreen mode, the cursor will move around the extract edit text, but should NOT
            // cause focus to move to other fields.
            MovementMethod movement = eet.getMovementMethod();
            Layout layout = eet.getLayout();
            if (movement != null && layout != null && eet.getText() instanceof Spannable) {
                Spannable text = (Spannable) eet.getText();
                if (count == MOVEMENT_DOWN) {
                    if (movement.onKeyDown(eet, text, keyCode, event)) {
                        reportExtractedMovement(keyCode, 1);
                        return true;
                    }
                } else if (count == MOVEMENT_UP) {
                    if (movement.onKeyUp(eet, text, keyCode, event)) {
                        return true;
                    }
                } else {
                    if (movement.onKeyOther(eet, text, event)) {
                        reportExtractedMovement(keyCode, count);
                    } else {
                        KeyEvent down = KeyEvent.changeAction(event, KeyEvent.ACTION_DOWN);
                        if (movement.onKeyDown(eet, text, keyCode, down)) {
                            KeyEvent up = KeyEvent.changeAction(event, KeyEvent.ACTION_UP);
                            movement.onKeyUp(eet, text, keyCode, up);
                            while (--count > 0) {
                                movement.onKeyDown(eet, text, keyCode, down);
                                movement.onKeyUp(eet, text, keyCode, up);
                            }
                            reportExtractedMovement(keyCode, count);
                        }
                    }
                }
            }
            // Regardless of whether the movement method handled the key, we never allow DPAD navigation to the
            // application.
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_LEFT:
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    return true;
            }
        }
        return false;
    }

    /** Send the given key event code (as defined by KeyEvent) to the current input connection as a key down +
     * key up event pair. */
    public void sendDownUpKeyEvents(int keyEventCode) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        long eventTime = SystemClock.uptimeMillis();
        ic.sendKeyEvent(new KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyEventCode, 0, 0,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE));
        ic.sendKeyEvent(new KeyEvent(eventTime, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, keyEventCode, 0, 0,
                KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE));
    }

    /** Ask the input target to execute its default action via InputConnection#performEditorAction. */
    public boolean sendDefaultEditorAction(boolean fromEnterKey) {
        EditorInfo ei = getCurrentInputEditorInfo();
        if (ei != null && (!fromEnterKey || (ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0)
                && (ei.imeOptions & EditorInfo.IME_MASK_ACTION) != EditorInfo.IME_ACTION_NONE) {
            // If the enter key was pressed, and the editor has a default action associated with pressing enter,
            // then send it that explicit action instead of the key event.
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) {
                ic.performEditorAction(ei.imeOptions & EditorInfo.IME_MASK_ACTION);
            }
            return true;
        }
        return false;
    }

    /** Send the given UTF-16 character to the current input connection. */
    public void sendKeyChar(char charCode) {
        switch (charCode) {
            case '\n': // Apps may be listening to an enter key to perform an action
                if (!sendDefaultEditorAction(true)) {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
                }
                break;
            default:
                // Make sure that digits go through any text watcher on the client side.
                if (charCode >= '0' && charCode <= '9') {
                    sendDownUpKeyEvents(charCode - '0' + KeyEvent.KEYCODE_0);
                } else {
                    InputConnection ic = getCurrentInputConnection();
                    if (ic != null) {
                        ic.commitText(String.valueOf(charCode), 1);
                    }
                }
                break;
        }
    }

    /** This is called when the user has moved the cursor in the extracted text view. */
    public void onExtractedSelectionChanged(int start, int end) {
        InputConnection conn = getCurrentInputConnection();
        if (conn != null) {
            conn.setSelection(start, end);
        }
    }

    /** (hidden) the extract editor deleted text */
    public void onExtractedDeleteText(int start, int end) {
        InputConnection conn = getCurrentInputConnection();
        if (conn != null) {
            conn.finishComposingText();
            conn.setSelection(start, start);
            conn.deleteSurroundingText(0, end - start);
        }
    }

    /** (hidden) the extract editor replaced text */
    public void onExtractedReplaceText(int start, int end, CharSequence text) {
        InputConnection conn = getCurrentInputConnection();
        if (conn != null) {
            conn.setComposingRegion(start, end);
            conn.commitText(text, 1);
        }
    }

    /** (hidden) the extract editor set a span */
    public void onExtractedSetSpan(Object span, int start, int end, int flags) {
        InputConnection conn = getCurrentInputConnection();
        if (conn != null) {
            if (!conn.setSelection(start, end)) return;
            CharSequence text = conn.getSelectedText(InputConnection.GET_TEXT_WITH_STYLES);
            if (text instanceof Spannable) {
                ((Spannable) text).setSpan(span, 0, text.length(), flags);
                conn.setComposingRegion(start, end);
                conn.commitText(text, 1);
            }
        }
    }

    /** This is called when the user has clicked on the extracted text view, when running in fullscreen mode. */
    public void onExtractedTextClicked() {
        if (mExtractEditText == null) {
            return;
        }
        if (mExtractEditText.hasVerticalScrollBar()) {
            setCandidatesViewShown(false);
        }
    }

    /**
     * This is called when the user has performed a cursor movement in the extracted text view, when it is running
     * in fullscreen mode.
     */
    public void onExtractedCursorMovement(int dx, int dy) {
        if (mExtractEditText == null || dy == 0) {
            return;
        }
        if (mExtractEditText.hasVerticalScrollBar()) {
            setCandidatesViewShown(false);
        }
    }

    /** This is called when the user has selected a context menu item from the extracted text view. */
    public boolean onExtractTextContextMenuItem(int id) {
        InputConnection ic = getCurrentInputConnection();
        if (ic != null) {
            ic.performContextMenuAction(id);
        }
        return true;
    }

    /** Return text that can be used as a button label for the given EditorInfo#imeOptions. */
    public CharSequence getTextForImeAction(int imeOptions) {
        switch (imeOptions & EditorInfo.IME_MASK_ACTION) {
            case EditorInfo.IME_ACTION_NONE:
                return null;
            case EditorInfo.IME_ACTION_GO:
                return "Go";
            case EditorInfo.IME_ACTION_SEARCH:
                return "Search";
            case EditorInfo.IME_ACTION_SEND:
                return "Send";
            case EditorInfo.IME_ACTION_NEXT:
                return "Next";
            case EditorInfo.IME_ACTION_DONE:
                return "Done";
            case EditorInfo.IME_ACTION_PREVIOUS:
                return "Prev";
            default:
                return "Execute";
        }
    }

    /** Called when the fullscreen-mode extracting editor info has changed, to determine whether the extracting
     * (extract text and candidates) portion of the UI should be shown. */
    public void onUpdateExtractingVisibility(EditorInfo ei) {
        if (ei.inputType == InputType.TYPE_NULL || (ei.imeOptions & EditorInfo.IME_FLAG_NO_EXTRACT_UI) != 0) {
            // No reason to show extract UI!
            setExtractViewShown(false);
            return;
        }
        setExtractViewShown(true);
    }

    /** Called when the fullscreen-mode extracting editor info has changed, to update the state of its UI such as
     * the action buttons shown. */
    public void onUpdateExtractingViews(EditorInfo ei) {
        if (!isExtractViewShown()) {
            return;
        }
        if (mExtractAccessories == null) {
            return;
        }
        final boolean hasAction = ei.actionLabel != null || ((ei.imeOptions & EditorInfo.IME_MASK_ACTION) != EditorInfo.IME_ACTION_NONE
                && (ei.imeOptions & EditorInfo.IME_FLAG_NO_ACCESSORY_ACTION) == 0 && ei.inputType != InputType.TYPE_NULL);
        if (hasAction) {
            mExtractAccessories.setVisibility(View.VISIBLE);
            if (mExtractAction != null) {
                if (mExtractAction instanceof ImageButton) {
                    if (ei.actionLabel != null) {
                        mExtractAction.setContentDescription(ei.actionLabel);
                    } else {
                        mExtractAction.setContentDescription(getTextForImeAction(ei.imeOptions));
                    }
                } else {
                    if (ei.actionLabel != null) {
                        ((TextView) mExtractAction).setText(ei.actionLabel);
                    } else {
                        ((TextView) mExtractAction).setText(getTextForImeAction(ei.imeOptions));
                    }
                }
                mExtractAction.setOnClickListener(mActionClickListener);
            }
        } else {
            mExtractAccessories.setVisibility(View.GONE);
            if (mExtractAction != null) {
                mExtractAction.setOnClickListener(null);
            }
        }
    }

    /** This is called when, while currently displayed in extract mode, the current input target changes. */
    public void onExtractingInputChanged(EditorInfo ei) {
        if (ei.inputType == InputType.TYPE_NULL) {
            requestHideSelf(InputMethodManager.HIDE_NOT_ALWAYS);
        }
    }

    void startExtractingText(boolean inputChanged) {
        final ExtractEditText eet = mExtractEditText;
        if (eet != null && getCurrentInputStarted() && isFullscreenMode()) {
            mExtractedToken++;
            ExtractedTextRequest req = new ExtractedTextRequest();
            req.token = mExtractedToken;
            req.flags = InputConnection.GET_TEXT_WITH_STYLES;
            req.hintMaxLines = 10;
            req.hintMaxChars = 10000;
            InputConnection ic = getCurrentInputConnection();
            mExtractedText = ic == null ? null : ic.getExtractedText(req, InputConnection.GET_EXTRACTED_TEXT_MONITOR);
            if (mExtractedText == null || ic == null) {
                Log.e(TAG, "Unexpected null in startExtractingText : mExtractedText = " + mExtractedText
                        + ", input connection = " + ic);
            }
            final EditorInfo ei = getCurrentInputEditorInfo();

            try {
                eet.startInternalChanges();
                onUpdateExtractingVisibility(ei);
                onUpdateExtractingViews(ei);
                int inputType = ei.inputType;
                if ((inputType & EditorInfo.TYPE_MASK_CLASS) == EditorInfo.TYPE_CLASS_TEXT) {
                    if ((inputType & EditorInfo.TYPE_TEXT_FLAG_IME_MULTI_LINE) != 0) {
                        inputType |= EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE;
                    }
                }
                eet.setInputType(inputType);
                eet.setHint(ei.hintText);
                if (mExtractedText != null) {
                    eet.setEnabled(true);
                    eet.setExtractedText(mExtractedText);
                } else {
                    eet.setEnabled(false);
                    eet.setText("");
                }
            } finally {
                eet.finishInternalChanges();
            }

            if (inputChanged) {
                onExtractingInputChanged(ei);
            }
        }
    }

    private void dispatchOnCurrentInputMethodSubtypeChanged(InputMethodSubtype newSubtype) {
        onCurrentInputMethodSubtypeChanged(newSubtype);
    }

    /** Called when the subtype was changed. */
    protected void onCurrentInputMethodSubtypeChanged(InputMethodSubtype newSubtype) {
    }

    /** @deprecated This method is now always returning 0. */
    @Deprecated
    public int getInputMethodWindowRecommendedHeight() {
        Log.w(TAG, "getInputMethodWindowRecommendedHeight() is deprecated and now always returns 0."
                + " Do not use this method.");
        return 0;
    }

    private int mapToImeWindowStatus() {
        return IME_ACTIVE | (isInputViewShown() ? IME_VISIBLE : 0);
    }

    private void setImeWindowStatus(int visibilityFlags, int backDisposition) {
        a2w.Imes.setImeWindowStatus(this, visibilityFlags, backDisposition);
    }

    /** Performs a dump of the InputMethodService's internal state. */
    @Override protected void dump(FileDescriptor fd, PrintWriter fout, String[] args) {
        final android.util.Printer p = new android.util.PrintWriterPrinter(fout);
        p.println("Input method service state for " + this + ":");
        p.println("  mViewsCreated=" + mViewsCreated);
        p.println("  mDecorViewVisible=" + mDecorViewVisible + " mDecorViewWasVisible=" + mDecorViewWasVisible
                + " mWindowVisible=" + mWindowVisible + " mInShowWindow=" + mInShowWindow);
        p.println("  Configuration=" + getResources().getConfiguration());
        p.println("  mToken=" + mToken);
        p.println("  mInputBinding=" + mInputBinding);
        p.println("  mInputConnection=" + mInputConnection);
        p.println("  mStartedInputConnection=" + mStartedInputConnection);
        p.println("  mInputStarted=" + mInputStarted + " mInputViewStarted=" + mInputViewStarted
                + " mCandidatesViewStarted=" + mCandidatesViewStarted);
        if (mInputEditorInfo != null) {
            p.println("  mInputEditorInfo:");
            mInputEditorInfo.dump(p, "    ");
        } else {
            p.println("  mInputEditorInfo: null");
        }
        p.println("  mShowInputRequested=" + mShowInputRequested + " mLastShowInputRequested=" + mLastShowInputRequested
                + " mShowInputFlags=0x" + Integer.toHexString(mShowInputFlags));
        p.println("  mCandidatesVisibility=" + mCandidatesVisibility + " mFullscreenApplied=" + mFullscreenApplied
                + " mIsFullscreen=" + mIsFullscreen + " mExtractViewHidden=" + mExtractViewHidden);
        if (mExtractedText != null) {
            p.println("  mExtractedText:");
            p.println("    text=" + mExtractedText.text.length() + " chars" + " startOffset=" + mExtractedText.startOffset);
            p.println("    selectionStart=" + mExtractedText.selectionStart + " selectionEnd=" + mExtractedText.selectionEnd
                    + " flags=0x" + Integer.toHexString(mExtractedText.flags));
        } else {
            p.println("  mExtractedText: null");
        }
        p.println("  mExtractedToken=" + mExtractedToken);
        p.println("  mIsInputViewShown=" + mIsInputViewShown + " mStatusIcon=" + mStatusIcon);
        p.println("  mBackDisposition=" + mBackDisposition);
    }

    // ---------------------------------------------------------------- the runtime's side (hidden)

    /** (hidden) the content and visible insets of the shown window, as heights from the bottom of the screen */
    public final int[] a2w$insets() {
        if (mWindow == null || !mDecorViewVisible || mDestroyed) return new int[] {0, 0, 0};
        View decor = mWindow.getWindow().getDecorView();
        int h = decor.getHeight();
        if (h <= 0) return new int[] {0, 0, 0};
        Insets in = mTmpInsets;
        in.contentTopInsets = in.visibleTopInsets = 0;
        in.touchableInsets = Insets.TOUCHABLE_INSETS_FRAME;
        in.touchableRegion.setEmpty();
        onComputeInsets(in);
        int touchTop = in.touchableInsets == Insets.TOUCHABLE_INSETS_CONTENT ? in.contentTopInsets
                : in.touchableInsets == Insets.TOUCHABLE_INSETS_VISIBLE ? in.visibleTopInsets : 0;
        return new int[] {Math.max(0, h - in.contentTopInsets), Math.max(0, h - in.visibleTopInsets), touchTop};
    }
    /** (hidden) whether a touch at a point of the window (window coordinates) is in its touchable insets */
    public final boolean a2w$touchable(int x, int y) {
        Insets in = mTmpInsets;
        in.touchableInsets = Insets.TOUCHABLE_INSETS_FRAME;
        in.touchableRegion.setEmpty();
        onComputeInsets(in);
        switch (in.touchableInsets) {
            case Insets.TOUCHABLE_INSETS_CONTENT: return y >= in.contentTopInsets;
            case Insets.TOUCHABLE_INSETS_VISIBLE: return y >= in.visibleTopInsets;
            case Insets.TOUCHABLE_INSETS_REGION: return in.touchableRegion.contains(x, y);
            default: return true;
        }
    }
    /** (hidden) the window's token, once attached */
    public final IBinder a2w$token() { return mToken; }
}
