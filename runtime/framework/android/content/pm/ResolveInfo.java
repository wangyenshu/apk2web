package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;

/** The result of resolving an intent: the component that handles it and how well it matched. */
public class ResolveInfo implements Parcelable {
  public ActivityInfo activityInfo;
  public ServiceInfo serviceInfo;
  public ProviderInfo providerInfo;
  public android.content.IntentFilter filter;
  public int priority, preferredOrder, match, specificIndex = -1, labelRes, icon;
  public boolean isDefault, isInstantAppAvailable;
  public CharSequence nonLocalizedLabel;
  public String resolvePackageName;
  public ResolveInfo() {}
  public ResolveInfo(ResolveInfo o) {
    activityInfo = o.activityInfo; serviceInfo = o.serviceInfo; providerInfo = o.providerInfo; filter = o.filter; priority = o.priority;
    preferredOrder = o.preferredOrder; match = o.match; specificIndex = o.specificIndex; labelRes = o.labelRes; icon = o.icon;
    isDefault = o.isDefault; isInstantAppAvailable = o.isInstantAppAvailable; nonLocalizedLabel = o.nonLocalizedLabel;
    resolvePackageName = o.resolvePackageName;
  }
  private ResolveInfo(Parcel in) {
    switch (in.readInt()) {
      case 1: activityInfo = ActivityInfo.CREATOR.createFromParcel(in); break;
      case 2: serviceInfo = ServiceInfo.CREATOR.createFromParcel(in); break;
      case 3: providerInfo = ProviderInfo.CREATOR.createFromParcel(in); break;
      default: break;
    }
    priority = in.readInt(); preferredOrder = in.readInt(); match = in.readInt(); specificIndex = in.readInt(); labelRes = in.readInt();
    nonLocalizedLabel = android.text.TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in); icon = in.readInt();
    resolvePackageName = in.readString(); isDefault = in.readInt() != 0; isInstantAppAvailable = in.readInt() != 0;
  }
  private ComponentInfo item() { return activityInfo != null ? activityInfo : serviceInfo != null ? serviceInfo : providerInfo; }
  public CharSequence loadLabel(PackageManager pm) {
    if (nonLocalizedLabel != null) return nonLocalizedLabel;
    if (labelRes != 0) { try { return pm.ctx.getResources().getText(labelRes); } catch (RuntimeException e) {} }
    ComponentInfo i = item();
    return i == null ? "" : i.loadLabel(pm);
  }
  public android.graphics.drawable.Drawable loadIcon(PackageManager pm) {
    if (icon != 0) { try { return pm.ctx.getResources().getDrawable(icon); } catch (RuntimeException e) {} }
    ComponentInfo i = item();
    return i == null ? null : i.loadIcon(pm);
  }
  /** the icon of this match, else its component's, else its application's */
  public final int getIconResource() {
    if (icon != 0) return icon;
    ComponentInfo i = item();
    return i == null ? 0 : i.getIconResource();
  }
  public boolean isCrossProfileIntentForwarderActivity() { return false; }
  public void dump(android.util.Printer pw, String prefix) {
    pw.println(prefix + "priority=" + priority + " preferredOrder=" + preferredOrder + " match=0x" + Integer.toHexString(match)
        + " specificIndex=" + specificIndex + " isDefault=" + isDefault);
    if (activityInfo != null) { pw.println(prefix + "ActivityInfo:"); activityInfo.dump(pw, prefix + "  "); }
    else if (serviceInfo != null) { pw.println(prefix + "ServiceInfo:"); serviceInfo.dump(pw, prefix + "  "); }
    else if (providerInfo != null) { pw.println(prefix + "ProviderInfo:"); providerInfo.dump(pw, prefix + "  "); }
  }
  @Override public String toString() {
    ComponentInfo ci = item();
    StringBuilder sb = new StringBuilder("ResolveInfo{").append(Integer.toHexString(System.identityHashCode(this))).append(' ');
    if (ci != null) sb.append(ci.packageName).append('/').append(ci.name);
    sb.append(" m=0x").append(Integer.toHexString(match));
    if (priority != 0) sb.append(" p=").append(priority);
    if (preferredOrder != 0) sb.append(" o=").append(preferredOrder);
    return sb.append('}').toString();
  }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    if (activityInfo != null) { dest.writeInt(1); activityInfo.writeToParcel(dest, flags); }
    else if (serviceInfo != null) { dest.writeInt(2); serviceInfo.writeToParcel(dest, flags); }
    else if (providerInfo != null) { dest.writeInt(3); providerInfo.writeToParcel(dest, flags); }
    else dest.writeInt(0);
    dest.writeInt(priority); dest.writeInt(preferredOrder); dest.writeInt(match); dest.writeInt(specificIndex); dest.writeInt(labelRes);
    android.text.TextUtils.writeToParcel(nonLocalizedLabel, dest, flags); dest.writeInt(icon); dest.writeString(resolvePackageName);
    dest.writeInt(isDefault ? 1 : 0); dest.writeInt(isInstantAppAvailable ? 1 : 0);
  }
  public static final android.os.Parcelable.Creator<ResolveInfo> CREATOR = new android.os.Parcelable.Creator<ResolveInfo>() {
    @Override public ResolveInfo createFromParcel(Parcel in) { return new ResolveInfo(in); }
    @Override public ResolveInfo[] newArray(int size) { return new ResolveInfo[size]; }
  };

  /** AOSP's: orders by loadLabel, as a Collator for the default locale compares */
  public static class DisplayNameComparator implements java.util.Comparator<ResolveInfo> {
    private final a2w.jdk.text.Collator mCollator = a2w.jdk.text.Collator.getInstance();
    private final PackageManager mPM;
    public DisplayNameComparator(PackageManager pm) {
      mPM = pm;
      mCollator.setStrength(a2w.jdk.text.Collator.PRIMARY);
    }
    public final int compare(ResolveInfo a, ResolveInfo b) {
      // (AOSP puts ones targeted to another user last: the page has one user)
      CharSequence sa = a.loadLabel(mPM);
      if (sa == null) sa = a.activityInfo.name;
      CharSequence sb = b.loadLabel(mPM);
      if (sb == null) sb = b.activityInfo.name;
      return mCollator.compare(sa.toString(), sb.toString());
    }
  }
}
