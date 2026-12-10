// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.os;

public final class PowerMonitor implements Parcelable {
  public static final int POWER_MONITOR_TYPE_CONSUMER = 0;
  public static final int POWER_MONITOR_TYPE_MEASUREMENT = 1;
  /** (hidden API) the monitor's index in the system's list */
  public final int index;
  private final int mType;
  private final String mName;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PowerMonitor(a2w.Hidden hidden) { this(0, POWER_MONITOR_TYPE_CONSUMER, ""); }
  /** (hidden API) */
  public PowerMonitor(int index, int type, String name) { this.index = index; mType = type; mName = name; }
  public int getType() { return mType; }
  public String getName() { return mName; }
  @Override public String toString() { return mName + " (" + (mType == POWER_MONITOR_TYPE_CONSUMER ? "CONSUMER" : "MEASUREMENT") + ")"; }
  public int describeContents() { return 0; }
  public void writeToParcel(Parcel dest, int flags) { dest.writeInt(index); dest.writeInt(mType); dest.writeString(mName); }
  public static final Parcelable.Creator<PowerMonitor> CREATOR = new Parcelable.Creator<PowerMonitor>() {
    public PowerMonitor createFromParcel(Parcel in) { return new PowerMonitor(in.readInt(), in.readInt(), in.readString()); }
    public PowerMonitor[] newArray(int size) { return new PowerMonitor[size]; }
  };
}
