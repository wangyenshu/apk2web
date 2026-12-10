package a2w;

import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ComponentInfo;
import android.content.pm.FeatureInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import android.content.pm.ProviderInfo;
import android.content.pm.ServiceInfo;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.zip.ZipEntry;
import a2w.jdk.util.zip.ZipFile;

/**
 * An APK file read in the page (PackageManager.getPackageArchiveInfo, PackageInstaller): AndroidManifest.xml from its
 * binary XML, values from resources.arsc (a label, an icon's file in the archive), and the signers (ApkSigning). Only
 * the app's own package is ever installed, so this is all an archive gives.
 */
public final class ApkArchive {
  public static final int ANDROID_LABEL = 0x01010001, ANDROID_ICON = 0x01010002, ANDROID_NAME = 0x01010003,
      ANDROID_PERMISSION = 0x01010006, ANDROID_EXPORTED = 0x01010010, ANDROID_ENABLED = 0x0101000e,
      ANDROID_DEBUGGABLE = 0x0101000f, ANDROID_PROCESS = 0x01010011, ANDROID_TASK_AFFINITY = 0x01010012,
      ANDROID_THEME = 0x01010000, ANDROID_AUTHORITIES = 0x01010018, ANDROID_MIN_SDK = 0x0101020c,
      ANDROID_VERSION_CODE = 0x0101021b, ANDROID_VERSION_NAME = 0x0101021c, ANDROID_TARGET_SDK = 0x01010270,
      ANDROID_MAX_SDK = 0x01010271, ANDROID_INSTALL_LOCATION = 0x010102b7, ANDROID_SHARED_USER_ID = 0x0101000b,
      ANDROID_SHARED_USER_LABEL = 0x01010261, ANDROID_HAS_CODE = 0x0101000c, ANDROID_ALLOW_BACKUP = 0x01010280,
      ANDROID_LARGE_HEAP = 0x0101035a, ANDROID_TEST_ONLY = 0x01010272, ANDROID_EXTRACT_NATIVE_LIBS = 0x010104ea,
      ANDROID_USES_CLEARTEXT = 0x010104ec, ANDROID_MULTI_ARCH = 0x0101036c, ANDROID_IS_FEATURE_SPLIT = 0x0101055b,
      ANDROID_VERSION_CODE_MAJOR = 0x01010576, ANDROID_COMPILE_SDK = 0x01010572, ANDROID_PROTECTION_LEVEL = 0x01010009,
      ANDROID_REQUIRED = 0x0101028e, ANDROID_GL_ES_VERSION = 0x01010281, ANDROID_SUPPORTS_RTL = 0x010103af,
      ANDROID_DESCRIPTION = 0x01010020, ANDROID_LOGO = 0x010102be, ANDROID_BANNER = 0x010103f2,
      ANDROID_PERMISSION_GROUP = 0x0101000a, ANDROID_IS_SPLIT_REQUIRED = 0x01010591;
  static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";

  // ---------------------------------------------------------------- binary XML

  /** an attribute: its android: resource id (0 for others), name, the typed value and its string */
  public static final class Attr {
    public String ns, name, raw;
    public int resId, type, data;
  }

  /** an element of a binary XML document */
  public static final class Node {
    public final String name;
    public String ns;
    public int line;
    public final List<Attr> attrs = new ArrayList<>();
    public final List<Node> children = new ArrayList<>();
    Node(String name) { this.name = name; }

    /** the attribute by its android: id, or by name when the archive has no resource map for it */
    public Attr attr(int resId, String name) {
      for (Attr a : attrs) if (resId != 0 && a.resId == resId) return a;
      for (Attr a : attrs) if (a.resId == 0 && name.equals(a.name) && (a.ns == null || a.ns.isEmpty() || ANDROID_NS.equals(a.ns))) return a;
      return null;
    }
    /** a plain (no namespace) attribute */
    public String plain(String name) {
      for (Attr a : attrs) if (name.equals(a.name) && (a.ns == null || a.ns.isEmpty())) return a.type == 3 || a.raw != null ? a.raw : String.valueOf(a.data);
      return null;
    }
    public String string(int resId, String name) {
      Attr a = attr(resId, name);
      if (a == null) return null;
      if (a.type == 3) return a.raw;
      if (a.raw != null) return a.raw;
      if (a.type >= 0x10 && a.type <= 0x11) return Integer.toString(a.data);
      return null;
    }
    public int integer(int resId, String name, int def) {
      Attr a = attr(resId, name);
      if (a == null) return def;
      if (a.type >= 0x10 && a.type <= 0x1f) return a.data;
      if (a.type == 3 && a.raw != null) {
        try { return Integer.decode(a.raw.trim()); } catch (NumberFormatException e) { return def; }
      }
      return def;
    }
    public boolean bool(int resId, String name, boolean def) {
      Attr a = attr(resId, name);
      if (a == null) return def;
      if (a.type == 0x12 || (a.type >= 0x10 && a.type <= 0x11)) return a.data != 0;
      if (a.type == 3 && a.raw != null) return Boolean.parseBoolean(a.raw.trim());
      return def;
    }
    /** a reference's resource id (0 when the attribute is not a reference) */
    public int ref(int resId, String name) {
      Attr a = attr(resId, name);
      return a != null && a.type == 1 ? a.data : 0;
    }
    public List<Node> all(String child) {
      List<Node> r = new ArrayList<>();
      for (Node n : children) if (n.name.equals(child)) r.add(n);
      return r;
    }
    public Node first(String child) {
      for (Node n : children) if (n.name.equals(child)) return n;
      return null;
    }
  }

  private static int u16(ByteBuffer b, int p) { return b.getShort(p) & 0xffff; }

  static String[] stringPool(ByteBuffer b, int p) {
    int hs = u16(b, p + 2), count = b.getInt(p + 8), flags = b.getInt(p + 16), start = b.getInt(p + 20);
    boolean utf8 = (flags & 0x100) != 0;
    String[] r = new String[count];
    byte[] a = b.array();
    for (int i = 0; i < count; i++) {
      try {
        int off = p + start + b.getInt(p + hs + 4 * i);
        if (utf8) {
          off += (a[off] & 0x80) != 0 ? 2 : 1;   // the length in UTF-16 units
          int len = a[off] & 0xff;
          if ((len & 0x80) != 0) {
            len = ((len & 0x7f) << 8) | (a[off + 1] & 0xff);
            off += 2;
          } else {
            off += 1;
          }
          r[i] = new String(a, off, len, StandardCharsets.UTF_8);
        } else {
          int len = u16(b, off);
          if ((len & 0x8000) != 0) {
            len = ((len & 0x7fff) << 16) | u16(b, off + 2);
            off += 4;
          } else {
            off += 2;
          }
          char[] c = new char[len];
          for (int j = 0; j < len; j++) c[j] = b.getChar(off + 2 * j);
          r[i] = new String(c);
        }
      } catch (RuntimeException e) {
        r[i] = null;
      }
    }
    return r;
  }

  private static String str(String[] pool, int i) { return pool != null && i >= 0 && i < pool.length ? pool[i] : null; }

  /** a binary XML document (AAPT's ResXMLTree) as elements */
  public static Node parseXml(byte[] bytes) throws IOException {
    ByteBuffer b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
    if (bytes.length < 8 || u16(b, 0) != 0x0003) throw new IOException("not a binary XML file");
    int end = Math.min(bytes.length, b.getInt(4));
    String[] strings = null;
    int[] resMap = new int[0];
    Deque<Node> stack = new ArrayDeque<>();
    Node root = null;
    int p = u16(b, 2);
    while (p + 8 <= end) {
      int type = u16(b, p), hs = u16(b, p + 2), size = b.getInt(p + 4);
      if (size < 8 || p + size > end) throw new IOException("a broken chunk at " + p);
      if (type == 0x0001) {
        strings = stringPool(b, p);
      } else if (type == 0x0180) {
        resMap = new int[(size - hs) / 4];
        for (int i = 0; i < resMap.length; i++) resMap[i] = b.getInt(p + hs + 4 * i);
      } else if (type == 0x0102) {
        int ext = p + hs;
        Node n = new Node(String.valueOf(str(strings, b.getInt(ext + 4))));
        n.ns = str(strings, b.getInt(ext));
        n.line = b.getInt(p + 8);
        int attrStart = u16(b, ext + 8), attrSize = u16(b, ext + 10), count = u16(b, ext + 12);
        for (int i = 0; i < count; i++) {
          int a = ext + attrStart + i * attrSize;
          Attr at = new Attr();
          at.ns = str(strings, b.getInt(a));
          int nameIdx = b.getInt(a + 4);
          at.name = String.valueOf(str(strings, nameIdx));
          at.resId = nameIdx >= 0 && nameIdx < resMap.length ? resMap[nameIdx] : 0;
          at.raw = str(strings, b.getInt(a + 8));
          at.type = b.get(a + 15) & 0xff;
          at.data = b.getInt(a + 16);
          if (at.type == 3 && at.raw == null) at.raw = str(strings, at.data);
          n.attrs.add(at);
        }
        if (stack.isEmpty()) {
          if (root == null) root = n;
        } else {
          stack.peek().children.add(n);
        }
        stack.push(n);
      } else if (type == 0x0103) {
        if (!stack.isEmpty()) stack.pop();
      }
      p += size;
    }
    if (root == null) throw new IOException("no root element");
    return root;
  }

  // ---------------------------------------------------------------- the archive

  public final File file;
  public final Node manifest;
  private byte[] arsc;
  private boolean arscRead;

  private ApkArchive(File file, Node manifest) {
    this.file = file;
    this.manifest = manifest;
  }

  static byte[] readAll(InputStream in) throws IOException {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    byte[] buf = new byte[16384];
    for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
    in.close();
    return o.toByteArray();
  }

  /** an entry of the archive, or null */
  public byte[] entry(String name) {
    try (ZipFile z = new ZipFile(file)) {
      ZipEntry e = z.getEntry(name);
      return e == null ? null : readAll(z.getInputStream(e));
    } catch (IOException | RuntimeException e) {
      return null;
    }
  }

  /** reads an APK; IOException when it is not one (no zip, no binary manifest, no package name) */
  public static ApkArchive open(File file) throws IOException {
    if (file == null || !file.isFile()) throw new IOException("No such file: " + file);
    byte[] m;
    try (ZipFile z = new ZipFile(file)) {
      ZipEntry e = z.getEntry("AndroidManifest.xml");
      if (e == null) throw new IOException("Failed to parse " + file + ": no AndroidManifest.xml");
      m = readAll(z.getInputStream(e));
    } catch (RuntimeException e) {
      throw new IOException("Failed to parse " + file + ": " + e, e);
    }
    Node root = parseXml(m);
    if (!"manifest".equals(root.name)) throw new IOException("No <manifest> tag in " + file);
    if (root.plain("package") == null || root.plain("package").isEmpty()) throw new IOException("<manifest> has no package in " + file);
    return new ApkArchive(file, root);
  }

  public String packageName() { return manifest.plain("package"); }
  public String splitName() { return manifest.plain("split"); }
  public long longVersionCode() {
    return ((long) manifest.integer(ANDROID_VERSION_CODE_MAJOR, "versionCodeMajor", 0) << 32)
        | (manifest.integer(ANDROID_VERSION_CODE, "versionCode", 0) & 0xffffffffL);
  }
  public int minSdk() {
    Node s = manifest.first("uses-sdk");
    return s == null ? 1 : sdk(s, ANDROID_MIN_SDK, "minSdkVersion", 1);
  }
  public int targetSdk() {
    Node s = manifest.first("uses-sdk");
    return s == null ? minSdk() : sdk(s, ANDROID_TARGET_SDK, "targetSdkVersion", minSdk());
  }
  /** a code name (a preview's) counts as the next level */
  private static int sdk(Node n, int id, String name, int def) {
    Attr a = n.attr(id, name);
    if (a == null) return def;
    if (a.type == 3) {
      try { return Integer.parseInt(a.raw.trim()); } catch (NumberFormatException e) { return 10000; }
    }
    return a.data;
  }
  public int installLocation() { return manifest.integer(ANDROID_INSTALL_LOCATION, "installLocation", -1); }

  // ---------------------------------------------------------------- resources.arsc

  private synchronized byte[] arsc() {
    if (!arscRead) {
      arscRead = true;
      arsc = entry("resources.arsc");
    }
    return arsc;
  }

  /** the values of a resource in every configuration: {density, dataType, data, string} */
  private List<Object[]> values(int resId) {
    List<Object[]> r = new ArrayList<>();
    byte[] a = arsc();
    if (a == null || a.length < 12) return r;
    ByteBuffer b = ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN);
    if (u16(b, 0) != 0x0002) return r;
    try {
      String[] global = null;
      int p = u16(b, 2), end = Math.min(a.length, b.getInt(4));
      int pkgId = resId >>> 24, typeId = (resId >> 16) & 0xff, entry = resId & 0xffff;
      while (p + 8 <= end) {
        int type = u16(b, p), hs = u16(b, p + 2), size = b.getInt(p + 4);
        if (size < 8) break;
        if (type == 0x0001) global = stringPool(b, p);
        else if (type == 0x0200 && b.getInt(p + 8) == pkgId) {
          int q = p + hs, pend = p + size;
          while (q + 8 <= pend) {
            int t = u16(b, q), ths = u16(b, q + 2), tsize = b.getInt(q + 4);
            if (tsize < 8) break;
            if (t == 0x0201 && (b.get(q + 8) & 0xff) == typeId) {
              int flags = b.get(q + 9) & 0xff, count = b.getInt(q + 12), entriesStart = b.getInt(q + 16);
              int cfg = q + 20, density = u16(b, cfg + 14);
              int off = -1;
              if ((flags & 0x01) != 0) {   // sparse: (index, offset / 4)
                for (int i = 0; i < count; i++) {
                  if (u16(b, q + ths + 4 * i) == entry) { off = u16(b, q + ths + 4 * i + 2) * 4; break; }
                }
              } else if (entry < count) {
                if ((flags & 0x02) != 0) {
                  int o = u16(b, q + ths + 2 * entry);
                  off = o == 0xffff ? -1 : o * 4;
                } else {
                  off = b.getInt(q + ths + 4 * entry);
                }
              }
              if (off >= 0) {
                int e = q + entriesStart + off;
                int eflags = u16(b, e + 2);
                int dataType, data;
                if ((eflags & 0x08) != 0) {   // compact
                  dataType = (eflags >> 8) & 0xff;
                  data = b.getInt(e + 4);
                } else if ((eflags & 0x01) == 0) {
                  int v = e + u16(b, e);
                  dataType = b.get(v + 3) & 0xff;
                  data = b.getInt(v + 4);
                } else {
                  dataType = -1;
                  data = 0;
                }
                boolean isDefault = true;
                int cfgSize = Math.min(b.getInt(cfg), tsize - 20);
                for (int i = 4; i < cfgSize; i++) if (b.get(cfg + i) != 0) { isDefault = false; break; }
                if (dataType >= 0) r.add(new Object[] {isDefault ? -1 : density, dataType, data, dataType == 3 ? str(global, data) : null});
              }
            }
            q += tsize;
          }
        }
        p += size;
      }
    } catch (RuntimeException e) {
      // a broken table: what was found
    }
    return r;
  }

  /** a string resource's default value (following references) */
  public String string(int resId) {
    for (int depth = 0; depth < 8 && resId != 0; depth++) {
      List<Object[]> v = values(resId);
      Object[] pick = null;
      for (Object[] x : v) if ((Integer) x[0] == -1) { pick = x; break; }
      if (pick == null && !v.isEmpty()) pick = v.get(0);
      if (pick == null) return null;
      int type = (Integer) pick[1];
      if (type == 3) return (String) pick[3];
      if (type == 1) { resId = (Integer) pick[2]; continue; }
      if (type >= 0x10 && type <= 0x11) return Integer.toString((Integer) pick[2]);
      return null;
    }
    return null;
  }

  /** a drawable resource's bitmap file in the archive (the densest PNG, WebP or JPEG; adaptive icons have none) */
  public byte[] image(int resId) {
    String best = null;
    int bestDensity = -2;
    for (int depth = 0; depth < 8 && resId != 0; depth++) {
      int next = 0;
      for (Object[] x : values(resId)) {
        int type = (Integer) x[1];
        if (type == 1 && next == 0) next = (Integer) x[2];
        String s = (String) x[3];
        if (s == null) continue;
        String l = s.toLowerCase(java.util.Locale.ROOT);
        if (!(l.endsWith(".png") || l.endsWith(".webp") || l.endsWith(".jpg") || l.endsWith(".jpeg"))) continue;
        int d = (Integer) x[0];
        if (d == 0xffff || d == 0xfffe) d = -1;   // any / none
        if (d > bestDensity) { bestDensity = d; best = s; }
      }
      if (best != null) return entry(best);
      resId = next;
    }
    return null;
  }

  // ---------------------------------------------------------------- PackageInfo

  private String className(String n) {
    if (n == null || n.isEmpty()) return null;
    if (n.startsWith(".")) return packageName() + n;
    return n.indexOf('.') < 0 ? packageName() + "." + n : n;
  }

  private void label(android.content.pm.PackageItemInfo i, Node n) {
    i.labelRes = n.ref(ANDROID_LABEL, "label");
    if (i.labelRes == 0) i.nonLocalizedLabel = n.string(ANDROID_LABEL, "label");
    i.icon = n.ref(ANDROID_ICON, "icon");
    i.logo = n.ref(ANDROID_LOGO, "logo");
    i.banner = n.ref(ANDROID_BANNER, "banner");
  }

  private void component(ComponentInfo c, Node n, ApplicationInfo app, boolean exportedByFilter) {
    c.name = className(n.string(ANDROID_NAME, "name"));
    c.packageName = app.packageName;
    c.applicationInfo = app;
    label(c, n);
    c.enabled = n.bool(ANDROID_ENABLED, "enabled", true);
    c.exported = n.bool(ANDROID_EXPORTED, "exported", exportedByFilter && !n.all("intent-filter").isEmpty());
    String proc = n.string(ANDROID_PROCESS, "process");
    c.processName = proc == null ? app.processName : proc.startsWith(":") ? app.packageName + proc : proc;
  }

  /** the archive as PackageManager.getPackageArchiveInfo gives it (flags: the GET_ flags) */
  public PackageInfo packageInfo(int flags) {
    PackageInfo p = new PackageInfo();
    p.packageName = packageName();
    p.setLongVersionCode(longVersionCode());
    p.versionName = manifest.string(ANDROID_VERSION_NAME, "versionName");
    p.sharedUserId = manifest.string(ANDROID_SHARED_USER_ID, "sharedUserId");
    p.sharedUserLabel = manifest.ref(ANDROID_SHARED_USER_LABEL, "sharedUserLabel");
    p.installLocation = installLocation();
    if (splitName() != null) p.splitNames = new String[] {splitName()};

    Node appNode = manifest.first("application");
    ApplicationInfo app = new ApplicationInfo();
    app.packageName = p.packageName;
    app.minSdkVersion = minSdk();
    app.targetSdkVersion = targetSdk();
    app.compileSdkVersion = manifest.integer(ANDROID_COMPILE_SDK, "compileSdkVersion", 0);
    app.sourceDir = app.publicSourceDir = file.getPath();
    app.processName = p.packageName;
    app.enabled = true;
    app.flags = ApplicationInfo.FLAG_HAS_CODE | ApplicationInfo.FLAG_ALLOW_BACKUP | ApplicationInfo.FLAG_EXTRACT_NATIVE_LIBS;
    if (app.targetSdkVersion < 28) app.flags |= ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC;
    if (appNode != null) {
      app.name = className(appNode.string(ANDROID_NAME, "name"));
      app.className = app.name;
      label(app, appNode);
      app.theme = appNode.ref(ANDROID_THEME, "theme");
      app.descriptionRes = appNode.ref(ANDROID_DESCRIPTION, "description");
      app.permission = appNode.string(ANDROID_PERMISSION, "permission");
      String proc = appNode.string(ANDROID_PROCESS, "process");
      if (proc != null) app.processName = proc.startsWith(":") ? p.packageName + proc : proc;
      app.taskAffinity = appNode.string(ANDROID_TASK_AFFINITY, "taskAffinity");
      app.enabled = appNode.bool(ANDROID_ENABLED, "enabled", true);
      if (appNode.bool(ANDROID_DEBUGGABLE, "debuggable", false)) app.flags |= ApplicationInfo.FLAG_DEBUGGABLE;
      if (!appNode.bool(ANDROID_HAS_CODE, "hasCode", true)) app.flags &= ~ApplicationInfo.FLAG_HAS_CODE;
      if (!appNode.bool(ANDROID_ALLOW_BACKUP, "allowBackup", true)) app.flags &= ~ApplicationInfo.FLAG_ALLOW_BACKUP;
      if (appNode.bool(ANDROID_LARGE_HEAP, "largeHeap", false)) app.flags |= ApplicationInfo.FLAG_LARGE_HEAP;
      if (appNode.bool(ANDROID_TEST_ONLY, "testOnly", false)) app.flags |= ApplicationInfo.FLAG_TEST_ONLY;
      if (!appNode.bool(ANDROID_EXTRACT_NATIVE_LIBS, "extractNativeLibs", true)) app.flags &= ~ApplicationInfo.FLAG_EXTRACT_NATIVE_LIBS;
      Attr clear = appNode.attr(ANDROID_USES_CLEARTEXT, "usesCleartextTraffic");
      if (clear != null) {
        if (appNode.bool(ANDROID_USES_CLEARTEXT, "usesCleartextTraffic", true)) app.flags |= ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC;
        else app.flags &= ~ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC;
      }
      if (appNode.bool(ANDROID_MULTI_ARCH, "multiArch", false)) app.flags |= ApplicationInfo.FLAG_MULTIARCH;
      if (appNode.bool(ANDROID_SUPPORTS_RTL, "supportsRtl", false)) app.flags |= ApplicationInfo.FLAG_SUPPORTS_RTL;
    }
    // (with no resources of its own in the page, the label is given as its default value)
    if (app.nonLocalizedLabel == null && app.labelRes != 0) {
      String l = string(app.labelRes);
      if (l != null) app.nonLocalizedLabel = l;
    }
    p.applicationInfo = app;

    if ((flags & PackageManager.GET_PERMISSIONS) != 0) {
      List<String> req = new ArrayList<>();
      for (Node n : manifest.children) {
        if (n.name.equals("uses-permission") || n.name.equals("uses-permission-sdk-23") || n.name.equals("uses-permission-sdk-m")) {
          String name = n.string(ANDROID_NAME, "name");
          int max = n.integer(ANDROID_MAX_SDK, "maxSdkVersion", Integer.MAX_VALUE);
          if (name != null && max >= android.os.Build.VERSION.SDK_INT && !req.contains(name)) req.add(name);
        }
      }
      if (!req.isEmpty()) {
        p.requestedPermissions = req.toArray(new String[0]);
        p.requestedPermissionsFlags = new int[req.size()];
      }
      List<PermissionInfo> perms = new ArrayList<>();
      for (Node n : manifest.all("permission")) {
        PermissionInfo pi = new PermissionInfo();
        pi.name = n.string(ANDROID_NAME, "name");
        pi.packageName = p.packageName;
        label(pi, n);
        pi.group = n.string(ANDROID_PERMISSION_GROUP, "permissionGroup");
        pi.protectionLevel = n.integer(ANDROID_PROTECTION_LEVEL, "protectionLevel", PermissionInfo.PROTECTION_NORMAL);
        perms.add(pi);
      }
      if (!perms.isEmpty()) p.permissions = perms.toArray(new PermissionInfo[0]);
    }
    if ((flags & PackageManager.GET_CONFIGURATIONS) != 0) {
      List<FeatureInfo> feats = new ArrayList<>();
      for (Node n : manifest.all("uses-feature")) {
        FeatureInfo f = new FeatureInfo();
        f.name = n.string(ANDROID_NAME, "name");
        if (f.name == null) f.reqGlEsVersion = n.integer(ANDROID_GL_ES_VERSION, "glEsVersion", 0);
        if (n.bool(ANDROID_REQUIRED, "required", true)) f.flags = FeatureInfo.FLAG_REQUIRED;
        feats.add(f);
      }
      if (!feats.isEmpty()) p.reqFeatures = feats.toArray(new FeatureInfo[0]);
    }
    if (appNode != null) {
      boolean exportedByFilter = app.targetSdkVersion < 31;   // (later targets must say)
      if ((flags & PackageManager.GET_ACTIVITIES) != 0) p.activities = activities(appNode, "activity", app, exportedByFilter);
      if ((flags & PackageManager.GET_RECEIVERS) != 0) p.receivers = activities(appNode, "receiver", app, exportedByFilter);
      if ((flags & PackageManager.GET_SERVICES) != 0) {
        List<ServiceInfo> l = new ArrayList<>();
        for (Node n : appNode.all("service")) {
          ServiceInfo s = new ServiceInfo();
          component(s, n, app, exportedByFilter);
          s.permission = n.string(ANDROID_PERMISSION, "permission");
          l.add(s);
        }
        if (!l.isEmpty()) p.services = l.toArray(new ServiceInfo[0]);
      }
      if ((flags & PackageManager.GET_PROVIDERS) != 0) {
        List<ProviderInfo> l = new ArrayList<>();
        for (Node n : appNode.all("provider")) {
          ProviderInfo s = new ProviderInfo();
          component(s, n, app, false);
          s.authority = n.string(ANDROID_AUTHORITIES, "authorities");
          l.add(s);
        }
        if (!l.isEmpty()) p.providers = l.toArray(new ProviderInfo[0]);
      }
    }
    if ((flags & (PackageManager.GET_SIGNATURES | PackageManager.GET_SIGNING_CERTIFICATES)) != 0) {
      ApkSigning.Result s = ApkSigning.verify(file);
      if (s.signers == null) android.util.Log.w("PackageParsing", "Failed to collect certificates from " + file + ": " + s.error);
      if (s.signers != null) {
        List<Signature> sigs = new ArrayList<>();
        for (byte[] c : s.signers) sigs.add(new Signature(c));
        if ((flags & PackageManager.GET_SIGNATURES) != 0) p.signatures = sigs.toArray(new Signature[0]);
        if ((flags & PackageManager.GET_SIGNING_CERTIFICATES) != 0) {
          p.signingInfo = new SigningInfo(s.scheme, sigs, null, sigs.size() == 1 ? sigs : null);
        }
      }
    }
    return p;
  }

  private ActivityInfo[] activities(Node appNode, String tag, ApplicationInfo app, boolean exportedByFilter) {
    List<ActivityInfo> l = new ArrayList<>();
    for (Node n : appNode.all(tag)) {
      ActivityInfo a = new ActivityInfo();
      component(a, n, app, exportedByFilter);
      a.permission = n.string(ANDROID_PERMISSION, "permission");
      a.taskAffinity = n.string(ANDROID_TASK_AFFINITY, "taskAffinity");
      if (a.taskAffinity == null) a.taskAffinity = app.taskAffinity != null ? app.taskAffinity : app.packageName;
      a.theme = n.ref(ANDROID_THEME, "theme");
      l.add(a);
    }
    return l.isEmpty() ? null : l.toArray(new ActivityInfo[0]);
  }
}
