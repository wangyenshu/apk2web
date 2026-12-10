package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** An &lt;instrumentation&gt; of a package. */
public class InstrumentationInfo extends PackageItemInfo implements Parcelable {
  public String targetPackage, targetProcesses, sourceDir, publicSourceDir, dataDir;
  public String[] splitNames, splitSourceDirs, splitPublicSourceDirs;
  public boolean handleProfiling, functionalTest;
  public InstrumentationInfo() {}
  public InstrumentationInfo(InstrumentationInfo orig) {
    super(orig);
    targetPackage = orig.targetPackage; targetProcesses = orig.targetProcesses; sourceDir = orig.sourceDir;
    publicSourceDir = orig.publicSourceDir; splitNames = orig.splitNames; splitSourceDirs = orig.splitSourceDirs;
    splitPublicSourceDirs = orig.splitPublicSourceDirs; dataDir = orig.dataDir; handleProfiling = orig.handleProfiling;
    functionalTest = orig.functionalTest;
  }
  @Override public String toString() {
    return "InstrumentationInfo{" + Integer.toHexString(System.identityHashCode(this)) + " " + packageName + "}";
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeString(name); dest.writeString(packageName); dest.writeInt(labelRes); dest.writeInt(icon); dest.writeBundle(metaData);
    dest.writeString(targetPackage); dest.writeString(targetProcesses); dest.writeString(sourceDir); dest.writeString(publicSourceDir);
    dest.writeStringArray(splitNames); dest.writeStringArray(splitSourceDirs); dest.writeStringArray(splitPublicSourceDirs);
    dest.writeString(dataDir); dest.writeInt(handleProfiling ? 1 : 0); dest.writeInt(functionalTest ? 1 : 0);
  }
  public static final Parcelable.Creator<InstrumentationInfo> CREATOR = new Parcelable.Creator<InstrumentationInfo>() {
    @Override public InstrumentationInfo createFromParcel(Parcel in) {
      InstrumentationInfo i = new InstrumentationInfo();
      i.name = in.readString(); i.packageName = in.readString(); i.labelRes = in.readInt(); i.icon = in.readInt(); i.metaData = in.readBundle();
      i.targetPackage = in.readString(); i.targetProcesses = in.readString(); i.sourceDir = in.readString(); i.publicSourceDir = in.readString();
      i.splitNames = in.createStringArray(); i.splitSourceDirs = in.createStringArray(); i.splitPublicSourceDirs = in.createStringArray();
      i.dataDir = in.readString(); i.handleProfiling = in.readInt() != 0; i.functionalTest = in.readInt() != 0;
      return i;
    }
    @Override public InstrumentationInfo[] newArray(int size) { return new InstrumentationInfo[size]; }
  };
}
