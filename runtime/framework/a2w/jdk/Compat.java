package a2w.jdk;

import a2w.Reflection;

/**
 * Hand-written replacements for JDK members TeaVM's class library lacks. When the linker (tools/jarproc) finds a
 * call to a missing member of a JDK class, it looks here first for a static method named {@code <SimpleClass>_<name>}
 * taking the receiver first (for instance members), and only generates a no-op stub when there is none.
 */
public final class Compat {
  private Compat() {}

  // ---- java.security.SecureRandom through the providers (a2w.crypto.jca.Providers), java.security.Permission
  private static java.security.SecureRandom secureRandom(a2w.crypto.jca.Providers.Found f, String algorithm) throws NoSuchAlgorithmException {
    if (f.spi instanceof java.security.SecureRandom) return (java.security.SecureRandom) f.spi;
    if (!(f.spi instanceof a2w.jdk.security.SecureRandomSpi)) throw new NoSuchAlgorithmException(algorithm + " SecureRandom not available");
    return new a2w.jdk.ctor.SecureRandom((a2w.jdk.security.SecureRandomSpi) f.spi, f.provider, algorithm);
  }
  public static java.security.SecureRandom SecureRandom_getInstance(String algorithm) throws NoSuchAlgorithmException {
    return secureRandom(a2w.crypto.jca.Providers.find("SecureRandom", algorithm), algorithm);
  }
  public static java.security.SecureRandom SecureRandom_getInstance(String algorithm, String provider)
      throws NoSuchAlgorithmException, a2w.jdk.security.NoSuchProviderException {
    return secureRandom(a2w.crypto.jca.Providers.find("SecureRandom", algorithm, provider), algorithm);
  }
  public static java.security.SecureRandom SecureRandom_getInstance(String algorithm, a2w.jdk.security.Provider provider) throws NoSuchAlgorithmException {
    return secureRandom(a2w.crypto.jca.Providers.find("SecureRandom", algorithm, provider), algorithm);
  }
  /** no provider here takes DRBG parameters */
  public static java.security.SecureRandom SecureRandom_getInstance(String algorithm, a2w.jdk.security.SecureRandomParameters params)
      throws NoSuchAlgorithmException {
    if (params == null) throw new IllegalArgumentException("params cannot be null");
    a2w.crypto.jca.Providers.find("SecureRandom", algorithm);
    throw new NoSuchAlgorithmException(algorithm + " SecureRandom not available");
  }
  public static java.security.SecureRandom SecureRandom_getInstance(String algorithm, a2w.jdk.security.SecureRandomParameters params, String provider)
      throws NoSuchAlgorithmException, a2w.jdk.security.NoSuchProviderException {
    if (params == null) throw new IllegalArgumentException("params cannot be null");
    a2w.crypto.jca.Providers.find("SecureRandom", algorithm, provider);
    throw new NoSuchAlgorithmException("no such algorithm: " + algorithm + " for provider " + provider);
  }
  public static java.security.SecureRandom SecureRandom_getInstance(String algorithm, a2w.jdk.security.SecureRandomParameters params,
      a2w.jdk.security.Provider provider) throws NoSuchAlgorithmException {
    if (params == null) throw new IllegalArgumentException("params cannot be null");
    a2w.crypto.jca.Providers.find("SecureRandom", algorithm, provider);
    throw new NoSuchAlgorithmException("no such algorithm: " + algorithm + " for provider " + provider.getName());
  }
  /** Android's securerandom.strongAlgorithms: SHA1PRNG from AndroidOpenSSL */
  public static java.security.SecureRandom SecureRandom_getInstanceStrong() throws NoSuchAlgorithmException { return SecureRandom_getInstance("SHA1PRNG"); }
  public static a2w.jdk.security.Provider SecureRandom_getProvider(java.security.SecureRandom r) {
    if (r instanceof a2w.jdk.ctor.SecureRandom && ((a2w.jdk.ctor.SecureRandom) r).spi() != null) return ((a2w.jdk.ctor.SecureRandom) r).provider();
    return a2w.crypto.jca.Providers.installed().isEmpty() ? null : a2w.crypto.jca.Providers.installed().get(0);
  }
  public static a2w.jdk.security.SecureRandomParameters SecureRandom_getParameters(java.security.SecureRandom r) {
    if (r instanceof a2w.jdk.ctor.SecureRandom && ((a2w.jdk.ctor.SecureRandom) r).spi() != null) {
      return a2w.jdk.security.Engines.parameters(((a2w.jdk.ctor.SecureRandom) r).spi());
    }
    return null;
  }
  public static void SecureRandom_nextBytes(java.security.SecureRandom r, byte[] bytes, a2w.jdk.security.SecureRandomParameters params) {
    if (params == null) throw new IllegalArgumentException("params cannot be null");
    if (bytes == null) throw new NullPointerException("bytes cannot be null");
    if (r instanceof a2w.jdk.ctor.SecureRandom && ((a2w.jdk.ctor.SecureRandom) r).spi() != null) {
      a2w.jdk.security.Engines.nextBytes(((a2w.jdk.ctor.SecureRandom) r).spi(), bytes, params);
      return;
    }
    throw new UnsupportedOperationException();
  }
  public static void SecureRandom_reseed(java.security.SecureRandom r, a2w.jdk.security.SecureRandomParameters params) {
    if (params == null) throw new IllegalArgumentException("params cannot be null");
    if (r instanceof a2w.jdk.ctor.SecureRandom && ((a2w.jdk.ctor.SecureRandom) r).spi() != null) {
      a2w.jdk.security.Engines.reseed(((a2w.jdk.ctor.SecureRandom) r).spi(), params);
      return;
    }
    throw new UnsupportedOperationException();
  }
  /** Android's Permission.newPermissionCollection (no SecurityManager): a Permissions, which implies everything */
  public static a2w.jdk.security.PermissionCollection Permission_newPermissionCollection(java.security.Permission p) { return new a2w.jdk.security.Permissions(); }

  // ---- the same, called on the subclasses (a call site names its receiver's static type)
  public static long HttpURLConnection_getContentLengthLong(java.net.HttpURLConnection c) { return URLConnection_getContentLengthLong(c); }
  public static long HttpURLConnection_getHeaderFieldLong(java.net.HttpURLConnection c, String name, long dflt) { return URLConnection_getHeaderFieldLong(c, name, dflt); }

  // ---- null CharSequence arguments of StringBuilder/StringBuffer (TeaVM throws; Java uses "null"), see Link.NULL_SAFE
  public static StringBuilder StringBuilder_appendCS(StringBuilder b, CharSequence s) { return s == null ? b.append("null") : b.append(s); }
  public static StringBuilder StringBuilder_appendCSRange(StringBuilder b, CharSequence s, int start, int end) { return b.append(s == null ? "null" : s, start, end); }
  public static StringBuilder StringBuilder_appendSB(StringBuilder b, StringBuffer s) { return s == null ? b.append("null") : b.append(s); }
  public static StringBuilder StringBuilder_insertCS(StringBuilder b, int offset, CharSequence s) { return b.insert(offset, s == null ? "null" : s); }
  public static StringBuilder StringBuilder_insertCSRange(StringBuilder b, int offset, CharSequence s, int start, int end) { return b.insert(offset, s == null ? "null" : s, start, end); }
  public static StringBuffer StringBuffer_appendCS(StringBuffer b, CharSequence s) { return s == null ? b.append("null") : b.append(s); }
  public static StringBuffer StringBuffer_appendCSRange(StringBuffer b, CharSequence s, int start, int end) { return b.append(s == null ? "null" : s, start, end); }
  public static StringBuffer StringBuffer_appendSB(StringBuffer b, StringBuffer s) { return s == null ? b.append("null") : b.append(s); }
  public static StringBuffer StringBuffer_insertCS(StringBuffer b, int offset, CharSequence s) { return b.insert(offset, s == null ? "null" : s); }
  public static StringBuffer StringBuffer_insertCSRange(StringBuffer b, int offset, CharSequence s, int start, int end) { return b.insert(offset, s == null ? "null" : s, start, end); }
  public static boolean ConcurrentHashMap_contains(java.util.concurrent.ConcurrentHashMap<?, ?> m, Object v) { return m.containsValue(v); }

  // ---- overloads and members TeaVM's class library lacks
  public static java.util.random.RandomGenerator RandomGenerator_getDefault() { return a2w.jdk.util.random.Statics.getDefault(); }
  public static java.util.random.RandomGenerator RandomGenerator_of(String name) { return a2w.jdk.util.random.Statics.of(name); }
  public static double RandomGenerator_nextExponential(java.util.random.RandomGenerator r) { return a2w.jdk.util.random.Statics.nextExponential(r); }
  public static java.util.Random Random_from(java.util.random.RandomGenerator g) { return a2w.jdk.util.random.Statics.randomFrom(g); }
  public static void Thread_sleep(long ms, int nanos) throws InterruptedException { Thread.sleep(ms + (nanos > 0 && ms == 0 ? 1 : 0)); }
  public static void Object_wait(Object o, long ms, int nanos) throws InterruptedException { o.wait(ms + (nanos > 0 && ms == 0 ? 1 : 0)); }
  public static String System_mapLibraryName(String n) { return "lib" + n + ".so"; }
  /** the heap limit an app sees (Dalvik's growth limit on a 1 GB device) */
  public static long Runtime_maxMemory(Runtime r) { return 256L << 20; }
  public static void Runtime_runFinalization(Runtime r) {}
  public static void Runtime_addShutdownHook(Runtime r, Thread t) {}
  public static boolean Runtime_removeShutdownHook(Runtime r, Thread t) { return true; }
  public static void PrintStream_print(java.io.PrintStream p, boolean b) { p.print(String.valueOf(b)); }
  public static void PrintStream_print(java.io.PrintStream p, float f) { p.print(String.valueOf(f)); }
  public static void PrintStream_println(java.io.PrintStream p, char[] c) { p.println(new String(c)); }
  public static void PrintStream_print(java.io.PrintStream p, char[] c) { p.print(new String(c)); }
  public static String Locale_getScript(java.util.Locale l) { return ""; }
  public static String Locale_getUnicodeLocaleType(java.util.Locale l, String key) { return null; }
  public static java.util.Locale Locale_forLanguageTag(String tag) {
    String[] p = tag.replace('_', '-').split("-");
    if (p.length == 0 || p[0].isEmpty() || p[0].equals("und")) return java.util.Locale.ROOT;
    String region = "";
    for (int i = 1; i < p.length; i++) if (p[i].length() == 2 || p[i].length() == 3 && Character.isDigit(p[i].charAt(0))) { region = p[i]; break; }
    return new java.util.Locale(p[0], region);
  }
  public static String Locale_toLanguageTag(java.util.Locale l) {
    String c = l.getCountry();
    return (l.getLanguage().isEmpty() ? "und" : l.getLanguage()) + (c.isEmpty() ? "" : "-" + c);
  }
  /** Unicode bidirectional class (a2w.UnicodeData) */
  public static byte Character_getDirectionality(int cp) { return Character.isValidCodePoint(cp) ? (byte) a2w.UnicodeData.lookup(a2w.UnicodeData.DIRECTIONALITY, cp) : Character.DIRECTIONALITY_UNDEFINED; }
  public static byte Character_getDirectionality(char c) { return Character_getDirectionality((int) c); }
  public static boolean Class_isAnonymousClass(Class<?> c) {
    String n = c.getName();
    int i = n.lastIndexOf('$');
    return i >= 0 && i + 1 < n.length() && Character.isDigit(n.charAt(i + 1));
  }
  /** from the binary name (TeaVM's needs enclosing-class metadata that dex2jar output does not always carry) */
  public static String Class_getCanonicalName(Class<?> c) {
    if (c.isArray()) { String n = Class_getCanonicalName(c.getComponentType()); return n == null ? null : n + "[]"; }
    if (c.isPrimitive()) return c.getName();
    if (Class_isAnonymousClass(c)) return null;   // anonymous and local classes (Outer$1, Outer$1Local) have none
    return c.getName().replace('$', '.');
  }
  public static java.lang.reflect.Type[] Class_getGenericInterfaces(Class<?> c) { return a2w.Generics.interfaces(c); }
  public static java.lang.reflect.Type Class_getGenericSuperclass(Class<?> c) { return a2w.Generics.superclass(c); }
  /** the APK's Java resource (relative to the class's package unless absolute), as a jar: URL */
  public static java.net.URL Class_getResource(Class<?> c, String name) {
    if (name == null) return null;
    String n = name.startsWith("/") ? name.substring(1) : c.getName().replace('.', '/').replaceAll("/[^/]*$", "/") + name;
    return apkResource(n);
  }
  /** an entry of the app's APK as a jar: URL on the APK's file, or null */
  public static java.net.URL apkResource(String name) {
    if (name == null || name.isEmpty()) return null;
    String n = name.startsWith("/") ? name.substring(1) : name;
    if (a2w.Host.apkMethod(n) < 0) return null;
    try {
      return new java.net.URL("jar:file:" + android.content.pm.ApplicationInfo.app().sourceDir + "!/" + n);
    } catch (java.net.MalformedURLException e) {
      return null;
    }
  }
  public static java.io.InputStream Class_getResourceAsStream(Class<?> c, String name) {
    // Java resources packed in the APK root (what class-loader resources are on Android)
    String n = name.startsWith("/") ? name.substring(1) : c.getName().replace('.', '/').replaceAll("/[^/]*$", "/") + name;
    byte[] b = a2w.Host.apkRead(n);
    return b == null ? null : new java.io.ByteArrayInputStream(b);
  }
  public static java.io.InputStream ClassLoader_getResourceAsStream(ClassLoader l, String name) {
    if (l instanceof a2w.jdk.net.URLClassLoader) return ((a2w.jdk.net.URLClassLoader) l).getResourceAsStream(name);
    byte[] b = a2w.Host.apkRead(name.startsWith("/") ? name.substring(1) : name);
    return b == null ? null : new java.io.ByteArrayInputStream(b);
  }
  public static java.util.Enumeration<java.net.URL> ClassLoader_getResources(ClassLoader l, String name) throws java.io.IOException {
    if (l instanceof a2w.jdk.net.URLClassLoader) return ((a2w.jdk.net.URLClassLoader) l).getResources(name);
    if (l instanceof dalvik.system.BaseDexClassLoader) return ((dalvik.system.BaseDexClassLoader) l).getResources(name);
    java.net.URL u = apkResource(name);
    return u == null ? java.util.Collections.<java.net.URL>emptyEnumeration() : java.util.Collections.enumeration(java.util.Collections.singletonList(u));
  }

  // ---- reflection: answered from the per-app tables the linker generates (a2w.gen.Reflect)
  public static a2w.jdk.reflect.Constructor Class_getConstructor(Class<?> c, Class<?>[] params) throws NoSuchMethodException {
    a2w.jdk.reflect.Constructor k = a2w.jdk.reflect.Constructor.find(c, params);
    if (k == null) throw new NoSuchMethodException(c.getName() + ".<init>");
    return k;
  }
  public static a2w.jdk.reflect.Constructor Class_getDeclaredConstructor(Class<?> c, Class<?>[] params) throws NoSuchMethodException {
    return Class_getConstructor(c, params);
  }
  public static a2w.jdk.reflect.Constructor[] Class_getConstructors(Class<?> c) { return a2w.jdk.reflect.Constructor.all(c); }
  public static a2w.jdk.reflect.Constructor[] Class_getDeclaredConstructors(Class<?> c) { return a2w.jdk.reflect.Constructor.all(c); }
  public static a2w.jdk.reflect.Method Class_getMethod(Class<?> c, String name, Class<?>[] params) throws NoSuchMethodException {
    a2w.jdk.reflect.Method m = a2w.jdk.reflect.Method.find(c, name, params, true);
    if (m == null) throw new NoSuchMethodException(c.getName() + "." + name);
    return m;
  }
  public static a2w.jdk.reflect.Method Class_getDeclaredMethod(Class<?> c, String name, Class<?>[] params) throws NoSuchMethodException {
    a2w.jdk.reflect.Method m = a2w.jdk.reflect.Method.find(c, name, params, false);
    if (m == null) throw new NoSuchMethodException(c.getName() + "." + name);
    return m;
  }
  public static a2w.jdk.reflect.Method[] Class_getMethods(Class<?> c) { return a2w.jdk.reflect.Method.all(c, true); }
  public static a2w.jdk.reflect.Method[] Class_getDeclaredMethods(Class<?> c) { return a2w.jdk.reflect.Method.all(c, false); }
  public static a2w.jdk.reflect.Field Class_getField(Class<?> c, String name) throws NoSuchFieldException { return a2w.jdk.reflect.Field.find(c, name); }
  public static a2w.jdk.reflect.Field Class_getDeclaredField(Class<?> c, String name) throws NoSuchFieldException { return a2w.jdk.reflect.Field.findDeclared(c, name); }
  public static a2w.jdk.reflect.Field[] Class_getFields(Class<?> c) { return a2w.jdk.reflect.Field.all(c, false); }
  public static a2w.jdk.reflect.Field[] Class_getDeclaredFields(Class<?> c) { return a2w.jdk.reflect.Field.all(c, true); }
  public static Object Class_newInstance(Class<?> c) throws InstantiationException, IllegalAccessException {
    Object o = Reflection.construct(c, 0, null);
    if (o == null) throw new InstantiationException(c.getName());
    return o;
  }
  public static ClassLoader Class_getClassLoader(Class<?> c) { return Loader.INSTANCE; }
  public static Class<?> ClassLoader_loadClass(ClassLoader l, String name) throws ClassNotFoundException { return Reflection.forName(name); }
  public static ClassLoader Thread_getContextClassLoader(Thread t) {
    synchronized (contextLoaders) {
      return contextLoaders.containsKey(t) ? contextLoaders.get(t) : Loader.INSTANCE;
    }
  }
  private static final java.util.WeakHashMap<Thread, ClassLoader> contextLoaders = new java.util.WeakHashMap<>();
  public static void Thread_setContextClassLoader(Thread t, ClassLoader cl) {
    synchronized (contextLoaders) { contextLoaders.put(t, cl); }
  }
  public static ClassLoader ClassLoader_getSystemClassLoader() { return Loader.INSTANCE; }
  public static ClassLoader ClassLoader_getParent(ClassLoader l) {
    return l instanceof dalvik.system.BaseDexClassLoader ? ((dalvik.system.BaseDexClassLoader) l).a2w$parent() : null;
  }

  /** what getClassLoader() returns: loadClass answers from the generated name table */
  public static final class Loader extends ClassLoader {
    static final Loader INSTANCE = new Loader();
    Loader() { super(null); }
    @Override public Class<?> loadClass(String name) throws ClassNotFoundException { return Reflection.forName(name); }
  }
  public static java.io.IOException DirectoryIteratorException_getCause(java.nio.file.DirectoryIteratorException e) { return (java.io.IOException) ((Throwable) e).getCause(); }

  // ---- java.time conversions of JDK classes (API 26+); TeaVM presents the ThreeTen backport as java.time
  public static java.time.Instant Date_toInstant(java.util.Date d) { return java.time.Instant.ofEpochMilli(d.getTime()); }
  public static java.util.Date Date_from(java.time.Instant i) {
    try { return new java.util.Date(i.toEpochMilli()); } catch (ArithmeticException e) { throw new IllegalArgumentException(e); }
  }
  public static java.time.Instant Calendar_toInstant(java.util.Calendar c) { return java.time.Instant.ofEpochMilli(c.getTimeInMillis()); }
  public static java.time.ZonedDateTime GregorianCalendar_toZonedDateTime(java.util.GregorianCalendar c) {
    return java.time.ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(c.getTimeInMillis()), TimeZone_toZoneId(c.getTimeZone()));
  }
  public static java.util.GregorianCalendar GregorianCalendar_from(java.time.ZonedDateTime z) {
    java.util.GregorianCalendar c = new java.util.GregorianCalendar(TimeZone_getTimeZone(z.getZone()));
    c.setGregorianChange(new java.util.Date(Long.MIN_VALUE));   // proleptic, ISO weeks: like java.time
    c.setFirstDayOfWeek(java.util.Calendar.MONDAY);
    c.setMinimalDaysInFirstWeek(4);
    try {
      c.setTimeInMillis(Math.addExact(Math.multiplyExact(z.toEpochSecond(), 1000L), z.get(java.time.temporal.ChronoField.MILLI_OF_SECOND)));
    } catch (ArithmeticException e) { throw new IllegalArgumentException(e); }
    return c;
  }
  public static java.time.ZoneId TimeZone_toZoneId(java.util.TimeZone tz) {
    String id = tz.getID();
    return java.time.ZoneId.of(id, java.time.ZoneId.SHORT_IDS);
  }
  public static java.util.TimeZone TimeZone_getTimeZone(java.time.ZoneId z) {
    String id = z.getId();
    char c = id.charAt(0);
    if (c == '+' || c == '-') id = "GMT" + id;
    else if (c == 'Z' && id.length() == 1) id = "UTC";
    return java.util.TimeZone.getTimeZone(id);
  }
  private static final java.util.concurrent.TimeUnit[] TIME_UNITS = {java.util.concurrent.TimeUnit.NANOSECONDS,
      java.util.concurrent.TimeUnit.MICROSECONDS, java.util.concurrent.TimeUnit.MILLISECONDS, java.util.concurrent.TimeUnit.SECONDS,
      java.util.concurrent.TimeUnit.MINUTES, java.util.concurrent.TimeUnit.HOURS, java.util.concurrent.TimeUnit.DAYS};
  private static final java.time.temporal.ChronoUnit[] CHRONO_UNITS = {java.time.temporal.ChronoUnit.NANOS,
      java.time.temporal.ChronoUnit.MICROS, java.time.temporal.ChronoUnit.MILLIS, java.time.temporal.ChronoUnit.SECONDS,
      java.time.temporal.ChronoUnit.MINUTES, java.time.temporal.ChronoUnit.HOURS, java.time.temporal.ChronoUnit.DAYS};
  public static java.time.temporal.ChronoUnit TimeUnit_toChronoUnit(java.util.concurrent.TimeUnit u) { return CHRONO_UNITS[u.ordinal()]; }
  public static java.util.concurrent.TimeUnit TimeUnit_of(java.time.temporal.ChronoUnit c) {
    java.util.Objects.requireNonNull(c, "chronoUnit");
    for (int i = 0; i < CHRONO_UNITS.length; i++) if (CHRONO_UNITS[i] == c) return TIME_UNITS[i];
    throw new IllegalArgumentException("No TimeUnit equivalent for " + c);
  }
  /** Duration in this unit, truncated toward zero, saturated at Long.MIN_VALUE / MAX_VALUE */
  public static long TimeUnit_convert(java.util.concurrent.TimeUnit u, java.time.Duration d) {
    java.math.BigInteger n = java.math.BigInteger.valueOf(d.getSeconds()).multiply(java.math.BigInteger.valueOf(1_000_000_000L))
        .add(java.math.BigInteger.valueOf(d.getNano())).divide(java.math.BigInteger.valueOf(u.toNanos(1)));
    if (n.bitLength() > 63) return n.signum() > 0 ? Long.MAX_VALUE : Long.MIN_VALUE;
    return n.longValue();
  }
  public static java.time.LocalDateTime ZipEntry_getTimeLocal(java.util.zip.ZipEntry e) {
    long t = e.getTime();
    return t == -1 ? null : java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(t), java.time.ZoneId.systemDefault());
  }
  public static void ZipEntry_setTimeLocal(java.util.zip.ZipEntry e, java.time.LocalDateTime t) {
    e.setTime(t.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli());
  }

  // ---- Unicode properties TeaVM's Character lacks (a2w.UnicodeData, from the JDK's tables)
  private static boolean prop(String runs, int cp) { return Character.isValidCodePoint(cp) && a2w.UnicodeData.lookup(runs, cp) != 0; }
  public static boolean Character_isMirrored(int cp) { return prop(a2w.UnicodeData.MIRRORED, cp); }
  public static boolean Character_isMirrored(char c) { return prop(a2w.UnicodeData.MIRRORED, c); }
  public static boolean Character_isIdeographic(int cp) { return prop(a2w.UnicodeData.IDEOGRAPHIC, cp); }
  public static boolean Character_isEmoji(int cp) { return prop(a2w.UnicodeData.EMOJI, cp); }
  public static boolean Character_isEmojiPresentation(int cp) { return prop(a2w.UnicodeData.EMOJI_PRESENTATION, cp); }
  public static boolean Character_isEmojiModifier(int cp) { return prop(a2w.UnicodeData.EMOJI_MODIFIER, cp); }
  public static boolean Character_isEmojiModifierBase(int cp) { return prop(a2w.UnicodeData.EMOJI_MODIFIER_BASE, cp); }
  public static boolean Character_isEmojiComponent(int cp) { return prop(a2w.UnicodeData.EMOJI_COMPONENT, cp); }
  public static boolean Character_isExtendedPictographic(int cp) { return prop(a2w.UnicodeData.EXTENDED_PICTOGRAPHIC, cp); }
  public static String Character_toString(int cp) { return new String(Character.toChars(cp)); }
  /** as Android: ICU's name (its extended name for a control character), else the block and code point */
  public static String Character_getName(int cp) {
    if (!Character.isValidCodePoint(cp)) throw new IllegalArgumentException(String.format("Not a valid Unicode code point: 0x%X", cp));
    boolean control = cp <= 0x1f || (cp >= 0x7f && cp <= 0x9f);
    String name = control ? a2w.CharNames.extendedName(cp) : a2w.CharNames.name(cp);
    if (name != null) return name;
    if (Character.getType(cp) == Character.UNASSIGNED) return null;
    String hex = Integer.toHexString(cp).toUpperCase(java.util.Locale.ROOT);
    a2w.jdk.lang.Character$UnicodeBlock block = a2w.jdk.lang.Character$UnicodeBlock.of(cp);
    return block != null ? block.toString().replace('_', ' ') + " " + hex : hex;
  }
  public static int Character_codePointOf(String name) {
    name = name.trim().toUpperCase(java.util.Locale.ROOT);
    int cp = a2w.CharNames.fromExtendedName(name);
    if (cp != -1) return cp;
    try {
      int off = name.lastIndexOf(' ');
      if (off != -1) {
        cp = Integer.parseInt(name.substring(off + 1), 16);
        if (Character.isValidCodePoint(cp) && name.equals(Character_getName(cp))) return cp;
      }
    } catch (Exception x) {
      // not a block name and code point
    }
    throw new IllegalArgumentException("Unrecognized character name :" + name);
  }

  // ---- java.lang number methods of newer JDKs
  public static int Integer_parseUnsignedInt(String s) { return Integer_parseUnsignedInt(s, 10); }
  public static int Integer_parseUnsignedInt(String s, int radix) {
    if (s == null) throw new NumberFormatException("Cannot parse null string: null");
    if (s.startsWith("-")) throw new NumberFormatException("Illegal leading minus sign on unsigned string " + s + ".");
    long v = Long.parseLong(s, radix);
    if ((v >>> 32) != 0) throw new NumberFormatException("String value " + s + " exceeds range of unsigned int.");
    return (int) v;
  }
  public static int Integer_parseUnsignedInt(CharSequence s, int begin, int end, int radix) {
    java.util.Objects.checkFromToIndex(begin, end, s.length());
    return Integer_parseUnsignedInt(s.subSequence(begin, end).toString(), radix);
  }
  public static long Long_parseUnsignedLong(String s) { return Long_parseUnsignedLong(s, 10); }
  public static long Long_parseUnsignedLong(String s, int radix) {
    if (s == null) throw new NumberFormatException("Cannot parse null string: null");
    if (s.startsWith("-")) throw new NumberFormatException("Illegal leading minus sign on unsigned string " + s + ".");
    java.math.BigInteger v = new java.math.BigInteger(s, radix);
    if (v.bitLength() > 64) throw new NumberFormatException("String value " + s + " exceeds range of unsigned long.");
    return v.longValue();
  }
  public static long Long_parseUnsignedLong(CharSequence s, int begin, int end, int radix) {
    java.util.Objects.checkFromToIndex(begin, end, s.length());
    return Long_parseUnsignedLong(s.subSequence(begin, end).toString(), radix);
  }
  public static int Long_hashCode(long v) { return (int) (v ^ (v >>> 32)); }
  public static int Integer_compress(int i, int mask) {
    int r = 0;
    for (int bit = 0, out = 0; bit < 32; bit++) if ((mask >>> bit & 1) != 0) { r |= (i >>> bit & 1) << out; out++; }
    return r;
  }
  public static int Integer_expand(int i, int mask) {
    int r = 0;
    for (int bit = 0, in = 0; bit < 32; bit++) if ((mask >>> bit & 1) != 0) { r |= (i >>> in & 1) << bit; in++; }
    return r;
  }
  public static long Long_compress(long i, long mask) {
    long r = 0;
    for (int bit = 0, out = 0; bit < 64; bit++) if ((mask >>> bit & 1) != 0) { r |= (i >>> bit & 1) << out; out++; }
    return r;
  }
  public static long Long_expand(long i, long mask) {
    long r = 0;
    for (int bit = 0, in = 0; bit < 64; bit++) if ((mask >>> bit & 1) != 0) { r |= (i >>> in & 1) << bit; in++; }
    return r;
  }
  public static long Math_multiplyFull(int x, int y) { return (long) x * (long) y; }
  public static long Math_multiplyHigh(long x, long y) {
    long x1 = x >> 32, x2 = x & 0xFFFFFFFFL, y1 = y >> 32, y2 = y & 0xFFFFFFFFL;
    long z2 = x2 * y2, t = x1 * y2 + (z2 >>> 32), z1 = t & 0xFFFFFFFFL, z0 = t >> 32;
    z1 += x2 * y1;
    return x1 * y1 + z0 + (z1 >> 32);
  }
  public static long Math_unsignedMultiplyHigh(long x, long y) { return Math_multiplyHigh(x, y) + (y & (x >> 63)) + (x & (y >> 63)); }
  /** a * b + c rounded once, as java.lang.Math.fma does it (exact product and sum in BigDecimal) */
  public static double Math_fma(double a, double b, double c) {
    if (Double.isNaN(a) || Double.isNaN(b) || Double.isNaN(c)) return Double.NaN;
    boolean inf = Double.isInfinite(a) || Double.isInfinite(b) || Double.isInfinite(c);
    if (inf || a == 0.0 || b == 0.0) return a * b + c;
    java.math.BigDecimal p = new java.math.BigDecimal(a).multiply(new java.math.BigDecimal(b));
    if (c == 0.0) {
      // the exact product, rounded once; a zero sum keeps the product's sign
      return p.doubleValue();
    }
    java.math.BigDecimal s = p.add(new java.math.BigDecimal(c));
    return s.signum() == 0 ? 0.0 : s.doubleValue();
  }
  public static float Math_fma(float a, float b, float c) {
    if (Float.isNaN(a) || Float.isNaN(b) || Float.isNaN(c)) return Float.NaN;
    if (Float.isInfinite(a) || Float.isInfinite(b) || Float.isInfinite(c) || a == 0f || b == 0f) return a * b + c;
    // the double product of two floats is exact; the sum then rounds once to float through BigDecimal
    java.math.BigDecimal s = new java.math.BigDecimal((double) a * (double) b).add(new java.math.BigDecimal(c));
    return s.signum() == 0 ? 0f : s.floatValue();
  }

  // ---- String methods of newer JDKs and old deprecated ones
  public static String String_indent(String s, int n) {
    if (s.isEmpty()) return "";
    StringBuilder b = new StringBuilder();
    for (Object o : String_lines(s).toArray()) {
      String line = (String) o;
      if (n > 0) for (int k = 0; k < n; k++) b.append(' ');
      else if (n < 0) {
        int ws = 0;
        while (ws < line.length() && (n == Integer.MIN_VALUE || ws < -n) && Character.isWhitespace(line.charAt(ws))) ws++;
        line = line.substring(ws);
      }
      b.append(line).append('\n');
    }
    return b.toString();
  }
  public static java.util.stream.Stream<String> String_lines(String s) {
    java.util.ArrayList<String> l = new java.util.ArrayList<>();
    int start = 0, n = s.length();
    for (int i = 0; i < n; i++) {
      char c = s.charAt(i);
      if (c == '\n' || c == '\r') {
        l.add(s.substring(start, i));
        if (c == '\r' && i + 1 < n && s.charAt(i + 1) == '\n') i++;
        start = i + 1;
      }
    }
    if (start < n) l.add(s.substring(start));
    return l.stream();
  }
  public static <R> R String_transform(String s, java.util.function.Function<? super String, ? extends R> f) { return f.apply(s); }
  /** the deprecated getBytes(int, int, byte[], int): the low byte of each char */
  @SuppressWarnings("deprecation")
  public static void String_getBytes(String s, int srcBegin, int srcEnd, byte[] dst, int dstBegin) {
    if (srcBegin < 0 || srcBegin > srcEnd || srcEnd > s.length()) throw new StringIndexOutOfBoundsException("srcBegin " + srcBegin + ", srcEnd " + srcEnd + ", length " + s.length());
    for (int i = srcBegin; i < srcEnd; i++) dst[dstBegin++] = (byte) s.charAt(i);
  }

  // ---- java.lang.Thread and Runtime members of a single-process page
  public static long Thread_threadId(Thread t) { return t.getId(); }
  public static boolean Thread_isVirtual(Thread t) { return false; }
  public static void Thread_onSpinWait() {}
  public static void Thread_checkAccess(Thread t) {}
  public static void Thread_dumpStack() { new Exception("Stack trace").printStackTrace(); }
  public static int Thread_countStackFrames(Thread t) { return t.getStackTrace().length; }
  /** Android: these were never supported */
  public static void Thread_stop(Thread t) { throw new UnsupportedOperationException(); }
  public static void Thread_stop(Thread t, Throwable obj) { throw new UnsupportedOperationException(); }
  public static void Thread_suspend(Thread t) { throw new UnsupportedOperationException(); }
  public static void Thread_resume(Thread t) { throw new UnsupportedOperationException(); }
  public static void Thread_destroy(Thread t) { throw new UnsupportedOperationException(); }
  public static java.util.Map<String, String> System_getenv() {
    java.util.HashMap<String, String> m = new java.util.HashMap<>();
    for (String kv : android.system.Os.environ()) { int i = kv.indexOf('='); if (i > 0) m.put(kv.substring(0, i), kv.substring(i + 1)); }
    return java.util.Collections.unmodifiableMap(m);
  }
  public static java.io.InputStream Runtime_getLocalizedInputStream(Runtime r, java.io.InputStream in) { return in; }
  public static java.io.OutputStream Runtime_getLocalizedOutputStream(Runtime r, java.io.OutputStream out) { return out; }
  public static void Runtime_traceInstructions(Runtime r, boolean on) {}
  public static void Runtime_traceMethodCalls(Runtime r, boolean on) {}
  /** the page runs no other programs */
  public static a2w.jdk.lang.Process Runtime_exec(Runtime r, String command) throws java.io.IOException { throw cannotRun(command); }
  public static a2w.jdk.lang.Process Runtime_exec(Runtime r, String command, String[] env) throws java.io.IOException { throw cannotRun(command); }
  public static a2w.jdk.lang.Process Runtime_exec(Runtime r, String command, String[] env, java.io.File dir) throws java.io.IOException { throw cannotRun(command); }
  public static a2w.jdk.lang.Process Runtime_exec(Runtime r, String[] cmd) throws java.io.IOException { throw cannotRun(cmd.length > 0 ? cmd[0] : ""); }
  public static a2w.jdk.lang.Process Runtime_exec(Runtime r, String[] cmd, String[] env) throws java.io.IOException { throw cannotRun(cmd.length > 0 ? cmd[0] : ""); }
  public static a2w.jdk.lang.Process Runtime_exec(Runtime r, String[] cmd, String[] env, java.io.File dir) throws java.io.IOException { throw cannotRun(cmd.length > 0 ? cmd[0] : ""); }
  private static java.io.IOException cannotRun(String command) {
    String prog = command.trim().split("\\s+")[0];
    return new java.io.IOException("Cannot run program \"" + prog + "\": error=13, Permission denied");
  }

  // ---- java.lang.Class members of newer JDKs
  public static Class<?> Class_componentType(Class<?> c) { return c.getComponentType(); }
  public static Class<?> Class_arrayType(Class<?> c) { return java.lang.reflect.Array.newInstance(c, 0).getClass(); }
  public static String Class_descriptorString(Class<?> c) {
    if (c.isPrimitive()) {
      switch (c.getName()) {
        case "int": return "I"; case "long": return "J"; case "boolean": return "Z"; case "byte": return "B"; case "char": return "C";
        case "short": return "S"; case "float": return "F"; case "double": return "D"; default: return "V";
      }
    }
    if (c.isArray()) return "[" + Class_descriptorString(c.getComponentType());
    return "L" + c.getName().replace('.', '/') + ";";
  }
  public static String Class_getPackageName(Class<?> c) {
    while (c.isArray()) c = c.getComponentType();
    if (c.isPrimitive()) return "java.lang";
    String n = c.getName();
    int i = n.lastIndexOf('.');
    return i < 0 ? "" : n.substring(0, i);
  }
  public static boolean Class_isRecord(Class<?> c) { return c.getSuperclass() != null && c.getSuperclass().getName().equals("java.lang.Record"); }
  public static String Class_toGenericString(Class<?> c) {
    if (c.isPrimitive()) return c.getName();
    String kind = c.isAnnotation() ? "@interface " : c.isInterface() ? "interface " : c.isEnum() ? "enum " : Class_isRecord(c) ? "record " : "class ";
    String mods = java.lang.reflect.Modifier.toString(c.getModifiers() & (c.isInterface() ? java.lang.reflect.Modifier.PUBLIC | java.lang.reflect.Modifier.PROTECTED | java.lang.reflect.Modifier.PRIVATE | java.lang.reflect.Modifier.STATIC : 0x0C1F));
    return (mods.isEmpty() ? "" : mods + " ") + kind + c.getName();
  }

  // ---- java.util.concurrent.atomic: the memory-order variants are the plain operations (framework code runs alone)
  public static boolean AtomicBoolean_getPlain(java.util.concurrent.atomic.AtomicBoolean a) { return a.get(); }
  public static boolean AtomicBoolean_getOpaque(java.util.concurrent.atomic.AtomicBoolean a) { return a.get(); }
  public static boolean AtomicBoolean_getAcquire(java.util.concurrent.atomic.AtomicBoolean a) { return a.get(); }
  public static void AtomicBoolean_setPlain(java.util.concurrent.atomic.AtomicBoolean a, boolean v) { a.set(v); }
  public static void AtomicBoolean_setOpaque(java.util.concurrent.atomic.AtomicBoolean a, boolean v) { a.set(v); }
  public static void AtomicBoolean_setRelease(java.util.concurrent.atomic.AtomicBoolean a, boolean v) { a.set(v); }
  public static boolean AtomicBoolean_compareAndExchange(java.util.concurrent.atomic.AtomicBoolean a, boolean e, boolean n) { boolean o = a.get(); if (o == e) a.set(n); return o; }
  public static boolean AtomicBoolean_compareAndExchangeAcquire(java.util.concurrent.atomic.AtomicBoolean a, boolean e, boolean n) { boolean o = a.get(); if (o == e) a.set(n); return o; }
  public static boolean AtomicBoolean_compareAndExchangeRelease(java.util.concurrent.atomic.AtomicBoolean a, boolean e, boolean n) { boolean o = a.get(); if (o == e) a.set(n); return o; }
  public static boolean AtomicBoolean_weakCompareAndSetPlain(java.util.concurrent.atomic.AtomicBoolean a, boolean e, boolean n) { return a.compareAndSet(e, n); }
  public static boolean AtomicBoolean_weakCompareAndSetVolatile(java.util.concurrent.atomic.AtomicBoolean a, boolean e, boolean n) { return a.compareAndSet(e, n); }
  public static boolean AtomicBoolean_weakCompareAndSetAcquire(java.util.concurrent.atomic.AtomicBoolean a, boolean e, boolean n) { return a.compareAndSet(e, n); }
  public static boolean AtomicBoolean_weakCompareAndSetRelease(java.util.concurrent.atomic.AtomicBoolean a, boolean e, boolean n) { return a.compareAndSet(e, n); }
  public static int AtomicInteger_getPlain(java.util.concurrent.atomic.AtomicInteger a) { return a.get(); }
  public static int AtomicInteger_getOpaque(java.util.concurrent.atomic.AtomicInteger a) { return a.get(); }
  public static int AtomicInteger_getAcquire(java.util.concurrent.atomic.AtomicInteger a) { return a.get(); }
  public static void AtomicInteger_setPlain(java.util.concurrent.atomic.AtomicInteger a, int v) { a.set(v); }
  public static void AtomicInteger_setOpaque(java.util.concurrent.atomic.AtomicInteger a, int v) { a.set(v); }
  public static void AtomicInteger_setRelease(java.util.concurrent.atomic.AtomicInteger a, int v) { a.set(v); }
  public static int AtomicInteger_compareAndExchange(java.util.concurrent.atomic.AtomicInteger a, int e, int n) { int o = a.get(); if (o == e) a.set(n); return o; }
  public static int AtomicInteger_compareAndExchangeAcquire(java.util.concurrent.atomic.AtomicInteger a, int e, int n) { int o = a.get(); if (o == e) a.set(n); return o; }
  public static int AtomicInteger_compareAndExchangeRelease(java.util.concurrent.atomic.AtomicInteger a, int e, int n) { int o = a.get(); if (o == e) a.set(n); return o; }
  public static boolean AtomicInteger_weakCompareAndSetPlain(java.util.concurrent.atomic.AtomicInteger a, int e, int n) { return a.compareAndSet(e, n); }
  public static boolean AtomicInteger_weakCompareAndSetVolatile(java.util.concurrent.atomic.AtomicInteger a, int e, int n) { return a.compareAndSet(e, n); }
  public static boolean AtomicInteger_weakCompareAndSetAcquire(java.util.concurrent.atomic.AtomicInteger a, int e, int n) { return a.compareAndSet(e, n); }
  public static boolean AtomicInteger_weakCompareAndSetRelease(java.util.concurrent.atomic.AtomicInteger a, int e, int n) { return a.compareAndSet(e, n); }
  public static long AtomicLong_getPlain(java.util.concurrent.atomic.AtomicLong a) { return a.get(); }
  public static long AtomicLong_getOpaque(java.util.concurrent.atomic.AtomicLong a) { return a.get(); }
  public static long AtomicLong_getAcquire(java.util.concurrent.atomic.AtomicLong a) { return a.get(); }
  public static void AtomicLong_setPlain(java.util.concurrent.atomic.AtomicLong a, long v) { a.set(v); }
  public static void AtomicLong_setOpaque(java.util.concurrent.atomic.AtomicLong a, long v) { a.set(v); }
  public static void AtomicLong_setRelease(java.util.concurrent.atomic.AtomicLong a, long v) { a.set(v); }
  public static long AtomicLong_compareAndExchange(java.util.concurrent.atomic.AtomicLong a, long e, long n) { long o = a.get(); if (o == e) a.set(n); return o; }
  public static long AtomicLong_compareAndExchangeAcquire(java.util.concurrent.atomic.AtomicLong a, long e, long n) { long o = a.get(); if (o == e) a.set(n); return o; }
  public static long AtomicLong_compareAndExchangeRelease(java.util.concurrent.atomic.AtomicLong a, long e, long n) { long o = a.get(); if (o == e) a.set(n); return o; }
  public static boolean AtomicLong_weakCompareAndSetPlain(java.util.concurrent.atomic.AtomicLong a, long e, long n) { return a.compareAndSet(e, n); }
  public static boolean AtomicLong_weakCompareAndSetVolatile(java.util.concurrent.atomic.AtomicLong a, long e, long n) { return a.compareAndSet(e, n); }
  public static boolean AtomicLong_weakCompareAndSetAcquire(java.util.concurrent.atomic.AtomicLong a, long e, long n) { return a.compareAndSet(e, n); }
  public static boolean AtomicLong_weakCompareAndSetRelease(java.util.concurrent.atomic.AtomicLong a, long e, long n) { return a.compareAndSet(e, n); }
  public static <V> V AtomicReference_compareAndExchangeAcquire(java.util.concurrent.atomic.AtomicReference<V> a, V e, V n) { V o = a.get(); if (o == e) a.set(n); return o; }
  public static <V> V AtomicReference_compareAndExchangeRelease(java.util.concurrent.atomic.AtomicReference<V> a, V e, V n) { V o = a.get(); if (o == e) a.set(n); return o; }
  public static <V> boolean AtomicReference_weakCompareAndSetPlain(java.util.concurrent.atomic.AtomicReference<V> a, V e, V n) { return a.compareAndSet(e, n); }
  public static <V> boolean AtomicReference_weakCompareAndSetVolatile(java.util.concurrent.atomic.AtomicReference<V> a, V e, V n) { return a.compareAndSet(e, n); }
  public static <V> boolean AtomicReference_weakCompareAndSetAcquire(java.util.concurrent.atomic.AtomicReference<V> a, V e, V n) { return a.compareAndSet(e, n); }
  public static <V> boolean AtomicReference_weakCompareAndSetRelease(java.util.concurrent.atomic.AtomicReference<V> a, V e, V n) { return a.compareAndSet(e, n); }

  // ---- java.util.Arrays
  static void arrayRange(int length, int from, int to) {
    if (from > to) throw new IllegalArgumentException("fromIndex(" + from + ") > toIndex(" + to + ")");
    if (from < 0) throw new ArrayIndexOutOfBoundsException(from);
    if (to > length) throw new ArrayIndexOutOfBoundsException(to);
  }
  static int cmp_boolean(boolean[] a, int af, int at, boolean[] b, int bf, int bt) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) { boolean x = a[af + i], y = b[bf + i]; int c = Boolean.compare(x, y); if (c != 0) return c; }
    return (at - af) - (bt - bf);
  }
  public static int Arrays_compare(boolean[] a, boolean[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmp_boolean(a, 0, a.length, b, 0, b.length); }
  public static int Arrays_compare(boolean[] a, int af, int at, boolean[] b, int bf, int bt) { arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmp_boolean(a, af, at, b, bf, bt); }
  static int cmp_byte(byte[] a, int af, int at, byte[] b, int bf, int bt) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) { byte x = a[af + i], y = b[bf + i]; int c = Byte.compare(x, y); if (c != 0) return c; }
    return (at - af) - (bt - bf);
  }
  public static int Arrays_compare(byte[] a, byte[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmp_byte(a, 0, a.length, b, 0, b.length); }
  public static int Arrays_compare(byte[] a, int af, int at, byte[] b, int bf, int bt) { arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmp_byte(a, af, at, b, bf, bt); }
  static int cmp_char(char[] a, int af, int at, char[] b, int bf, int bt) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) { char x = a[af + i], y = b[bf + i]; int c = Character.compare(x, y); if (c != 0) return c; }
    return (at - af) - (bt - bf);
  }
  public static int Arrays_compare(char[] a, char[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmp_char(a, 0, a.length, b, 0, b.length); }
  public static int Arrays_compare(char[] a, int af, int at, char[] b, int bf, int bt) { arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmp_char(a, af, at, b, bf, bt); }
  static int cmp_short(short[] a, int af, int at, short[] b, int bf, int bt) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) { short x = a[af + i], y = b[bf + i]; int c = Short.compare(x, y); if (c != 0) return c; }
    return (at - af) - (bt - bf);
  }
  public static int Arrays_compare(short[] a, short[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmp_short(a, 0, a.length, b, 0, b.length); }
  public static int Arrays_compare(short[] a, int af, int at, short[] b, int bf, int bt) { arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmp_short(a, af, at, b, bf, bt); }
  static int cmp_int(int[] a, int af, int at, int[] b, int bf, int bt) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) { int x = a[af + i], y = b[bf + i]; int c = Integer.compare(x, y); if (c != 0) return c; }
    return (at - af) - (bt - bf);
  }
  public static int Arrays_compare(int[] a, int[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmp_int(a, 0, a.length, b, 0, b.length); }
  public static int Arrays_compare(int[] a, int af, int at, int[] b, int bf, int bt) { arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmp_int(a, af, at, b, bf, bt); }
  static int cmp_long(long[] a, int af, int at, long[] b, int bf, int bt) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) { long x = a[af + i], y = b[bf + i]; int c = Long.compare(x, y); if (c != 0) return c; }
    return (at - af) - (bt - bf);
  }
  public static int Arrays_compare(long[] a, long[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmp_long(a, 0, a.length, b, 0, b.length); }
  public static int Arrays_compare(long[] a, int af, int at, long[] b, int bf, int bt) { arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmp_long(a, af, at, b, bf, bt); }
  static int cmp_float(float[] a, int af, int at, float[] b, int bf, int bt) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) { float x = a[af + i], y = b[bf + i]; int c = Float.compare(x, y); if (c != 0) return c; }
    return (at - af) - (bt - bf);
  }
  public static int Arrays_compare(float[] a, float[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmp_float(a, 0, a.length, b, 0, b.length); }
  public static int Arrays_compare(float[] a, int af, int at, float[] b, int bf, int bt) { arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmp_float(a, af, at, b, bf, bt); }
  static int cmp_double(double[] a, int af, int at, double[] b, int bf, int bt) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) { double x = a[af + i], y = b[bf + i]; int c = Double.compare(x, y); if (c != 0) return c; }
    return (at - af) - (bt - bf);
  }
  public static int Arrays_compare(double[] a, double[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmp_double(a, 0, a.length, b, 0, b.length); }
  public static int Arrays_compare(double[] a, int af, int at, double[] b, int bf, int bt) { arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmp_double(a, af, at, b, bf, bt); }
  static int cmpu_byte(byte[] a, int af, int at, byte[] b, int bf, int bt) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) { byte x = a[af + i], y = b[bf + i]; int c = Integer.compare(x & 0xff, y & 0xff); if (c != 0) return c; }
    return (at - af) - (bt - bf);
  }
  public static int Arrays_compareUnsigned(byte[] a, byte[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmpu_byte(a, 0, a.length, b, 0, b.length); }
  public static int Arrays_compareUnsigned(byte[] a, int af, int at, byte[] b, int bf, int bt) { arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmpu_byte(a, af, at, b, bf, bt); }
  static int cmpu_short(short[] a, int af, int at, short[] b, int bf, int bt) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) { short x = a[af + i], y = b[bf + i]; int c = Integer.compare(x & 0xffff, y & 0xffff); if (c != 0) return c; }
    return (at - af) - (bt - bf);
  }
  public static int Arrays_compareUnsigned(short[] a, short[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmpu_short(a, 0, a.length, b, 0, b.length); }
  public static int Arrays_compareUnsigned(short[] a, int af, int at, short[] b, int bf, int bt) { arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmpu_short(a, af, at, b, bf, bt); }
  static int cmpu_int(int[] a, int af, int at, int[] b, int bf, int bt) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) { int x = a[af + i], y = b[bf + i]; int c = Integer.compare(x ^ Integer.MIN_VALUE, y ^ Integer.MIN_VALUE); if (c != 0) return c; }
    return (at - af) - (bt - bf);
  }
  public static int Arrays_compareUnsigned(int[] a, int[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmpu_int(a, 0, a.length, b, 0, b.length); }
  public static int Arrays_compareUnsigned(int[] a, int af, int at, int[] b, int bf, int bt) { arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmpu_int(a, af, at, b, bf, bt); }
  static int cmpu_long(long[] a, int af, int at, long[] b, int bf, int bt) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) { long x = a[af + i], y = b[bf + i]; int c = Long.compare(x ^ Long.MIN_VALUE, y ^ Long.MIN_VALUE); if (c != 0) return c; }
    return (at - af) - (bt - bf);
  }
  public static int Arrays_compareUnsigned(long[] a, long[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmpu_long(a, 0, a.length, b, 0, b.length); }
  public static int Arrays_compareUnsigned(long[] a, int af, int at, long[] b, int bf, int bt) { arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmpu_long(a, af, at, b, bf, bt); }
  static <T extends Comparable<? super T>> int cmpComparable(T[] a, int af, int at, T[] b, int bf, int bt) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) {
      T x = a[af + i], y = b[bf + i];
      if (x != y) { if (x == null || y == null) return x == null ? -1 : 1; int c = x.compareTo(y); if (c != 0) return c; }
    }
    return (at - af) - (bt - bf);
  }
  public static <T extends Comparable<? super T>> int Arrays_compare(T[] a, T[] b) { if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmpComparable(a, 0, a.length, b, 0, b.length); }
  public static <T extends Comparable<? super T>> int Arrays_compare(T[] a, int af, int at, T[] b, int bf, int bt) { arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmpComparable(a, af, at, b, bf, bt); }
  static <T> int cmpWith(T[] a, int af, int at, T[] b, int bf, int bt, java.util.Comparator<? super T> c) {
    int n = Math.min(at - af, bt - bf);
    for (int i = 0; i < n; i++) { T x = a[af + i], y = b[bf + i]; if (x != y) { int r = c.compare(x, y); if (r != 0) return r; } }
    return (at - af) - (bt - bf);
  }
  public static <T> int Arrays_compare(T[] a, T[] b, java.util.Comparator<? super T> c) { java.util.Objects.requireNonNull(c); if (a == b) return 0; if (a == null || b == null) return a == null ? -1 : 1; return cmpWith(a, 0, a.length, b, 0, b.length, c); }
  public static <T> int Arrays_compare(T[] a, int af, int at, T[] b, int bf, int bt, java.util.Comparator<? super T> c) { java.util.Objects.requireNonNull(c); arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return cmpWith(a, af, at, b, bf, bt, c); }
  static <T> int mismatchWith(T[] a, int af, int at, T[] b, int bf, int bt, java.util.Comparator<? super T> c) {
    int la = at - af, lb = bt - bf, n = Math.min(la, lb);
    for (int i = 0; i < n; i++) { T x = a[af + i], y = b[bf + i]; if (x != y && c.compare(x, y) != 0) return i; }
    return la == lb ? -1 : n;
  }
  public static <T> int Arrays_mismatch(T[] a, T[] b, java.util.Comparator<? super T> c) { java.util.Objects.requireNonNull(c); return mismatchWith(a, 0, a.length, b, 0, b.length, c); }
  public static <T> int Arrays_mismatch(T[] a, int af, int at, T[] b, int bf, int bt, java.util.Comparator<? super T> c) { java.util.Objects.requireNonNull(c); arrayRange(a.length, af, at); arrayRange(b.length, bf, bt); return mismatchWith(a, af, at, b, bf, bt, c); }
  public static <T> boolean Arrays_equals(T[] a, T[] b, java.util.Comparator<? super T> c) {
    java.util.Objects.requireNonNull(c);
    if (a == b) return true;
    if (a == null || b == null || a.length != b.length) return false;
    return mismatchWith(a, 0, a.length, b, 0, b.length, c) < 0;
  }
  public static <T> boolean Arrays_equals(T[] a, int af, int at, T[] b, int bf, int bt, java.util.Comparator<? super T> c) {
    java.util.Objects.requireNonNull(c); arrayRange(a.length, af, at); arrayRange(b.length, bf, bt);
    return at - af == bt - bf && mismatchWith(a, af, at, b, bf, bt, c) < 0;
  }
  public static <T> void Arrays_parallelPrefix(T[] a, java.util.function.BinaryOperator<T> op) { java.util.Objects.requireNonNull(op); for (int i = 1; i < a.length; i++) a[i] = op.apply(a[i - 1], a[i]); }
  public static <T> void Arrays_parallelPrefix(T[] a, int from, int to, java.util.function.BinaryOperator<T> op) { java.util.Objects.requireNonNull(op); arrayRange(a.length, from, to); for (int i = from + 1; i < to; i++) a[i] = op.apply(a[i - 1], a[i]); }
  public static void Arrays_parallelPrefix(int[] a, java.util.function.IntBinaryOperator op) { java.util.Objects.requireNonNull(op); for (int i = 1; i < a.length; i++) a[i] = op.applyAsInt(a[i - 1], a[i]); }
  public static void Arrays_parallelPrefix(int[] a, int from, int to, java.util.function.IntBinaryOperator op) { java.util.Objects.requireNonNull(op); arrayRange(a.length, from, to); for (int i = from + 1; i < to; i++) a[i] = op.applyAsInt(a[i - 1], a[i]); }
  public static void Arrays_parallelPrefix(long[] a, java.util.function.LongBinaryOperator op) { java.util.Objects.requireNonNull(op); for (int i = 1; i < a.length; i++) a[i] = op.applyAsLong(a[i - 1], a[i]); }
  public static void Arrays_parallelPrefix(long[] a, int from, int to, java.util.function.LongBinaryOperator op) { java.util.Objects.requireNonNull(op); arrayRange(a.length, from, to); for (int i = from + 1; i < to; i++) a[i] = op.applyAsLong(a[i - 1], a[i]); }
  public static void Arrays_parallelPrefix(double[] a, java.util.function.DoubleBinaryOperator op) { java.util.Objects.requireNonNull(op); for (int i = 1; i < a.length; i++) a[i] = op.applyAsDouble(a[i - 1], a[i]); }
  public static void Arrays_parallelPrefix(double[] a, int from, int to, java.util.function.DoubleBinaryOperator op) { java.util.Objects.requireNonNull(op); arrayRange(a.length, from, to); for (int i = from + 1; i < to; i++) a[i] = op.applyAsDouble(a[i - 1], a[i]); }
  public static <T> void Arrays_parallelSetAll(T[] a, java.util.function.IntFunction<? extends T> f) { java.util.Objects.requireNonNull(f); for (int i = 0; i < a.length; i++) a[i] = f.apply(i); }
  public static void Arrays_parallelSetAll(int[] a, java.util.function.IntUnaryOperator f) { java.util.Objects.requireNonNull(f); for (int i = 0; i < a.length; i++) a[i] = f.applyAsInt(i); }
  public static void Arrays_parallelSetAll(long[] a, java.util.function.IntToLongFunction f) { java.util.Objects.requireNonNull(f); for (int i = 0; i < a.length; i++) a[i] = f.applyAsLong(i); }
  public static void Arrays_parallelSetAll(double[] a, java.util.function.IntToDoubleFunction f) { java.util.Objects.requireNonNull(f); for (int i = 0; i < a.length; i++) a[i] = f.applyAsDouble(i); }
  public static void Arrays_parallelSort(byte[] a) { java.util.Arrays.sort(a); }
  public static void Arrays_parallelSort(byte[] a, int from, int to) { java.util.Arrays.sort(a, from, to); }
  public static void Arrays_parallelSort(char[] a) { java.util.Arrays.sort(a); }
  public static void Arrays_parallelSort(char[] a, int from, int to) { java.util.Arrays.sort(a, from, to); }
  public static void Arrays_parallelSort(short[] a) { java.util.Arrays.sort(a); }
  public static void Arrays_parallelSort(short[] a, int from, int to) { java.util.Arrays.sort(a, from, to); }
  public static void Arrays_parallelSort(int[] a) { java.util.Arrays.sort(a); }
  public static void Arrays_parallelSort(int[] a, int from, int to) { java.util.Arrays.sort(a, from, to); }
  public static void Arrays_parallelSort(long[] a) { java.util.Arrays.sort(a); }
  public static void Arrays_parallelSort(long[] a, int from, int to) { java.util.Arrays.sort(a, from, to); }
  public static void Arrays_parallelSort(float[] a) { java.util.Arrays.sort(a); }
  public static void Arrays_parallelSort(float[] a, int from, int to) { java.util.Arrays.sort(a, from, to); }
  public static void Arrays_parallelSort(double[] a) { java.util.Arrays.sort(a); }
  public static void Arrays_parallelSort(double[] a, int from, int to) { java.util.Arrays.sort(a, from, to); }
  public static <T extends Comparable<? super T>> void Arrays_parallelSort(T[] a) { java.util.Arrays.sort(a); }
  public static <T extends Comparable<? super T>> void Arrays_parallelSort(T[] a, int from, int to) { java.util.Arrays.sort(a, from, to); }
  public static <T> void Arrays_parallelSort(T[] a, java.util.Comparator<? super T> c) { java.util.Arrays.sort(a, c); }
  public static <T> void Arrays_parallelSort(T[] a, int from, int to, java.util.Comparator<? super T> c) { java.util.Arrays.sort(a, from, to, c); }
  public static <T> java.util.Spliterator<T> Arrays_spliterator(T[] a) { return a2w.jdk.util.Spl.of(a, 0, a.length, java.util.Spliterator.ORDERED | java.util.Spliterator.IMMUTABLE); }
  public static <T> java.util.Spliterator<T> Arrays_spliterator(T[] a, int from, int to) { return a2w.jdk.util.Spl.of(a, from, to, java.util.Spliterator.ORDERED | java.util.Spliterator.IMMUTABLE); }
  public static java.util.Spliterator.OfInt Arrays_spliterator(int[] a) { return a2w.jdk.util.Spl.of(a, 0, a.length, java.util.Spliterator.ORDERED | java.util.Spliterator.IMMUTABLE); }
  public static java.util.Spliterator.OfInt Arrays_spliterator(int[] a, int from, int to) { return a2w.jdk.util.Spl.of(a, from, to, java.util.Spliterator.ORDERED | java.util.Spliterator.IMMUTABLE); }
  public static java.util.Spliterator.OfLong Arrays_spliterator(long[] a) { return a2w.jdk.util.Spl.of(a, 0, a.length, java.util.Spliterator.ORDERED | java.util.Spliterator.IMMUTABLE); }
  public static java.util.Spliterator.OfLong Arrays_spliterator(long[] a, int from, int to) { return a2w.jdk.util.Spl.of(a, from, to, java.util.Spliterator.ORDERED | java.util.Spliterator.IMMUTABLE); }
  public static java.util.Spliterator.OfDouble Arrays_spliterator(double[] a) { return a2w.jdk.util.Spl.of(a, 0, a.length, java.util.Spliterator.ORDERED | java.util.Spliterator.IMMUTABLE); }
  public static java.util.Spliterator.OfDouble Arrays_spliterator(double[] a, int from, int to) { return a2w.jdk.util.Spl.of(a, from, to, java.util.Spliterator.ORDERED | java.util.Spliterator.IMMUTABLE); }

  // ---- java.util.Collections: sorted, navigable, sequenced and queue views (a2w.jdk.util.Wrap)
  public static <T> java.util.Queue<T> Collections_asLifoQueue(java.util.Deque<T> d) { return a2w.jdk.util.Wrap.asLifoQueue(d); }
  public static <K, V> java.util.NavigableMap<K, V> Collections_checkedNavigableMap(java.util.NavigableMap<K, V> m, Class<K> kt, Class<V> vt) { return a2w.jdk.util.Wrap.checkedMap(m, kt, vt); }
  public static <E> java.util.NavigableSet<E> Collections_checkedNavigableSet(java.util.NavigableSet<E> s, Class<E> t) { return a2w.jdk.util.Wrap.checkedSet(s, t); }
  public static <E> java.util.Queue<E> Collections_checkedQueue(java.util.Queue<E> q, Class<E> t) { return a2w.jdk.util.Wrap.checkedQueue(q, t); }
  public static <K, V> java.util.SortedMap<K, V> Collections_checkedSortedMap(java.util.SortedMap<K, V> m, Class<K> kt, Class<V> vt) { return a2w.jdk.util.Wrap.checkedMap(m, kt, vt); }
  public static <E> java.util.SortedSet<E> Collections_checkedSortedSet(java.util.SortedSet<E> s, Class<E> t) { return a2w.jdk.util.Wrap.checkedSet(s, t); }
  public static <K, V> java.util.NavigableMap<K, V> Collections_emptyNavigableMap() { return a2w.jdk.util.Wrap.emptyNavigableMap(); }
  public static <E> java.util.NavigableSet<E> Collections_emptyNavigableSet() { return a2w.jdk.util.Wrap.emptyNavigableSet(); }
  public static <K, V> java.util.SortedMap<K, V> Collections_emptySortedMap() { return a2w.jdk.util.Wrap.emptyNavigableMap(); }
  public static <E> java.util.SortedSet<E> Collections_emptySortedSet() { return a2w.jdk.util.Wrap.emptyNavigableSet(); }
  public static <K, V> java.util.NavigableMap<K, V> Collections_synchronizedNavigableMap(java.util.NavigableMap<K, V> m) { return a2w.jdk.util.Wrap.synchronizedMap(m); }
  public static <E> java.util.NavigableSet<E> Collections_synchronizedNavigableSet(java.util.NavigableSet<E> s) { return a2w.jdk.util.Wrap.synchronizedSet(s); }
  public static <K, V> java.util.SortedMap<K, V> Collections_synchronizedSortedMap(java.util.SortedMap<K, V> m) { return a2w.jdk.util.Wrap.synchronizedMap(m); }
  public static <E> java.util.SortedSet<E> Collections_synchronizedSortedSet(java.util.SortedSet<E> s) { return a2w.jdk.util.Wrap.synchronizedSet(s); }
  public static <K, V> java.util.NavigableMap<K, V> Collections_unmodifiableNavigableMap(java.util.NavigableMap<K, ? extends V> m) { return a2w.jdk.util.Wrap.unmodifiableMap(m); }
  public static <E> java.util.NavigableSet<E> Collections_unmodifiableNavigableSet(java.util.NavigableSet<E> s) { return a2w.jdk.util.Wrap.unmodifiableSet(s); }
  public static <K, V> java.util.SortedMap<K, V> Collections_unmodifiableSortedMap(java.util.SortedMap<K, ? extends V> m) { return a2w.jdk.util.Wrap.unmodifiableMap(m); }
  public static <E> java.util.SortedSet<E> Collections_unmodifiableSortedSet(java.util.SortedSet<E> s) { return a2w.jdk.util.Wrap.unmodifiableSet(s); }
  public static <T> java.util.SequencedCollection<T> Collections_unmodifiableSequencedCollection(java.util.SequencedCollection<? extends T> c) { return a2w.jdk.util.Sequenced.collection(c); }
  public static <T> java.util.SequencedSet<T> Collections_unmodifiableSequencedSet(java.util.SequencedSet<? extends T> s) { return a2w.jdk.util.Sequenced.set(s); }
  public static <K, V> java.util.SequencedMap<K, V> Collections_unmodifiableSequencedMap(java.util.SequencedMap<? extends K, ? extends V> m) { return a2w.jdk.util.Sequenced.map(m); }

  // ---- java.util.concurrent.ConcurrentHashMap: the bulk operations run sequentially (the parallelism threshold is unused)
  public static <K, V> java.util.Enumeration<K> ConcurrentHashMap_keys(java.util.concurrent.ConcurrentHashMap<K, V> m) { return java.util.Collections.enumeration(new java.util.ArrayList<>(((java.util.Map<K, V>) m).keySet())); }
  public static <K, V> java.util.Enumeration<V> ConcurrentHashMap_elements(java.util.concurrent.ConcurrentHashMap<K, V> m) { return java.util.Collections.enumeration(new java.util.ArrayList<>(m.values())); }
  public static long ConcurrentHashMap_mappingCount(java.util.concurrent.ConcurrentHashMap<?, ?> m) { return m.size(); }
  public static <K, V> a2w.jdk.util.concurrent.ConcurrentHashMap$KeySetView<K, V> ConcurrentHashMap_keySet(java.util.concurrent.ConcurrentHashMap<K, V> m, V v) {
    return new a2w.jdk.util.concurrent.ConcurrentHashMap$KeySetView<>(m, java.util.Objects.requireNonNull(v));
  }
  public static <K> a2w.jdk.util.concurrent.ConcurrentHashMap$KeySetView<K, Boolean> ConcurrentHashMap_newKeySet() { return new a2w.jdk.util.concurrent.ConcurrentHashMap$KeySetView<>(new java.util.concurrent.ConcurrentHashMap<K, Boolean>(), Boolean.TRUE); }
  public static <K> a2w.jdk.util.concurrent.ConcurrentHashMap$KeySetView<K, Boolean> ConcurrentHashMap_newKeySet(int n) { return new a2w.jdk.util.concurrent.ConcurrentHashMap$KeySetView<>(new java.util.concurrent.ConcurrentHashMap<K, Boolean>(n), Boolean.TRUE); }
  static <K, V> java.util.List<java.util.Map.Entry<K, V>> chmEntries(java.util.concurrent.ConcurrentHashMap<K, V> m) {
    java.util.List<java.util.Map.Entry<K, V>> l = new java.util.ArrayList<>();
    for (java.util.Map.Entry<K, V> e : m.entrySet()) l.add(new java.util.AbstractMap.SimpleImmutableEntry<>(e));
    return l;
  }
  public static <K, V> void ConcurrentHashMap_forEach(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.BiConsumer<? super K, ? super V> a) { java.util.Objects.requireNonNull(a); for (java.util.Map.Entry<K, V> e : chmEntries(m)) a.accept(e.getKey(), e.getValue()); }
  public static <K, V, U> void ConcurrentHashMap_forEach(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.BiFunction<? super K, ? super V, ? extends U> f, java.util.function.Consumer<? super U> a) {
    java.util.Objects.requireNonNull(f); java.util.Objects.requireNonNull(a);
    for (java.util.Map.Entry<K, V> e : chmEntries(m)) { U u = f.apply(e.getKey(), e.getValue()); if (u != null) a.accept(u); }
  }
  public static <K, V> void ConcurrentHashMap_forEachEntry(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.Consumer<? super java.util.Map.Entry<K, V>> a) { java.util.Objects.requireNonNull(a); for (java.util.Map.Entry<K, V> e : chmEntries(m)) a.accept(e); }
  public static <K, V, U> void ConcurrentHashMap_forEachEntry(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.Function<java.util.Map.Entry<K, V>, ? extends U> f, java.util.function.Consumer<? super U> a) {
    java.util.Objects.requireNonNull(f); java.util.Objects.requireNonNull(a);
    for (java.util.Map.Entry<K, V> e : chmEntries(m)) { U u = f.apply(e); if (u != null) a.accept(u); }
  }
  public static <K, V> void ConcurrentHashMap_forEachKey(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.Consumer<? super K> a) { java.util.Objects.requireNonNull(a); for (java.util.Map.Entry<K, V> e : chmEntries(m)) a.accept(e.getKey()); }
  public static <K, V, U> void ConcurrentHashMap_forEachKey(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.Function<? super K, ? extends U> f, java.util.function.Consumer<? super U> a) {
    java.util.Objects.requireNonNull(f); java.util.Objects.requireNonNull(a);
    for (java.util.Map.Entry<K, V> e : chmEntries(m)) { U u = f.apply(e.getKey()); if (u != null) a.accept(u); }
  }
  public static <K, V> void ConcurrentHashMap_forEachValue(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.Consumer<? super V> a) { java.util.Objects.requireNonNull(a); for (java.util.Map.Entry<K, V> e : chmEntries(m)) a.accept(e.getValue()); }
  public static <K, V, U> void ConcurrentHashMap_forEachValue(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.Function<? super V, ? extends U> f, java.util.function.Consumer<? super U> a) {
    java.util.Objects.requireNonNull(f); java.util.Objects.requireNonNull(a);
    for (java.util.Map.Entry<K, V> e : chmEntries(m)) { U u = f.apply(e.getValue()); if (u != null) a.accept(u); }
  }
  public static <K, V, U> U ConcurrentHashMap_search(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.BiFunction<? super K, ? super V, ? extends U> f) {
    java.util.Objects.requireNonNull(f); for (java.util.Map.Entry<K, V> e : chmEntries(m)) { U u = f.apply(e.getKey(), e.getValue()); if (u != null) return u; } return null;
  }
  public static <K, V, U> U ConcurrentHashMap_searchEntries(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.Function<java.util.Map.Entry<K, V>, ? extends U> f) {
    java.util.Objects.requireNonNull(f); for (java.util.Map.Entry<K, V> e : chmEntries(m)) { U u = f.apply(e); if (u != null) return u; } return null;
  }
  public static <K, V, U> U ConcurrentHashMap_searchKeys(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.Function<? super K, ? extends U> f) {
    java.util.Objects.requireNonNull(f); for (java.util.Map.Entry<K, V> e : chmEntries(m)) { U u = f.apply(e.getKey()); if (u != null) return u; } return null;
  }
  public static <K, V, U> U ConcurrentHashMap_searchValues(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.Function<? super V, ? extends U> f) {
    java.util.Objects.requireNonNull(f); for (java.util.Map.Entry<K, V> e : chmEntries(m)) { U u = f.apply(e.getValue()); if (u != null) return u; } return null;
  }
  static <T, U> U chmReduce(java.util.List<T> items, java.util.function.Function<? super T, ? extends U> f, java.util.function.BiFunction<? super U, ? super U, ? extends U> r) {
    java.util.Objects.requireNonNull(f); java.util.Objects.requireNonNull(r);
    U acc = null;
    for (T x : items) { U u = f.apply(x); if (u != null) acc = acc == null ? u : r.apply(acc, u); }
    return acc;
  }
  static <K, V> java.util.List<K> chmKeys(java.util.concurrent.ConcurrentHashMap<K, V> m) { java.util.List<K> l = new java.util.ArrayList<>(); for (java.util.Map.Entry<K, V> e : chmEntries(m)) l.add(e.getKey()); return l; }
  static <K, V> java.util.List<V> chmValues(java.util.concurrent.ConcurrentHashMap<K, V> m) { java.util.List<V> l = new java.util.ArrayList<>(); for (java.util.Map.Entry<K, V> e : chmEntries(m)) l.add(e.getValue()); return l; }
  public static <K, V, U> U ConcurrentHashMap_reduce(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.BiFunction<? super K, ? super V, ? extends U> f, java.util.function.BiFunction<? super U, ? super U, ? extends U> r) {
    java.util.Objects.requireNonNull(f); return chmReduce(chmEntries(m), e -> f.apply(e.getKey(), e.getValue()), r);
  }
  public static <K, V> java.util.Map.Entry<K, V> ConcurrentHashMap_reduceEntries(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.BiFunction<java.util.Map.Entry<K, V>, java.util.Map.Entry<K, V>, ? extends java.util.Map.Entry<K, V>> r) {
    return chmReduce(chmEntries(m), e -> e, r);
  }
  public static <K, V, U> U ConcurrentHashMap_reduceEntries(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.Function<java.util.Map.Entry<K, V>, ? extends U> f, java.util.function.BiFunction<? super U, ? super U, ? extends U> r) { return chmReduce(chmEntries(m), f, r); }
  public static <K, V> K ConcurrentHashMap_reduceKeys(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.BiFunction<? super K, ? super K, ? extends K> r) { return chmReduce(chmKeys(m), k -> k, r); }
  public static <K, V, U> U ConcurrentHashMap_reduceKeys(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.Function<? super K, ? extends U> f, java.util.function.BiFunction<? super U, ? super U, ? extends U> r) { return chmReduce(chmKeys(m), f, r); }
  public static <K, V> V ConcurrentHashMap_reduceValues(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.BiFunction<? super V, ? super V, ? extends V> r) { return chmReduce(chmValues(m), v -> v, r); }
  public static <K, V, U> U ConcurrentHashMap_reduceValues(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.Function<? super V, ? extends U> f, java.util.function.BiFunction<? super U, ? super U, ? extends U> r) { return chmReduce(chmValues(m), f, r); }
  public static <K, V> double ConcurrentHashMap_reduceToDouble(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.ToDoubleBiFunction<? super K, ? super V> f, double basis, java.util.function.DoubleBinaryOperator r) {
    double acc = basis; for (java.util.Map.Entry<K, V> e : chmEntries(m)) acc = r.applyAsDouble(acc, f.applyAsDouble(e.getKey(), e.getValue())); return acc;
  }
  public static <K, V> int ConcurrentHashMap_reduceToInt(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.ToIntBiFunction<? super K, ? super V> f, int basis, java.util.function.IntBinaryOperator r) {
    int acc = basis; for (java.util.Map.Entry<K, V> e : chmEntries(m)) acc = r.applyAsInt(acc, f.applyAsInt(e.getKey(), e.getValue())); return acc;
  }
  public static <K, V> long ConcurrentHashMap_reduceToLong(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.ToLongBiFunction<? super K, ? super V> f, long basis, java.util.function.LongBinaryOperator r) {
    long acc = basis; for (java.util.Map.Entry<K, V> e : chmEntries(m)) acc = r.applyAsLong(acc, f.applyAsLong(e.getKey(), e.getValue())); return acc;
  }
  public static <K, V> double ConcurrentHashMap_reduceEntriesToDouble(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.ToDoubleFunction<java.util.Map.Entry<K, V>> f, double basis, java.util.function.DoubleBinaryOperator r) {
    double acc = basis; for (java.util.Map.Entry<K, V> x : chmEntries(m)) acc = r.applyAsDouble(acc, f.applyAsDouble(x)); return acc;
  }
  public static <K, V> int ConcurrentHashMap_reduceEntriesToInt(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.ToIntFunction<java.util.Map.Entry<K, V>> f, int basis, java.util.function.IntBinaryOperator r) {
    int acc = basis; for (java.util.Map.Entry<K, V> x : chmEntries(m)) acc = r.applyAsInt(acc, f.applyAsInt(x)); return acc;
  }
  public static <K, V> long ConcurrentHashMap_reduceEntriesToLong(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.ToLongFunction<java.util.Map.Entry<K, V>> f, long basis, java.util.function.LongBinaryOperator r) {
    long acc = basis; for (java.util.Map.Entry<K, V> x : chmEntries(m)) acc = r.applyAsLong(acc, f.applyAsLong(x)); return acc;
  }
  public static <K, V> double ConcurrentHashMap_reduceKeysToDouble(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.ToDoubleFunction<? super K> f, double basis, java.util.function.DoubleBinaryOperator r) {
    double acc = basis; for (K x : chmKeys(m)) acc = r.applyAsDouble(acc, f.applyAsDouble(x)); return acc;
  }
  public static <K, V> int ConcurrentHashMap_reduceKeysToInt(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.ToIntFunction<? super K> f, int basis, java.util.function.IntBinaryOperator r) {
    int acc = basis; for (K x : chmKeys(m)) acc = r.applyAsInt(acc, f.applyAsInt(x)); return acc;
  }
  public static <K, V> long ConcurrentHashMap_reduceKeysToLong(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.ToLongFunction<? super K> f, long basis, java.util.function.LongBinaryOperator r) {
    long acc = basis; for (K x : chmKeys(m)) acc = r.applyAsLong(acc, f.applyAsLong(x)); return acc;
  }
  public static <K, V> double ConcurrentHashMap_reduceValuesToDouble(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.ToDoubleFunction<? super V> f, double basis, java.util.function.DoubleBinaryOperator r) {
    double acc = basis; for (V x : chmValues(m)) acc = r.applyAsDouble(acc, f.applyAsDouble(x)); return acc;
  }
  public static <K, V> int ConcurrentHashMap_reduceValuesToInt(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.ToIntFunction<? super V> f, int basis, java.util.function.IntBinaryOperator r) {
    int acc = basis; for (V x : chmValues(m)) acc = r.applyAsInt(acc, f.applyAsInt(x)); return acc;
  }
  public static <K, V> long ConcurrentHashMap_reduceValuesToLong(java.util.concurrent.ConcurrentHashMap<K, V> m, long t, java.util.function.ToLongFunction<? super V> f, long basis, java.util.function.LongBinaryOperator r) {
    long acc = basis; for (V x : chmValues(m)) acc = r.applyAsLong(acc, f.applyAsLong(x)); return acc;
  }

  // ---- java.util.Spliterators (a2w.jdk.util.Spl)
  public static <T> java.util.Spliterator<T> Spliterators_emptySpliterator() { return a2w.jdk.util.Spl.empty(); }
  public static java.util.Spliterator.OfInt Spliterators_emptyIntSpliterator() { return a2w.jdk.util.Spl.emptyInt(); }
  public static java.util.Spliterator.OfLong Spliterators_emptyLongSpliterator() { return a2w.jdk.util.Spl.emptyLong(); }
  public static java.util.Spliterator.OfDouble Spliterators_emptyDoubleSpliterator() { return a2w.jdk.util.Spl.emptyDouble(); }
  public static <T> java.util.Iterator<T> Spliterators_iterator(java.util.Spliterator<? extends T> s) { return a2w.jdk.util.Spl.iterator(s); }
  public static java.util.PrimitiveIterator.OfInt Spliterators_iterator(java.util.Spliterator.OfInt s) { return a2w.jdk.util.Spl.iterator(s); }
  public static java.util.PrimitiveIterator.OfLong Spliterators_iterator(java.util.Spliterator.OfLong s) { return a2w.jdk.util.Spl.iterator(s); }
  public static java.util.PrimitiveIterator.OfDouble Spliterators_iterator(java.util.Spliterator.OfDouble s) { return a2w.jdk.util.Spl.iterator(s); }
  public static <T> java.util.Spliterator<T> Spliterators_spliterator(Object[] a, int from, int to, int ch) { return a2w.jdk.util.Spl.of(a, from, to, ch); }
  public static java.util.Spliterator.OfLong Spliterators_spliterator(long[] a, int ch) { return a2w.jdk.util.Spl.of(a, 0, a.length, ch); }
  public static java.util.Spliterator.OfLong Spliterators_spliterator(long[] a, int from, int to, int ch) { return a2w.jdk.util.Spl.of(a, from, to, ch); }
  public static java.util.Spliterator.OfDouble Spliterators_spliterator(double[] a, int ch) { return a2w.jdk.util.Spl.of(a, 0, a.length, ch); }
  public static java.util.Spliterator.OfDouble Spliterators_spliterator(double[] a, int from, int to, int ch) { return a2w.jdk.util.Spl.of(a, from, to, ch); }

  // ---- java.lang.StrictMath (the same results as Math: the operations are exact or correctly rounded)
  public static int StrictMath_absExact(int a) { if (a == Integer.MIN_VALUE) throw new ArithmeticException("Overflow to represent absolute value of Integer.MIN_VALUE"); return Math.abs(a); }
  public static long StrictMath_absExact(long a) { if (a == Long.MIN_VALUE) throw new ArithmeticException("Overflow to represent absolute value of Long.MIN_VALUE"); return Math.abs(a); }
  public static int StrictMath_ceilDiv(int x, int y) { int q = x / y; if ((x ^ y) >= 0 && q * y != x) q++; return q; }
  public static long StrictMath_ceilDiv(long x, long y) { long q = x / y; if ((x ^ y) >= 0 && q * y != x) q++; return q; }
  public static long StrictMath_ceilDiv(long x, int y) { return StrictMath_ceilDiv(x, (long) y); }
  public static int StrictMath_ceilDivExact(int x, int y) { if (x == Integer.MIN_VALUE && y == -1) throw new ArithmeticException("integer overflow"); return StrictMath_ceilDiv(x, y); }
  public static long StrictMath_ceilDivExact(long x, long y) { if (x == Long.MIN_VALUE && y == -1) throw new ArithmeticException("long overflow"); return StrictMath_ceilDiv(x, y); }
  public static int StrictMath_ceilMod(int x, int y) { int r = x % y; if ((x ^ y) >= 0 && r != 0) r -= y; return r; }
  public static long StrictMath_ceilMod(long x, long y) { long r = x % y; if ((x ^ y) >= 0 && r != 0) r -= y; return r; }
  public static int StrictMath_ceilMod(long x, int y) { return (int) StrictMath_ceilMod(x, (long) y); }
  public static int StrictMath_floorDivExact(int x, int y) { if (x == Integer.MIN_VALUE && y == -1) throw new ArithmeticException("integer overflow"); return Math.floorDiv(x, y); }
  public static long StrictMath_floorDivExact(long x, long y) { if (x == Long.MIN_VALUE && y == -1) throw new ArithmeticException("long overflow"); return Math.floorDiv(x, y); }
  public static double StrictMath_fma(double a, double b, double c) { return Math_fma(a, b, c); }
  public static float StrictMath_fma(float a, float b, float c) { return Math_fma(a, b, c); }
  public static long StrictMath_multiplyFull(int x, int y) { return Math_multiplyFull(x, y); }
  public static long StrictMath_multiplyHigh(long x, long y) { return Math_multiplyHigh(x, y); }
  public static long StrictMath_unsignedMultiplyHigh(long x, long y) { return Math_unsignedMultiplyHigh(x, y); }
  public static double StrictMath_nextDown(double d) { return Math.nextDown(d); }
  public static float StrictMath_nextDown(float f) { return Math.nextDown(f); }
  public static double StrictMath_scalb(double d, int s) { return Math.scalb(d, s); }
  public static float StrictMath_scalb(float f, int s) { return Math.scalb(f, s); }

  // ---- java.lang.reflect.Array: primitive access with the widening conversions
  static IllegalArgumentException arrayMismatch(Object a) {
    if (a == null) throw new NullPointerException();
    return new IllegalArgumentException(a.getClass().isArray() ? "argument type mismatch" : "Argument is not an array");
  }
  public static boolean Array_getBoolean(Object a, int i) { if (a instanceof boolean[]) return ((boolean[]) a)[i]; throw arrayMismatch(a); }
  public static byte Array_getByte(Object a, int i) { if (a instanceof byte[]) return ((byte[]) a)[i]; throw arrayMismatch(a); }
  public static char Array_getChar(Object a, int i) { if (a instanceof char[]) return ((char[]) a)[i]; throw arrayMismatch(a); }
  public static short Array_getShort(Object a, int i) { if (a instanceof short[]) return ((short[]) a)[i]; if (a instanceof byte[]) return ((byte[]) a)[i]; throw arrayMismatch(a); }
  public static int Array_getInt(Object a, int i) {
    if (a instanceof int[]) return ((int[]) a)[i];
    if (a instanceof char[]) return ((char[]) a)[i];
    if (a instanceof short[]) return ((short[]) a)[i];
    if (a instanceof byte[]) return ((byte[]) a)[i];
    throw arrayMismatch(a);
  }
  public static long Array_getLong(Object a, int i) { if (a instanceof long[]) return ((long[]) a)[i]; return Array_getInt(a, i); }
  public static float Array_getFloat(Object a, int i) { if (a instanceof float[]) return ((float[]) a)[i]; return Array_getLong(a, i); }
  public static double Array_getDouble(Object a, int i) { if (a instanceof double[]) return ((double[]) a)[i]; return Array_getFloat(a, i); }
  public static void Array_setBoolean(Object a, int i, boolean v) { if (a instanceof boolean[]) ((boolean[]) a)[i] = v; else throw arrayMismatch(a); }
  public static void Array_setDouble(Object a, int i, double v) { if (a instanceof double[]) ((double[]) a)[i] = v; else throw arrayMismatch(a); }
  public static void Array_setFloat(Object a, int i, float v) { if (a instanceof float[]) ((float[]) a)[i] = v; else Array_setDouble(a, i, v); }
  public static void Array_setLong(Object a, int i, long v) { if (a instanceof long[]) ((long[]) a)[i] = v; else Array_setFloat(a, i, v); }
  public static void Array_setInt(Object a, int i, int v) { if (a instanceof int[]) ((int[]) a)[i] = v; else Array_setLong(a, i, v); }
  public static void Array_setShort(Object a, int i, short v) { if (a instanceof short[]) ((short[]) a)[i] = v; else Array_setInt(a, i, v); }
  public static void Array_setChar(Object a, int i, char v) { if (a instanceof char[]) ((char[]) a)[i] = v; else Array_setInt(a, i, v); }
  public static void Array_setByte(Object a, int i, byte v) { if (a instanceof byte[]) ((byte[]) a)[i] = v; else Array_setShort(a, i, v); }
  public static Object Array_newInstance(Class<?> c, int[] dims) {
    if (dims.length == 0) throw new IllegalArgumentException("Empty dimensions array");
    if (c == void.class) throw new IllegalArgumentException();
    return multiArray(c, dims, 0);
  }
  static Object multiArray(Class<?> c, int[] d, int k) {
    if (d[k] < 0) throw new NegativeArraySizeException(String.valueOf(d[k]));
    if (k == d.length - 1) return java.lang.reflect.Array.newInstance(c, d[k]);
    Class<?> sub = c;
    for (int j = k + 1; j < d.length; j++) sub = java.lang.reflect.Array.newInstance(sub, 0).getClass();
    Object[] arr = (Object[]) java.lang.reflect.Array.newInstance(sub, d[k]);
    for (int i = 0; i < arr.length; i++) arr[i] = multiArray(c, d, k + 1);
    return arr;
  }

  // ---- java.lang.reflect.Modifier
  public static int Modifier_classModifiers() { return 0xC1F; }
  public static int Modifier_interfaceModifiers() { return 0xC0F; }
  public static int Modifier_constructorModifiers() { return 0x7; }
  public static int Modifier_methodModifiers() { return 0xD3F; }
  public static int Modifier_fieldModifiers() { return 0xDF; }
  public static int Modifier_parameterModifiers() { return 0x10; }

  // ---- java.time.Duration (TeaVM's java.time is ThreeTen's, without the Java 9 part accessors)
  public static long Duration_toSeconds(java.time.Duration d) { return d.getSeconds(); }
  public static long Duration_toDaysPart(java.time.Duration d) { return d.getSeconds() / 86400; }
  public static int Duration_toHoursPart(java.time.Duration d) { return (int) (d.toHours() % 24); }
  public static int Duration_toMinutesPart(java.time.Duration d) { return (int) (d.toMinutes() % 60); }
  public static int Duration_toSecondsPart(java.time.Duration d) { return (int) (d.getSeconds() % 60); }
  public static int Duration_toMillisPart(java.time.Duration d) { return d.getNano() / 1_000_000; }
  public static int Duration_toNanosPart(java.time.Duration d) { return d.getNano(); }
  public static long Duration_dividedBy(java.time.Duration d, java.time.Duration divisor) {
    java.math.BigInteger a = java.math.BigInteger.valueOf(d.getSeconds()).multiply(java.math.BigInteger.valueOf(1_000_000_000)).add(java.math.BigInteger.valueOf(d.getNano()));
    java.math.BigInteger b = java.math.BigInteger.valueOf(divisor.getSeconds()).multiply(java.math.BigInteger.valueOf(1_000_000_000)).add(java.math.BigInteger.valueOf(divisor.getNano()));
    if (b.signum() == 0) throw new ArithmeticException("Cannot divide by zero");
    return a.divide(b).longValueExact();
  }
  public static java.time.Duration Duration_truncatedTo(java.time.Duration d, java.time.temporal.TemporalUnit unit) {
    if (unit == java.time.temporal.ChronoUnit.SECONDS && (d.getSeconds() >= 0 || d.getNano() == 0)) return java.time.Duration.ofSeconds(d.getSeconds());
    if (unit == java.time.temporal.ChronoUnit.NANOS) return d;
    java.time.Duration u = unit.getDuration();
    if (u.getSeconds() > 86400) throw new java.time.temporal.UnsupportedTemporalTypeException("Unit is too large to be used for truncation");
    long dur = u.toNanos();
    if (86_400_000_000_000L % dur != 0) throw new java.time.temporal.UnsupportedTemporalTypeException("Unit must divide into a standard day without remainder");
    long nod = (d.getSeconds() % 86400) * 1_000_000_000L + d.getNano();
    long result = (nod / dur) * dur;
    return d.plusNanos(result - nod);
  }

  // ---- java.util.regex
  public static java.util.regex.Matcher Matcher_appendReplacement(java.util.regex.Matcher m, StringBuilder b, String r) { StringBuffer s = new StringBuffer(); m.appendReplacement(s, r); b.append(s); return m; }
  public static StringBuilder Matcher_appendTail(java.util.regex.Matcher m, StringBuilder b) { StringBuffer s = new StringBuffer(); m.appendTail(s); return b.append(s); }
  public static String Matcher_replaceAll(java.util.regex.Matcher m, java.util.function.Function<java.util.regex.MatchResult, String> f) {
    java.util.Objects.requireNonNull(f);
    m.reset();
    StringBuffer s = new StringBuffer();
    while (m.find()) m.appendReplacement(s, java.util.regex.Matcher.quoteReplacement(f.apply(m.toMatchResult())));
    m.appendTail(s);
    return s.toString();
  }
  public static String Matcher_replaceFirst(java.util.regex.Matcher m, java.util.function.Function<java.util.regex.MatchResult, String> f) {
    java.util.Objects.requireNonNull(f);
    m.reset();
    if (!m.find()) return textOf(m);
    StringBuffer s = new StringBuffer();
    m.appendReplacement(s, java.util.regex.Matcher.quoteReplacement(f.apply(m.toMatchResult())));
    m.appendTail(s);
    return s.toString();
  }
  static String textOf(java.util.regex.Matcher m) { m.reset(); StringBuffer s = new StringBuffer(); m.appendTail(s); return s.toString(); }
  public static java.util.stream.Stream<java.util.regex.MatchResult> Matcher_results(java.util.regex.Matcher m) {
    java.util.List<java.util.regex.MatchResult> l = new java.util.ArrayList<>();
    while (m.find()) l.add(m.toMatchResult());
    return l.stream();
  }
  public static java.util.function.Predicate<String> Pattern_asPredicate(java.util.regex.Pattern p) { return s -> p.matcher(s).find(); }
  public static java.util.function.Predicate<String> Pattern_asMatchPredicate(java.util.regex.Pattern p) { return s -> p.matcher(s).matches(); }
  public static java.util.stream.Stream<String> Pattern_splitAsStream(java.util.regex.Pattern p, CharSequence s) { return java.util.Arrays.stream(s.length() == 0 ? new String[0] : p.split(s)); }

  // ---- java.util.stream (sequential: parallel streams run on the calling thread)
  public static java.util.stream.IntStream IntStream_parallel(java.util.stream.IntStream s) { return s; }
  public static java.util.stream.IntStream IntStream_sequential(java.util.stream.IntStream s) { return s; }
  public static java.util.stream.LongStream LongStream_parallel(java.util.stream.LongStream s) { return s; }
  public static java.util.stream.LongStream LongStream_sequential(java.util.stream.LongStream s) { return s; }
  public static java.util.stream.DoubleStream DoubleStream_parallel(java.util.stream.DoubleStream s) { return s; }
  public static java.util.stream.DoubleStream DoubleStream_sequential(java.util.stream.DoubleStream s) { return s; }
  public static <T> java.util.stream.Stream<T> Stream_ofNullable(T t) { return t == null ? java.util.stream.Stream.empty() : java.util.stream.Stream.of(t); }
  public static java.util.stream.IntStream StreamSupport_intStream(java.util.Spliterator.OfInt s, boolean parallel) { return java.util.stream.StreamSupport.stream(s, false).mapToInt(Integer::intValue); }
  public static java.util.stream.LongStream StreamSupport_longStream(java.util.Spliterator.OfLong s, boolean parallel) { return java.util.stream.StreamSupport.stream(s, false).mapToLong(Long::longValue); }
  public static java.util.stream.DoubleStream StreamSupport_doubleStream(java.util.Spliterator.OfDouble s, boolean parallel) { return java.util.stream.StreamSupport.stream(s, false).mapToDouble(Double::doubleValue); }
  public static java.util.stream.IntStream StreamSupport_intStream(java.util.function.Supplier<? extends java.util.Spliterator.OfInt> s, int ch, boolean parallel) {
    return java.util.stream.Stream.of(s).flatMapToInt(x -> StreamSupport_intStream(x.get(), false));
  }
  public static java.util.stream.LongStream StreamSupport_longStream(java.util.function.Supplier<? extends java.util.Spliterator.OfLong> s, int ch, boolean parallel) {
    return java.util.stream.Stream.of(s).flatMapToLong(x -> StreamSupport_longStream(x.get(), false));
  }
  public static java.util.stream.DoubleStream StreamSupport_doubleStream(java.util.function.Supplier<? extends java.util.Spliterator.OfDouble> s, int ch, boolean parallel) {
    return java.util.stream.Stream.of(s).flatMapToDouble(x -> StreamSupport_doubleStream(x.get(), false));
  }
  public static <T, K> java.util.stream.Collector<T, ?, java.util.concurrent.ConcurrentMap<K, java.util.List<T>>> Collectors_groupingByConcurrent(java.util.function.Function<? super T, ? extends K> f) {
    return java.util.stream.Collectors.groupingBy(f, java.util.concurrent.ConcurrentHashMap::new, java.util.stream.Collectors.toList());
  }
  public static <T, K, A, D> java.util.stream.Collector<T, ?, java.util.concurrent.ConcurrentMap<K, D>> Collectors_groupingByConcurrent(java.util.function.Function<? super T, ? extends K> f, java.util.stream.Collector<? super T, A, D> down) {
    return java.util.stream.Collectors.groupingBy(f, java.util.concurrent.ConcurrentHashMap::new, down);
  }
  public static <T, K, D, A, M extends java.util.concurrent.ConcurrentMap<K, D>> java.util.stream.Collector<T, ?, M> Collectors_groupingByConcurrent(java.util.function.Function<? super T, ? extends K> f, java.util.function.Supplier<M> factory, java.util.stream.Collector<? super T, A, D> down) {
    return java.util.stream.Collectors.groupingBy(f, factory, down);
  }
  public static <T, K, U> java.util.stream.Collector<T, ?, java.util.concurrent.ConcurrentMap<K, U>> Collectors_toConcurrentMap(java.util.function.Function<? super T, ? extends K> k, java.util.function.Function<? super T, ? extends U> v) {
    return java.util.stream.Collectors.toMap(k, v, (a, b) -> { throw new IllegalStateException("Duplicate key (attempted merging values " + a + " and " + b + ")"); }, java.util.concurrent.ConcurrentHashMap::new);
  }
  public static <T, K, U> java.util.stream.Collector<T, ?, java.util.concurrent.ConcurrentMap<K, U>> Collectors_toConcurrentMap(java.util.function.Function<? super T, ? extends K> k, java.util.function.Function<? super T, ? extends U> v, java.util.function.BinaryOperator<U> merge) {
    return java.util.stream.Collectors.toMap(k, v, merge, java.util.concurrent.ConcurrentHashMap::new);
  }
  public static <T, K, U, M extends java.util.concurrent.ConcurrentMap<K, U>> java.util.stream.Collector<T, ?, M> Collectors_toConcurrentMap(java.util.function.Function<? super T, ? extends K> k, java.util.function.Function<? super T, ? extends U> v, java.util.function.BinaryOperator<U> merge, java.util.function.Supplier<M> factory) {
    return java.util.stream.Collectors.toMap(k, v, merge, factory);
  }

  // ---- java.util.Locale: ISO tables (a2w.LocaleData); TeaVM's locales carry no script or extensions
  public static String Locale_getISO3Language(java.util.Locale l) {
    String lang = l.getLanguage();
    if (lang.length() == 3 || lang.isEmpty()) return lang;
    String r = a2w.LocaleData.languages().get(lang);
    if (r == null) throw new java.util.MissingResourceException("Couldn't find 3-letter language code for " + lang, "FormatData_" + l, "ShortLanguage");
    return r;
  }
  public static String Locale_getISO3Country(java.util.Locale l) {
    String c = l.getCountry();
    if (c.length() == 3 || c.isEmpty()) return c;
    String r = a2w.LocaleData.countries().get(c);
    if (r == null) throw new java.util.MissingResourceException("Couldn't find 3-letter country code for " + c, "FormatData_" + l, "ShortCountry");
    return r;
  }
  public static String[] Locale_getISOLanguages() { return a2w.LocaleData.languages().keySet().toArray(new String[0]); }
  public static String[] Locale_getISOCountries() { return a2w.LocaleData.countries().keySet().toArray(new String[0]); }
  public static java.util.Set<String> Locale_getISOCountries(a2w.jdk.util.Locale$IsoCountryCode type) {
    java.util.Objects.requireNonNull(type);
    switch (type.name()) {
      case "PART1_ALPHA2": return java.util.Collections.unmodifiableSet(new java.util.TreeSet<>(a2w.LocaleData.countries().keySet()));
      case "PART1_ALPHA3": return java.util.Collections.unmodifiableSet(new java.util.TreeSet<>(a2w.LocaleData.countries().values()));
      default: return java.util.Collections.unmodifiableSet(new java.util.TreeSet<>(java.util.Arrays.asList(a2w.LocaleData.PART3.split(","))));
    }
  }
  public static java.util.stream.Stream<java.util.Locale> Locale_availableLocales() { return java.util.Arrays.stream(java.util.Locale.getAvailableLocales()); }
  static final java.util.Map<String, java.util.Locale> categoryDefaults = new java.util.HashMap<>();
  public static java.util.Locale Locale_getDefault(a2w.jdk.util.Locale$Category c) { java.util.Locale l = categoryDefaults.get(c.name()); return l != null ? l : java.util.Locale.getDefault(); }
  public static void Locale_setDefault(a2w.jdk.util.Locale$Category c, java.util.Locale l) { java.util.Objects.requireNonNull(c); categoryDefaults.put(c.name(), java.util.Objects.requireNonNull(l)); }
  public static String Locale_getDisplayScript(java.util.Locale l) { return ""; }
  public static String Locale_getDisplayScript(java.util.Locale l, java.util.Locale in) { return ""; }
  public static String Locale_getExtension(java.util.Locale l, char key) { return null; }
  public static java.util.Set<Character> Locale_getExtensionKeys(java.util.Locale l) { return java.util.Collections.emptySet(); }
  public static java.util.Set<String> Locale_getUnicodeLocaleAttributes(java.util.Locale l) { return java.util.Collections.emptySet(); }
  public static java.util.Set<String> Locale_getUnicodeLocaleKeys(java.util.Locale l) { return java.util.Collections.emptySet(); }
  public static boolean Locale_hasExtensions(java.util.Locale l) { return false; }
  public static java.util.Locale Locale_stripExtensions(java.util.Locale l) { return l; }

  // ---- java.util.Calendar
  static String[] calendarNames(int field, int style, java.util.Locale locale) {
    java.text.DateFormatSymbols s = java.text.DateFormatSymbols.getInstance(locale);
    boolean longStyle = (style & 0x7fff) == 2;
    switch (field) {
      case java.util.Calendar.ERA: return s.getEras();
      case java.util.Calendar.MONTH: return longStyle ? s.getMonths() : s.getShortMonths();
      case java.util.Calendar.DAY_OF_WEEK: return longStyle ? s.getWeekdays() : s.getShortWeekdays();
      case java.util.Calendar.AM_PM: return s.getAmPmStrings();
      default: return null;
    }
  }
  static void checkCalendarStyle(int field, int style, java.util.Locale locale) {
    java.util.Objects.requireNonNull(locale);
    if (field < 0 || field >= java.util.Calendar.FIELD_COUNT) throw new IllegalArgumentException("field " + field);
    int base = style & 0x7fff;
    if (style != 0 && (base < 1 || base > 4 || (style & ~0x8007) != 0)) throw new IllegalArgumentException("style " + style);
  }
  public static String Calendar_getDisplayName(java.util.Calendar c, int field, int style, java.util.Locale locale) {
    checkCalendarStyle(field, style, locale);
    if (style == 0) throw new IllegalArgumentException("style ALL_STYLES");
    String[] names = calendarNames(field, style, locale);
    if (names == null) return null;
    int v = c.get(field);
    if (v < 0 || v >= names.length || names[v] == null || names[v].isEmpty()) return null;
    String n = names[v];
    return (style & 0x7fff) == 4 ? n.substring(0, n.offsetByCodePoints(0, 1)) : n;
  }
  public static java.util.Map<String, Integer> Calendar_getDisplayNames(java.util.Calendar c, int field, int style, java.util.Locale locale) {
    checkCalendarStyle(field, style, locale);
    int[] styles = style == 0 ? new int[] {1, 2} : new int[] {style};
    java.util.Map<String, Integer> m = null;
    for (int st : styles) {
      String[] names = calendarNames(field, st, locale);
      if (names == null) continue;
      if (m == null) m = new java.util.HashMap<>();
      for (int i = 0; i < names.length; i++) {
        if (names[i] == null || names[i].isEmpty()) continue;
        m.put((st & 0x7fff) == 4 ? names[i].substring(0, names[i].offsetByCodePoints(0, 1)) : names[i], i);
      }
    }
    return m;
  }
  public static java.util.Set<String> Calendar_getAvailableCalendarTypes() { return java.util.Collections.singleton("gregory"); }
  public static String Calendar_getCalendarType(java.util.Calendar c) { return c instanceof java.util.GregorianCalendar ? "gregory" : c.getClass().getName(); }
  public static String GregorianCalendar_getCalendarType(java.util.GregorianCalendar c) { return "gregory"; }
  public static boolean Calendar_isWeekDateSupported(java.util.Calendar c) { return c instanceof java.util.GregorianCalendar; }
  public static boolean GregorianCalendar_isWeekDateSupported(java.util.GregorianCalendar c) { return true; }
  public static int Calendar_getWeekYear(java.util.Calendar c) {
    if (!(c instanceof java.util.GregorianCalendar)) throw new UnsupportedOperationException();
    return GregorianCalendar_getWeekYear((java.util.GregorianCalendar) c);
  }
  public static int GregorianCalendar_getWeekYear(java.util.GregorianCalendar c) {
    int y = c.get(java.util.Calendar.YEAR), w = c.get(java.util.Calendar.WEEK_OF_YEAR), m = c.get(java.util.Calendar.MONTH);
    if (c.get(java.util.Calendar.ERA) == java.util.GregorianCalendar.BC) y = 1 - y;
    if (m == java.util.Calendar.JANUARY && w >= 52) return y - 1;
    if (m == java.util.Calendar.DECEMBER && w == 1) return y + 1;
    return y;
  }
  public static int Calendar_getWeeksInWeekYear(java.util.Calendar c) {
    if (!(c instanceof java.util.GregorianCalendar)) throw new UnsupportedOperationException();
    return GregorianCalendar_getWeeksInWeekYear((java.util.GregorianCalendar) c);
  }
  public static int GregorianCalendar_getWeeksInWeekYear(java.util.GregorianCalendar c) {
    java.util.GregorianCalendar g = (java.util.GregorianCalendar) c.clone();
    g.setLenient(true);
    int wy = GregorianCalendar_getWeekYear(c);
    // the week of the year of the day before week 1 of the next week year
    g.clear();
    g.setFirstDayOfWeek(c.getFirstDayOfWeek()); g.setMinimalDaysInFirstWeek(c.getMinimalDaysInFirstWeek());
    g.set(java.util.Calendar.YEAR, wy + 1); g.set(java.util.Calendar.WEEK_OF_YEAR, 1); g.set(java.util.Calendar.DAY_OF_WEEK, c.getFirstDayOfWeek());
    g.getTimeInMillis();
    g.add(java.util.Calendar.DAY_OF_MONTH, -1);
    return g.get(java.util.Calendar.WEEK_OF_YEAR);
  }
  public static void Calendar_setWeekDate(java.util.Calendar c, int weekYear, int weekOfYear, int dayOfWeek) {
    if (!(c instanceof java.util.GregorianCalendar)) throw new UnsupportedOperationException();
    GregorianCalendar_setWeekDate((java.util.GregorianCalendar) c, weekYear, weekOfYear, dayOfWeek);
  }
  public static void GregorianCalendar_setWeekDate(java.util.GregorianCalendar c, int weekYear, int weekOfYear, int dayOfWeek) {
    if (dayOfWeek < java.util.Calendar.SUNDAY || dayOfWeek > java.util.Calendar.SATURDAY) throw new IllegalArgumentException("invalid dayOfWeek: " + dayOfWeek);
    java.util.GregorianCalendar g = (java.util.GregorianCalendar) c.clone();
    g.setLenient(true);
    int era = weekYear > 0 ? java.util.GregorianCalendar.AD : java.util.GregorianCalendar.BC;
    g.clear();
    g.setTimeZone(c.getTimeZone()); g.setFirstDayOfWeek(c.getFirstDayOfWeek()); g.setMinimalDaysInFirstWeek(c.getMinimalDaysInFirstWeek());
    g.set(java.util.Calendar.ERA, era); g.set(java.util.Calendar.YEAR, weekYear > 0 ? weekYear : 1 - weekYear);
    g.set(java.util.Calendar.WEEK_OF_YEAR, 1); g.set(java.util.Calendar.DAY_OF_WEEK, c.getFirstDayOfWeek());
    g.getTimeInMillis();
    int days = (dayOfWeek - c.getFirstDayOfWeek() + 7) % 7 + (weekOfYear - 1) * 7;
    g.add(java.util.Calendar.DAY_OF_MONTH, days);
    if (!c.isLenient() && (GregorianCalendar_getWeekYear(g) != weekYear || g.get(java.util.Calendar.WEEK_OF_YEAR) != weekOfYear)) throw new IllegalArgumentException();
    int h = c.get(java.util.Calendar.HOUR_OF_DAY), mi = c.get(java.util.Calendar.MINUTE), s = c.get(java.util.Calendar.SECOND), ms = c.get(java.util.Calendar.MILLISECOND);
    c.set(g.get(java.util.Calendar.YEAR), g.get(java.util.Calendar.MONTH), g.get(java.util.Calendar.DAY_OF_MONTH), h, mi, s);
    c.set(java.util.Calendar.ERA, g.get(java.util.Calendar.ERA));
    c.set(java.util.Calendar.MILLISECOND, ms);
    c.getTimeInMillis();
  }
  public static boolean TimeZone_observesDaylightTime(java.util.TimeZone tz) { return tz.useDaylightTime() || tz.inDaylightTime(new java.util.Date()); }

  // ---- java.text.SimpleDateFormat: Android's localized pattern characters are the unlocalized ones
  public static String SimpleDateFormat_toLocalizedPattern(java.text.SimpleDateFormat f) { return f.toPattern(); }
  public static void SimpleDateFormat_applyLocalizedPattern(java.text.SimpleDateFormat f, String p) { f.applyPattern(p); }

  // ---- java.util.Properties
  public static void Properties_list(java.util.Properties p, java.io.PrintWriter out) {
    out.println("-- listing properties --");
    for (String k : p.stringPropertyNames()) {
      String v = p.getProperty(k);
      if (v.length() > 40) v = v.substring(0, 37) + "...";
      out.println(k + "=" + v);
    }
  }
  static String propEscape(String s, boolean key) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      switch (c) {
        case ' ': b.append(i == 0 || key ? "\\ " : " "); break;
        case '\t': b.append("\\t"); break;
        case '\n': b.append("\\n"); break;
        case '\r': b.append("\\r"); break;
        case '\f': b.append("\\f"); break;
        case '=': case ':': case '#': case '!': case '\\': b.append('\\').append(c); break;
        default: b.append(c);
      }
    }
    return b.toString();
  }
  public static void Properties_store(java.util.Properties p, java.io.Writer w, String comments) throws java.io.IOException {
    java.io.BufferedWriter out = w instanceof java.io.BufferedWriter ? (java.io.BufferedWriter) w : new java.io.BufferedWriter(w);
    String nl = System.lineSeparator();
    if (comments != null) for (String line : comments.split("\r\n|\r|\n", -1)) out.write("#" + line + nl);
    out.write("#" + new java.util.Date() + nl);
    for (java.util.Map.Entry<Object, Object> e : new java.util.ArrayList<>(p.entrySet())) out.write(propEscape((String) e.getKey(), true) + "=" + propEscape((String) e.getValue(), false) + nl);
    out.flush();
  }
  static String xmlEscape(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }
  public static void Properties_storeToXML(java.util.Properties p, java.io.OutputStream os, String comment, String encoding) throws java.io.IOException {
    java.io.Writer w = new java.io.OutputStreamWriter(os, encoding);
    w.write("<?xml version=\"1.0\" encoding=\"" + encoding + "\" standalone=\"no\"?>\n<!DOCTYPE properties SYSTEM \"http://java.sun.com/dtd/properties.dtd\">\n<properties>\n");
    if (comment != null) w.write("<comment>" + xmlEscape(comment) + "</comment>\n");
    for (String k : new java.util.TreeSet<>(p.stringPropertyNames())) w.write("<entry key=\"" + xmlEscape(k) + "\">" + xmlEscape(p.getProperty(k)) + "</entry>\n");
    w.write("</properties>\n");
    w.flush();
  }
  public static void Properties_storeToXML(java.util.Properties p, java.io.OutputStream os, String comment) throws java.io.IOException { Properties_storeToXML(p, os, comment, "UTF-8"); }
  public static void Properties_storeToXML(java.util.Properties p, java.io.OutputStream os, String comment, java.nio.charset.Charset cs) throws java.io.IOException { Properties_storeToXML(p, os, comment, cs.name()); }
  public static void Properties_loadFromXML(java.util.Properties p, java.io.InputStream in) throws java.io.IOException {
    try {
      org.xmlpull.v1.XmlPullParser x = org.xmlpull.v1.XmlPullParserFactory.newInstance().newPullParser();
      x.setInput(in, null);
      boolean seenRoot = false;
      for (int ev = x.getEventType(); ev != org.xmlpull.v1.XmlPullParser.END_DOCUMENT; ev = x.next()) {
        if (ev != org.xmlpull.v1.XmlPullParser.START_TAG) continue;
        if (!seenRoot) { if (!x.getName().equals("properties")) throw new a2w.jdk.util.InvalidPropertiesFormatException("root element is not <properties>"); seenRoot = true; continue; }
        if (x.getName().equals("entry")) {
          String k = x.getAttributeValue(null, "key");
          if (k == null) throw new a2w.jdk.util.InvalidPropertiesFormatException("<entry> without key");
          p.setProperty(k, x.nextText());
        }
      }
      in.close();
    } catch (org.xmlpull.v1.XmlPullParserException e) { throw new a2w.jdk.util.InvalidPropertiesFormatException(e); }
  }

  // ---- java.nio.ByteBuffer
  // ---- java.nio.MappedByteBuffer: the linker makes it a ByteBuffer (FileChannel.map's heap buffer, a2w.jdk.nio.channels.Mappings)
  public static java.nio.ByteBuffer ByteBuffer_force(java.nio.ByteBuffer b) {
    try { a2w.jdk.nio.channels.Mappings.force(b); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    return b;
  }
  public static java.nio.ByteBuffer ByteBuffer_force(java.nio.ByteBuffer b, int index, int length) {
    try { a2w.jdk.nio.channels.Mappings.force(b, index, length); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    return b;
  }
  /** a mapping's bytes are always in memory */
  public static boolean ByteBuffer_isLoaded(java.nio.ByteBuffer b) { return true; }
  public static java.nio.ByteBuffer ByteBuffer_load(java.nio.ByteBuffer b) { return b; }
  public static java.nio.ByteBuffer ByteBuffer_slice(java.nio.ByteBuffer b, int index, int length) {
    java.util.Objects.checkFromIndexSize(index, length, b.limit());
    java.nio.ByteBuffer d = b.duplicate();
    d.limit(index + length); d.position(index);
    return d.slice();
  }
  public static int ByteBuffer_mismatch(java.nio.ByteBuffer a, java.nio.ByteBuffer b) {
    int n = Math.min(a.remaining(), b.remaining()), pa = a.position(), pb = b.position();
    for (int i = 0; i < n; i++) if (a.get(pa + i) != b.get(pb + i)) return i;
    return a.remaining() == b.remaining() ? -1 : n;
  }
  /** the offset of the buffer's index from a unitSize boundary: the page's buffers start aligned (as a heap buffer's
   *  array data does for units up to 8) */
  public static int ByteBuffer_alignmentOffset(java.nio.ByteBuffer b, int index, int unitSize) {
    if (index < 0) throw new IllegalArgumentException("Index less than zero: " + index);
    if (unitSize < 1 || (unitSize & (unitSize - 1)) != 0) throw new IllegalArgumentException("Unit size not a power of two: " + unitSize);
    if (unitSize > 8 && !b.isDirect()) throw new UnsupportedOperationException("Unit size unsupported for non-direct buffers: " + unitSize);
    long address = (b.hasArray() ? b.arrayOffset() : 0) + (long) index;
    return (int) (address & (unitSize - 1));
  }
  /** the slice between the first and last unitSize boundaries within the position and limit */
  public static java.nio.ByteBuffer ByteBuffer_alignedSlice(java.nio.ByteBuffer b, int unitSize) {
    int pos = b.position(), lim = b.limit();
    int posMod = ByteBuffer_alignmentOffset(b, pos, unitSize), limMod = ByteBuffer_alignmentOffset(b, lim, unitSize);
    int start = posMod > 0 ? pos + (unitSize - posMod) : pos;
    int end = lim - limMod;
    if (start > lim || end < pos) start = end = pos;
    return ByteBuffer_slice(b, start, end - start).order(b.order());
  }
  public static java.nio.CharBuffer CharBuffer_slice(java.nio.CharBuffer b, int index, int length) {
    java.util.Objects.checkFromIndexSize(index, length, b.limit());
    java.nio.CharBuffer d = b.duplicate();
    d.limit(index + length); d.position(index);
    return d.slice();
  }
  public static java.nio.ShortBuffer ShortBuffer_slice(java.nio.ShortBuffer b, int index, int length) {
    java.util.Objects.checkFromIndexSize(index, length, b.limit());
    java.nio.ShortBuffer d = b.duplicate();
    d.limit(index + length); d.position(index);
    return d.slice();
  }
  public static java.nio.IntBuffer IntBuffer_slice(java.nio.IntBuffer b, int index, int length) {
    java.util.Objects.checkFromIndexSize(index, length, b.limit());
    java.nio.IntBuffer d = b.duplicate();
    d.limit(index + length); d.position(index);
    return d.slice();
  }
  public static java.nio.LongBuffer LongBuffer_slice(java.nio.LongBuffer b, int index, int length) {
    java.util.Objects.checkFromIndexSize(index, length, b.limit());
    java.nio.LongBuffer d = b.duplicate();
    d.limit(index + length); d.position(index);
    return d.slice();
  }
  public static java.nio.FloatBuffer FloatBuffer_slice(java.nio.FloatBuffer b, int index, int length) {
    java.util.Objects.checkFromIndexSize(index, length, b.limit());
    java.nio.FloatBuffer d = b.duplicate();
    d.limit(index + length); d.position(index);
    return d.slice();
  }
  public static java.nio.DoubleBuffer DoubleBuffer_slice(java.nio.DoubleBuffer b, int index, int length) {
    java.util.Objects.checkFromIndexSize(index, length, b.limit());
    java.nio.DoubleBuffer d = b.duplicate();
    d.limit(index + length); d.position(index);
    return d.slice();
  }
  public static int CharBuffer_mismatch(java.nio.CharBuffer a, java.nio.CharBuffer b) {
    int n = Math.min(a.remaining(), b.remaining()), pa = a.position(), pb = b.position();
    for (int i = 0; i < n; i++) if (a.get(pa + i) != b.get(pb + i)) return i;
    return a.remaining() == b.remaining() ? -1 : n;
  }
  public static int ShortBuffer_mismatch(java.nio.ShortBuffer a, java.nio.ShortBuffer b) {
    int n = Math.min(a.remaining(), b.remaining()), pa = a.position(), pb = b.position();
    for (int i = 0; i < n; i++) if (a.get(pa + i) != b.get(pb + i)) return i;
    return a.remaining() == b.remaining() ? -1 : n;
  }
  public static int IntBuffer_mismatch(java.nio.IntBuffer a, java.nio.IntBuffer b) {
    int n = Math.min(a.remaining(), b.remaining()), pa = a.position(), pb = b.position();
    for (int i = 0; i < n; i++) if (a.get(pa + i) != b.get(pb + i)) return i;
    return a.remaining() == b.remaining() ? -1 : n;
  }
  public static int LongBuffer_mismatch(java.nio.LongBuffer a, java.nio.LongBuffer b) {
    int n = Math.min(a.remaining(), b.remaining()), pa = a.position(), pb = b.position();
    for (int i = 0; i < n; i++) if (a.get(pa + i) != b.get(pb + i)) return i;
    return a.remaining() == b.remaining() ? -1 : n;
  }
  /** (floats and doubles compare as the JDK's do: NaN equal to NaN, 0.0 and -0.0 equal) */
  public static int FloatBuffer_mismatch(java.nio.FloatBuffer a, java.nio.FloatBuffer b) {
    int n = Math.min(a.remaining(), b.remaining()), pa = a.position(), pb = b.position();
    for (int i = 0; i < n; i++) {
      float x = a.get(pa + i), y = b.get(pb + i);
      if (x != y && !(Float.isNaN(x) && Float.isNaN(y))) return i;
    }
    return a.remaining() == b.remaining() ? -1 : n;
  }
  public static int DoubleBuffer_mismatch(java.nio.DoubleBuffer a, java.nio.DoubleBuffer b) {
    int n = Math.min(a.remaining(), b.remaining()), pa = a.position(), pb = b.position();
    for (int i = 0; i < n; i++) {
      double x = a.get(pa + i), y = b.get(pb + i);
      if (x != y && !(Double.isNaN(x) && Double.isNaN(y))) return i;
    }
    return a.remaining() == b.remaining() ? -1 : n;
  }
  /** Buffer's own duplicate and slices (Java 9): the concrete buffer's */
  public static java.nio.Buffer Buffer_duplicate(java.nio.Buffer b) {
    if (b instanceof java.nio.ByteBuffer) return ((java.nio.ByteBuffer) b).duplicate();
    if (b instanceof java.nio.CharBuffer) return ((java.nio.CharBuffer) b).duplicate();
    if (b instanceof java.nio.ShortBuffer) return ((java.nio.ShortBuffer) b).duplicate();
    if (b instanceof java.nio.IntBuffer) return ((java.nio.IntBuffer) b).duplicate();
    if (b instanceof java.nio.LongBuffer) return ((java.nio.LongBuffer) b).duplicate();
    if (b instanceof java.nio.FloatBuffer) return ((java.nio.FloatBuffer) b).duplicate();
    if (b instanceof java.nio.DoubleBuffer) return ((java.nio.DoubleBuffer) b).duplicate();
    throw new UnsupportedOperationException();
  }
  public static java.nio.Buffer Buffer_slice(java.nio.Buffer b) {
    if (b instanceof java.nio.ByteBuffer) return ((java.nio.ByteBuffer) b).slice();
    if (b instanceof java.nio.CharBuffer) return ((java.nio.CharBuffer) b).slice();
    if (b instanceof java.nio.ShortBuffer) return ((java.nio.ShortBuffer) b).slice();
    if (b instanceof java.nio.IntBuffer) return ((java.nio.IntBuffer) b).slice();
    if (b instanceof java.nio.LongBuffer) return ((java.nio.LongBuffer) b).slice();
    if (b instanceof java.nio.FloatBuffer) return ((java.nio.FloatBuffer) b).slice();
    if (b instanceof java.nio.DoubleBuffer) return ((java.nio.DoubleBuffer) b).slice();
    throw new UnsupportedOperationException();
  }
  public static java.nio.Buffer Buffer_slice(java.nio.Buffer b, int index, int length) {
    if (b instanceof java.nio.ByteBuffer) return ByteBuffer_slice((java.nio.ByteBuffer) b, index, length);
    if (b instanceof java.nio.CharBuffer) return CharBuffer_slice((java.nio.CharBuffer) b, index, length);
    if (b instanceof java.nio.ShortBuffer) return ShortBuffer_slice((java.nio.ShortBuffer) b, index, length);
    if (b instanceof java.nio.IntBuffer) return IntBuffer_slice((java.nio.IntBuffer) b, index, length);
    if (b instanceof java.nio.LongBuffer) return LongBuffer_slice((java.nio.LongBuffer) b, index, length);
    if (b instanceof java.nio.FloatBuffer) return FloatBuffer_slice((java.nio.FloatBuffer) b, index, length);
    if (b instanceof java.nio.DoubleBuffer) return DoubleBuffer_slice((java.nio.DoubleBuffer) b, index, length);
    throw new UnsupportedOperationException();
  }

  // ---- java.util.SortedMap.reversed (Java 21): a navigable map's descending view, else a reversed view
  @SuppressWarnings("unchecked")
  public static <K, V> java.util.SortedMap<K, V> SortedMap_reversed(java.util.SortedMap<K, V> m) {
    if (m instanceof java.util.NavigableMap) return ((java.util.NavigableMap<K, V>) m).descendingMap();
    if (m instanceof a2w.jdk.util.ReversedSortedMap) return ((a2w.jdk.util.ReversedSortedMap<K, V>) m).reversed();
    return new a2w.jdk.util.ReversedSortedMap<>(m);
  }

  // ---- java.text: patterns rebuilt from a DecimalFormat's settings, symbols and settings TeaVM's classes lack
  private static final String PATTERN_SPECIALS = "0123456789#,.;%\u2030\u00a4'-E";
  private static String quoteAffix(String a) {
    boolean special = false;
    for (int i = 0; i < a.length(); i++) if (PATTERN_SPECIALS.indexOf(a.charAt(i)) >= 0) special = true;
    if (!special) return a;
    StringBuilder b = new StringBuilder("'");
    for (int i = 0; i < a.length(); i++) {
      char c = a.charAt(i);
      if (c == '\'') b.append("''");
      else b.append(c);
    }
    return b.append('\'').toString();
  }
  /** a pattern's affix as the format shows it: quotes removed, the percent, per mille and minus signs as symbols */
  private static String expandAffix(String raw, java.text.DecimalFormatSymbols s) {
    StringBuilder b = new StringBuilder();
    boolean quoted = false;
    for (int i = 0; i < raw.length(); i++) {
      char c = raw.charAt(i);
      if (c == '\'') {
        if (i + 1 < raw.length() && raw.charAt(i + 1) == '\'') { b.append('\''); i++; }
        else quoted = !quoted;
        continue;
      }
      if (quoted) { b.append(c); continue; }
      if (c == '%') b.append(s.getPercent());
      else if (c == '\u2030') b.append(s.getPerMill());
      else if (c == '-') b.append(s.getMinusSign());
      else b.append(c);
    }
    return b.toString();
  }
  /** {prefix, number part, suffix} of a subpattern (affixes as written) */
  private static String[] splitSubpattern(String p) {
    int start = -1, end = -1;
    boolean quoted = false;
    for (int i = 0; i < p.length(); i++) {
      char c = p.charAt(i);
      if (c == '\'') { quoted = !quoted; continue; }
      if (quoted) continue;
      if ("#0123456789,.E".indexOf(c) >= 0) {
        if (start < 0) start = i;
        end = i + 1;
      }
    }
    if (start < 0) return new String[] {p, "", ""};
    return new String[] {p.substring(0, start), p.substring(start, end), p.substring(end)};
  }
  private static String[] subpatterns(String p) {
    boolean quoted = false;
    for (int i = 0; i < p.length(); i++) {
      char c = p.charAt(i);
      if (c == '\'') quoted = !quoted;
      else if (c == ';' && !quoted) return new String[] {p.substring(0, i), p.substring(i + 1)};
    }
    return new String[] {p};
  }
  /** the affix as a pattern writes it: the original pattern's when that still shows as the format's, else quoted */
  private static String affix(String current, String original, java.text.DecimalFormatSymbols s) {
    if (current == null) current = "";   // (TeaVM's getters answer null for an empty affix)
    if (original != null && expandAffix(original, s).equals(current)) return original;
    return quoteAffix(current);
  }
  private static String nz(String s) { return s == null ? "" : s; }
  public static String DecimalFormat_toPattern(java.text.DecimalFormat d) {
    java.text.DecimalFormatSymbols s = d.getDecimalFormatSymbols();
    String applied = d.toPattern();   // (TeaVM's: the pattern as last applied, not following later settings)
    String[] sub = applied == null ? new String[] {""} : subpatterns(applied);
    String[] pos = splitSubpattern(sub[0]);
    String[] neg = sub.length > 1 ? splitSubpattern(sub[1]) : null;
    int e = pos[1].indexOf('E');
    int expDigits = e < 0 ? 0 : pos[1].length() - e - 1;
    StringBuilder num = new StringBuilder();
    int minInt = d.getMinimumIntegerDigits(), g = d.getGroupingSize();
    boolean grouping = d.isGroupingUsed() && g > 0;
    int count = expDigits > 0 ? Math.max(Math.min(d.getMaximumIntegerDigits(), 100), minInt) : Math.max(grouping ? g : 0, minInt) + 1;
    for (int i = count; i > 0; i--) {
      if (i != count && grouping && expDigits == 0 && i % g == 0) num.append(',');
      num.append(i <= minInt ? '0' : '#');
    }
    int minFrac = d.getMinimumFractionDigits(), maxFrac = Math.min(d.getMaximumFractionDigits(), 340);
    if (maxFrac > 0 || d.isDecimalSeparatorAlwaysShown()) num.append('.');
    for (int i = 0; i < maxFrac; i++) num.append(i < minFrac ? '0' : '#');
    if (expDigits > 0) {
      num.append('E');
      for (int i = 0; i < expDigits; i++) num.append('0');
    }
    String pp = affix(d.getPositivePrefix(), pos[0], s), ps = affix(d.getPositiveSuffix(), pos[2], s);
    StringBuilder b = new StringBuilder(pp).append(num).append(ps);
    String posPrefix = nz(d.getPositivePrefix()), posSuffix = nz(d.getPositiveSuffix());
    boolean defaultNegative = nz(d.getNegativePrefix()).equals(s.getMinusSign() + posPrefix) && nz(d.getNegativeSuffix()).equals(posSuffix);
    if (!defaultNegative) {
      b.append(';').append(affix(d.getNegativePrefix(), neg != null ? neg[0] : null, s)).append(num)
          .append(affix(d.getNegativeSuffix(), neg != null ? neg[2] : null, s));
    }
    return b.toString();
  }
  /** a pattern's special characters swapped between the standard and the format's symbols (quoted text left alone) */
  private static String translatePattern(String p, java.text.DecimalFormatSymbols s, boolean toLocalized) {
    String std = "0#,.;%\u2030-";
    String loc = "" + s.getZeroDigit() + s.getDigit() + s.getGroupingSeparator() + s.getDecimalSeparator() + s.getPatternSeparator()
        + s.getPercent() + s.getPerMill() + s.getMinusSign();
    String from = toLocalized ? std : loc, to = toLocalized ? loc : std;
    String expFrom = toLocalized ? "E" : s.getExponentSeparator(), expTo = toLocalized ? s.getExponentSeparator() : "E";
    StringBuilder b = new StringBuilder();
    boolean quoted = false;
    for (int i = 0; i < p.length(); i++) {
      char c = p.charAt(i);
      if (c == '\'') { quoted = !quoted; b.append(c); continue; }
      if (quoted) { b.append(c); continue; }
      if (!expFrom.isEmpty() && p.startsWith(expFrom, i)) { b.append(expTo); i += expFrom.length() - 1; continue; }
      int k = from.indexOf(c);
      if (!toLocalized && k < 0 && c >= s.getZeroDigit() + 1 && c <= s.getZeroDigit() + 9) { b.append((char) ('0' + (c - s.getZeroDigit()))); continue; }
      if (toLocalized && k < 0 && c >= '1' && c <= '9') { b.append((char) (s.getZeroDigit() + (c - '0'))); continue; }
      b.append(k >= 0 ? to.charAt(k) : c);
    }
    return b.toString();
  }
  public static String DecimalFormat_toLocalizedPattern(java.text.DecimalFormat d) {
    return translatePattern(DecimalFormat_toPattern(d), d.getDecimalFormatSymbols(), true);
  }
  public static void DecimalFormat_applyLocalizedPattern(java.text.DecimalFormat d, String pattern) {
    d.applyPattern(translatePattern(pattern, d.getDecimalFormatSymbols(), false));
  }

  /** {currency, symbol, international symbol, monetary grouping separator} set on DecimalFormatSymbols objects; until
   *  set, the default format locale's currency (the symbols' own locale is TeaVM's to know) */
  private static final a2w.jdk.util.WeakIdentityMap<java.text.DecimalFormatSymbols, Object[]> currencies = new a2w.jdk.util.WeakIdentityMap<>();
  private static Object[] currencyOf(java.text.DecimalFormatSymbols s) {
    synchronized (currencies) {
      Object[] c = currencies.get(s);
      if (c == null) {
        java.util.Currency cur;
        try {
          cur = java.util.Currency.getInstance(formatLocale());
        } catch (RuntimeException e) {
          cur = null;
        }
        c = new Object[] {cur, cur != null ? cur.getSymbol() : "\u00a4", cur != null ? cur.getCurrencyCode() : "XXX", s.getGroupingSeparator()};
        currencies.put(s, c);
      }
      return c;
    }
  }
  public static java.util.Currency DecimalFormatSymbols_getCurrency(java.text.DecimalFormatSymbols s) { return (java.util.Currency) currencyOf(s)[0]; }
  public static void DecimalFormatSymbols_setCurrency(java.text.DecimalFormatSymbols s, java.util.Currency currency) {
    if (currency == null) throw new NullPointerException();
    Object[] c = currencyOf(s);
    c[0] = currency;
    c[1] = currency.getSymbol();
    c[2] = currency.getCurrencyCode();
  }
  public static String DecimalFormatSymbols_getCurrencySymbol(java.text.DecimalFormatSymbols s) { return (String) currencyOf(s)[1]; }
  public static void DecimalFormatSymbols_setCurrencySymbol(java.text.DecimalFormatSymbols s, String symbol) { currencyOf(s)[1] = symbol; }
  public static String DecimalFormatSymbols_getInternationalCurrencySymbol(java.text.DecimalFormatSymbols s) { return (String) currencyOf(s)[2]; }
  /** a valid ISO 4217 code sets the currency too; another string leaves none */
  public static void DecimalFormatSymbols_setInternationalCurrencySymbol(java.text.DecimalFormatSymbols s, String code) {
    Object[] c = currencyOf(s);
    c[2] = code;
    try {
      java.util.Currency cur = code == null ? null : java.util.Currency.getInstance(code);
      c[0] = cur;
      if (cur != null) c[1] = cur.getSymbol();
    } catch (IllegalArgumentException e) {
      c[0] = null;
    }
  }
  public static char DecimalFormatSymbols_getMonetaryGroupingSeparator(java.text.DecimalFormatSymbols s) { return (Character) currencyOf(s)[3]; }
  public static void DecimalFormatSymbols_setMonetaryGroupingSeparator(java.text.DecimalFormatSymbols s, char c) { currencyOf(s)[3] = c; }

  /** the number formats set on date formats (the formats keep their own digits: what was set is what is read back) */
  private static final a2w.jdk.util.WeakIdentityMap<java.text.DateFormat, java.text.NumberFormat> dateNumberFormats = new a2w.jdk.util.WeakIdentityMap<>();
  public static java.text.NumberFormat DateFormat_getNumberFormat(java.text.DateFormat f) {
    synchronized (dateNumberFormats) {
      java.text.NumberFormat n = dateNumberFormats.get(f);
      if (n == null) {
        n = java.text.NumberFormat.getIntegerInstance();
        n.setGroupingUsed(false);
        n.setParseIntegerOnly(true);
        dateNumberFormats.put(f, n);
      }
      return n;
    }
  }
  public static void DateFormat_setNumberFormat(java.text.DateFormat f, java.text.NumberFormat n) { dateNumberFormats.put(f, n); }
  private static final a2w.jdk.util.WeakIdentityMap<java.text.SimpleDateFormat, java.util.Date> twoDigitYearStarts = new a2w.jdk.util.WeakIdentityMap<>();
  /** (the default: 80 years before the format was first asked) */
  public static java.util.Date SimpleDateFormat_get2DigitYearStart(java.text.SimpleDateFormat f) {
    synchronized (twoDigitYearStarts) {
      java.util.Date d = twoDigitYearStarts.get(f);
      if (d == null) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.add(java.util.Calendar.YEAR, -80);
        d = c.getTime();
        twoDigitYearStarts.put(f, d);
      }
      return (java.util.Date) d.clone();
    }
  }
  public static void SimpleDateFormat_set2DigitYearStart(java.text.SimpleDateFormat f, java.util.Date start) {
    twoDigitYearStarts.put(f, (java.util.Date) start.clone());
  }
  public static java.text.DateFormatSymbols DateFormatSymbols_getInstance() { return java.text.DateFormatSymbols.getInstance(java.util.Locale.getDefault()); }
  public static java.util.Locale[] DateFormatSymbols_getAvailableLocales() { return java.text.DateFormat.getAvailableLocales(); }
  /** (the attribute constants are the only instances in the process) */
  public static Object AttributedCharacterIterator_Attribute_readResolve(java.text.AttributedCharacterIterator.Attribute a) { return a; }
  public static Object DateFormat_Field_readResolve(java.text.DateFormat.Field f) { return f; }
  public static Object MessageFormat_Field_readResolve(java.text.MessageFormat.Field f) { return f; }
  public static Object NumberFormat_Field_readResolve(java.text.NumberFormat.Field f) { return f; }

  // ---- java.nio.charset: what TeaVM's Charset and coder exceptions lack
  private static final String[] CHARSET_NAMES = {"US-ASCII", "ISO-8859-1", "UTF-8", "UTF-16", "UTF-16BE", "UTF-16LE", "UTF-32",
      "UTF-32BE", "UTF-32LE", "windows-1252", "GBK", "Shift_JIS", "EUC-JP", "EUC-KR", "Big5", "KOI8-R", "windows-1251"};
  /** the charsets TeaVM supports, by canonical name, in name order ignoring case */
  public static java.util.SortedMap<String, java.nio.charset.Charset> Charset_availableCharsets() {
    java.util.TreeMap<String, java.nio.charset.Charset> m = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    for (String n : CHARSET_NAMES) {
      try {
        java.nio.charset.Charset c = java.nio.charset.Charset.forName(n);
        m.put(c.name(), c);
      } catch (IllegalArgumentException e) {
        // (not one TeaVM has)
      }
    }
    return java.util.Collections.unmodifiableSortedMap(m);
  }
  public static boolean Charset_isSupported(String name) {
    if (name == null) throw new IllegalArgumentException("Null charset name");
    if (name.isEmpty() || !Character.isLetterOrDigit(name.charAt(0))) throw new java.nio.charset.IllegalCharsetNameException(name);
    for (int i = 0; i < name.length(); i++) {
      char c = name.charAt(i);
      if (!(c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '-' || c == '+' || c == ':' || c == '_' || c == '.')) {
        throw new java.nio.charset.IllegalCharsetNameException(name);
      }
    }
    try {
      java.nio.charset.Charset.forName(name);
      return true;
    } catch (java.nio.charset.UnsupportedCharsetException e) {
      return false;
    }
  }
  public static String Charset_displayName(java.nio.charset.Charset c, java.util.Locale locale) { return c.displayName(); }
  public static boolean Charset_isRegistered(java.nio.charset.Charset c) {
    return !c.name().startsWith("X-") && !c.name().startsWith("x-");
  }
  /** whether the bytes decode in the encoder's charset without error */
  public static boolean CharsetEncoder_isLegalReplacement(java.nio.charset.CharsetEncoder e, byte[] repl) {
    java.nio.charset.CharsetDecoder d = e.charset().newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
        .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT);
    java.nio.CharBuffer out = java.nio.CharBuffer.allocate((int) Math.ceil(repl.length * (double) Math.max(d.maxCharsPerByte(), 1f)) + 1);
    java.nio.charset.CoderResult r = d.decode(java.nio.ByteBuffer.wrap(repl), out, true);
    return !r.isError();
  }
  /** (TeaVM's exceptions keep the length to themselves: it ends their message) */
  private static int trailingNumber(String m) {
    if (m == null) return 0;
    int end = m.length();
    while (end > 0 && !Character.isDigit(m.charAt(end - 1))) end--;
    int start = end;
    while (start > 0 && Character.isDigit(m.charAt(start - 1))) start--;
    return start == end ? 0 : Integer.parseInt(m.substring(start, end));
  }
  public static int MalformedInputException_getInputLength(java.nio.charset.MalformedInputException e) { return trailingNumber(e.getMessage()); }
  public static int UnmappableCharacterException_getInputLength(java.nio.charset.UnmappableCharacterException e) { return trailingNumber(e.getMessage()); }

  // ---- java.io
  public static boolean File_canExecute(java.io.File f) { return f.isDirectory(); }
  public static boolean File_setExecutable(java.io.File f, boolean executable) { return f.exists() && !executable == !f.isDirectory(); }
  public static boolean File_setExecutable(java.io.File f, boolean executable, boolean ownerOnly) { return File_setExecutable(f, executable); }
  public static boolean File_setReadable(java.io.File f, boolean readable) { return f.exists() && readable; }
  public static boolean File_setReadable(java.io.File f, boolean readable, boolean ownerOnly) { return File_setReadable(f, readable); }
  public static boolean File_setWritable(java.io.File f, boolean writable, boolean ownerOnly) { return f.setWritable(writable); }
  public static long File_getTotalSpace(java.io.File f) { return f.exists() ? 4096L << 20 : 0; }
  public static long File_getFreeSpace(java.io.File f) { return f.exists() ? 2048L << 20 : 0; }
  public static long File_getUsableSpace(java.io.File f) { return f.exists() ? 2048L << 20 : 0; }
  public static java.net.URL File_toURL(java.io.File f) throws java.net.MalformedURLException { return f.toURI().toURL(); }
  public static java.io.Reader Reader_nullReader() {
    return new java.io.Reader() {
      boolean closed;
      public int read(char[] b, int off, int len) throws java.io.IOException { if (closed) throw new java.io.IOException("Stream closed"); java.util.Objects.checkFromIndexSize(off, len, b.length); return len == 0 ? 0 : -1; }
      public void close() { closed = true; }
    };
  }
  public static long Reader_transferTo(java.io.Reader r, java.io.Writer w) throws java.io.IOException {
    java.util.Objects.requireNonNull(w);
    long n = 0; char[] b = new char[8192];
    for (int k; (k = r.read(b)) >= 0; ) { w.write(b, 0, k); n += k; }
    return n;
  }
  public static java.io.Writer Writer_nullWriter() {
    return new java.io.Writer() {
      boolean closed;
      void open() throws java.io.IOException { if (closed) throw new java.io.IOException("Stream closed"); }
      public void write(char[] b, int off, int len) throws java.io.IOException { java.util.Objects.checkFromIndexSize(off, len, b.length); open(); }
      public void flush() throws java.io.IOException { open(); }
      public void close() { closed = true; }
    };
  }
  public static void ByteArrayOutputStream_writeBytes(java.io.ByteArrayOutputStream o, byte[] b) { o.write(b, 0, b.length); }
  public static String ByteArrayOutputStream_toString(java.io.ByteArrayOutputStream o, int hibyte) {
    byte[] b = o.toByteArray(); char[] c = new char[b.length];
    for (int i = 0; i < b.length; i++) c[i] = (char) (((hibyte & 0xff) << 8) | (b[i] & 0xff));
    return new String(c);
  }
  public static void PrintStream_writeBytes(java.io.PrintStream p, byte[] b) { p.write(b, 0, b.length); }

  // ---- java.lang
  public static int CharSequence_compare(CharSequence a, CharSequence b) {
    if (java.util.Objects.requireNonNull(a) == java.util.Objects.requireNonNull(b)) return 0;
    int n = Math.min(a.length(), b.length());
    for (int i = 0; i < n; i++) { int d = a.charAt(i) - b.charAt(i); if (d != 0) return d; }
    return a.length() - b.length();
  }
  public static int StringBuilder_compareTo(StringBuilder a, StringBuilder b) { return CharSequence_compare(a, b); }
  public static int StringBuffer_compareTo(StringBuffer a, StringBuffer b) { return CharSequence_compare(a, b); }
  /** the thread's group while it runs: the one it was made in, else the main group */
  public static a2w.jdk.lang.ThreadGroup Thread_getThreadGroup(Thread t) {
    if (!alive(t) && everStarted(t)) return null;   // (it has ended)
    if (t instanceof a2w.jdk.ctor.Thread) return ((a2w.jdk.ctor.Thread) t).group;
    return a2w.jdk.lang.ThreadGroup.main();
  }
  /** the running threads that belong to the main group by default (not made in a group of their own) */
  public static java.util.List<Thread> liveThreadsOutsideGroups() {
    java.util.List<Thread> out = new java.util.ArrayList<>();
    for (Thread t : liveThreads()) if (!(t instanceof a2w.jdk.ctor.Thread)) out.add(t);
    return out;
  }
  /** the threads started from app code (Link sends their start() here), and so known to have been started */
  private static final java.util.WeakHashMap<Thread, Boolean> started = new java.util.WeakHashMap<>();
  public static void Thread_start(Thread t) {
    // (before: a thread may run, and ask about itself or be asked about, before start returns)
    boolean again;
    synchronized (started) { again = started.put(t, Boolean.TRUE) != null; }
    if (again) throw new IllegalThreadStateException();   // (a thread starts once)
    t.start();
  }
  static boolean everStarted(Thread t) {
    synchronized (started) { return started.containsKey(t); }
  }
  /** started and not ended (the current and main threads always) */
  static boolean alive(Thread t) {
    return t == Thread.currentThread() || t == a2w.Main.mainThread() || t.isAlive() && everStarted(t);
  }
  public static boolean Thread_isAlive(Thread t) { return alive(t); }
  /** the threads this page is known to run: the current one, the main one and the started ones still alive */
  static java.util.List<Thread> liveThreads() {
    java.util.LinkedHashSet<Thread> all = new java.util.LinkedHashSet<>();
    all.add(Thread.currentThread());
    Thread main = a2w.Main.mainThread();
    if (main != null) all.add(main);
    synchronized (started) { for (Thread t : started.keySet()) if (t != null && t.isAlive()) all.add(t); }   // (started)
    return new java.util.ArrayList<>(all);
  }
  /** RUNNABLE while alive (a thread blocked in wait or sleep included); NEW before start; TERMINATED after */
  public static a2w.jdk.lang.Thread$State Thread_getState(Thread t) {
    if (alive(t)) return a2w.jdk.lang.Thread$State.RUNNABLE;
    return everStarted(t) ? a2w.jdk.lang.Thread$State.TERMINATED : a2w.jdk.lang.Thread$State.NEW;
  }
  public static int Thread_enumerate(Thread[] tarray) { return a2w.jdk.lang.ThreadGroup.main().enumerate(tarray); }
  public static java.util.Map<Thread, StackTraceElement[]> Thread_getAllStackTraces() {
    java.util.Map<Thread, StackTraceElement[]> m = new java.util.HashMap<>();
    for (Thread t : liveThreads()) m.put(t, t.getStackTrace());
    return m;
  }

  // ---- java.lang.ClassLoader members (Android's: no class files to define, one loader for the app's classes)
  public static Class<?> ClassLoader_defineClass(ClassLoader l, String name, byte[] b, int off, int len) { throw new UnsupportedOperationException("can't load this type of class file"); }
  public static Class<?> ClassLoader_defineClass(ClassLoader l, String name, byte[] b, int off, int len, a2w.jdk.security.ProtectionDomain pd) { throw new UnsupportedOperationException("can't load this type of class file"); }
  public static Class<?> ClassLoader_defineClass(ClassLoader l, String name, java.nio.ByteBuffer b, a2w.jdk.security.ProtectionDomain pd) { throw new UnsupportedOperationException("can't load this type of class file"); }
  public static Class<?> ClassLoader_defineClass(ClassLoader l, byte[] b, int off, int len) { throw new UnsupportedOperationException("can't load this type of class file"); }
  public static Class<?> ClassLoader_findClass(ClassLoader l, String name) throws ClassNotFoundException { throw new ClassNotFoundException(name); }
  public static String ClassLoader_findLibrary(ClassLoader l, String libname) { return null; }
  public static Class<?> ClassLoader_findLoadedClass(ClassLoader l, String name) {
    try {
      return Reflection.known(name) ? Reflection.forName(name) : null;
    } catch (ClassNotFoundException e) {
      return null;
    }
  }
  public static java.net.URL ClassLoader_findResource(ClassLoader l, String name) {
    return l instanceof a2w.jdk.net.URLClassLoader ? ((a2w.jdk.net.URLClassLoader) l).findResource(name) : null;
  }
  public static java.util.Enumeration<java.net.URL> ClassLoader_findResources(ClassLoader l, String name) throws java.io.IOException {
    if (l instanceof a2w.jdk.net.URLClassLoader) return ((a2w.jdk.net.URLClassLoader) l).findResources(name);
    return java.util.Collections.emptyEnumeration();
  }
  public static Class<?> ClassLoader_findSystemClass(ClassLoader l, String name) throws ClassNotFoundException { return Reflection.forName(name); }
  public static Class<?> ClassLoader_loadClass(ClassLoader l, String name, boolean resolve) throws ClassNotFoundException { return Reflection.forName(name); }
  /** a URL class loader's resource, a dex class loader's, else the APK's Java resource (the app's own loader) */
  public static java.net.URL ClassLoader_getResource(ClassLoader l, String name) {
    if (l instanceof a2w.jdk.net.URLClassLoader) return ((a2w.jdk.net.URLClassLoader) l).getResource(name);
    if (l instanceof dalvik.system.BaseDexClassLoader) return ((dalvik.system.BaseDexClassLoader) l).getResource(name);
    return apkResource(name);
  }
  public static java.net.URL ClassLoader_getSystemResource(String name) { return null; }
  public static java.util.Enumeration<java.net.URL> ClassLoader_getSystemResources(String name) { return java.util.Collections.emptyEnumeration(); }
  public static boolean ClassLoader_registerAsParallelCapable() { return true; }
  public static void ClassLoader_resolveClass(ClassLoader l, Class<?> c) { }
  public static void ClassLoader_setClassAssertionStatus(ClassLoader l, String className, boolean enabled) { }
  public static void ClassLoader_setDefaultAssertionStatus(ClassLoader l, boolean enabled) { }
  public static void ClassLoader_setPackageAssertionStatus(ClassLoader l, String packageName, boolean enabled) { }
  public static void ClassLoader_clearAssertionStatus(ClassLoader l) { }
  public static void ClassLoader_setSigners(ClassLoader l, Class<?> c, Object[] signers) { }
  /** packages defined by definePackage, with what it was told: name -> {specTitle, specVersion, specVendor, implTitle,
   *  implVersion, implVendor, sealBase} */
  private static final java.util.HashMap<String, Object[]> definedPackages = new java.util.HashMap<>();
  public static Package ClassLoader_definePackage(ClassLoader l, String name, String specTitle, String specVersion, String specVendor,
      String implTitle, String implVersion, String implVendor, java.net.URL sealBase) {
    synchronized (definedPackages) {
      if (definedPackages.containsKey(name)) throw new IllegalArgumentException("Package " + name + " already defined");
      definedPackages.put(name, new Object[] {specTitle, specVersion, specVendor, implTitle, implVersion, implVendor, sealBase});
    }
    return Package.getPackage(name);
  }
  /** a package of the app's classes, or one definePackage defined */
  public static Package ClassLoader_getPackage(ClassLoader l, String name) {
    synchronized (definedPackages) { if (definedPackages.containsKey(name)) return Package.getPackage(name); }
    for (String c : Reflection.classNames()) if (c.startsWith(name) && c.lastIndexOf('.') == name.length()) return Package.getPackage(name);
    return null;
  }
  public static Package[] ClassLoader_getPackages(ClassLoader l) { return Package_getPackages(); }

  // ---- java.lang.Package: the manifest's attributes (none on Android, unless definePackage set them)
  private static Object packageInfo(Package p, int i) {
    synchronized (definedPackages) {
      Object[] v = definedPackages.get(p.getName());
      return v == null ? null : v[i];
    }
  }
  public static String Package_getSpecificationTitle(Package p) { return (String) packageInfo(p, 0); }
  public static String Package_getSpecificationVersion(Package p) { return (String) packageInfo(p, 1); }
  public static String Package_getSpecificationVendor(Package p) { return (String) packageInfo(p, 2); }
  public static String Package_getImplementationTitle(Package p) { return (String) packageInfo(p, 3); }
  public static String Package_getImplementationVersion(Package p) { return (String) packageInfo(p, 4); }
  public static String Package_getImplementationVendor(Package p) { return (String) packageInfo(p, 5); }
  public static boolean Package_isSealed(Package p) { return packageInfo(p, 6) != null; }
  public static boolean Package_isSealed(Package p, java.net.URL url) { return url.equals(packageInfo(p, 6)); }
  /** whether the specification version is desired or later (dot-separated non-negative numbers, compared in turn) */
  public static boolean Package_isCompatibleWith(Package p, String desired) {
    String spec = Package_getSpecificationVersion(p);
    if (spec == null || spec.length() < 1) throw new NumberFormatException("Empty version string");
    String[] sa = spec.split("\\.", -1), da = desired.split("\\.", -1);
    int[] si = new int[sa.length], di = new int[da.length];
    for (int i = 0; i < sa.length; i++) { si[i] = Integer.parseInt(sa[i]); if (si[i] < 0) throw new NumberFormatException("" + si[i]); }
    for (int i = 0; i < da.length; i++) { di[i] = Integer.parseInt(da[i]); if (di[i] < 0) throw new NumberFormatException("" + di[i]); }
    for (int i = 0; i < Math.max(si.length, di.length); i++) {
      int d = i < di.length ? di[i] : 0, v = i < si.length ? si[i] : 0;
      if (v < d) return false;
      if (v > d) return true;
    }
    return true;
  }
  /** the packages of the app's classes, and those definePackage defined */
  public static Package[] Package_getPackages() {
    java.util.TreeSet<String> names = new java.util.TreeSet<>();
    for (String c : Reflection.classNames()) { int i = c.lastIndexOf('.'); if (i > 0 && !c.startsWith("[")) names.add(c.substring(0, i)); }
    synchronized (definedPackages) { names.addAll(definedPackages.keySet()); }
    java.util.List<Package> out = new java.util.ArrayList<>();
    for (String n : names) { Package p = Package.getPackage(n); if (p != null) out.add(p); }
    return out.toArray(new Package[0]);
  }

  // ---- java.lang.Class members dex files do not describe (Android's answers for them)
  /** nests (Java 11) are compiled away for dex: each class is its own nest */
  public static Class<?> Class_getNestHost(Class<?> c) { return c; }
  public static Class<?>[] Class_getNestMembers(Class<?> c) { return new Class<?>[] {c}; }
  public static boolean Class_isNestmateOf(Class<?> c, Class<?> other) {
    java.util.Objects.requireNonNull(other);
    return c == other;
  }
  /** no sealed classes in dex files */
  public static Class<?>[] Class_getPermittedSubclasses(Class<?> c) { return null; }
  public static boolean Class_isSealed(Class<?> c) { return false; }
  public static a2w.jdk.security.ProtectionDomain Class_getProtectionDomain(Class<?> c) { return null; }
  public static Object[] Class_getSigners(Class<?> c) { return null; }
  /** a record's components: no record classes reach dex (D8 desugars them into plain classes) */
  public static a2w.jdk.lang.reflect.RecordComponent[] Class_getRecordComponents(Class<?> c) { return null; }
  public static boolean Class_isSynthetic(Class<?> c) { return Reflection.isSynthetic(c); }
  /** the method of a local or anonymous class (its EnclosingMethod attribute, which the linker registers) */
  public static a2w.jdk.reflect.Method Class_getEnclosingMethod(Class<?> c) {
    Object[] e = Reflection.enclosing(c);
    if (e == null || "<init>".equals(e[1])) return null;
    return a2w.jdk.reflect.Method.find((Class<?>) e[0], (String) e[1], new Class<?>[(Integer) e[2]], false);
  }
  @SuppressWarnings("rawtypes")
  public static a2w.jdk.reflect.Constructor Class_getEnclosingConstructor(Class<?> c) {
    Object[] e = Reflection.enclosing(c);
    if (e == null || !"<init>".equals(e[1])) return null;
    return a2w.jdk.reflect.Constructor.ofSig((Class<?>) e[0], (Integer) e[2]);
  }

  // ---- java.lang.ref
  /** the page's cleaner runs cleaning actions from the browser's finalization registry, not a factory-made thread */
  public static java.lang.ref.Cleaner Cleaner_create(a2w.jdk.util.concurrent.ThreadFactory f) {
    java.util.Objects.requireNonNull(f, "threadFactory");
    return java.lang.ref.Cleaner.create();
  }
  public static void Reference_reachabilityFence(Object ref) { }
  public static boolean Reference_refersTo(java.lang.ref.Reference<?> r, Object o) {
    if (r instanceof a2w.jdk.lang.ref.PhantomReference) return ((a2w.jdk.lang.ref.PhantomReference<?>) r).referent() == o;
    return r.get() == o;
  }

  // ---------------------------------------------------------------- java.net.URL and URLConnection (members TeaVM lacks)
  private static a2w.jdk.net.FileNameMap fileNameMap = a2w.MimeTypes::typeOfName;
  private static a2w.jdk.net.ContentHandlerFactory contentHandlerFactory;
  public static java.net.URLConnection URL_openConnection(java.net.URL u, a2w.jdk.net.Proxy proxy) throws java.io.IOException {
    if (proxy == null) throw new IllegalArgumentException("proxy can not be null");
    return u.openConnection();   // the browser applies its own proxy settings
  }
  public static Object URL_getContent(java.net.URL u) throws java.io.IOException { return URLConnection_getContent(u.openConnection()); }
  @SuppressWarnings("rawtypes")
  public static Object URL_getContent(java.net.URL u, Class[] classes) throws java.io.IOException { return URLConnection_getContent(u.openConnection(), classes); }
  /** an unknown type's content is its stream, as with the platform's default content handler */
  public static Object URLConnection_getContent(java.net.URLConnection c) throws java.io.IOException {
    a2w.jdk.net.ContentHandlerFactory f = contentHandlerFactory;
    String type = c.getContentType();
    if (f != null && type != null) {
      a2w.jdk.net.ContentHandler h = f.createContentHandler(type.split(";")[0].trim());
      if (h != null) return h.getContent(c);
    }
    return c.getInputStream();
  }
  @SuppressWarnings("rawtypes")
  public static Object URLConnection_getContent(java.net.URLConnection c, Class[] classes) throws java.io.IOException {
    Object content = URLConnection_getContent(c);
    for (Class k : classes) if (k.isInstance(content)) return content;
    return null;
  }
  public static long URLConnection_getContentLengthLong(java.net.URLConnection c) { return URLConnection_getHeaderFieldLong(c, "content-length", -1); }
  public static long URLConnection_getHeaderFieldLong(java.net.URLConnection c, String name, long Default) {
    String value = c.getHeaderField(name);
    try { return value == null ? Default : Long.parseLong(value.trim()); } catch (NumberFormatException e) { return Default; }
  }
  public static java.security.Permission URLConnection_getPermission(java.net.URLConnection c) { return new a2w.jdk.security.AllPermission(); }
  public static java.security.Permission HttpURLConnection_getPermission(java.net.HttpURLConnection c) {
    java.net.URL u = c.getURL();
    int port = u.getPort() != -1 ? u.getPort() : u.getDefaultPort();
    return new a2w.jdk.net.SocketPermission(u.getHost() + ":" + port, "connect");
  }
  public static void HttpURLConnection_setFixedLengthStreamingMode(java.net.HttpURLConnection c, long contentLength) {
    if (contentLength < 0) throw new IllegalArgumentException("invalid content length");
    c.setFixedLengthStreamingMode((int) Math.min(contentLength, Integer.MAX_VALUE));
  }
  public static boolean HttpURLConnection_usingProxy(java.net.HttpURLConnection c) { return false; }
  public static synchronized a2w.jdk.net.FileNameMap URLConnection_getFileNameMap() { return fileNameMap; }
  public static synchronized void URLConnection_setFileNameMap(a2w.jdk.net.FileNameMap map) { fileNameMap = map; }
  public static String URLConnection_guessContentTypeFromName(String fname) { return URLConnection_getFileNameMap().getContentTypeFor(fname); }
  public static synchronized void URLConnection_setContentHandlerFactory(a2w.jdk.net.ContentHandlerFactory fac) {
    if (contentHandlerFactory != null) throw new Error("factory already defined");
    contentHandlerFactory = fac;
  }
  /** the type from the stream's first bytes (it has to support mark and reset) */
  public static String URLConnection_guessContentTypeFromStream(java.io.InputStream is) throws java.io.IOException {
    if (!is.markSupported()) return null;
    is.mark(16);
    int[] c = new int[16];
    for (int i = 0; i < c.length; i++) c[i] = is.read();
    is.reset();
    if (c[0] == 0xCA && c[1] == 0xFE && c[2] == 0xBA && c[3] == 0xBE) return "application/java-vm";
    if (c[0] == 0xAC && c[1] == 0xED) return "application/x-java-serialized-object";
    if (c[0] == '<') {
      String head = new String(new char[] {(char) c[1], (char) c[2], (char) c[3], (char) c[4], (char) c[5]}).toLowerCase(java.util.Locale.ROOT);
      if (head.startsWith("?xml")) return "application/xml";
      if (head.startsWith("!") || head.startsWith("html") || head.startsWith("head") || head.startsWith("body") || head.startsWith("title")
          || head.startsWith("h1") || head.startsWith("!--")) return "text/html";
    }
    if (c[0] == 0xEF && c[1] == 0xBB && c[2] == 0xBF && c[3] == '<' && c[4] == '?' && c[5] == 'x') return "application/xml";
    if (c[0] == 'G' && c[1] == 'I' && c[2] == 'F' && c[3] == '8') return "image/gif";
    if (c[0] == '#' && c[1] == 'd' && c[2] == 'e' && c[3] == 'f') return "image/x-bitmap";
    if (c[0] == '!' && c[1] == ' ' && c[2] == 'X' && c[3] == 'P' && c[4] == 'M' && c[5] == '2') return "image/x-pixmap";
    if (c[0] == 137 && c[1] == 80 && c[2] == 78 && c[3] == 71 && c[4] == 13 && c[5] == 10 && c[6] == 26 && c[7] == 10) return "image/png";
    if (c[0] == 0xFF && c[1] == 0xD8 && c[2] == 0xFF) return "image/jpeg";
    if (c[0] == 'R' && c[1] == 'I' && c[2] == 'F' && c[3] == 'F') {
      if (c[8] == 'W' && c[9] == 'A' && c[10] == 'V' && c[11] == 'E') return "audio/x-wav";
      if (c[8] == 'W' && c[9] == 'E' && c[10] == 'B' && c[11] == 'P') return "image/webp";
    }
    if (c[0] == '.' && c[1] == 's' && c[2] == 'n' && c[3] == 'd') return "audio/basic";
    if (c[0] == '%' && c[1] == 'P' && c[2] == 'D' && c[3] == 'F') return "application/pdf";
    if (c[0] == 'B' && c[1] == 'M') return "image/bmp";
    return null;
  }
  /** Android's deprecated public constructor (URLDecoder has only static methods): TeaVM's own, private there */
  public static java.net.URLDecoder URLDecoder_new() { return Privileged.newURLDecoder(); }
  /** protected PrintWriter.clearError, which TeaVM's PrintWriter lacks: clears its private error flag */
  public static void PrintWriter_clearError(java.io.PrintWriter w) { Privileged.clearError(w); }
  public static String URLDecoder_decode(String s, java.nio.charset.Charset charset) {
    try { return java.net.URLDecoder.decode(s, charset.name()); } catch (java.io.UnsupportedEncodingException e) { throw new IllegalArgumentException(e); }
  }
  /** (a URLStreamHandler's) the host's address, or null when it does not resolve */
  public static a2w.jdk.net.InetAddress URLStreamHandler_getHostAddress(java.net.URLStreamHandler h, java.net.URL u) {
    String host = u.getHost();
    if (host == null || host.isEmpty()) return null;
    try { return a2w.jdk.net.InetAddress.getByName(host); } catch (a2w.jdk.net.UnknownHostException | SecurityException e) { return null; }
  }
  public static java.net.URLConnection URLStreamHandler_openConnection(java.net.URLStreamHandler h, java.net.URL u, a2w.jdk.net.Proxy p) throws java.io.IOException {
    throw new UnsupportedOperationException("Method not implemented.");
  }

  // ---- java.lang.System's security manager (Android: none, and none can be set)
  public static a2w.jdk.lang.SecurityManager System_getSecurityManager() { return null; }
  public static void System_setSecurityManager(a2w.jdk.lang.SecurityManager sm) { if (sm != null) throw new SecurityException(); }

  // ---- java.io and java.lang odds and ends
  /** File.toPath: the path TeaVM's file system gives for it */
  public static java.nio.file.Path File_toPath(java.io.File f) { return java.nio.file.Paths.get(f.getPath()); }
  /** FileOutputStream.getChannel and getFD: the app's and the framework's streams are a2w.jdk.ctor.FileOutputStream */
  public static a2w.jdk.nio.channels.FileChannel FileOutputStream_getChannel(java.io.FileOutputStream s) {
    if (s instanceof a2w.jdk.ctor.FileOutputStream) return ((a2w.jdk.ctor.FileOutputStream) s).channel();
    throw new UnsupportedOperationException("FileOutputStream.getChannel: a stream the runtime did not open");
  }
  public static a2w.jdk.FileDescriptor FileOutputStream_getFD(java.io.FileOutputStream s) throws java.io.IOException {
    if (s instanceof a2w.jdk.ctor.FileOutputStream) return ((a2w.jdk.ctor.FileOutputStream) s).fd();
    return new a2w.jdk.FileDescriptor();
  }
  /** an app has no console (as on a device) */
  public static a2w.jdk.io.Console System_console() { return null; }
  /** an app has no channel inherited from the process that started it */
  public static java.nio.channels.Channel System_inheritedChannel() { return null; }
  /** finalizers do not run at exit on the page (nor, in practice, on ART) */
  public static void System_runFinalizersOnExit(boolean value) {}
  public static void Runtime_runFinalizersOnExit(boolean value) {}

  /** new String(ascii, hibyte[, offset, count]): each character is hibyte's low eight bits over a byte's */
  public static String String_new(byte[] ascii, int hibyte) { return String_new(ascii, hibyte, 0, ascii.length); }
  public static String String_new(byte[] ascii, int hibyte, int offset, int count) {
    if (offset < 0 || count < 0 || offset > ascii.length - count)
      throw new StringIndexOutOfBoundsException("offset " + offset + ", count " + count + ", length " + ascii.length);
    char[] v = new char[count];
    int hi = (hibyte & 0xff) << 8;
    for (int i = 0; i < count; i++) v[i] = (char) (hi | ascii[offset + i] & 0xff);
    return new String(v);
  }

  /** Float.floatToFloat16: IEEE 754 binary16, rounded to nearest (ties to even); NaN stays NaN with its sign */
  public static short Float_floatToFloat16(float f) {
    int bits = Float.floatToRawIntBits(f);
    int sign = bits >>> 16 & 0x8000;
    int abs = bits & 0x7fffffff, e = abs >>> 23, mant = abs & 0x7fffff;
    if (e == 0xff) {
      if (mant == 0) return (short) (sign | 0x7c00);
      int m = mant >>> 13;
      return (short) (sign | 0x7c00 | (m == 0 ? 0x200 : m));
    }
    if (abs >= 0x477ff000) return (short) (sign | 0x7c00);   // 65520 and above round to infinity
    if (e >= 113) {   // a normal binary16
      int h = (e - 112) << 10 | mant >>> 13, rest = mant & 0x1fff;
      if (rest > 0x1000 || rest == 0x1000 && (h & 1) != 0) h++;
      return (short) (sign | h);
    }
    if (e == 0) return (short) sign;   // float subnormals are far below binary16's smallest
    int m = mant | 0x800000, shift = 126 - e;
    if (shift > 31) return (short) sign;
    int h = m >>> shift, rest = m & ((1 << shift) - 1), half = 1 << (shift - 1);
    if (rest > half || rest == half && (h & 1) != 0) h++;
    return (short) (sign | h);
  }
  /** Float.float16ToFloat: binary16 widened exactly */
  public static float Float_float16ToFloat(short h) {
    int sign = (h & 0x8000) << 16, e = h >>> 10 & 0x1f, m = h & 0x3ff;
    if (e == 0) {
      float v = m * 0x1p-24f;
      return sign != 0 ? -v : v;
    }
    if (e == 31) return Float.intBitsToFloat(sign | 0x7f800000 | m << 13);
    return Float.intBitsToFloat(sign | (e + 112) << 23 | m << 13);
  }

  // ---- java.util
  /** Collection.parallelStream (on any collection, through Link's supertype lookup): sequential, which the contract
   *  allows ("possibly parallel") */
  public static <E> java.util.stream.Stream<E> Collection_parallelStream(java.util.Collection<E> c) { return c.stream(); }
  public static String Currency_getNumericCodeAsString(java.util.Currency c) {
    int n = c.getNumericCode();
    return n < 10 ? "00" + n : n < 100 ? "0" + n : Integer.toString(n);
  }
  public static <E> java.util.Iterator<E> Enumeration_asIterator(java.util.Enumeration<E> e) {
    return new java.util.Iterator<E>() {
      public boolean hasNext() { return e.hasMoreElements(); }
      public E next() { return e.nextElement(); }
    };
  }
  public static java.util.Spliterator.OfInt Spliterator_OfInt_trySplit(java.util.Spliterator.OfInt s) { return (java.util.Spliterator.OfInt) ((java.util.Spliterator<Integer>) s).trySplit(); }
  public static java.util.Spliterator.OfLong Spliterator_OfLong_trySplit(java.util.Spliterator.OfLong s) { return (java.util.Spliterator.OfLong) ((java.util.Spliterator<Long>) s).trySplit(); }
  public static java.util.Spliterator.OfDouble Spliterator_OfDouble_trySplit(java.util.Spliterator.OfDouble s) { return (java.util.Spliterator.OfDouble) ((java.util.Spliterator<Double>) s).trySplit(); }
  public static <S> java.util.Optional<S> ServiceLoader_findFirst(java.util.ServiceLoader<S> l) {
    java.util.Iterator<S> it = l.iterator();
    return it.hasNext() ? java.util.Optional.of(it.next()) : java.util.Optional.empty();
  }
  /** the providers, each made already (TeaVM instantiates them when the loader is iterated) */
  public static <S> java.util.stream.Stream<a2w.jdk.util.ServiceLoader$Provider<S>> ServiceLoader_stream(java.util.ServiceLoader<S> l) {
    java.util.List<a2w.jdk.util.ServiceLoader$Provider<S>> out = new java.util.ArrayList<>();
    for (S s : l) {
      out.add(new a2w.jdk.util.ServiceLoader$Provider<S>() {
        @SuppressWarnings("unchecked") public Class<? extends S> type() { return (Class<? extends S>) s.getClass(); }
        public S get() { return s; }
      });
    }
    return out.stream();
  }
  public static <K, V> java.util.WeakHashMap<K, V> WeakHashMap_newWeakHashMap(int numMappings) {
    if (numMappings < 0) throw new IllegalArgumentException("Negative number of mappings: " + numMappings);
    return new java.util.WeakHashMap<>((int) Math.ceil(numMappings / 0.75));
  }
  // Formatter's file and charset constructors (a final class: Link.factoryNew)
  private static java.util.Locale formatLocale() { return Locale_getDefault(a2w.jdk.util.Locale$Category.FORMAT); }
  private static java.nio.charset.Charset formatterCharset(String csn) throws java.io.UnsupportedEncodingException {
    java.util.Objects.requireNonNull(csn, "charsetName");
    try {
      return java.nio.charset.Charset.forName(csn);
    } catch (java.nio.charset.IllegalCharsetNameException | java.nio.charset.UnsupportedCharsetException e) {
      throw new java.io.UnsupportedEncodingException(csn);
    }
  }
  private static java.util.Formatter formatterTo(java.io.OutputStream os, java.nio.charset.Charset cs, java.util.Locale l) {
    return new java.util.Formatter(new java.io.BufferedWriter(new java.io.OutputStreamWriter(os, cs)), l);
  }
  public static java.util.Formatter Formatter_new(String fileName) throws java.io.FileNotFoundException {
    return formatterTo(new java.io.FileOutputStream(fileName), java.nio.charset.Charset.defaultCharset(), formatLocale());
  }
  public static java.util.Formatter Formatter_new(String fileName, String csn) throws java.io.FileNotFoundException, java.io.UnsupportedEncodingException {
    return Formatter_new(fileName, csn, formatLocale());
  }
  public static java.util.Formatter Formatter_new(String fileName, String csn, java.util.Locale l) throws java.io.FileNotFoundException, java.io.UnsupportedEncodingException {
    java.nio.charset.Charset cs = formatterCharset(csn);
    return formatterTo(new java.io.FileOutputStream(fileName), cs, l);
  }
  public static java.util.Formatter Formatter_new(String fileName, java.nio.charset.Charset charset, java.util.Locale l) throws java.io.IOException {
    java.util.Objects.requireNonNull(charset, "charset");
    return formatterTo(new java.io.FileOutputStream(fileName), charset, l);
  }
  public static java.util.Formatter Formatter_new(java.io.File file) throws java.io.FileNotFoundException {
    return formatterTo(new java.io.FileOutputStream(file), java.nio.charset.Charset.defaultCharset(), formatLocale());
  }
  public static java.util.Formatter Formatter_new(java.io.File file, String csn) throws java.io.FileNotFoundException, java.io.UnsupportedEncodingException {
    return Formatter_new(file, csn, formatLocale());
  }
  public static java.util.Formatter Formatter_new(java.io.File file, String csn, java.util.Locale l) throws java.io.FileNotFoundException, java.io.UnsupportedEncodingException {
    java.nio.charset.Charset cs = formatterCharset(csn);
    return formatterTo(new java.io.FileOutputStream(file), cs, l);
  }
  public static java.util.Formatter Formatter_new(java.io.File file, java.nio.charset.Charset charset, java.util.Locale l) throws java.io.IOException {
    java.util.Objects.requireNonNull(charset, "charset");
    return formatterTo(new java.io.FileOutputStream(file), charset, l);
  }
  public static java.util.Formatter Formatter_new(java.io.OutputStream os, java.nio.charset.Charset charset, java.util.Locale l) {
    java.util.Objects.requireNonNull(charset, "charset");
    return formatterTo(os, charset, l);
  }
  // Locale's RFC 4647 matching (a2w.jdk.util.LocaleMatch)
  public static java.util.List<java.util.Locale> Locale_filter(java.util.List<a2w.jdk.util.Locale$LanguageRange> ranges, java.util.Collection<java.util.Locale> locales) {
    return a2w.jdk.util.LocaleMatch.filter(ranges, locales, a2w.jdk.util.Locale$FilteringMode.AUTOSELECT_FILTERING);
  }
  public static java.util.List<java.util.Locale> Locale_filter(java.util.List<a2w.jdk.util.Locale$LanguageRange> ranges, java.util.Collection<java.util.Locale> locales, a2w.jdk.util.Locale$FilteringMode mode) {
    return a2w.jdk.util.LocaleMatch.filter(ranges, locales, mode);
  }
  public static java.util.List<String> Locale_filterTags(java.util.List<a2w.jdk.util.Locale$LanguageRange> ranges, java.util.Collection<String> tags) {
    return a2w.jdk.util.LocaleMatch.filterTags(ranges, tags, a2w.jdk.util.Locale$FilteringMode.AUTOSELECT_FILTERING);
  }
  public static java.util.List<String> Locale_filterTags(java.util.List<a2w.jdk.util.Locale$LanguageRange> ranges, java.util.Collection<String> tags, a2w.jdk.util.Locale$FilteringMode mode) {
    return a2w.jdk.util.LocaleMatch.filterTags(ranges, tags, mode);
  }
  public static java.util.Locale Locale_lookup(java.util.List<a2w.jdk.util.Locale$LanguageRange> ranges, java.util.Collection<java.util.Locale> locales) {
    return a2w.jdk.util.LocaleMatch.lookup(ranges, locales);
  }
  public static String Locale_lookupTag(java.util.List<a2w.jdk.util.Locale$LanguageRange> ranges, java.util.Collection<String> tags) {
    return a2w.jdk.util.LocaleMatch.lookupTag(ranges, tags);
  }
  // ---- java.math: BigInteger from part of an array, sqrtAndRemainder, BigDecimal.sqrt
  public static java.math.BigInteger BigInteger_new(byte[] val, int off, int len) {
    if (val.length == 0) throw new NumberFormatException("Zero length BigInteger");
    checkFromIndexSize(off, len, val.length);
    if (len == 0) return java.math.BigInteger.ZERO;
    return new java.math.BigInteger(java.util.Arrays.copyOfRange(val, off, off + len));
  }
  public static java.math.BigInteger BigInteger_new(int signum, byte[] magnitude, int off, int len) {
    if (signum < -1 || signum > 1) throw new NumberFormatException("Invalid signum value");
    checkFromIndexSize(off, len, magnitude.length);
    byte[] m = java.util.Arrays.copyOfRange(magnitude, off, off + len);
    boolean zero = true;
    for (byte b : m) if (b != 0) { zero = false; break; }
    if (zero) return java.math.BigInteger.ZERO;
    if (signum == 0) throw new NumberFormatException("signum-magnitude mismatch");
    return new java.math.BigInteger(signum, m);
  }
  private static void checkFromIndexSize(int off, int len, int length) {
    if ((off | len) < 0 || len > length - off) throw new IndexOutOfBoundsException("Range [" + off + ", " + off + " + " + len + ") out of bounds for length " + length);
  }
  public static java.math.BigInteger[] BigInteger_sqrtAndRemainder(java.math.BigInteger b) {
    java.math.BigInteger s = b.sqrt();
    return new java.math.BigInteger[] {s, b.subtract(s.multiply(s))};
  }
  /**
   * The square root rounded to mc: the integer square root of the unscaled value with enough digits (two more than
   * the precision) and a sticky digit for an inexact result, then the scale nearest this.scale()/2.
   */
  public static java.math.BigDecimal BigDecimal_sqrt(java.math.BigDecimal x, java.math.MathContext mc) {
    int sig = x.signum();
    if (sig < 0) throw new ArithmeticException("Attempted square root of negative BigDecimal");
    int preferred = x.scale() / 2;
    if (sig == 0) return java.math.BigDecimal.valueOf(0L, preferred);
    int prec = mc.getPrecision();
    java.math.BigInteger u = x.unscaledValue();
    int sc = x.scale();
    int t = prec > 0 ? Math.max(0, 2 * (prec + 2) - x.precision()) : 0;
    if (((sc + t) & 1) != 0) t++;
    java.math.BigInteger n = u.multiply(java.math.BigInteger.TEN.pow(t));
    java.math.BigInteger s = n.sqrt();
    boolean exactRoot = s.multiply(s).equals(n);
    int rscale = (sc + t) / 2;
    java.math.BigDecimal r;
    if (prec == 0) {
      if (!exactRoot) throw new ArithmeticException("Computed square root not exact.");
      r = new java.math.BigDecimal(s, rscale);
    } else {
      java.math.BigInteger d = s.multiply(java.math.BigInteger.TEN);
      try {
        r = new java.math.BigDecimal(exactRoot ? d : d.add(java.math.BigInteger.ONE), rscale + 1).round(mc);
      } catch (ArithmeticException e) {   // RoundingMode.UNNECESSARY
        throw new ArithmeticException("Computed square root not exact.");
      }
    }
    // the scale nearest the preferred one, exact or not
    if (r.scale() != preferred)
      r = r.stripTrailingZeros().add(java.math.BigDecimal.valueOf(0L, preferred), new java.math.MathContext(prec, java.math.RoundingMode.UNNECESSARY));
    return r;
  }

  // ---- org.json (the bundled library predates JSONObject.append)
  public static org.json.JSONObject JSONObject_append(org.json.JSONObject o, String name, Object value) throws org.json.JSONException {
    if (name == null) throw new org.json.JSONException("Names must be non-null");
    Object current = o.opt(name);
    org.json.JSONArray array;
    if (current instanceof org.json.JSONArray) {
      array = (org.json.JSONArray) current;
    } else if (current == null) {
      array = new org.json.JSONArray();
      o.put(name, array);
    } else {
      throw new org.json.JSONException("Key " + name + " is not a JSONArray");
    }
    if (value instanceof Number) {
      double d = ((Number) value).doubleValue();
      if (Double.isInfinite(d) || Double.isNaN(d)) throw new org.json.JSONException("Forbidden numeric value: " + value);
    }
    array.put(value);
    return o;
  }
  // ---- java.time: what Java 9 to 17 added (TeaVM's java.time is the ThreeTen backport)
  public static java.time.Clock Clock_tickMillis(java.time.ZoneId zone) {
    return java.time.Clock.tick(java.time.Clock.system(zone), java.time.Duration.ofMillis(1));
  }
  public static java.util.stream.Stream<java.time.LocalDate> LocalDate_datesUntil(java.time.LocalDate start, java.time.LocalDate end) {
    long from = start.toEpochDay(), to = end.toEpochDay();
    if (to < from) throw new IllegalArgumentException(end + " < " + start);
    return java.util.stream.LongStream.range(from, to).mapToObj(java.time.LocalDate::ofEpochDay);
  }
  /** start, start + step, start + 2 * step, ... before end (after it for a negative step) */
  public static java.util.stream.Stream<java.time.LocalDate> LocalDate_datesUntil(final java.time.LocalDate start, final java.time.LocalDate end,
      java.time.Period step) {
    final long months = step.toTotalMonths(), days = step.getDays();
    if ((months < 0 && days > 0) || (months > 0 && days < 0)) throw new IllegalArgumentException("period months and days are of opposite sign");
    if (months == 0 && days == 0) throw new IllegalArgumentException("step is zero");
    final boolean up = months > 0 || days > 0;
    if (up ? end.isBefore(start) : end.isAfter(start)) throw new IllegalArgumentException(end + (up ? " < " : " > ") + start);
    java.util.Iterator<java.time.LocalDate> it = new java.util.Iterator<java.time.LocalDate>() {
      long k;
      java.time.LocalDate next = start;
      @Override public boolean hasNext() { return next != null && (up ? next.isBefore(end) : next.isAfter(end)); }
      @Override public java.time.LocalDate next() {
        if (!hasNext()) throw new java.util.NoSuchElementException();
        java.time.LocalDate r = next;
        k++;
        try {
          next = start.plusMonths(Math.multiplyExact(months, k)).plusDays(Math.multiplyExact(days, k));
        } catch (ArithmeticException | java.time.DateTimeException e) {
          next = null;   // past the supported range: the end
        }
        return r;
      }
    };
    return java.util.stream.StreamSupport.stream(java.util.Spliterators.spliteratorUnknownSize(it,
        java.util.Spliterator.ORDERED | java.util.Spliterator.IMMUTABLE | java.util.Spliterator.NONNULL | java.util.Spliterator.DISTINCT), false);
  }
  public static java.time.LocalDate LocalDate_ofInstant(java.time.Instant instant, java.time.ZoneId zone) {
    java.util.Objects.requireNonNull(instant, "instant");
    java.util.Objects.requireNonNull(zone, "zone");
    return java.time.LocalDateTime.ofInstant(instant, zone).toLocalDate();
  }
  public static java.time.LocalTime LocalTime_ofInstant(java.time.Instant instant, java.time.ZoneId zone) {
    java.util.Objects.requireNonNull(instant, "instant");
    java.util.Objects.requireNonNull(zone, "zone");
    return java.time.LocalDateTime.ofInstant(instant, zone).toLocalTime();
  }
  public static long LocalDate_toEpochSecond(java.time.LocalDate d, java.time.LocalTime time, java.time.ZoneOffset offset) {
    java.util.Objects.requireNonNull(time, "time");
    java.util.Objects.requireNonNull(offset, "offset");
    return java.time.LocalDateTime.of(d, time).toEpochSecond(offset);
  }
  public static long LocalTime_toEpochSecond(java.time.LocalTime t, java.time.LocalDate date, java.time.ZoneOffset offset) {
    java.util.Objects.requireNonNull(date, "date");
    java.util.Objects.requireNonNull(offset, "offset");
    return java.time.LocalDateTime.of(date, t).toEpochSecond(offset);
  }
  public static long OffsetTime_toEpochSecond(java.time.OffsetTime t, java.time.LocalDate date) {
    java.util.Objects.requireNonNull(date, "date");
    return java.time.LocalDateTime.of(date, t.toLocalTime()).toEpochSecond(t.getOffset());
  }
  public static java.time.chrono.IsoChronology Period_getChronology(java.time.Period p) { return java.time.chrono.IsoChronology.INSTANCE; }
  public static java.time.Period IsoChronology_period(java.time.chrono.IsoChronology c, int years, int months, int days) {
    return java.time.Period.of(years, months, days);
  }
  /** seconds from the epoch of a local date and time in this calendar at an offset */
  public static long Chronology_epochSecond(java.time.chrono.Chronology c, int prolepticYear, int month, int dayOfMonth, int hour, int minute,
      int second, java.time.ZoneOffset zoneOffset) {
    java.util.Objects.requireNonNull(zoneOffset, "zoneOffset");
    java.time.temporal.ChronoField.HOUR_OF_DAY.checkValidValue(hour);
    java.time.temporal.ChronoField.MINUTE_OF_HOUR.checkValidValue(minute);
    java.time.temporal.ChronoField.SECOND_OF_MINUTE.checkValidValue(second);
    long day = c.date(prolepticYear, month, dayOfMonth).toEpochDay();
    return Math.addExact(Math.multiplyExact(day, 86400L), hour * 3600L + minute * 60L + second - zoneOffset.getTotalSeconds());
  }
  public static long Chronology_epochSecond(java.time.chrono.Chronology c, java.time.chrono.Era era, int yearOfEra, int month, int dayOfMonth,
      int hour, int minute, int second, java.time.ZoneOffset zoneOffset) {
    java.util.Objects.requireNonNull(era, "era");
    return Chronology_epochSecond(c, c.prolepticYear(era, yearOfEra), month, dayOfMonth, hour, minute, second, zoneOffset);
  }
  public static long IsoChronology_epochSecond(java.time.chrono.IsoChronology c, int prolepticYear, int month, int dayOfMonth, int hour,
      int minute, int second, java.time.ZoneOffset zoneOffset) {
    return Chronology_epochSecond(c, prolepticYear, month, dayOfMonth, hour, minute, second, zoneOffset);
  }
  public static java.time.chrono.HijrahDate HijrahDate_withVariant(java.time.chrono.HijrahDate d, java.time.chrono.HijrahChronology chrono) {
    if (d.getChronology().equals(chrono)) return d;
    int y = d.get(java.time.temporal.ChronoField.YEAR), m = d.get(java.time.temporal.ChronoField.MONTH_OF_YEAR);
    int day = Math.min(d.get(java.time.temporal.ChronoField.DAY_OF_MONTH), chrono.date(y, m, 1).lengthOfMonth());
    return chrono.date(y, m, day);
  }
  /** the formatter in the locale, with the calendar and numbering system its Unicode extensions ask for */
  public static java.time.format.DateTimeFormatter DateTimeFormatter_localizedBy(java.time.format.DateTimeFormatter f, java.util.Locale locale) {
    if (f.getLocale().equals(locale)) return f;
    java.time.format.DateTimeFormatter r = f.withLocale(locale);
    String ca = locale.getUnicodeLocaleType("ca");
    if (ca != null) {
      try {
        r = r.withChronology(java.time.chrono.Chronology.ofLocale(locale));
      } catch (java.time.DateTimeException e) {
        // a calendar java.time does not have: the formatter's own
      }
    }
    if (locale.getUnicodeLocaleType("nu") != null) r = r.withDecimalStyle(java.time.format.DecimalStyle.of(locale));
    return r;
  }
  /** java.time here has no generic zone names: the specific (standard or daylight) names */
  public static java.time.format.DateTimeFormatterBuilder DateTimeFormatterBuilder_appendGenericZoneText(java.time.format.DateTimeFormatterBuilder b,
      java.time.format.TextStyle style) {
    return b.appendZoneText(style);
  }
  public static java.time.format.DateTimeFormatterBuilder DateTimeFormatterBuilder_appendGenericZoneText(java.time.format.DateTimeFormatterBuilder b,
      java.time.format.TextStyle style, java.util.Set<java.time.ZoneId> preferredZones) {
    return b.appendZoneText(style, preferredZones);
  }
  public static java.time.temporal.TemporalAdjuster TemporalAdjusters_ofDateAdjuster(final java.util.function.UnaryOperator<java.time.LocalDate> f) {
    java.util.Objects.requireNonNull(f, "dateBasedAdjuster");
    return t -> t.with(f.apply(java.time.LocalDate.from(t)));
  }

  // ---- java.util.concurrent, java.util.jar, java.lang.System.in
  public static int Flow_defaultBufferSize() { return 256; }
  /** an entry's signers once its data has been read and verified (entries of a2w.jdk.util.jar.JarFile and
   *  JarInputStream; null for others, as for an unsigned entry) */
  public static a2w.jdk.security.cert.Certificate[] JarEntry_getCertificates(java.util.jar.JarEntry e) {
    return a2w.jdk.util.jar.JarFile.a2w$certificates(e);
  }
  public static a2w.jdk.security.CodeSigner[] JarEntry_getCodeSigners(java.util.jar.JarEntry e) {
    return a2w.jdk.util.jar.JarFile.a2w$codeSigners(e);
  }
  public static String JarEntry_getRealName(java.util.jar.JarEntry e) { return a2w.jdk.util.jar.JarFile.a2w$realName(e); }
  public static a2w.jdk.lang.Runtime$Version Runtime_version() { return a2w.jdk.lang.Runtime$Version.RUNTIME; }

  // ---- java.util.zip: ZipEntry's times from its extra fields, the ByteBuffer and flush members TeaVM's classes lack
  /** {mtime, atime, ctime} in milliseconds (null where absent) of the extended timestamp (0x5455) or NTFS (0x000a)
   *  extra field */
  private static Long[] zipTimes(java.util.zip.ZipEntry e) {
    Long[] t = new Long[3];
    byte[] x = e.getExtra();
    if (x == null) return t;
    for (int i = 0; i + 4 <= x.length; ) {
      int tag = (x[i] & 0xff) | (x[i + 1] & 0xff) << 8, sz = (x[i + 2] & 0xff) | (x[i + 3] & 0xff) << 8;
      int d = i + 4;
      if (d + sz > x.length) break;
      if (tag == 0x5455 && sz >= 1) {
        int flags = x[d] & 0xff, q = d + 1;
        for (int k = 0; k < 3; k++) {
          if ((flags & (1 << k)) == 0) continue;
          if (q + 4 > d + sz) break;
          t[k] = (((x[q] & 0xff) | (x[q + 1] & 0xff) << 8 | (x[q + 2] & 0xff) << 16 | (long) (x[q + 3] & 0xff) << 24)) * 1000L;
          q += 4;
        }
        return t;
      }
      if (tag == 0x000a && sz >= 32) {
        int q = d + 4;
        while (q + 4 <= d + sz) {
          int at = (x[q] & 0xff) | (x[q + 1] & 0xff) << 8, as = (x[q + 2] & 0xff) | (x[q + 3] & 0xff) << 8;
          if (at == 0x0001 && as == 24 && q + 28 <= d + sz) {
            for (int k = 0; k < 3; k++) {
              long v = 0;
              for (int b = 7; b >= 0; b--) v = v << 8 | (x[q + 4 + k * 8 + b] & 0xff);
              // 100 ns units since 1601-01-01
              t[k] = v / 10_000L - 11_644_473_600_000L;
            }
            break;
          }
          q += 4 + as;
        }
      }
      i = d + sz;
    }
    return t;
  }
  /** the entry's extra fields with the extended timestamp field (0x5455) set to these times (null: left out) */
  private static java.util.zip.ZipEntry setZipTimes(java.util.zip.ZipEntry e, Long[] t) {
    java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
    byte[] x = e.getExtra();
    if (x != null) {
      for (int i = 0; i + 4 <= x.length; ) {
        int tag = (x[i] & 0xff) | (x[i + 1] & 0xff) << 8, sz = (x[i + 2] & 0xff) | (x[i + 3] & 0xff) << 8;
        if (i + 4 + sz > x.length) break;
        if (tag != 0x5455) o.write(x, i, 4 + sz);
        i += 4 + sz;
      }
    }
    int flags = 0, n = 0;
    for (int k = 0; k < 3; k++) if (t[k] != null) { flags |= 1 << k; n++; }
    if (flags != 0) {
      int sz = 1 + 4 * n;
      o.write(0x55); o.write(0x54); o.write(sz); o.write(0); o.write(flags);
      for (int k = 0; k < 3; k++) {
        if (t[k] == null) continue;
        long v = Math.floorDiv(t[k], 1000L);
        o.write((int) v); o.write((int) (v >> 8)); o.write((int) (v >> 16)); o.write((int) (v >> 24));
      }
    }
    e.setExtra(o.size() == 0 ? null : o.toByteArray());
    return e;
  }
  public static java.nio.file.attribute.FileTime ZipEntry_getLastModifiedTime(java.util.zip.ZipEntry e) {
    Long m = zipTimes(e)[0];
    if (m != null) return java.nio.file.attribute.FileTime.fromMillis(m);
    long t = e.getTime();
    return t == -1 ? null : java.nio.file.attribute.FileTime.fromMillis(t);
  }
  public static java.nio.file.attribute.FileTime ZipEntry_getLastAccessTime(java.util.zip.ZipEntry e) {
    Long a = zipTimes(e)[1];
    return a == null ? null : java.nio.file.attribute.FileTime.fromMillis(a);
  }
  public static java.nio.file.attribute.FileTime ZipEntry_getCreationTime(java.util.zip.ZipEntry e) {
    Long c = zipTimes(e)[2];
    return c == null ? null : java.nio.file.attribute.FileTime.fromMillis(c);
  }
  public static java.util.zip.ZipEntry ZipEntry_setLastModifiedTime(java.util.zip.ZipEntry e, java.nio.file.attribute.FileTime time) {
    java.util.Objects.requireNonNull(time, "lastModifiedTime");
    e.setTime(time.toMillis());
    Long[] t = zipTimes(e);
    if (t[0] == null && t[1] == null && t[2] == null) return e;
    t[0] = time.toMillis();
    return setZipTimes(e, t);
  }
  public static java.util.zip.ZipEntry ZipEntry_setLastAccessTime(java.util.zip.ZipEntry e, java.nio.file.attribute.FileTime time) {
    Long[] t = zipTimes(e);
    t[1] = java.util.Objects.requireNonNull(time, "lastAccessTime").toMillis();
    if (t[0] == null && e.getTime() != -1) t[0] = e.getTime();
    return setZipTimes(e, t);
  }
  public static java.util.zip.ZipEntry ZipEntry_setCreationTime(java.util.zip.ZipEntry e, java.nio.file.attribute.FileTime time) {
    Long[] t = zipTimes(e);
    t[2] = java.util.Objects.requireNonNull(time, "creationTime").toMillis();
    if (t[0] == null && e.getTime() != -1) t[0] = e.getTime();
    return setZipTimes(e, t);
  }
  public static void Checksum_update(java.util.zip.Checksum c, byte[] b) { c.update(b, 0, b.length); }
  /** the buffer's remaining bytes; its position ends at its limit */
  public static void Checksum_update(java.util.zip.Checksum c, java.nio.ByteBuffer buffer) {
    int n = buffer.remaining();
    if (n <= 0) return;
    if (buffer.hasArray()) {
      c.update(buffer.array(), buffer.arrayOffset() + buffer.position(), n);
      buffer.position(buffer.limit());
      return;
    }
    byte[] b = new byte[Math.min(n, 4096)];
    while (buffer.hasRemaining()) {
      int k = Math.min(b.length, buffer.remaining());
      buffer.get(b, 0, k);
      c.update(b, 0, k);
    }
  }
  public static void CRC32_update(java.util.zip.CRC32 c, java.nio.ByteBuffer buffer) { Checksum_update(c, buffer); }
  public static void Adler32_update(java.util.zip.Adler32 c, java.nio.ByteBuffer buffer) { Checksum_update(c, buffer); }
  private static byte[] remainingBytes(java.nio.ByteBuffer b) {
    byte[] r = new byte[b.remaining()];
    b.duplicate().get(r);
    return r;
  }
  /**
   * The input is the buffer's remaining bytes, copied (TeaVM's inflater and deflater take arrays): the buffer's
   * position moves on as inflate and deflate calls consume them (the next ByteBuffer call on the same inflater or
   * deflater, or getRemaining, tells how far).
   */
  private static final a2w.jdk.util.WeakIdentityMap<Object, java.nio.ByteBuffer> pendingInput = new a2w.jdk.util.WeakIdentityMap<>();
  private static void consumed(Object z, int remaining) {
    java.nio.ByteBuffer b = pendingInput.get(z);
    if (b == null) return;
    b.position(b.limit() - remaining);
    if (remaining == 0) pendingInput.put(z, null);
  }
  public static void Inflater_setInput(java.util.zip.Inflater inf, java.nio.ByteBuffer input) {
    inf.setInput(remainingBytes(input));
    pendingInput.put(inf, input);
  }
  public static void Inflater_setDictionary(java.util.zip.Inflater inf, java.nio.ByteBuffer dictionary) {
    byte[] d = remainingBytes(dictionary);
    inf.setDictionary(d);
    dictionary.position(dictionary.limit());
  }
  public static int Inflater_inflate(java.util.zip.Inflater inf, java.nio.ByteBuffer output) throws java.util.zip.DataFormatException {
    if (output.isReadOnly()) throw new java.nio.ReadOnlyBufferException();
    byte[] b = new byte[output.remaining()];
    int n = inf.inflate(b, 0, b.length);
    output.put(b, 0, n);
    consumed(inf, inf.getRemaining());
    return n;
  }
  public static void Deflater_setInput(java.util.zip.Deflater def, java.nio.ByteBuffer input) {
    byte[] b = remainingBytes(input);
    def.setInput(b);
    pendingInput.put(def, input);
    deflaterInput.put(def, b.length);
  }
  private static final a2w.jdk.util.WeakIdentityMap<Object, Integer> deflaterInput = new a2w.jdk.util.WeakIdentityMap<>();
  private static void deflaterConsumed(java.util.zip.Deflater def, long readBefore) {
    Integer total = deflaterInput.get(def);
    java.nio.ByteBuffer b = pendingInput.get(def);
    if (total == null || b == null) return;
    int used = (int) (def.getBytesRead() - readBefore);
    b.position(Math.min(b.limit(), b.position() + used));
    if (!b.hasRemaining()) { pendingInput.put(def, null); deflaterInput.put(def, null); }
  }
  public static void Deflater_setDictionary(java.util.zip.Deflater def, java.nio.ByteBuffer dictionary) {
    def.setDictionary(remainingBytes(dictionary));
    dictionary.position(dictionary.limit());
  }
  public static int Deflater_deflate(java.util.zip.Deflater def, java.nio.ByteBuffer output) { return Deflater_deflate(def, output, java.util.zip.Deflater.NO_FLUSH); }
  public static int Deflater_deflate(java.util.zip.Deflater def, java.nio.ByteBuffer output, int flush) {
    if (output.isReadOnly()) throw new java.nio.ReadOnlyBufferException();
    byte[] b = new byte[output.remaining()];
    long before = def.getBytesRead();
    int n = Deflater_deflate(def, b, 0, b.length, flush);
    output.put(b, 0, n);
    deflaterConsumed(def, before);
    return n;
  }
  /**
   * deflate with a flush mode: NO_FLUSH is TeaVM's deflate; SYNC_FLUSH and FULL_FLUSH go to its inflater's own
   * (package-private there) flushing deflate, whose "no progress" result (zlib's Z_BUF_ERROR: nothing more to flush)
   * is 0 bytes here, as the JDK's is.
   */
  public static int Deflater_deflate(java.util.zip.Deflater def, byte[] b, int off, int len, int flush) {
    java.util.Objects.checkFromIndexSize(off, len, b.length);
    if (flush == java.util.zip.Deflater.NO_FLUSH) return def.deflate(b, off, len);
    if (flush != java.util.zip.Deflater.SYNC_FLUSH && flush != java.util.zip.Deflater.FULL_FLUSH) throw new IllegalArgumentException();
    if (def.finished() || len == 0) return 0;
    try {
      return def.deflate(b, off, len, flush);
    } catch (IllegalStateException e) {
      throw e;
    } catch (RuntimeException e) {
      return 0;
    }
  }
  private static volatile java.io.InputStream stdin;
  /** System.in in app code (the linker sends its reads here): what System.setIn last set, else TeaVM's */
  public static java.io.InputStream System_in() {
    java.io.InputStream in = stdin;
    return in != null ? in : System.in;
  }
  public static void System_setIn(java.io.InputStream in) { stdin = in; }

  // ---------------------------------------------------------------- java.nio.file beyond TeaVM's (a2w.jdk.NioFiles)
  public static java.nio.file.Path Files_createLink(java.nio.file.Path link, java.nio.file.Path existing) throws java.io.IOException {
    return NioFiles.createLink(link, existing);
  }
  public static java.nio.file.Path Files_createSymbolicLink(java.nio.file.Path link, java.nio.file.Path target,
      java.nio.file.attribute.FileAttribute<?>[] attrs) throws java.io.IOException {
    return NioFiles.createSymbolicLink(link, target, attrs);
  }
  public static Object Files_getAttribute(java.nio.file.Path path, String attribute, java.nio.file.LinkOption[] options) throws java.io.IOException {
    return NioFiles.getAttribute(path, attribute, options);
  }
  public static a2w.jdk.nio.file.attribute.FileAttributeView Files_getFileAttributeView(java.nio.file.Path path, Class<?> type,
      java.nio.file.LinkOption[] options) {
    @SuppressWarnings("unchecked") Class<a2w.jdk.nio.file.attribute.FileAttributeView> t = (Class<a2w.jdk.nio.file.attribute.FileAttributeView>) type;
    return NioFiles.getFileAttributeView(path, t, options);
  }
  public static a2w.jdk.nio.file.FileStore Files_getFileStore(java.nio.file.Path path) throws java.io.IOException { return NioFiles.getFileStore(path); }
  public static a2w.jdk.nio.file.attribute.UserPrincipal Files_getOwner(java.nio.file.Path path, java.nio.file.LinkOption[] options) throws java.io.IOException {
    return NioFiles.getOwner(path, options);
  }
  public static java.util.Set<?> Files_getPosixFilePermissions(java.nio.file.Path path, java.nio.file.LinkOption[] options) throws java.io.IOException {
    return NioFiles.getPosixFilePermissions(path, options);
  }
  public static java.nio.channels.SeekableByteChannel Files_newByteChannel(java.nio.file.Path path, java.util.Set<?> options,
      java.nio.file.attribute.FileAttribute<?>[] attrs) throws java.io.IOException {
    @SuppressWarnings("unchecked") java.util.Set<? extends java.nio.file.OpenOption> o = (java.util.Set<? extends java.nio.file.OpenOption>) options;
    return NioFiles.newByteChannel(path, o, attrs);
  }
  public static java.nio.channels.SeekableByteChannel Files_newByteChannel(java.nio.file.Path path, java.nio.file.OpenOption[] options) throws java.io.IOException {
    java.util.Set<java.nio.file.OpenOption> o = new java.util.HashSet<>();
    java.util.Collections.addAll(o, options);
    return NioFiles.newByteChannel(path, o);
  }
  public static java.nio.file.DirectoryStream<?> Files_newDirectoryStream(java.nio.file.Path dir, String glob) throws java.io.IOException {
    return NioFiles.newDirectoryStream(dir, glob);
  }
  public static String Files_probeContentType(java.nio.file.Path path) { return NioFiles.probeContentType(path); }
  public static java.util.Map<?, ?> Files_readAttributes(java.nio.file.Path path, String attributes, java.nio.file.LinkOption[] options) throws java.io.IOException {
    return NioFiles.readAttributes(path, attributes, options);
  }
  /** (the linker sends the app's Files.readAttributes(path, type) here: TeaVM's knows only BasicFileAttributes) */
  public static java.nio.file.attribute.BasicFileAttributes Files_readAttributes(java.nio.file.Path path, Class<?> type,
      java.nio.file.LinkOption[] options) throws java.io.IOException {
    @SuppressWarnings("unchecked") Class<java.nio.file.attribute.BasicFileAttributes> t = (Class<java.nio.file.attribute.BasicFileAttributes>) type;
    return NioFiles.readAttributes(path, t, options);
  }
  public static java.nio.file.Path Files_setAttribute(java.nio.file.Path path, String attribute, Object value, java.nio.file.LinkOption[] options) throws java.io.IOException {
    NioFiles.setAttribute(path, attribute, value, options);
    return path;
  }
  public static java.nio.file.Path Files_setLastModifiedTime(java.nio.file.Path path, java.nio.file.attribute.FileTime time) throws java.io.IOException {
    return NioFiles.setLastModifiedTime(path, time);
  }
  public static java.nio.file.Path Files_setOwner(java.nio.file.Path path, a2w.jdk.nio.file.attribute.UserPrincipal owner) throws java.io.IOException {
    return NioFiles.setOwner(path, owner);
  }
  public static java.nio.file.Path Files_setPosixFilePermissions(java.nio.file.Path path, java.util.Set<?> perms) throws java.io.IOException {
    @SuppressWarnings("unchecked") java.util.Set<a2w.jdk.nio.file.attribute.PosixFilePermission> p = (java.util.Set<a2w.jdk.nio.file.attribute.PosixFilePermission>) perms;
    return NioFiles.setPosixFilePermissions(path, p);
  }
  public static Iterable<?> FileSystem_getFileStores(java.nio.file.FileSystem fs) { return NioFiles.getFileStores(fs); }
  public static a2w.jdk.nio.file.PathMatcher FileSystem_getPathMatcher(java.nio.file.FileSystem fs, String syntaxAndPattern) {
    return NioFiles.getPathMatcher(syntaxAndPattern);
  }
  public static a2w.jdk.nio.file.attribute.UserPrincipalLookupService FileSystem_getUserPrincipalLookupService(java.nio.file.FileSystem fs) {
    return NioFiles.lookupService();
  }
  public static a2w.jdk.nio.file.WatchService FileSystem_newWatchService(java.nio.file.FileSystem fs) { return NioFiles.newWatchService(fs); }
  public static a2w.jdk.nio.file.WatchKey Path_register(java.nio.file.Path path, a2w.jdk.nio.file.WatchService watcher,
      a2w.jdk.nio.file.WatchEvent.Kind<?>[] events) throws java.io.IOException {
    return NioFiles.register(path, watcher, events);
  }
  public static a2w.jdk.nio.file.WatchKey Path_register(java.nio.file.Path path, a2w.jdk.nio.file.WatchService watcher,
      a2w.jdk.nio.file.WatchEvent.Kind<?>[] events, a2w.jdk.nio.file.WatchEvent.Modifier[] modifiers) throws java.io.IOException {
    return NioFiles.register(path, watcher, events, modifiers);
  }
  public static void FileSystemProvider_createLink(java.nio.file.spi.FileSystemProvider p, java.nio.file.Path link, java.nio.file.Path existing) throws java.io.IOException {
    NioFiles.createLink(link, existing);
  }
  public static void FileSystemProvider_createSymbolicLink(java.nio.file.spi.FileSystemProvider p, java.nio.file.Path link, java.nio.file.Path target,
      java.nio.file.attribute.FileAttribute<?>[] attrs) throws java.io.IOException {
    NioFiles.createSymbolicLink(link, target, attrs);
  }
  public static a2w.jdk.nio.file.attribute.FileAttributeView FileSystemProvider_getFileAttributeView(java.nio.file.spi.FileSystemProvider p,
      java.nio.file.Path path, Class<?> type, java.nio.file.LinkOption[] options) {
    return Files_getFileAttributeView(path, type, options);
  }
  public static a2w.jdk.nio.file.FileStore FileSystemProvider_getFileStore(java.nio.file.spi.FileSystemProvider p, java.nio.file.Path path) throws java.io.IOException {
    return NioFiles.getFileStore(path);
  }
  public static a2w.jdk.nio.channels.AsynchronousFileChannel FileSystemProvider_newAsynchronousFileChannel(java.nio.file.spi.FileSystemProvider p,
      java.nio.file.Path path, java.util.Set<?> options, a2w.jdk.util.concurrent.ExecutorService executor, java.nio.file.attribute.FileAttribute<?>[] attrs)
      throws java.io.IOException {
    @SuppressWarnings("unchecked") java.util.Set<? extends java.nio.file.OpenOption> o = (java.util.Set<? extends java.nio.file.OpenOption>) options;
    return a2w.jdk.nio.channels.AsynchronousFileChannel.open(path, o, executor, attrs);
  }
  public static java.nio.channels.SeekableByteChannel FileSystemProvider_newByteChannel(java.nio.file.spi.FileSystemProvider p, java.nio.file.Path path,
      java.util.Set<?> options, java.nio.file.attribute.FileAttribute<?>[] attrs) throws java.io.IOException {
    return Files_newByteChannel(path, options, attrs);
  }
  public static a2w.jdk.nio.channels.FileChannel FileSystemProvider_newFileChannel(java.nio.file.spi.FileSystemProvider p, java.nio.file.Path path,
      java.util.Set<?> options, java.nio.file.attribute.FileAttribute<?>[] attrs) throws java.io.IOException {
    @SuppressWarnings("unchecked") java.util.Set<? extends java.nio.file.OpenOption> o = (java.util.Set<? extends java.nio.file.OpenOption>) options;
    return a2w.jdk.nio.channels.FileChannel.open(path, o, attrs);
  }
  public static java.util.Map<?, ?> FileSystemProvider_readAttributes(java.nio.file.spi.FileSystemProvider p, java.nio.file.Path path, String attributes,
      java.nio.file.LinkOption[] options) throws java.io.IOException {
    return NioFiles.readAttributes(path, attributes, options);
  }
  public static void FileSystemProvider_setAttribute(java.nio.file.spi.FileSystemProvider p, java.nio.file.Path path, String attribute, Object value,
      java.nio.file.LinkOption[] options) throws java.io.IOException {
    NioFiles.setAttribute(path, attribute, value, options);
  }
}
