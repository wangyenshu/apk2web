package a2w.jdk.lang;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * java.lang.Runtime.Version (TeaVM's has only feature()): a version string's number, pre-release, build and optional
 * parts, parsed, compared and printed as the JDK specifies. App code's Runtime.Version is this class, and
 * Runtime.version() (a2w.jdk.Compat) is {@link #RUNTIME}: feature 17, the Java level of the platform's core library.
 */
public final class Runtime$Version implements Comparable<Runtime$Version> {
  private static final Pattern FORMAT = Pattern.compile(
      "([1-9][0-9]*(?:(?:\\.0)*\\.[1-9][0-9]*)*)(?:-([a-zA-Z0-9]+))?(?:(\\+)(0|[1-9][0-9]*)?)?(?:-([-a-zA-Z0-9.]+))?");
  /** (not API) what Runtime.version() returns */
  public static final Runtime$Version RUNTIME = parse("17");

  private final List<Integer> version;
  private final Optional<String> pre;
  private final Optional<Integer> build;
  private final Optional<String> optional;

  private Runtime$Version(List<Integer> version, Optional<String> pre, Optional<Integer> build, Optional<String> optional) {
    this.version = Collections.unmodifiableList(version);
    this.pre = pre;
    this.build = build;
    this.optional = optional;
  }

  public static Runtime$Version parse(String s) {
    if (s == null) throw new NullPointerException();
    if (s.isEmpty()) throw new IllegalArgumentException("Empty version string");
    Matcher m = FORMAT.matcher(s);
    if (!m.matches()) throw new IllegalArgumentException("Invalid version string: '" + s + "'");
    List<Integer> v = new ArrayList<>();
    for (String part : m.group(1).split("\\.")) {
      try {
        v.add(Integer.parseInt(part));
      } catch (NumberFormatException e) {
        throw new IllegalArgumentException("Version number component out of range: '" + s + "'");
      }
    }
    Optional<String> pre = Optional.ofNullable(m.group(2));
    Optional<Integer> build;
    try {
      build = m.group(4) == null ? Optional.empty() : Optional.of(Integer.parseInt(m.group(4)));
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("Build number out of range: '" + s + "'");
    }
    String opt = m.group(5);
    boolean plus = m.group(3) != null;
    if (!build.isPresent()) {
      if (plus) {
        if (opt == null) throw new IllegalArgumentException("'+' found with neither build or optional components: '" + s + "'");
        if (pre.isPresent()) throw new IllegalArgumentException("'+' found with pre-release and optional components:'" + s + "'");
      } else if (opt != null && !pre.isPresent()) {
        throw new IllegalArgumentException("optional component must be preceded by a pre-release component or '+': '" + s + "'");
      }
    }
    return new Runtime$Version(v, pre, build, Optional.ofNullable(opt));
  }

  public int feature() { return version.get(0); }
  public int interim() { return version.size() > 1 ? version.get(1) : 0; }
  public int update() { return version.size() > 2 ? version.get(2) : 0; }
  public int patch() { return version.size() > 3 ? version.get(3) : 0; }
  @Deprecated public int major() { return feature(); }
  @Deprecated public int minor() { return interim(); }
  @Deprecated public int security() { return update(); }
  public List<Integer> version() { return version; }
  public Optional<String> pre() { return pre; }
  public Optional<Integer> build() { return build; }
  public Optional<String> optional() { return optional; }

  @Override public int compareTo(Runtime$Version obj) { return compare(obj, false); }
  public int compareToIgnoreOptional(Runtime$Version obj) { return compare(obj, true); }

  private int compare(Runtime$Version o, boolean ignoreOptional) {
    if (o == null) throw new NullPointerException();
    int n = Math.min(version.size(), o.version.size());
    for (int i = 0; i < n; i++) {
      int c = Integer.compare(version.get(i), o.version.get(i));
      if (c != 0) return c;
    }
    int c = Integer.compare(version.size(), o.version.size());
    if (c != 0) return c;
    // a pre-release sorts before the release; numeric identifiers before alphanumeric ones
    if (pre.isPresent() != o.pre.isPresent()) return pre.isPresent() ? -1 : 1;
    if (pre.isPresent()) {
      String a = pre.get(), b = o.pre.get();
      boolean an = a.matches("[0-9]+"), bn = b.matches("[0-9]+");
      if (an && bn) c = new java.math.BigInteger(a).compareTo(new java.math.BigInteger(b));
      else if (an != bn) c = an ? -1 : 1;
      else c = a.compareTo(b);
      if (c != 0) return c;
    }
    if (build.isPresent() != o.build.isPresent()) return build.isPresent() ? 1 : -1;
    if (build.isPresent()) {
      c = build.get().compareTo(o.build.get());
      if (c != 0) return c;
    }
    if (ignoreOptional) return 0;
    if (optional.isPresent() != o.optional.isPresent()) return optional.isPresent() ? 1 : -1;
    return optional.isPresent() ? optional.get().compareTo(o.optional.get()) : 0;
  }

  @Override public String toString() {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < version.size(); i++) {
      if (i > 0) sb.append('.');
      sb.append(version.get(i));
    }
    pre.ifPresent(v -> sb.append('-').append(v));
    if (build.isPresent()) {
      sb.append('+').append(build.get());
      optional.ifPresent(v -> sb.append('-').append(v));
    } else if (optional.isPresent()) {
      sb.append(pre.isPresent() ? "-" : "+-").append(optional.get());
    }
    return sb.toString();
  }

  @Override public boolean equals(Object obj) {
    return obj instanceof Runtime$Version && equalsIgnoreOptional(obj) && optional.equals(((Runtime$Version) obj).optional);
  }
  public boolean equalsIgnoreOptional(Object obj) {
    if (this == obj) return true;
    if (!(obj instanceof Runtime$Version)) return false;
    Runtime$Version o = (Runtime$Version) obj;
    return version.equals(o.version) && pre.equals(o.pre) && build.equals(o.build);
  }
  @Override public int hashCode() {
    int h = 1;
    h = 17 * h + version.hashCode();
    h = 17 * h + pre.hashCode();
    h = 17 * h + build.hashCode();
    h = 17 * h + optional.hashCode();
    return h;
  }
}
