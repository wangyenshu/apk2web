package a2w.jdk.security;

import a2w.jdk.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * java.security.Provider: services registered with putService, or the legacy way as properties ("Type.Algorithm" =
 * class name, "Alg.Alias.Type.Alias" = algorithm, "Type.Algorithm Attribute" = value), looked up case-insensitively.
 */
public abstract class Provider extends java.util.Properties {
  private static final long serialVersionUID = -4298000515446427739L;
  private final String name, info;
  private final double version;
  private final LinkedHashMap<String, Service> services = new LinkedHashMap<>();   // TYPE.ALGORITHM and aliases
  private final LinkedHashMap<String, Service> legacy = new LinkedHashMap<>();
  private boolean legacyChanged = true;
  private boolean initialized;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Provider(a2w.Hidden hidden) { this("", 0, ""); }

  protected Provider(String name, double version, String info) {
    this.name = name;
    this.version = version;
    this.info = info;
    super.put("Provider.id name", String.valueOf(name));
    super.put("Provider.id version", String.valueOf(version));
    super.put("Provider.id info", String.valueOf(info));
    super.put("Provider.id className", getClass().getName());
    initialized = true;
  }

  public String getName() { return name; }
  public double getVersion() { return version; }
  public String getInfo() { return info; }
  public String toString() { return name + " version " + version; }

  // ------------------------------------------------------------------ the properties (legacy registrations)

  private void changed() { legacyChanged = true; }
  public synchronized void clear() { super.clear(); changed(); }
  public synchronized Object put(Object key, Object value) { Object o = super.put(key, value); if (initialized) changed(); return o; }
  public synchronized void putAll(Map<?, ?> t) { super.putAll(t); changed(); }
  public synchronized Object putIfAbsent(Object key, Object value) { Object o = super.putIfAbsent(key, value); changed(); return o; }
  public synchronized Object remove(Object key) { Object o = super.remove(key); changed(); return o; }
  public synchronized boolean remove(Object key, Object value) { boolean b = super.remove(key, value); changed(); return b; }
  public synchronized boolean replace(Object key, Object oldValue, Object newValue) { boolean b = super.replace(key, oldValue, newValue); changed(); return b; }
  public synchronized Object replace(Object key, Object value) { Object o = super.replace(key, value); changed(); return o; }
  public synchronized void replaceAll(java.util.function.BiFunction<? super Object, ? super Object, ?> function) { super.replaceAll(function); changed(); }
  public synchronized Object compute(Object key, java.util.function.BiFunction<? super Object, ? super Object, ?> f) { Object o = super.compute(key, f); changed(); return o; }
  public synchronized Object computeIfAbsent(Object key, java.util.function.Function<? super Object, ?> f) { Object o = super.computeIfAbsent(key, f); changed(); return o; }
  public synchronized Object computeIfPresent(Object key, java.util.function.BiFunction<? super Object, ? super Object, ?> f) { Object o = super.computeIfPresent(key, f); changed(); return o; }
  public synchronized Object merge(Object key, Object value, java.util.function.BiFunction<? super Object, ? super Object, ?> f) { Object o = super.merge(key, value, f); changed(); return o; }
  public synchronized void load(java.io.InputStream inStream) throws java.io.IOException { super.load(inStream); changed(); }
  public Object get(Object key) { return super.get(key); }
  public Object getOrDefault(Object key, Object defaultValue) { return super.getOrDefault(key, defaultValue); }
  public String getProperty(String key) { return super.getProperty(key); }
  public synchronized void forEach(java.util.function.BiConsumer<? super Object, ? super Object> action) { super.forEach(action); }
  public java.util.Enumeration<Object> keys() { return super.keys(); }
  public java.util.Enumeration<Object> elements() { return super.elements(); }
  public Set<Object> keySet() { return Collections.unmodifiableSet(super.keySet()); }
  public java.util.Collection<Object> values() { return Collections.unmodifiableCollection(super.values()); }
  public Set<Map.Entry<Object, Object>> entrySet() { return Collections.unmodifiableSet(super.entrySet()); }

  private static String key(String type, String algorithm) { return type.toUpperCase(Locale.ENGLISH) + "." + algorithm.toUpperCase(Locale.ENGLISH); }

  /** the services the properties describe */
  private synchronized void parseLegacy() {
    if (!legacyChanged) return;
    legacyChanged = false;
    legacy.clear();
    HashMap<String, String> aliases = new HashMap<>();
    HashMap<String, Map<String, String>> attrs = new HashMap<>();
    for (Map.Entry<Object, Object> e : super.entrySet()) {
      if (!(e.getKey() instanceof String) || !(e.getValue() instanceof String)) continue;
      String k = ((String) e.getKey()).trim(), v = ((String) e.getValue()).trim();
      if (k.startsWith("Provider.")) continue;
      if (k.startsWith("Alg.Alias.")) { aliases.put(k.substring(10), v); continue; }
      int dot = k.indexOf('.');
      if (dot <= 0) continue;
      String type = k.substring(0, dot), rest = k.substring(dot + 1);
      int sp = rest.indexOf(' ');
      if (sp > 0) {
        attrs.computeIfAbsent(key(type, rest.substring(0, sp)), x -> new HashMap<>()).put(rest.substring(sp + 1).trim(), v);
        continue;
      }
      if (services.containsKey(key(type, rest))) continue;
      legacy.put(key(type, rest), new Service(this, type, rest, v, new ArrayList<>(), new HashMap<>()));
    }
    for (Map.Entry<String, Map<String, String>> e : attrs.entrySet()) {
      Service s = legacy.get(e.getKey());
      if (s != null) s.attributes.putAll(e.getValue());
    }
    for (Map.Entry<String, String> e : aliases.entrySet()) {
      String a = e.getKey();
      int dot = a.indexOf('.');
      if (dot <= 0) continue;
      String type = a.substring(0, dot);
      Service s = legacy.get(key(type, e.getValue()));
      if (s != null) {
        s.aliases.add(a.substring(dot + 1));
        legacy.put(key(type, a.substring(dot + 1)), s);
      }
    }
  }

  public synchronized Service getService(String type, String algorithm) {
    if (type == null || algorithm == null) throw new NullPointerException();
    Service s = services.get(key(type, algorithm));
    if (s != null) return s;
    parseLegacy();
    return legacy.get(key(type, algorithm));
  }

  public synchronized Set<Service> getServices() {
    parseLegacy();
    LinkedHashSet<Service> r = new LinkedHashSet<>(services.values());
    r.addAll(legacy.values());
    return Collections.unmodifiableSet(r);
  }

  protected synchronized void putService(Service s) {
    if (s == null) throw new NullPointerException();
    if (s.getProvider() != this) throw new IllegalArgumentException("service.getProvider() must match this Provider object");
    services.put(key(s.type, s.algorithm), s);
    for (String a : s.aliases) services.put(key(s.type, a), s);
    // the legacy strings, as the JDK writes them (parseLegacy skips what services already holds)
    super.put(s.type + "." + s.algorithm, s.className);
    for (String a : s.aliases) super.put("Alg.Alias." + s.type + "." + a, s.algorithm);
    for (Map.Entry<String, String> e : s.attributes.entrySet()) super.put(s.type + "." + s.algorithm + " " + e.getKey(), e.getValue());
  }

  protected synchronized void removeService(Service s) {
    if (s == null) throw new NullPointerException();
    if (!services.values().removeIf(x -> x == s)) return;
    super.remove(s.type + "." + s.algorithm);
    for (String a : s.aliases) super.remove("Alg.Alias." + s.type + "." + a);
    for (String k : s.attributes.keySet()) super.remove(s.type + "." + s.algorithm + " " + k);
  }

  /** java.security.Provider.Service */
  public static class Service {
    private final Provider provider;
    private final String type, algorithm, className;
    final List<String> aliases;
    final Map<String, String> attributes;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Service(a2w.Hidden hidden) { this(null, "", "", "", null, null); }

    public Service(Provider provider, String type, String algorithm, String className, List<String> aliases, Map<String, String> attributes) {
      if (provider == null && type.isEmpty()) {
        this.provider = null;
      } else if (provider == null || type == null || algorithm == null || className == null) {
        throw new NullPointerException();
      } else {
        this.provider = provider;
      }
      this.type = type;
      this.algorithm = algorithm;
      this.className = className;
      this.aliases = aliases == null ? new ArrayList<>() : new ArrayList<>(aliases);
      this.attributes = new LinkedHashMap<>();
      if (attributes != null) for (Map.Entry<String, String> e : attributes.entrySet()) this.attributes.put(e.getKey(), e.getValue());
    }

    public final String getType() { return type; }
    public final String getAlgorithm() { return algorithm; }
    public final Provider getProvider() { return provider; }
    public final String getClassName() { return className; }
    public final String getAttribute(String name) {
      if (name == null) throw new NullPointerException();
      for (Map.Entry<String, String> e : attributes.entrySet()) if (e.getKey().equalsIgnoreCase(name)) return e.getValue();
      return null;
    }
    /** a list of the aliases (runtime use) */
    public final List<String> aliases() { return Collections.unmodifiableList(aliases); }

    /**
     * A new implementation object: the class named by getClassName, made with the converter's registered constructors
     * (a constructor taking constructorParameter when there is one).
     */
    public Object newInstance(Object constructorParameter) throws NoSuchAlgorithmException {
      Object o = constructorParameter == null ? a2w.Reflection.newInstance(className, new Class<?>[0])
          : a2w.Reflection.newInstance(className, new Class<?>[] {constructorParameter.getClass()}, constructorParameter);
      if (o == null) throw new NoSuchAlgorithmException("Error constructing implementation (algorithm: " + algorithm + ", provider: "
          + (provider == null ? null : provider.getName()) + ", class: " + className + ")");
      return o;
    }

    /** a key parameter fits when the SupportedKeyClasses or SupportedKeyFormats attributes allow it (or there are none) */
    public boolean supportsParameter(Object parameter) {
      String classes = getAttribute("SupportedKeyClasses"), formats = getAttribute("SupportedKeyFormats");
      if (classes == null && formats == null) return true;
      if (parameter == null) return false;
      if (!(parameter instanceof a2w.jdk.sec.Key)) throw new a2w.jdk.security.InvalidParameterException("Parameter must be instanceof Key for engine " + type);
      a2w.jdk.sec.Key k = (a2w.jdk.sec.Key) parameter;
      if (formats != null && k.getFormat() != null) {
        for (String f : formats.split("\\|")) if (f.trim().equalsIgnoreCase(k.getFormat())) return true;
      }
      if (classes != null) {
        for (String c : classes.split("\\|")) {
          String name = c.trim(), linked = linkedName(name);
          for (Class<?> x = k.getClass(); x != null; x = x.getSuperclass()) {
            if (implementsNamed(x, name, linked)) return true;
          }
        }
      }
      return false;
    }

    private static boolean implementsNamed(Class<?> c, String name, String linked) {
      if (c.getName().equals(name) || c.getName().equals(linked)) return true;
      for (Class<?> i : c.getInterfaces()) if (implementsNamed(i, name, linked)) return true;
      return false;
    }

    /** the class app code is linked to for a JDK class name (java.security.interfaces.RSAPrivateKey, say) */
    private static String linkedName(String name) {
      if (name.equals("java.security.Key")) return "a2w.jdk.sec.Key";
      if (name.startsWith("javax.crypto.")) return "a2w.jdk.crypto." + name.substring(13);
      if (name.startsWith("javax.")) return "a2w.jdk.javax." + name.substring(6);
      if (name.startsWith("java.")) return "a2w.jdk." + name.substring(5);
      return name;
    }

    public String toString() {
      String a = aliases.isEmpty() ? "" : "\r\n  aliases: " + aliases;
      String at = attributes.isEmpty() ? "" : "\r\n  attributes: " + attributes;
      return (provider == null ? "" : provider.getName()) + ": " + type + "." + algorithm + " -> " + className + a + at + "\r\n";
    }
  }
}
