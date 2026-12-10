package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** A &lt;path-permission&gt; of a provider: a path pattern with its read and write permissions. */
public class PathPermission extends android.os.PatternMatcher {
  private final String mReadPermission, mWritePermission;
  public PathPermission(String pattern, int type, String readPermission, String writePermission) {
    super(pattern, type);
    mReadPermission = readPermission;
    mWritePermission = writePermission;
  }
  public PathPermission(Parcel src) {
    super(src);
    mReadPermission = src.readString();
    mWritePermission = src.readString();
  }
  public String getReadPermission() { return mReadPermission; }
  public String getWritePermission() { return mWritePermission; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    super.writeToParcel(dest, flags);
    dest.writeString(mReadPermission);
    dest.writeString(mWritePermission);
  }
  public static final Parcelable.Creator<PathPermission> CREATOR = new Parcelable.Creator<PathPermission>() {
    @Override public PathPermission createFromParcel(Parcel source) { return new PathPermission(source); }
    @Override public PathPermission[] newArray(int size) { return new PathPermission[size]; }
  };
}
