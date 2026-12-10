package a2w.jdk.util;

import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** java.util.ListResourceBundle: a bundle whose contents are key/value pairs. */
public abstract class ListResourceBundle extends ResourceBundle {
  private volatile Map<String, Object> table;

  public ListResourceBundle() { }

  protected abstract Object[][] getContents();

  public final Object handleGetObject(String key) {
    if (key == null) throw new NullPointerException();
    return table().get(key);
  }

  /** this bundle's keys, then its parents' others */
  public Enumeration<String> getKeys() {
    Set<String> keys = new LinkedHashSet<>(table().keySet());
    if (parent != null) for (Enumeration<String> e = parent.getKeys(); e.hasMoreElements(); ) keys.add(e.nextElement());
    return Collections.enumeration(keys);
  }

  protected Set<String> handleKeySet() { return table().keySet(); }

  private Map<String, Object> table() {
    Map<String, Object> t = table;
    if (t == null) {
      synchronized (this) {
        t = table;
        if (t == null) {
          Object[][] contents = getContents();
          t = new HashMap<>(contents.length);
          for (Object[] pair : contents) {
            String key = (String) pair[0];
            Object value = pair[1];
            if (key == null || value == null) throw new NullPointerException();
            t.put(key, value);
          }
          table = t;
        }
      }
    }
    return t;
  }
}
