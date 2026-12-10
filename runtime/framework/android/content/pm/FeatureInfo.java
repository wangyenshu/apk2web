package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** A device feature (name and version), or the OpenGL ES version when the name is null. */
public class FeatureInfo implements Parcelable {
  public static final int GL_ES_VERSION_UNDEFINED = 0, FLAG_REQUIRED = 1;
  public String name;
  public int version, reqGlEsVersion, flags;
  public FeatureInfo() {}
  public FeatureInfo(FeatureInfo orig) {
    name = orig.name;
    version = orig.version;
    reqGlEsVersion = orig.reqGlEsVersion;
    flags = orig.flags;
  }
  /** "major.minor" of reqGlEsVersion (major in the upper 16 bits) */
  public String getGlEsVersion() {
    int major = (reqGlEsVersion & 0xffff0000) >> 16, minor = reqGlEsVersion & 0x0000ffff;
    return major + "." + minor;
  }
  @Override public String toString() {
    if (name != null) return "FeatureInfo{" + Integer.toHexString(System.identityHashCode(this)) + " " + name + " v=" + version + " fl=0x" + Integer.toHexString(flags) + "}";
    return "FeatureInfo{" + Integer.toHexString(System.identityHashCode(this)) + " glEsVers=" + getGlEsVersion() + " fl=0x" + Integer.toHexString(flags) + "}";
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int parcelableFlags) {
    dest.writeString(name); dest.writeInt(version); dest.writeInt(reqGlEsVersion); dest.writeInt(flags);
  }
  public static final Parcelable.Creator<FeatureInfo> CREATOR = new Parcelable.Creator<FeatureInfo>() {
    @Override public FeatureInfo createFromParcel(Parcel in) {
      FeatureInfo f = new FeatureInfo();
      f.name = in.readString(); f.version = in.readInt(); f.reqGlEsVersion = in.readInt(); f.flags = in.readInt();
      return f;
    }
    @Override public FeatureInfo[] newArray(int size) { return new FeatureInfo[size]; }
  };
}
