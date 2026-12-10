// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.hardware.input;

public final class HostUsiVersion implements android.os.Parcelable {
  public static final android.os.Parcelable.Creator<HostUsiVersion> CREATOR = new android.os.Parcelable.Creator<HostUsiVersion>() {
    public HostUsiVersion createFromParcel(android.os.Parcel in) { return new HostUsiVersion(in.readInt(), in.readInt()); }
    public HostUsiVersion[] newArray(int size) { return new HostUsiVersion[size]; }
  };
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public HostUsiVersion(a2w.Hidden hidden) { }
  private int mMajorVersion, mMinorVersion;
  /** (hidden API) */
  public HostUsiVersion(int majorVersion, int minorVersion) { mMajorVersion = majorVersion; mMinorVersion = minorVersion; }
  public int describeContents() { return 0; }
  public boolean equals(java.lang.Object o) { if (this == o) return true; if (!(o instanceof HostUsiVersion)) return false; HostUsiVersion v = (HostUsiVersion) o; return v.mMajorVersion == mMajorVersion && v.mMinorVersion == mMinorVersion; }
  public int getMajorVersion() { return mMajorVersion; }
  public int getMinorVersion() { return mMinorVersion; }
  public int hashCode() { return 31 * mMajorVersion + mMinorVersion; }
  public java.lang.String toString() { return "HostUsiVersion { mMajorVersion = " + mMajorVersion + ", mMinorVersion = " + mMinorVersion + " }"; }
  public void writeToParcel(android.os.Parcel dest, int flags) { dest.writeInt(mMajorVersion); dest.writeInt(mMinorVersion); }
}
