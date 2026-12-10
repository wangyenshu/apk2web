package android.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.Pair;
import android.view.Display;
import android.view.View;
import android.view.Window;
import java.util.ArrayList;

/**
 * How an activity is started, kept in AOSP's Bundle form (the keys of AOSP's ActivityOptions) so options survive
 * toBundle/fromBundle and PendingIntents. The page starts activities in place: launch animations are recorded, not
 * played; lock task mode and other displays are refused as ActivityTaskSupervisor refuses them for an app that is not
 * allowlisted; a usage time report is delivered when the user leaves the launched activity's flow (see
 * a2w.ActivityThread).
 */
public class ActivityOptions extends ComponentOptions {
    public static final String EXTRA_USAGE_TIME_REPORT = "android.activity.usage_time";
    public static final String EXTRA_USAGE_TIME_REPORT_PACKAGES = "android.usage_time_packages";
    public static final int MODE_BACKGROUND_ACTIVITY_START_SYSTEM_DEFINED = 0;
    public static final int MODE_BACKGROUND_ACTIVITY_START_ALLOWED = 1;
    public static final int MODE_BACKGROUND_ACTIVITY_START_DENIED = 2;
    /** @hide */
    public static final int MODE_BACKGROUND_ACTIVITY_START_COMPAT = -1;

    /** @hide */ public static final String KEY_PACKAGE_NAME = "android:activity.packageName";
    /** @hide */ public static final String KEY_LAUNCH_BOUNDS = "android:activity.launchBounds";
    /** @hide */ public static final String KEY_ANIM_TYPE = "android:activity.animType";
    /** @hide */ public static final String KEY_ANIM_ENTER_RES_ID = "android:activity.animEnterRes";
    /** @hide */ public static final String KEY_ANIM_EXIT_RES_ID = "android:activity.animExitRes";
    /** @hide */ public static final String KEY_ANIM_IN_PLACE_RES_ID = "android:activity.animInPlaceRes";
    /** @hide */ public static final String KEY_ANIM_BACKGROUND_COLOR = "android:activity.backgroundColor";
    /** @hide */ public static final String KEY_ANIM_THUMBNAIL = "android:activity.animThumbnail";
    /** @hide */ public static final String KEY_ANIM_START_X = "android:activity.animStartX";
    /** @hide */ public static final String KEY_ANIM_START_Y = "android:activity.animStartY";
    /** @hide */ public static final String KEY_ANIM_WIDTH = "android:activity.animWidth";
    /** @hide */ public static final String KEY_ANIM_HEIGHT = "android:activity.animHeight";
    private static final String KEY_LOCK_TASK_MODE = "android:activity.lockTaskMode";
    private static final String KEY_SHARE_IDENTITY = "android:activity.shareIdentity";
    private static final String KEY_LAUNCH_DISPLAY_ID = "android.activity.launchDisplayId";
    private static final String KEY_SPLASH_SCREEN_STYLE = "android.activity.splashScreenStyle";
    private static final String KEY_USAGE_TIME_REPORT = "android:activity.usageTimeReport";
    private static final String KEY_INSTANT_APP_VERIFICATION_BUNDLE = "android:instantapps.installerbundle";
    private static final String KEY_LAUNCH_INTO_PIP_PARAMS = "android.activity.launchIntoPipParams";
    private static final String KEY_PENDING_INTENT_CREATOR_BACKGROUND_ACTIVITY_START_MODE =
            "android.activity.pendingIntentCreatorBackgroundActivityStartMode";
    /** web: AOSP keeps a SceneTransitionInfo; the shared element names are what survives here */
    private static final String KEY_SHARED_ELEMENT_NAMES = "android:activity.sharedElementNames";

    /** @hide */ public static final int ANIM_UNDEFINED = -1;
    /** @hide */ public static final int ANIM_NONE = 0;
    /** @hide */ public static final int ANIM_CUSTOM = 1;
    /** @hide */ public static final int ANIM_SCALE_UP = 2;
    /** @hide */ public static final int ANIM_THUMBNAIL_SCALE_UP = 3;
    /** @hide */ public static final int ANIM_THUMBNAIL_SCALE_DOWN = 4;
    /** @hide */ public static final int ANIM_SCENE_TRANSITION = 5;
    /** @hide */ public static final int ANIM_DEFAULT = 6;
    /** @hide */ public static final int ANIM_LAUNCH_TASK_BEHIND = 7;
    /** @hide */ public static final int ANIM_CUSTOM_IN_PLACE = 10;
    /** @hide */ public static final int ANIM_CLIP_REVEAL = 11;

    private static final int SPLASH_SCREEN_STYLE_UNDEFINED = -1;

    private String mPackageName;
    private Rect mLaunchBounds;
    private int mAnimationType = ANIM_UNDEFINED;
    private int mCustomEnterResId, mCustomExitResId, mCustomInPlaceResId, mCustomBackgroundColor;
    private Bitmap mThumbnail;
    private int mStartX, mStartY, mWidth, mHeight;
    private boolean mLockTaskMode, mShareIdentity;
    private int mLaunchDisplayId = Display.INVALID_DISPLAY;
    private int mSplashScreenStyle = SPLASH_SCREEN_STYLE_UNDEFINED;
    private PendingIntent mUsageTimeReport;
    private Bundle mAppVerificationBundle;
    private PictureInPictureParams mLaunchIntoPipParams;
    private int mPendingIntentCreatorBackgroundActivityStartMode = MODE_BACKGROUND_ACTIVITY_START_SYSTEM_DEFINED;
    private ArrayList<String> mSharedElementNames;

    /** @hide */
    public ActivityOptions() {
        super();
    }

    /** @hide */
    public ActivityOptions(Bundle opts) {
        super(opts);
        mPackageName = opts.getString(KEY_PACKAGE_NAME);
        mLaunchBounds = opts.getParcelable(KEY_LAUNCH_BOUNDS);
        mAnimationType = opts.getInt(KEY_ANIM_TYPE, ANIM_UNDEFINED);
        switch (mAnimationType) {
            case ANIM_CUSTOM:
                mCustomEnterResId = opts.getInt(KEY_ANIM_ENTER_RES_ID, 0);
                mCustomExitResId = opts.getInt(KEY_ANIM_EXIT_RES_ID, 0);
                mCustomBackgroundColor = opts.getInt(KEY_ANIM_BACKGROUND_COLOR, 0);
                break;
            case ANIM_CUSTOM_IN_PLACE:
                mCustomInPlaceResId = opts.getInt(KEY_ANIM_IN_PLACE_RES_ID, 0);
                break;
            case ANIM_SCALE_UP:
            case ANIM_CLIP_REVEAL:
                mStartX = opts.getInt(KEY_ANIM_START_X, 0);
                mStartY = opts.getInt(KEY_ANIM_START_Y, 0);
                mWidth = opts.getInt(KEY_ANIM_WIDTH, 0);
                mHeight = opts.getInt(KEY_ANIM_HEIGHT, 0);
                break;
            case ANIM_THUMBNAIL_SCALE_UP:
            case ANIM_THUMBNAIL_SCALE_DOWN:
                mThumbnail = opts.getParcelable(KEY_ANIM_THUMBNAIL);
                mStartX = opts.getInt(KEY_ANIM_START_X, 0);
                mStartY = opts.getInt(KEY_ANIM_START_Y, 0);
                mWidth = opts.getInt(KEY_ANIM_WIDTH, 0);
                mHeight = opts.getInt(KEY_ANIM_HEIGHT, 0);
                break;
            case ANIM_SCENE_TRANSITION:
                mSharedElementNames = opts.getStringArrayList(KEY_SHARED_ELEMENT_NAMES);
                break;
        }
        mLockTaskMode = opts.getBoolean(KEY_LOCK_TASK_MODE, false);
        mShareIdentity = opts.getBoolean(KEY_SHARE_IDENTITY, false);
        mLaunchDisplayId = opts.getInt(KEY_LAUNCH_DISPLAY_ID, Display.INVALID_DISPLAY);
        mSplashScreenStyle = opts.getInt(KEY_SPLASH_SCREEN_STYLE, SPLASH_SCREEN_STYLE_UNDEFINED);
        mUsageTimeReport = opts.getParcelable(KEY_USAGE_TIME_REPORT);
        mAppVerificationBundle = opts.getBundle(KEY_INSTANT_APP_VERIFICATION_BUNDLE);
        mLaunchIntoPipParams = opts.getParcelable(KEY_LAUNCH_INTO_PIP_PARAMS);
        mPendingIntentCreatorBackgroundActivityStartMode = opts.getInt(
                KEY_PENDING_INTENT_CREATOR_BACKGROUND_ACTIVITY_START_MODE, MODE_BACKGROUND_ACTIVITY_START_SYSTEM_DEFINED);
    }

    /** @hide */
    public static ActivityOptions fromBundle(Bundle bOptions) {
        return bOptions != null ? new ActivityOptions(bOptions) : null;
    }

    public static ActivityOptions makeBasic() {
        return new ActivityOptions();
    }

    public static ActivityOptions makeCustomAnimation(Context context, int enterResId, int exitResId) {
        return makeCustomAnimation(context, enterResId, exitResId, 0);
    }

    public static ActivityOptions makeCustomAnimation(Context context, int enterResId, int exitResId, int backgroundColor) {
        ActivityOptions opts = new ActivityOptions();
        opts.mPackageName = context.getPackageName();
        opts.mAnimationType = ANIM_CUSTOM;
        opts.mCustomEnterResId = enterResId;
        opts.mCustomExitResId = exitResId;
        opts.mCustomBackgroundColor = backgroundColor;
        return opts;
    }

    /** @hide */
    public static ActivityOptions makeCustomInPlaceAnimation(Context context, int animId) {
        if (animId == 0) throw new RuntimeException("You must specify a valid animation.");
        ActivityOptions opts = new ActivityOptions();
        opts.mPackageName = context.getPackageName();
        opts.mAnimationType = ANIM_CUSTOM_IN_PLACE;
        opts.mCustomInPlaceResId = animId;
        return opts;
    }

    public static ActivityOptions makeScaleUpAnimation(View source, int startX, int startY, int width, int height) {
        return makeRevealAnimation(ANIM_SCALE_UP, source, startX, startY, width, height);
    }

    public static ActivityOptions makeClipRevealAnimation(View source, int startX, int startY, int width, int height) {
        return makeRevealAnimation(ANIM_CLIP_REVEAL, source, startX, startY, width, height);
    }

    private static ActivityOptions makeRevealAnimation(int type, View source, int startX, int startY, int width, int height) {
        ActivityOptions opts = new ActivityOptions();
        opts.mPackageName = source.getContext().getPackageName();
        opts.mAnimationType = type;
        int[] pts = new int[2];
        source.getLocationOnScreen(pts);
        opts.mStartX = pts[0] + startX;
        opts.mStartY = pts[1] + startY;
        opts.mWidth = width;
        opts.mHeight = height;
        return opts;
    }

    public static ActivityOptions makeThumbnailScaleUpAnimation(View source, Bitmap thumbnail, int startX, int startY) {
        ActivityOptions opts = new ActivityOptions();
        opts.mPackageName = source.getContext().getPackageName();
        opts.mAnimationType = ANIM_THUMBNAIL_SCALE_UP;
        opts.mThumbnail = thumbnail;
        int[] pts = new int[2];
        source.getLocationOnScreen(pts);
        opts.mStartX = pts[0] + startX;
        opts.mStartY = pts[1] + startY;
        return opts;
    }

    public static ActivityOptions makeSceneTransitionAnimation(Activity activity, View sharedElement, String sharedElementName) {
        return makeSceneTransitionAnimation(activity, Pair.create(sharedElement, sharedElementName));
    }

    /**
     * Without Window.FEATURE_ACTIVITY_TRANSITIONS the start is a default one (as AOSP's); with it the shared element
     * names are kept (the page does not play the transition).
     */
    @SafeVarargs
    public static ActivityOptions makeSceneTransitionAnimation(Activity activity, Pair<View, String>... sharedElements) {
        ActivityOptions opts = new ActivityOptions();
        Window window = activity.getWindow();
        if (window == null || !window.hasFeature(Window.FEATURE_ACTIVITY_TRANSITIONS)) {
            opts.mAnimationType = ANIM_DEFAULT;
            return opts;
        }
        opts.mAnimationType = ANIM_SCENE_TRANSITION;
        ArrayList<String> names = new ArrayList<>();
        if (sharedElements != null) {
            for (Pair<View, String> sharedElement : sharedElements) {
                String sharedElementName = sharedElement.second;
                if (sharedElementName == null) {
                    throw new IllegalArgumentException("Shared element name must not be null");
                }
                if (sharedElement.first == null) {
                    throw new IllegalArgumentException("Shared element must not be null");
                }
                names.add(sharedElementName);
            }
        }
        opts.mSharedElementNames = names;
        return opts;
    }

    public static ActivityOptions makeTaskLaunchBehind() {
        ActivityOptions opts = new ActivityOptions();
        opts.mAnimationType = ANIM_LAUNCH_TASK_BEHIND;
        return opts;
    }

    public static ActivityOptions makeLaunchIntoPip(PictureInPictureParams pictureInPictureParams) {
        if (pictureInPictureParams == null) throw new NullPointerException("pictureInPictureParams");
        ActivityOptions opts = makeBasic();
        opts.mLaunchIntoPipParams = pictureInPictureParams;
        return opts;
    }

    /** @hide */ public String getPackageName() { return mPackageName; }
    /** @hide */ public int getAnimationType() { return mAnimationType; }
    /** @hide */ public int getCustomEnterResId() { return mCustomEnterResId; }
    /** @hide */ public int getCustomExitResId() { return mCustomExitResId; }
    /** @hide */ public int getCustomInPlaceResId() { return mCustomInPlaceResId; }
    /** @hide */ public int getCustomBackgroundColor() { return mCustomBackgroundColor; }
    /** @hide */ public Bitmap getThumbnail() { return mThumbnail; }
    /** @hide */ public int getStartX() { return mStartX; }
    /** @hide */ public int getStartY() { return mStartY; }
    /** @hide */ public int getWidth() { return mWidth; }
    /** @hide */ public int getHeight() { return mHeight; }
    /** @hide */ public PendingIntent getUsageTimeReport() { return mUsageTimeReport; }
    /** @hide */ public PictureInPictureParams getLaunchIntoPipParams() { return mLaunchIntoPipParams; }
    /** @hide */ public boolean isLaunchIntoPip() { return mLaunchIntoPipParams != null; }
    /** @hide */ public ArrayList<String> getSharedElementNames() { return mSharedElementNames; }

    public ActivityOptions setLaunchBounds(Rect screenSpacePixelRect) {
        mLaunchBounds = screenSpacePixelRect != null ? new Rect(screenSpacePixelRect) : null;
        return this;
    }

    public Rect getLaunchBounds() { return mLaunchBounds; }

    public boolean getLockTaskMode() { return mLockTaskMode; }

    public ActivityOptions setLockTaskEnabled(boolean lockTaskMode) {
        mLockTaskMode = lockTaskMode;
        return this;
    }

    public boolean isShareIdentityEnabled() { return mShareIdentity; }

    public ActivityOptions setShareIdentityEnabled(boolean shareIdentity) {
        mShareIdentity = shareIdentity;
        return this;
    }

    public int getSplashScreenStyle() { return mSplashScreenStyle; }

    /** only SPLASH_SCREEN_STYLE_ICON and SPLASH_SCREEN_STYLE_SOLID_COLOR are taken (others are ignored, as AOSP's) */
    public ActivityOptions setSplashScreenStyle(int style) {
        if (style == android.window.SplashScreen.SPLASH_SCREEN_STYLE_ICON
                || style == android.window.SplashScreen.SPLASH_SCREEN_STYLE_SOLID_COLOR) {
            mSplashScreenStyle = style;
        }
        return this;
    }

    public int getLaunchDisplayId() { return mLaunchDisplayId; }

    public ActivityOptions setLaunchDisplayId(int launchDisplayId) {
        mLaunchDisplayId = launchDisplayId;
        return this;
    }

    public ActivityOptions setPendingIntentCreatorBackgroundActivityStartMode(int mode) {
        mPendingIntentCreatorBackgroundActivityStartMode = mode;
        return this;
    }

    public int getPendingIntentCreatorBackgroundActivityStartMode() {
        return mPendingIntentCreatorBackgroundActivityStartMode;
    }

    @Override
    public ActivityOptions setPendingIntentBackgroundActivityStartMode(int state) {
        super.setPendingIntentBackgroundActivityStartMode(state);
        return this;
    }

    @Override
    public int getPendingIntentBackgroundActivityStartMode() {
        return super.getPendingIntentBackgroundActivityStartMode();
    }

    @Override
    @Deprecated
    public void setPendingIntentBackgroundActivityLaunchAllowed(boolean allowed) {
        super.setPendingIntentBackgroundActivityLaunchAllowed(allowed);
    }

    @Override
    @Deprecated
    public boolean isPendingIntentBackgroundActivityLaunchAllowed() {
        return super.isPendingIntentBackgroundActivityLaunchAllowed();
    }

    /** Takes the animation of otherOptions when it has one (as AOSP's update), and its other set values. */
    public void update(ActivityOptions otherOptions) {
        if (otherOptions.mPackageName != null) mPackageName = otherOptions.mPackageName;
        if (otherOptions.mUsageTimeReport != null) mUsageTimeReport = otherOptions.mUsageTimeReport;
        switch (otherOptions.mAnimationType) {
            case ANIM_CUSTOM:
                mAnimationType = otherOptions.mAnimationType;
                mCustomEnterResId = otherOptions.mCustomEnterResId;
                mCustomExitResId = otherOptions.mCustomExitResId;
                mCustomBackgroundColor = otherOptions.mCustomBackgroundColor;
                mThumbnail = null;
                break;
            case ANIM_CUSTOM_IN_PLACE:
                mAnimationType = otherOptions.mAnimationType;
                mCustomInPlaceResId = otherOptions.mCustomInPlaceResId;
                break;
            case ANIM_SCALE_UP:
            case ANIM_CLIP_REVEAL:
                mAnimationType = otherOptions.mAnimationType;
                mStartX = otherOptions.mStartX;
                mStartY = otherOptions.mStartY;
                mWidth = otherOptions.mWidth;
                mHeight = otherOptions.mHeight;
                mThumbnail = null;
                break;
            case ANIM_THUMBNAIL_SCALE_UP:
            case ANIM_THUMBNAIL_SCALE_DOWN:
                mAnimationType = otherOptions.mAnimationType;
                mThumbnail = otherOptions.mThumbnail;
                mStartX = otherOptions.mStartX;
                mStartY = otherOptions.mStartY;
                break;
            case ANIM_SCENE_TRANSITION:
                mAnimationType = otherOptions.mAnimationType;
                mSharedElementNames = otherOptions.mSharedElementNames;
                mThumbnail = null;
                break;
            case ANIM_DEFAULT:
            case ANIM_LAUNCH_TASK_BEHIND:
                mAnimationType = otherOptions.mAnimationType;
                break;
        }
        mLockTaskMode = otherOptions.mLockTaskMode;
        if (otherOptions.mLaunchBounds != null) mLaunchBounds = otherOptions.mLaunchBounds;
        if (otherOptions.mLaunchDisplayId != Display.INVALID_DISPLAY) mLaunchDisplayId = otherOptions.mLaunchDisplayId;
        if (otherOptions.mSplashScreenStyle != SPLASH_SCREEN_STYLE_UNDEFINED) mSplashScreenStyle = otherOptions.mSplashScreenStyle;
        if (otherOptions.mLaunchIntoPipParams != null) mLaunchIntoPipParams = otherOptions.mLaunchIntoPipParams;
    }

    @Override
    public Bundle toBundle() {
        Bundle b = super.toBundle();
        if (mPackageName != null) b.putString(KEY_PACKAGE_NAME, mPackageName);
        if (mLaunchBounds != null) b.putParcelable(KEY_LAUNCH_BOUNDS, mLaunchBounds);
        if (mAnimationType != ANIM_UNDEFINED) b.putInt(KEY_ANIM_TYPE, mAnimationType);
        switch (mAnimationType) {
            case ANIM_CUSTOM:
                b.putInt(KEY_ANIM_ENTER_RES_ID, mCustomEnterResId);
                b.putInt(KEY_ANIM_EXIT_RES_ID, mCustomExitResId);
                b.putInt(KEY_ANIM_BACKGROUND_COLOR, mCustomBackgroundColor);
                break;
            case ANIM_CUSTOM_IN_PLACE:
                b.putInt(KEY_ANIM_IN_PLACE_RES_ID, mCustomInPlaceResId);
                break;
            case ANIM_SCALE_UP:
            case ANIM_CLIP_REVEAL:
                b.putInt(KEY_ANIM_START_X, mStartX);
                b.putInt(KEY_ANIM_START_Y, mStartY);
                b.putInt(KEY_ANIM_WIDTH, mWidth);
                b.putInt(KEY_ANIM_HEIGHT, mHeight);
                break;
            case ANIM_THUMBNAIL_SCALE_UP:
            case ANIM_THUMBNAIL_SCALE_DOWN:
                if (mThumbnail != null) b.putParcelable(KEY_ANIM_THUMBNAIL, mThumbnail);
                b.putInt(KEY_ANIM_START_X, mStartX);
                b.putInt(KEY_ANIM_START_Y, mStartY);
                b.putInt(KEY_ANIM_WIDTH, mWidth);
                b.putInt(KEY_ANIM_HEIGHT, mHeight);
                break;
            case ANIM_SCENE_TRANSITION:
                if (mSharedElementNames != null) b.putStringArrayList(KEY_SHARED_ELEMENT_NAMES, mSharedElementNames);
                break;
        }
        if (mLockTaskMode) b.putBoolean(KEY_LOCK_TASK_MODE, mLockTaskMode);
        if (mShareIdentity) b.putBoolean(KEY_SHARE_IDENTITY, mShareIdentity);
        if (mLaunchDisplayId != Display.INVALID_DISPLAY) b.putInt(KEY_LAUNCH_DISPLAY_ID, mLaunchDisplayId);
        if (mSplashScreenStyle != SPLASH_SCREEN_STYLE_UNDEFINED) b.putInt(KEY_SPLASH_SCREEN_STYLE, mSplashScreenStyle);
        if (mUsageTimeReport != null) b.putParcelable(KEY_USAGE_TIME_REPORT, mUsageTimeReport);
        if (mAppVerificationBundle != null) b.putBundle(KEY_INSTANT_APP_VERIFICATION_BUNDLE, mAppVerificationBundle);
        if (mLaunchIntoPipParams != null) b.putParcelable(KEY_LAUNCH_INTO_PIP_PARAMS, (Parcelable) mLaunchIntoPipParams);
        if (mPendingIntentCreatorBackgroundActivityStartMode != MODE_BACKGROUND_ACTIVITY_START_SYSTEM_DEFINED) {
            b.putInt(KEY_PENDING_INTENT_CREATOR_BACKGROUND_ACTIVITY_START_MODE, mPendingIntentCreatorBackgroundActivityStartMode);
        }
        return b;
    }

    /** The receiver gets the time the user spends in the launched activity's flow when they leave it. */
    public void requestUsageTimeReport(PendingIntent receiver) {
        mUsageTimeReport = receiver;
    }

    /** For instant app installers (none here): kept in the options. */
    public ActivityOptions setAppVerificationBundle(Bundle bundle) {
        mAppVerificationBundle = bundle;
        return this;
    }

    /** @hide */
    public Bundle popAppVerificationBundle() {
        Bundle out = mAppVerificationBundle;
        mAppVerificationBundle = null;
        return out;
    }

    @Override
    public String toString() {
        return "ActivityOptions(" + hashCode() + "), mPackageName=" + mPackageName
                + ", mAnimationType=" + mAnimationType + ", mStartX=" + mStartX + ", mStartY="
                + mStartY + ", mWidth=" + mWidth + ", mHeight=" + mHeight + ", mLaunchDisplayId="
                + mLaunchDisplayId;
    }
}
