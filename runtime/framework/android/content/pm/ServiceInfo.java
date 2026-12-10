package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** A &lt;service&gt; of the manifest. */
public class ServiceInfo extends ComponentInfo implements Parcelable {
  public static final int FLAG_ALLOW_SHARED_ISOLATED_PROCESS = 16;
  public static final int FLAG_EXTERNAL_SERVICE = 4;
  public static final int FLAG_ISOLATED_PROCESS = 2;
  public static final int FLAG_SINGLE_USER = 1073741824;
  public static final int FLAG_STOP_WITH_TASK = 1;
  public static final int FLAG_USE_APP_ZYGOTE = 8;
  public static final int FOREGROUND_SERVICE_TYPE_CAMERA = 64;
  public static final int FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE = 16;
  public static final int FOREGROUND_SERVICE_TYPE_DATA_SYNC = 1;
  public static final int FOREGROUND_SERVICE_TYPE_HEALTH = 256;
  public static final int FOREGROUND_SERVICE_TYPE_LOCATION = 8;
  public static final int FOREGROUND_SERVICE_TYPE_MANIFEST = -1;
  public static final int FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK = 2;
  public static final int FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING = 8192;
  public static final int FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION = 32;
  public static final int FOREGROUND_SERVICE_TYPE_MICROPHONE = 128;
  public static final int FOREGROUND_SERVICE_TYPE_NONE = 0;
  public static final int FOREGROUND_SERVICE_TYPE_PHONE_CALL = 4;
  public static final int FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING = 512;
  public static final int FOREGROUND_SERVICE_TYPE_SHORT_SERVICE = 2048;
  public static final int FOREGROUND_SERVICE_TYPE_SPECIAL_USE = 1073741824;
  public static final int FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED = 1024;
  public String permission;
  public int flags;
  int mForegroundServiceType;
  public ServiceInfo() {}
  public ServiceInfo(ServiceInfo orig) {
    super(orig);
    permission = orig.permission;
    flags = orig.flags;
    mForegroundServiceType = orig.mForegroundServiceType;
  }
  private ServiceInfo(Parcel source) {
    super(source);
    permission = source.readString();
    flags = source.readInt();
    mForegroundServiceType = source.readInt();
  }
  public int getForegroundServiceType() { return mForegroundServiceType; }
  public void dump(android.util.Printer pw, String prefix) {
    dumpFront(pw, prefix);
    pw.println(prefix + "permission=" + permission);
    pw.println(prefix + "flags=0x" + Integer.toHexString(flags));
    dumpBack(pw, prefix);
  }
  @Override public String toString() { return "ServiceInfo{" + Integer.toHexString(System.identityHashCode(this)) + " " + name + "}"; }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int parcelableFlags) {
    super.writeToParcel(dest, parcelableFlags);
    dest.writeString(permission);
    dest.writeInt(flags);
    dest.writeInt(mForegroundServiceType);
  }
  public static final Parcelable.Creator<ServiceInfo> CREATOR = new Parcelable.Creator<ServiceInfo>() {
    @Override public ServiceInfo createFromParcel(Parcel source) { return new ServiceInfo(source); }
    @Override public ServiceInfo[] newArray(int size) { return new ServiceInfo[size]; }
  };
}
