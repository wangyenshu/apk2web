// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.net;

import a2w.jdk.util.jar.JarFile;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.Manifest;

/**
 * java.net.JarURLConnection: a jar: URL is the JAR file's URL, "!/", and the entry's name (percent-decoded; none
 * names the whole file). The runtime's jar: handler (a2w.UrlHandlers) makes the connections.
 */
public abstract class JarURLConnection extends java.net.URLConnection {
  private final URL jarFileURL;
  private final String entryName;
  protected java.net.URLConnection jarFileURLConnection;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public JarURLConnection(a2w.Hidden hidden) {
    super((URL) null);
    jarFileURL = null;
    entryName = null;
  }

  protected JarURLConnection(URL url) throws MalformedURLException {
    super(url);
    String spec = url.getFile();
    int sep = spec.indexOf("!/");
    if (sep == -1) throw new MalformedURLException("no !/ found in url spec:" + spec);
    jarFileURL = new URL(spec.substring(0, sep));
    entryName = sep + 2 == spec.length() ? null : a2w.UrlHandlers.decode(spec.substring(sep + 2));
  }

  public URL getJarFileURL() { return jarFileURL; }
  public String getEntryName() { return entryName; }
  public abstract JarFile getJarFile() throws IOException;

  public Manifest getManifest() throws IOException { return getJarFile().getManifest(); }

  public JarEntry getJarEntry() throws IOException {
    return entryName == null ? null : getJarFile().getJarEntry(entryName);
  }

  public Attributes getAttributes() throws IOException {
    JarEntry e = getJarEntry();
    return e != null ? e.getAttributes() : null;
  }

  public Attributes getMainAttributes() throws IOException {
    Manifest m = getManifest();
    return m != null ? m.getMainAttributes() : null;
  }

  public a2w.jdk.security.cert.Certificate[] getCertificates() throws IOException {
    JarEntry e = getJarEntry();
    return e != null ? JarFile.a2w$certificates(e) : null;
  }
}
