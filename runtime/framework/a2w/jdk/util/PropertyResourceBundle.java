package a2w.jdk.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/** java.util.PropertyResourceBundle: a bundle read from a properties file (a stream is read as ISO 8859-1, as on Android). */
public class PropertyResourceBundle extends ResourceBundle {
  private final Map<String, Object> lookup;

  public PropertyResourceBundle(InputStream stream) throws IOException {
    Properties p = new Properties();
    p.load(stream);
    lookup = copy(p);
  }

  public PropertyResourceBundle(Reader reader) throws IOException {
    Properties p = new Properties();
    p.load(reader);
    lookup = copy(p);
  }

  private static Map<String, Object> copy(Properties p) {
    Map<String, Object> m = new HashMap<>();
    for (String k : p.stringPropertyNames()) m.put(k, p.getProperty(k));
    return m;
  }

  public Object handleGetObject(String key) {
    if (key == null) throw new NullPointerException();
    return lookup.get(key);
  }

  public Enumeration<String> getKeys() {
    Set<String> keys = new LinkedHashSet<>(lookup.keySet());
    if (parent != null) for (Enumeration<String> e = parent.getKeys(); e.hasMoreElements(); ) keys.add(e.nextElement());
    return Collections.enumeration(keys);
  }

  protected Set<String> handleKeySet() { return lookup.keySet(); }
}
