package android.content.pm;

import android.content.ComponentName;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;

/** A launchable activity of the app, as LauncherApps describes it. */
public class LauncherActivityInfo {
  private final PackageManager mPm;
  private final ActivityInfo mActivityInfo;
  private final UserHandle mUser;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public LauncherActivityInfo(a2w.Hidden hidden) { mPm = null; mActivityInfo = null; mUser = null; }

  /** @hide */
  public LauncherActivityInfo(PackageManager pm, ActivityInfo info, UserHandle user) {
    mPm = pm;
    mActivityInfo = info;
    mUser = user;
  }

  public ComponentName getComponentName() { return new ComponentName(mActivityInfo.packageName, mActivityInfo.name); }
  public UserHandle getUser() { return mUser; }
  public CharSequence getLabel() { return mActivityInfo.loadLabel(mPm); }
  /** installed in full (nothing streams in) */
  public float getLoadingProgress() { return 1.0f; }
  public Drawable getIcon(int density) {
    int iconRes = mActivityInfo.getIconResource();
    Drawable icon = null;
    if (density != 0 && iconRes != 0) {
      try {
        icon = mPm.getResourcesForApplication(mActivityInfo.applicationInfo).getDrawableForDensity(iconRes, density);
      } catch (Exception e) { /* the default below */ }
    }
    if (icon == null) icon = mActivityInfo.loadIcon(mPm);
    return icon;
  }
  public ActivityInfo getActivityInfo() { return mActivityInfo; }
  public ApplicationInfo getApplicationInfo() { return mActivityInfo.applicationInfo; }
  public long getFirstInstallTime() {
    try {
      return mPm.getPackageInfo(mActivityInfo.packageName, PackageManager.MATCH_UNINSTALLED_PACKAGES).firstInstallTime;
    } catch (PackageManager.NameNotFoundException e) {
      return 0;
    }
  }
  public String getName() { return mActivityInfo.name; }
  /** the icon with the user's badge: the device's one user has none */
  public Drawable getBadgedIcon(int density) { return mPm.getUserBadgedIcon(getIcon(density), mUser); }
}
