package android.renderscript;

import java.util.HashMap;

/** (deprecated) A RenderScript script: kernels, invokable functions and globals. */
@Deprecated
public class Script extends BaseObj {
  /** the intrinsic number (RS_SCRIPT_INTRINSIC_ID_*), 0 for compiled scripts */
  final int mIntrinsic;
  final HashMap<Integer, Object> mVars = new HashMap<>();
  private final HashMap<Integer, KernelID> mKIDs = new HashMap<>();
  private final HashMap<Integer, InvokeID> mIIDs = new HashMap<>();
  private final HashMap<Integer, FieldID> mFIDs = new HashMap<>();
  String mTimeZone;

  Script(long id, RenderScript rs) {
    super(rs);
    mIntrinsic = (int) id;
  }

  /** a kernel of a script, for script groups */
  public static final class KernelID extends BaseObj {
    Script mScript;
    int mSlot, mSig;
    KernelID(RenderScript rs, Script s, int slot, int sig) {
      super(rs);
      mScript = s; mSlot = slot; mSig = sig;
    }
  }
  /** an invokable function of a script, for script groups */
  public static final class InvokeID extends BaseObj {
    Script mScript;
    int mSlot;
    InvokeID(RenderScript rs, Script s, int slot) {
      super(rs);
      mScript = s; mSlot = slot;
    }
  }
  /** a global variable of a script, for script groups */
  public static final class FieldID extends BaseObj {
    Script mScript;
    int mSlot;
    FieldID(RenderScript rs, Script s, int slot) {
      super(rs);
      mScript = s; mSlot = slot;
    }
  }
  protected KernelID createKernelID(int slot, int sig, Element ein, Element eout) {
    KernelID k = mKIDs.get(slot);
    if (k != null) return k;
    k = new KernelID(mRS, this, slot, sig);
    mKIDs.put(slot, k);
    return k;
  }
  protected InvokeID createInvokeID(int slot) {
    InvokeID i = mIIDs.get(slot);
    if (i != null) return i;
    i = new InvokeID(mRS, this, slot);
    mIIDs.put(slot, i);
    return i;
  }
  protected FieldID createFieldID(int slot, Element e) {
    FieldID f = mFIDs.get(slot);
    if (f != null) return f;
    f = new FieldID(mRS, this, slot);
    mFIDs.put(slot, f);
    return f;
  }

  /** compiled scripts' functions cannot run on the page */
  protected void invoke(int slot) { invoke(slot, null); }
  protected void invoke(int slot, FieldPacker v) {
    mRS.validate();
    throw new RSRuntimeException("Script function " + slot + " cannot run: compiled RenderScript is not available on the page");
  }
  protected void forEach(int slot, Allocation ain, Allocation aout, FieldPacker v) { forEach(slot, ain, aout, v, null); }
  protected void forEach(int slot, Allocation ain, Allocation aout, FieldPacker v, LaunchOptions sc) {
    forEach(slot, ain == null ? null : new Allocation[] {ain}, aout, v, sc);
  }
  protected void forEach(int slot, Allocation[] ains, Allocation aout, FieldPacker v) { forEach(slot, ains, aout, v, null); }
  protected void forEach(int slot, Allocation[] ains, Allocation aout, FieldPacker v, LaunchOptions sc) {
    mRS.validate();
    if (ains != null) for (Allocation a : ains) mRS.validate();
    if (ains == null && aout == null) throw new RSIllegalArgumentException("At least one of ain or aout is required to be non-null.");
    if (mIntrinsic == 0) throw new RSRuntimeException("Kernel " + slot + " cannot run: compiled RenderScript is not available on the page");
    RsCpu.forEach(this, slot, ains, aout, sc);
  }
  protected void reduce(int slot, Allocation[] ains, Allocation aout, LaunchOptions sc) {
    mRS.validate();
    if (ains == null || ains.length < 1) throw new RSIllegalArgumentException("At least one input is required.");
    if (aout == null) throw new RSIllegalArgumentException("aout is required to be non-null.");
    throw new RSRuntimeException("Reduction " + slot + " cannot run: compiled RenderScript is not available on the page");
  }

  // ---------------------------------------------------------------- globals
  public void bindAllocation(Allocation va, int slot) {
    mRS.validate();
    if (va != null) {
      android.content.Context ctx = mRS.getApplicationContext();
      if (ctx != null && ctx.getApplicationInfo().targetSdkVersion >= 20 && va.mType.mDimYuv != 0) {
        throw new RSIllegalArgumentException("Cannot bind a YUV allocation to a pointer");
      }
    }
    if (va == null) mVars.remove(slot); else mVars.put(slot, va);
  }
  private static byte[] le(long v, int n) { byte[] b = new byte[n]; for (int i = 0; i < n; i++) b[i] = (byte) (v >> (8 * i)); return b; }
  private byte[] bytes(int index) { Object o = mVars.get(index); return o instanceof byte[] ? (byte[]) o : new byte[8]; }
  private static long read(byte[] b, int n) { long v = 0; for (int i = 0; i < n && i < b.length; i++) v |= (long) (b[i] & 0xff) << (8 * i); return v; }
  public void setVar(int index, float v) { mVars.put(index, le(Float.floatToRawIntBits(v), 4)); }
  public float getVarF(int index) { return Float.intBitsToFloat((int) read(bytes(index), 4)); }
  public void setVar(int index, double v) { mVars.put(index, le(Double.doubleToRawLongBits(v), 8)); }
  public double getVarD(int index) { return Double.longBitsToDouble(read(bytes(index), 8)); }
  public void setVar(int index, int v) { mVars.put(index, le(v, 4)); }
  public int getVarI(int index) { return (int) read(bytes(index), 4); }
  public void setVar(int index, long v) { mVars.put(index, le(v, 8)); }
  public long getVarJ(int index) { return read(bytes(index), 8); }
  public void setVar(int index, boolean v) { mVars.put(index, le(v ? 1 : 0, 4)); }
  public boolean getVarB(int index) { return read(bytes(index), 4) != 0; }
  public void setVar(int index, BaseObj o) {
    mRS.validate();
    if (o == null) mVars.remove(index); else mVars.put(index, o);
  }
  public void setVar(int index, FieldPacker v) { mVars.put(index, java.util.Arrays.copyOf(v.getData(), v.getPos())); }
  public void setVar(int index, FieldPacker v, Element e, int[] dims) { setVar(index, v); }
  public void getVarV(int index, FieldPacker v) {
    byte[] b = bytes(index), d = v.getData();
    System.arraycopy(b, 0, d, 0, Math.min(b.length, d.length));
  }
  /** a global as raw bytes, or null (the kernels' view of setVar(FieldPacker)) */
  byte[] varBytes(int index) { Object o = mVars.get(index); return o instanceof byte[] ? (byte[]) o : null; }
  Object varObject(int index) { return mVars.get(index); }
  public void setTimeZone(String timeZone) {
    mRS.validate();
    mTimeZone = timeZone;
  }

  /** (reflected script classes) */
  public static class Builder {
    RenderScript mRS;
    Builder(RenderScript rs) { mRS = rs; }
  }

  /** the base of reflected struct fields: an allocation of the struct's element */
  public static class FieldBase {
    protected Element mElement;
    protected Allocation mAllocation;
    protected FieldBase() {}
    protected void init(RenderScript rs, int dimx) { mAllocation = Allocation.createSized(rs, mElement, dimx, Allocation.USAGE_SCRIPT); }
    protected void init(RenderScript rs, int dimx, int usages) {
      mAllocation = Allocation.createSized(rs, mElement, dimx, Allocation.USAGE_SCRIPT | usages);
    }
    public Element getElement() { return mElement; }
    public Type getType() { return mAllocation.getType(); }
    public Allocation getAllocation() { return mAllocation; }
    public void updateAllocation() {}
  }

  /** the range of cells a kernel runs over */
  public static final class LaunchOptions {
    private int xstart, ystart, xend, yend, zstart, zend;
    private int strategy;
    public LaunchOptions() {}
    public LaunchOptions setX(int xstartArg, int xendArg) {
      if (xstartArg < 0 || xendArg <= xstartArg) throw new RSIllegalArgumentException("Invalid dimensions");
      xstart = xstartArg; xend = xendArg;
      return this;
    }
    public LaunchOptions setY(int ystartArg, int yendArg) {
      if (ystartArg < 0 || yendArg <= ystartArg) throw new RSIllegalArgumentException("Invalid dimensions");
      ystart = ystartArg; yend = yendArg;
      return this;
    }
    public LaunchOptions setZ(int zstartArg, int zendArg) {
      if (zstartArg < 0 || zendArg <= zstartArg) throw new RSIllegalArgumentException("Invalid dimensions");
      zstart = zstartArg; zend = zendArg;
      return this;
    }
    public int getXStart() { return xstart; }
    public int getXEnd() { return xend; }
    public int getYStart() { return ystart; }
    public int getYEnd() { return yend; }
    public int getZStart() { return zstart; }
    public int getZEnd() { return zend; }
  }
}
