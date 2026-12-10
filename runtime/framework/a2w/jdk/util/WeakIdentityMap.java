package a2w.jdk.util;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;

/**
 * (not API) State kept on the side for JDK objects TeaVM's classes have no field for: keys by identity (their equals
 * and hashCode are not consulted, and may fail), held weakly.
 */
public final class WeakIdentityMap<K, V> {
  private static final class Entry<K, V> {
    final WeakReference<K> key;
    V value;
    Entry(K key, V value) {
      this.key = new WeakReference<>(key);
      this.value = value;
    }
  }

  private final HashMap<Integer, List<Entry<K, V>>> buckets = new HashMap<>();

  private List<Entry<K, V>> bucket(Object key, boolean create) {
    int h = System.identityHashCode(key);
    List<Entry<K, V>> l = buckets.get(h);
    if (l != null) {
      for (Iterator<Entry<K, V>> it = l.iterator(); it.hasNext(); ) if (it.next().key.get() == null) it.remove();
      if (l.isEmpty() && !create) {
        buckets.remove(h);
        return null;
      }
    } else if (create) {
      l = new ArrayList<>(1);
      buckets.put(h, l);
    }
    return l;
  }

  public synchronized V get(Object key) {
    List<Entry<K, V>> l = bucket(key, false);
    if (l != null) for (Entry<K, V> e : l) if (e.key.get() == key) return e.value;
    return null;
  }

  public synchronized V put(K key, V value) {
    List<Entry<K, V>> l = bucket(key, true);
    for (Entry<K, V> e : l) {
      if (e.key.get() == key) {
        V old = e.value;
        e.value = value;
        return old;
      }
    }
    l.add(new Entry<>(key, value));
    return null;
  }
}
