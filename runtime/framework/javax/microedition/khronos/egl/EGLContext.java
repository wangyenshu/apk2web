package javax.microedition.khronos.egl;
public abstract class EGLContext {
  public static EGL getEGL() { return EGLImpl.INSTANCE; }
  public abstract javax.microedition.khronos.opengles.GL getGL();
  /** the error eglGetError reports next (android.opengl's EGL calls report theirs here; not part of the API) */
  public static void a2w$setError(int error) { EGLImpl.INSTANCE.error = error; }
}
