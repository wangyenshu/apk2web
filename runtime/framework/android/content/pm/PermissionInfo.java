package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;

/** A permission's description (PackageManager.getPermissionInfo). */
public class PermissionInfo extends PackageItemInfo implements Parcelable {
  public static final int PROTECTION_NORMAL = 0, PROTECTION_DANGEROUS = 1, PROTECTION_SIGNATURE = 2, PROTECTION_SIGNATURE_OR_SYSTEM = 3,
      PROTECTION_INTERNAL = 4, PROTECTION_MASK_BASE = 0xf, PROTECTION_MASK_FLAGS = 0xfff0;
  public static final int PROTECTION_FLAG_PRIVILEGED = 0x10, PROTECTION_FLAG_SYSTEM = 0x10, PROTECTION_FLAG_DEVELOPMENT = 0x20,
      PROTECTION_FLAG_APPOP = 0x40, PROTECTION_FLAG_PRE23 = 0x80, PROTECTION_FLAG_INSTALLER = 0x100, PROTECTION_FLAG_VERIFIER = 0x200,
      PROTECTION_FLAG_PREINSTALLED = 0x400, PROTECTION_FLAG_SETUP = 0x800, PROTECTION_FLAG_INSTANT = 0x1000,
      PROTECTION_FLAG_RUNTIME_ONLY = 0x2000, PROTECTION_FLAG_VENDOR_PRIVILEGED = 0x8000;
  public static final int FLAG_COSTS_MONEY = 1, FLAG_HARD_RESTRICTED = 4, FLAG_SOFT_RESTRICTED = 8, FLAG_IMMUTABLY_RESTRICTED = 16,
      FLAG_INSTALLED = 1 << 30;
  public int protectionLevel, descriptionRes, flags;
  public String group;
  public CharSequence nonLocalizedDescription;

  public PermissionInfo() {}
  public PermissionInfo(PermissionInfo orig) {
    super(orig);
    protectionLevel = orig.protectionLevel;
    flags = orig.flags;
    group = orig.group;
    descriptionRes = orig.descriptionRes;
    nonLocalizedDescription = orig.nonLocalizedDescription;
  }
  public int getProtection() { return protectionLevel & PROTECTION_MASK_BASE; }
  public int getProtectionFlags() { return protectionLevel & ~PROTECTION_MASK_BASE; }
  public CharSequence loadDescription(PackageManager pm) {
    if (nonLocalizedDescription != null) return nonLocalizedDescription;
    if (descriptionRes != 0 && pm.ctx != null) {
      try { return pm.ctx.getResources().getText(descriptionRes); } catch (RuntimeException e) { return null; }
    }
    return null;
  }
  @Override public String toString() {
    return "PermissionInfo{" + Integer.toHexString(System.identityHashCode(this)) + " " + name + "}";
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int parcelableFlags) {
    dest.writeString(name); dest.writeString(packageName); TextUtils.writeToParcel(nonLocalizedLabel, dest, parcelableFlags);
    dest.writeInt(labelRes); dest.writeInt(icon); dest.writeInt(logo); dest.writeInt(banner); dest.writeBundle(metaData);
    dest.writeInt(protectionLevel); dest.writeInt(flags); dest.writeString(group); dest.writeInt(descriptionRes);
    TextUtils.writeToParcel(nonLocalizedDescription, dest, parcelableFlags);
  }
  public static final Parcelable.Creator<PermissionInfo> CREATOR = new Parcelable.Creator<PermissionInfo>() {
    @Override public PermissionInfo createFromParcel(Parcel in) {
      PermissionInfo p = new PermissionInfo();
      p.name = in.readString(); p.packageName = in.readString(); p.nonLocalizedLabel = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
      p.labelRes = in.readInt(); p.icon = in.readInt(); p.logo = in.readInt(); p.banner = in.readInt(); p.metaData = in.readBundle();
      p.protectionLevel = in.readInt(); p.flags = in.readInt(); p.group = in.readString(); p.descriptionRes = in.readInt();
      p.nonLocalizedDescription = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
      return p;
    }
    @Override public PermissionInfo[] newArray(int size) { return new PermissionInfo[size]; }
  };
}
