package android.renderscript;

/** (deprecated) A script built into RenderScript (here: run on the CPU in Java). */
@Deprecated
public abstract class ScriptIntrinsic extends Script {
  ScriptIntrinsic(long id, RenderScript rs) {
    super(id, rs);
    if (id == 0) throw new RSRuntimeException("Loading of ScriptIntrinsic failed.");
  }
}
