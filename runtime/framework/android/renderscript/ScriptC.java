package android.renderscript;

/**
 * (deprecated) A script compiled from a .rs source (the reflected ScriptC_* classes extend this). Its bitcode cannot run
 * on the page: creating one fails as when a device's driver cannot load it.
 */
@Deprecated
public class ScriptC extends Script {
  protected ScriptC(int id, RenderScript rs) { super(0, rs); }
  protected ScriptC(long id, RenderScript rs) { super(0, rs); }
  protected ScriptC(RenderScript rs, android.content.res.Resources resources, int resourceID) {
    super(0, rs);
    throw new RSRuntimeException("Loading of ScriptC script failed.");
  }
  protected ScriptC(RenderScript rs, String resName, byte[] bitcode32, byte[] bitcode64) {
    super(0, rs);
    throw new RSRuntimeException("Loading of ScriptC script failed.");
  }
}
