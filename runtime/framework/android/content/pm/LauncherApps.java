package android.content.pm;

import android.app.PendingIntent;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.LocusId;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.Process;
import android.os.UserHandle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;

/**
 * LauncherApps for the one app on the page: its launcher activities on the device's one user, starting them, its package
 * and activity states. The app is not the default launcher, so shortcut host calls throw SecurityException as
 * LauncherAppsService throws it; no package changes, installer sessions or pin requests arrive.
 */
public class LauncherApps {
  public static final java.lang.String ACTION_CONFIRM_PIN_APPWIDGET = "android.content.pm.action.CONFIRM_PIN_APPWIDGET";
  public static final java.lang.String ACTION_CONFIRM_PIN_SHORTCUT = "android.content.pm.action.CONFIRM_PIN_SHORTCUT";
  public static final java.lang.String EXTRA_PIN_ITEM_REQUEST = "android.content.pm.extra.PIN_ITEM_REQUEST";

  private final Context mContext;
  private final ArrayList<Object[]> mCallbacks = new ArrayList<>();
  private final ArrayList<Object[]> mSessionCallbacks = new ArrayList<>();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public LauncherApps(a2w.Hidden hidden) { mContext = null; }

  /** @hide the service object for a context */
  public LauncherApps(Context context) { mContext = context; }

  private Context context() {
    if (mContext != null) return mContext;
    Context c = a2w.ActivityThread.application();
    if (c == null) throw new IllegalStateException("no application");
    return c;
  }

  private PackageManager pm() { return context().getPackageManager(); }

  private boolean own(String packageName) { return context().getPackageName().equals(packageName); }

  /** the device's one user: another user's profile is not accessible */
  private static void checkUser(UserHandle user) {
    if (user != null && !user.equals(Process.myUserHandle())) {
      throw new SecurityException("You either need MANAGE_USERS or CREATE_USERS permission or the caller of the profile");
    }
  }

  public List<UserHandle> getProfiles() { return Collections.singletonList(Process.myUserHandle()); }

  public List<LauncherActivityInfo> getActivityList(String packageName, UserHandle user) {
    checkUser(user);
    ArrayList<LauncherActivityInfo> out = new ArrayList<>();
    if (packageName != null && !own(packageName)) return out;
    Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context().getPackageName());
    for (ResolveInfo ri : pm().queryIntentActivities(main, 0)) {
      if (ri.activityInfo != null) out.add(new LauncherActivityInfo(pm(), ri.activityInfo, Process.myUserHandle()));
    }
    return out;
  }

  /** a profile's information: the device has no profiles besides its user */
  public final LauncherUserInfo getLauncherUserInfo(UserHandle userHandle) {
    checkUser(userHandle);
    return null;
  }

  /** the store's page for an app: no app market on the page */
  public IntentSender getAppMarketActivityIntent(String packageName, UserHandle user) {
    checkUser(user);
    return null;
  }

  public List<String> getPreInstalledSystemPackages(UserHandle user) {
    checkUser(user);
    return new ArrayList<>();
  }

  public LauncherActivityInfo resolveActivity(Intent intent, UserHandle user) {
    checkUser(user);
    ComponentName c = intent.getComponent();
    for (LauncherActivityInfo info : getActivityList(null, user)) {
      if (c != null ? c.equals(info.getComponentName()) : intent.getPackage() == null || own(intent.getPackage())) return info;
    }
    return null;
  }

  public void startMainActivity(ComponentName component, UserHandle user, Rect sourceBounds, Bundle opts) {
    checkUser(user);
    if (resolveActivity(new Intent().setComponent(component), user) == null) {
      throw new SecurityException("Attempt to launch activity without  category Intent.CATEGORY_LAUNCHER " + component);
    }
    Intent launch = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(component)
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    launch.setSourceBounds(sourceBounds);
    context().startActivity(launch, opts);
  }

  public void startPackageInstallerSessionDetailsActivity(PackageInstaller.SessionInfo sessionInfo, Rect sourceBounds, Bundle opts) { }

  /** the system's app details: Settings is not on the page */
  public void startAppDetailsActivity(ComponentName component, UserHandle user, Rect sourceBounds, Bundle opts) {
    checkUser(user);
    Objects.requireNonNull(component);
  }

  public PendingIntent getShortcutIntent(String packageName, String shortcutId, Bundle opts, UserHandle user) {
    ensureShortcutPermission();
    return null;
  }

  public List<LauncherActivityInfo> getShortcutConfigActivityList(String packageName, UserHandle user) {
    checkUser(user);
    ArrayList<LauncherActivityInfo> out = new ArrayList<>();
    if (packageName != null && !own(packageName)) return out;
    Intent create = new Intent(Intent.ACTION_CREATE_SHORTCUT).setPackage(context().getPackageName());
    for (ResolveInfo ri : pm().queryIntentActivities(create, 0)) {
      if (ri.activityInfo != null) out.add(new LauncherActivityInfo(pm(), ri.activityInfo, Process.myUserHandle()));
    }
    return out;
  }

  public IntentSender getShortcutConfigActivityIntent(LauncherActivityInfo info) {
    ensureShortcutPermission();
    return null;
  }

  public boolean isPackageEnabled(String packageName, UserHandle user) {
    checkUser(user);
    if (!own(packageName)) return false;
    int state = pm().getApplicationEnabledSetting(packageName);
    return state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED && state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER;
  }

  public Bundle getSuspendedPackageLauncherExtras(String packageName, UserHandle user) {
    checkUser(user);
    return null;   // not suspended
  }

  public boolean shouldHideFromSuggestions(String packageName, UserHandle user) {
    checkUser(user);
    return false;
  }

  public ApplicationInfo getApplicationInfo(String packageName, int flags, UserHandle user) throws PackageManager.NameNotFoundException {
    Objects.requireNonNull(packageName, "packageName");
    Objects.requireNonNull(user, "user");
    checkUser(user);
    if (!own(packageName)) throw new PackageManager.NameNotFoundException("Package " + packageName + " not found for user " + user.getIdentifier());
    return pm().getApplicationInfo(packageName, flags);
  }

  public boolean isActivityEnabled(ComponentName component, UserHandle user) {
    checkUser(user);
    if (!own(component.getPackageName())) return false;
    try {
      ActivityInfo ai = pm().getActivityInfo(component, 0);
      int state = pm().getComponentEnabledSetting(component);
      if (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) return ai.enabled;
      return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    } catch (PackageManager.NameNotFoundException e) {
      return false;
    }
  }

  /** the shortcut host is the default launcher: not this app */
  public boolean hasShortcutHostPermission() { return false; }

  private static void ensureShortcutPermission() {
    throw new SecurityException("Caller can't access shortcut information");
  }

  public List<ShortcutInfo> getShortcuts(ShortcutQuery query, UserHandle user) {
    checkUser(user);
    ensureShortcutPermission();
    return null;
  }

  public void pinShortcuts(String packageName, List<String> shortcutIds, UserHandle user) {
    checkUser(user);
    ensureShortcutPermission();
  }

  public Drawable getShortcutIconDrawable(ShortcutInfo shortcut, int density) {
    if (shortcut.hasIconResource()) {
      try {
        return pm().getResourcesForApplication(shortcut.getPackage()).getDrawableForDensity(shortcut.getIconResourceId(), density);
      } catch (Exception e) {
        return null;
      }
    }
    android.graphics.drawable.Icon icon = shortcut.getIcon();
    return icon == null ? null : icon.loadDrawable(context());
  }

  public Drawable getShortcutBadgedIconDrawable(ShortcutInfo shortcut, int density) {
    Drawable d = getShortcutIconDrawable(shortcut, density);
    return d == null ? null : pm().getUserBadgedIcon(d, shortcut.getUserHandle());
  }

  public void startShortcut(String packageName, String shortcutId, Rect sourceBounds, Bundle startActivityOptions, UserHandle user) {
    checkUser(user);
    ensureShortcutPermission();
  }

  public void startShortcut(ShortcutInfo shortcut, Rect sourceBounds, Bundle startActivityOptions) {
    startShortcut(shortcut.getPackage(), shortcut.getId(), sourceBounds, startActivityOptions, shortcut.getUserHandle());
  }

  public void registerCallback(Callback callback) { registerCallback(callback, null); }

  public void registerCallback(Callback callback, Handler handler) {
    synchronized (mCallbacks) {
      if (callback == null) return;
      for (Object[] c : mCallbacks) if (c[0] == callback) return;
      mCallbacks.add(new Object[] {callback, handler != null ? handler : new Handler(context().getMainLooper())});
    }
  }

  public void unregisterCallback(Callback callback) {
    synchronized (mCallbacks) { mCallbacks.removeIf(c -> c[0] == callback); }
  }

  public void setArchiveCompatibility(ArchiveCompatibilityParams params) { }

  public void registerPackageInstallerSessionCallback(Executor executor, PackageInstaller.SessionCallback callback) {
    synchronized (mSessionCallbacks) { mSessionCallbacks.add(new Object[] {callback, executor}); }
  }

  public void unregisterPackageInstallerSessionCallback(PackageInstaller.SessionCallback callback) {
    synchronized (mSessionCallbacks) { mSessionCallbacks.removeIf(c -> c[0] == callback); }
  }

  public List<PackageInstaller.SessionInfo> getAllPackageInstallerSessions() { return new ArrayList<>(); }

  public PinItemRequest getPinItemRequest(Intent intent) { return intent.getParcelableExtra(EXTRA_PIN_ITEM_REQUEST); }

  public static class ArchiveCompatibilityParams {
    private boolean mEnableIconOverlay = true, mEnableUnarchivalConfirmation = true;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public ArchiveCompatibilityParams(a2w.Hidden hidden) { }
    public ArchiveCompatibilityParams() { this((a2w.Hidden) null); }
    public void setEnableIconOverlay(boolean enableIconOverlay) { mEnableIconOverlay = enableIconOverlay; }
    public void setEnableUnarchivalConfirmation(boolean enableUnarchivalConfirmation) { mEnableUnarchivalConfirmation = enableUnarchivalConfirmation; }
    /** @hide */ public boolean isEnableIconOverlay() { return mEnableIconOverlay; }
    /** @hide */ public boolean isEnableUnarchivalConfirmation() { return mEnableUnarchivalConfirmation; }
  }

  public static abstract class Callback {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Callback(a2w.Hidden hidden) { }
    public Callback() { this((a2w.Hidden) null); }
    public abstract void onPackageAdded(java.lang.String p0, android.os.UserHandle p1);
    public abstract void onPackageChanged(java.lang.String p0, android.os.UserHandle p1);
    public void onPackageLoadingProgressChanged(java.lang.String packageName, android.os.UserHandle user, float progress) { }
    public abstract void onPackageRemoved(java.lang.String p0, android.os.UserHandle p1);
    public abstract void onPackagesAvailable(java.lang.String[] p0, android.os.UserHandle p1, boolean p2);
    public void onPackagesSuspended(java.lang.String[] packageNames, android.os.UserHandle user) { }
    public void onPackagesSuspended(java.lang.String[] packageNames, android.os.UserHandle user, android.os.Bundle launcherExtras) {
      onPackagesSuspended(packageNames, user);
    }
    public abstract void onPackagesUnavailable(java.lang.String[] p0, android.os.UserHandle p1, boolean p2);
    public void onPackagesUnsuspended(java.lang.String[] packageNames, android.os.UserHandle user) { }
    public void onShortcutsChanged(java.lang.String packageName, java.util.List<android.content.pm.ShortcutInfo> shortcuts, android.os.UserHandle user) { }
  }

  /** a request from an app to pin a shortcut or widget (none arrive: no app pins through this launcher) */
  public static final class PinItemRequest implements android.os.Parcelable {
    public static final int REQUEST_TYPE_APPWIDGET = 2;
    public static final int REQUEST_TYPE_SHORTCUT = 1;
    private final int mRequestType;
    private final ShortcutInfo mShortcutInfo;
    private final AppWidgetProviderInfo mAppWidgetProviderInfo;
    private final Bundle mExtras;
    private boolean mAccepted;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public PinItemRequest(a2w.Hidden hidden) { this(REQUEST_TYPE_SHORTCUT, null, null, null); }

    /** @hide */
    public PinItemRequest(int requestType, ShortcutInfo shortcutInfo, AppWidgetProviderInfo appWidgetProviderInfo, Bundle extras) {
      mRequestType = requestType;
      mShortcutInfo = shortcutInfo;
      mAppWidgetProviderInfo = appWidgetProviderInfo;
      mExtras = extras;
    }

    public int getRequestType() { return mRequestType; }
    public ShortcutInfo getShortcutInfo() { return mShortcutInfo; }
    public AppWidgetProviderInfo getAppWidgetProviderInfo(Context context) { return mAppWidgetProviderInfo; }
    public Bundle getExtras() { return mExtras; }
    /** valid until accepted (the requester is gone when the page reloads) */
    public boolean isValid() { return !mAccepted; }
    public boolean accept(Bundle options) {
      if (mAccepted) throw new IllegalStateException("Request already accepted or canceled");
      mAccepted = true;
      return true;
    }
    public boolean accept() { return accept(null); }

    @Override public void writeToParcel(Parcel dest, int flags) {
      dest.writeInt(mRequestType);
      dest.writeParcelable(mShortcutInfo, flags);
      dest.writeParcelable(mAppWidgetProviderInfo, flags);
      dest.writeBundle(mExtras);
    }
    @Override public int describeContents() { return 0; }

    public static final Parcelable.Creator<PinItemRequest> CREATOR = new Parcelable.Creator<PinItemRequest>() {
      @Override public PinItemRequest createFromParcel(Parcel in) {
        int type = in.readInt();
        ShortcutInfo si = in.readParcelable(ShortcutInfo.class.getClassLoader());
        AppWidgetProviderInfo ai = in.readParcelable(AppWidgetProviderInfo.class.getClassLoader());
        return new PinItemRequest(type, si, ai, in.readBundle());
      }
      @Override public PinItemRequest[] newArray(int size) { return new PinItemRequest[size]; }
    };
  }

  /** what a launcher asks of the shortcut service */
  public static class ShortcutQuery {
    public static final int FLAG_GET_KEY_FIELDS_ONLY = 4;
    public static final int FLAG_MATCH_CACHED = 16;
    public static final int FLAG_MATCH_DYNAMIC = 1;
    public static final int FLAG_MATCH_MANIFEST = 8;
    public static final int FLAG_MATCH_PINNED = 2;
    public static final int FLAG_MATCH_PINNED_BY_ANY_LAUNCHER = 1024;
    long mChangedSince;
    String mPackage;
    List<String> mShortcutIds;
    List<LocusId> mLocusIds;
    ComponentName mActivity;
    int mQueryFlags;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public ShortcutQuery(a2w.Hidden hidden) { }
    public ShortcutQuery() { this((a2w.Hidden) null); }
    public ShortcutQuery setChangedSince(long changedSince) { mChangedSince = changedSince; return this; }
    public ShortcutQuery setPackage(String packageName) { mPackage = packageName; return this; }
    public ShortcutQuery setShortcutIds(List<String> shortcutIds) { mShortcutIds = shortcutIds; return this; }
    public ShortcutQuery setLocusIds(List<LocusId> locusIds) { mLocusIds = locusIds; return this; }
    public ShortcutQuery setActivity(ComponentName activity) { mActivity = activity; return this; }
    public ShortcutQuery setQueryFlags(int queryFlags) { mQueryFlags = queryFlags; return this; }
  }
}
