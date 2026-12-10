package a2w.jdk.lang.invoke;

/** java.lang.invoke.VolatileCallSite: a target that can change, seen at once by every thread. */
public class VolatileCallSite extends CallSite {
  public VolatileCallSite(MethodType type) { super(type); }
  public VolatileCallSite(MethodHandle target) { super(target); }

  @Override public final MethodHandle getTarget() { return target; }

  @Override public void setTarget(MethodHandle newTarget) {
    checkTargetChange(newTarget);
    target = newTarget;
  }

  @Override public final MethodHandle dynamicInvoker() { return makeDynamicInvoker(); }
}
