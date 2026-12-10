package dalvik.system;

/**
 * dalvik.system.BaseDexClassLoader: the app's classes are all in the page, so a dex class loader finds those (the
 * classes the app can name); new dex code cannot be loaded at run time. Its resources are the Java resources of the
 * archives on its path (the app's APK for the app's own path), as jar: URLs.
 */
public class BaseDexClassLoader extends ClassLoader {
  private final String path;
  private final ClassLoader parent;
  public BaseDexClassLoader(String dexPath, java.io.File optimizedDirectory, String librarySearchPath, ClassLoader parent) {
    super(parent);
    path = dexPath;
    this.parent = parent;
  }
  public BaseDexClassLoader(String dexPath, String librarySearchPath, ClassLoader parent) { this(dexPath, null, librarySearchPath, parent); }
  @Override protected Class<?> findClass(String name) throws ClassNotFoundException { return a2w.Reflection.forName(name); }
  @Override public Class<?> loadClass(String name) throws ClassNotFoundException { return a2w.Reflection.forName(name); }
  public String findLibrary(String name) { return "/data/app-lib/" + a2w.Res.pkg() + "/lib" + name + ".so"; }
  public void addDexPath(String dexPath) {}
  /** (web) the parent it was made with (ClassLoader.getParent) */
  public ClassLoader a2w$parent() { return parent; }

  /** the archives on the path: the app's APK when the path is the app's (or in memory) */
  private java.util.List<String> archives() {
    java.util.ArrayList<String> l = new java.util.ArrayList<>();
    String apk = android.content.pm.ApplicationInfo.app().sourceDir;
    if (path == null || path.isEmpty() || "memory".equals(path)) {
      l.add(apk);
      return l;
    }
    for (String p : path.split(":")) {
      if (p.isEmpty()) continue;
      if (!l.contains(p)) l.add(p);
    }
    return l;
  }
  /** the archive's entry as a jar: URL, or null */
  private static java.net.URL entry(String archive, String name) {
    if (name == null || name.isEmpty()) return null;
    String n = name.startsWith("/") ? name.substring(1) : name;
    boolean found;
    if (archive.equals(android.content.pm.ApplicationInfo.app().sourceDir)) {
      found = a2w.Host.apkMethod(n) >= 0;
    } else {
      java.io.File f = new java.io.File(archive);
      if (!f.isFile()) return null;
      try (a2w.jdk.util.zip.ZipFile z = new a2w.jdk.util.zip.ZipFile(f)) {
        found = z.getEntry(n) != null;
      } catch (java.io.IOException e) {
        return null;
      }
    }
    if (!found) return null;
    try {
      return new java.net.URL("jar:file:" + archive + "!/" + n);
    } catch (java.net.MalformedURLException e) {
      return null;
    }
  }
  protected java.net.URL findResource(String name) {
    for (String a : archives()) {
      java.net.URL u = entry(a, name);
      if (u != null) return u;
    }
    return null;
  }
  protected java.util.Enumeration<java.net.URL> findResources(String name) {
    java.util.ArrayList<java.net.URL> l = new java.util.ArrayList<>();
    for (String a : archives()) {
      java.net.URL u = entry(a, name);
      if (u != null) l.add(u);
    }
    return java.util.Collections.enumeration(l);
  }
  /** the parent's resource, else this loader's (ClassLoader's delegation) */
  public java.net.URL getResource(String name) {
    java.net.URL u = parent != null ? a2w.jdk.Compat.ClassLoader_getResource(parent, name) : null;
    return u != null ? u : findResource(name);
  }
  public java.util.Enumeration<java.net.URL> getResources(String name) throws java.io.IOException {
    java.util.ArrayList<java.net.URL> l = new java.util.ArrayList<>();
    if (parent != null) l.addAll(java.util.Collections.list(a2w.jdk.Compat.ClassLoader_getResources(parent, name)));
    for (java.net.URL u : java.util.Collections.list(findResources(name))) if (!l.contains(u)) l.add(u);
    return java.util.Collections.enumeration(l);
  }
  /** AOSP's: a package of its classes, defined (with unknown versions) when first asked for */
  protected synchronized Package getPackage(String name) {
    if (name == null || name.isEmpty()) return null;
    Package p = a2w.jdk.Compat.ClassLoader_getPackage(this, name);
    if (p == null) p = a2w.jdk.Compat.ClassLoader_definePackage(this, name, "Unknown", "0.0", "Unknown", "Unknown", "0.0", "Unknown", null);
    return p;
  }
  @Override public String toString() { return getClass().getName() + "[DexPathList[[zip file \"" + path + "\"]]]"; }
}
