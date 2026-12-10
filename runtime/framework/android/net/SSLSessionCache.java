// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in: a client session cache kept in a
// directory (as Conscrypt's FileClientSessionCache); the page's TLS does not resume sessions from it.
package android.net;

import java.io.File;
import java.io.IOException;

/** File-based cache of established SSL sessions. */
public final class SSLSessionCache {
  private static final String TAG = "SSLSessionCache";
  private final File mDirectory;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SSLSessionCache(a2w.Hidden hidden) { mDirectory = null; }

  /** Create a session cache using the specified directory; it is created if it does not exist. */
  public SSLSessionCache(File dir) throws IOException {
    if (dir == null) throw new NullPointerException("dir == null");
    if (dir.exists() ? !dir.isDirectory() : !dir.mkdirs()) {
      throw new IOException(dir.isDirectory() ? "Couldn't use " + dir : "Couldn't create directory " + dir);
    }
    mDirectory = dir;
  }

  /** Create a session cache at the default location ("sslcache" in the app's data). */
  public SSLSessionCache(android.content.Context context) {
    File dir = context.getDir("sslcache", android.content.Context.MODE_PRIVATE);
    File d = null;
    try {
      d = new SSLSessionCache(dir).mDirectory;
    } catch (IOException e) {
      android.util.Log.w(TAG, "Unable to create SSL session cache in " + dir, e);
    }
    mDirectory = d;
  }
}
