package a2w.jdk.util;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.Objects;
import java.util.Set;

/**
 * java.util.ResourceBundle for app code and the framework: bundles found by name the way the platform finds them
 * (candidate locales, then the fallback locale, then the base bundle), as the app's ListResourceBundle subclasses (made
 * through the linker's reflection tables) or .properties files at the root of the APK (the class loader's resources on
 * Android). TeaVM's class only knows bundles registered at build time and has no Control.
 */
public abstract class ResourceBundle {
  protected ResourceBundle parent;
  private String name;
  private Locale locale = Locale.ROOT;
  private volatile Set<String> ownKeys;

  public ResourceBundle() { }

  public static final ResourceBundle getBundle(String baseName) { return getBundleImpl(baseName, Locale.getDefault(), Control.INSTANCE); }
  public static final ResourceBundle getBundle(String baseName, Control control) { return getBundleImpl(baseName, Locale.getDefault(), control); }
  public static final ResourceBundle getBundle(String baseName, Locale locale) { return getBundleImpl(baseName, locale, Control.INSTANCE); }
  public static final ResourceBundle getBundle(String baseName, Locale targetLocale, Control control) { return getBundleImpl(baseName, targetLocale, control); }
  public static ResourceBundle getBundle(String baseName, Locale locale, ClassLoader loader) {
    if (loader == null) throw new NullPointerException();
    return getBundleImpl(baseName, locale, Control.INSTANCE);
  }
  public static ResourceBundle getBundle(String baseName, Locale targetLocale, ClassLoader loader, Control control) {
    if (loader == null) throw new NullPointerException();
    return getBundleImpl(baseName, targetLocale, control);
  }

  public static final void clearCache() { synchronized (CACHE) { CACHE.clear(); } }
  public static final void clearCache(ClassLoader loader) {
    if (loader == null) throw new NullPointerException();
    clearCache();
  }

  protected abstract Object handleGetObject(String key);
  public abstract Enumeration<String> getKeys();

  public final String getString(String key) { return (String) getObject(key); }
  public final String[] getStringArray(String key) { return (String[]) getObject(key); }

  /** from this bundle, else its parents */
  public final Object getObject(String key) {
    Object o = handleGetObject(key);
    if (o != null) return o;
    if (parent != null) return parent.getObject(key);
    throw new MissingResourceException("Can't find resource for bundle " + getClass().getName() + ", key " + key, getClass().getName(), key);
  }

  public Locale getLocale() { return locale; }
  public String getBaseBundleName() { return name; }
  protected void setParent(ResourceBundle parent) { this.parent = parent; }

  public boolean containsKey(String key) {
    if (key == null) throw new NullPointerException();
    for (ResourceBundle rb = this; rb != null; rb = rb.parent) if (rb.handleKeySet().contains(key)) return true;
    return false;
  }

  /** the keys of this bundle and its parents */
  public Set<String> keySet() {
    Set<String> keys = new HashSet<>();
    for (ResourceBundle rb = this; rb != null; rb = rb.parent) keys.addAll(rb.handleKeySet());
    return keys;
  }

  /** the keys this bundle itself has a value for */
  protected Set<String> handleKeySet() {
    Set<String> keys = ownKeys;
    if (keys == null) {
      keys = new HashSet<>();
      for (Enumeration<String> e = getKeys(); e.hasMoreElements(); ) {
        String k = e.nextElement();
        if (handleGetObject(k) != null) keys.add(k);
      }
      ownKeys = keys;
    }
    return keys;
  }

  // ---------------------------------------------------------------- lookup

  private static final Object NONE = new Object();
  /** bundle (or NONE) by base name, locale and control, with the time it was loaded */
  private static final Map<String, Object[]> CACHE = new HashMap<>();

  private static ResourceBundle getBundleImpl(String baseName, Locale target, Control control) {
    if (baseName == null || target == null || control == null) throw new NullPointerException();
    List<String> formats = control.getFormats(baseName);
    if (formats == null) throw new NullPointerException("control.getFormats returned null");
    Throwable[] cause = new Throwable[1];
    ResourceBundle baseOnly = null;
    Set<Locale> tried = new HashSet<>();
    for (Locale l = target; l != null && tried.add(l); l = control.getFallbackLocale(baseName, l)) {
      List<Locale> candidates = control.getCandidateLocales(baseName, l);
      if (candidates == null) throw new IllegalArgumentException("Invalid Control: getCandidateLocales returned null");
      ResourceBundle r = chain(baseName, candidates, formats, control, cause);
      if (r == null) continue;
      // only the base bundle: the fallback locale's bundles come first
      if (!r.locale.equals(Locale.ROOT) || candidates.size() == 1 && candidates.get(0).equals(target)) return r;
      if (baseOnly == null) baseOnly = r;
    }
    if (baseOnly != null) return baseOnly;
    MissingResourceException e = new MissingResourceException("Can't find bundle for base name " + baseName + ", locale " + target, baseName + "_" + target, "");
    if (cause[0] != null) e.initCause(cause[0]);
    throw e;
  }

  /** the bundles found for candidates, each the parent of the one before; the first */
  private static ResourceBundle chain(String baseName, List<Locale> candidates, List<String> formats, Control control, Throwable[] cause) {
    List<ResourceBundle> found = new ArrayList<>();
    for (Locale c : candidates) {
      ResourceBundle b = load(baseName, c, formats, control, cause);
      if (b != null && !found.contains(b)) found.add(b);
    }
    for (int i = 0; i + 1 < found.size(); i++) if (found.get(i).parent == null) found.get(i).setParent(found.get(i + 1));
    return found.isEmpty() ? null : found.get(0);
  }

  private static ResourceBundle load(String baseName, Locale locale, List<String> formats, Control control, Throwable[] cause) {
    String key = baseName + '\u0000' + locale + '\u0000' + formats + '\u0000' + System.identityHashCode(control);
    long ttl = control.getTimeToLive(baseName, locale);
    synchronized (CACHE) {
      Object[] hit = CACHE.get(key);
      if (hit != null) {
        long loaded = (Long) hit[1];
        boolean fresh = ttl == Control.TTL_NO_EXPIRATION_CONTROL || ttl >= 0 && System.currentTimeMillis() - loaded < ttl;
        if (!fresh && hit[0] != NONE && hit[2] != null
            && !control.needsReload(baseName, locale, (String) hit[2], null, (ResourceBundle) hit[0], loaded)) fresh = true;
        if (fresh) return hit[0] == NONE ? null : (ResourceBundle) hit[0];
        CACHE.remove(key);
      }
    }
    ResourceBundle b = null;
    String format = null;
    for (String f : formats) {
      try {
        b = control.newBundle(baseName, locale, f, null, false);
      } catch (LinkageError | Exception e) {
        if (cause[0] == null) cause[0] = e;
      }
      if (b != null) { format = f; break; }
    }
    if (b != null) {
      b.name = baseName;
      b.locale = locale;
    }
    if (ttl != Control.TTL_DONT_CACHE)
      synchronized (CACHE) { CACHE.put(key, new Object[] {b == null ? NONE : b, System.currentTimeMillis(), format}); }
    return b;
  }

  /** java.util.ResourceBundle.Control: how getBundle names, finds, makes and caches bundles */
  public static class Control {
    public static final List<String> FORMAT_DEFAULT = Collections.unmodifiableList(Arrays.asList("java.class", "java.properties"));
    public static final List<String> FORMAT_CLASS = Collections.unmodifiableList(Arrays.asList("java.class"));
    public static final List<String> FORMAT_PROPERTIES = Collections.unmodifiableList(Arrays.asList("java.properties"));
    public static final long TTL_DONT_CACHE = -1L;
    public static final long TTL_NO_EXPIRATION_CONTROL = -2L;

    static final Control INSTANCE = new Control();
    private static final Control CLASS_ONLY = new Fixed(FORMAT_CLASS, true), PROPERTIES_ONLY = new Fixed(FORMAT_PROPERTIES, true);
    private static final Control NO_FALLBACK = new Fixed(FORMAT_DEFAULT, false),
        NO_FALLBACK_CLASS = new Fixed(FORMAT_CLASS, false), NO_FALLBACK_PROPERTIES = new Fixed(FORMAT_PROPERTIES, false);

    protected Control() { }

    public static final Control getControl(List<String> formats) {
      if (formats.equals(FORMAT_PROPERTIES)) return PROPERTIES_ONLY;
      if (formats.equals(FORMAT_CLASS)) return CLASS_ONLY;
      if (formats.equals(FORMAT_DEFAULT)) return INSTANCE;
      throw new IllegalArgumentException();
    }

    public static final Control getNoFallbackControl(List<String> formats) {
      if (formats.equals(FORMAT_DEFAULT)) return NO_FALLBACK;
      if (formats.equals(FORMAT_PROPERTIES)) return NO_FALLBACK_PROPERTIES;
      if (formats.equals(FORMAT_CLASS)) return NO_FALLBACK_CLASS;
      throw new IllegalArgumentException();
    }

    public List<String> getFormats(String baseName) {
      if (baseName == null) throw new NullPointerException();
      return FORMAT_DEFAULT;
    }

    /**
     * locale and its parents: language_country_variant (the variant shortened at each '_'), language_country,
     * language, then the root locale. Norwegian Bokmål ("nb") and Nynorsk ("nn", or "no_NO_NY") are followed by the
     * matching "no" locales.
     */
    public List<Locale> getCandidateLocales(String baseName, Locale locale) {
      if (baseName == null) throw new NullPointerException();
      String language = locale.getLanguage(), country = locale.getCountry(), variant = locale.getVariant();
      List<Locale> out = new ArrayList<>();
      if (language.equals("no") && country.equals("NO") && variant.equals("NY")) {
        standard("nn", "NO", "", out);
        standard("no", "NO", "NY", out);
      } else if (language.equals("nn")) {
        standard("nn", country, variant, out);
        standard("no", "NO", "NY", out);
      } else if (language.equals("nb")) {
        standard("nb", country, variant, out);
        standard("no", country, variant, out);
      } else {
        standard(language, country, variant, out);
      }
      out.add(Locale.ROOT);
      return out;
    }

    private static void standard(String language, String country, String variant, List<Locale> out) {
      if (!variant.isEmpty()) {
        String v = variant;
        while (true) {
          out.add(new Locale(language, country, v));
          int cut = Math.max(v.lastIndexOf('_'), v.lastIndexOf('-'));
          if (cut < 0) break;
          v = v.substring(0, cut);
        }
      }
      if (!country.isEmpty()) out.add(new Locale(language, country));
      if (!language.isEmpty()) out.add(new Locale(language));
    }

    /** the default locale, unless locale is that already */
    public Locale getFallbackLocale(String baseName, Locale locale) {
      if (baseName == null) throw new NullPointerException();
      Locale d = Locale.getDefault();
      return locale.equals(d) ? null : d;
    }

    /**
     * "java.class": the class named toBundleName(baseName, locale), when it is a ResourceBundle; "java.properties":
     * the .properties file of that name (its dots as slashes) at the root of the APK.
     */
    public ResourceBundle newBundle(String baseName, Locale locale, String format, ClassLoader loader, boolean reload)
        throws IllegalAccessException, InstantiationException, IOException {
      String bundleName = toBundleName(baseName, locale);
      if (format.equals("java.class")) {
        Class<?> c;
        try {
          c = a2w.Reflection.forName(bundleName);
        } catch (ClassNotFoundException e) {
          return null;
        }
        if (!ResourceBundle.class.isAssignableFrom(c)) throw new ClassCastException(c.getName() + " cannot be cast to ResourceBundle");
        Object o = a2w.Reflection.newInstance(bundleName, new Class<?>[0]);
        if (o == null) throw new InstantiationException(bundleName);
        return (ResourceBundle) o;
      }
      if (format.equals("java.properties")) {
        String resource = toResourceName(bundleName, "properties");
        byte[] b = a2w.Host.apkRead(resource);
        return b == null ? null : new PropertyResourceBundle(new ByteArrayInputStream(b));
      }
      throw new IllegalArgumentException("unknown format: " + format);
    }

    public long getTimeToLive(String baseName, Locale locale) {
      if (baseName == null || locale == null) throw new NullPointerException();
      return TTL_NO_EXPIRATION_CONTROL;
    }

    /** whether an expired bundle changed: APK resources and classes do not */
    public boolean needsReload(String baseName, Locale locale, String format, ClassLoader loader, ResourceBundle bundle, long loadTime) {
      if (bundle == null) throw new NullPointerException();
      return false;
    }

    public String toBundleName(String baseName, Locale locale) {
      if (locale == Locale.ROOT) return baseName;
      String language = locale.getLanguage(), country = locale.getCountry(), variant = locale.getVariant();
      if (language.isEmpty() && country.isEmpty() && variant.isEmpty()) return baseName;
      StringBuilder sb = new StringBuilder(baseName).append('_');
      if (!variant.isEmpty()) sb.append(language).append('_').append(country).append('_').append(variant);
      else if (!country.isEmpty()) sb.append(language).append('_').append(country);
      else sb.append(language);
      return sb.toString();
    }

    public final String toResourceName(String bundleName, String suffix) {
      return bundleName.replace('.', '/') + '.' + suffix;
    }
  }

  /** the controls getControl and getNoFallbackControl give */
  private static final class Fixed extends Control {
    private final List<String> formats;
    private final boolean fallback;
    Fixed(List<String> formats, boolean fallback) {
      this.formats = formats;
      this.fallback = fallback;
    }
    @Override public List<String> getFormats(String baseName) {
      if (baseName == null) throw new NullPointerException();
      return formats;
    }
    @Override public Locale getFallbackLocale(String baseName, Locale locale) {
      if (baseName == null || locale == null) throw new NullPointerException();
      return fallback ? super.getFallbackLocale(baseName, locale) : null;
    }
  }
}
