package a2w.media;

import a2w.Host;
import a2w.jdk.FileDescriptor;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.MediaDataSource;
import android.net.Uri;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/**
 * The media frameworks' data sources read whole: a path (a stored file, an asset, an http(s) URL fetched through the
 * runtime's URL connection with the headers given), a content or resource URI, a descriptor's range, an app's
 * MediaDataSource.
 */
public final class Sources {
  private Sources() {}

  public static boolean isUrl(String p) {
    String l = p.toLowerCase(java.util.Locale.ROOT);
    return l.startsWith("http://") || l.startsWith("https://");
  }

  public static byte[] path(String path, Map<String, String> headers) throws IOException {
    if (path == null) throw new IllegalArgumentException("path is null");
    if (isUrl(path)) {
      java.net.URL url = new java.net.URL(path);
      java.net.URLConnection c = "https".equals(url.getProtocol()) ? new a2w.jdk.HttpsURLConnection(url) : new a2w.XhrConnection(url);
      if (headers != null) for (Map.Entry<String, String> e : headers.entrySet()) c.setRequestProperty(e.getKey(), e.getValue());
      try (InputStream in = c.getInputStream()) { return readAll(in); }
    }
    byte[] d = null;
    if (path.startsWith("file://")) path = Uri.parse(path).getPath();
    if (path.startsWith("/android_asset/")) d = Host.apkRead("assets/" + path.substring(15));
    else if (path.startsWith("/")) d = Host.fileExists(path) ? Host.fileRead(path) : null;
    else if (path.startsWith("data:")) {
      int comma = path.indexOf(',');
      String meta = path.substring(5, Math.max(5, comma));
      String body = path.substring(comma + 1);
      d = meta.endsWith(";base64") ? android.util.Base64.decode(body, android.util.Base64.DEFAULT) : Uri.decode(body).getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }
    if (d == null) throw new IOException("Failed to instantiate extractor.");
    return d;
  }

  public static byte[] uri(Context context, Uri uri, Map<String, String> headers) throws IOException {
    if (uri == null) throw new IllegalArgumentException("uri is null");
    String scheme = uri.getScheme();
    if (scheme == null || scheme.equals("file")) return path(uri.getPath(), null);
    if (scheme.equals("content") || scheme.equals("android.resource")) {
      try (AssetFileDescriptor afd = context.getContentResolver().openAssetFileDescriptor(uri, "r")) {
        if (afd != null) return afd(afd);
      } catch (SecurityException | IOException e) {
        // the platform falls back to the URI as a path, which fails the same way
      }
      try (InputStream in = context.getContentResolver().openInputStream(uri)) {
        if (in != null) return readAll(in);
      }
      throw new IOException("Failed to instantiate extractor.");
    }
    return path(uri.toString(), headers);
  }

  public static byte[] afd(AssetFileDescriptor afd) throws IOException {
    if (afd == null) throw new NullPointerException();
    return afd.getDeclaredLength() < 0 ? fd(afd.getFileDescriptor(), 0, Long.MAX_VALUE) : fd(afd.getFileDescriptor(), afd.getStartOffset(), afd.getDeclaredLength());
  }

  public static byte[] fd(FileDescriptor fd, long offset, long length) throws IOException {
    if (fd == null || !fd.valid()) throw new IllegalArgumentException("Invalid file descriptor");
    byte[] d;
    if (fd.data != null) d = fd.data;
    else if (fd.path != null) d = Host.fileRead(fd.path);
    else {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buf = new byte[65536];
      long pos = offset;
      try {
        while (length <= 0 || pos - offset < length) {
          int n = android.system.Os.pread(fd, buf, 0, (int) Math.min(buf.length, length > 0 ? length - (pos - offset) : buf.length), pos);
          if (n <= 0) break;
          out.write(buf, 0, n); pos += n;
        }
      } catch (android.system.ErrnoException e) {
        throw new IOException(e.getMessage());
      }
      return out.toByteArray();
    }
    if (offset < 0) throw new IllegalArgumentException("offset < 0");
    if (offset > 0 || length < d.length) {
      int off = (int) Math.min(offset, d.length);
      int len = (int) Math.min(length, d.length - off);
      byte[] s = new byte[Math.max(0, len)];
      System.arraycopy(d, off, s, 0, s.length);
      d = s;
    }
    return d;
  }

  public static byte[] source(MediaDataSource src) throws IOException {
    if (src == null) throw new IllegalArgumentException("dataSource is null");
    long size = src.getSize();
    ByteArrayOutputStream out = new ByteArrayOutputStream(size > 0 && size < Integer.MAX_VALUE ? (int) size : 65536);
    byte[] buf = new byte[65536];
    long pos = 0;
    while (size < 0 || pos < size) {
      int n = src.readAt(pos, buf, 0, size < 0 ? buf.length : (int) Math.min(buf.length, size - pos));
      if (n <= 0) break;
      out.write(buf, 0, n);
      pos += n;
    }
    return out.toByteArray();
  }

  static byte[] readAll(InputStream in) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    byte[] buf = new byte[65536];
    for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    return out.toByteArray();
  }
}
