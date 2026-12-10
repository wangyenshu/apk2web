package a2w;

import android.media.metrics.EditingEndedEvent;
import android.media.metrics.IMediaMetricsManager;
import android.media.metrics.NetworkEvent;
import android.media.metrics.PlaybackErrorEvent;
import android.media.metrics.PlaybackMetrics;
import android.media.metrics.PlaybackStateEvent;
import android.media.metrics.TrackChangeEvent;
import android.os.PersistableBundle;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * (not API) The media metrics service (AOSP's MediaMetricsManagerService): session ids as AOSP makes them (12 random
 * bytes, URL-safe Base64 without padding), and the reports kept by session (the last 1,000) where the platform sends
 * them to statsd; a released session's reports go with it.
 */
public final class MediaMetricsService extends IMediaMetricsManager.Stub {
  private static MediaMetricsService sInstance;
  public static synchronized MediaMetricsService get() {
    if (sInstance == null) sInstance = new MediaMetricsService();
    return sInstance;
  }
  private MediaMetricsService() {}

  private final SecureRandom mRandom = new SecureRandom();
  private final LinkedHashMap<String, List<Object>> mReports = new LinkedHashMap<>();
  private int mCount;

  private synchronized String newId() {
    byte[] b = new byte[12];
    mRandom.nextBytes(b);
    String id = android.util.Base64.encodeToString(b, android.util.Base64.NO_PADDING | android.util.Base64.NO_WRAP | android.util.Base64.URL_SAFE);
    mReports.put(id, new ArrayList<>());
    return id;
  }
  private synchronized void report(String sessionId, Object what) {
    List<Object> l = mReports.computeIfAbsent(sessionId, k -> new ArrayList<>());
    l.add(what);
    if (++mCount > 1000) {
      for (List<Object> r : mReports.values()) if (!r.isEmpty()) { r.remove(0); mCount--; break; }
    }
  }
  /** (runtime) the reports of a session, oldest first */
  public synchronized List<Object> reports(String sessionId) {
    List<Object> l = mReports.get(sessionId);
    return l == null ? new ArrayList<>() : new ArrayList<>(l);
  }

  @Override public String getPlaybackSessionId(int userId) { return newId(); }
  @Override public String getRecordingSessionId(int userId) { return newId(); }
  @Override public String getTranscodingSessionId(int userId) { return newId(); }
  @Override public String getEditingSessionId(int userId) { return newId(); }
  @Override public String getBundleSessionId(int userId) { return newId(); }
  @Override public void reportPlaybackMetrics(String sessionId, PlaybackMetrics metrics, int userId) { report(sessionId, metrics); }
  @Override public void reportNetworkEvent(String sessionId, NetworkEvent event, int userId) { report(sessionId, event); }
  @Override public void reportPlaybackErrorEvent(String sessionId, PlaybackErrorEvent event, int userId) { report(sessionId, event); }
  @Override public void reportPlaybackStateEvent(String sessionId, PlaybackStateEvent event, int userId) { report(sessionId, event); }
  @Override public void reportTrackChangeEvent(String sessionId, TrackChangeEvent event, int userId) { report(sessionId, event); }
  @Override public void reportEditingEndedEvent(String sessionId, EditingEndedEvent event, int userId) { report(sessionId, event); }
  @Override public void reportBundleMetrics(String sessionId, PersistableBundle metrics, int userId) { report(sessionId, metrics); }
  @Override public synchronized void releaseSessionId(String sessionId, int userId) {
    List<Object> l = mReports.remove(sessionId);
    if (l != null) mCount -= l.size();
  }
}
