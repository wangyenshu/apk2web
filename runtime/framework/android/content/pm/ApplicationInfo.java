package android.content.pm;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Collections;
import java.util.Set;

/** The &lt;application&gt; of the manifest. */
public class ApplicationInfo extends PackageItemInfo implements Parcelable {
  public static final int CATEGORY_ACCESSIBILITY = 8;
  public static final int CATEGORY_AUDIO = 1;
  public static final int CATEGORY_GAME = 0;
  public static final int CATEGORY_IMAGE = 3;
  public static final int CATEGORY_MAPS = 6;
  public static final int CATEGORY_NEWS = 5;
  public static final int CATEGORY_PRODUCTIVITY = 7;
  public static final int CATEGORY_SOCIAL = 4;
  public static final int CATEGORY_UNDEFINED = -1;
  public static final int CATEGORY_VIDEO = 2;
  public static final int FLAG_ALLOW_BACKUP = 32768;
  public static final int FLAG_ALLOW_CLEAR_USER_DATA = 64;
  public static final int FLAG_ALLOW_TASK_REPARENTING = 32;
  public static final int FLAG_DEBUGGABLE = 2;
  public static final int FLAG_EXTERNAL_STORAGE = 262144;
  public static final int FLAG_EXTRACT_NATIVE_LIBS = 268435456;
  public static final int FLAG_FACTORY_TEST = 16;
  public static final int FLAG_FULL_BACKUP_ONLY = 67108864;
  public static final int FLAG_HARDWARE_ACCELERATED = 536870912;
  public static final int FLAG_HAS_CODE = 4;
  public static final int FLAG_INSTALLED = 8388608;
  public static final int FLAG_IS_DATA_ONLY = 16777216;
  public static final int FLAG_IS_GAME = 33554432;
  public static final int FLAG_KILL_AFTER_RESTORE = 65536;
  public static final int FLAG_LARGE_HEAP = 1048576;
  public static final int FLAG_MULTIARCH = -2147483648;
  public static final int FLAG_PERSISTENT = 8;
  public static final int FLAG_RESIZEABLE_FOR_SCREENS = 4096;
  public static final int FLAG_RESTORE_ANY_VERSION = 131072;
  public static final int FLAG_STOPPED = 2097152;
  public static final int FLAG_SUPPORTS_LARGE_SCREENS = 2048;
  public static final int FLAG_SUPPORTS_NORMAL_SCREENS = 1024;
  public static final int FLAG_SUPPORTS_RTL = 4194304;
  public static final int FLAG_SUPPORTS_SCREEN_DENSITIES = 8192;
  public static final int FLAG_SUPPORTS_SMALL_SCREENS = 512;
  public static final int FLAG_SUPPORTS_XLARGE_SCREENS = 524288;
  public static final int FLAG_SUSPENDED = 1073741824;
  public static final int FLAG_SYSTEM = 1;
  public static final int FLAG_TEST_ONLY = 256;
  public static final int FLAG_UPDATED_SYSTEM_APP = 128;
  public static final int FLAG_USES_CLEARTEXT_TRAFFIC = 134217728;
  public static final int FLAG_VM_SAFE_MODE = 16384;
  public static final int GWP_ASAN_ALWAYS = 1;
  public static final int GWP_ASAN_DEFAULT = -1;
  public static final int GWP_ASAN_NEVER = 0;
  public static final int MEMTAG_ASYNC = 1;
  public static final int MEMTAG_DEFAULT = -1;
  public static final int MEMTAG_OFF = 0;
  public static final int MEMTAG_SYNC = 2;
  public static final int RAW_EXTERNAL_STORAGE_ACCESS_DEFAULT = 0;
  public static final int RAW_EXTERNAL_STORAGE_ACCESS_NOT_REQUESTED = 2;
  public static final int RAW_EXTERNAL_STORAGE_ACCESS_REQUESTED = 1;
  public static final int ZEROINIT_DEFAULT = -1;
  public static final int ZEROINIT_DISABLED = 0;
  public static final int ZEROINIT_ENABLED = 1;
  /** (hidden) the backup rules: 0 none, -1 full backup off, else the XML resource; the data extraction rules' resource */
  public int fullBackupContent, dataExtractionRulesRes;
  public String taskAffinity, permission, processName, className, manageSpaceActivityName, backupAgentName, appComponentFactory, sourceDir,
      publicSourceDir, dataDir, deviceProtectedDataDir, nativeLibraryDir, compileSdkVersionCodename;
  public String[] splitNames, splitSourceDirs, splitPublicSourceDirs, sharedLibraryFiles;
  public int descriptionRes, theme, flags, requiresSmallestWidthDp, compatibleWidthLimitDp, largestWidthLimitDp, uid = 10042,
      minSdkVersion = 1, targetSdkVersion = 19, compileSdkVersion, uiOptions, category = CATEGORY_UNDEFINED;
  public a2w.jdk.util.UUID storageUuid;
  /** @hide the manifest's android:networkSecurityConfig (0: none) */
  public int networkSecurityConfigRes;
  /** @hide */
  public int targetSandboxVersion = 1;
  /** @hide */
  public boolean isInstantApp() { return false; }
  /** @hide */
  public boolean isPrivilegedApp() { return (flags & FLAG_SYSTEM) != 0; }
  /** @hide */
  public boolean isSystemApp() { return (flags & FLAG_SYSTEM) != 0; }
  public boolean enabled = true;
  public ApplicationInfo() {}
  public ApplicationInfo(ApplicationInfo orig) {
    super(orig);
    taskAffinity = orig.taskAffinity; permission = orig.permission; processName = orig.processName; className = orig.className;
    manageSpaceActivityName = orig.manageSpaceActivityName; backupAgentName = orig.backupAgentName; appComponentFactory = orig.appComponentFactory;
    fullBackupContent = orig.fullBackupContent; dataExtractionRulesRes = orig.dataExtractionRulesRes;
    sourceDir = orig.sourceDir; publicSourceDir = orig.publicSourceDir; dataDir = orig.dataDir; deviceProtectedDataDir = orig.deviceProtectedDataDir;
    nativeLibraryDir = orig.nativeLibraryDir; compileSdkVersionCodename = orig.compileSdkVersionCodename; splitNames = orig.splitNames;
    splitSourceDirs = orig.splitSourceDirs; splitPublicSourceDirs = orig.splitPublicSourceDirs; sharedLibraryFiles = orig.sharedLibraryFiles;
    descriptionRes = orig.descriptionRes; theme = orig.theme; flags = orig.flags; requiresSmallestWidthDp = orig.requiresSmallestWidthDp;
    compatibleWidthLimitDp = orig.compatibleWidthLimitDp; largestWidthLimitDp = orig.largestWidthLimitDp; uid = orig.uid;
    minSdkVersion = orig.minSdkVersion; targetSdkVersion = orig.targetSdkVersion; compileSdkVersion = orig.compileSdkVersion;
    uiOptions = orig.uiOptions; category = orig.category; storageUuid = orig.storageUuid; enabled = orig.enabled;
    networkSecurityConfigRes = orig.networkSecurityConfigRes; targetSandboxVersion = orig.targetSandboxVersion;
  }
  private ApplicationInfo(Parcel in) {
    super(in);
    taskAffinity = in.readString(); permission = in.readString(); processName = in.readString(); className = in.readString();
    manageSpaceActivityName = in.readString(); backupAgentName = in.readString(); appComponentFactory = in.readString();
    sourceDir = in.readString(); publicSourceDir = in.readString(); dataDir = in.readString(); deviceProtectedDataDir = in.readString();
    nativeLibraryDir = in.readString(); compileSdkVersionCodename = in.readString(); splitNames = in.createStringArray();
    splitSourceDirs = in.createStringArray(); splitPublicSourceDirs = in.createStringArray(); sharedLibraryFiles = in.createStringArray();
    descriptionRes = in.readInt(); theme = in.readInt(); flags = in.readInt(); requiresSmallestWidthDp = in.readInt();
    compatibleWidthLimitDp = in.readInt(); largestWidthLimitDp = in.readInt(); uid = in.readInt(); minSdkVersion = in.readInt();
    targetSdkVersion = in.readInt(); compileSdkVersion = in.readInt(); uiOptions = in.readInt(); category = in.readInt();
    String u = in.readString();
    storageUuid = u == null ? null : a2w.jdk.util.UUID.fromString(u);
    enabled = in.readInt() != 0;
  }
  private static ApplicationInfo app;
  /** the converted app's own application info, from its manifest */
  public static ApplicationInfo app() {
    if (app == null) {
      ApplicationInfo a = new ApplicationInfo();
      a.packageName = a.processName = a2w.Res.pkg();
      a.sourceDir = a.publicSourceDir = "/data/app/" + a.packageName + ".apk";
      a.dataDir = "/data/data/" + a.packageName;
      a.deviceProtectedDataDir = "/data/user_de/0/" + a.packageName;
      a.nativeLibraryDir = a.dataDir + "/lib";
      a.flags = FLAG_HAS_CODE | FLAG_INSTALLED | FLAG_ALLOW_BACKUP | FLAG_SUPPORTS_SMALL_SCREENS | FLAG_SUPPORTS_NORMAL_SCREENS
          | FLAG_SUPPORTS_LARGE_SCREENS | FLAG_SUPPORTS_XLARGE_SCREENS | FLAG_RESIZEABLE_FOR_SCREENS | FLAG_SUPPORTS_SCREEN_DENSITIES
          | ("1".equals(a2w.Host.config("debug")) ? FLAG_DEBUGGABLE : 0);
      a.metaData = PackageManager.metaBundle(a2w.Res.metaJoined("application", null));
      // the modules and asset packs merged into the APK, as bundletool's standalone APKs name them (Google's Play
      // libraries find them installed)
      String fused = a2w.Host.config("fusedModules");
      if (fused != null) {   // (with those the manifest names, as a universal APK's does)
        if (a.metaData == null) a.metaData = new android.os.Bundle();
        String had = a.metaData.getString("com.android.dynamic.apk.fused.modules");
        java.util.LinkedHashSet<String> all = new java.util.LinkedHashSet<>();
        for (String n : ((had == null ? "" : had) + "," + fused).split(",")) if (!n.trim().isEmpty()) all.add(n.trim());
        a.metaData.putString("com.android.dynamic.apk.fused.modules", String.join(",", all));
      }
      a.className = a2w.Res.application();
      a.minSdkVersion = a2w.Res.minSdk();
      a.targetSdkVersion = a2w.Res.targetSdk() > 0 ? a2w.Res.targetSdk() : a2w.Res.deviceSdk();  // the manifest's level
      String label = a2w.Res.appLabelRef(), icon = a2w.Res.appIconRef();
      if (a2w.Values.isRef(label)) a.labelRes = a2w.Values.refId(label); else if (!label.isEmpty()) a.nonLocalizedLabel = label;
      if (a2w.Values.isRef(icon)) a.icon = a2w.Values.refId(icon);
      if (a2w.Values.isRef(a2w.Res.appTheme())) a.theme = a2w.Values.refId(a2w.Res.appTheme());
      a.permission = a2w.Res.appAttr("permission");
      String aff = a2w.Res.appAttr("taskAffinity");
      a.taskAffinity = aff == null ? a.packageName : aff.isEmpty() ? null : aff;
      String proc = a2w.Res.appAttr("process");
      if (proc != null) a.processName = proc.startsWith(":") ? a.packageName + proc : proc;
      a.descriptionRes = PackageManager.ref(a2w.Res.appAttr("description"));
      a.logo = PackageManager.ref(a2w.Res.appAttr("logo"));
      a.banner = PackageManager.ref(a2w.Res.appAttr("banner"));
      a.uiOptions = "splitActionBarWhenNarrow".equals(a2w.Res.appAttr("uiOptions")) ? ActivityInfo.UIOPTION_SPLIT_ACTION_BAR_WHEN_NARROW : 0;
      a.backupAgentName = qualified(a.packageName, a2w.Res.appAttr("backupAgent"));
      // backup flags (allowBackup and killAfterRestore default to true)
      if (!PackageManager.bool(a2w.Res.appAttr("allowBackup"), true)) a.flags &= ~FLAG_ALLOW_BACKUP;
      if (PackageManager.bool(a2w.Res.appAttr("killAfterRestore"), true)) a.flags |= FLAG_KILL_AFTER_RESTORE;
      if (PackageManager.bool(a2w.Res.appAttr("restoreAnyVersion"), false)) a.flags |= FLAG_RESTORE_ANY_VERSION;
      if (PackageManager.bool(a2w.Res.appAttr("fullBackupOnly"), false)) a.flags |= FLAG_FULL_BACKUP_ONLY;
      // backup rules: fullBackupContent "false" is -1, an XML resource its id; dataExtractionRules an XML resource
      String fbc = a2w.Res.appAttr("fullBackupContent");
      a.fullBackupContent = "false".equals(fbc) ? -1 : PackageManager.ref(fbc);
      a.dataExtractionRulesRes = PackageManager.ref(a2w.Res.appAttr("dataExtractionRules"));
      a.manageSpaceActivityName = qualified(a.packageName, a2w.Res.appAttr("manageSpaceActivity"));
      a.appComponentFactory = qualified(a.packageName, a2w.Res.appAttr("appComponentFactory"));
      a.category = PackageManager.indexOf(a2w.Res.appAttr("appCategory"),
          new String[] {"game", "audio", "video", "image", "social", "news", "maps", "productivity", "accessibility"}, CATEGORY_UNDEFINED);
      a.enabled = PackageManager.bool(a2w.Res.appAttr("enabled"), true);
      a.requiresSmallestWidthDp = PackageManager.intOf(a2w.Res.appAttr("requiresSmallestWidthDp"), 0);
      a.compatibleWidthLimitDp = PackageManager.intOf(a2w.Res.appAttr("compatibleWidthLimitDp"), 0);
      a.largestWidthLimitDp = PackageManager.intOf(a2w.Res.appAttr("largestWidthLimitDp"), 0);
      a.compileSdkVersion = a2w.Res.deviceSdk();
      // the network security config, and cleartext traffic (by default allowed below API 28), as PackageParser reads them
      a.networkSecurityConfigRes = PackageManager.ref(a2w.Res.appAttr("networkSecurityConfig"));
      if (PackageManager.bool(a2w.Res.appAttr("usesCleartextTraffic"), a.targetSdkVersion < 28)) a.flags |= FLAG_USES_CLEARTEXT_TRAFFIC;
      a.targetSandboxVersion = PackageManager.intOf(a2w.Res.appAttr("targetSandboxVersion"), 1);
      String[] libs = a2w.Res.libraries();
      if (libs.length > 0) {
        a.sharedLibraryFiles = new String[libs.length];
        for (int i = 0; i < libs.length; i++) a.sharedLibraryFiles[i] = "/system/framework/" + libs[i] + ".jar";
      }
      app = a;
    }
    return app;
  }
  /** @hide the manifest's android:localeConfig (LocaleConfig) */
  public int getLocaleConfigRes() { return a2w.Res.pkg().equals(packageName) ? PackageManager.ref(a2w.Res.appAttr("localeConfig")) : 0; }
  private static String qualified(String pkg, String cls) {
    if (cls == null || cls.isEmpty()) return null;
    return cls.startsWith(".") ? pkg + cls : cls.indexOf('.') < 0 ? pkg + "." + cls : cls;
  }
  /** the label of a {@link #category} */
  public static CharSequence getCategoryTitle(android.content.Context context, int category) {
    switch (category) {
      case CATEGORY_GAME: return "Games";
      case CATEGORY_AUDIO: return "Music & audio";
      case CATEGORY_VIDEO: return "Movies & video";
      case CATEGORY_IMAGE: return "Photos & images";
      case CATEGORY_SOCIAL: return "Social & communication";
      case CATEGORY_NEWS: return "News & magazines";
      case CATEGORY_MAPS: return "Maps & navigation";
      case CATEGORY_PRODUCTIVITY: return "Productivity";
      case CATEGORY_ACCESSIBILITY: return "Accessibility";
      default: return null;
    }
  }
  @Override public CharSequence loadLabel(PackageManager pm) { return pm.getApplicationLabel(this); }
  @Override ApplicationInfo a2w$app() { return this; }
  public CharSequence loadDescription(PackageManager pm) {
    if (descriptionRes == 0) return null;
    try { return pm.ctx.getResources().getText(descriptionRes); } catch (RuntimeException e) { return null; }
  }
  public int getRequestRawExternalStorageAccess() { return RAW_EXTERNAL_STORAGE_ACCESS_DEFAULT; }
  public boolean isVirtualPreload() { return false; }
  public boolean isProfileableByShell() { return (flags & FLAG_DEBUGGABLE) != 0; }
  public boolean isProfileable() { return true; }
  public boolean areAttributionsUserVisible() { return false; }
  public boolean isResourceOverlay() { return false; }
  public int getGwpAsanMode() { return GWP_ASAN_DEFAULT; }
  public int getMemtagMode() { return MEMTAG_DEFAULT; }
  public int getNativeHeapZeroInitialized() { return ZEROINIT_DEFAULT; }
  public Set<String> getKnownActivityEmbeddingCerts() { return Collections.emptySet(); }
  public void dump(android.util.Printer pw, String prefix) {
    dumpFront(pw, prefix);
    if (className != null) pw.println(prefix + "className=" + className);
    if (permission != null) pw.println(prefix + "permission=" + permission);
    pw.println(prefix + "processName=" + processName);
    pw.println(prefix + "taskAffinity=" + taskAffinity);
    pw.println(prefix + "uid=" + uid + " flags=0x" + Integer.toHexString(flags) + " theme=0x" + Integer.toHexString(theme));
    pw.println(prefix + "sourceDir=" + sourceDir);
    pw.println(prefix + "dataDir=" + dataDir);
    pw.println(prefix + "enabled=" + enabled + " minSdkVersion=" + minSdkVersion + " targetSdkVersion=" + targetSdkVersion);
    dumpBack(pw, prefix);
  }
  @Override public String toString() { return "ApplicationInfo{" + Integer.toHexString(System.identityHashCode(this)) + " " + (nonLocalizedLabel != null ? nonLocalizedLabel : packageName) + "}"; }
  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int parcelableFlags) {
    super.writeToParcel(dest, parcelableFlags);
    dest.writeString(taskAffinity); dest.writeString(permission); dest.writeString(processName); dest.writeString(className);
    dest.writeString(manageSpaceActivityName); dest.writeString(backupAgentName); dest.writeString(appComponentFactory); dest.writeString(sourceDir);
    dest.writeString(publicSourceDir); dest.writeString(dataDir); dest.writeString(deviceProtectedDataDir); dest.writeString(nativeLibraryDir);
    dest.writeString(compileSdkVersionCodename); dest.writeStringArray(splitNames); dest.writeStringArray(splitSourceDirs);
    dest.writeStringArray(splitPublicSourceDirs); dest.writeStringArray(sharedLibraryFiles); dest.writeInt(descriptionRes); dest.writeInt(theme);
    dest.writeInt(flags); dest.writeInt(requiresSmallestWidthDp); dest.writeInt(compatibleWidthLimitDp); dest.writeInt(largestWidthLimitDp);
    dest.writeInt(uid); dest.writeInt(minSdkVersion); dest.writeInt(targetSdkVersion); dest.writeInt(compileSdkVersion); dest.writeInt(uiOptions);
    dest.writeInt(category); dest.writeString(storageUuid == null ? null : storageUuid.toString()); dest.writeInt(enabled ? 1 : 0);
  }
  public static final android.os.Parcelable.Creator<ApplicationInfo> CREATOR = new android.os.Parcelable.Creator<ApplicationInfo>() {
    @Override public ApplicationInfo createFromParcel(Parcel in) { return new ApplicationInfo(in); }
    @Override public ApplicationInfo[] newArray(int size) { return new ApplicationInfo[size]; }
  };

  /** AOSP's: orders by the application label, as a Collator for the default locale compares */
  public static class DisplayNameComparator implements java.util.Comparator<ApplicationInfo> {
    private final a2w.jdk.text.Collator sCollator = a2w.jdk.text.Collator.getInstance();
    private final PackageManager mPM;
    public DisplayNameComparator(PackageManager pm) { mPM = pm; }
    public final int compare(ApplicationInfo aa, ApplicationInfo ab) {
      CharSequence sa = mPM.getApplicationLabel(aa);
      if (sa == null) sa = aa.packageName;
      CharSequence sb = mPM.getApplicationLabel(ab);
      if (sb == null) sb = ab.packageName;
      return sCollator.compare(sa.toString(), sb.toString());
    }
  }
}
