package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** Everything the manifest says about a package. */
public class PackageInfo implements Parcelable {
  public static final int INSTALL_LOCATION_AUTO = 0;
  public static final int INSTALL_LOCATION_INTERNAL_ONLY = 1;
  public static final int INSTALL_LOCATION_PREFER_EXTERNAL = 2;
  public static final int REQUESTED_PERMISSION_GRANTED = 2;
  public static final int REQUESTED_PERMISSION_IMPLICIT = 4;
  public static final int REQUESTED_PERMISSION_NEVER_FOR_LOCATION = 65536;
  public String packageName, versionName, sharedUserId;
  public String[] splitNames, requestedPermissions;
  public int versionCode, baseRevisionCode, sharedUserLabel, installLocation = INSTALL_LOCATION_INTERNAL_ONLY;
  int versionCodeMajor;
  public int[] splitRevisionCodes, gids, requestedPermissionsFlags;
  public ApplicationInfo applicationInfo;
  public long firstInstallTime, lastUpdateTime;
  public ActivityInfo[] activities, receivers;
  public ServiceInfo[] services;
  public ProviderInfo[] providers;
  public InstrumentationInfo[] instrumentation;
  public PermissionInfo[] permissions;
  public Attribution[] attributions;
  public Signature[] signatures;
  public SigningInfo signingInfo;
  public ConfigurationInfo[] configPreferences;
  public FeatureInfo[] reqFeatures;
  public FeatureGroupInfo[] featureGroups;
  public boolean isApex;
  public PackageInfo() {}
  private PackageInfo(Parcel in) {
    packageName = in.readString(); versionName = in.readString(); sharedUserId = in.readString(); splitNames = in.createStringArray();
    requestedPermissions = in.createStringArray(); versionCode = in.readInt(); versionCodeMajor = in.readInt(); baseRevisionCode = in.readInt();
    sharedUserLabel = in.readInt(); installLocation = in.readInt(); splitRevisionCodes = in.createIntArray(); gids = in.createIntArray();
    requestedPermissionsFlags = in.createIntArray(); firstInstallTime = in.readLong(); lastUpdateTime = in.readLong();
    applicationInfo = in.readInt() != 0 ? ApplicationInfo.CREATOR.createFromParcel(in) : null;
    activities = in.createTypedArray(ActivityInfo.CREATOR); receivers = in.createTypedArray(ActivityInfo.CREATOR);
    services = in.createTypedArray(ServiceInfo.CREATOR); providers = in.createTypedArray(ProviderInfo.CREATOR);
    permissions = in.createTypedArray(PermissionInfo.CREATOR); signatures = in.createTypedArray(Signature.CREATOR);
    signingInfo = in.readInt() != 0 ? SigningInfo.CREATOR.createFromParcel(in) : null;
    configPreferences = in.createTypedArray(ConfigurationInfo.CREATOR); reqFeatures = in.createTypedArray(FeatureInfo.CREATOR);
    featureGroups = in.createTypedArray(FeatureGroupInfo.CREATOR); isApex = in.readInt() != 0;
  }
  public long getLongVersionCode() { return ((long) versionCodeMajor << 32) | (versionCode & 0xffffffffL); }
  public void setLongVersionCode(long longVersionCode) { versionCodeMajor = (int) (longVersionCode >> 32); versionCode = (int) longVersionCode; }
  /** not archived */
  public long getArchiveTimeMillis() { return 0; }
  public String getApexPackageName() { return null; }
  @Override public String toString() { return "PackageInfo{" + Integer.toHexString(System.identityHashCode(this)) + " " + packageName + "}"; }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeString(packageName); dest.writeString(versionName); dest.writeString(sharedUserId); dest.writeStringArray(splitNames);
    dest.writeStringArray(requestedPermissions); dest.writeInt(versionCode); dest.writeInt(versionCodeMajor); dest.writeInt(baseRevisionCode);
    dest.writeInt(sharedUserLabel); dest.writeInt(installLocation); dest.writeIntArray(splitRevisionCodes); dest.writeIntArray(gids);
    dest.writeIntArray(requestedPermissionsFlags); dest.writeLong(firstInstallTime); dest.writeLong(lastUpdateTime);
    if (applicationInfo != null) { dest.writeInt(1); applicationInfo.writeToParcel(dest, flags); } else dest.writeInt(0);
    dest.writeTypedArray(activities, flags); dest.writeTypedArray(receivers, flags); dest.writeTypedArray(services, flags);
    dest.writeTypedArray(providers, flags); dest.writeTypedArray(permissions, flags); dest.writeTypedArray(signatures, flags);
    if (signingInfo != null) { dest.writeInt(1); signingInfo.writeToParcel(dest, flags); } else dest.writeInt(0);
    dest.writeTypedArray(configPreferences, flags); dest.writeTypedArray(reqFeatures, flags); dest.writeTypedArray(featureGroups, flags);
    dest.writeInt(isApex ? 1 : 0);
  }
  public static final android.os.Parcelable.Creator<PackageInfo> CREATOR = new android.os.Parcelable.Creator<PackageInfo>() {
    @Override public PackageInfo createFromParcel(Parcel in) { return new PackageInfo(in); }
    @Override public PackageInfo[] newArray(int size) { return new PackageInfo[size]; }
  };
}
