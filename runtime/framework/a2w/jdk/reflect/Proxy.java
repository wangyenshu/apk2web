package a2w.jdk.reflect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * java.lang.reflect.Proxy. Classes cannot be made at run time, so the linker makes a proxy class for each interface
 * the app names with a class literal (and each list of interfaces it passes literally) when it makes proxies
 * (a2w.gen.Proxy$N): each of the interfaces' methods, and Object's equals, hashCode and toString, calls the handler
 * with its Method, as the JDK's proxies do.
 */
public class Proxy implements java.io.Serializable {
  private static final long serialVersionUID = -2222568056686623797L;
  protected InvocationHandler h;

  private Proxy() { }

  protected Proxy(InvocationHandler h) {
    Objects.requireNonNull(h);
    this.h = h;
  }

  /** the proxy classes the linker made: index, class, interfaces (registered by a2w.gen.Reflect) */
  private static final List<Object[]> CLASSES = new ArrayList<>();

  public static void register(int index, Class<?> proxyClass, Class<?>[] interfaces) {
    CLASSES.add(new Object[] {index, proxyClass, interfaces});
  }

  private static Object[] lookup(Class<?>[] interfaces) {
    a2w.Reflection.ready();   // (the registrations run with the reflection tables)
    HashSet<Class<?>> seen = new HashSet<>();
    for (Class<?> c : interfaces) {
      if (c == null) throw new NullPointerException();
      if (!c.isInterface()) throw new IllegalArgumentException(c.getName() + " is not an interface");
      if (!seen.add(c)) throw new IllegalArgumentException("repeated interface: " + c.getName());
    }
    for (Object[] e : CLASSES) if (Arrays.equals((Class<?>[]) e[2], interfaces)) return e;
    for (Object[] e : CLASSES) if (new HashSet<>(Arrays.asList((Class<?>[]) e[2])).equals(seen)) return e;
    StringBuilder names = new StringBuilder();
    for (Class<?> c : interfaces) names.append(names.length() == 0 ? "" : ", ").append(c.getName());
    a2w.Host.log(5, "W/apk2web: no proxy class for [" + names + "]: the app never names these interfaces with a class literal");
    throw new IllegalArgumentException("no proxy class for [" + names + "] (classes cannot be made at run time)");
  }

  @Deprecated
  public static Class<?> getProxyClass(ClassLoader loader, Class<?>... interfaces) throws IllegalArgumentException {
    return (Class<?>) lookup(interfaces.clone())[1];
  }

  public static Object newProxyInstance(ClassLoader loader, Class<?>[] interfaces, InvocationHandler h) throws IllegalArgumentException {
    Objects.requireNonNull(h);
    Object[] e = lookup(interfaces.clone());
    return a2w.gen.Reflect.proxyNew((Integer) e[0], h);
  }

  public static boolean isProxyClass(Class<?> cl) {
    Objects.requireNonNull(cl);
    a2w.Reflection.ready();
    for (Object[] e : CLASSES) if (e[1] == cl) return true;
    return false;
  }

  public static InvocationHandler getInvocationHandler(Object proxy) throws IllegalArgumentException {
    if (proxy == null || !isProxyClass(proxy.getClass())) throw new IllegalArgumentException("not a proxy instance");
    return ((Proxy) proxy).h;
  }

  /**
   * A proxy method's body: the handler's answer for method id. A checked exception the method does not declare comes
   * out as an UndeclaredThrowableException (the generated callers rethrow whatever this throws).
   */
  public static Object a2w$call(Proxy proxy, int id, Object[] args) throws Throwable {
    Method m = Method.of(id);
    try {
      return proxy.h.invoke(proxy, m, args);
    } catch (RuntimeException | Error e) {
      throw e;
    } catch (Throwable t) {
      for (Class<?> d : m.getExceptionTypes()) if (d.isInstance(t)) throw t;
      throw new java.lang.reflect.UndeclaredThrowableException(t);
    }
  }
}
