package a2w;

import a2w.jdk.util.jar.JarFile;
import a2w.jdk.util.zip.ZipFile;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.jar.JarEntry;

/**
 * (not API) java.net.URL's file: and jar: connections (TeaVM's URL knows no handler for them, so such URLs did not
 * even parse). A file: URL reads the page's file, or lists a directory's names one per line, as the JDK's handler
 * does; a jar: URL opens the JAR its inner URL names (a file:, or another URL's content copied to a temporary
 * file) and the entry after "!/". With caching on, JAR files stay open for the next connection to the same file.
 */
public final class UrlHandlers {
  private UrlHandlers() {}

  public static final URLStreamHandler FILE = new URLStreamHandler() {
    @Override protected URLConnection openConnection(URL u) { return new FileConnection(u); }
  };
  public static final URLStreamHandler JAR = new URLStreamHandler() {
    @Override protected URLConnection openConnection(URL u) throws IOException { return new JarConnection(u); }
  };

  /** a URL's percent-escapes decoded as UTF-8 */
  public static String decode(String s) {
    if (s.indexOf('%') < 0) return s;
    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
    for (int i = 0; i < s.length(); ) {
      char c = s.charAt(i);
      if (c == '%') {
        if (i + 2 >= s.length()) throw new IllegalArgumentException("Incomplete trailing escape (%) pattern: " + s);
        try {
          o.write(Integer.parseInt(s.substring(i + 1, i + 3), 16));
          i += 3;
          continue;
        } catch (NumberFormatException e) {
          throw new IllegalArgumentException("Malformed escape pair at index " + i + ": " + s);
        }
      }
      byte[] b = String.valueOf(c).getBytes(StandardCharsets.UTF_8);
      if (Character.isHighSurrogate(c) && i + 1 < s.length()) {
        b = s.substring(i, i + 2).getBytes(StandardCharsets.UTF_8);
        i++;
      }
      o.write(b, 0, b.length);
      i++;
    }
    return new String(o.toByteArray(), StandardCharsets.UTF_8);
  }

  static String httpDate(long t) {
    SimpleDateFormat f = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US);
    f.setTimeZone(TimeZone.getTimeZone("GMT"));
    return f.format(new Date(t));
  }

  static String contentType(String name) {
    String t = name == null ? null : a2w.jdk.Compat.URLConnection_guessContentTypeFromName(name);
    return t != null ? t : "content/unknown";
  }

  /** the header lookups both connections answer from their few headers (lower-case names, in order) */
  static String field(Map<String, String> h, String name) { return name == null ? null : h.get(name.toLowerCase(Locale.ROOT)); }
  static String field(Map<String, String> h, int n) {
    List<String> v = new java.util.ArrayList<>(h.values());
    return n >= 0 && n < v.size() ? v.get(n) : null;
  }
  static String key(Map<String, String> h, int n) {
    List<String> k = new java.util.ArrayList<>(h.keySet());
    return n >= 0 && n < k.size() ? k.get(n) : null;
  }
  static Map<String, List<String>> fields(Map<String, String> h) {
    Map<String, List<String>> m = new LinkedHashMap<>();
    for (Map.Entry<String, String> e : h.entrySet()) m.put(e.getKey(), Collections.singletonList(e.getValue()));
    return Collections.unmodifiableMap(m);
  }
  static int length(Map<String, String> h) {
    String v = h.get("content-length");
    if (v == null) return -1;
    long l = Long.parseLong(v);
    return l > Integer.MAX_VALUE ? -1 : (int) l;
  }
  static long lastModified(Map<String, String> h) {
    String v = h.get("last-modified");
    if (v == null) return 0;
    try {
      SimpleDateFormat f = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US);
      f.setTimeZone(TimeZone.getTimeZone("GMT"));
      return f.parse(v).getTime();
    } catch (java.text.ParseException e) {
      return 0;
    }
  }

  /** a file: URL: the file's bytes, or a directory's sorted names one per line */
  static final class FileConnection extends URLConnection {
    private final File file;
    private InputStream in;
    private byte[] listing;
    FileConnection(URL u) {
      super(u);
      file = new File(decode(u.getPath()));
    }
    @Override public void connect() throws IOException {
      if (connected) return;
      if (file.isDirectory()) {
        String[] names = file.list();
        if (names == null) throw new FileNotFoundException(file.getPath());
        Arrays.sort(names);
        StringBuilder b = new StringBuilder();
        for (String n : names) b.append(n).append('\n');
        listing = b.toString().getBytes(StandardCharsets.UTF_8);
        in = new ByteArrayInputStream(listing);
      } else {
        in = new java.io.FileInputStream(file);
      }
      connected = true;
    }
    @Override public InputStream getInputStream() throws IOException {
      connect();
      return in;
    }
    private Map<String, String> h() {
      try {
        return headers();
      } catch (IOException e) {
        return Collections.emptyMap();
      }
    }
    @Override public String getHeaderField(String name) { return field(h(), name); }
    @Override public String getHeaderField(int n) { return field(h(), n); }
    @Override public String getHeaderFieldKey(int n) { return key(h(), n); }
    @Override public Map<String, List<String>> getHeaderFields() { return fields(h()); }
    @Override public String getContentType() { return h().get("content-type"); }
    @Override public int getContentLength() { return length(h()); }
    @Override public long getLastModified() { return lastModified(h()); }
    @Override public OutputStream getOutputStream() throws IOException {
      throw new java.net.UnknownServiceException("protocol doesn't support output");
    }
    Map<String, String> headers() throws IOException {
      Map<String, String> h = new LinkedHashMap<>();
      if (!file.exists()) return h;
      if (file.isDirectory()) {
        connect();
        h.put("content-type", "text/plain");
        h.put("content-length", String.valueOf(listing.length));
      } else {
        h.put("content-length", String.valueOf(file.length()));
        h.put("content-type", contentType(file.getName()));
      }
      h.put("last-modified", httpDate(file.lastModified()));
      return h;
    }
  }

  private static final Map<String, JarFile> cache = new HashMap<>();

  /** a jar: URL: the JAR file and the entry named after "!/" */
  static final class JarConnection extends a2w.jdk.net.JarURLConnection {
    private JarFile jar;
    private JarEntry entry;
    private boolean cached;
    JarConnection(URL u) throws IOException { super(u); }

    @Override public void connect() throws IOException {
      if (connected) return;
      jar = open();
      if (getEntryName() != null) {
        entry = jar.getJarEntry(getEntryName());
        if (entry == null) {
          if (!cached) jar.close();
          throw new FileNotFoundException("JAR entry " + getEntryName() + " not found in " + jar.getName());
        }
      }
      connected = true;
    }

    private JarFile open() throws IOException {
      URL inner = getJarFileURL();
      boolean local = "file".equals(inner.getProtocol());
      String key = inner.toString();
      if (getUseCaches()) {
        synchronized (cache) {
          JarFile j = cache.get(key);
          if (j != null) {
            cached = true;
            return j;
          }
        }
      }
      JarFile j;
      if (local) {
        j = new JarFile(new File(decode(inner.getPath())));
      } else {
        // another URL's content: copied to a temporary file, deleted when the JarFile has read it
        jarFileURLConnection = inner.openConnection();
        File tmp = File.createTempFile("jar_cache", null);
        try (InputStream in = jarFileURLConnection.getInputStream(); OutputStream out = new java.io.FileOutputStream(tmp)) {
          byte[] b = new byte[8192];
          for (int n; (n = in.read(b)) != -1; ) out.write(b, 0, n);
        }
        j = new JarFile(tmp, true, ZipFile.OPEN_READ | ZipFile.OPEN_DELETE);
      }
      if (getUseCaches()) {
        synchronized (cache) {
          JarFile other = cache.get(key);
          if (other != null) {
            j.close();
            j = other;
          } else {
            cache.put(key, j);
          }
        }
        cached = true;
      }
      return j;
    }

    @Override public JarFile getJarFile() throws IOException {
      connect();
      return jar;
    }

    @Override public JarEntry getJarEntry() throws IOException {
      connect();
      return entry;
    }

    @Override public InputStream getInputStream() throws IOException {
      connect();
      if (getEntryName() == null) throw new IOException("no entry name specified");
      InputStream in = jar.getInputStream(entry);
      if (in == null) throw new FileNotFoundException("JAR entry " + getEntryName() + " not found in " + jar.getName());
      if (cached) return in;
      final JarFile owned = jar;
      return new FilterInputStream(in) {
        @Override public void close() throws IOException {
          try {
            super.close();
          } finally {
            owned.close();
          }
        }
      };
    }

    private Map<String, String> h() {
      try {
        return headers();
      } catch (IOException e) {
        return Collections.emptyMap();
      }
    }
    @Override public String getHeaderField(String name) { return field(h(), name); }
    @Override public String getHeaderField(int n) { return field(h(), n); }
    @Override public String getHeaderFieldKey(int n) { return key(h(), n); }
    @Override public Map<String, List<String>> getHeaderFields() { return fields(h()); }
    @Override public String getContentType() { return h().get("content-type"); }
    @Override public int getContentLength() { return length(h()); }
    @Override public long getLastModified() { return lastModified(h()); }
    @Override public OutputStream getOutputStream() throws IOException {
      throw new java.net.UnknownServiceException("protocol doesn't support output");
    }
    Map<String, String> headers() throws IOException {
      Map<String, String> h = new LinkedHashMap<>();
      connect();
      if (entry != null) {
        if (entry.getSize() >= 0) h.put("content-length", String.valueOf(entry.getSize()));
        h.put("content-type", contentType(getEntryName()));
        if (entry.getTime() != -1) h.put("last-modified", httpDate(entry.getTime()));
      } else {
        h.put("content-type", "x-java/jar");
        File f = new File(jar.getName());
        if (f.exists()) h.put("content-length", String.valueOf(f.length()));
      }
      return h;
    }
  }
}
