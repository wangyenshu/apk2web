// Placeholder for compiling the framework: the linker (tools/jarproc) generates the real class per app.
package a2w.gen;
public final class Reflect {
  public static void register() {}
  public static Object construct(int id, Object[] a) { return null; }
  public static Object invoke(int id, Object t, Object[] a) { return null; }
  public static Object fieldGet(int id, Object t) { return null; }
  public static void fieldSet(int id, Object t, Object v) {}
  /** serialization: a new instance of a Serializable class (its first non-serializable superclass's constructor run) */
  public static Object serialNew(int id) { return null; }
  /** serialization: a class's writeObject, readObject, readObjectNoData, writeReplace, readResolve or an enum's values() */
  public static Object serialCall(int id, Object t, Object a) { return null; }
  /** serialization: a Throwable's message and cause, set on an object read from a stream */
  public static void throwableSet(Throwable t, String message, Throwable cause, boolean setCause) {}
  /** serialization: a Throwable's own message (its detailMessage, which getMessage may override) */
  public static String throwableMessage(Throwable t) { return t.getMessage(); }
  /** a new instance of proxy class index (a2w.jdk.reflect.Proxy) with handler h */
  public static Object proxyNew(int index, Object h) { return null; }
}
