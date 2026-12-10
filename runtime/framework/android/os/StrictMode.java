package android.os;

import android.content.Intent;
import android.net.Uri;
import android.os.strictmode.CleartextNetworkViolation;
import android.os.strictmode.ContentUriWithoutPermissionViolation;
import android.os.strictmode.CustomViolation;
import android.os.strictmode.DiskReadViolation;
import android.os.strictmode.DiskWriteViolation;
import android.os.strictmode.ExplicitGcViolation;
import android.os.strictmode.FileUriExposedViolation;
import android.os.strictmode.IncorrectContextUseViolation;
import android.os.strictmode.InstanceCountViolation;
import android.os.strictmode.IntentReceiverLeakedViolation;
import android.os.strictmode.LeakedClosableViolation;
import android.os.strictmode.NetworkViolation;
import android.os.strictmode.ResourceMismatchViolation;
import android.os.strictmode.ServiceConnectionLeakedViolation;
import android.os.strictmode.SqliteObjectLeakedViolation;
import android.os.strictmode.UnbufferedIoViolation;
import android.os.strictmode.UnsafeIntentLaunchViolation;
import android.os.strictmode.UntaggedSocketViolation;
import android.os.strictmode.Violation;
import android.util.Log;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * StrictMode, written for the runtime with AOSP's masks, builders and penalties. A thread's policy is kept per thread
 * (as BlockGuard's) and the VM policy for the process. The runtime reports custom slow calls ({@link #noteSlowCall}),
 * disk reads and writes when the virtual file system opens a file ({@link #noteDiskRead}, {@link #noteDiskWrite}),
 * network use ({@link #noteNetwork}), explicit GCs, and the VM checks it has hooks for (file and content URIs leaving
 * the app, leaked closables, receivers and service connections, instance counts, incorrect context use, unsafe intent
 * launches). Violations on a thread with a Looper are timed until the looper's current message ends, as on a device.
 * Penalties: log (logcat, as AOSP's logger), death (a RuntimeException for thread violations, the process ending for
 * VM ones), death on network, death on cleartext network and on file URI exposure, and the listener on its executor;
 * the dialog, the screen flash and the drop box have no counterpart on the page and are logged instead.
 */
public final class StrictMode {
    private static final String TAG = "StrictMode";

    private static final int DETECT_THREAD_DISK_WRITE = 1 << 0;
    private static final int DETECT_THREAD_DISK_READ = 1 << 1;
    private static final int DETECT_THREAD_NETWORK = 1 << 2;
    private static final int DETECT_THREAD_CUSTOM = 1 << 3;
    private static final int DETECT_THREAD_RESOURCE_MISMATCH = 1 << 4;
    private static final int DETECT_THREAD_UNBUFFERED_IO = 1 << 5;
    private static final int DETECT_THREAD_EXPLICIT_GC = 1 << 6;
    private static final int DETECT_THREAD_ALL = 0x0000ffff;

    private static final int DETECT_VM_CURSOR_LEAKS = 1 << 0;
    private static final int DETECT_VM_CLOSABLE_LEAKS = 1 << 1;
    private static final int DETECT_VM_ACTIVITY_LEAKS = 1 << 2;
    private static final int DETECT_VM_INSTANCE_LEAKS = 1 << 3;
    private static final int DETECT_VM_REGISTRATION_LEAKS = 1 << 4;
    private static final int DETECT_VM_FILE_URI_EXPOSURE = 1 << 5;
    private static final int DETECT_VM_CLEARTEXT_NETWORK = 1 << 6;
    private static final int DETECT_VM_CONTENT_URI_WITHOUT_PERMISSION = 1 << 7;
    private static final int DETECT_VM_UNTAGGED_SOCKET = 1 << 8;
    private static final int DETECT_VM_NON_SDK_API_USAGE = 1 << 9;
    private static final int DETECT_VM_IMPLICIT_DIRECT_BOOT = 1 << 10;
    private static final int DETECT_VM_CREDENTIAL_PROTECTED_WHILE_LOCKED = 1 << 11;
    private static final int DETECT_VM_INCORRECT_CONTEXT_USE = 1 << 12;
    private static final int DETECT_VM_UNSAFE_INTENT_LAUNCH = 1 << 13;
    private static final int DETECT_VM_ALL = 0x0000ffff;

    /** @hide */ public static final int PENALTY_GATHER = 1 << 31;
    /** @hide */ public static final int PENALTY_LOG = 1 << 30;
    /** @hide */ public static final int PENALTY_DIALOG = 1 << 29;
    /** @hide */ public static final int PENALTY_DEATH = 1 << 28;
    /** @hide */ public static final int PENALTY_FLASH = 1 << 27;
    /** @hide */ public static final int PENALTY_DROPBOX = 1 << 26;
    /** @hide */ public static final int PENALTY_DEATH_ON_NETWORK = 1 << 25;
    /** @hide */ public static final int PENALTY_DEATH_ON_CLEARTEXT_NETWORK = 1 << 24;
    /** @hide */ public static final int PENALTY_DEATH_ON_FILE_URI_EXPOSURE = 1 << 23;
    /** @hide */ public static final int PENALTY_ALL = 0xffff0000;

    private static final int MAX_OFFENSES_PER_LOOP = 10;
    private static final long MIN_LOG_INTERVAL_MS = 1000;
    private static final HashMap<Class, Integer> EMPTY_CLASS_LIMIT_MAP = new HashMap<>();

    private StrictMode() {}

    /** A thread's policy, its listener and the listener's executor. */
    private static final class ThreadState {
        int mask;
        OnThreadViolationListener listener;
        Executor executor;
        final ArrayList<Violation> timed = new ArrayList<>();
        final ArrayList<Long> timedAt = new ArrayList<>();
        final HashMap<Integer, Long> lastLogged = new HashMap<>();
    }

    private static final ThreadLocal<ThreadState> sThreadState = new ThreadLocal<ThreadState>() {
        @Override protected ThreadState initialValue() { return new ThreadState(); }
    };
    /** whether any thread has had a policy: the runtime's hooks look at this before the thread's state */
    private static volatile boolean sAnyThreadPolicy;
    private static volatile VmPolicy sVmPolicy = VmPolicy.LAX;
    private static final HashMap<Integer, Long> sLastVmViolationTime = new HashMap<>();

    public interface OnThreadViolationListener {
        void onThreadViolation(Violation v);
    }

    public interface OnVmViolationListener {
        void onVmViolation(Violation v);
    }

    /** A thread's policy: what to detect and the penalties. */
    public static final class ThreadPolicy {
        public static final ThreadPolicy LAX = new ThreadPolicy(0, null, null);

        final int mask;
        final OnThreadViolationListener mListener;
        final Executor mCallbackExecutor;

        private ThreadPolicy(int mask, OnThreadViolationListener listener, Executor executor) {
            this.mask = mask;
            mListener = listener;
            mCallbackExecutor = executor;
        }

        @Override
        public String toString() {
            return "[StrictMode.ThreadPolicy; mask=" + mask + "]";
        }

        public static final class Builder {
            private int mMask = 0;
            private OnThreadViolationListener mListener;
            private Executor mExecutor;

            public Builder() {
                mMask = 0;
            }

            public Builder(ThreadPolicy policy) {
                mMask = policy.mask;
                mListener = policy.mListener;
                mExecutor = policy.mCallbackExecutor;
            }

            public Builder detectAll() {
                detectDiskReads();
                detectDiskWrites();
                detectNetwork();
                int targetSdk = targetSdk();
                if (targetSdk >= Build.VERSION_CODES.HONEYCOMB) detectCustomSlowCalls();
                if (targetSdk >= Build.VERSION_CODES.M) detectResourceMismatches();
                if (targetSdk >= Build.VERSION_CODES.O) detectUnbufferedIo();
                if (targetSdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) detectExplicitGc();
                return this;
            }

            public Builder permitAll() { return disable(DETECT_THREAD_ALL); }
            public Builder detectNetwork() { return enable(DETECT_THREAD_NETWORK); }
            public Builder permitNetwork() { return disable(DETECT_THREAD_NETWORK); }
            public Builder detectDiskReads() { return enable(DETECT_THREAD_DISK_READ); }
            public Builder permitDiskReads() { return disable(DETECT_THREAD_DISK_READ); }
            public Builder detectCustomSlowCalls() { return enable(DETECT_THREAD_CUSTOM); }
            public Builder permitCustomSlowCalls() { return disable(DETECT_THREAD_CUSTOM); }
            public Builder permitResourceMismatches() { return disable(DETECT_THREAD_RESOURCE_MISMATCH); }
            public Builder detectUnbufferedIo() { return enable(DETECT_THREAD_UNBUFFERED_IO); }
            public Builder permitUnbufferedIo() { return disable(DETECT_THREAD_UNBUFFERED_IO); }
            public Builder detectResourceMismatches() { return enable(DETECT_THREAD_RESOURCE_MISMATCH); }
            public Builder detectDiskWrites() { return enable(DETECT_THREAD_DISK_WRITE); }
            public Builder permitDiskWrites() { return disable(DETECT_THREAD_DISK_WRITE); }
            public Builder detectExplicitGc() { return enable(DETECT_THREAD_EXPLICIT_GC); }
            public Builder permitExplicitGc() { return disable(DETECT_THREAD_EXPLICIT_GC); }
            public Builder penaltyDialog() { return enable(PENALTY_DIALOG); }
            public Builder penaltyDeath() { return enable(PENALTY_DEATH); }
            public Builder penaltyDeathOnNetwork() { return enable(PENALTY_DEATH_ON_NETWORK); }
            public Builder penaltyFlashScreen() { return enable(PENALTY_FLASH); }
            public Builder penaltyLog() { return enable(PENALTY_LOG); }
            public Builder penaltyDropBox() { return enable(PENALTY_DROPBOX); }

            public Builder penaltyListener(Executor executor, OnThreadViolationListener listener) {
                if (executor == null) throw new NullPointerException("executor must not be null");
                mListener = listener;
                mExecutor = executor;
                return this;
            }

            /** @removed */
            public Builder penaltyListener(OnThreadViolationListener listener, Executor executor) {
                return penaltyListener(executor, listener);
            }

            private Builder enable(int mask) {
                mMask |= mask;
                return this;
            }

            private Builder disable(int mask) {
                mMask &= ~mask;
                return this;
            }

            public ThreadPolicy build() {
                // detection without a penalty logs
                if (mListener == null && mMask != 0
                        && (mMask & (PENALTY_DEATH | PENALTY_LOG | PENALTY_DROPBOX | PENALTY_DIALOG)) == 0) {
                    penaltyLog();
                }
                return new ThreadPolicy(mMask, mListener, mExecutor);
            }
        }
    }

    /** The process's policy: what to detect and the penalties. */
    public static final class VmPolicy {
        public static final VmPolicy LAX = new VmPolicy(0, EMPTY_CLASS_LIMIT_MAP, null, null);

        final int mask;
        final OnVmViolationListener mListener;
        final Executor mCallbackExecutor;
        final HashMap<Class, Integer> classInstanceLimit;

        private VmPolicy(int mask, HashMap<Class, Integer> classInstanceLimit, OnVmViolationListener listener,
                Executor executor) {
            if (classInstanceLimit == null) throw new NullPointerException("classInstanceLimit == null");
            this.mask = mask;
            this.classInstanceLimit = classInstanceLimit;
            mListener = listener;
            mCallbackExecutor = executor;
        }

        @Override
        public String toString() {
            return "[StrictMode.VmPolicy; mask=" + mask + "]";
        }

        public static final class Builder {
            private int mMask;
            private OnVmViolationListener mListener;
            private Executor mExecutor;
            private HashMap<Class, Integer> mClassInstanceLimit;
            private boolean mClassInstanceLimitNeedCow = false;

            public Builder() {
                mMask = 0;
            }

            public Builder(VmPolicy base) {
                mMask = base.mask;
                mClassInstanceLimitNeedCow = true;
                mClassInstanceLimit = base.classInstanceLimit;
                mListener = base.mListener;
                mExecutor = base.mCallbackExecutor;
            }

            public Builder setClassInstanceLimit(Class klass, int instanceLimit) {
                if (klass == null) throw new NullPointerException("klass == null");
                if (mClassInstanceLimitNeedCow) {
                    if (mClassInstanceLimit.containsKey(klass) && mClassInstanceLimit.get(klass) == instanceLimit) {
                        return this;
                    }
                    mClassInstanceLimitNeedCow = false;
                    mClassInstanceLimit = new HashMap<>(mClassInstanceLimit);
                } else if (mClassInstanceLimit == null) {
                    mClassInstanceLimit = new HashMap<>();
                }
                mMask |= DETECT_VM_INSTANCE_LEAKS;
                mClassInstanceLimit.put(klass, instanceLimit);
                return this;
            }

            public Builder detectActivityLeaks() { return enable(DETECT_VM_ACTIVITY_LEAKS); }
            /** @hide */ public Builder permitActivityLeaks() { return disable(DETECT_VM_ACTIVITY_LEAKS); }
            public Builder detectNonSdkApiUsage() { return enable(DETECT_VM_NON_SDK_API_USAGE); }
            public Builder permitNonSdkApiUsage() { return disable(DETECT_VM_NON_SDK_API_USAGE); }

            public Builder detectAll() {
                detectLeakedSqlLiteObjects();
                int targetSdk = targetSdk();
                if (targetSdk >= Build.VERSION_CODES.HONEYCOMB) {
                    detectActivityLeaks();
                    detectLeakedClosableObjects();
                }
                if (targetSdk >= Build.VERSION_CODES.JELLY_BEAN) detectLeakedRegistrationObjects();
                if (targetSdk >= Build.VERSION_CODES.JELLY_BEAN_MR2) detectFileUriExposure();
                if (targetSdk >= Build.VERSION_CODES.O) {
                    detectContentUriWithoutPermission();
                    detectUntaggedSockets();
                }
                if (targetSdk >= Build.VERSION_CODES.Q) detectCredentialProtectedWhileLocked();
                if (targetSdk >= Build.VERSION_CODES.R) detectIncorrectContextUse();
                if (targetSdk >= Build.VERSION_CODES.S) detectUnsafeIntentLaunch();
                return this;
            }

            public Builder detectLeakedSqlLiteObjects() { return enable(DETECT_VM_CURSOR_LEAKS); }
            public Builder detectLeakedClosableObjects() { return enable(DETECT_VM_CLOSABLE_LEAKS); }
            public Builder detectLeakedRegistrationObjects() { return enable(DETECT_VM_REGISTRATION_LEAKS); }
            public Builder detectFileUriExposure() { return enable(DETECT_VM_FILE_URI_EXPOSURE); }
            public Builder detectCleartextNetwork() { return enable(DETECT_VM_CLEARTEXT_NETWORK); }
            public Builder detectContentUriWithoutPermission() { return enable(DETECT_VM_CONTENT_URI_WITHOUT_PERMISSION); }
            public Builder detectUntaggedSockets() { return enable(DETECT_VM_UNTAGGED_SOCKET); }
            /** @hide */ public Builder permitUntaggedSockets() { return disable(DETECT_VM_UNTAGGED_SOCKET); }
            public Builder detectImplicitDirectBoot() { return enable(DETECT_VM_IMPLICIT_DIRECT_BOOT); }
            /** @hide */ public Builder permitImplicitDirectBoot() { return disable(DETECT_VM_IMPLICIT_DIRECT_BOOT); }
            public Builder detectCredentialProtectedWhileLocked() { return enable(DETECT_VM_CREDENTIAL_PROTECTED_WHILE_LOCKED); }
            /** @hide */ public Builder permitCredentialProtectedWhileLocked() { return disable(DETECT_VM_CREDENTIAL_PROTECTED_WHILE_LOCKED); }
            public Builder detectIncorrectContextUse() { return enable(DETECT_VM_INCORRECT_CONTEXT_USE); }
            /** @hide */ public Builder permitIncorrectContextUse() { return disable(DETECT_VM_INCORRECT_CONTEXT_USE); }
            public Builder detectUnsafeIntentLaunch() { return enable(DETECT_VM_UNSAFE_INTENT_LAUNCH); }
            public Builder permitUnsafeIntentLaunch() { return disable(DETECT_VM_UNSAFE_INTENT_LAUNCH); }
            public Builder penaltyDeath() { return enable(PENALTY_DEATH); }
            public Builder penaltyDeathOnCleartextNetwork() { return enable(PENALTY_DEATH_ON_CLEARTEXT_NETWORK); }
            public Builder penaltyDeathOnFileUriExposure() { return enable(PENALTY_DEATH_ON_FILE_URI_EXPOSURE); }
            public Builder penaltyLog() { return enable(PENALTY_LOG); }
            public Builder penaltyDropBox() { return enable(PENALTY_DROPBOX); }

            public Builder penaltyListener(Executor executor, OnVmViolationListener listener) {
                if (executor == null) throw new NullPointerException("executor must not be null");
                mListener = listener;
                mExecutor = executor;
                return this;
            }

            /** @removed */
            public Builder penaltyListener(OnVmViolationListener listener, Executor executor) {
                return penaltyListener(executor, listener);
            }

            private Builder enable(int mask) {
                mMask |= mask;
                return this;
            }

            Builder disable(int mask) {
                mMask &= ~mask;
                return this;
            }

            public VmPolicy build() {
                if (mListener == null && mMask != 0
                        && (mMask & (PENALTY_DEATH | PENALTY_LOG | PENALTY_DROPBOX | PENALTY_DIALOG)) == 0) {
                    penaltyLog();
                }
                return new VmPolicy(mMask, mClassInstanceLimit != null ? mClassInstanceLimit : EMPTY_CLASS_LIMIT_MAP,
                    mListener, mExecutor);
            }
        }
    }

    private static int targetSdk() {
        try {
            return dalvik.system.VMRuntime.getRuntime().getTargetSdkVersion();
        } catch (RuntimeException e) {
            return Build.VERSION.SDK_INT;
        }
    }

    // ---- the thread policy

    public static void setThreadPolicy(final ThreadPolicy policy) {
        ThreadState s = sThreadState.get();
        s.mask = policy.mask;
        s.listener = policy.mListener;
        s.executor = policy.mCallbackExecutor;
        if (policy.mask != 0) sAnyThreadPolicy = true;
    }

    public static ThreadPolicy getThreadPolicy() {
        ThreadState s = sThreadState.get();
        return new ThreadPolicy(s.mask, s.listener, s.executor);
    }

    /** @hide */
    public static int getThreadPolicyMask() {
        return sThreadState.get().mask;
    }

    /** @hide */
    public static void setThreadPolicyMask(int threadPolicyMask) {
        ThreadState s = sThreadState.get();
        s.mask = threadPolicyMask;
        if (threadPolicyMask != 0) sAnyThreadPolicy = true;
    }

    /** @hide the mask before disk writes (and reads) were allowed */
    public static int allowThreadDiskWritesMask() {
        int old = getThreadPolicyMask();
        setThreadPolicyMask(old & ~(DETECT_THREAD_DISK_WRITE | DETECT_THREAD_DISK_READ));
        return old;
    }

    /** @hide */
    public static int allowThreadDiskReadsMask() {
        int old = getThreadPolicyMask();
        setThreadPolicyMask(old & ~DETECT_THREAD_DISK_READ);
        return old;
    }

    public static ThreadPolicy allowThreadDiskWrites() {
        return allow(DETECT_THREAD_DISK_WRITE | DETECT_THREAD_DISK_READ);
    }

    public static ThreadPolicy allowThreadDiskReads() {
        return allow(DETECT_THREAD_DISK_READ);
    }

    /** @hide */
    public static ThreadPolicy allowThreadViolations() {
        ThreadPolicy old = getThreadPolicy();
        setThreadPolicyMask(0);
        return old;
    }

    private static ThreadPolicy allow(int detect) {
        ThreadState s = sThreadState.get();
        ThreadPolicy old = new ThreadPolicy(s.mask, s.listener, s.executor);
        s.mask &= ~detect;
        return old;
    }

    /** @hide the policy ActivityThread gives the main thread of an app targeting Honeycomb or later */
    public static void enableDeathOnNetwork() {
        ThreadState s = sThreadState.get();
        s.mask |= DETECT_THREAD_NETWORK | PENALTY_DEATH_ON_NETWORK;
        sAnyThreadPolicy = true;
    }

    // ---- the VM policy

    public static void setVmPolicy(final VmPolicy policy) {
        sVmPolicy = policy;
    }

    public static VmPolicy getVmPolicy() {
        return sVmPolicy;
    }

    public static void enableDefaults() {
        setThreadPolicy(new ThreadPolicy.Builder().detectAll().penaltyLog().build());
        setVmPolicy(new VmPolicy.Builder().detectAll().penaltyLog().build());
    }

    /** @hide */ public static boolean vmSqliteObjectLeaksEnabled() { return (sVmPolicy.mask & DETECT_VM_CURSOR_LEAKS) != 0; }
    /** @hide */ public static boolean vmClosableObjectLeaksEnabled() { return (sVmPolicy.mask & DETECT_VM_CLOSABLE_LEAKS) != 0; }
    /** @hide */ public static boolean vmRegistrationLeaksEnabled() { return (sVmPolicy.mask & DETECT_VM_REGISTRATION_LEAKS) != 0; }
    /** @hide */ public static boolean vmFileUriExposureEnabled() { return (sVmPolicy.mask & DETECT_VM_FILE_URI_EXPOSURE) != 0; }
    /** @hide */ public static boolean vmCleartextNetworkEnabled() { return (sVmPolicy.mask & DETECT_VM_CLEARTEXT_NETWORK) != 0; }
    /** @hide */ public static boolean vmContentUriWithoutPermissionEnabled() { return (sVmPolicy.mask & DETECT_VM_CONTENT_URI_WITHOUT_PERMISSION) != 0; }
    /** @hide */ public static boolean vmUntaggedSocketEnabled() { return (sVmPolicy.mask & DETECT_VM_UNTAGGED_SOCKET) != 0; }
    /** @hide */ public static boolean vmImplicitDirectBootEnabled() { return (sVmPolicy.mask & DETECT_VM_IMPLICIT_DIRECT_BOOT) != 0; }
    /** @hide */ public static boolean vmCredentialProtectedWhileLockedEnabled() { return (sVmPolicy.mask & DETECT_VM_CREDENTIAL_PROTECTED_WHILE_LOCKED) != 0; }
    /** @hide */ public static boolean vmIncorrectContextUseEnabled() { return (sVmPolicy.mask & DETECT_VM_INCORRECT_CONTEXT_USE) != 0; }
    /** @hide */ public static boolean vmUnsafeIntentLaunchEnabled() { return (sVmPolicy.mask & DETECT_VM_UNSAFE_INTENT_LAUNCH) != 0; }

    // ---- thread violations: the runtime's hooks

    public static void noteSlowCall(String name) {
        threadViolation(DETECT_THREAD_CUSTOM, null, name);
    }

    /** @hide BlockGuard's onReadFromDisk, from the virtual file system */
    public static void noteDiskRead() {
        if (sAnyThreadPolicy) threadViolation(DETECT_THREAD_DISK_READ, null, null);
    }

    /** @hide BlockGuard's onWriteToDisk, from the virtual file system */
    public static void noteDiskWrite() {
        if (sAnyThreadPolicy) threadViolation(DETECT_THREAD_DISK_WRITE, null, null);
    }

    /** @hide BlockGuard's onNetwork: throws NetworkOnMainThreadException under penaltyDeathOnNetwork */
    public static void noteNetwork() {
        if (sAnyThreadPolicy) threadViolation(DETECT_THREAD_NETWORK, null, null);
    }

    /** @hide */
    public static void noteResourceMismatch(Object tag) {
        if (sAnyThreadPolicy) threadViolation(DETECT_THREAD_RESOURCE_MISMATCH, null, tag);
    }

    /** @hide */
    public static void noteUnbufferedIO() {
        if (sAnyThreadPolicy) threadViolation(DETECT_THREAD_UNBUFFERED_IO, null, null);
    }

    /** @hide BlockGuard's onExplicitGc, from System.gc and Runtime.gc where the runtime sees them */
    public static void noteExplicitGc() {
        if (sAnyThreadPolicy) threadViolation(DETECT_THREAD_EXPLICIT_GC, null, null);
    }

    private static void threadViolation(int detect, Violation given, Object arg) {
        ThreadState s = sThreadState.get();
        if ((s.mask & detect) == 0) return;
        Violation v = given;
        if (v == null) {
            switch (detect) {
                case DETECT_THREAD_CUSTOM: v = new CustomViolation((String) arg); break;
                case DETECT_THREAD_DISK_READ: v = new DiskReadViolation(); break;
                case DETECT_THREAD_DISK_WRITE: v = new DiskWriteViolation(); break;
                case DETECT_THREAD_NETWORK:
                    if ((s.mask & PENALTY_DEATH_ON_NETWORK) != 0) throw new NetworkOnMainThreadException();
                    v = new NetworkViolation();
                    break;
                case DETECT_THREAD_RESOURCE_MISMATCH: v = new ResourceMismatchViolation(arg); break;
                case DETECT_THREAD_UNBUFFERED_IO: v = new UnbufferedIoViolation(); break;
                default: v = new ExplicitGcViolation(); break;
            }
        }
        handleThreadViolation(s, v);
    }

    private static void handleThreadViolation(final ThreadState s, final Violation v) {
        Looper looper = Looper.myLooper();
        if (looper == null || (s.mask & PENALTY_ALL) == PENALTY_DEATH) {
            onThreadPolicyViolation(s, v, -1);
            return;
        }
        if (s.timed.size() >= MAX_OFFENSES_PER_LOOP) return;
        s.timed.add(v);
        s.timedAt.add(SystemClock.uptimeMillis());
        if (s.timed.size() > 1) return;
        // the violation's duration: until the looper's current message is done
        new Handler(looper).postAtFrontOfQueue(() -> {
            long end = SystemClock.uptimeMillis();
            ArrayList<Violation> vs = new ArrayList<>(s.timed);
            ArrayList<Long> at = new ArrayList<>(s.timedAt);
            s.timed.clear();
            s.timedAt.clear();
            for (int i = 0; i < vs.size(); i++) onThreadPolicyViolation(s, vs.get(i), (int) (end - at.get(i)));
        });
    }

    private static void onThreadPolicyViolation(ThreadState s, final Violation violation, int durationMillis) {
        int mask = s.mask;
        Integer fingerprint = violation.hashCode();
        long now = SystemClock.uptimeMillis();
        Long last = s.lastLogged.get(fingerprint);
        s.lastLogged.put(fingerprint, now);
        long since = last == null ? Long.MAX_VALUE : now - last;
        if ((mask & (PENALTY_LOG | PENALTY_DIALOG | PENALTY_DROPBOX)) != 0 && since > MIN_LOG_INTERVAL_MS) {
            String msg = durationMillis != -1
                ? "StrictMode policy violation; ~duration=" + durationMillis + " ms:"
                : "StrictMode policy violation:";
            Log.d(TAG, msg + " " + violation.getClass().getName()
                + (violation.getMessage() != null ? ": " + violation.getMessage() : ""), violation);
        }
        if ((mask & PENALTY_DEATH) != 0) throw new RuntimeException("StrictMode ThreadPolicy violation", violation);
        final OnThreadViolationListener listener = s.listener;
        Executor executor = s.executor;
        if (listener != null && executor != null) {
            try {
                executor.execute(() -> {
                    ThreadPolicy oldPolicy = allowThreadViolations();
                    try {
                        listener.onThreadViolation(violation);
                    } finally {
                        setThreadPolicy(oldPolicy);
                    }
                });
            } catch (RejectedExecutionException e) {
                Log.e(TAG, "ThreadPolicy penaltyCallback failed", e);
            }
        }
    }

    // ---- VM violations: the runtime's hooks

    /** @hide from Intent.prepareToLeaveProcess when a file: URI leaves the app */
    public static void onFileUriExposed(Uri uri, String location) {
        String message = uri + " exposed beyond app through " + location;
        if ((sVmPolicy.mask & PENALTY_DEATH_ON_FILE_URI_EXPOSURE) != 0) throw new android.os.FileUriExposedException(message);
        if (vmFileUriExposureEnabled()) onVmPolicyViolation(new FileUriExposedViolation(message));
    }

    /** @hide from Intent.prepareToLeaveProcess when a content: URI leaves the app without a grant */
    public static void onContentUriWithoutPermission(Uri uri, String location) {
        if (vmContentUriWithoutPermissionEnabled()) onVmPolicyViolation(new ContentUriWithoutPermissionViolation(uri, location));
    }

    /** @hide */
    public static void onCleartextNetworkDetected(String host) {
        String msg = "Detected cleartext network traffic to " + host;
        boolean forceDeath = (sVmPolicy.mask & PENALTY_DEATH_ON_CLEARTEXT_NETWORK) != 0;
        if (vmCleartextNetworkEnabled() || forceDeath) onVmPolicyViolation(new CleartextNetworkViolation(msg), forceDeath);
    }

    /** @hide */
    public static void onSqliteObjectLeaked(String message, Throwable originStack) {
        if (vmSqliteObjectLeaksEnabled()) onVmPolicyViolation(new SqliteObjectLeakedViolation(message, originStack));
    }

    /** @hide */
    public static void onWebViewMethodCalledOnWrongThread(Throwable originStack) {
        onVmPolicyViolation(new android.os.strictmode.WebViewMethodCalledOnWrongThreadViolation(originStack));
    }

    /** @hide */
    public static void onIntentReceiverLeaked(Throwable originStack) {
        if (vmRegistrationLeaksEnabled()) onVmPolicyViolation(new IntentReceiverLeakedViolation(originStack));
    }

    /** @hide */
    public static void onServiceConnectionLeaked(Throwable originStack) {
        if (vmRegistrationLeaksEnabled()) onVmPolicyViolation(new ServiceConnectionLeakedViolation(originStack));
    }

    /** @hide CloseGuard's report */
    public static void onLeakedClosable(String message, Throwable allocationSite) {
        if (vmClosableObjectLeaksEnabled()) onVmPolicyViolation(new LeakedClosableViolation(message, allocationSite));
    }

    /** @hide */
    public static void onUntaggedSocket() {
        if (vmUntaggedSocketEnabled()) onVmPolicyViolation(new UntaggedSocketViolation());
    }

    /** @hide */
    public static void onIncorrectContextUsed(String message, Throwable originStack) {
        if (vmIncorrectContextUseEnabled()) onVmPolicyViolation(new IncorrectContextUseViolation(message, originStack));
    }

    /** @hide */
    public static void onUnsafeIntentLaunch(Intent intent) {
        if (vmUnsafeIntentLaunchEnabled()) onVmPolicyViolation(new UnsafeIntentLaunchViolation(intent));
    }

    /** @hide the instances of a class with a limit, as the runtime counts them */
    public static void conditionallyCheckInstanceCounts(Class klass, long instances) {
        Integer limit = sVmPolicy.classInstanceLimit.get(klass);
        if (limit != null && instances > limit && (sVmPolicy.mask & DETECT_VM_INSTANCE_LEAKS) != 0) {
            onVmPolicyViolation(new InstanceCountViolation(klass, instances, limit));
        }
    }

    /** @hide */
    public static void onVmPolicyViolation(Violation originStack) {
        onVmPolicyViolation(originStack, false);
    }

    /** @hide */
    public static void onVmPolicyViolation(final Violation violation, boolean forceDeath) {
        VmPolicy policy = sVmPolicy;
        boolean penaltyLog = (policy.mask & (PENALTY_LOG | PENALTY_DROPBOX | PENALTY_DIALOG)) != 0;
        boolean penaltyDeath = (policy.mask & PENALTY_DEATH) != 0 || forceDeath;
        int fingerprint = violation.hashCode();
        long now = SystemClock.uptimeMillis();
        long since;
        synchronized (sLastVmViolationTime) {
            Long last = sLastVmViolationTime.get(fingerprint);
            since = last == null ? Long.MAX_VALUE : now - last;
            if (since >= MIN_LOG_INTERVAL_MS) sLastVmViolationTime.put(fingerprint, now);
        }
        if (since < MIN_LOG_INTERVAL_MS && !penaltyDeath) return;
        if (penaltyLog && since >= MIN_LOG_INTERVAL_MS) {
            Log.e(TAG, violation.getMessage() != null ? violation.getMessage() : violation.getClass().getName(), violation);
        }
        if (penaltyDeath) {
            System.err.println("StrictMode VmPolicy violation with POLICY_DEATH; shutting down.");
            Process.killProcess(Process.myPid());
            return;
        }
        final OnVmViolationListener listener = policy.mListener;
        Executor executor = policy.mCallbackExecutor;
        if (listener != null && executor != null) {
            try {
                executor.execute(() -> {
                    VmPolicy oldPolicy = allowVmViolations();
                    try {
                        listener.onVmViolation(violation);
                    } finally {
                        setVmPolicy(oldPolicy);
                    }
                });
            } catch (RejectedExecutionException e) {
                Log.e(TAG, "VmPolicy penaltyCallback failed", e);
            }
        }
    }

    /** @hide */
    public static VmPolicy allowVmViolations() {
        VmPolicy old = sVmPolicy;
        sVmPolicy = VmPolicy.LAX;
        return old;
    }
}
