// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/java/android/media/metrics/IMediaMetricsManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.media.metrics;

import android.media.metrics.EditingEndedEvent;
import android.media.metrics.NetworkEvent;
import android.media.metrics.PlaybackErrorEvent;
import android.media.metrics.PlaybackMetrics;
import android.media.metrics.PlaybackStateEvent;
import android.media.metrics.TrackChangeEvent;
import android.os.IBinder;
import android.os.PersistableBundle;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IMediaMetricsManager extends android.os.IInterface {
  void reportPlaybackMetrics(String sessionId, PlaybackMetrics metrics, int userId) throws RemoteException;
  String getPlaybackSessionId(int userId) throws RemoteException;
  String getRecordingSessionId(int userId) throws RemoteException;
  void reportNetworkEvent(String sessionId, NetworkEvent event, int userId) throws RemoteException;
  void reportPlaybackErrorEvent(String sessionId, PlaybackErrorEvent event, int userId) throws RemoteException;
  void reportPlaybackStateEvent(String sessionId, PlaybackStateEvent event, int userId) throws RemoteException;
  void reportTrackChangeEvent(String sessionId, TrackChangeEvent event, int userId) throws RemoteException;
  void reportEditingEndedEvent(String sessionId, EditingEndedEvent event, int userId) throws RemoteException;
  String getTranscodingSessionId(int userId) throws RemoteException;
  String getEditingSessionId(int userId) throws RemoteException;
  String getBundleSessionId(int userId) throws RemoteException;
  void reportBundleMetrics(String sessionId, PersistableBundle metrics, int userId) throws RemoteException;
  void releaseSessionId(String sessionId, int userId) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IMediaMetricsManager {
    public static final String DESCRIPTOR = "android.media.metrics.IMediaMetricsManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IMediaMetricsManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IMediaMetricsManager ? (IMediaMetricsManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
