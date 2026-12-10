package a2w.jdk.lang.invoke;

/** java.lang.invoke.CallSite: a holder of a target method handle of a fixed type. */
public abstract class CallSite {
  MethodHandle target;

  CallSite(MethodType type) {
    target = MethodHandles.uninitialized(type);
  }

  CallSite(MethodHandle target) {
    target.type();   // (null check)
    this.target = target;
  }

  /** ConstantCallSite(type, hook): the target the hook makes for this site */
  CallSite(MethodType targetType, MethodHandle createTargetHook) throws Throwable {
    this(targetType);
    Object made = createTargetHook.invokeWithArguments(this);
    if (!(made instanceof MethodHandle)) throw new ClassCastException("hook returned " + made);
    MethodHandle t = (MethodHandle) made;
    if (!t.type().equals(targetType)) throw new WrongMethodTypeException(t.type() + " should be of type " + targetType);
    this.target = t;
  }

  public MethodType type() { return target.type(); }
  public abstract MethodHandle getTarget();
  public abstract void setTarget(MethodHandle newTarget);
  public abstract MethodHandle dynamicInvoker();

  void checkTargetChange(MethodHandle newTarget) {
    MethodType old = target.type(), nt = newTarget.type();
    if (!nt.equals(old)) throw new WrongMethodTypeException(nt + " should be of type " + old);
  }

  MethodHandle makeDynamicInvoker() { return new Handles.SiteInvoker(this); }
}
