// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.net;

import a2w.jdk.security.CodeSource;
import a2w.jdk.security.PermissionCollection;
import a2w.jdk.util.jar.JarFile;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandlerFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.Manifest;

/**
 * java.net.URLClassLoader: resources from its URLs in order (directories as file: URLs ending in "/", JAR files as
 * file: or jar: URLs, other URLs by asking their server), after its parent's. Classes cannot be defined from class
 * files on Android, so a class whose .class resource is there fails with UnsupportedOperationException as
 * defineClass does there; one that is not is ClassNotFoundException. close() closes the JAR files it opened.
 */
public class URLClassLoader extends a2w.jdk.security.SecureClassLoader implements Closeable {
  private final List<URL> urls = new ArrayList<>();
  private final Map<String, JarFile> jars = new HashMap<>();
  private final ClassLoader parent;
  private volatile boolean closed;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public URLClassLoader(a2w.Hidden hidden) {
    super();
    parent = null;
  }

  public URLClassLoader(URL[] urls, ClassLoader parent) {
    super(parent);
    this.parent = parent;
    for (URL u : urls) addURL(java.util.Objects.requireNonNull(u));
  }

  public URLClassLoader(URL[] urls) { this(urls, ClassLoader.getSystemClassLoader()); }

  /** (the factory makes the handlers of URLs this loader creates; those here are the URLs' own) */
  public URLClassLoader(URL[] urls, ClassLoader parent, URLStreamHandlerFactory factory) { this(urls, parent); }

  public static URLClassLoader newInstance(URL[] urls, ClassLoader parent) { return new URLClassLoader(urls, parent); }
  public static URLClassLoader newInstance(URL[] urls) { return new URLClassLoader(urls); }

  protected void addURL(URL url) {
    if (url == null || closed) return;
    synchronized (urls) {
      if (!urls.contains(url)) urls.add(url);
    }
  }

  public URL[] getURLs() {
    synchronized (urls) {
      return urls.toArray(new URL[0]);
    }
  }

  private List<URL> path() {
    synchronized (urls) {
      return new ArrayList<>(urls);
    }
  }

  /** the JAR a URL names (a file: URL not ending in "/", or a jar: URL ending in "!/"), opened once; null for others */
  private JarFile jar(URL u) throws IOException {
    String key = u.toString();
    synchronized (jars) {
      JarFile j = jars.get(key);
      if (j != null) return j;
    }
    JarFile j;
    if ("file".equals(u.getProtocol()) && !u.getPath().endsWith("/")) {
      File f = new File(a2w.UrlHandlers.decode(u.getPath()));
      if (!f.isFile()) return null;
      j = new JarFile(f);
    } else if ("jar".equals(u.getProtocol()) && u.getFile().endsWith("!/")) {
      URLConnection c = u.openConnection();
      c.setUseCaches(false);
      j = ((JarURLConnection) c).getJarFile();
    } else {
      return null;
    }
    synchronized (jars) {
      if (closed) {
        j.close();
        return null;
      }
      JarFile other = jars.putIfAbsent(key, j);
      if (other != null) {
        j.close();
        return other;
      }
    }
    return j;
  }

  private static String encode(String name) {
    StringBuilder b = new StringBuilder();
    for (byte x : name.getBytes(java.nio.charset.StandardCharsets.UTF_8)) {
      int c = x & 0xff;
      if (c > 0x20 && c < 0x7f && "\"#%<>?[\\]^`{|}".indexOf(c) < 0) b.append((char) c);
      else b.append('%').append(Character.toUpperCase(Character.forDigit(c >> 4, 16))).append(Character.toUpperCase(Character.forDigit(c & 15, 16)));
    }
    return b.toString();
  }

  /** the resource in one of the URLs, or null */
  private URL find(URL base, String name) {
    try {
      JarFile j = jar(base);
      if (j != null) {
        if (j.getEntry(name) == null) return null;
        String inner = "jar".equals(base.getProtocol()) ? base.toString() : "jar:" + base + "!/";
        return new URL(inner + encode(name));
      }
      if ("file".equals(base.getProtocol())) {
        File f = new File(new File(a2w.UrlHandlers.decode(base.getPath())), name);
        return f.exists() ? new URL(base, encode(name)) : null;
      }
      // another kind of URL: there if its server answers for it
      URL u = new URL(base, encode(name));
      URLConnection c = u.openConnection();
      if (c instanceof java.net.HttpURLConnection) {
        java.net.HttpURLConnection h = (java.net.HttpURLConnection) c;
        h.setRequestMethod("HEAD");
        if (h.getResponseCode() >= java.net.HttpURLConnection.HTTP_BAD_REQUEST) return null;
      } else {
        c.setUseCaches(false);
        c.getInputStream().close();
      }
      return u;
    } catch (IOException | IllegalArgumentException e) {
      return null;
    }
  }

  public URL findResource(String name) {
    if (closed) return null;
    for (URL base : path()) {
      URL u = find(base, name);
      if (u != null) return u;
    }
    return null;
  }

  public Enumeration<URL> findResources(String name) throws IOException {
    List<URL> l = new ArrayList<>();
    if (!closed) for (URL base : path()) {
      URL u = find(base, name);
      if (u != null) l.add(u);
    }
    return Collections.enumeration(l);
  }

  /** the parent's resource, else this loader's (ClassLoader's delegation; a2w.jdk.Compat sends calls here) */
  public URL getResource(String name) {
    URL u = parent != null ? a2w.jdk.Compat.ClassLoader_getResource(parent, name) : null;
    return u != null ? u : findResource(name);
  }

  public Enumeration<URL> getResources(String name) throws IOException {
    List<URL> l = new ArrayList<>();
    if (parent != null) l.addAll(Collections.list(a2w.jdk.Compat.ClassLoader_getResources(parent, name)));
    l.addAll(Collections.list(findResources(name)));
    return Collections.enumeration(l);
  }

  public InputStream getResourceAsStream(String name) {
    if (parent != null) {
      InputStream in = a2w.jdk.Compat.ClassLoader_getResourceAsStream(parent, name);
      if (in != null) return in;
    }
    URL u = findResource(name);
    if (u == null) return null;
    try {
      URLConnection c = u.openConnection();
      c.setUseCaches(false);
      return c.getInputStream();
    } catch (IOException e) {
      return null;
    }
  }

  protected Class<?> findClass(String name) throws ClassNotFoundException {
    if (findResource(name.replace('.', '/') + ".class") != null) {
      throw new UnsupportedOperationException("can't load this type of class file");
    }
    throw new ClassNotFoundException(name);
  }

  protected Package definePackage(String name, Manifest man, URL url) throws IllegalArgumentException {
    String path = name.replace('.', '/') + "/";
    Attributes entry = man.getAttributes(path), main = man.getMainAttributes();
    String[] v = new String[6];
    Attributes.Name[] names = {Attributes.Name.SPECIFICATION_TITLE, Attributes.Name.SPECIFICATION_VERSION, Attributes.Name.SPECIFICATION_VENDOR,
        Attributes.Name.IMPLEMENTATION_TITLE, Attributes.Name.IMPLEMENTATION_VERSION, Attributes.Name.IMPLEMENTATION_VENDOR};
    for (int i = 0; i < names.length; i++) {
      String x = entry != null ? entry.getValue(names[i]) : null;
      v[i] = x != null ? x : main.getValue(names[i]);
    }
    String sealed = entry != null ? entry.getValue(Attributes.Name.SEALED) : null;
    if (sealed == null) sealed = main.getValue(Attributes.Name.SEALED);
    return a2w.jdk.Compat.ClassLoader_definePackage(this, name, v[0], v[1], v[2], v[3], v[4], v[5], "true".equalsIgnoreCase(sealed) ? url : null);
  }

  protected PermissionCollection getPermissions(CodeSource codesource) {
    PermissionCollection p = super.getPermissions(codesource);
    return p != null ? p : new a2w.jdk.security.Permissions();
  }

  public void close() throws IOException {
    closed = true;
    List<JarFile> open;
    synchronized (jars) {
      open = new ArrayList<>(jars.values());
      jars.clear();
    }
    IOException failure = null;
    for (JarFile j : open) {
      try {
        j.close();
      } catch (IOException e) {
        if (failure == null) failure = e;
        else failure.addSuppressed(e);
      }
    }
    if (failure != null) throw failure;
  }
}
