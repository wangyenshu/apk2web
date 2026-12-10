package a2w;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.ApkChecksum;
import android.content.pm.ArchivedPackageInfo;
import android.content.pm.Checksum;
import android.content.pm.IOnChecksumsReadyListener;
import android.content.pm.IPackageInstaller;
import android.content.pm.IPackageInstallerCallback;
import android.content.pm.IPackageInstallerSession;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.ParceledListSlice;
import android.content.pm.VersionedPackage;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.ParcelableException;
import android.os.RemoteCallback;
import android.os.RemoteException;
import android.os.SystemClock;
import android.os.UserHandle;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * The package installer service in the page (IPackageInstaller): sessions staged in /data/app/vmdl<id>.tmp of the
 * page's file system, checked when sealed (APKs that a2w.ApkArchive reads, one package), and committed as the platform
 * commits an app's session without INSTALL_PACKAGES: STATUS_PENDING_USER_ACTION with the confirmation intent. The page
 * runs one app and installs no other, so the confirmation (started by the app) tells the user and the session ends
 * STATUS_FAILURE_BLOCKED; uninstalling the app itself ends the same way. Sessions live as long as the page.
 */
public final class PackageInstallerService extends IPackageInstaller.Stub {
    private static PackageInstallerService sInstance;
    public static synchronized PackageInstallerService get() {
        if (sInstance == null) sInstance = new PackageInstallerService();
        return sInstance;
    }

    static final String ACTION_CONFIRM_INSTALL = "android.content.pm.action.CONFIRM_INSTALL";
    static final String ACTION_CONFIRM_PRE_APPROVAL = "android.content.pm.action.CONFIRM_PRE_APPROVAL";
    static final String EXTRA_CALLBACK = "android.content.pm.extra.CALLBACK";
    static final String BLOCKED = "Installing apps isn't possible on the page";
    private static final long MAX_CONSTRAINTS_TIMEOUT = 7L * 24 * 60 * 60 * 1000;

    private final Map<Integer, Session> mSessions = new HashMap<>();
    private final List<IPackageInstallerCallback> mCallbacks = new ArrayList<>();
    private final Random mRandom = new Random();
    private final File mStageRoot = new File("/data/app");
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private PackageInstallerService() {
        // sessions do not outlive the page: what an earlier one staged goes
        File[] old = mStageRoot.listFiles();
        if (old != null) for (File f : old) if (f.getName().startsWith("vmdl") && f.getName().endsWith(".tmp")) delete(f);
    }

    private static void delete(File f) {
        File[] c = f.listFiles();
        if (c != null) for (File x : c) delete(x);
        f.delete();
    }

    static Context context() { return ActivityThread.baseContext(); }
    static String myPackage() { return context().getPackageName(); }

    // ------------------------------------------------------------------ callbacks

    private void dispatch(java.util.function.Consumer<IPackageInstallerCallback> call) {
        List<IPackageInstallerCallback> l;
        synchronized (mCallbacks) { l = new ArrayList<>(mCallbacks); }
        for (IPackageInstallerCallback c : l) {
            try { call.accept(c); } catch (RuntimeException e) { android.util.Log.w("PackageInstaller", "callback failed", e); }
        }
    }
    private static void call(IPackageInstallerCallback c, Remote r) {
        try { r.run(c); } catch (RemoteException e) { /* (in-process) */ }
    }
    private interface Remote { void run(IPackageInstallerCallback c) throws RemoteException; }

    @Override public void registerCallback(IPackageInstallerCallback callback, int userId) {
        synchronized (mCallbacks) { mCallbacks.add(callback); }
    }
    @Override public void unregisterCallback(IPackageInstallerCallback callback) {
        synchronized (mCallbacks) {
            for (int i = mCallbacks.size() - 1; i >= 0; i--) if (mCallbacks.get(i).asBinder() == callback.asBinder()) mCallbacks.remove(i);
        }
    }

    // ------------------------------------------------------------------ status

    static void sendStatus(IntentSender receiver, int sessionId, String packageName, int status, String message, Intent userAction) {
        if (receiver == null) return;
        Intent fillIn = new Intent();
        if (sessionId != 0) fillIn.putExtra(PackageInstaller.EXTRA_SESSION_ID, sessionId);
        if (packageName != null) fillIn.putExtra(PackageInstaller.EXTRA_PACKAGE_NAME, packageName);
        fillIn.putExtra(PackageInstaller.EXTRA_STATUS, status);
        if (message != null) fillIn.putExtra(PackageInstaller.EXTRA_STATUS_MESSAGE, message);
        if (userAction != null) fillIn.putExtra(Intent.EXTRA_INTENT, userAction);
        try {
            receiver.sendIntent(context(), 0, fillIn, null, null);
        } catch (IntentSender.SendIntentException e) {
            android.util.Log.w("PackageInstaller", "status not delivered", e);
        }
    }

    // ------------------------------------------------------------------ sessions

    @Override public int createSession(PackageInstaller.SessionParams params, String installerPackageName, String installerAttributionTag, int userId) {
        if (params.mode != PackageInstaller.SessionParams.MODE_FULL_INSTALL && params.mode != PackageInstaller.SessionParams.MODE_INHERIT_EXISTING) {
            throw new IllegalArgumentException("Invalid install mode: " + params.mode);
        }
        if (installerPackageName != null && !installerPackageName.equals(myPackage())) {
            throw new SecurityException("Caller has no access to installer package " + installerPackageName);
        }
        if ((params.installFlags & 0x00200000 /* INSTALL_STAGED */) != 0 || params.isStaged) {
            throw new SecurityException("You need the android.permission.INSTALL_PACKAGES permission to use staged sessions");
        }
        Session s;
        synchronized (mSessions) {
            int active = 0;
            for (Session x : mSessions.values()) if (!x.destroyed) active++;
            if (active >= 1024) throw new IllegalStateException("Too many active sessions for UID " + android.os.Process.myUid());
            int id;
            do { id = mRandom.nextInt(Integer.MAX_VALUE - 1) + 1; } while (mSessions.containsKey(id));
            s = new Session(id, params, installerPackageName, installerAttributionTag);
            mSessions.put(id, s);
        }
        final int sid = s.id;
        dispatch(c -> call(c, x -> x.onSessionCreated(sid)));
        return sid;
    }

    private Session session(int sessionId) {
        Session s;
        synchronized (mSessions) { s = mSessions.get(sessionId); }
        if (s == null || s.destroyed) throw new SecurityException("Caller has no access to session " + sessionId);
        return s;
    }

    @Override public void updateSessionAppIcon(int sessionId, Bitmap appIcon) {
        Session s = session(sessionId);
        s.params.appIcon = appIcon;
        s.params.appIconLastModified = -1;
        dispatch(c -> call(c, x -> x.onSessionBadgingChanged(sessionId)));
    }
    @Override public void updateSessionAppLabel(int sessionId, String appLabel) {
        Session s = session(sessionId);
        s.params.appLabel = appLabel;
        dispatch(c -> call(c, x -> x.onSessionBadgingChanged(sessionId)));
    }
    @Override public void abandonSession(int sessionId) { session(sessionId).abandon(); }
    @Override public IPackageInstallerSession openSession(int sessionId) {
        Session s = session(sessionId);
        s.open();
        return s;
    }
    @Override public PackageInstaller.SessionInfo getSessionInfo(int sessionId) {
        Session s;
        synchronized (mSessions) { s = mSessions.get(sessionId); }
        return s == null || s.destroyed ? null : s.info(true);
    }
    private ParceledListSlice<PackageInstaller.SessionInfo> list(String installer, boolean stagedOnly) {
        List<PackageInstaller.SessionInfo> l = new ArrayList<>();
        synchronized (mSessions) {
            for (Session s : mSessions.values()) {
                if (s.destroyed) continue;
                if (installer != null && !installer.equals(s.installerPackageName)) continue;
                if (stagedOnly && !s.params.isStaged) continue;
                l.add(s.info(false));
            }
        }
        return new ParceledListSlice<>(l);
    }
    @Override public ParceledListSlice<PackageInstaller.SessionInfo> getAllSessions(int userId) { return list(null, false); }
    @Override public ParceledListSlice<PackageInstaller.SessionInfo> getMySessions(String installerPackageName, int userId) { return list(installerPackageName, false); }
    @Override public ParceledListSlice<PackageInstaller.SessionInfo> getStagedSessions() { return list(null, true); }

    // ------------------------------------------------------------------ uninstalling, existing packages, archiving

    @Override public void uninstall(VersionedPackage versionedPackage, String callerPackageName, int flags, IntentSender statusReceiver, int userId) {
        String pkg = versionedPackage.getPackageName();
        if (!pkg.equals(myPackage())) {
            sendStatus(statusReceiver, 0, pkg, PackageInstaller.STATUS_FAILURE, "DELETE_FAILED_INTERNAL_ERROR: package " + pkg + " is not installed", null);
            return;
        }
        long v = versionedPackage.getLongVersionCode();
        if (v != PackageManager.VERSION_CODE_HIGHEST) {
            long mine = 1;
            try { mine = context().getPackageManager().getPackageInfo(pkg, 0).getLongVersionCode(); } catch (PackageManager.NameNotFoundException e) { }
            if (v != mine) {
                sendStatus(statusReceiver, 0, pkg, PackageInstaller.STATUS_FAILURE, "DELETE_FAILED_INTERNAL_ERROR: no version " + v + " of " + pkg, null);
                return;
            }
        }
        // the uninstaller asks the user (an app without DELETE_PACKAGES)
        Intent confirm = new Intent(Intent.ACTION_UNINSTALL_PACKAGE, android.net.Uri.fromParts("package", pkg, null));
        confirm.putExtra(EXTRA_CALLBACK, new Pending(statusReceiver, 0, pkg));
        sendStatus(statusReceiver, 0, pkg, PackageInstaller.STATUS_PENDING_USER_ACTION, null, confirm);
    }
    @Override public void uninstallExistingPackage(VersionedPackage versionedPackage, String callerPackageName, IntentSender statusReceiver, int userId) {
        throw new SecurityException("Neither user " + android.os.Process.myUid() + " nor current process has android.permission.DELETE_PACKAGES.");
    }
    @Override public void installExistingPackage(String packageName, int installFlags, int installReason, IntentSender statusReceiver, int userId, List<String> whiteListedPermissions) {
        throw new SecurityException("Neither user " + android.os.Process.myUid() + " nor current process has android.permission.INSTALL_PACKAGES.");
    }
    @Override public void setPermissionsResult(int sessionId, boolean accepted) {
        throw new SecurityException("Neither user " + android.os.Process.myUid() + " nor current process has android.permission.INSTALL_PACKAGES.");
    }
    @Override public void requestArchive(String packageName, String callerPackageName, int flags, IntentSender statusReceiver, UserHandle userHandle) {
        if (!packageName.equals(myPackage())) throw new ParcelableException(new PackageManager.NameNotFoundException("Package " + packageName + " not found."));
        // (archiving needs an installer of record that can unarchive: the page's app has none)
        sendStatus(statusReceiver, 0, packageName, PackageInstaller.STATUS_FAILURE,
                "No installer found to unarchive app " + packageName + ".", null);
    }
    @Override public void requestUnarchive(String packageName, String callerPackageName, IntentSender statusReceiver, UserHandle userHandle) {
        if (!packageName.equals(myPackage())) throw new ParcelableException(new PackageManager.NameNotFoundException("Package " + packageName + " not found."));
        throw new ParcelableException(new IOException("Package " + packageName + " is not archived."));
    }
    @Override public void installPackageArchived(ArchivedPackageInfo archivedPackage, PackageInstaller.SessionParams params, IntentSender statusReceiver,
            String installerPackageName, UserHandle userHandle) {
        throw new SecurityException("Neither user " + android.os.Process.myUid() + " nor current process has android.permission.INSTALL_PACKAGES.");
    }
    @Override public void reportUnarchivalStatus(int unarchiveId, int status, long requiredStorageBytes, PendingIntent userActionIntent, UserHandle userHandle) {
        throw new ParcelableException(new PackageManager.NameNotFoundException("Invalid unarchiveId: " + unarchiveId));
    }

    // ------------------------------------------------------------------ install constraints

    /** the constraints for these packages now: only the app itself runs, in front while its page is shown */
    static PackageInstaller.InstallConstraintsResult evaluate(List<String> packageNames, PackageInstaller.InstallConstraints c) {
        boolean ours = packageNames.contains(myPackage());
        boolean visible = Power.visible() && ActivityThread.stackSize() > 0;
        boolean ok = true;
        if (c.isDeviceIdleRequired() && visible) ok = false;   // (in use while its page is shown)
        if (ours && (c.isAppNotForegroundRequired() || c.isAppNotTopVisibleRequired() || c.isAppNotInteractingRequired()) && visible) ok = false;
        return new PackageInstaller.InstallConstraintsResult(ok);
    }
    @Override public void checkInstallConstraints(String installerPackageName, List<String> packageNames, PackageInstaller.InstallConstraints constraints,
            RemoteCallback callback) {
        Bundle b = new Bundle();
        b.putParcelable("result", evaluate(packageNames, constraints));
        callback.sendResult(b);
    }
    @Override public void waitForInstallConstraints(String installerPackageName, List<String> packageNames, PackageInstaller.InstallConstraints constraints,
            IntentSender callback, long timeout) {
        if (timeout < 0 || timeout > MAX_CONSTRAINTS_TIMEOUT) throw new IllegalArgumentException("Invalid timeoutMillis=" + timeout);
        final long deadline = SystemClock.uptimeMillis() + timeout;
        Runnable check = new Runnable() {
            @Override public void run() {
                PackageInstaller.InstallConstraintsResult r = evaluate(packageNames, constraints);
                if (!r.areAllConstraintsSatisfied() && SystemClock.uptimeMillis() < deadline) {
                    mHandler.postDelayed(this, Math.min(1000, Math.max(1, deadline - SystemClock.uptimeMillis())));
                    return;
                }
                Intent fillIn = new Intent();
                fillIn.putExtra(Intent.EXTRA_PACKAGES, packageNames.toArray(new String[0]));
                fillIn.putExtra(PackageInstaller.EXTRA_INSTALL_CONSTRAINTS, constraints);
                fillIn.putExtra(PackageInstaller.EXTRA_INSTALL_CONSTRAINTS_RESULT, r);
                try {
                    callback.sendIntent(context(), 0, fillIn, null, null);
                } catch (IntentSender.SendIntentException e) {
                    android.util.Log.w("PackageInstaller", "constraints result not delivered", e);
                }
            }
        };
        mHandler.post(check);
    }

    // ------------------------------------------------------------------ the user's confirmation

    /** where a status goes once the user has answered (the uninstall intent's EXTRA_CALLBACK) */
    static final class Pending extends android.os.Binder {
        final IntentSender receiver;
        final int sessionId;
        final String packageName;
        Pending(IntentSender receiver, int sessionId, String packageName) {
            this.receiver = receiver;
            this.sessionId = sessionId;
            this.packageName = packageName;
        }
    }

    /** an installer or uninstaller screen the app starts */
    public static boolean isRequest(Intent intent) {
        String a = intent.getAction();
        if (ACTION_CONFIRM_INSTALL.equals(a) || ACTION_CONFIRM_PRE_APPROVAL.equals(a)) return true;
        if (Intent.ACTION_UNINSTALL_PACKAGE.equals(a) || Intent.ACTION_DELETE.equals(a)) return intent.getData() != null;
        if (Intent.ACTION_INSTALL_PACKAGE.equals(a)) return true;
        return Intent.ACTION_VIEW.equals(a) && "application/vnd.android.package-archive".equals(intent.getType());
    }

    public static void request(final Activity from, final Intent intent, final int requestCode) {
        final Context ctx = from != null ? from : context();
        String action = intent.getAction();
        String title, message;
        final Runnable onDone;
        final boolean returnResult = intent.getBooleanExtra(Intent.EXTRA_RETURN_RESULT, false);
        if (ACTION_CONFIRM_INSTALL.equals(action) || ACTION_CONFIRM_PRE_APPROVAL.equals(action)) {
            int id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1);
            Session s;
            synchronized (get().mSessions) { s = get().mSessions.get(id); }
            if (s == null || s.destroyed) {
                android.util.Log.w("PackageInstaller", "No session " + id);
                return;
            }
            final boolean pre = ACTION_CONFIRM_PRE_APPROVAL.equals(action);
            CharSequence label = pre && s.preapproval != null ? s.preapproval.getLabel() : s.label();
            title = label != null ? label.toString() : "Install app";
            message = (pre ? "Installing " : "") + (label != null ? label : "This app") + (pre ? " isn't possible here: " : " can't be installed: ")
                    + "this page runs only " + appLabel(ctx) + ".";
            onDone = () -> s.blocked(pre);
        } else if (Intent.ACTION_UNINSTALL_PACKAGE.equals(action) || Intent.ACTION_DELETE.equals(action)) {
            String pkg = intent.getData().getSchemeSpecificPart();
            title = pkg.equals(myPackage()) ? appLabel(ctx).toString() : "Uninstall";
            message = pkg.equals(myPackage()) ? title + " runs in this page and can't be uninstalled from it." : "App not found: " + pkg + ".";
            final android.os.IBinder cb = intent.getExtras() == null ? null : intent.getExtras().getBinder(EXTRA_CALLBACK);
            onDone = () -> {
                if (cb instanceof Pending) {
                    Pending p = (Pending) cb;
                    sendStatus(p.receiver, 0, p.packageName, PackageInstaller.STATUS_FAILURE_BLOCKED,
                            "DELETE_FAILED_USER_RESTRICTED: Uninstalling isn't possible on the page", null);
                }
                if (from != null && requestCode >= 0) {
                    Intent data = null;
                    if (returnResult) {
                        data = new Intent();
                        data.putExtra("android.intent.extra.INSTALL_RESULT", -3 /* DELETE_FAILED_USER_RESTRICTED */);
                    }
                    android.app.ActivityHooks.result(from, requestCode, returnResult ? Activity.RESULT_FIRST_USER : Activity.RESULT_CANCELED, data);
                }
            };
        } else {
            // the old installer intent: an APK to install from a URI
            title = "Install app";
            message = "Apps can't be installed: this page runs only " + appLabel(ctx) + ".";
            onDone = () -> {
                if (from != null && requestCode >= 0) {
                    Intent data = null;
                    if (returnResult) {
                        data = new Intent();
                        data.putExtra("android.intent.extra.INSTALL_RESULT", -111 /* INSTALL_FAILED_USER_RESTRICTED */);
                    }
                    android.app.ActivityHooks.result(from, requestCode, returnResult ? Activity.RESULT_FIRST_USER : Activity.RESULT_CANCELED, data);
                }
            };
        }
        final boolean[] answered = {false};
        Runnable once = () -> { if (!answered[0]) { answered[0] = true; onDone.run(); } };
        Context dialogContext = new android.view.ContextThemeWrapper(ctx.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
        new android.app.AlertDialog.Builder(dialogContext)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, (d, w) -> once.run())
                .setOnCancelListener(d -> once.run())
                .setOnDismissListener(d -> once.run())
                .show();
    }

    static CharSequence appLabel(Context ctx) {
        return ctx.getApplicationInfo().loadLabel(ctx.getPackageManager());
    }

    // ------------------------------------------------------------------ a session

    final class Session extends IPackageInstallerSession.Stub {
        final int id;
        final PackageInstaller.SessionParams params;
        final String installerPackageName, installerAttributionTag;
        final File dir;
        final long created = System.currentTimeMillis();
        long updated = created;
        float clientProgress, progress, reportedProgress = -1;
        int openCount;
        boolean sealed, committed, destroyed, preapprovalRequested;
        int parentId = PackageInstaller.SessionInfo.INVALID_ID;
        final List<Integer> children = new ArrayList<>();
        final Map<String, Checksum[]> checksums = new HashMap<>();
        Set<String> preVerifiedDomains;
        PackageInstaller.PreapprovalDetails preapproval;
        IntentSender statusReceiver, preapprovalReceiver;
        List<ApkArchive> apks;

        Session(int id, PackageInstaller.SessionParams params, String installerPackageName, String attributionTag) {
            this.id = id;
            this.params = params;
            this.installerPackageName = installerPackageName;
            this.installerAttributionTag = attributionTag;
            this.dir = new File(mStageRoot, "vmdl" + id + ".tmp");
        }

        CharSequence label() {
            if (params.appLabel != null) return params.appLabel;
            if (apks != null && !apks.isEmpty()) {
                android.content.pm.PackageInfo p = apks.get(0).packageInfo(0);
                if (p.applicationInfo.nonLocalizedLabel != null) return p.applicationInfo.nonLocalizedLabel;
                return p.packageName;
            }
            return params.appPackageName;
        }

        PackageInstaller.SessionInfo info(boolean withIcon) {
            PackageInstaller.SessionInfo i = new PackageInstaller.SessionInfo();
            i.sessionId = id;
            i.userId = UserHandle.myUserId();
            i.installerPackageName = installerPackageName;
            i.installerAttributionTag = installerAttributionTag;
            i.installerUid = android.os.Process.myUid();
            i.resolvedBaseCodePath = null;
            i.progress = progress;
            i.sealed = sealed;
            i.isCommitted = committed;
            i.active = openCount > 0;
            i.mode = params.mode;
            i.installReason = params.installReason;
            i.installScenario = params.installScenario;
            i.sizeBytes = params.sizeBytes;
            i.appPackageName = params.appPackageName != null ? params.appPackageName
                    : apks != null && !apks.isEmpty() ? apks.get(0).packageName() : null;
            if (withIcon) i.appIcon = params.appIcon;
            i.appLabel = params.appLabel;
            i.installLocation = params.installLocation;
            i.originatingUri = params.originatingUri;
            i.originatingUid = params.originatingUid;
            i.referrerUri = params.referrerUri;
            i.grantedRuntimePermissions = null;
            i.whitelistedRestrictedPermissions = params.whitelistedRestrictedPermissions;
            i.autoRevokePermissionsMode = params.autoRevokePermissionsMode;
            i.installFlags = params.installFlags;
            i.isMultiPackage = params.isMultiPackage;
            i.isStaged = params.isStaged;
            i.rollbackDataPolicy = params.rollbackDataPolicy;
            i.parentSessionId = parentId;
            int[] c = new int[children.size()];
            for (int k = 0; k < c.length; k++) c[k] = children.get(k);
            i.childSessionIds = c;
            i.updatedMillis = updated;
            i.createdMillis = created;
            i.requireUserAction = params.requireUserAction;
            i.installerUid = android.os.Process.myUid();
            i.packageSource = params.packageSource;
            i.applicationEnabledSettingPersistent = params.applicationEnabledSettingPersistent;
            i.isPreapprovalRequested = preapprovalRequested;
            i.pendingUserActionReason = 0;
            return i;
        }

        private void touch() { updated = System.currentTimeMillis(); }

        void open() {
            boolean wasActive;
            synchronized (this) {
                if (destroyed) throw new SecurityException("Session " + id + " was destroyed");
                wasActive = openCount > 0;
                openCount++;
            }
            if (!wasActive) {
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IllegalStateException("Failed to prepare session dir " + dir);
                dispatch(c -> call(c, x -> x.onSessionActiveChanged(id, true)));
            }
        }

        private void checkMutable(String what) {
            if (destroyed) throw new SecurityException(what + " not allowed after destruction");
            if (sealed) throw new SecurityException(what + " not allowed after sealing");
            if (openCount <= 0) throw new IllegalStateException(what + " before prepared");
        }
        private void checkNotDestroyed(String what) {
            if (destroyed) throw new SecurityException(what + " not allowed after destruction");
        }

        @Override public void close() {
            boolean nowInactive;
            synchronized (this) {
                if (openCount <= 0) return;
                openCount--;
                nowInactive = openCount == 0;
            }
            if (nowInactive) dispatch(c -> call(c, x -> x.onSessionActiveChanged(id, false)));
        }

        @Override public void setClientProgress(float p) {
            clientProgress = p;
            computeProgress();
        }
        @Override public void addClientProgress(float p) { setClientProgress(clientProgress + p); }
        private void computeProgress() {
            float internal = committed ? 1f : 0f;
            progress = Math.max(0f, Math.min(0.8f, clientProgress * 0.8f)) + Math.max(0f, Math.min(0.2f, internal * 0.2f));
            if (Math.abs(progress - reportedProgress) >= 0.01f) {
                reportedProgress = progress;
                final float pr = progress;
                dispatch(c -> call(c, x -> x.onSessionProgressChanged(id, pr)));
            }
        }

        private File file(String name) {
            if (name == null || name.isEmpty() || name.contains("/") || name.equals(".") || name.equals("..")) {
                throw new IllegalArgumentException("Invalid name: " + name);
            }
            return new File(dir, name);
        }

        @Override public String[] getNames() {
            checkNotDestroyed("getNames");
            List<String> r = new ArrayList<>();
            String[] l = dir.list();
            if (l != null) {
                java.util.Arrays.sort(l);
                for (String n : l) if (!n.equals("app.metadata") && !n.endsWith(".removed")) r.add(n);
            }
            return r.toArray(new String[0]);
        }

        @Override public ParcelFileDescriptor openWrite(String name, long offsetBytes, long lengthBytes) {
            checkMutable("openWrite");
            File f = file(name);
            try {
                ParcelFileDescriptor pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_CREATE);
                if (offsetBytes > 0) pfd.seekTo(offsetBytes);
                touch();
                return pfd;
            } catch (IOException e) {
                throw new ParcelableException(e);
            }
        }
        @Override public ParcelFileDescriptor openRead(String name) {
            checkNotDestroyed("openRead");
            if (openCount <= 0) throw new IllegalStateException("openRead before prepared");
            try {
                return ParcelFileDescriptor.open(file(name), ParcelFileDescriptor.MODE_READ_ONLY);
            } catch (FileNotFoundException e) {
                throw new ParcelableException(e);
            }
        }
        @Override public void write(String name, long offsetBytes, long lengthBytes, ParcelFileDescriptor fd) {
            checkMutable("write");
            try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(fd);
                 a2w.jdk.io.RandomAccessFile out = new a2w.jdk.io.RandomAccessFile(file(name), "rw")) {
                out.seek(Math.max(0, offsetBytes));
                byte[] buf = new byte[65536];
                long left = lengthBytes < 0 ? Long.MAX_VALUE : lengthBytes;
                for (int n; left > 0 && (n = in.read(buf, 0, (int) Math.min(buf.length, left))) > 0; left -= n) out.write(buf, 0, n);
                touch();
            } catch (IOException e) {
                throw new ParcelableException(e);
            }
        }
        @Override public void stageViaHardLink(String target) {
            throw new SecurityException("link() can only be run by the system");
        }
        @Override public void setChecksums(String name, Checksum[] cs, byte[] signature) {
            checkMutable("setChecksums");
            if (!file(name).exists()) throw new IllegalStateException("Missing file: " + name);
            if (signature != null && signature.length > 0) throw new IllegalArgumentException("Failed to verify signature: no trusted installer certificates in the page");
            synchronized (checksums) {
                if (checksums.containsKey(name)) throw new IllegalStateException("Duplicate checksums.");
                checksums.put(name, cs);
            }
        }
        @Override public void requestChecksums(String name, int optional, int required, List trustedInstallers, IOnChecksumsReadyListener listener) {
            checkNotDestroyed("requestChecksums");
            File f = file(name);
            if (!f.exists()) throw new ParcelableException(new FileNotFoundException(f.getPath()));
            List<ApkChecksum> result = new ArrayList<>();
            Checksum[] mine;
            synchronized (checksums) { mine = checksums.get(name); }
            int have = 0;
            // the installer's own (with TRUST_ALL), then the required ones computed; optional ones only as available
            if (mine != null && trustedInstallers == null) {
                for (Checksum c : mine) {
                    if ((c.getType() & (required | optional)) == 0) continue;
                    result.add(ApkChecksum.a2w$of(null, c, installerPackageName, null));
                    have |= c.getType();
                }
            }
            int want = required & ~have;
            String[][] whole = {{"MD5", "2"}, {"SHA-1", "4"}, {"SHA-256", "8"}, {"SHA-512", "16"}};
            for (String[] w : whole) {
                int type = Integer.parseInt(w[1]);
                if ((want & type) == 0) continue;
                try (InputStream in = new FileInputStream(f)) {
                    a2w.jdk.MessageDigest md = a2w.jdk.MessageDigest.getInstance(w[0]);
                    byte[] buf = new byte[65536];
                    for (int n; (n = in.read(buf)) > 0; ) md.update(buf, 0, n);
                    result.add(ApkChecksum.a2w$of(null, new Checksum(type, md.digest()), null, null));
                } catch (IOException | java.security.GeneralSecurityException e) {
                    android.util.Log.w("PackageInstaller", "checksum failed", e);
                }
            }
            try {
                listener.onChecksumsReady(result);
            } catch (RemoteException e) {
                // (in-process)
            }
        }
        @Override public void removeSplit(String splitName) {
            checkMutable("removeSplit");
            if (params.mode != PackageInstaller.SessionParams.MODE_INHERIT_EXISTING) {
                throw new IllegalStateException("Cannot remove splits in a non-inherit session");
            }
            try {
                new FileOutputStream(file(splitName + ".removed")).close();
            } catch (IOException e) {
                throw new ParcelableException(e);
            }
        }

        /** checks what was staged: at least one APK, each read by ApkArchive, all of one package */
        private String validate() {
            if (params.isMultiPackage) return null;
            List<ApkArchive> l = new ArrayList<>();
            String pkg = null;
            for (String n : getNames()) {
                if (!n.endsWith(".apk")) continue;
                ApkArchive a;
                try {
                    a = ApkArchive.open(new File(dir, n));
                } catch (IOException e) {
                    return "INSTALL_PARSE_FAILED_NOT_APK: Failed to parse " + n + ": " + e.getMessage();
                }
                if (pkg == null) pkg = a.packageName();
                else if (!pkg.equals(a.packageName())) return "INSTALL_FAILED_INVALID_APK: Inconsistent package " + a.packageName() + " in " + n + "; expected " + pkg;
                l.add(a);
            }
            if (l.isEmpty()) return "INSTALL_FAILED_INVALID_APK: No packages staged in " + dir;
            if (params.appPackageName != null && !params.appPackageName.equals(pkg)) {
                return "INSTALL_FAILED_PACKAGE_CHANGED: Package " + pkg + " doesn't match expected package " + params.appPackageName;
            }
            if (params.mode == PackageInstaller.SessionParams.MODE_INHERIT_EXISTING && !pkg.equals(myPackage())) {
                return "INSTALL_FAILED_INVALID_APK: Missing existing base package for " + pkg;
            }
            apks = l;
            return null;
        }

        @Override public void seal() {
            checkNotDestroyed("seal");
            sealed = true;
        }
        @Override public List<String> fetchPackageNames() {
            Set<String> r = new LinkedHashSet<>();
            if (apks == null) validate();
            if (apks != null) for (ApkArchive a : apks) r.add(a.packageName());
            for (int c : children) {
                Session s;
                synchronized (mSessions) { s = mSessions.get(c); }
                if (s != null) r.addAll(s.fetchPackageNames());
            }
            return new ArrayList<>(r);
        }

        @Override public void commit(IntentSender receiver, boolean forTransferred) {
            checkNotDestroyed("commit");
            if (parentId != PackageInstaller.SessionInfo.INVALID_ID) throw new IllegalStateException("Session " + id + " is a child of multi-package session " + parentId + " and may not be committed directly.");
            synchronized (this) {
                if (committed) throw new IllegalStateException("Session " + id + " is already committed");
                sealed = true;
                committed = true;
                statusReceiver = receiver;
            }
            touch();
            String error = null;
            List<Session> all = new ArrayList<>();
            all.add(this);
            for (int c : children) {
                Session s;
                synchronized (mSessions) { s = mSessions.get(c); }
                if (s != null) { s.sealed = true; s.committed = true; all.add(s); }
            }
            for (Session s : all) {
                String e = s.validate();
                if (e != null) { error = e; break; }
            }
            if (params.isMultiPackage && children.isEmpty()) error = "INSTALL_FAILED_INVALID_APK: Multi-package session has no children";
            computeProgress();
            if (error != null) {
                finish(PackageInstaller.STATUS_FAILURE_INVALID, error);
                return;
            }
            // an app without INSTALL_PACKAGES: the user is asked (the intent the app starts)
            Intent confirm = new Intent(ACTION_CONFIRM_INSTALL);
            confirm.putExtra(PackageInstaller.EXTRA_SESSION_ID, id);
            final IntentSender r = receiver;
            mHandler.post(() -> sendStatus(r, id, packageName(), PackageInstaller.STATUS_PENDING_USER_ACTION, null, confirm));
        }

        String packageName() {
            List<String> n = fetchPackageNames();
            return n.isEmpty() ? params.appPackageName : n.get(0);
        }

        /** the user saw it can't be installed */
        void blocked(boolean preapproval) {
            if (preapproval) {
                IntentSender r = preapprovalReceiver;
                preapprovalReceiver = null;
                sendStatus(r, id, preapproval_package(), PackageInstaller.STATUS_FAILURE_BLOCKED, "INSTALL_FAILED_PRE_APPROVAL_NOT_AVAILABLE: " + BLOCKED, null);
                return;
            }
            finish(PackageInstaller.STATUS_FAILURE_BLOCKED, "INSTALL_FAILED_USER_RESTRICTED: " + BLOCKED);
        }
        private String preapproval_package() { return preapproval != null ? preapproval.getPackageName() : params.appPackageName; }

        /** the end of a session: its status sent, its files gone, the callbacks told */
        void finish(int status, String message) {
            IntentSender r;
            String pkg = null;
            synchronized (this) {
                if (destroyed) return;
                r = statusReceiver;
                statusReceiver = null;
            }
            try { pkg = packageName(); } catch (RuntimeException e) { }
            destroy();
            final String p = pkg;
            mHandler.post(() -> sendStatus(r, id, p, status, message, null));
            dispatch(c -> call(c, x -> x.onSessionFinished(id, status == PackageInstaller.STATUS_SUCCESS)));
        }

        private void destroy() {
            List<Integer> kids;
            synchronized (this) {
                destroyed = true;
                sealed = true;
                kids = new ArrayList<>(children);
            }
            delete(dir);
            for (int c : kids) {
                Session s;
                synchronized (mSessions) { s = mSessions.get(c); }
                if (s != null) { s.destroyed = true; delete(s.dir); }
            }
            boolean wasActive = openCount > 0;
            openCount = 0;
            if (wasActive) dispatch(c -> call(c, x -> x.onSessionActiveChanged(id, false)));
        }

        @Override public void transfer(String packageName) {
            checkNotDestroyed("transfer");
            if (!packageName.equals(myPackage())) throw new ParcelableException(new PackageManager.NameNotFoundException(packageName));
            throw new SecurityException("Destination package " + packageName + " does not have the android.permission.INSTALL_PACKAGES permission");
        }

        @Override public void abandon() {
            if (destroyed) return;
            if (parentId != PackageInstaller.SessionInfo.INVALID_ID) {
                Session p;
                synchronized (mSessions) { p = mSessions.get(parentId); }
                if (p != null && p.committed) throw new IllegalStateException("Session " + id + " is a child of multi-package session " + parentId + " and may not be abandoned directly.");
            }
            finish(PackageInstaller.STATUS_FAILURE_ABORTED, "Session was abandoned");
        }

        @Override public void addFile(int location, String name, long lengthBytes, byte[] metadata, byte[] signature) {
            throw new IllegalStateException("Cannot add files to non-data loader installation session.");
        }
        @Override public void removeFile(int location, String name) {
            throw new IllegalStateException("Cannot remove files from non-data loader installation session.");
        }
        @Override public boolean isMultiPackage() { return params.isMultiPackage; }
        @Override public int[] getChildSessionIds() {
            int[] c = new int[children.size()];
            for (int k = 0; k < c.length; k++) c[k] = children.get(k);
            return c;
        }
        @Override public void addChildSessionId(int childId) {
            if (!params.isMultiPackage) throw new IllegalStateException("Single-session " + id + " can't have child.");
            Session child;
            synchronized (mSessions) { child = mSessions.get(childId); }
            if (child == null || child.destroyed) throw new IllegalStateException("Unable to add child session " + childId + " as it does not exist.");
            if (child.params.isMultiPackage) throw new IllegalStateException("Multi-session " + childId + " can't be a child.");
            if (sealed || child.sealed) throw new IllegalStateException("Sealed sessions can't be added to or be a child.");
            if (child.parentId != PackageInstaller.SessionInfo.INVALID_ID && child.parentId != id) {
                throw new IllegalStateException("Session " + childId + " already has a parent " + child.parentId);
            }
            if (!children.contains(childId)) children.add(childId);
            child.parentId = id;
        }
        @Override public void removeChildSessionId(int childId) {
            if (sealed) throw new IllegalStateException("Sealed sessions can't be modified.");
            Session child;
            synchronized (mSessions) { child = mSessions.get(childId); }
            if (children.remove((Integer) childId) && child != null) child.parentId = PackageInstaller.SessionInfo.INVALID_ID;
        }
        @Override public int getParentSessionId() { return parentId; }
        @Override public boolean isStaged() { return params.isStaged; }
        @Override public int getInstallFlags() { return params.installFlags; }

        @Override public void requestUserPreapproval(PackageInstaller.PreapprovalDetails details, IntentSender receiver) {
            checkNotDestroyed("requestUserPreapproval");
            if (sealed) throw new IllegalStateException("Session " + id + " is sealed");
            if (preapprovalRequested) throw new IllegalStateException("Session " + id + " already requested the user's pre-approval");
            if (params.appPackageName != null && !params.appPackageName.equals(details.getPackageName())) {
                throw new IllegalArgumentException("The package name in PreapprovalDetails doesn't match the session's");
            }
            preapprovalRequested = true;
            preapproval = details;
            preapprovalReceiver = receiver;
            Intent confirm = new Intent(ACTION_CONFIRM_PRE_APPROVAL);
            confirm.putExtra(PackageInstaller.EXTRA_SESSION_ID, id);
            mHandler.post(() -> sendStatus(receiver, id, details.getPackageName(), PackageInstaller.STATUS_PENDING_USER_ACTION, null, confirm));
        }
        @Override public boolean isApplicationEnabledSettingPersistent() { return params.applicationEnabledSettingPersistent; }
        @Override public boolean isRequestUpdateOwnership() { return (params.installFlags & (1 << 25) /* INSTALL_REQUEST_UPDATE_OWNERSHIP */) != 0; }

        private File metadata() { return new File(dir, "app.metadata"); }
        @Override public ParcelFileDescriptor getAppMetadataFd() {
            checkNotDestroyed("getAppMetadataFd");
            if (!metadata().exists()) return null;
            try {
                return ParcelFileDescriptor.open(metadata(), ParcelFileDescriptor.MODE_READ_ONLY);
            } catch (FileNotFoundException e) {
                return null;
            }
        }
        @Override public ParcelFileDescriptor openWriteAppMetadata() {
            checkMutable("openWriteAppMetadata");
            try {
                return ParcelFileDescriptor.open(metadata(), ParcelFileDescriptor.MODE_WRITE_ONLY | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE);
            } catch (FileNotFoundException e) {
                throw new ParcelableException(e);
            }
        }
        @Override public void removeAppMetadata() {
            checkMutable("removeAppMetadata");
            metadata().delete();
        }
        @Override public void setPreVerifiedDomains(Set<String> domains) {
            checkMutable("setPreVerifiedDomains");
            if (domains == null || domains.isEmpty()) throw new IllegalArgumentException("The set of pre-verified domains is empty");
            for (String d : domains) if (d == null || d.isEmpty()) throw new IllegalArgumentException("Invalid domain: " + d);
            preVerifiedDomains = new HashSet<>(domains);
        }
        @Override public Set<String> getPreVerifiedDomains() {
            checkNotDestroyed("getPreVerifiedDomains");
            return preVerifiedDomains;
        }
    }
}
