package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;
import android.os.PatternMatcher;

/** A &lt;provider&gt; of the manifest. */
public final class ProviderInfo extends ComponentInfo implements Parcelable {
  public static final int FLAG_SINGLE_USER = 1073741824;
  public String authority, readPermission, writePermission;
  public boolean grantUriPermissions, forceUriPermissions, multiprocess, isSyncable;
  public PatternMatcher[] uriPermissionPatterns;
  public PathPermission[] pathPermissions;
  public int initOrder, flags;
  public ProviderInfo() { exported = true; }
  public ProviderInfo(ProviderInfo orig) {
    super(orig);
    authority = orig.authority; readPermission = orig.readPermission; writePermission = orig.writePermission;
    grantUriPermissions = orig.grantUriPermissions; forceUriPermissions = orig.forceUriPermissions; uriPermissionPatterns = orig.uriPermissionPatterns;
    pathPermissions = orig.pathPermissions; multiprocess = orig.multiprocess; initOrder = orig.initOrder; flags = orig.flags;
    isSyncable = orig.isSyncable;
  }
  private ProviderInfo(Parcel in) {
    super(in);
    authority = in.readString(); readPermission = in.readString(); writePermission = in.readString();
    grantUriPermissions = in.readInt() != 0; forceUriPermissions = in.readInt() != 0; multiprocess = in.readInt() != 0;
    initOrder = in.readInt(); flags = in.readInt(); isSyncable = in.readInt() != 0;
  }
  public void dump(android.util.Printer pw, String prefix) {
    dumpFront(pw, prefix);
    pw.println(prefix + "authority=" + authority);
    pw.println(prefix + "flags=0x" + Integer.toHexString(flags));
    dumpBack(pw, prefix);
  }
  @Override public String toString() { return "ContentProviderInfo{name=" + authority + " className=" + name + "}"; }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel out, int parcelableFlags) {
    super.writeToParcel(out, parcelableFlags);
    out.writeString(authority); out.writeString(readPermission); out.writeString(writePermission);
    out.writeInt(grantUriPermissions ? 1 : 0); out.writeInt(forceUriPermissions ? 1 : 0); out.writeInt(multiprocess ? 1 : 0);
    out.writeInt(initOrder); out.writeInt(flags); out.writeInt(isSyncable ? 1 : 0);
  }
  public static final Parcelable.Creator<ProviderInfo> CREATOR = new Parcelable.Creator<ProviderInfo>() {
    @Override public ProviderInfo createFromParcel(Parcel in) { return new ProviderInfo(in); }
    @Override public ProviderInfo[] newArray(int size) { return new ProviderInfo[size]; }
  };
}
