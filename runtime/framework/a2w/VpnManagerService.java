package a2w;

import android.app.Activity;
import android.app.AppOpsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.IVpnManager;
import android.net.LinkAddress;
import android.net.Network;
import android.net.PlatformVpnProfile;
import android.net.VpnProfileState;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.system.OsConstants;
import com.android.internal.net.VpnConfig;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.UUID;

/**
 * The VPN service in the page (IVpnManager, as Vpn in the system server): the user's consent is the app op
 * ACTIVATE_VPN (ACTIVATE_PLATFORM_VPN for platform profiles), asked for by the confirmation dialogs the app starts.
 * An established VPN interface is a sequenced-packet socket pair: the app reads and writes IP packets at one end, and
 * the other end takes what is written and sends nothing (the page's traffic is the browser's and never goes through
 * the app's VPN). A platform (IKEv2) profile is stored and its sessions start connecting and fail: the page cannot
 * reach an IKE server (no UDP to the network).
 */
public final class VpnManagerService extends IVpnManager.Stub {
    private static VpnManagerService sInstance;
    public static synchronized VpnManagerService get() {
        if (sInstance == null) sInstance = new VpnManagerService();
        return sInstance;
    }

    static final String OP_ACTIVATE_VPN = "android:activate_vpn", OP_ACTIVATE_PLATFORM_VPN = "android:activate_platform_vpn";
    static final String DIALOGS = VpnConfig.DIALOGS_PACKAGE;
    static final String BIND_VPN_SERVICE = "android.permission.BIND_VPN_SERVICE";

    private String mPrepared;   // the package whose VpnService may establish
    private VpnConfig mConfig;
    private ParcelFileDescriptor mTunApp, mTunOurs;
    private Network[] mUnderlying;
    private PlatformVpnProfile mProfile;
    private String mProfilePackage;
    private VpnProfileState mProfileState;
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private static Context ctx() { return ActivityThread.baseContext(); }
    /** the user's consent (kept with the app's data, as the platform keeps the app op) */
    private static boolean consented(String pkg, String op) {
        AppOpsManager ops = ctx().getSystemService(AppOpsManager.class);
        int mode = ops.unsafeCheckOpRawNoThrow(op, android.os.Process.myUid(), pkg);
        if (mode != AppOpsManager.MODE_DEFAULT && mode != AppOpsManager.MODE_IGNORED) return mode == AppOpsManager.MODE_ALLOWED;
        return ctx().getSharedPreferences("a2w.vpn", 0).getBoolean(op, false);
    }
    private static void consent(String pkg, String op, boolean allowed) {
        ctx().getSharedPreferences("a2w.vpn", 0).edit().putBoolean(op, allowed).commit();
        AppOpsManager.a2w$setMode(op, allowed ? AppOpsManager.MODE_ALLOWED : AppOpsManager.MODE_IGNORED);
    }

    // ------------------------------------------------------------------ VpnService

    @Override public synchronized boolean prepareVpn(String oldPackage, String newPackage, int userId) {
        if (oldPackage != null) {
            if (!oldPackage.equals(mPrepared)) {
                // another package: prepared now if the user consented to it before
                if (!oldPackage.equals(VpnConfig.LEGACY_VPN) && consented(oldPackage, OP_ACTIVATE_VPN)) {
                    prepare(oldPackage);
                    return true;
                }
                return false;
            } else if (!consented(oldPackage, OP_ACTIVATE_VPN)) {
                // the consent was revoked
                prepare(null);
                return false;
            }
        }
        if (newPackage == null || (!newPackage.equals(VpnConfig.LEGACY_VPN) && newPackage.equals(mPrepared))) return true;
        throw new SecurityException("Unauthorized Caller");
    }

    private void prepare(String pkg) {
        if (pkg != null && pkg.equals(mPrepared)) return;
        disconnect();
        mPrepared = pkg;
    }

    @Override public void setVpnPackageAuthorization(String packageName, int userId, int vpnType) {
        throw new SecurityException("Unauthorized Caller");
    }

    /** the confirmation dialog's answer (what ConfirmDialog does with CONTROL_VPN) */
    synchronized void authorize(String pkg) {
        consent(pkg, OP_ACTIVATE_VPN, true);
        prepare(pkg);
    }

    @Override public synchronized ParcelFileDescriptor establishVpn(VpnConfig config) {
        String pkg = ctx().getPackageName();
        if (!pkg.equals(mPrepared) || !consented(pkg, OP_ACTIVATE_VPN)) return null;
        Intent intent = new Intent(VpnConfig.SERVICE_INTERFACE);
        intent.setClassName(pkg, config.user);
        ResolveInfo info = ctx().getPackageManager().resolveService(intent, 0);
        if (info == null) throw new SecurityException("Cannot find " + config.user);
        if (!BIND_VPN_SERVICE.equals(info.serviceInfo.permission)) {
            throw new SecurityException(config.user + " does not require " + BIND_VPN_SERVICE);
        }
        if (config.addresses == null || config.addresses.isEmpty()) {
            throw new IllegalArgumentException("At least one address must be specified");
        }
        if (config.mtu > 0 && config.mtu < 68) throw new IllegalArgumentException("Bad mtu");
        ParcelFileDescriptor[] pair;
        try {
            // (non-blocking unless the builder asked otherwise, as the platform's tun)
            pair = ParcelFileDescriptor.createSocketPair(OsConstants.SOCK_SEQPACKET | (config.blocking ? 0 : OsConstants.SOCK_NONBLOCK));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot create interface", e);
        }
        // a new configuration replaces the interface of the last
        closeTun();
        mConfig = config;
        mTunApp = pair[0];
        mTunOurs = pair[1];
        final ParcelFileDescriptor ours = pair[1];
        Thread drain = new Thread(() -> {
            byte[] buf = new byte[65536];
            try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(ours)) {
                while (in.read(buf) >= 0) { /* the packets go nowhere */ }
            } catch (IOException e) {
                // closed
            }
        }, "vpn-tun");
        drain.setDaemon(true);
        drain.start();
        android.util.Log.i("Vpn", "Established by " + config.user + " on tun0");
        return pair[0];
    }

    private void closeTun() {
        if (mTunOurs != null) {
            try { mTunOurs.close(); } catch (IOException e) { }
            mTunOurs = null;
        }
        mTunApp = null;
    }

    private void disconnect() {
        closeTun();
        mConfig = null;
        mUnderlying = null;
    }

    private boolean established() {
        return mConfig != null && ctx().getPackageName().equals(mPrepared);
    }

    @Override public synchronized boolean addVpnAddress(String address, int prefixLength) {
        if (!established()) return false;
        if (mConfig.addresses == null) mConfig.addresses = new ArrayList<>();
        mConfig.addresses.add(new LinkAddress(android.net.InetAddresses.parseNumericAddress(address), prefixLength));
        return true;
    }
    @Override public synchronized boolean removeVpnAddress(String address, int prefixLength) {
        if (!established() || mConfig.addresses == null) return false;
        return mConfig.addresses.remove(new LinkAddress(android.net.InetAddresses.parseNumericAddress(address), prefixLength));
    }
    @Override public synchronized boolean setUnderlyingNetworksForVpn(Network[] networks) {
        if (!established()) return false;
        mUnderlying = networks == null ? null : networks.clone();
        return true;
    }
    @Override public boolean isCallerCurrentAlwaysOnVpnApp() { return false; }
    @Override public boolean isCallerCurrentAlwaysOnVpnLockdownApp() { return false; }

    // ------------------------------------------------------------------ platform VPN profiles (VpnManager)

    public static Intent platformConsentIntent() {
        Intent intent = new Intent();
        intent.setClassName(DIALOGS, DIALOGS + ".PlatformVpnConfirmDialog");
        return intent;
    }

    @Override public synchronized boolean provisionVpnProfile(PlatformVpnProfile profile, String packageName) {
        if (mProfileState != null && mProfileState.getState() != VpnProfileState.STATE_DISCONNECTED && packageName.equals(mProfilePackage)) {
            stopVpnProfile(packageName);
        }
        mProfile = profile;
        mProfilePackage = packageName;
        mProfileState = new VpnProfileState(VpnProfileState.STATE_DISCONNECTED, null, false, false);
        return consented(packageName, OP_ACTIVATE_PLATFORM_VPN);
    }
    @Override public synchronized void deleteVpnProfile(String packageName) {
        if (!packageName.equals(mProfilePackage)) return;
        mProfile = null;
        mProfilePackage = null;
        mProfileState = null;
    }
    @Override public synchronized String startVpnProfile(String packageName) {
        if (mProfile == null || !packageName.equals(mProfilePackage)) throw new IllegalArgumentException("No profile found for " + packageName);
        if (!consented(packageName, OP_ACTIVATE_PLATFORM_VPN)) throw new SecurityException("User consent not granted for package " + packageName);
        final String session = UUID.randomUUID().toString();
        mProfileState = new VpnProfileState(VpnProfileState.STATE_CONNECTING, session, false, false);
        // the IKE exchange gets no answer: the page has no UDP to the network
        mHandler.postDelayed(() -> {
            synchronized (VpnManagerService.this) {
                if (mProfileState != null && session.equals(mProfileState.getSessionId()) && mProfileState.getState() == VpnProfileState.STATE_CONNECTING) {
                    mProfileState = new VpnProfileState(VpnProfileState.STATE_FAILED, session, false, false);
                }
            }
        }, 1000);
        return session;
    }
    @Override public synchronized void stopVpnProfile(String packageName) {
        if (mProfile == null || !packageName.equals(mProfilePackage)) return;
        mProfileState = new VpnProfileState(VpnProfileState.STATE_DISCONNECTED, null, false, false);
    }
    @Override public synchronized VpnProfileState getProvisionedVpnProfileState(String packageName) {
        return packageName.equals(mProfilePackage) ? mProfileState : null;
    }

    // ------------------------------------------------------------------ the confirmation dialogs

    public static boolean isRequest(Intent intent) {
        ComponentName c = intent.getComponent();
        return c != null && DIALOGS.equals(c.getPackageName())
                && (c.getClassName().equals(DIALOGS + ".ConfirmDialog") || c.getClassName().equals(DIALOGS + ".PlatformVpnConfirmDialog"));
    }

    public static void request(final Activity from, final Intent intent, final int requestCode) {
        final Context c = from != null ? from : ctx();
        final String pkg = c.getPackageName();
        final boolean platform = intent.getComponent().getClassName().endsWith(".PlatformVpnConfirmDialog");
        final java.util.function.Consumer<Boolean> done = ok -> {
            if (ok) {
                if (platform) consent(pkg, OP_ACTIVATE_PLATFORM_VPN, true);
                else get().authorize(pkg);
            }
            if (from != null && requestCode >= 0) {
                final int code = ok ? Activity.RESULT_OK : Activity.RESULT_CANCELED;
                new Handler(Looper.getMainLooper()).post(() -> android.app.ActivityHooks.result(from, requestCode, code, null));
            }
        };
        if (consented(pkg, platform ? OP_ACTIVATE_PLATFORM_VPN : OP_ACTIVATE_VPN)) {
            done.accept(true);
            return;
        }
        CharSequence label = c.getApplicationInfo().loadLabel(c.getPackageManager());
        final boolean[] answered = {false};
        java.util.function.Consumer<Boolean> once = ok -> { if (!answered[0]) { answered[0] = true; done.accept(ok); } };
        Context dialogContext = new android.view.ContextThemeWrapper(c.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
        new android.app.AlertDialog.Builder(dialogContext)
                .setTitle("Connection request")
                .setMessage(label + " wants to set up a VPN connection that allows it to monitor network traffic. Only accept if you trust the "
                        + "source. A key icon appears at the top of your screen when VPN is active.")
                .setPositiveButton(android.R.string.ok, (d, w) -> once.accept(true))
                .setNegativeButton(android.R.string.cancel, (d, w) -> once.accept(false))
                .setOnCancelListener(d -> once.accept(false))
                .show();
    }
}
