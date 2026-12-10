package a2w;

import android.app.IBackupAgent;
import android.app.backup.BackupAgent;
import android.app.backup.BackupAnnotations.BackupDestination;
import android.app.backup.BackupAnnotations.OperationType;
import android.app.backup.BackupDataInput;
import android.app.backup.BackupManager;
import android.app.backup.BackupProgress;
import android.app.backup.BackupRestoreEventLogger.DataTypeResult;
import android.app.backup.IBackupCallback;
import android.app.backup.IBackupManager;
import android.app.backup.IBackupManagerMonitor;
import android.app.backup.IBackupObserver;
import android.app.backup.IFullBackupRestoreObserver;
import android.app.backup.IRestoreObserver;
import android.app.backup.IRestoreSession;
import android.app.backup.ISelectBackupTransportCallback;
import android.app.backup.RestoreSet;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import android.os.UserHandle;
import android.util.Base64;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import a2w.jdk.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * (not API) The backup manager service (UserBackupManagerService with the debug LocalTransport): the app's backup
 * agent (android:backupAgent; FullBackupAgent for Auto Backup) created for each operation, key/value backups
 * (doBackup; the transport keeps each key as a file in /data/cache/backup/1/_delta/PACKAGE, the agent's state in
 * /data/backup) and full backups (doMeasureFullBackup, then doFullBackup; the tar in _full/PACKAGE), restore sessions
 * that give the data back (doRestoreWithExcludedKeys, doRestoreFile, doRestoreFinished), and adb backup/restore. Off
 * until enabled (bmgr enable true), as on an emulator; dataChanged queues the app for the next key/value pass, run four
 * hours later or by backupNow. Operations run on the service's thread; the agent is created on the main thread.
 */
public final class BackupManagerService extends IBackupManager.Stub {
  static final String TAG = "BackupManagerService";
  public static final String TRANSPORT = "com.android.localtransport/.LocalTransport";
  static final ComponentName TRANSPORT_COMPONENT =
      new ComponentName("com.android.localtransport", "com.android.localtransport.LocalTransportService");
  static final String TRANSPORT_DIR = "com.android.localtransport.LocalTransport";
  static final String DESTINATION = "Backing up to debug-only private cache";
  static final long CURRENT_SET_TOKEN = 1;
  static final long KV_QUOTA = 5 * 1024 * 1024, FULL_QUOTA = 25 * 1024 * 1024;
  static final long KV_INTERVAL_MS = 4 * 60 * 60 * 1000L;
  static final File BASE_STATE = new File("/data/backup");
  static final File DATA = new File("/data/cache/backup");
  static final File SET = new File(DATA, Long.toString(CURRENT_SET_TOKEN));
  static final File DELTA = new File(SET, "_delta"), FULL = new File(SET, "_full");
  static final File SETTINGS = new File(BASE_STATE, "settings");

  private static BackupManagerService sInstance;
  public static synchronized BackupManagerService get() {
    if (sInstance == null) sInstance = new BackupManagerService();
    return sInstance;
  }

  private final HandlerThread mThread;
  private final Handler mHandler;
  private final HashSet<String> mPending = new HashSet<>();
  private final HashMap<String, HashSet<String>> mExcludedKeys = new HashMap<>();
  private final HashMap<Integer, Long> mOpResults = new HashMap<>();
  private final HashMap<String, List<DataTypeResult>> mDelayedResults = new HashMap<>();
  private boolean mEnabled, mAutoRestore = true, mSchedulingEnabled = true, mKvScheduled;
  private String mPasswordHash, mPasswordSalt;
  private long mAncestralSerial = -1;
  private volatile boolean mCancelled;
  private int mNextToken = 1;
  private String mTransportDestination = DESTINATION;
  private CharSequence mTransportLabel;
  private Intent mTransportConfigIntent, mTransportDataIntent;

  private BackupManagerService() {
    mThread = new HandlerThread("backup");
    mThread.start();
    mHandler = new Handler(mThread.getLooper());
    loadSettings();
  }

  // ---------------------------------------------------------------- settings
  private void loadSettings() {
    if (!SETTINGS.isFile()) return;
    try {
      for (String line : new String(BackupNatives.read(SETTINGS), StandardCharsets.UTF_8).split("\n")) {
        int eq = line.indexOf('=');
        if (eq < 0) continue;
        String k = line.substring(0, eq), v = line.substring(eq + 1);
        switch (k) {
          case "enabled": mEnabled = Boolean.parseBoolean(v); break;
          case "autoRestore": mAutoRestore = Boolean.parseBoolean(v); break;
          case "scheduling": mSchedulingEnabled = Boolean.parseBoolean(v); break;
          case "ancestral": mAncestralSerial = Long.parseLong(v); break;
          case "pwHash": mPasswordHash = v; break;
          case "pwSalt": mPasswordSalt = v; break;
          case "pending": for (String p : v.split(",")) if (!p.isEmpty()) mPending.add(p); break;
          default: break;
        }
      }
    } catch (IOException | RuntimeException e) {
      Log.w(TAG, "Unable to read the backup settings: " + e);
    }
  }
  private synchronized void saveSettings() {
    StringBuilder b = new StringBuilder();
    b.append("enabled=").append(mEnabled).append('\n');
    b.append("autoRestore=").append(mAutoRestore).append('\n');
    b.append("scheduling=").append(mSchedulingEnabled).append('\n');
    b.append("ancestral=").append(mAncestralSerial).append('\n');
    if (mPasswordHash != null) b.append("pwHash=").append(mPasswordHash).append('\n').append("pwSalt=").append(mPasswordSalt).append('\n');
    b.append("pending=").append(String.join(",", mPending)).append('\n');
    write(SETTINGS, b.toString().getBytes(StandardCharsets.UTF_8));
  }
  static void write(File f, byte[] data) {
    File dir = f.getParentFile();
    if (dir != null && !dir.isDirectory()) dir.mkdirs();
    try (FileOutputStream out = new FileOutputStream(f)) {
      out.write(data);
    } catch (IOException e) {
      Log.w(TAG, "Unable to write " + f + ": " + e);
    }
  }

  // ---------------------------------------------------------------- the app
  private static Context ctx() { return ActivityThread.baseContext(); }
  private static String pkg() { return ctx().getPackageName(); }
  private static boolean isApp(String packageName) { return pkg().equals(packageName); }
  private static ApplicationInfo info() { return ApplicationInfo.app(); }
  /** AppBackupUtils.appIsEligibleForBackup: android:allowBackup */
  static boolean eligible(String packageName) {
    return isApp(packageName) && (info().flags & ApplicationInfo.FLAG_ALLOW_BACKUP) != 0;
  }
  /** a key/value app: its own agent, and not android:fullBackupOnly */
  static boolean keyValue() {
    return info().backupAgentName != null && (info().flags & ApplicationInfo.FLAG_FULL_BACKUP_ONLY) == 0;
  }
  private static long versionCode() {
    try {
      return ctx().getPackageManager().getPackageInfo(pkg(), 0).getLongVersionCode();
    } catch (Exception e) {
      return 1;
    }
  }

  /** ActivityThread.handleCreateBackupAgent, on the main thread: the agent, attached and created */
  private BackupAgent createAgent(int operationType, boolean full, int destination) {
    final BackupAgent[] out = new BackupAgent[1];
    runOnMain(() -> {
      String cls = info().backupAgentName;
      if (cls == null && full) cls = "android.app.backup.FullBackupAgent";
      if (cls == null) return;
      Object o = "android.app.backup.FullBackupAgent".equals(cls) ? new android.app.backup.FullBackupAgent()
          : Reflection.newInstance(cls, new Class<?>[0]);
      if (!(o instanceof BackupAgent)) {
        Log.e(TAG, "Unable to instantiate backup agent " + cls);
        return;
      }
      BackupAgent agent = (BackupAgent) o;
      try {
        agent.attach(ctx());
        agent.onCreate(UserHandle.of(0), destination, operationType);
        out[0] = agent;
      } catch (Throwable t) {
        Log.e(TAG, "Agent threw during creation: " + t);
      }
    });
    return out[0];
  }
  private void destroyAgent(BackupAgent agent) {
    if (agent == null) return;
    runOnMain(() -> {
      try { agent.onDestroy(); } catch (Throwable t) { Log.w(TAG, "Agent threw in onDestroy: " + t); }
    });
  }
  private static void runOnMain(Runnable r) {
    if (Looper.myLooper() == Looper.getMainLooper()) { r.run(); return; }
    CountDownLatch done = new CountDownLatch(1);
    new Handler(Looper.getMainLooper()).post(() -> {
      try { r.run(); } finally { done.countDown(); }
    });
    try { done.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
  }
  private synchronized int nextToken() { return mNextToken++; }
  private long opResult(int token, long dflt) {
    synchronized (mOpResults) {
      Long r = mOpResults.remove(token);
      return r == null ? dflt : r;
    }
  }

  // ---------------------------------------------------------------- the transport's data
  static File kvDir(String packageName) { return new File(DELTA, packageName); }
  static File fullFile(String packageName) { return new File(FULL, packageName); }
  static File stateFile(String packageName) { return new File(new File(BASE_STATE, TRANSPORT_DIR), packageName); }
  static String keyFile(String key) { return Base64.encodeToString(key.getBytes(StandardCharsets.UTF_8), Base64.URL_SAFE | Base64.NO_WRAP); }
  static String keyOf(String file) { return new String(Base64.decode(file, Base64.URL_SAFE | Base64.NO_WRAP), StandardCharsets.UTF_8); }
  static boolean hasData(String packageName) {
    String[] kv = kvDir(packageName).list();
    return (kv != null && kv.length > 0) || fullFile(packageName).isFile();
  }
  static void deleteTree(File f) {
    File[] kids = f.listFiles();
    if (kids != null) for (File k : kids) deleteTree(k);
    f.delete();
  }
  static File stage(String name) {
    File d = new File(BASE_STATE, "pending");
    if (!d.isDirectory()) d.mkdirs();
    return new File(d, name);
  }
  private static ParcelFileDescriptor open(File f, int mode) throws IOException {
    File dir = f.getParentFile();
    if (dir != null && !dir.isDirectory()) dir.mkdirs();
    return ParcelFileDescriptor.open(f, mode);
  }
  private static final int RW_NEW = ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE;
  private static void close(ParcelFileDescriptor... pfds) {
    for (ParcelFileDescriptor p : pfds) {
      if (p == null) continue;
      try { p.close(); } catch (IOException e) { /* ignored */ }
    }
  }

  // ---------------------------------------------------------------- key/value backup
  /** KeyValueBackupTask for one package: the agent's doBackup, then the transport takes the changed keys */
  int backupKeyValue(String packageName, boolean nonIncremental, IBackupObserver observer) {
    File state = stateFile(packageName), newState = stage(packageName + ".new"), data = stage(packageName + ".data");
    File empty = stage(packageName + ".empty");
    if (nonIncremental || !state.isFile()) write(empty, new byte[0]);
    BackupAgent agent = createAgent(OperationType.BACKUP, false, BackupDestination.CLOUD);
    if (agent == null) return BackupManager.ERROR_AGENT_FAILURE;
    ParcelFileDescriptor oldPfd = null, dataPfd = null, newPfd = null;
    final long[] result = {BackupAgent.RESULT_ERROR};
    try {
      oldPfd = open(nonIncremental || !state.isFile() ? empty : state, ParcelFileDescriptor.MODE_READ_ONLY);
      dataPfd = open(data, RW_NEW);
      newPfd = open(newState, RW_NEW);
      IBackupAgent binder = IBackupAgent.Stub.asInterface(agent.onBind());
      binder.doBackup(oldPfd, dataPfd, newPfd, KV_QUOTA, new IBackupCallback.Stub() {
        @Override public void operationComplete(long r) { result[0] = r; }
      }, 0);
    } catch (Throwable t) {
      Log.w(TAG, "Agent failure backing up " + packageName + ": " + t);
      result[0] = BackupAgent.RESULT_ERROR;
    } finally {
      close(oldPfd, dataPfd, newPfd);
      destroyAgent(agent);
      empty.delete();
      dropExportedPrefs();
    }
    if (result[0] != BackupAgent.RESULT_SUCCESS) {
      newState.delete();
      data.delete();
      return BackupManager.ERROR_AGENT_FAILURE;
    }
    long size = data.length();
    if (observer != null) {
      try { observer.onUpdate(packageName, new BackupProgress(size, 0)); } catch (RemoteException e) { /* ignored */ }
    }
    if (size > KV_QUOTA) {
      quotaExceeded(packageName, size, KV_QUOTA);
      newState.delete();
      data.delete();
      return BackupManager.ERROR_TRANSPORT_QUOTA_EXCEEDED;
    }
    // LocalTransport.performBackup: each key a file (a deleted key's file removed)
    File dir = kvDir(packageName);
    if (nonIncremental) deleteTree(dir);
    dir.mkdirs();
    ParcelFileDescriptor in = null;
    try {
      in = open(data, ParcelFileDescriptor.MODE_READ_ONLY);
      BackupDataInput input = new BackupDataInput(in.getFileDescriptor());
      while (input.readNextHeader()) {
        File f = new File(dir, keyFile(input.getKey()));
        int n = input.getDataSize();
        if (n < 0) { f.delete(); continue; }
        byte[] b = new byte[n];
        int got = 0;
        while (got < n) {
          int r = input.readEntityData(b, got, n - got);
          if (r <= 0) break;
          got += r;
        }
        write(f, b);
      }
    } catch (IOException e) {
      Log.w(TAG, "Bad backup data from " + packageName + ": " + e);
      newState.delete();
      return BackupManager.ERROR_TRANSPORT_ABORTED;
    } finally {
      close(in);
      data.delete();
    }
    state.getParentFile().mkdirs();
    state.delete();
    newState.renameTo(state);
    if (observer != null) {
      try { observer.onUpdate(packageName, new BackupProgress(size, size)); } catch (RemoteException e) { /* ignored */ }
    }
    Log.i(TAG, "Backup of " + packageName + " finished: " + size + " bytes");
    return BackupManager.SUCCESS;
  }
  private void quotaExceeded(String packageName, long size, long quota) {
    BackupAgent agent = createAgent(OperationType.BACKUP, !keyValue(), BackupDestination.CLOUD);
    if (agent == null) return;
    try {
      IBackupAgent.Stub.asInterface(agent.onBind()).doQuotaExceeded(size, quota, new IBackupCallback.Stub() {
        @Override public void operationComplete(long r) {}
      });
    } catch (Throwable t) {
      Log.w(TAG, "Agent threw in onQuotaExceeded: " + t);
    } finally {
      destroyAgent(agent);
    }
  }

  // ---------------------------------------------------------------- full backup
  /** the full backup's tar stream (FullBackupEngine): measured first, then written; null on failure */
  byte[] fullBackupTar(String packageName, int destination, int[] status) {
    ContextImpl.exportAllPrefs(ctx());
    BackupAgent agent = createAgent(OperationType.BACKUP, true, destination);
    if (agent == null) { status[0] = BackupManager.ERROR_AGENT_FAILURE; return null; }
    File data = stage(packageName + ".tar");
    ParcelFileDescriptor pfd = null;
    try {
      IBackupAgent binder = IBackupAgent.Stub.asInterface(agent.onBind());
      int token = nextToken();
      binder.doMeasureFullBackup(FULL_QUOTA, token, this, 0);
      long size = opResult(token, -1);
      if (size > FULL_QUOTA) {
        binder.doQuotaExceeded(size, FULL_QUOTA, new IBackupCallback.Stub() {
          @Override public void operationComplete(long r) {}
        });
        status[0] = BackupManager.ERROR_TRANSPORT_QUOTA_EXCEEDED;
        return null;
      }
      pfd = open(data, RW_NEW);
      token = nextToken();
      binder.doFullBackup(pfd, FULL_QUOTA, token, this, 0);
      if (opResult(token, -1) < 0) { status[0] = BackupManager.ERROR_AGENT_FAILURE; return null; }
      close(pfd);
      pfd = null;
      byte[] tar = BackupNatives.unchunk(BackupNatives.read(data));
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      out.write(tar);
      out.write(new byte[1024]);   // the archive's end
      status[0] = BackupManager.SUCCESS;
      return out.toByteArray();
    } catch (Throwable t) {
      Log.w(TAG, "Agent failure in full backup of " + packageName + ": " + t);
      status[0] = BackupManager.ERROR_AGENT_FAILURE;
      return null;
    } finally {
      close(pfd);
      data.delete();
      destroyAgent(agent);
      dropExportedPrefs();
    }
  }
  /** PerformFullTransportBackupTask for one package */
  int backupFull(String packageName, IBackupObserver observer) {
    int[] status = {0};
    byte[] tar = fullBackupTar(packageName, BackupDestination.CLOUD, status);
    if (tar == null) return status[0];
    if (observer != null) {
      try { observer.onUpdate(packageName, new BackupProgress(tar.length, tar.length)); } catch (RemoteException e) { /* ignored */ }
    }
    write(fullFile(packageName), tar);
    Log.i(TAG, "Full backup of " + packageName + " finished: " + tar.length + " bytes");
    return BackupManager.SUCCESS;
  }
  private static void dropExportedPrefs() { ContextImpl.dropExportedPrefs(ctx()); }

  // ---------------------------------------------------------------- restore
  /** PerformUnifiedRestoreTask for one package: key/value data through doRestore, a full backup's files through doRestoreFile */
  int restorePackageData(String packageName) {
    if (!eligible(packageName)) return BackupManager.ERROR_PACKAGE_NOT_FOUND;
    int result = BackupManager.SUCCESS;
    String[] keys = kvDir(packageName).list();
    if (keys != null && keys.length > 0 && keyValue()) result = restoreKeyValue(packageName, keys);
    if (result == BackupManager.SUCCESS && fullFile(packageName).isFile()) {
      try {
        result = restoreTar(packageName, BackupNatives.read(fullFile(packageName)), BackupDestination.CLOUD);
      } catch (IOException e) {
        result = BackupManager.ERROR_TRANSPORT_ABORTED;
      }
    }
    return result;
  }
  private int restoreKeyValue(String packageName, String[] files) {
    // the restore's data: the transport's keys as a data stream (sorted, as the local transport gives them)
    TreeMap<String, File> byKey = new TreeMap<>();
    for (String f : files) {
      try { byKey.put(keyOf(f), new File(kvDir(packageName), f)); } catch (IllegalArgumentException e) { /* not a key */ }
    }
    File data = stage(packageName + ".restore"), newState = stage(packageName + ".rstate");
    ParcelFileDescriptor out = null;
    try {
      out = open(data, RW_NEW);
      long w = BackupNatives.writerCtor((a2w.jdk.FileDescriptor) out.getFileDescriptor());
      try {
        for (Map.Entry<String, File> e : byKey.entrySet()) {
          byte[] b = BackupNatives.read(e.getValue());
          if (BackupNatives.writeEntityHeader(w, e.getKey(), b.length) < 0 || BackupNatives.writeEntityData(w, b, b.length) < 0) {
            throw new IOException("unable to stage the restore data");
          }
        }
      } finally {
        BackupNatives.free(w);
      }
    } catch (IOException e) {
      Log.w(TAG, "Unable to stage the restore of " + packageName + ": " + e);
      return BackupManager.ERROR_TRANSPORT_ABORTED;
    } finally {
      close(out);
    }
    BackupAgent agent = createAgent(OperationType.RESTORE, false, BackupDestination.CLOUD);
    if (agent == null) return BackupManager.ERROR_AGENT_FAILURE;
    ParcelFileDescriptor in = null, st = null;
    int result = BackupManager.SUCCESS;
    try {
      in = open(data, ParcelFileDescriptor.MODE_READ_ONLY);
      st = open(newState, RW_NEW);
      IBackupAgent binder = IBackupAgent.Stub.asInterface(agent.onBind());
      HashSet<String> excluded = mExcludedKeys.get(packageName);
      int token = nextToken();
      binder.doRestoreWithExcludedKeys(in, versionCode(), st, token, this,
          excluded == null ? new ArrayList<>() : new ArrayList<>(excluded));
      close(in, st);
      in = st = null;
      // the restored state is the next backup's starting point
      File state = stateFile(packageName);
      state.getParentFile().mkdirs();
      state.delete();
      newState.renameTo(state);
      token = nextToken();
      binder.doRestoreFinished(token, this);
    } catch (Throwable t) {
      Log.w(TAG, "Agent failure restoring " + packageName + ": " + t);
      result = BackupManager.ERROR_AGENT_FAILURE;
    } finally {
      close(in, st);
      data.delete();
      newState.delete();
      destroyAgent(agent);
    }
    return result;
  }
  /** FullRestoreEngine: each entry of the app's tar handed to doRestoreFile, then doRestoreFinished */
  int restoreTar(String packageName, byte[] tar, int destination) {
    BackupAgent agent = createAgent(OperationType.RESTORE, true, destination);
    if (agent == null) return BackupManager.ERROR_AGENT_FAILURE;
    File staged = stage(packageName + ".file");
    int result = BackupManager.SUCCESS;
    try {
      IBackupAgent binder = IBackupAgent.Stub.asInterface(agent.onBind());
      String prefix = "apps/" + packageName + "/";
      String longName = null;
      int p = 0;
      while (p + 512 <= tar.length) {
        byte[] h = Arrays.copyOfRange(tar, p, p + 512);
        p += 512;
        if (h[0] == 0) break;   // the archive's end
        String name = longName != null ? longName : cstr(h, 0, 100);
        longName = null;
        long size = octal(h, 124, 12), mode = octal(h, 100, 8), mtime = octal(h, 136, 12);
        char type = (char) h[156];
        int padded = (int) ((size + 511) / 512 * 512);
        if (p + size > tar.length) break;
        byte[] body = Arrays.copyOfRange(tar, p, (int) (p + size));
        p += padded;
        if (type == 'x') {   // a pax header: the next entry's path
          for (String rec : new String(body, StandardCharsets.UTF_8).split("\n")) {
            int sp = rec.indexOf(' ');
            if (sp > 0 && rec.startsWith("path=", sp + 1)) longName = rec.substring(sp + 6);
          }
          continue;
        }
        if (!name.startsWith(prefix)) continue;
        String rest = name.substring(prefix.length());
        int slash = rest.indexOf('/');
        if (slash <= 0) continue;   // _manifest and the like
        String domain = rest.substring(0, slash), path = rest.substring(slash + 1);
        while (path.endsWith("/")) path = path.substring(0, path.length() - 1);
        if (path.isEmpty() || path.contains("..")) continue;
        boolean dir = type == '5';
        write(staged, dir ? new byte[0] : body);
        ParcelFileDescriptor pfd = open(staged, ParcelFileDescriptor.MODE_READ_ONLY);
        try {
          binder.doRestoreFile(pfd, dir ? 0 : size, dir ? BackupAgent.TYPE_DIRECTORY : BackupAgent.TYPE_FILE, domain, path,
              mode, mtime, nextToken(), this);
        } finally {
          close(pfd);
        }
      }
      binder.doRestoreFinished(nextToken(), this);
    } catch (Throwable t) {
      Log.w(TAG, "Agent failure in full restore of " + packageName + ": " + t);
      result = BackupManager.ERROR_AGENT_FAILURE;
    } finally {
      staged.delete();
      destroyAgent(agent);
    }
    return result;
  }
  private static String cstr(byte[] b, int off, int len) {
    int n = 0;
    while (n < len && b[off + n] != 0) n++;
    return new String(b, off, n, StandardCharsets.UTF_8);
  }
  private static long octal(byte[] b, int off, int len) {
    long v = 0;
    for (int i = off; i < off + len; i++) {
      byte c = b[i];
      if (c == 0 || c == ' ') { if (v > 0) break; else continue; }
      if (c < '0' || c > '7') break;
      v = v * 8 + (c - '0');
    }
    return v;
  }

  // ---------------------------------------------------------------- passes
  /** a backup pass over the packages: each one's result to the observer, then the pass's */
  private void runBackupPass(String[] packages, boolean nonIncremental, IBackupObserver observer, IBackupManagerMonitor monitor) {
    mCancelled = false;
    int finalStatus = BackupManager.SUCCESS;
    for (String p : packages) {
      if (mCancelled) { finalStatus = BackupManager.ERROR_BACKUP_CANCELLED; break; }
      int r;
      if (!eligible(p)) r = isApp(p) ? BackupManager.ERROR_BACKUP_NOT_ALLOWED : BackupManager.ERROR_PACKAGE_NOT_FOUND;
      else if (keyValue()) {
        synchronized (this) { mPending.remove(p); }
        r = backupKeyValue(p, nonIncremental, observer);
      } else r = backupFull(p, observer);
      if (r == BackupManager.ERROR_TRANSPORT_ABORTED) finalStatus = r;
      if (observer != null) {
        try { observer.onResult(p, r); } catch (RemoteException e) { /* ignored */ }
      }
    }
    saveSettings();
    if (observer != null) {
      try { observer.backupFinished(finalStatus); } catch (RemoteException e) { /* ignored */ }
    }
  }
  private synchronized void scheduleKeyValue() {
    if (!mEnabled || !mSchedulingEnabled || mKvScheduled || mPending.isEmpty()) return;
    mKvScheduled = true;
    mHandler.postDelayed(() -> {
      synchronized (this) { mKvScheduled = false; }
      backupNow();
    }, KV_INTERVAL_MS);
  }

  // ---------------------------------------------------------------- IBackupManager
  @Override public void dataChangedForUser(int userId, String packageName) { dataChanged(packageName); }
  @Override public void dataChanged(String packageName) {
    if (!eligible(packageName) || !keyValue()) return;
    synchronized (this) {
      if (!mPending.add(packageName)) return;
    }
    saveSettings();
    scheduleKeyValue();
  }
  @Override public void clearBackupDataForUser(int userId, String transportName, String packageName) { clearBackupData(transportName, packageName); }
  @Override public void clearBackupData(String transportName, String packageName) {
    if (transportName != null && !TRANSPORT.equals(transportName)) return;
    mHandler.post(() -> {
      deleteTree(kvDir(packageName));
      fullFile(packageName).delete();
      stateFile(packageName).delete();
    });
  }
  @Override public void initializeTransportsForUser(int userId, String[] transportNames, IBackupObserver observer) {
    mHandler.post(() -> {
      int status = BackupManager.SUCCESS;
      for (String t : transportNames) {
        int r = TRANSPORT.equals(t) ? BackupManager.SUCCESS : BackupManager.ERROR_TRANSPORT_ABORTED;
        if (r == BackupManager.SUCCESS) {
          deleteTree(SET);
          deleteTree(new File(BASE_STATE, TRANSPORT_DIR));
        } else status = r;
        if (observer != null) try { observer.onResult(t, r); } catch (RemoteException e) { /* ignored */ }
      }
      if (observer != null) try { observer.backupFinished(status); } catch (RemoteException e) { /* ignored */ }
    });
  }
  @Override public void agentConnectedForUser(int userId, String packageName, IBinder agent) {}
  @Override public void agentConnected(String packageName, IBinder agent) {}
  @Override public void agentDisconnectedForUser(int userId, String packageName) {}
  @Override public void agentDisconnected(String packageName) {}
  /** (restore at install: the page's app is installed before the service can know of it) */
  @Override public void restoreAtInstallForUser(int userId, String packageName, int token) {}
  @Override public void restoreAtInstall(String packageName, int token) {}
  @Override public void setBackupEnabledForUser(int userId, boolean isEnabled) { setBackupEnabled(isEnabled); }
  @Override public void setFrameworkSchedulingEnabledForUser(int userId, boolean isEnabled) {
    synchronized (this) { mSchedulingEnabled = isEnabled; }
    saveSettings();
    scheduleKeyValue();
  }
  @Override public void setBackupEnabled(boolean isEnabled) {
    synchronized (this) { mEnabled = isEnabled; }
    Log.i(TAG, "Backup enabled => " + isEnabled);
    saveSettings();
    scheduleKeyValue();
  }
  @Override public void setAutoRestoreForUser(int userId, boolean doAutoRestore) { setAutoRestore(doAutoRestore); }
  @Override public void setAutoRestore(boolean doAutoRestore) {
    synchronized (this) { mAutoRestore = doAutoRestore; }
    saveSettings();
  }
  public synchronized boolean isAutoRestore() { return mAutoRestore; }
  @Override public boolean isBackupEnabledForUser(int userId) { return isBackupEnabled(); }
  @Override public synchronized boolean isBackupEnabled() { return mEnabled; }
  @Override public boolean setBackupPassword(String currentPw, String newPw) {
    synchronized (this) {
      if (mPasswordHash != null && !mPasswordHash.equals(hash(currentPw, mPasswordSalt))) return false;
      if (newPw == null || newPw.isEmpty()) {
        mPasswordHash = mPasswordSalt = null;
      } else {
        byte[] salt = new byte[16];
        new java.util.Random().nextBytes(salt);
        mPasswordSalt = Base64.encodeToString(salt, Base64.NO_WRAP);
        mPasswordHash = hash(newPw, mPasswordSalt);
      }
    }
    saveSettings();
    return true;
  }
  private static String hash(String pw, String salt) {
    if (pw == null) return "";
    try {
      a2w.jdk.MessageDigest md = a2w.jdk.MessageDigest.getInstance("SHA-256");
      md.update(salt.getBytes(StandardCharsets.UTF_8));
      return Base64.encodeToString(md.digest(pw.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
    } catch (Exception e) {
      return "";
    }
  }
  @Override public synchronized boolean hasBackupPassword() { return mPasswordHash != null; }
  @Override public void backupNowForUser(int userId) { backupNow(); }
  @Override public void backupNow() {
    String[] pending;
    synchronized (this) {
      if (!mEnabled) { Log.i(TAG, "Backup requested but disabled"); return; }
      pending = mPending.toArray(new String[0]);
    }
    if (pending.length == 0) return;
    mHandler.post(() -> runBackupPass(pending, false, null, null));
  }

  /** adb backup: the "ANDROID BACKUP" stream (version 5, deflated when asked, not encrypted) of the apps' full backups */
  @Override public void adbBackup(int userId, ParcelFileDescriptor fd, boolean includeApks, boolean includeObbs, boolean includeShared,
      boolean doWidgets, boolean allApps, boolean allIncludesSystem, boolean doCompress, boolean doKeyValue, String[] packageNames) {
    ArrayList<String> pkgs = new ArrayList<>();
    if (allApps || packageNames == null) pkgs.add(pkg());
    else for (String p : packageNames) if (eligible(p)) pkgs.add(p);
    Runnable task = () -> {
      try {
        ByteArrayOutputStream tar = new ByteArrayOutputStream();
        for (String p : pkgs) {
          int[] status = {0};
          byte[] t = fullBackupTar(p, BackupDestination.ADB_BACKUP, status);
          if (t != null) tar.write(t, 0, t.length - 1024);
        }
        tar.write(new byte[1024]);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(("ANDROID BACKUP\n5\n" + (doCompress ? 1 : 0) + "\nnone\n").getBytes(StandardCharsets.US_ASCII));
        byte[] body = tar.toByteArray();
        if (doCompress) {
          java.util.zip.Deflater d = new java.util.zip.Deflater(java.util.zip.Deflater.BEST_COMPRESSION);
          d.setInput(body);
          d.finish();
          byte[] buf = new byte[32 * 1024];
          while (!d.finished()) { int n = d.deflate(buf); out.write(buf, 0, n); }
          d.end();
        } else out.write(body);
        byte[] all = out.toByteArray();
        android.system.Os.write((a2w.jdk.FileDescriptor) fd.getFileDescriptor(), all, 0, all.length);
      } catch (Exception e) {
        Log.e(TAG, "adb backup failed: " + e);
      } finally {
        close(fd);
      }
    };
    if (Looper.myLooper() == mThread.getLooper()) task.run(); else runOnService(task);
  }
  @Override public void fullTransportBackupForUser(int userId, String[] packageNames) {
    runOnService(() -> {
      for (String p : packageNames) if (eligible(p)) backupFull(p, null);
    });
  }
  /** adb restore: the "ANDROID BACKUP" stream's apps, restored through their agents */
  @Override public void adbRestore(int userId, ParcelFileDescriptor fd) {
    runOnService(() -> {
      try {
        byte[] all = new a2w.jdk.FileInputStream((a2w.jdk.FileDescriptor) fd.getFileDescriptor()).buffer();
        int p = 0;
        String[] header = new String[4];
        for (int i = 0; i < 4; i++) {
          int nl = p;
          while (nl < all.length && all[nl] != '\n') nl++;
          header[i] = new String(all, p, nl - p, StandardCharsets.US_ASCII);
          p = nl + 1;
        }
        if (!"ANDROID BACKUP".equals(header[0]) || !"none".equals(header[3])) {
          Log.e(TAG, "adb restore: not a backup, or encrypted");
          return;
        }
        byte[] tar = Arrays.copyOfRange(all, Math.min(p, all.length), all.length);
        if ("1".equals(header[2])) {
          java.util.zip.Inflater inf = new java.util.zip.Inflater();
          inf.setInput(tar);
          ByteArrayOutputStream out = new ByteArrayOutputStream();
          byte[] buf = new byte[32 * 1024];
          while (!inf.finished()) {
            int n = inf.inflate(buf);
            if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break;
            out.write(buf, 0, n);
          }
          inf.end();
          tar = out.toByteArray();
        }
        restoreTar(pkg(), tar, BackupDestination.ADB_BACKUP);
      } catch (Exception e) {
        Log.e(TAG, "adb restore failed: " + e);
      } finally {
        close(fd);
      }
    });
  }
  private void runOnService(Runnable r) {
    if (Looper.myLooper() == mThread.getLooper()) { r.run(); return; }
    if (Looper.myLooper() == Looper.getMainLooper()) { mHandler.post(r); return; }   // the agent needs the main thread
    CountDownLatch done = new CountDownLatch(1);
    mHandler.post(() -> {
      try { r.run(); } finally { done.countDown(); }
    });
    try { done.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
  }
  @Override public void acknowledgeFullBackupOrRestoreForUser(int userId, int token, boolean allow, String curPassword, String encryptionPassword,
      IFullBackupRestoreObserver observer) {}
  @Override public void acknowledgeFullBackupOrRestore(int token, boolean allow, String curPassword, String encryptionPassword,
      IFullBackupRestoreObserver observer) {}
  @Override public void updateTransportAttributesForUser(int userId, ComponentName transportComponent, String name, Intent configurationIntent,
      String currentDestinationString, Intent dataManagementIntent, CharSequence dataManagementLabel) {
    if (!TRANSPORT_COMPONENT.equals(transportComponent) || !TRANSPORT.equals(name)) {
      throw new IllegalArgumentException("Transport " + name + " (" + transportComponent + ") isn't registered");
    }
    synchronized (this) {
      mTransportConfigIntent = configurationIntent;
      mTransportDestination = currentDestinationString;
      mTransportDataIntent = dataManagementIntent;
      mTransportLabel = dataManagementLabel;
    }
  }
  @Override public String getCurrentTransportForUser(int userId) { return TRANSPORT; }
  @Override public String getCurrentTransport() { return TRANSPORT; }
  @Override public ComponentName getCurrentTransportComponentForUser(int userId) { return TRANSPORT_COMPONENT; }
  @Override public String[] listAllTransportsForUser(int userId) { return listAllTransports(); }
  @Override public String[] listAllTransports() { return new String[] {TRANSPORT}; }
  @Override public ComponentName[] listAllTransportComponentsForUser(int userId) { return new ComponentName[] {TRANSPORT_COMPONENT}; }
  @Override public String[] getTransportWhitelist() { return new String[] {TRANSPORT_COMPONENT.flattenToShortString()}; }
  @Override public String selectBackupTransportForUser(int userId, String transport) { return selectBackupTransport(transport); }
  /** the previous transport's name; null when the transport isn't registered */
  @Override public String selectBackupTransport(String transport) { return TRANSPORT.equals(transport) ? TRANSPORT : null; }
  @Override public void selectBackupTransportAsyncForUser(int userId, ComponentName transport, ISelectBackupTransportCallback listener) {
    mHandler.post(() -> {
      try {
        if (TRANSPORT_COMPONENT.equals(transport)) listener.onSuccess(TRANSPORT);
        else listener.onFailure(BackupManager.ERROR_TRANSPORT_UNAVAILABLE);
      } catch (RemoteException e) { /* ignored */ }
    });
  }
  @Override public Intent getConfigurationIntentForUser(int userId, String transport) { return getConfigurationIntent(transport); }
  @Override public synchronized Intent getConfigurationIntent(String transport) { return TRANSPORT.equals(transport) ? mTransportConfigIntent : null; }
  @Override public String getDestinationStringForUser(int userId, String transport) { return getDestinationString(transport); }
  @Override public synchronized String getDestinationString(String transport) { return TRANSPORT.equals(transport) ? mTransportDestination : null; }
  @Override public Intent getDataManagementIntentForUser(int userId, String transport) { return getDataManagementIntent(transport); }
  @Override public synchronized Intent getDataManagementIntent(String transport) { return TRANSPORT.equals(transport) ? mTransportDataIntent : null; }
  @Override public synchronized CharSequence getDataManagementLabelForUser(int userId, String transport) {
    return TRANSPORT.equals(transport) ? mTransportLabel : null;
  }
  @Override public IRestoreSession beginRestoreSessionForUser(int userId, String packageName, String transportID) {
    if (transportID != null && !TRANSPORT.equals(transportID)) return null;
    return new Session(packageName);
  }
  @Override public void opCompleteForUser(int userId, int token, long result) { opComplete(token, result); }
  @Override public void opComplete(int token, long result) {
    synchronized (mOpResults) { mOpResults.put(token, result); }
  }
  @Override public void setBackupServiceActive(int whichUser, boolean makeActive) {}
  @Override public boolean isBackupServiceActive(int whichUser) { return whichUser == 0; }
  @Override public boolean isUserReadyForBackup(int userId) { return userId == 0; }
  @Override public long getAvailableRestoreTokenForUser(int userId, String packageName) {
    return isApp(packageName) && hasData(packageName) ? CURRENT_SET_TOKEN : 0;
  }
  @Override public boolean isAppEligibleForBackupForUser(int userId, String packageName) { return eligible(packageName); }
  @Override public String[] filterAppsEligibleForBackupForUser(int userId, String[] packages) {
    ArrayList<String> l = new ArrayList<>();
    for (String p : packages) if (eligible(p)) l.add(p);
    return l.toArray(new String[0]);
  }
  @Override public int requestBackupForUser(int userId, String[] packages, IBackupObserver observer, IBackupManagerMonitor monitor, int flags) {
    return requestBackup(packages, observer, monitor, flags);
  }
  @Override public int requestBackup(String[] packages, IBackupObserver observer, IBackupManagerMonitor monitor, int flags) {
    if (packages == null || packages.length < 1) throw new IllegalArgumentException("No packages are provided for backup");
    if (!isBackupEnabled()) {
      Log.i(TAG, "Backup requested but enabled=false");
      for (String p : packages) {
        if (observer != null) try { observer.onResult(p, BackupManager.ERROR_BACKUP_NOT_ALLOWED); } catch (RemoteException e) { /* ignored */ }
      }
      if (observer != null) try { observer.backupFinished(BackupManager.ERROR_BACKUP_NOT_ALLOWED); } catch (RemoteException e) { /* ignored */ }
      return BackupManager.ERROR_BACKUP_NOT_ALLOWED;
    }
    final String[] list = packages.clone();
    mHandler.post(() -> runBackupPass(list, (flags & BackupManager.FLAG_NON_INCREMENTAL_BACKUP) != 0, observer, monitor));
    return BackupManager.SUCCESS;
  }
  @Override public void cancelBackupsForUser(int userId) { cancelBackups(); }
  @Override public void cancelBackups() { mCancelled = true; }
  @Override public synchronized UserHandle getUserForAncestralSerialNumber(long ancestralSerialNumber) {
    return mAncestralSerial != -1 && mAncestralSerial == ancestralSerialNumber ? UserHandle.of(0) : null;
  }
  @Override public void setAncestralSerialNumber(long ancestralSerialNumber) {
    synchronized (this) { mAncestralSerial = ancestralSerialNumber; }
    saveSettings();
  }
  @Override public void excludeKeysFromRestore(String packageName, List<String> keys) {
    synchronized (mExcludedKeys) {
      HashSet<String> s = mExcludedKeys.get(packageName);
      if (s == null) mExcludedKeys.put(packageName, s = new HashSet<>());
      s.addAll(keys);
    }
  }
  @Override public void reportDelayedRestoreResult(String packageName, List<DataTypeResult> results) {
    synchronized (mDelayedResults) { mDelayedResults.put(packageName, new ArrayList<>(results)); }
  }
  /** the pending key/value packages (dumpsys) */
  public synchronized String[] pending() { return mPending.toArray(new String[0]); }

  // ---------------------------------------------------------------- restore sessions
  /** ActiveRestoreSession: the local transport's one restore set */
  final class Session extends IRestoreSession.Stub {
    final String mPackage;
    boolean mEnded;
    Session(String packageName) { mPackage = packageName; }
    private void check() { if (mEnded) throw new IllegalStateException("Restore session already ended"); }
    @Override public int getAvailableRestoreSets(IRestoreObserver observer, IBackupManagerMonitor monitor) {
      check();
      if (observer == null) throw new IllegalArgumentException("Observer must not be null");
      mHandler.post(() -> {
        RestoreSet[] sets = hasData(pkg()) ? new RestoreSet[] {new RestoreSet("Local disk image", "flash", CURRENT_SET_TOKEN)} : new RestoreSet[0];
        try { observer.restoreSetsAvailable(sets); } catch (RemoteException e) { /* ignored */ }
      });
      return 0;
    }
    @Override public int restoreAll(long token, IRestoreObserver observer, IBackupManagerMonitor monitor) {
      check();
      if (mPackage != null) return -1;   // a session for one package restores only that package
      return restorePackages(token, observer, new String[] {pkg()}, monitor);
    }
    @Override public int restorePackages(long token, IRestoreObserver observer, String[] packages, IBackupManagerMonitor monitor) {
      check();
      if (token != CURRENT_SET_TOKEN) return -1;
      ArrayList<String> l = new ArrayList<>();
      for (String p : packages) if ((mPackage == null || mPackage.equals(p)) && eligible(p) && hasData(p)) l.add(p);
      if (mPackage != null && l.isEmpty()) return -1;
      mHandler.post(() -> run(l, observer));
      return 0;
    }
    @Override public int restorePackage(String packageName, IRestoreObserver observer, IBackupManagerMonitor monitor) {
      check();
      if (mPackage != null && !mPackage.equals(packageName)) return -1;
      if (!eligible(packageName) || !hasData(packageName)) return -1;
      ArrayList<String> l = new ArrayList<>();
      l.add(packageName);
      mHandler.post(() -> run(l, observer));
      return 0;
    }
    private void run(List<String> packages, IRestoreObserver observer) {
      int error = 0;
      try { if (observer != null) observer.restoreStarting(packages.size()); } catch (RemoteException e) { /* ignored */ }
      int n = 0;
      for (String p : packages) {
        try { if (observer != null) observer.onUpdate(n++, p); } catch (RemoteException e) { /* ignored */ }
        if (restorePackageData(p) != BackupManager.SUCCESS) error = -1;
      }
      try { if (observer != null) observer.restoreFinished(error); } catch (RemoteException e) { /* ignored */ }
    }
    @Override public void endRestoreSession() {
      check();
      mEnded = true;
    }
  }

  // ---------------------------------------------------------------- bmgr
  /** the bmgr shell command (the parts that concern the app); waits for the operation, except on the main thread */
  public String bmgr(List<String> a, StringBuilder err) {
    StringBuilder out = new StringBuilder();
    String op = a.size() > 1 ? a.get(1) : "";
    switch (op) {
      case "enabled":
        out.append("Backup Manager currently ").append(isBackupEnabled() ? "enabled" : "disabled").append('\n');
        break;
      case "enable":
        if (a.size() < 3) { err.append("Error: no enable state supplied\n"); break; }
        setBackupEnabled(Boolean.parseBoolean(a.get(2)));
        out.append("Backup Manager now ").append(isBackupEnabled() ? "enabled" : "disabled").append('\n');
        break;
      case "backup":
        if (a.size() < 3) { err.append("Error: no package supplied\n"); break; }
        dataChanged(a.get(2));
        break;
      case "run":
        backupNow();
        break;
      case "scheduling":
        if (a.size() > 2) setFrameworkSchedulingEnabledForUser(0, Boolean.parseBoolean(a.get(2)));
        break;
      case "autorestore":
        if (a.size() > 2) setAutoRestore(Boolean.parseBoolean(a.get(2)));
        break;
      case "list":
        if (a.size() > 2 && a.get(2).equals("transports")) {
          out.append("  * ").append(TRANSPORT).append('\n');
        } else if (a.size() > 2 && a.get(2).equals("sets")) {
          if (hasData(pkg())) out.append("  ").append(Long.toHexString(CURRENT_SET_TOKEN)).append(" : flash\n");
          else out.append("No restore sets\n");
        } else err.append("Error: unknown list type\n");
        break;
      case "transport":
        if (a.size() < 3) { err.append("Error: no transport supplied\n"); break; }
        if (selectBackupTransport(a.get(2)) == null) out.append("Unknown transport '").append(a.get(2)).append("' specified\n");
        else out.append("Selected transport ").append(a.get(2)).append(" (formerly ").append(TRANSPORT).append(")\n");
        break;
      case "wipe":
        if (a.size() < 4) { err.append("Error: transport and package required\n"); break; }
        clearBackupData(a.get(2), a.get(3));
        waitService();
        out.append("Wiped backup data for ").append(a.get(3)).append(" on ").append(a.get(2)).append('\n');
        break;
      case "backupnow": {
        ArrayList<String> pkgs = new ArrayList<>();
        boolean nonIncremental = false;
        for (String s : a.subList(2, a.size())) {
          if (s.equals("--all")) pkgs.add(pkg());
          else if (s.equals("--non-incremental")) nonIncremental = true;
          else if (!s.startsWith("--")) pkgs.add(s);
        }
        if (pkgs.isEmpty()) { err.append("Error: no packages supplied\n"); break; }
        out.append("Running ").append(nonIncremental ? "non-" : "").append("incremental backup for ").append(pkgs.size())
            .append(" requested packages.\n");
        StringBuilder results = new StringBuilder();
        CountDownLatch done = new CountDownLatch(1);
        IBackupObserver obs = new android.app.backup.IBackupObserver.Stub() {
          @Override public void onUpdate(String p, BackupProgress progress) {}
          @Override public void onResult(String p, int status) {
            synchronized (results) { results.append("Package ").append(p).append(" with result: ").append(result(status)).append('\n'); }
          }
          @Override public void backupFinished(int status) {
            synchronized (results) { results.append("Backup finished with result: ").append(result(status)).append('\n'); }
            done.countDown();
          }
        };
        requestBackup(pkgs.toArray(new String[0]), obs, null, nonIncremental ? BackupManager.FLAG_NON_INCREMENTAL_BACKUP : 0);
        if (Looper.myLooper() != Looper.getMainLooper()) {
          try { done.await(60, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        synchronized (results) { out.append(results); }
        break;
      }
      case "fullbackup":
        if (a.size() < 3) { err.append("Error: no package supplied\n"); break; }
        fullTransportBackupForUser(0, a.subList(2, a.size()).toArray(new String[0]));
        out.append("Performing full transport backup\n");
        break;
      case "restore": {
        if (a.size() < 3) { err.append("Error: restore token or package required\n"); break; }
        long token = -1;
        ArrayList<String> pkgs = new ArrayList<>();
        try { token = Long.parseLong(a.get(2), 16); } catch (NumberFormatException e) { pkgs.add(a.get(2)); }
        pkgs.addAll(a.subList(3, a.size()));
        CountDownLatch done = new CountDownLatch(1);
        StringBuilder log = new StringBuilder();
        IRestoreObserver obs = new IRestoreObserver.Stub() {
          @Override public void restoreSetsAvailable(RestoreSet[] result) {}
          @Override public void restoreStarting(int numPackages) { synchronized (log) { log.append("restoreStarting: ").append(numPackages).append(" packages\n"); } }
          @Override public void onUpdate(int now, String p) { synchronized (log) { log.append("onUpdate: ").append(now).append(" = ").append(p).append('\n'); } }
          @Override public void restoreFinished(int error) {
            synchronized (log) { log.append("restoreFinished: ").append(error).append('\n'); }
            done.countDown();
          }
        };
        Session s = new Session(token == -1 ? pkgs.get(0) : null);
        int r = token == -1 ? s.restorePackage(pkgs.get(0), obs, null)
            : pkgs.isEmpty() ? s.restoreAll(token, obs, null) : s.restorePackages(token, obs, pkgs.toArray(new String[0]), null);
        if (r != 0) { out.append("Unable to restore package ").append(String.join(" ", pkgs)).append('\n'); break; }
        if (Looper.myLooper() != Looper.getMainLooper()) {
          try { done.await(60, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        synchronized (log) { out.append(log); }
        out.append("done\n");
        s.endRestoreSession();
        break;
      }
      case "init":
        initializeTransportsForUser(0, a.subList(2, a.size()).toArray(new String[0]), null);
        waitService();
        break;
      default:
        err.append("Unknown command: ").append(op).append('\n');
    }
    return out.toString();
  }
  private void waitService() { runOnService(() -> {}); }
  static String result(int status) {
    switch (status) {
      case BackupManager.SUCCESS: return "Success";
      case BackupManager.ERROR_BACKUP_NOT_ALLOWED: return "Backup is not allowed";
      case BackupManager.ERROR_PACKAGE_NOT_FOUND: return "Package not found";
      case BackupManager.ERROR_TRANSPORT_ABORTED: return "Transport error";
      case BackupManager.ERROR_TRANSPORT_PACKAGE_REJECTED: return "Transport rejected package because it wasn't able to process it at the time";
      case BackupManager.ERROR_AGENT_FAILURE: return "Agent error";
      case BackupManager.ERROR_TRANSPORT_QUOTA_EXCEEDED: return "Size quota exceeded";
      case BackupManager.ERROR_BACKUP_CANCELLED: return "Backup cancelled";
      default: return "Unknown error";
    }
  }
}
