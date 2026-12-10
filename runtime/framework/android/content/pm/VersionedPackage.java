package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** A package name with a version code. */
public final class VersionedPackage implements Parcelable {
  private final String mPackageName;
  private final long mVersionCode;
  public VersionedPackage(String packageName, int versionCode) { mPackageName = packageName; mVersionCode = versionCode; }
  public VersionedPackage(String packageName, long versionCode) { mPackageName = packageName; mVersionCode = versionCode; }
  public String getPackageName() { return mPackageName; }
  @Deprecated public int getVersionCode() { return (int) (mVersionCode & 0x7fffffff); }
  public long getLongVersionCode() { return mVersionCode; }
  @Override public String toString() { return "VersionedPackage[" + mPackageName + "/" + mVersionCode + "]"; }
  @Override public boolean equals(Object o) {
    return o instanceof VersionedPackage && ((VersionedPackage) o).mVersionCode == mVersionCode
        && java.util.Objects.equals(((VersionedPackage) o).mPackageName, mPackageName);
  }
  @Override public int hashCode() { return 31 * (mPackageName == null ? 0 : mPackageName.hashCode()) + Long.hashCode(mVersionCode); }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) { dest.writeString(mPackageName); dest.writeLong(mVersionCode); }
  public static final android.os.Parcelable.Creator<VersionedPackage> CREATOR = new android.os.Parcelable.Creator<VersionedPackage>() {
    @Override public VersionedPackage createFromParcel(Parcel in) { return new VersionedPackage(in.readString(), in.readLong()); }
    @Override public VersionedPackage[] newArray(int size) { return new VersionedPackage[size]; }
  };
}
