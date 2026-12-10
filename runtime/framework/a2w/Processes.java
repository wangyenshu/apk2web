package a2w;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.app.ApplicationStartInfo;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The process's history as ActivityManagerService keeps it (AppExitInfoTracker, AppStartInfoTracker): each page load
 * is a process with a pid of its own. The running process's record (start, last time seen, the state summary, and how
 * it ended when it ends itself) is kept in the page's storage; the next load turns it into an ApplicationExitInfo
 * (a page that was closed or reloaded: REASON_USER_REQUESTED). Each load's ApplicationStartInfo records its timestamps
 * (bind application, Application.onCreate, first frame, fully drawn) and tells its completion listeners.
 */
public final class Processes {
  private Processes() {}
  private static final String TAG = "ActivityManager";
  private static final String SESSION = "a2w.process", EXITS = "a2w.process.exits", STARTS = "a2w.process.starts", PIDS = "a2w.process.pid";
  private static final int MAX_RECORDS = 16;
  private static int sPid;
  private static JSONObject sSession;
  private static ApplicationStartInfo sStart;
  private static final ArrayList<Object[]> sListeners = new ArrayList<>();   // {Executor, Consumer}
  private static boolean sStartComplete;

  /** this process's pid: a new one each page load */
  public static int pid() {
    if (sPid == 0) {
      int last = 4241;
      try { String s = Host.prefsLoad(PIDS); if (s != null && !s.isEmpty()) last = Integer.parseInt(s.trim()); } catch (RuntimeException e) { /* first */ }
      sPid = last >= 32767 ? 4242 : last + 1;
      try { Host.prefsSave(PIDS, String.valueOf(sPid)); } catch (RuntimeException e) { /* not kept */ }
    }
    return sPid;
  }

  private static JSONArray load(String name) {
    try {
      String s = Host.prefsLoad(name);
      return s == null || s.isEmpty() ? new JSONArray() : new JSONArray(s);
    } catch (Exception e) {
      return new JSONArray();
    }
  }

  private static void save(String name, JSONArray a) {
    try { Host.prefsSave(name, a.toString()); } catch (RuntimeException e) { /* not kept */ }
  }

  /** the previous process's end becomes an exit record; this one starts (before Application.onCreate) */
  public static void started(Context app) {
    try {
      String prev = Host.prefsLoad(SESSION);
      if (prev != null && !prev.isEmpty()) {
        JSONObject p = new JSONObject(prev);
        JSONObject exit = new JSONObject();
        exit.put("pid", p.optInt("pid"));
        exit.put("reason", p.optInt("reason", ApplicationExitInfo.REASON_USER_REQUESTED));
        exit.put("status", p.optInt("status", 0));
        exit.put("description", p.optString("description", "page closed or reloaded"));
        exit.put("timestamp", p.optLong("alive", p.optLong("start")));
        exit.put("importance", p.optInt("importance", ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED));
        exit.put("pss", p.optLong("pss"));
        exit.put("rss", p.optLong("rss"));
        if (p.has("state")) exit.put("state", p.getString("state"));
        if (p.has("trace")) exit.put("trace", p.getString("trace"));
        prepend(EXITS, exit);
      }
      sSession = new JSONObject();
      sSession.put("pid", pid());
      sSession.put("start", System.currentTimeMillis());
      sSession.put("alive", System.currentTimeMillis());
      saveSession();
    } catch (Exception e) {
      Log.w(TAG, "process records: " + e);
    }
    // this start (a cold start from the launcher)
    ApplicationStartInfo s = new ApplicationStartInfo();
    s.setPid(pid());
    s.setRealUid(android.os.Process.myUid());
    s.setPackageUid(android.os.Process.myUid());
    s.setDefiningUid(android.os.Process.myUid());
    s.setPackageName(app.getPackageName());
    s.setProcessName(app.getApplicationInfo().processName != null ? app.getApplicationInfo().processName : app.getPackageName());
    s.setReason(ApplicationStartInfo.START_REASON_LAUNCHER);
    s.setStartType(ApplicationStartInfo.START_TYPE_COLD);
    s.setLaunchMode(ApplicationStartInfo.LAUNCH_MODE_STANDARD);
    s.setStartupState(ApplicationStartInfo.STARTUP_STATE_STARTED);
    s.addStartupTimestamp(ApplicationStartInfo.START_TIMESTAMP_LAUNCH, 0);
    s.addStartupTimestamp(ApplicationStartInfo.START_TIMESTAMP_FORK, 0);
    s.addStartupTimestamp(ApplicationStartInfo.START_TIMESTAMP_BIND_APPLICATION, SystemClock.elapsedRealtimeNanos());
    sStart = s;
  }

  private static void prepend(String name, JSONObject o) throws Exception {
    JSONArray a = load(name), out = new JSONArray();
    out.put(o);
    for (int i = 0; i < a.length() && out.length() < MAX_RECORDS; i++) out.put(a.get(i));
    save(name, out);
  }

  private static void saveSession() {
    if (sSession == null) return;
    try { Host.prefsSave(SESSION, sSession.toString()); } catch (RuntimeException e) { /* not kept */ }
  }

  /** the process is still there (lifecycle and visibility changes refresh the time an exit record gets) */
  public static void alive() {
    if (sSession == null) return;
    try {
      sSession.put("alive", System.currentTimeMillis());
      ActivityManager.RunningAppProcessInfo p = new ActivityManager.RunningAppProcessInfo();
      ActivityManager.getMyMemoryState(p);
      sSession.put("importance", p.importance);
      Runtime rt = Runtime.getRuntime();
      long used = rt.totalMemory() - rt.freeMemory();
      sSession.put("pss", Math.max(0, used / 1024));
      sSession.put("rss", Math.max(0, rt.totalMemory() / 1024));
    } catch (Exception e) {
      // keep the previous
    }
    saveSession();
  }

  /** how this process ends, when it ends itself (System.exit, Process.killProcess, its last activity finished) */
  public static void exiting(int reason, int status, String description) {
    if (sSession == null) return;
    try {
      sSession.put("reason", reason);
      sSession.put("status", status);
      sSession.put("description", description);
    } catch (Exception e) {
      // not kept
    }
    alive();
  }

  public static void setStateSummary(byte[] state) {
    if (sSession == null) return;
    try {
      if (state == null) sSession.remove("state");
      else sSession.put("state", android.util.Base64.encodeToString(state, android.util.Base64.NO_WRAP));
    } catch (Exception e) {
      // not kept
    }
    saveSession();
  }

  /** the app reports itself not responding: the exit reason is ANR and the app ends */
  public static void appNotResponding(String message) {
    try {
      if (sSession != null) sSession.put("trace", android.util.Base64.encodeToString(
          ("----- pid " + pid() + " -----\nCmd line: " + ActivityThread.baseContext().getPackageName() + "\n\"main\" " + message + "\n")
              .getBytes(java.nio.charset.StandardCharsets.UTF_8), android.util.Base64.NO_WRAP));
    } catch (Exception e) {
      // not kept
    }
    exiting(ApplicationExitInfo.REASON_ANR, 0, "user request after error: " + message);
    Log.e(TAG, "ANR in " + ActivityThread.baseContext().getPackageName() + ": " + message);
    Host.exitApp();
  }

  /** the app's data goes (files, databases, caches, preferences), then the app ends */
  public static boolean clearUserData(Context c) {
    try {
      deleteContents(new java.io.File(c.getApplicationInfo().dataDir));
      exiting(ApplicationExitInfo.REASON_USER_REQUESTED, 0, "clear data");
      Host.exitApp();
      return true;
    } catch (RuntimeException e) {
      Log.w(TAG, "clearApplicationUserData: " + e);
      return false;
    }
  }

  private static void deleteContents(java.io.File dir) {
    java.io.File[] files = dir.listFiles();
    if (files == null) return;
    for (java.io.File f : files) {
      if (f.isDirectory()) deleteContents(f);
      f.delete();
    }
  }

  /** the exits of the app's earlier processes, newest first (pid 0: all; maxNum 0: all) */
  public static List<ApplicationExitInfo> exits(String packageName, int pid, int maxNum) {
    Context c = ActivityThread.baseContext();
    ArrayList<ApplicationExitInfo> out = new ArrayList<>();
    if (packageName != null && !packageName.equals(c.getPackageName())) return out;
    JSONArray a = load(EXITS);
    for (int i = 0; i < a.length() && (maxNum == 0 || out.size() < maxNum); i++) {
      JSONObject o = a.optJSONObject(i);
      if (o == null || pid > 0 && o.optInt("pid") != pid) continue;
      ApplicationExitInfo e = new ApplicationExitInfo();
      e.setPid(o.optInt("pid"));
      e.setRealUid(android.os.Process.myUid());
      e.setPackageUid(android.os.Process.myUid());
      e.setDefiningUid(android.os.Process.myUid());
      e.setProcessName(c.getApplicationInfo().processName != null ? c.getApplicationInfo().processName : c.getPackageName());
      e.setPackageName(c.getPackageName());
      e.setPackageList(new String[] {c.getPackageName()});
      e.setReason(o.optInt("reason"));
      e.setStatus(o.optInt("status"));
      e.setImportance(o.optInt("importance"));
      e.setPss(o.optLong("pss"));
      e.setRss(o.optLong("rss"));
      e.setTimestamp(o.optLong("timestamp"));
      e.setDescription(o.optString("description", null));
      if (o.has("state")) e.setProcessStateSummary(android.util.Base64.decode(o.optString("state"), android.util.Base64.NO_WRAP));
      if (o.has("trace")) e.setTrace(android.util.Base64.decode(o.optString("trace"), android.util.Base64.NO_WRAP));
      out.add(e);
    }
    return out;
  }

  /** this process's start (newest first; earlier loads' starts are not kept) */
  public static List<ApplicationStartInfo> starts(int maxNum) {
    ArrayList<ApplicationStartInfo> out = new ArrayList<>();
    if (sStart != null && maxNum != 0 || sStart != null && maxNum == 0) out.add(new ApplicationStartInfo(sStart));
    return out;
  }

  public static void applicationCreated() {
    if (sStart != null) sStart.addStartupTimestamp(ApplicationStartInfo.START_TIMESTAMP_APPLICATION_ONCREATE, SystemClock.elapsedRealtimeNanos());
  }

  /** the first frame of the first activity: the start is complete, and its listeners hear of it */
  public static void firstFrame() {
    if (sStart == null || sStartComplete) return;
    sStartComplete = true;
    long now = SystemClock.elapsedRealtimeNanos();
    sStart.addStartupTimestamp(ApplicationStartInfo.START_TIMESTAMP_INITIAL_RENDERTHREAD_FRAME, now);
    sStart.addStartupTimestamp(ApplicationStartInfo.START_TIMESTAMP_FIRST_FRAME, now);
    sStart.addStartupTimestamp(ApplicationStartInfo.START_TIMESTAMP_SURFACEFLINGER_COMPOSITION_COMPLETE, now);
    sStart.setStartupState(ApplicationStartInfo.STARTUP_STATE_FIRST_FRAME_DRAWN);
    ArrayList<Object[]> l;
    synchronized (sListeners) { l = new ArrayList<>(sListeners); }
    for (Object[] o : l) notifyListener(o);
    alive();
  }

  @SuppressWarnings("unchecked")
  private static void notifyListener(Object[] o) {
    final ApplicationStartInfo info = new ApplicationStartInfo(sStart);
    ((Executor) o[0]).execute(() -> ((Consumer<ApplicationStartInfo>) o[1]).accept(info));
  }

  public static void fullyDrawn() {
    if (sStart != null && !sStart.getStartupTimestamps().containsKey(ApplicationStartInfo.START_TIMESTAMP_FULLY_DRAWN)) {
      sStart.addStartupTimestamp(ApplicationStartInfo.START_TIMESTAMP_FULLY_DRAWN, SystemClock.elapsedRealtimeNanos());
    }
  }

  public static void addStartTimestamp(int key, long timestampNs) {
    if (sStart != null) sStart.addStartupTimestamp(key, timestampNs);
  }

  /** a listener added after the start completed hears at once, as AppStartInfoTracker does */
  public static void addStartListener(Executor executor, Consumer<ApplicationStartInfo> listener) {
    Object[] o = {executor, listener};
    synchronized (sListeners) { sListeners.add(o); }
    if (sStartComplete) notifyListener(o);
  }

  public static void removeStartListener(Consumer<ApplicationStartInfo> listener) {
    synchronized (sListeners) { sListeners.removeIf(o -> o[1] == listener); }
  }
}
