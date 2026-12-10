package com.android.internal.util;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The parts of AOSP's com.android.internal.util.CollectionUtils ported framework sources use. */
public final class CollectionUtils {
  private CollectionUtils() {}
  public static boolean isEmpty(Collection<?> cur) { return cur == null || cur.isEmpty(); }
  public static boolean isEmpty(Map<?, ?> cur) { return cur == null || cur.isEmpty(); }
  public static <T> boolean isEmpty(T[] array) { return array == null || array.length == 0; }
  public static int size(Collection<?> cur) { return cur != null ? cur.size() : 0; }
  public static int size(Map<?, ?> cur) { return cur != null ? cur.size() : 0; }
  public static <T> List<T> emptyIfNull(List<T> cur) { return cur == null ? Collections.emptyList() : cur; }
  public static <T> Set<T> emptyIfNull(Set<T> cur) { return cur == null ? Collections.emptySet() : cur; }
  public static <K, V> Map<K, V> emptyIfNull(Map<K, V> cur) { return cur == null ? Collections.emptyMap() : cur; }
  public static <T> boolean contains(Collection<T> cur, T val) { return cur != null && cur.contains(val); }
  public static <T> T firstOrNull(List<T> cur) { return isEmpty(cur) ? null : cur.get(0); }
}
