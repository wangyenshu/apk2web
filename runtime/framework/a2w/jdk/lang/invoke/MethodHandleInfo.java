package a2w.jdk.lang.invoke;

/** java.lang.invoke.MethodHandleInfo: what a direct method handle refers to (MethodHandles.Lookup.revealDirect). */
public interface MethodHandleInfo {
  int REF_getField = 1, REF_getStatic = 2, REF_putField = 3, REF_putStatic = 4, REF_invokeVirtual = 5, REF_invokeStatic = 6,
      REF_invokeSpecial = 7, REF_newInvokeSpecial = 8, REF_invokeInterface = 9;

  int getReferenceKind();
  Class<?> getDeclaringClass();
  String getName();
  MethodType getMethodType();
  <T extends java.lang.reflect.Member> T reflectAs(Class<T> expected, MethodHandles.Lookup lookup);
  int getModifiers();

  /** a method or constructor with the varargs flag */
  default boolean isVarArgs() {
    if (refKindIsField(getReferenceKind())) return false;
    return (getModifiers() & 0x80) != 0;
  }

  static String referenceKindToString(int referenceKind) { return refKindName(referenceKind); }

  static String refKindName(int referenceKind) {
    switch (referenceKind) {
      case REF_getField: return "getField";
      case REF_getStatic: return "getStatic";
      case REF_putField: return "putField";
      case REF_putStatic: return "putStatic";
      case REF_invokeVirtual: return "invokeVirtual";
      case REF_invokeStatic: return "invokeStatic";
      case REF_invokeSpecial: return "invokeSpecial";
      case REF_newInvokeSpecial: return "newInvokeSpecial";
      case REF_invokeInterface: return "invokeInterface";
      default: throw new IllegalArgumentException("invalid reference kind " + referenceKind);
    }
  }

  static boolean refKindIsValid(int refKind) { return refKind > 0 && refKind <= REF_invokeInterface; }

  static boolean refKindIsField(int refKind) { return refKind <= REF_putStatic; }

  /** "invokeVirtual java.lang.String.length:()int" */
  static String toString(int kind, Class<?> defc, String name, MethodType type) {
    return refKindName(kind) + " " + defc.getName() + "." + name + ":" + type;
  }
}
