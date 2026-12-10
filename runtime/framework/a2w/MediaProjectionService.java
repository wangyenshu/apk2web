package a2w;

import android.app.Activity;
import android.app.AppOpsManager;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.display.DisplayManager;
import android.media.projection.IMediaProjection;
import android.media.projection.IMediaProjectionCallback;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Display;

/**
 * The media projection service (MediaProjectionManagerService) for the app: the consent the projection permission
 * dialog asks (the user's, unless the app's PROJECT_MEDIA op is allowed, as on a device), the projection token it
 * hands back, and the one current projection. A token starts once (the app needs a running foreground service of type
 * mediaProjection when it targets Android 10 or above), makes at most one virtual display and times out after five
 * minutes unused; a new projection stops the current one. What a projection captures is the page's screen (its
 * virtual displays mirror it) and the app's audio.
 */
public final class MediaProjectionService {
    private MediaProjectionService() {}

    /** the projection permission dialog (config_mediaProjectionPermissionDialogComponent) */
    public static final String DIALOG_COMPONENT = "com.android.systemui/com.android.systemui.mediaprojection.permission.MediaProjectionPermissionActivity";
    private static final long TIMEOUT_MS = 5 * 60 * 1000;
    private static Projection sCurrent;

    public static boolean isRequest(Intent intent) {
        android.content.ComponentName c = intent.getComponent();
        return c != null && DIALOG_COMPONENT.equals(c.flattenToString());
    }

    public static boolean isCurrentProjection(IMediaProjection projection) {
        synchronized (MediaProjectionService.class) { return projection != null && projection == sCurrent; }
    }

    /** a projection token: what the dialog hands the app */
    static final class Projection extends IMediaProjection.Stub {
        final int type, uid;
        final String packageName;
        final long createTime = SystemClock.uptimeMillis();
        int countStarts;
        int virtualDisplayId = Display.INVALID_DISPLAY;
        IMediaProjectionCallback callback;
        Projection(int type, int uid, String packageName) { this.type = type; this.uid = uid; this.packageName = packageName; }

        @Override public void start(IMediaProjectionCallback cb) {
            if (cb == null) throw new IllegalArgumentException("callback must not be null");
            Projection old;
            synchronized (MediaProjectionService.class) {
                if (sCurrent == this) { countStarts++; return; }
                int target = ActivityThread.baseContext().getApplicationInfo().targetSdkVersion;
                if (target >= android.os.Build.VERSION_CODES.Q && !ActivityThread.hasForegroundService(ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)) {
                    throw new SecurityException("Media projections require a foreground service of type ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION");
                }
                old = sCurrent;
            }
            // (a new projection stops the current one)
            if (old != null) old.stop();
            synchronized (MediaProjectionService.class) {
                sCurrent = this;
                callback = cb;
                countStarts++;
            }
        }
        @Override public void stop() {
            IMediaProjectionCallback cb;
            synchronized (MediaProjectionService.class) {
                if (sCurrent != this) return;
                sCurrent = null;
                cb = callback;
            }
            Displays.projectionStopped(this);
            android.media.AudioRecord.a2w$projectionStopped(this);
            if (cb != null) { try { cb.onStop(); } catch (android.os.RemoteException e) { } }
        }
        @Override public boolean canProjectAudio() {
            return type == MediaProjectionManager.TYPE_MIRRORING || type == MediaProjectionManager.TYPE_SCREEN_CAPTURE;
        }
        @Override public boolean canProjectVideo() {
            return type == MediaProjectionManager.TYPE_MIRRORING || type == MediaProjectionManager.TYPE_SCREEN_CAPTURE;
        }
        @Override public boolean canProjectSecureVideo() { return false; }
        /** a token used once only: not timed out, started once, no virtual display yet (a re-used one is stopped) */
        @Override public boolean isValid() {
            boolean timedOut = SystemClock.uptimeMillis() - createTime > TIMEOUT_MS;
            boolean valid = !timedOut && countStarts <= 1 && virtualDisplayId == Display.INVALID_DISPLAY;
            if (valid) return true;
            // (apps targeting Android 14 may not re-use their consent; older ones may)
            if (ActivityThread.baseContext().getApplicationInfo().targetSdkVersion < android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true;
            stop();
            throw new SecurityException("Don't re-use the resultData to retrieve the same projection instance, and don't use a token that has "
                    + "timed out. Don't take multiple captures by invoking MediaProjection#createVirtualDisplay multiple times on the same instance.");
        }
        @Override public int applyVirtualDisplayFlags(int flags) {
            if (type == MediaProjectionManager.TYPE_SCREEN_CAPTURE) {
                flags &= ~DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY;
                return flags | DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR | DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION;
            } else if (type == MediaProjectionManager.TYPE_MIRRORING) {
                flags &= ~(DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC | DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR);
                return flags | DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY | DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION;
            } else if (type == MediaProjectionManager.TYPE_PRESENTATION) {
                flags &= ~DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY;
                return flags | DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC | DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION
                        | DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR;
            }
            throw new RuntimeException("Unknown MediaProjection type");
        }
        @Override public void notifyVirtualDisplayCreated(int displayId) { virtualDisplayId = displayId; }
        @Override public int getTaskId() { return -1; }
        @Override public String toString() { return "MediaProjection{type=" + type + ", package=" + packageName + ", uid=" + uid + "}"; }
    }

    /**
     * the projection permission dialog: the app's PROJECT_MEDIA op allowed grants at once, else the user says; the
     * result carries the new token
     */
    public static void request(final Activity from, final Intent intent, final int requestCode) {
        final android.content.Context ctx = from != null ? from : ActivityThread.baseContext();
        final String pkg = ctx.getPackageName();
        final int uid = android.os.Process.myUid();
        final java.util.function.Consumer<Boolean> done = granted -> {
            Intent data = null;
            if (granted) {
                Projection p = new Projection(MediaProjectionManager.TYPE_SCREEN_CAPTURE, uid, pkg);
                data = new Intent();
                data.putExtra(MediaProjectionManager.EXTRA_MEDIA_PROJECTION, p.asBinder());
            }
            if (from != null && requestCode >= 0) {
                final Intent d = data;
                final int code = granted ? Activity.RESULT_OK : Activity.RESULT_CANCELED;
                new Handler(Looper.getMainLooper()).post(() -> android.app.ActivityHooks.result(from, requestCode, code, d));
            }
        };
        AppOpsManager ops = ctx.getSystemService(AppOpsManager.class);
        if (ops.unsafeCheckOpRawNoThrow("android:project_media", uid, pkg) == AppOpsManager.MODE_ALLOWED) {
            done.accept(true);
            return;
        }
        if (from == null) { done.accept(false); return; }
        CharSequence label = from.getApplicationInfo().loadLabel(from.getPackageManager());
        final boolean[] answered = {false};
        java.util.function.Consumer<Boolean> once = granted -> { if (!answered[0]) { answered[0] = true; done.accept(granted); } };
        // (the system UI's activity: over every window of the app, not one of the activity's)
        android.content.Context dialogContext = new android.view.ContextThemeWrapper(from.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
        new android.app.AlertDialog.Builder(dialogContext)
                .setTitle("Start recording or casting with " + label + "?")
                .setMessage(label + " will have access to all of the information that is visible on your screen or played from your device while "
                        + "recording or casting. This includes information such as passwords, payment details, photos, messages, and audio that you play.")
                .setPositiveButton("Start now", (d, w) -> once.accept(true))
                .setNegativeButton("Cancel", (d, w) -> once.accept(false))
                .setOnCancelListener(d -> once.accept(false))
                .show();
    }
}
