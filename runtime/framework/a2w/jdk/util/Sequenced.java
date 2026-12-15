package a2w.jdk.util;

import java.util.*;

/**
 * Collections.unmodifiableSequencedCollection, unmodifiableSequencedSet and unmodifiableSequencedMap (Java 21, API 35),
 * which TeaVM's class library lacks: read-only views of a sequenced collection, set or map, whose reversed views,
 * iterators, key, value and entry views and entries are read-only too. A view of the same kind is not wrapped again.
 */
@SuppressWarnings({"unchecked", "rawtypes"})
public final class Sequenced {
  private Sequenced() {}

  public static <T> SequencedCollection<T> collection(SequencedCollection<? extends T> c) {
    if (Objects.requireNonNull(c).getClass() == Coll.class) return (SequencedCollection<T>) c;
    return new Coll<>((SequencedCollection<T>) c);
  }
  public static <T> SequencedSet<T> set(SequencedSet<? extends T> s) {
    if (Objects.requireNonNull(s).getClass() == SSet.class) return (SequencedSet<T>) s;
    return new SSet<>((SequencedSet<T>) s);
  }
  public static <K, V> SequencedMap<K, V> map(SequencedMap<? extends K, ? extends V> m) {
    if (Objects.requireNonNull(m).getClass() == SMap.class) return (SequencedMap<K, V>) m;
    return new SMap<>((SequencedMap<K, V>) m);
  }

  static UnsupportedOperationException uoe() { return new UnsupportedOperationException(); }
  static <E> Iterator<E> readOnly(Iterator<E> i) {
    return new Iterator<E>() {
      public boolean hasNext() { return i.hasNext(); }
      public E next() { return i.next(); }
      public void remove() { throw uoe(); }
    };
  }
  static <K, V> Map.Entry<K, V> entry(Map.Entry<K, V> e) { return e == null ? null : new AbstractMap.SimpleImmutableEntry<>(e); }

  static class Coll<E> extends AbstractCollection<E> implements SequencedCollection<E>, java.io.Serializable {
    final SequencedCollection<E> c;
    Coll(SequencedCollection<E> c) { this.c = c; }
    public int size() { return c.size(); }
    public boolean isEmpty() { return c.isEmpty(); }
    public boolean contains(Object o) { return c.contains(o); }
    public boolean containsAll(Collection<?> o) { return c.containsAll(o); }
    public Object[] toArray() { return c.toArray(); }
    public <T> T[] toArray(T[] a) { return c.toArray(a); }
    public String toString() { return c.toString(); }
    public Iterator<E> iterator() { return readOnly(c.iterator()); }
    public boolean add(E e) { throw uoe(); }
    public boolean remove(Object o) { throw uoe(); }
    public boolean addAll(Collection<? extends E> o) { throw uoe(); }
    public boolean removeAll(Collection<?> o) { throw uoe(); }
    public boolean retainAll(Collection<?> o) { throw uoe(); }
    public boolean removeIf(java.util.function.Predicate<? super E> p) { throw uoe(); }
    public void clear() { throw uoe(); }
    public SequencedCollection<E> reversed() { return new Coll<>(c.reversed()); }
    public E getFirst() { return c.getFirst(); }
    public E getLast() { return c.getLast(); }
    public void addFirst(E e) { throw uoe(); }
    public void addLast(E e) { throw uoe(); }
    public E removeFirst() { throw uoe(); }
    public E removeLast() { throw uoe(); }
  }

  static class SSet<E> extends Coll<E> implements SequencedSet<E> {
    SSet(SequencedSet<E> s) { super(s); }
    @Override public SequencedSet<E> reversed() { return new SSet<>(((SequencedSet<E>) c).reversed()); }
    @Override public boolean equals(Object o) { return o == this || c.equals(o); }
    @Override public int hashCode() { return c.hashCode(); }
  }

  /** a map's entries: each one read-only */
  static final class Entries<K, V> extends SSet<Map.Entry<K, V>> {
    Entries(SequencedSet<Map.Entry<K, V>> s) { super(s); }
    @Override public Iterator<Map.Entry<K, V>> iterator() {
      Iterator<Map.Entry<K, V>> i = c.iterator();
      return new Iterator<Map.Entry<K, V>>() {
        public boolean hasNext() { return i.hasNext(); }
        public Map.Entry<K, V> next() { return entry(i.next()); }
        public void remove() { throw uoe(); }
      };
    }
    @Override public Object[] toArray() {
      Object[] a = c.toArray();
      for (int i = 0; i < a.length; i++) a[i] = entry((Map.Entry<K, V>) a[i]);
      return a;
    }
    @Override public <T> T[] toArray(T[] a) {
      T[] r = c.toArray(a);
      for (int i = 0; i < r.length && i < size(); i++) r[i] = (T) entry((Map.Entry<K, V>) r[i]);
      return r;
    }
    @Override public SequencedSet<Map.Entry<K, V>> reversed() { return new Entries<>(((SequencedSet<Map.Entry<K, V>>) c).reversed()); }
    @Override public Map.Entry<K, V> getFirst() { return entry(c.getFirst()); }
    @Override public Map.Entry<K, V> getLast() { return entry(c.getLast()); }
  }

  static final class SMap<K, V> extends AbstractMap<K, V> implements SequencedMap<K, V>, java.io.Serializable {
    final SequencedMap<K, V> m;
    SMap(SequencedMap<K, V> m) { this.m = m; }
    public int size() { return m.size(); }
    public boolean isEmpty() { return m.isEmpty(); }
    public boolean containsKey(Object k) { return m.containsKey(k); }
    public boolean containsValue(Object v) { return m.containsValue(v); }
    public V get(Object k) { return m.get(k); }
    public V getOrDefault(Object k, V d) { return m.getOrDefault(k, d); }
    public V put(K k, V v) { throw uoe(); }
    public V remove(Object k) { throw uoe(); }
    public void putAll(Map<? extends K, ? extends V> o) { throw uoe(); }
    public void clear() { throw uoe(); }
    public V putIfAbsent(K k, V v) { throw uoe(); }
    public boolean remove(Object k, Object v) { throw uoe(); }
    public boolean replace(K k, V o, V v) { throw uoe(); }
    public V replace(K k, V v) { throw uoe(); }
    public void replaceAll(java.util.function.BiFunction<? super K, ? super V, ? extends V> f) { throw uoe(); }
    public V computeIfAbsent(K k, java.util.function.Function<? super K, ? extends V> f) { throw uoe(); }
    public V computeIfPresent(K k, java.util.function.BiFunction<? super K, ? super V, ? extends V> f) { throw uoe(); }
    public V compute(K k, java.util.function.BiFunction<? super K, ? super V, ? extends V> f) { throw uoe(); }
    public V merge(K k, V v, java.util.function.BiFunction<? super V, ? super V, ? extends V> f) { throw uoe(); }
    public void forEach(java.util.function.BiConsumer<? super K, ? super V> f) { m.forEach(f); }
    public Set<Map.Entry<K, V>> entrySet() { return sequencedEntrySet(); }
    public Set<K> keySet() { return sequencedKeySet(); }
    public Collection<V> values() { return sequencedValues(); }
    public SequencedMap<K, V> reversed() { return new SMap<>(m.reversed()); }
    public Map.Entry<K, V> firstEntry() { return entry(m.firstEntry()); }
    public Map.Entry<K, V> lastEntry() { return entry(m.lastEntry()); }
    public Map.Entry<K, V> pollFirstEntry() { throw uoe(); }
    public Map.Entry<K, V> pollLastEntry() { throw uoe(); }
    public V putFirst(K k, V v) { throw uoe(); }
    public V putLast(K k, V v) { throw uoe(); }
    public SequencedSet<K> sequencedKeySet() { return new SSet<>(m.sequencedKeySet()); }
    public SequencedCollection<V> sequencedValues() { return new Coll<>(m.sequencedValues()); }
    public SequencedSet<Map.Entry<K, V>> sequencedEntrySet() { return new Entries<>(m.sequencedEntrySet()); }
    @Override public boolean equals(Object o) { return o == this || m.equals(o); }
    @Override public int hashCode() { return m.hashCode(); }
    @Override public String toString() { return m.toString(); }
  }
}
