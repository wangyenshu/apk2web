package a2w.jdk.security;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** java.security.Security: the installed providers, in preference order, and the security properties. */
public final class Security {
  private Security() {}
  private static final java.util.Properties PROPS = new java.util.Properties();
  static {
    // Android's java.security properties
    PROPS.put("securerandom.source", "file:/dev/urandom");
    PROPS.put("keystore.type", "BKS");
    PROPS.put("ssl.KeyManagerFactory.algorithm", "PKIX");
    PROPS.put("ssl.TrustManagerFactory.algorithm", "PKIX");
    PROPS.put("securerandom.strongAlgorithms", "SHA1PRNG:AndroidOpenSSL");
    PROPS.put("jdk.tls.disabledAlgorithms", "SSLv3, RC4, DES, 3DES_EDE_CBC, anon, NULL");
    for (int i = 0; i < a2w.crypto.jca.Providers.DEFAULT.length; i++) PROPS.put("security.provider." + (i + 1), a2w.crypto.jca.Providers.DEFAULT[i]);
  }

  private static List<Provider> list() { return a2w.crypto.jca.Providers.installed(); }

  public static synchronized Provider[] getProviders() { return list().toArray(new Provider[0]); }

  public static synchronized Provider getProvider(String name) {
    if (name == null) return null;
    for (Provider p : list()) if (name.equals(p.getName())) return p;
    return null;
  }

  /** 1-based position; -1 when a provider of that name is installed */
  public static synchronized int insertProviderAt(Provider provider, int position) {
    if (provider == null) throw new NullPointerException("provider == null");
    if (getProvider(provider.getName()) != null) return -1;
    List<Provider> l = list();
    int i = position < 1 || position > l.size() ? l.size() : position - 1;
    l.add(i, provider);
    a2w.crypto.jca.Providers.changed();
    return i + 1;
  }

  public static int addProvider(Provider provider) { return insertProviderAt(provider, 0); }

  public static synchronized void removeProvider(String name) {
    if (list().removeIf(p -> p.getName().equals(name))) a2w.crypto.jca.Providers.changed();
  }

  public static Provider[] getProviders(String filter) {
    if (filter == null) throw new NullPointerException();
    int colon = filter.indexOf(':');
    LinkedHashMap<String, String> m = new LinkedHashMap<>();
    if (colon < 0) m.put(filter.trim(), "");
    else m.put(filter.substring(0, colon).trim(), filter.substring(colon + 1).trim());
    return getProviders(m);
  }

  /** providers that offer every "Type.Algorithm" (with "Type.Algorithm Attribute" = value conditions) */
  public static synchronized Provider[] getProviders(Map<String, String> filter) {
    if (filter == null) throw new NullPointerException();
    if (filter.isEmpty()) return null;
    List<Provider> r = new ArrayList<>();
    outer:
    for (Provider p : list()) {
      for (Map.Entry<String, String> e : filter.entrySet()) {
        String k = e.getKey().trim();
        int dot = k.indexOf('.');
        if (dot <= 0) throw new a2w.jdk.security.InvalidParameterException("Invalid filter: " + k);
        String type = k.substring(0, dot), rest = k.substring(dot + 1);
        int sp = rest.indexOf(' ');
        String alg = sp < 0 ? rest : rest.substring(0, sp), attr = sp < 0 ? null : rest.substring(sp + 1).trim();
        Provider.Service s = p.getService(type, alg);
        if (s == null) continue outer;
        if (attr != null) {
          String v = s.getAttribute(attr);
          if (v == null || !matches(attr, v, e.getValue())) continue outer;
        }
      }
      r.add(p);
    }
    return r.isEmpty() ? null : r.toArray(new Provider[0]);
  }

  private static boolean matches(String attr, String have, String want) {
    if (want == null || want.isEmpty()) return true;
    if (attr.equalsIgnoreCase("KeySize")) {
      try { return Integer.parseInt(have.trim()) >= Integer.parseInt(want.trim()); } catch (NumberFormatException e) { return false; }
    }
    for (String h : have.split("\\|")) if (h.trim().equalsIgnoreCase(want.trim())) return true;
    return false;
  }

  public static String getProperty(String key) {
    if (key == null) throw new NullPointerException("key == null");
    String v = PROPS.getProperty(key);
    return v == null ? null : v.trim();
  }

  public static void setProperty(String key, String datnum) { PROPS.put(key, datnum); }

  /** the algorithm names (upper case) of a service type, across the providers */
  public static Set<String> getAlgorithms(String serviceName) {
    TreeSet<String> r = new TreeSet<>();
    if (serviceName == null || serviceName.isEmpty() || serviceName.endsWith(".")) return Collections.unmodifiableSet(r);
    for (Provider p : getProviders()) {
      for (Provider.Service s : p.getServices()) {
        if (s.getType().equalsIgnoreCase(serviceName)) r.add(s.getAlgorithm().toUpperCase(Locale.ENGLISH));
      }
    }
    return Collections.unmodifiableSet(r);
  }

  @Deprecated
  public static String getAlgorithmProperty(String algName, String propName) {
    if (algName == null || propName == null) return null;
    String prop = "Alg." + propName + "." + algName;
    for (Provider p : getProviders()) {
      for (Map.Entry<Object, Object> e : p.entrySet()) {
        if (e.getKey() instanceof String && ((String) e.getKey()).equalsIgnoreCase(prop)) return (String) e.getValue();
      }
    }
    return null;
  }
}
