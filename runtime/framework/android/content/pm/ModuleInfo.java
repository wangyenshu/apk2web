package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** A mainline module of the system. */
public final class ModuleInfo implements Parcelable {
  private CharSequence mName;
  private String mPackageName;
  private boolean mHidden;
  ModuleInfo() {}
  private ModuleInfo(Parcel in) {
    mName = android.text.TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in); mPackageName = in.readString(); mHidden = in.readInt() != 0;
  }
  public CharSequence getName() { return mName; }
  public String getPackageName() { return mPackageName; }
  public boolean isHidden() { return mHidden; }
  @Override public String toString() { return "ModuleInfo{" + Integer.toHexString(System.identityHashCode(this)) + " " + mName + "}"; }
  @Override public int describeContents() { return 0; }
  @Override public int hashCode() { return java.util.Objects.hash(mName, mPackageName, mHidden); }
  @Override public boolean equals(Object obj) {
    if (!(obj instanceof ModuleInfo)) return false;
    ModuleInfo o = (ModuleInfo) obj;
    return java.util.Objects.equals(mName, o.mName) && java.util.Objects.equals(mPackageName, o.mPackageName) && mHidden == o.mHidden;
  }
  @Override public void writeToParcel(Parcel dest, int flags) {
    android.text.TextUtils.writeToParcel(mName, dest, flags); dest.writeString(mPackageName); dest.writeInt(mHidden ? 1 : 0);
  }
  public static final android.os.Parcelable.Creator<ModuleInfo> CREATOR = new android.os.Parcelable.Creator<ModuleInfo>() {
    @Override public ModuleInfo createFromParcel(Parcel in) { return new ModuleInfo(in); }
    @Override public ModuleInfo[] newArray(int size) { return new ModuleInfo[size]; }
  };
}
