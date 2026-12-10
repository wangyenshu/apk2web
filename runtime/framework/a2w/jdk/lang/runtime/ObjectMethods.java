package a2w.jdk.lang.runtime;

/** java.lang.runtime.ObjectMethods: records' equals, hashCode and toString */
public class ObjectMethods {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ObjectMethods(a2w.Hidden hidden) { }

  public static Object bootstrap(a2w.jdk.lang.invoke.MethodHandles.Lookup lookup, String methodName, a2w.jdk.lang.invoke.TypeDescriptor type,
      Class<?> recordClass, String names, a2w.jdk.lang.invoke.MethodHandle... getters) throws Throwable {
    return a2w.jdk.lang.invoke.RuntimeBootstraps.objectMethod(lookup, methodName, type, recordClass, names, getters);
  }
}
