package a2w.jdk.util.prefs;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

/**
 * (not API) Preferences kept in files: each node a directory under the app's data directory (.java/.userPrefs and
 * .java/.systemPrefs), its preferences in prefs.properties, written by flush.
 */
final class FilePreferences extends AbstractPreferences {
  static final class Factory implements PreferencesFactory {
    private static Preferences user, system;
    @Override public synchronized Preferences userRoot() {
      if (user == null) user = new FilePreferences(new File(base(), ".userPrefs"));
      return user;
    }
    @Override public synchronized Preferences systemRoot() {
      if (system == null) system = new FilePreferences(new File(base(), ".systemPrefs"));
      return system;
    }
    private static File base() {
      String tmp = System.getProperty("java.io.tmpdir", "/data/local/tmp");
      File parent = new File(tmp).getParentFile();
      return new File(parent != null ? parent : new File(tmp), ".java");
    }
  }
  private final File dir, file;
  private final Properties prefs = new Properties();
  private boolean loaded, dirty;
  private FilePreferences(File rootDir) {
    super(null, "");
    dir = rootDir;
    file = new File(dir, "prefs.properties");
  }
  private FilePreferences(FilePreferences parent, String name) {
    super(parent, name);
    dir = new File(parent.dir, escape(name));
    file = new File(dir, "prefs.properties");
    newNode = !dir.isDirectory();
  }
  /** names as directory names: anything but letters, digits, '-' and '_' as _XXXX */
  private static String escape(String name) {
    StringBuilder b = new StringBuilder();
    for (char c : name.toCharArray()) {
      if (Character.isLetterOrDigit(c) && c < 128 || c == '-') b.append(c);
      else b.append('_').append(String.format("%04x", (int) c));
    }
    return b.toString();
  }
  private static String unescape(String dirName) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < dirName.length(); i++) {
      char c = dirName.charAt(i);
      if (c == '_' && i + 4 < dirName.length() + 0 && i + 5 <= dirName.length()) {
        b.append((char) Integer.parseInt(dirName.substring(i + 1, i + 5), 16));
        i += 4;
      } else {
        b.append(c);
      }
    }
    return b.toString();
  }
  private void load() {
    if (loaded) return;
    loaded = true;
    if (!file.isFile()) return;
    try (FileInputStream in = new FileInputStream(file)) { prefs.load(in); } catch (IOException e) { /* empty */ }
  }
  @Override protected void putSpi(String key, String value) { load(); prefs.setProperty(key, value); dirty = true; }
  @Override protected String getSpi(String key) { load(); return prefs.getProperty(key); }
  @Override protected void removeSpi(String key) { load(); if (prefs.remove(key) != null) dirty = true; }
  @Override protected String[] keysSpi() { load(); return prefs.stringPropertyNames().toArray(new String[0]); }
  @Override protected String[] childrenNamesSpi() {
    File[] kids = dir.listFiles(File::isDirectory);
    if (kids == null) return new String[0];
    String[] names = new String[kids.length];
    for (int i = 0; i < kids.length; i++) names[i] = unescape(kids[i].getName());
    return names;
  }
  @Override protected AbstractPreferences childSpi(String name) { return new FilePreferences(this, name); }
  @Override protected void removeNodeSpi() throws BackingStoreException {
    file.delete();
    if (dir.isDirectory() && !dir.delete()) {
      File[] rest = dir.listFiles();
      if (rest != null && rest.length > 0) throw new BackingStoreException("Couldn't delete dir: " + dir);
    }
    prefs.clear();
  }
  @Override protected void syncSpi() throws BackingStoreException {
    if (isRemoved()) return;
    if (dirty) flushSpi();
    loaded = false;
    prefs.clear();
    load();
  }
  @Override protected void flushSpi() throws BackingStoreException {
    if (isRemoved() || !dirty) { if (!isRemoved()) dir.mkdirs(); return; }
    if (!dir.isDirectory() && !dir.mkdirs()) throw new BackingStoreException("Couldn't create dir: " + dir);
    try (FileOutputStream out = new FileOutputStream(file)) {
      prefs.store(out, null);
      dirty = false;
    } catch (IOException e) {
      throw new BackingStoreException(e);
    }
  }
}
