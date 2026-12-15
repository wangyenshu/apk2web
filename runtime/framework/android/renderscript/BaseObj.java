package android.renderscript;

/** (deprecated) An object of a RenderScript context, with an id and an optional name. */
@Deprecated
public class BaseObj {
  private long mID;
  private boolean mDestroyed;
  private String mName;
  RenderScript mRS;

  BaseObj(long id, RenderScript rs) {
    rs.validate();
    mRS = rs;
    mID = id;
    mDestroyed = false;
  }
  /** (a new object of rs) */
  BaseObj(RenderScript rs) {
    rs.validate();
    mRS = rs;
    mID = rs.register(this);
  }
  void setID(long id) {
    if (mID != 0) throw new RSRuntimeException("Internal Error, reset of object ID.");
    mID = id;
  }
  long getID(RenderScript rs) {
    mRS.validate();
    if (mDestroyed) throw new RSInvalidStateException("using a destroyed object.");
    if (mID == 0) throw new RSRuntimeException("Internal error: Object id 0.");
    if (rs != null && rs != mRS) throw new RSInvalidStateException("using object with mismatched context.");
    return mID;
  }
  void checkValid() { if (mID == 0) throw new RSIllegalArgumentException("Invalid object."); }
  final dalvik.system.CloseGuard guard = dalvik.system.CloseGuard.get();
  /** the object's state from the driver (its name): the page's graphics objects have none there */
  void updateFromNative() { mRS.validate(); }

  public void setName(String name) {
    if (name == null) throw new RSIllegalArgumentException("setName requires a string of non-zero length.");
    if (name.length() < 1) throw new RSIllegalArgumentException("setName does not accept a zero length string.");
    if (mName != null) throw new RSIllegalArgumentException("setName object already has a name.");
    mName = name;
  }
  public String getName() { return mName; }
  public void destroy() {
    if (mDestroyed) throw new RSInvalidStateException("Object already destroyed.");
    mDestroyed = true;
    mRS.release(mID);
  }
  boolean isDestroyed() { return mDestroyed; }
  @Override protected void finalize() throws Throwable { super.finalize(); }
  @Override public int hashCode() { return (int) ((mID & 0xfffffff) ^ (mID >> 32)); }
  @Override public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null || getClass() != obj.getClass()) return false;
    return mID == ((BaseObj) obj).mID;
  }
}
