package dalvik.system;

/**
 * dalvik.system.DelegateLastClassLoader: looks in its own path before its parent (the boot class path first, as
 * AOSP's does). The app's classes are all in the page, so its own path finds those; resources are the APK's Java
 * resources (unless delegateResourceLoading is false, the parent's come after its own).
 */
public final class DelegateLastClassLoader extends PathClassLoader {
  private final boolean delegateResourceLoading;

  public DelegateLastClassLoader(String dexPath, ClassLoader parent) { this(dexPath, null, parent, true); }
  public DelegateLastClassLoader(String dexPath, String librarySearchPath, ClassLoader parent) { this(dexPath, librarySearchPath, parent, true); }
  public DelegateLastClassLoader(String dexPath, String librarySearchPath, ClassLoader parent, boolean delegateResourceLoading) {
    super(dexPath, librarySearchPath, parent);
    this.delegateResourceLoading = delegateResourceLoading;
  }

  /** an already loaded class, then the boot class path's, then this loader's own, then the parent's */
  @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
    try {
      return findClass(name);
    } catch (ClassNotFoundException e) {
      ClassLoader p = getParent();
      if (p == null) throw e;
      return p.loadClass(name);
    }
  }
  @Override public java.net.URL getResource(String name) {
    java.net.URL u = findResource(name);
    if (u != null || !delegateResourceLoading) return u;
    ClassLoader p = getParent();
    return p == null ? null : a2w.jdk.Compat.ClassLoader_getResource(p, name);
  }
  @Override public java.util.Enumeration<java.net.URL> getResources(String name) throws java.io.IOException {
    java.util.ArrayList<java.net.URL> l = new java.util.ArrayList<>(java.util.Collections.list(findResources(name)));
    ClassLoader p = getParent();
    if (delegateResourceLoading && p != null) {
      for (java.net.URL u : java.util.Collections.list(a2w.jdk.Compat.ClassLoader_getResources(p, name))) if (!l.contains(u)) l.add(u);
    }
    return java.util.Collections.enumeration(l);
  }
}
