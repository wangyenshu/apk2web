package android.content.pm;

import android.os.Parcel;

/** An activity, service, receiver or provider of a package. */
public class ComponentInfo extends PackageItemInfo {
  public ApplicationInfo applicationInfo;
  public String processName, splitName;
  public String[] attributionTags;
  public int descriptionRes;
  public boolean enabled = true, exported, directBootAware;
  public ComponentInfo() {}
  public ComponentInfo(ComponentInfo orig) {
    super(orig);
    applicationInfo = orig.applicationInfo; processName = orig.processName; splitName = orig.splitName;
    attributionTags = orig.attributionTags; descriptionRes = orig.descriptionRes; enabled = orig.enabled; exported = orig.exported;
    directBootAware = orig.directBootAware;
  }
  protected ComponentInfo(Parcel source) {
    super(source);
    applicationInfo = source.readInt() != 0 ? ApplicationInfo.CREATOR.createFromParcel(source) : null;
    processName = source.readString(); splitName = source.readString(); attributionTags = source.createStringArray();
    descriptionRes = source.readInt(); enabled = source.readInt() != 0; exported = source.readInt() != 0; directBootAware = source.readInt() != 0;
  }
  /** this component and its application are enabled */
  public boolean isEnabled() { return enabled && (applicationInfo == null || applicationInfo.enabled); }
  @Override ApplicationInfo a2w$app() { return applicationInfo; }
  public final int getIconResource() { return icon != 0 ? icon : applicationInfo != null ? applicationInfo.icon : 0; }
  public final int getLogoResource() { return logo != 0 ? logo : applicationInfo != null ? applicationInfo.logo : 0; }
  public final int getBannerResource() { return banner != 0 ? banner : applicationInfo != null ? applicationInfo.banner : 0; }
  @Override public CharSequence loadLabel(PackageManager pm) {
    if (nonLocalizedLabel != null || labelRes != 0 || applicationInfo == null) return super.loadLabel(pm);
    return applicationInfo.loadLabel(pm);
  }
  @Override public android.graphics.drawable.Drawable loadIcon(PackageManager pm) {
    if (icon == 0 && applicationInfo != null && applicationInfo.icon != 0) return applicationInfo.loadIcon(pm);
    return super.loadIcon(pm);
  }
  @Override protected void dumpFront(android.util.Printer pw, String prefix) {
    super.dumpFront(pw, prefix);
    if (processName != null && !processName.equals(packageName)) pw.println(prefix + "processName=" + processName);
    if (splitName != null) pw.println(prefix + "splitName=" + splitName);
    pw.println(prefix + "enabled=" + enabled + " exported=" + exported + " directBootAware=" + directBootAware);
    if (descriptionRes != 0) pw.println(prefix + "description=" + descriptionRes);
  }
  @Override protected void dumpBack(android.util.Printer pw, String prefix) {
    if (applicationInfo != null) pw.println(prefix + "ApplicationInfo: " + applicationInfo.packageName);
    else pw.println(prefix + "ApplicationInfo: null");
    super.dumpBack(pw, prefix);
  }
  @Override public void writeToParcel(Parcel dest, int parcelableFlags) {
    super.writeToParcel(dest, parcelableFlags);
    if (applicationInfo != null) { dest.writeInt(1); applicationInfo.writeToParcel(dest, parcelableFlags); } else dest.writeInt(0);
    dest.writeString(processName); dest.writeString(splitName); dest.writeStringArray(attributionTags); dest.writeInt(descriptionRes);
    dest.writeInt(enabled ? 1 : 0); dest.writeInt(exported ? 1 : 0); dest.writeInt(directBootAware ? 1 : 0);
  }
}
