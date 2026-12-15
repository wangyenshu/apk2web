package android.renderscript;

import android.content.Context;
import java.util.HashMap;

/**
 * (deprecated) A RenderScript context. On the page there is no RenderScript driver: allocations live in Java arrays,
 * and the intrinsics (blur, color matrix, convolutions, lookup tables, histogram, resize, YUV conversion, blending and
 * BLAS) run on the CPU in Java with the reference CPU driver's arithmetic. Scripts compiled from .rs sources (ScriptC)
 * cannot run: creating one throws RSRuntimeException, as on a device whose driver fails to load it.
 */
@Deprecated
public class RenderScript {
  public static final int CREATE_FLAG_NONE = 0, CREATE_FLAG_LOW_LATENCY = 2, CREATE_FLAG_LOW_POWER = 4;
  static final int sPointerSize = 4;   // object handles in field packers: 32-bit
  static final int CREATE_FLAG_WAIT_FOR_ATTACH = 8, CREATE_FLAG_OPT_LEVEL_0 = 16;

  public enum ContextType {
    NORMAL(0), DEBUG(1), PROFILE(2);
    int mID;
    ContextType(int id) { mID = id; }
  }
  public enum Priority {
    LOW(15), NORMAL(-8);
    int mID;
    Priority(int id) { mID = id; }
  }

  /** messages a script sends to the app (from rsSendToClient); none are sent here, but apps may still post them */
  public static class RSMessageHandler implements Runnable {
    protected int[] mData;
    protected int mID, mLength;
    public RSMessageHandler() {}
    @Override public void run() {}
  }
  /** errors a script reports; mErrorMessage and mErrorNum describe the last one */
  public static class RSErrorHandler implements Runnable {
    protected String mErrorMessage;
    protected int mErrorNum;
    public RSErrorHandler() {}
    @Override public void run() {}
  }

  private static long sNextId = 1;
  private static final java.util.ArrayList<RenderScript> sContexts = new java.util.ArrayList<>();
  final HashMap<Long, BaseObj> mObjects = new HashMap<>();
  final HashMap<String, Element> mElements = new HashMap<>();
  final HashMap<String, Sampler> mSamplers = new HashMap<>();
  private final Context mApplicationContext;
  private final ContextType mContextType;
  private final int mFlags;
  private RSMessageHandler mMessageCallback;
  private RSErrorHandler mErrorCallback;
  private Priority mPriority = Priority.NORMAL;
  boolean mDestroyed;

  RenderScript(Context ctx, ContextType ct, int flags) {
    mApplicationContext = ctx == null ? null : ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
    mContextType = ct;
    mFlags = flags;
  }

  /** the API version of the RenderScript runtime (the platform's 2^16 + level) */
  public static long getMinorVersion() { return 0; }

  public static RenderScript create(Context ctx) { return create(ctx, ContextType.NORMAL); }
  public static RenderScript create(Context ctx, ContextType ct) { return create(ctx, ct, CREATE_FLAG_NONE); }
  public static RenderScript create(Context ctx, ContextType ct, int flags) {
    if ((flags & ~(CREATE_FLAG_LOW_LATENCY | CREATE_FLAG_LOW_POWER | CREATE_FLAG_WAIT_FOR_ATTACH | CREATE_FLAG_OPT_LEVEL_0)) != 0) {
      throw new RSIllegalArgumentException("Invalid flags passed.");
    }
    RenderScript rs = new RenderScript(ctx, ct == null ? ContextType.NORMAL : ct, flags);
    synchronized (sContexts) { sContexts.add(rs); }
    return rs;
  }
  public static RenderScript createMultiContext(Context ctx, ContextType ct, int flags, int API_number) { return create(ctx, ct, flags); }
  public static void releaseAllContexts() {
    java.util.ArrayList<RenderScript> all;
    synchronized (sContexts) { all = new java.util.ArrayList<>(sContexts); sContexts.clear(); }
    for (RenderScript rs : all) rs.destroy();
  }

  public void setMessageHandler(RSMessageHandler msg) { mMessageCallback = msg; }
  public RSMessageHandler getMessageHandler() { return mMessageCallback; }
  /** sends a message to the scripts of this context; no script listens on the page */
  public void sendMessage(int id, int[] data) { validate(); }
  public void setErrorHandler(RSErrorHandler msg) { mErrorCallback = msg; }
  public RSErrorHandler getErrorHandler() { return mErrorCallback; }
  public void setPriority(Priority p) { validate(); mPriority = p; }
  public final Context getApplicationContext() { return mApplicationContext; }
  /** (prints the driver's state; there is none) */
  public void contextDump() { validate(); }
  /** work runs synchronously here: nothing to wait for */
  public void finish() { validate(); }
  public void destroy() {
    if (mDestroyed) return;
    mDestroyed = true;
    mObjects.clear();
    synchronized (sContexts) { sContexts.remove(this); }
  }
  @Override protected void finalize() throws Throwable { super.finalize(); }

  void validate() { if (mDestroyed) throw new RSInvalidStateException("Calling RS with no Context active."); }

  // ---------------------------------------------------------------- graphics (RenderScriptGL, the Program*, Mesh,
  // Font and FileA3D objects): the page's driver has none, as drivers since RenderScript's graphics went away: a
  // graphics context cannot be created (RenderScriptGL throws RSDriverException), and graphics objects built on a
  // compute context are not created in the driver (id 0), so they keep only what their builders set.
  /** for RenderScriptGL */
  RenderScript(Context ctx) { this(ctx, ContextType.NORMAL, CREATE_FLAG_NONE); }
  ProgramStore mProgramStore_BLEND_NONE_DEPTH_TEST, mProgramStore_BLEND_NONE_DEPTH_NO_DEPTH;
  ProgramStore mProgramStore_BLEND_ALPHA_DEPTH_TEST, mProgramStore_BLEND_ALPHA_DEPTH_NO_DEPTH;
  ProgramRaster mProgramRaster_CULL_BACK, mProgramRaster_CULL_FRONT, mProgramRaster_CULL_NONE;
  long safeID(BaseObj o) { return o == null ? 0 : o.getID(this); }
  long nDeviceCreate() { return 0; }
  long nContextCreateGL(long dev, int ver, int sdkVer, int colorMin, int colorPref, int alphaMin, int alphaPref, int depthMin,
      int depthPref, int stencilMin, int stencilPref, int samplesMin, int samplesPref, float samplesQ, int dpi) { return 0; }
  void nContextSetSurface(int w, int h, android.view.Surface sur) { }
  void nContextSetSurfaceTexture(int w, int h, android.graphics.SurfaceTexture sur) { }
  void nContextPause() { }
  void nContextResume() { }
  void nContextBindRootScript(long script) { }
  void nContextBindProgramStore(long pfs) { }
  void nContextBindProgramFragment(long pf) { }
  void nContextBindProgramVertex(long pv) { }
  void nContextBindProgramRaster(long pr) { }
  long nProgramStoreCreate(boolean r, boolean g, boolean b, boolean a, boolean depthMask, boolean dither, int srcMode, int dstMode,
      int depthFunc) { validate(); return 0; }
  long nProgramRasterCreate(boolean pointSprite, int cullMode) { validate(); return 0; }
  void nProgramBindConstants(long pv, int slot, long mID) { validate(); }
  void nProgramBindTexture(long vpf, int slot, long a) { validate(); }
  void nProgramBindSampler(long vpf, int slot, long s) { validate(); }
  long nProgramFragmentCreate(String shader, String[] texNames, long[] params) { validate(); return 0; }
  long nProgramVertexCreate(String shader, String[] texNames, long[] params) { validate(); return 0; }
  long nMeshCreate(long[] vtx, long[] idx, int[] prim) { validate(); return 0; }
  int nMeshGetVertexBufferCount(long id) { validate(); return 0; }
  int nMeshGetIndexCount(long id) { validate(); return 0; }
  void nMeshGetVertices(long id, long[] vtxIds, int vtxIdCount) { validate(); }
  void nMeshGetIndices(long id, long[] idxIds, int[] primitives, int vtxIdCount) { validate(); }
  long nFontCreateFromFile(String fileName, float size, int dpi) { validate(); return 0; }
  long nFontCreateFromAssetStream(String name, float size, int dpi, long assetStream) { validate(); return 0; }
  long nFontCreateFromAsset(android.content.res.AssetManager mgr, String path, float size, int dpi) { validate(); return 0; }
  long nFileA3DCreateFromAssetStream(long assetStream) { validate(); return 0; }
  long nFileA3DCreateFromFile(String path) { validate(); return 0; }
  long nFileA3DCreateFromAsset(android.content.res.AssetManager mgr, String path) { validate(); return 0; }
  int nFileA3DGetNumIndexEntries(long fileA3D) { validate(); return 0; }
  void nFileA3DGetIndexEntries(long fileA3D, int numEntries, int[] IDs, String[] names) { validate(); }
  long nFileA3DGetEntryByIndex(long fileA3D, int index) { validate(); return 0; }
  long register(BaseObj o) {
    long id;
    synchronized (RenderScript.class) { id = sNextId++; }
    mObjects.put(id, o);
    return id;
  }
  BaseObj object(long id) {
    BaseObj o = mObjects.get(id);
    if (o == null && id != 0) throw new RSIllegalArgumentException("Invalid object id " + id);
    return o;
  }
  void release(long id) { mObjects.remove(id); }

  // ---------------------------------------------------------------- the "driver" calls of the intrinsics' (AOSP) Java side
  /** creates intrinsic script number id (the RS_SCRIPT_INTRINSIC_ID_* numbering) for element eid */
  long nScriptIntrinsicCreate(int id, long eid) {
    validate();
    return id;   // the id is the intrinsic number; ScriptIntrinsic registers itself with it
  }
  void nScriptIntrinsicBLAS_Single(long id, int func, int TransA, int TransB, int Side, int Uplo, int Diag, int M, int N, int K, float alpha,
      long A, long B, float beta, long C, int incX, int incY, int KL, int KU) {
    validate();
    RsBlas.run(func, TransA, TransB, Side, Uplo, Diag, M, N, K, alpha, 0, (Allocation) object(A), (Allocation) object(B), beta, 0,
        (Allocation) object(C), incX, incY, KL, KU);
  }
  void nScriptIntrinsicBLAS_Double(long id, int func, int TransA, int TransB, int Side, int Uplo, int Diag, int M, int N, int K, double alpha,
      long A, long B, double beta, long C, int incX, int incY, int KL, int KU) {
    validate();
    RsBlas.run(func, TransA, TransB, Side, Uplo, Diag, M, N, K, alpha, 0, (Allocation) object(A), (Allocation) object(B), beta, 0,
        (Allocation) object(C), incX, incY, KL, KU);
  }
  void nScriptIntrinsicBLAS_Complex(long id, int func, int TransA, int TransB, int Side, int Uplo, int Diag, int M, int N, int K, float alphaX,
      float alphaY, long A, long B, float betaX, float betaY, long C, int incX, int incY, int KL, int KU) {
    validate();
    RsBlas.run(func, TransA, TransB, Side, Uplo, Diag, M, N, K, alphaX, alphaY, (Allocation) object(A), (Allocation) object(B), betaX, betaY,
        (Allocation) object(C), incX, incY, KL, KU);
  }
  void nScriptIntrinsicBLAS_Z(long id, int func, int TransA, int TransB, int Side, int Uplo, int Diag, int M, int N, int K, double alphaX,
      double alphaY, long A, long B, double betaX, double betaY, long C, int incX, int incY, int KL, int KU) {
    validate();
    RsBlas.run(func, TransA, TransB, Side, Uplo, Diag, M, N, K, alphaX, alphaY, (Allocation) object(A), (Allocation) object(B), betaX, betaY,
        (Allocation) object(C), incX, incY, KL, KU);
  }
  void nScriptIntrinsicBLAS_BNNM(long id, int M, int N, int K, long A, int a_offset, long B, int b_offset, long C, int c_offset, int c_mult_int) {
    validate();
    RsBlas.bnnm(M, N, K, (Allocation) object(A), a_offset, (Allocation) object(B), b_offset, (Allocation) object(C), c_offset, c_mult_int);
  }
}
