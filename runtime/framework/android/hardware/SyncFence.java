// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.hardware;

/**
 * A synchronization primitive for buffers (AOSP's SyncFence). The page has no buffer fences: work is finished when a
 * call returns, so the fences here are empty ones (not valid, never signalled), as for a producer with nothing to
 * wait on. They cross parcels as the platform's empty fences do.
 */
public final class SyncFence implements java.lang.AutoCloseable, android.os.Parcelable {
  public static final long SIGNAL_TIME_INVALID = -1L;
  public static final long SIGNAL_TIME_PENDING = 9223372036854775807L;
  private final Object mLock = new Object();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SyncFence(a2w.Hidden hidden) { }
  public SyncFence(android.hardware.SyncFence other) { this((a2w.Hidden) null); }
  /** (hidden) an empty fence */
  public static SyncFence createEmpty() { return new SyncFence((a2w.Hidden) null); }

  public boolean isValid() { return false; }
  public boolean await(java.time.Duration timeout) {
    if (timeout == null) throw new NullPointerException();
    return false;
  }
  public boolean awaitForever() { return false; }
  public long getSignalTime() { return SIGNAL_TIME_INVALID; }
  public void close() { }
  public int describeContents() { return CONTENTS_FILE_DESCRIPTOR; }
  public void writeToParcel(android.os.Parcel out, int flags) { out.writeBoolean(false); }
  /** (hidden) the lock the platform's fence keeps */
  public Object getLock() { return mLock; }

  public static final android.os.Parcelable.Creator<android.hardware.SyncFence> CREATOR = new android.os.Parcelable.Creator<SyncFence>() {
    @Override public SyncFence createFromParcel(android.os.Parcel in) { in.readBoolean(); return createEmpty(); }
    @Override public SyncFence[] newArray(int size) { return new SyncFence[size]; }
  };
}
