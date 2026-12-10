package android.net;

import android.os.Parcel;
import android.os.Parcelable;

/** (deprecated) The state of a network of one type: the page's connection, or a type it is not using. */
public class NetworkInfo implements Parcelable {
  public enum State { CONNECTING, CONNECTED, SUSPENDED, DISCONNECTING, DISCONNECTED, UNKNOWN }
  public enum DetailedState {
    IDLE, SCANNING, CONNECTING, AUTHENTICATING, OBTAINING_IPADDR, CONNECTED, SUSPENDED, DISCONNECTING, DISCONNECTED, FAILED, BLOCKED,
    VERIFYING_POOR_LINK, CAPTIVE_PORTAL_CHECK
  }
  private int mNetworkType, mSubtype;
  private String mTypeName, mSubtypeName, mReason, mExtraInfo;
  private State mState = State.UNKNOWN;
  private DetailedState mDetailedState = DetailedState.IDLE;
  private boolean mIsFailover, mIsAvailable, mIsRoaming;
  /** (API 1-2) a network of the type, with the type's name and no subtype */
  @Deprecated public NetworkInfo(int type) { this(type, 0, ConnectivityManager.getNetworkTypeName(type), ""); }
  @Deprecated public NetworkInfo(int type, int subtype, String typeName, String subtypeName) {
    if (!ConnectivityManager.isNetworkTypeValid(type) && type != ConnectivityManager.TYPE_NONE) throw new IllegalArgumentException("Invalid network type: " + type);
    mNetworkType = type; mSubtype = subtype; mTypeName = typeName; mSubtypeName = subtypeName;
  }
  @Deprecated public int getType() { return mNetworkType; }
  @Deprecated public int getSubtype() { return mSubtype; }
  @Deprecated public String getTypeName() { return mTypeName; }
  @Deprecated public String getSubtypeName() { return mSubtypeName; }
  @Deprecated public boolean isConnectedOrConnecting() { return mState == State.CONNECTED || mState == State.CONNECTING; }
  @Deprecated public boolean isConnected() { return mState == State.CONNECTED; }
  @Deprecated public boolean isAvailable() { return mIsAvailable; }
  @Deprecated public boolean isFailover() { return mIsFailover; }
  @Deprecated public boolean isRoaming() { return mIsRoaming; }
  @Deprecated public State getState() { return mState; }
  @Deprecated public DetailedState getDetailedState() { return mDetailedState; }
  /** the detailed state, and the coarse state it belongs to */
  @Deprecated public void setDetailedState(DetailedState detailedState, String reason, String extraInfo) {
    mDetailedState = detailedState;
    switch (detailedState) {
      case IDLE: case DISCONNECTED: case FAILED: case BLOCKED: mState = State.DISCONNECTED; break;
      case SCANNING: case CONNECTING: case AUTHENTICATING: case OBTAINING_IPADDR: case VERIFYING_POOR_LINK: case CAPTIVE_PORTAL_CHECK: mState = State.CONNECTING; break;
      case CONNECTED: mState = State.CONNECTED; break;
      case SUSPENDED: mState = State.SUSPENDED; break;
      case DISCONNECTING: mState = State.DISCONNECTING; break;
      default: mState = State.UNKNOWN; break;
    }
    mReason = reason;
    mExtraInfo = extraInfo;
  }
  void setAvailable(boolean available) { mIsAvailable = available; }
  void setRoaming(boolean roaming) { mIsRoaming = roaming; }
  @Deprecated public String getReason() { return mReason; }
  @Deprecated public String getExtraInfo() { return mExtraInfo; }
  @Override public String toString() {
    return "[type: " + getTypeName() + "[" + getSubtypeName() + "], state: " + mState + "/" + mDetailedState + ", reason: "
        + (mReason == null ? "(unspecified)" : mReason) + ", extra: " + (mExtraInfo == null ? "(none)" : mExtraInfo) + ", failover: " + mIsFailover
        + ", available: " + mIsAvailable + ", roaming: " + mIsRoaming + "]";
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeInt(mNetworkType); dest.writeInt(mSubtype); dest.writeString(mTypeName); dest.writeString(mSubtypeName);
    dest.writeString(mState.name()); dest.writeString(mDetailedState.name()); dest.writeInt(mIsFailover ? 1 : 0);
    dest.writeInt(mIsAvailable ? 1 : 0); dest.writeInt(mIsRoaming ? 1 : 0); dest.writeString(mReason); dest.writeString(mExtraInfo);
  }
  public static final Parcelable.Creator<NetworkInfo> CREATOR = new Parcelable.Creator<NetworkInfo>() {
    @Override public NetworkInfo createFromParcel(Parcel in) {
      NetworkInfo n = new NetworkInfo(in.readInt(), in.readInt(), in.readString(), in.readString());
      n.mState = State.valueOf(in.readString()); n.mDetailedState = DetailedState.valueOf(in.readString()); n.mIsFailover = in.readInt() != 0;
      n.mIsAvailable = in.readInt() != 0; n.mIsRoaming = in.readInt() != 0; n.mReason = in.readString(); n.mExtraInfo = in.readString();
      return n;
    }
    @Override public NetworkInfo[] newArray(int size) { return new NetworkInfo[size]; }
  };
}
