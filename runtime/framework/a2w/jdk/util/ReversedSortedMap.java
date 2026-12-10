package a2w.jdk.util;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.SortedMap;

/**
 * (not API) SortedMap.reversed() of a map that is not a NavigableMap: a view in the opposite order. Lookups, puts and
 * removals go to the map; iteration walks a snapshot of its keys backwards (removing through the iterator removes
 * from the map).
 */
public final class ReversedSortedMap<K, V> extends AbstractMap<K, V> implements SortedMap<K, V> {
  private final SortedMap<K, V> m;

  public ReversedSortedMap(SortedMap<K, V> m) { this.m = m; }

  @SuppressWarnings("unchecked")
  @Override public Comparator<? super K> comparator() {
    Comparator<? super K> c = m.comparator();
    return c == null ? (Comparator<? super K>) Collections.reverseOrder() : Collections.reverseOrder(c);
  }

  @Override public int size() { return m.size(); }
  @Override public boolean containsKey(Object key) { return m.containsKey(key); }
  @Override public V get(Object key) { return m.get(key); }
  @Override public V put(K key, V value) { return m.put(key, value); }
  @Override public V remove(Object key) { return m.remove(key); }
  @Override public void clear() { m.clear(); }

  @Override public K firstKey() { return m.lastKey(); }
  @Override public K lastKey() { return m.firstKey(); }

  /** before toKey in this order: after it in the map's */
  @Override public SortedMap<K, V> headMap(K toKey) {
    SortedMap<K, V> tail = new java.util.TreeMap<>(m.comparator());
    tail.putAll(m.tailMap(toKey));
    tail.remove(toKey);
    return new ReversedSortedMap<>(tail);
  }
  @Override public SortedMap<K, V> tailMap(K fromKey) {
    SortedMap<K, V> head = new java.util.TreeMap<>(m.comparator());
    head.putAll(m.headMap(fromKey));
    if (m.containsKey(fromKey)) head.put(fromKey, m.get(fromKey));
    return new ReversedSortedMap<>(head);
  }
  @Override public SortedMap<K, V> subMap(K fromKey, K toKey) { return tailMap(fromKey).headMap(toKey); }

  @Override public Set<Map.Entry<K, V>> entrySet() {
    return new AbstractSet<Map.Entry<K, V>>() {
      @Override public int size() { return m.size(); }
      @Override public Iterator<Map.Entry<K, V>> iterator() {
        final List<K> keys = new ArrayList<>(m.keySet());
        return new Iterator<Map.Entry<K, V>>() {
          private int i = keys.size() - 1;
          private K last;
          private boolean removable;
          @Override public boolean hasNext() { return i >= 0; }
          @Override public Map.Entry<K, V> next() {
            if (i < 0) throw new NoSuchElementException();
            last = keys.get(i--);
            removable = true;
            final K k = last;
            return new AbstractMap.SimpleEntry<K, V>(k, m.get(k)) {
              @Override public V setValue(V value) {
                super.setValue(value);
                return m.put(k, value);
              }
            };
          }
          @Override public void remove() {
            if (!removable) throw new IllegalStateException();
            removable = false;
            m.remove(last);
          }
        };
      }
    };
  }

  public SortedMap<K, V> reversed() { return m; }
}
