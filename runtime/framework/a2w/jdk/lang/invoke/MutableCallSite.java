package a2w.jdk.lang.invoke;

/** java.lang.invoke.MutableCallSite: a target that can change (the page's threads see changes at once). */
public class MutableCallSite extends CallSite {
  public MutableCallSite(MethodType type) { super(type); }
  public MutableCallSite(MethodHandle target) { super(target); }

  @Override public final MethodHandle getTarget() { return target; }

  @Override public void setTarget(MethodHandle newTarget) {
    checkTargetChange(newTarget);
    target = newTarget;
  }

  @Override public final MethodHandle dynamicInvoker() { return makeDynamicInvoker(); }

  public static void syncAll(MutableCallSite[] sites) {
    for (MutableCallSite s : sites) if (s == null) throw new NullPointerException();
  }
}
