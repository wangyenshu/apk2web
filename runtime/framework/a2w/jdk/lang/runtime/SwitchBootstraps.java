package a2w.jdk.lang.runtime;

/** java.lang.runtime.SwitchBootstraps: pattern switches over types and enum constants */
public class SwitchBootstraps {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SwitchBootstraps(a2w.Hidden hidden) { }

  public static a2w.jdk.lang.invoke.CallSite typeSwitch(a2w.jdk.lang.invoke.MethodHandles.Lookup lookup, String invocationName,
      a2w.jdk.lang.invoke.MethodType invocationType, Object... labels) {
    return a2w.jdk.lang.invoke.RuntimeBootstraps.typeSwitch(lookup, invocationName, invocationType, labels);
  }

  public static a2w.jdk.lang.invoke.CallSite enumSwitch(a2w.jdk.lang.invoke.MethodHandles.Lookup lookup, String invocationName,
      a2w.jdk.lang.invoke.MethodType invocationType, Object... labels) {
    return a2w.jdk.lang.invoke.RuntimeBootstraps.enumSwitch(lookup, invocationName, invocationType, labels);
  }
}
