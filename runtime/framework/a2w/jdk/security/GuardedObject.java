package a2w.jdk.security;

/** java.security.GuardedObject: an object handed out after its guard's check. */
public class GuardedObject implements java.io.Serializable {
  private static final long serialVersionUID = -5240450096227834308L;
  private final Object object;
  private final java.security.Guard guard;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public GuardedObject(a2w.Hidden hidden) { this(null, null); }
  public GuardedObject(Object object, java.security.Guard guard) { this.object = object; this.guard = guard; }
  public Object getObject() throws SecurityException {
    if (guard != null) guard.checkGuard(object);
    return object;
  }
}
