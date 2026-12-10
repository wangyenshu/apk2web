package a2w.jdk.io;

import java.util.HashMap;
import java.util.Map;

/** java.io.ObjectStreamField: a serializable field of a class (name, type and, for objects, the JVM signature). */
public class ObjectStreamField implements Comparable<Object> {
  private final String name;
  private final String signature;
  private final Class<?> type;
  private final boolean unshared;
  private int offset;

  public ObjectStreamField(String name, Class<?> type) { this(name, type, false); }
  public ObjectStreamField(String name, Class<?> type, boolean unshared) {
    if (name == null) throw new NullPointerException();
    this.name = name;
    this.type = type;
    this.unshared = unshared;
    signature = canonical(signatureOf(type));
  }
  /** a field of a class descriptor read from a stream, or registered by the linker (signature in JDK names) */
  ObjectStreamField(String name, String signature, boolean unshared) {
    if (name == null) throw new NullPointerException();
    this.name = name;
    this.signature = canonical(signature);
    this.unshared = unshared;
    switch (signature.charAt(0)) {
      case 'Z': type = Boolean.TYPE; break;
      case 'B': type = Byte.TYPE; break;
      case 'C': type = Character.TYPE; break;
      case 'S': type = Short.TYPE; break;
      case 'I': type = Integer.TYPE; break;
      case 'J': type = Long.TYPE; break;
      case 'F': type = Float.TYPE; break;
      case 'D': type = Double.TYPE; break;
      case 'L': case '[': type = Object.class; break;
      default: throw new IllegalArgumentException("illegal signature");
    }
  }

  public String getName() { return name; }
  public Class<?> getType() { return type; }
  public char getTypeCode() { return signature.charAt(0); }
  public String getTypeString() { return isPrimitive() ? null : signature; }
  public int getOffset() { return offset; }
  protected void setOffset(int offset) { this.offset = offset; }
  void offset(int offset) { this.offset = offset; }
  public boolean isPrimitive() {
    char tcode = signature.charAt(0);
    return tcode != 'L' && tcode != '[';
  }
  public boolean isUnshared() { return unshared; }
  String signature() { return signature; }

  /** primitive fields before object fields, then by name */
  public int compareTo(Object obj) {
    ObjectStreamField other = (ObjectStreamField) obj;
    boolean isPrim = isPrimitive();
    if (isPrim != other.isPrimitive()) return isPrim ? -1 : 1;
    return name.compareTo(other.name);
  }

  public String toString() { return signature + ' ' + name; }

  // ---- signatures
  private static final Map<String, String> CANONICAL = new HashMap<>();
  /** one String per signature, so that a stream writes each signature once and refers back to it (as the JDK's
   *  interned strings do) */
  static String canonical(String s) {
    synchronized (CANONICAL) {
      String c = CANONICAL.get(s);
      if (c == null) CANONICAL.put(s, c = s);
      return c;
    }
  }
  static String signatureOf(Class<?> c) {
    if (c.isPrimitive()) {
      if (c == Integer.TYPE) return "I";
      if (c == Byte.TYPE) return "B";
      if (c == Long.TYPE) return "J";
      if (c == Float.TYPE) return "F";
      if (c == Double.TYPE) return "D";
      if (c == Short.TYPE) return "S";
      if (c == Character.TYPE) return "C";
      if (c == Boolean.TYPE) return "Z";
      return "V";
    }
    if (c.isArray()) return "[" + signatureOf(c.getComponentType());
    return "L" + SerialMeta.streamName(c).replace('.', '/') + ";";
  }
}
