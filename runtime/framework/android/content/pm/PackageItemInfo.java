package android.content.pm;

import android.os.Parcel;
import android.text.TextUtils;

/** What every package item has: a name, a label, icons and meta-data. */
public class PackageItemInfo {
  public String name, packageName;
  public CharSequence nonLocalizedLabel;
  public int labelRes, icon, logo, banner;
  public android.os.Bundle metaData;
  public boolean isArchived;
  public PackageItemInfo() {}
  public PackageItemInfo(PackageItemInfo o) {
    name = o.name; packageName = o.packageName; nonLocalizedLabel = o.nonLocalizedLabel; labelRes = o.labelRes; icon = o.icon;
    logo = o.logo; banner = o.banner; metaData = o.metaData; isArchived = o.isArchived;
  }
  protected PackageItemInfo(Parcel source) {
    name = source.readString(); packageName = source.readString(); labelRes = source.readInt();
    nonLocalizedLabel = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(source); icon = source.readInt(); logo = source.readInt();
    metaData = source.readBundle(); banner = source.readInt(); isArchived = source.readInt() != 0;
  }
  /** the application the item is part of (an archive's, for another package's resources) */
  ApplicationInfo a2w$app() { return null; }
  private boolean a2w$foreign(PackageManager pm) { return packageName != null && !packageName.equals(pm.pkg()); }
  public CharSequence loadLabel(PackageManager pm) {
    if (nonLocalizedLabel != null) return nonLocalizedLabel;
    if (labelRes != 0 && a2w$foreign(pm)) {
      CharSequence l = pm.getText(packageName, labelRes, a2w$app());
      if (l != null) return l;
    } else if (labelRes != 0) { try { return pm.ctx.getResources().getText(labelRes); } catch (RuntimeException e) {} }
    return name != null ? name : packageName;
  }
  public android.graphics.drawable.Drawable loadIcon(PackageManager pm) {
    if (icon != 0 && a2w$foreign(pm)) {
      android.graphics.drawable.Drawable d = pm.getDrawable(packageName, icon, a2w$app());
      if (d != null) return d;
    } else if (icon != 0) { try { return pm.ctx.getResources().getDrawable(icon); } catch (RuntimeException e) {} }
    return pm.getDefaultActivityIcon();
  }
  /** one user, no badge: the icon itself */
  public android.graphics.drawable.Drawable loadUnbadgedIcon(PackageManager pm) { return loadIcon(pm); }
  public android.graphics.drawable.Drawable loadBanner(PackageManager pm) {
    if (banner != 0) { try { return pm.ctx.getResources().getDrawable(banner); } catch (RuntimeException e) {} }
    return null;
  }
  public android.graphics.drawable.Drawable loadLogo(PackageManager pm) {
    if (logo != 0) { try { return pm.ctx.getResources().getDrawable(logo); } catch (RuntimeException e) {} }
    return null;
  }
  public android.content.res.XmlResourceParser loadXmlMetaData(PackageManager pm, String name) {
    if (metaData == null) return null;
    int id = metaData.getInt(name);
    return id == 0 ? null : pm.ctx.getResources().getXml(id);
  }
  protected void dumpFront(android.util.Printer pw, String prefix) {
    if (name != null) pw.println(prefix + "name=" + name);
    pw.println(prefix + "packageName=" + packageName);
    if (labelRes != 0 || nonLocalizedLabel != null || icon != 0 || banner != 0) {
      pw.println(prefix + "labelRes=0x" + Integer.toHexString(labelRes) + " nonLocalizedLabel=" + nonLocalizedLabel + " icon=0x"
          + Integer.toHexString(icon) + " banner=0x" + Integer.toHexString(banner));
    }
  }
  protected void dumpBack(android.util.Printer pw, String prefix) {}
  public void writeToParcel(Parcel dest, int parcelableFlags) {
    dest.writeString(name); dest.writeString(packageName); dest.writeInt(labelRes);
    TextUtils.writeToParcel(nonLocalizedLabel, dest, parcelableFlags); dest.writeInt(icon); dest.writeInt(logo);
    dest.writeBundle(metaData); dest.writeInt(banner); dest.writeInt(isArchived ? 1 : 0);
  }

  /** AOSP's: orders by loadLabel (the name without a label), as a Collator for the default locale compares */
  public static class DisplayNameComparator implements java.util.Comparator<PackageItemInfo> {
    private final a2w.jdk.text.Collator sCollator = a2w.jdk.text.Collator.getInstance();
    private final PackageManager mPM;
    public DisplayNameComparator(PackageManager pm) { mPM = pm; }
    public final int compare(PackageItemInfo aa, PackageItemInfo ab) {
      CharSequence sa = aa.loadLabel(mPM);
      if (sa == null) sa = aa.name;
      CharSequence sb = ab.loadLabel(mPM);
      if (sb == null) sb = ab.name;
      return sCollator.compare(sa.toString(), sb.toString());
    }
  }
}
