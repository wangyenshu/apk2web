package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;

/** A permission group's description. */
public class PermissionGroupInfo extends PackageItemInfo implements Parcelable {
  public static final int FLAG_PERSONAL_INFO = 1;
  public int descriptionRes, flags, priority;
  public CharSequence nonLocalizedDescription;

  public PermissionGroupInfo() {}
  public PermissionGroupInfo(PermissionGroupInfo orig) {
    super(orig);
    descriptionRes = orig.descriptionRes;
    nonLocalizedDescription = orig.nonLocalizedDescription;
    flags = orig.flags;
    priority = orig.priority;
  }
  public CharSequence loadDescription(PackageManager pm) {
    if (nonLocalizedDescription != null) return nonLocalizedDescription;
    if (descriptionRes != 0 && pm.ctx != null) {
      try { return pm.ctx.getResources().getText(descriptionRes); } catch (RuntimeException e) { return null; }
    }
    return null;
  }
  @Override public String toString() {
    return "PermissionGroupInfo{" + Integer.toHexString(System.identityHashCode(this)) + " " + name + " flgs=0x" + Integer.toHexString(flags) + "}";
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int parcelableFlags) {
    dest.writeString(name); dest.writeString(packageName); TextUtils.writeToParcel(nonLocalizedLabel, dest, parcelableFlags);
    dest.writeInt(labelRes); dest.writeInt(icon); dest.writeInt(logo); dest.writeInt(banner); dest.writeBundle(metaData);
    dest.writeInt(descriptionRes); TextUtils.writeToParcel(nonLocalizedDescription, dest, parcelableFlags); dest.writeInt(flags); dest.writeInt(priority);
  }
  public static final Parcelable.Creator<PermissionGroupInfo> CREATOR = new Parcelable.Creator<PermissionGroupInfo>() {
    @Override public PermissionGroupInfo createFromParcel(Parcel in) {
      PermissionGroupInfo p = new PermissionGroupInfo();
      p.name = in.readString(); p.packageName = in.readString(); p.nonLocalizedLabel = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
      p.labelRes = in.readInt(); p.icon = in.readInt(); p.logo = in.readInt(); p.banner = in.readInt(); p.metaData = in.readBundle();
      p.descriptionRes = in.readInt(); p.nonLocalizedDescription = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
      p.flags = in.readInt(); p.priority = in.readInt();
      return p;
    }
    @Override public PermissionGroupInfo[] newArray(int size) { return new PermissionGroupInfo[size]; }
  };
}
