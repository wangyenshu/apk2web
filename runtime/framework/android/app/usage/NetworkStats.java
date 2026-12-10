package android.app.usage;

import java.util.ArrayList;
import java.util.List;

/** android.app.usage.NetworkStats: buckets read in order, as NetworkStatsManager made them */
public final class NetworkStats implements AutoCloseable {
  private final List<Bucket> buckets;
  private int index;
  private boolean closed;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public NetworkStats(a2w.Hidden hidden) { this(new ArrayList<Bucket>()); }

  NetworkStats(List<Bucket> buckets) { this.buckets = buckets; }

  public boolean getNextBucket(Bucket bucketOut) {
    if (closed || index >= buckets.size()) return false;
    bucketOut.copyFrom(buckets.get(index++));
    return true;
  }

  public boolean hasNextBucket() { return !closed && index < buckets.size(); }

  @Override public void close() { closed = true; }

  @Override protected void finalize() throws Throwable {
    close();
    super.finalize();
  }

  /** traffic of one uid, tag and state over a time interval */
  public static class Bucket {
    public static final int DEFAULT_NETWORK_ALL = -1, DEFAULT_NETWORK_NO = 1, DEFAULT_NETWORK_YES = 2;
    public static final int METERED_ALL = -1, METERED_NO = 1, METERED_YES = 2;
    public static final int ROAMING_ALL = -1, ROAMING_NO = 1, ROAMING_YES = 2;
    public static final int STATE_ALL = -1, STATE_DEFAULT = 1, STATE_FOREGROUND = 2;
    public static final int TAG_NONE = 0;
    public static final int UID_ALL = -1, UID_REMOVED = -4, UID_TETHERING = -5;

    int uid = UID_ALL, tag = TAG_NONE, state = STATE_ALL, metered = METERED_ALL, roaming = ROAMING_ALL, defaultNetwork = DEFAULT_NETWORK_ALL;
    long start, end, rxBytes, rxPackets, txBytes, txPackets;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Bucket(a2w.Hidden hidden) { }

    public Bucket() { }

    void copyFrom(Bucket o) {
      uid = o.uid; tag = o.tag; state = o.state; metered = o.metered; roaming = o.roaming; defaultNetwork = o.defaultNetwork;
      start = o.start; end = o.end; rxBytes = o.rxBytes; rxPackets = o.rxPackets; txBytes = o.txBytes; txPackets = o.txPackets;
    }

    public int getUid() { return uid; }
    public int getTag() { return tag; }
    public int getState() { return state; }
    public int getMetered() { return metered; }
    public int getRoaming() { return roaming; }
    public int getDefaultNetworkStatus() { return defaultNetwork; }
    public long getStartTimeStamp() { return start; }
    public long getEndTimeStamp() { return end; }
    public long getRxBytes() { return rxBytes; }
    public long getRxPackets() { return rxPackets; }
    public long getTxBytes() { return txBytes; }
    public long getTxPackets() { return txPackets; }
  }
}
