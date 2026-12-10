package android.app.usage;

import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.TrafficStats;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * android.app.usage.NetworkStatsManager: the page's own traffic since it was opened (what TrafficStats counts: bytes
 * and responses received), on the active network's type; nothing for other apps' uids, other tags or the foreground
 * state alone. Usage callbacks are polled and fire each time the threshold (at least 2 MiB) is crossed again.
 */
public class NetworkStatsManager {
  private static final long MIN_THRESHOLD = 2 * 1024 * 1024;
  private final ArrayList<Watch> watches = new ArrayList<>();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public NetworkStatsManager(a2w.Hidden hidden) { }

  private static int activeType() {
    ConnectivityManager cm = new ConnectivityManager();
    NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
    return nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? ConnectivityManager.TYPE_MOBILE : ConnectivityManager.TYPE_WIFI;
  }

  private static long rx() { return Math.max(0, TrafficStats.getUidRxBytes(android.os.Process.myUid())); }

  /** the page's traffic as one bucket over [start, end), or null when there is none of that network type then */
  private static NetworkStats.Bucket traffic(int networkType, long start, long end, int uid) {
    long opened = System.currentTimeMillis() - SystemClock.elapsedRealtime();
    if (networkType != activeType() || end <= opened || start > System.currentTimeMillis()) return null;
    NetworkStats.Bucket b = new NetworkStats.Bucket();
    b.uid = uid;
    b.start = start;
    b.end = end;
    b.rxBytes = rx();
    b.rxPackets = Math.max(0, TrafficStats.getUidRxPackets(android.os.Process.myUid()));
    return b;
  }

  private static NetworkStats.Bucket orEmpty(NetworkStats.Bucket b, long start, long end) {
    if (b != null) return b;
    NetworkStats.Bucket z = new NetworkStats.Bucket();
    z.start = start;
    z.end = end;
    return z;
  }

  private static NetworkStats of(NetworkStats.Bucket b) {
    List<NetworkStats.Bucket> l = b == null || b.rxBytes == 0 ? Collections.<NetworkStats.Bucket>emptyList() : Collections.singletonList(b);
    return new NetworkStats(new ArrayList<>(l));
  }

  public NetworkStats.Bucket querySummaryForDevice(int networkType, String subscriberId, long startTime, long endTime) {
    return orEmpty(traffic(networkType, startTime, endTime, NetworkStats.Bucket.UID_ALL), startTime, endTime);
  }

  public NetworkStats.Bucket querySummaryForUser(int networkType, String subscriberId, long startTime, long endTime) {
    return orEmpty(traffic(networkType, startTime, endTime, NetworkStats.Bucket.UID_ALL), startTime, endTime);
  }

  public NetworkStats querySummary(int networkType, String subscriberId, long startTime, long endTime) {
    return of(traffic(networkType, startTime, endTime, android.os.Process.myUid()));
  }

  public NetworkStats queryDetails(int networkType, String subscriberId, long startTime, long endTime) {
    return of(traffic(networkType, startTime, endTime, android.os.Process.myUid()));
  }

  public NetworkStats queryDetailsForUid(int networkType, String subscriberId, long startTime, long endTime, int uid) {
    return queryDetailsForUidTagState(networkType, subscriberId, startTime, endTime, uid, NetworkStats.Bucket.TAG_NONE, NetworkStats.Bucket.STATE_ALL);
  }

  public NetworkStats queryDetailsForUidTag(int networkType, String subscriberId, long startTime, long endTime, int uid, int tag) {
    return queryDetailsForUidTagState(networkType, subscriberId, startTime, endTime, uid, tag, NetworkStats.Bucket.STATE_ALL);
  }

  public NetworkStats queryDetailsForUidTagState(int networkType, String subscriberId, long startTime, long endTime, int uid, int tag, int state) {
    if (uid != android.os.Process.myUid() || tag != NetworkStats.Bucket.TAG_NONE || state == NetworkStats.Bucket.STATE_FOREGROUND) return of(null);
    NetworkStats.Bucket b = traffic(networkType, startTime, endTime, uid);
    if (b != null) b.state = state;
    return of(b);
  }

  private final class Watch implements Runnable {
    final int networkType;
    final String subscriberId;
    final long threshold;
    final UsageCallback callback;
    final Handler handler;
    long base = rx();
    Watch(int networkType, String subscriberId, long threshold, UsageCallback callback, Handler handler) {
      this.networkType = networkType;
      this.subscriberId = subscriberId;
      this.threshold = Math.max(threshold, MIN_THRESHOLD);
      this.callback = callback;
      this.handler = handler;
    }
    @Override public void run() {
      synchronized (watches) { if (!watches.contains(this)) return; }
      long now = rx();
      if (networkType == activeType() && now - base >= threshold) {
        base = now;
        callback.onThresholdReached(networkType, subscriberId);
      }
      handler.postDelayed(this, 2000);
    }
  }

  public void registerUsageCallback(int networkType, String subscriberId, long thresholdBytes, UsageCallback callback) {
    registerUsageCallback(networkType, subscriberId, thresholdBytes, callback, null);
  }

  public void registerUsageCallback(int networkType, String subscriberId, long thresholdBytes, UsageCallback callback, Handler handler) {
    if (callback == null) throw new NullPointerException("UsageCallback cannot be null");
    Looper looper = handler != null ? handler.getLooper() : Looper.myLooper() != null ? Looper.myLooper() : Looper.getMainLooper();
    Watch w = new Watch(networkType, subscriberId, thresholdBytes, callback, new Handler(looper));
    synchronized (watches) { watches.add(w); }
    w.handler.postDelayed(w, 2000);
  }

  public void unregisterUsageCallback(UsageCallback callback) {
    if (callback == null) throw new IllegalArgumentException("UsageCallback cannot be null");
    synchronized (watches) { watches.removeIf(w -> w.callback == callback); }
  }

  public static abstract class UsageCallback {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public UsageCallback(a2w.Hidden hidden) { }
    public UsageCallback() { this((a2w.Hidden) null); }
    public abstract void onThresholdReached(int networkType, String subscriberId);
  }
}
