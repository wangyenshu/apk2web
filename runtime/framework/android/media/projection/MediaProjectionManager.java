// Ported from AOSP platform/frameworks/base media/java/android/media/projection/MediaProjectionManager.java (Apache
// License 2.0): the app's side, over the runtime's media projection service (a2w.MediaProjectionService); the
// service-only watchers (MANAGE_MEDIA_PROJECTION) are left out.
package android.media.projection;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;

/** Manages the retrieval of certain types of {@link MediaProjection} tokens. */
public final class MediaProjectionManager {
    private static final String TAG = "MediaProjectionManager";

    /** @hide */
    public static final String EXTRA_MEDIA_PROJECTION_CONFIG = "android.media.projection.extra.EXTRA_MEDIA_PROJECTION_CONFIG";
    /** @hide */
    public static final String EXTRA_APP_TOKEN = "android.media.projection.extra.EXTRA_APP_TOKEN";
    /** @hide */
    public static final String EXTRA_MEDIA_PROJECTION = "android.media.projection.extra.EXTRA_MEDIA_PROJECTION";
    /** @hide */
    public static final String EXTRA_LAUNCH_COOKIE = "android.media.projection.extra.EXTRA_LAUNCH_COOKIE";
    /** @hide */
    public static final int TYPE_SCREEN_CAPTURE = 0;
    /** @hide */
    public static final int TYPE_MIRRORING = 1;
    /** @hide */
    public static final int TYPE_PRESENTATION = 2;

    private final Context mContext;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public MediaProjectionManager(a2w.Hidden hidden) { this(a2w.ActivityThread.baseContext()); }
    /** @hide */
    public MediaProjectionManager(Context context) {
        mContext = context;
    }

    /**
     * Returns an Intent that <b>must</b> be passed to {@link Activity#startActivityForResult(Intent, int)} in order to
     * start screen capture. The activity will prompt the user whether to allow screen capture. The result of this
     * activity (via onActivityResult) should be passed to getMediaProjection.
     */
    public Intent createScreenCaptureIntent() {
        Intent i = new Intent();
        i.setComponent(ComponentName.unflattenFromString(a2w.MediaProjectionService.DIALOG_COMPONENT));
        return i;
    }

    /** Returns an {@link Intent} that <b>must</b> be passed to startActivityForResult, with the capture's configuration. */
    public Intent createScreenCaptureIntent(MediaProjectionConfig config) {
        Intent i = createScreenCaptureIntent();
        i.putExtra(EXTRA_MEDIA_PROJECTION_CONFIG, config);
        return i;
    }

    /**
     * Retrieves the {@link MediaProjection} obtained from a successful screen capture request. The result code and
     * data from the request are provided by overriding onActivityResult. Starting the projection needs a running
     * foreground service of type mediaProjection (apps targeting Android 10 or above).
     *
     * @return The media projection obtained from a successful screen capture request, or null if the result of the
     *         screen capture request is not {@link Activity#RESULT_OK RESULT_OK}.
     */
    public MediaProjection getMediaProjection(int resultCode, Intent resultData) {
        if (resultCode != Activity.RESULT_OK || resultData == null) {
            return null;
        }
        IBinder projection = resultData.getIBinderExtra(EXTRA_MEDIA_PROJECTION);
        if (projection == null) {
            return null;
        }
        // Don't do anything here if app is re-using the token; we check how often IMediaProjection#start is invoked.
        // Fail to the app when they start recording.
        return new MediaProjection(mContext, IMediaProjection.Stub.asInterface(projection));
    }

    /** @hide Stops the current projection, if there is one. */
    public void stopActiveProjection() {
        if (mContext.checkSelfPermission("android.permission.MANAGE_MEDIA_PROJECTION") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            throw new SecurityException("Requires MANAGE_MEDIA_PROJECTION in order to stop the active projection");
        }
    }
}
